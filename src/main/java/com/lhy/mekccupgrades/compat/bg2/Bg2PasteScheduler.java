package com.lhy.mekccupgrades.compat.bg2;

import com.lhy.mekccupgrades.ConfigCardUpgradeHelper;
import com.lhy.mekccupgrades.MekConfigCardUpgradesMod;
import java.lang.ref.WeakReference;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import mekanism.common.item.ItemConfigurationCard;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Runs captured cards after BG2's final state/NBT restoration, with bounded work and no chunk loads. */
public final class Bg2PasteScheduler {
    public static final int MAX_QUEUED_PASTES = 2_048;
    private static final int SCAN_BUDGET = 128;
    private static final int READY_BUDGET = 32;
    private static final int MAX_READINESS_ATTEMPTS = 5;
    private static final long JOB_TTL = 200;

    private record Job(Bg2PendingPlacement.Position position, UUID buildId, UUID playerId, ItemStack card,
                       WeakReference<BlockEntity> target, BlockState completedState, long runAt, long expiresAt, int attempts) {
        Job retry(long now) {
            return new Job(position, buildId, playerId, card, target, completedState, now + 1, expiresAt, attempts + 1);
        }
    }

    private static final class Queue {
        final LinkedHashMap<Bg2PendingPlacement.Position, Job> jobs = new LinkedHashMap<>();
        boolean reportedFailure;
    }

    private static final Map<MinecraftServer, Queue> SERVERS = Collections.synchronizedMap(new WeakHashMap<>());

    private Bg2PasteScheduler() {}

    public static void onServerTickEnd(MinecraftServer server) {
        Bg2PendingPlacement.pruneStale(server);
        tick(server);
    }

    /** Must be called at setRealBlock TAIL: the verified BG2 version has restored block-entity NBT by then. */
    public static void enqueueAfterGadgetPlace(ServerLevel level, BlockEntity preview, BlockState realBlock) {
        BlockPos pos = preview.getBlockPos();
        Bg2PendingPlacement.Entry entry = Bg2PendingPlacement.takeCompleted(level, pos, realBlock);
        if (entry == null || realBlock == null || realBlock.isAir() || !level.hasChunkAt(pos)) {
            return;
        }
        BlockEntity target = level.getBlockEntity(pos);
        if (target == null || target == preview || target.isRemoved() || target.getBlockState().getBlock() != realBlock.getBlock()) {
            return; // No trustworthy completed target instance: never bind an unrelated replacement later.
        }
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(entry.playerId());
        if (player == null || player.level() != level) {
            return;
        }
        Queue queue = SERVERS.computeIfAbsent(level.getServer(), ignored -> new Queue());
        Bg2PendingPlacement.Position position = new Bg2PendingPlacement.Position(level.dimension(), pos);
        if (queue.jobs.containsKey(position) || queue.jobs.size() >= MAX_QUEUED_PASTES) {
            return; // Do not evict already accepted work.
        }
        long now = Bg2PendingPlacement.now(level.getServer());
        queue.jobs.put(position, new Job(position, entry.buildId(), entry.playerId(), entry.card().copy(),
              new WeakReference<>(target), target.getBlockState(), now + 1, now + JOB_TTL, 0));
    }

    static void cancel(ServerLevel level, BlockPos pos) {
        Queue queue = SERVERS.get(level.getServer());
        if (queue != null) {
            queue.jobs.remove(new Bg2PendingPlacement.Position(level.dimension(), pos));
        }
    }

    /** Stop-event API: releases both queued pastes and unresolved registration/tombstone records. */
    public static void clear(MinecraftServer server) {
        SERVERS.remove(server);
        Bg2PendingPlacement.clear(server);
    }

    static void tick(MinecraftServer server) {
        Queue queue = SERVERS.get(server);
        if (queue == null || queue.jobs.isEmpty()) {
            return;
        }
        long now = Bg2PendingPlacement.now(server);
        int scans = Math.min(SCAN_BUDGET, queue.jobs.size());
        int ready = 0;
        for (int i = 0; i < scans && ready < READY_BUDGET; i++) {
            var iterator = queue.jobs.entrySet().iterator();
            Job job = iterator.next().getValue();
            iterator.remove();
            if (now > job.expiresAt()) {
                continue;
            }
            if (now < job.runAt()) {
                queue.jobs.put(job.position(), job);
                continue;
            }
            ready++;
            // Only transient pre-execution readiness is retried. Never repeat a paste after invoking it:
            // the service can already have installed tiers, moved materials, or returned a failure.
            if (run(job, server, queue) && job.attempts() + 1 < MAX_READINESS_ATTEMPTS) {
                queue.jobs.put(job.position(), job.retry(now));
            }
        }
    }

    /** @return true only when it is safe to retry readiness without having invoked the paste service. */
    private static boolean run(Job job, MinecraftServer server, Queue queue) {
        ServerLevel level = server.getLevel(job.position().dimension());
        ServerPlayer player = server.getPlayerList().getPlayer(job.playerId());
        BlockEntity expected = job.target().get();
        if (level == null || player == null || player.level() != level || expected == null || expected.isRemoved()
              || job.card().isEmpty() || !(job.card().getItem() instanceof ItemConfigurationCard)) {
            return false;
        }
        if (!level.hasChunkAt(job.position().pos())) {
            return true;
        }
        BlockEntity target = level.getBlockEntity(job.position().pos());
        if (target == null) {
            return true;
        }
        if (target != expected || target.getLevel() != level
              || target.getBlockState().getBlock() != job.completedState().getBlock()) {
            return false;
        }
        try {
            ConfigCardUpgradeHelper.pasteCardToTarget(player, target, Direction.UP, job.card(), false);
        } catch (RuntimeException exception) {
            if (!queue.reportedFailure) {
                queue.reportedFailure = true;
                MekConfigCardUpgradesMod.LOGGER.warn("BG2 delayed configuration paste failed; not retried (build {})", job.buildId(), exception);
            }
        }
        return false;
    }
}
