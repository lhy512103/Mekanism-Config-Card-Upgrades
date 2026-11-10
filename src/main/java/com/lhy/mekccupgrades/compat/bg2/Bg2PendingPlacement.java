package com.lhy.mekccupgrades.compat.bg2;

import java.lang.reflect.Field;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Bounded, server-scoped registration snapshots for the verified BG2 1.20.1 placement hooks. */
public final class Bg2PendingPlacement {
    public static final int MAX_PENDING = 4_096;
    private static final long REGISTRATION_TTL = 1_200;
    private static final int PRUNE_BUDGET = 128;

    public record Position(ResourceKey<Level> dimension, BlockPos pos) {
        public Position {
            pos = pos.immutable();
        }
    }

    public record Entry(UUID buildId, UUID playerId, ItemStack card, BlockState expectedState) {}
    private record Pending(Entry entry, boolean ambiguous, long registeredTick) {}

    // Values contain no level/server references; clear(server) is also called explicitly on stop.
    private static final Map<MinecraftServer, LinkedHashMap<Position, Pending>> SERVERS =
          Collections.synchronizedMap(new WeakHashMap<>());
    private static volatile Field statePosPosField;
    private static volatile Field statePosStateField;

    private Bg2PendingPlacement() {}

    public static void register(ServerLevel level, BlockPos pos, UUID buildId, UUID playerId, ItemStack card, BlockState expectedState) {
        if (buildId == null || expectedState == null || expectedState.isAir() || !expectedState.hasBlockEntity()) {
            return;
        }
        LinkedHashMap<Position, Pending> pending = SERVERS.computeIfAbsent(level.getServer(), ignored -> new LinkedHashMap<>());
        Position position = new Position(level.dimension(), pos);
        Pending previous = pending.get(position);
        // A new queued operation must not leave an older completed paste runnable at this position.
        Bg2PasteScheduler.cancel(level, pos);
        if (previous != null) {
            if (previous.ambiguous()) {
                return;
            }
            if (!previous.entry().buildId().equals(buildId) || !previous.entry().playerId().equals(playerId)
                  || !previous.entry().expectedState().equals(expectedState)) {
                // RenderBlockBE exposes no buildUUID. Do not guess which of two operations completed.
                // Keep the tombstone through completion callbacks, until expiry, rather than overwrite.
                pending.remove(position);
                pending.put(position, new Pending(previous.entry(), true, now(level.getServer())));
            }
            return; // Identical re-registration keeps the original card snapshot.
        }
        if (card.isEmpty() || pending.size() >= MAX_PENDING) {
            return; // Reject new work without evicting accepted work.
        }
        pending.put(position, new Pending(new Entry(buildId, playerId, card.copy(), expectedState), false, now(level.getServer())));
    }

    @Nullable
    public static Entry takeCompleted(ServerLevel level, BlockPos pos, @Nullable BlockState realBlock) {
        Map<Position, Pending> pending = SERVERS.get(level.getServer());
        if (pending == null) {
            return null;
        }
        Position position = new Position(level.dimension(), pos);
        Pending registration = pending.get(position);
        if (registration == null || registration.ambiguous()) {
            return null;
        }
        pending.remove(position);
        return realBlock != null && registration.entry().expectedState().equals(realBlock)
              && now(level.getServer()) - registration.registeredTick() <= REGISTRATION_TTL ? registration.entry() : null;
    }

    public static void pruneStale(MinecraftServer server) {
        LinkedHashMap<Position, Pending> pending = SERVERS.get(server);
        if (pending == null) {
            return;
        }
        long now = now(server);
        Iterator<Map.Entry<Position, Pending>> iterator = pending.entrySet().iterator();
        // Insertion order is timestamp order, including tombstones. No full-map scan each tick.
        for (int i = 0; i < PRUNE_BUDGET && iterator.hasNext(); i++) {
            if (now - iterator.next().getValue().registeredTick() <= REGISTRATION_TTL) {
                break;
            }
            iterator.remove();
        }
    }

    public static void clear(MinecraftServer server) {
        SERVERS.remove(server);
    }

    static long now(MinecraftServer server) {
        return server.overworld().getGameTime();
    }

    public static BlockPos resolveQueuedWorld(Object statePos, BlockPos anchor) throws ReflectiveOperationException {
        BlockPos stored = resolveStatePosition(statePos);
        if (anchor == null) {
            throw new IllegalArgumentException("Missing BG2 placement anchor");
        }
        return anchor.getX() == -999 && anchor.getY() == -999 && anchor.getZ() == -999
              ? stored.immutable() : stored.offset(anchor).immutable();
    }

    static BlockPos resolveStatePosition(Object statePos) throws ReflectiveOperationException {
        Field field = statePosPosField;
        if (field == null) {
            statePosPosField = field = statePos.getClass().getField("pos");
        }
        Object value = field.get(statePos);
        if (!(value instanceof BlockPos pos)) {
            throw new IllegalArgumentException("Missing BG2 state position");
        }
        return pos;
    }

    public static BlockState resolveState(Object statePos) throws ReflectiveOperationException {
        Field field = statePosStateField;
        if (field == null) {
            statePosStateField = field = statePos.getClass().getField("state");
        }
        return (BlockState) field.get(statePos);
    }
}
