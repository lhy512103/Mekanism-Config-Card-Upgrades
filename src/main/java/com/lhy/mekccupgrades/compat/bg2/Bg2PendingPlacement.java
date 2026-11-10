package com.lhy.mekccupgrades.compat.bg2;

import java.lang.reflect.Field;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Remembers BG2 previews scheduled at world positions until {@link com.direwolf20.buildinggadgets2.common.blockentities.RenderBlockBE}
 * finishes swapping in the destination block ({@code buildMap} drops earlier once the placement queue drains).
 */
public final class Bg2PendingPlacement {
    /** {@code Player} owning the gadgets + deferral tweak for {@code EXCHANGE} */
    public record Entry(UUID playerId, boolean exchange, long createdGameTick) {}

    private static final Map<String, Entry> ACTIVE = new ConcurrentHashMap<>();
    private static volatile Field statePosPosField;

    private Bg2PendingPlacement() {
    }

    public static void register(ServerLevel level, BlockPos worldPosImmutable, UUID playerId, boolean exchangePhase) {
        ACTIVE.put(key(level.dimension(), worldPosImmutable),
              new Entry(playerId, exchangePhase, level.getGameTime()));
    }

    @Nullable
    public static Entry take(ResourceKey<Level> dimension, BlockPos worldPos) {
        return ACTIVE.remove(key(dimension, worldPos));
    }

    /** Expire orphaned registrations — safety if {@code RenderBlockBE} swaps get cancelled mid-animation */
    public static void pruneStale(MinecraftServer server) {
        long pivot = server.overworld().getGameTime();
        Iterator<Map.Entry<String, Entry>> iterator = ACTIVE.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<String, Entry> next = iterator.next();
            Entry value = next.getValue();
            if (pivot - value.createdGameTick > 400L) {
                iterator.remove();
            }
        }
    }

    public static BlockPos resolveQueuedWorld(Object bg2StatePos, BlockPos anchor) throws ReflectiveOperationException {
        BlockPos stored = resolveStatePosition(bg2StatePos);
        return isGadgetNullAnchor(anchor) ? stored.immutable() : stored.offset(anchor).immutable();
    }

    /** BG2 sentinel when positions are absolute world coords (GadgetExchanger exchange path). */
    private static boolean isGadgetNullAnchor(BlockPos anchor) {
        return anchor != null && anchor.getX() == -999 && anchor.getY() == -999 && anchor.getZ() == -999;
    }

    static BlockPos resolveStatePosition(Object bg2StatePos) throws ReflectiveOperationException {
        Field f = resolveStatePosField();
        BlockPos stored = (BlockPos) f.get(bg2StatePos);
        return stored != null ? stored : BlockPos.ZERO;
    }

    private static Field resolveStatePosField() throws ClassNotFoundException, NoSuchFieldException {
        Field local = statePosPosField;
        if (local == null) {
            synchronized (Bg2PendingPlacement.class) {
                local = statePosPosField;
                if (local == null) {
                    Class<?> clazz = Class.forName("com.direwolf20.buildinggadgets2.util.datatypes.StatePos");
                    statePosPosField = clazz.getField("pos");
                    local = statePosPosField;
                }
            }
        }
        return local;
    }

    private static String key(ResourceKey<Level> dimension, BlockPos pos) {
        return dimension.location() + "/" + pos.asLong();
    }
}
