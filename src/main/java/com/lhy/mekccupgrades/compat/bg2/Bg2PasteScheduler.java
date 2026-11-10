package com.lhy.mekccupgrades.compat.bg2;

import com.lhy.mekccupgrades.ConfigCardUpgradeHelper;
import com.lhy.mekccupgrades.compat.BuildingGadgets2Compat;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import mekanism.common.item.ItemConfigurationCard;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.fml.ModList;

/**
 * Defers Mek configuration-card paste until after BG2's {@code RenderBlock} placeholder becomes a real tile.
 */
public final class Bg2PasteScheduler {

    private record Job(ResourceKey<Level> dimension, BlockPos pos, long runAtGameTime, UUID playerId, ItemStack card) {

    }

    private static final Map<String, Job> PENDING = new ConcurrentHashMap<>();

    private Bg2PasteScheduler() {
    }

    public static void onServerTickEnd(MinecraftServer server) {
        Bg2PendingPlacement.pruneStale(server);
        tick(server);
    }

    /**
     * When BG swaps the destination block entity in, enqueue a deferred paste keyed by pending placement records.
     */
    public static void enqueueAfterGadgetPlace(ServerLevel level, BlockEntity tileHint, BlockState realBlock) {
        if (!ModList.get().isLoaded("buildinggadgets2") || realBlock == null || realBlock.isAir()) {
            return;
        }
        BlockPos pos = tileHint == null ? null : tileHint.getBlockPos();
        if (pos == null) {
            return;
        }
        Bg2PendingPlacement.Entry entry = Bg2PendingPlacement.take(level.dimension(), pos);
        if (entry == null) {
            return;
        }
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(entry.playerId());
        if (player == null) {
            return;
        }
        ItemStack card = player.getOffhandItem().copy();
        if (!(card.getItem() instanceof ItemConfigurationCard)
              || !(ConfigCardUpgradeHelper.isClearMode(card) || ConfigCardUpgradeHelper.hasCardData(card))) {
            return;
        }
        ItemStack mh = player.getMainHandItem();
        if (!BuildingGadgets2Compat.isPlacementGadgetStack(mh)) {
            return;
        }
        int delay = entry.exchange() ? 45 : 28;
        schedule(level, pos.immutable(), delay, player, card);
    }

    static void schedule(ServerLevel level, BlockPos worldPos, int delayTicks, ServerPlayer player, ItemStack configurationCardCopy) {
        if (!ModList.get().isLoaded("buildinggadgets2") || delayTicks <= 0) {
            return;
        }
        String k = key(level.dimension(), worldPos);
        long runAt = level.getGameTime() + delayTicks;
        ItemStack card = configurationCardCopy.copy();
        Job job = new Job(level.dimension(), worldPos.immutable(), runAt, player.getUUID(), card);
        PENDING.merge(k, job, (existing, neu) -> existing.runAtGameTime >= neu.runAtGameTime ? existing : neu);
    }

    static void tick(MinecraftServer server) {
        if (PENDING.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<String, Job>> iterator = PENDING.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<String, Job> entry = iterator.next();
            Job job = entry.getValue();
            ServerLevel level = server.getLevel(job.dimension());
            if (level == null || level.getGameTime() < job.runAtGameTime) {
                continue;
            }
            iterator.remove();
            run(job, server, level);
        }
    }

    private static void run(Job job, MinecraftServer server, ServerLevel level) {
        ServerPlayer player = server.getPlayerList().getPlayer(job.playerId);
        ItemStack card = job.card;
        if (player == null || card.isEmpty() || !(card.getItem() instanceof ItemConfigurationCard)) {
            return;
        }
        if (!BuildingGadgets2Compat.isPlacementGadgetStack(player.getMainHandItem())) {
            return;
        }
        BlockEntity tile = level.getBlockEntity(job.pos);
        if (tile == null) {
            return;
        }
        try {
            ConfigCardUpgradeHelper.pasteCardToTarget(player, tile, Direction.UP, card, false);
        } catch (Throwable ignored) {
        }
    }

    private static String key(ResourceKey<Level> dim, BlockPos pos) {
        return dim.location() + "/" + pos.asLong();
    }
}
