package com.lhy.mekccupgrades.security;

import java.util.Map;
import java.util.WeakHashMap;
import mekanism.api.security.ISecurityUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Shared server-side checks; all callers run on the server thread. */
public final class OperationGuard {
    private static final Map<ServerPlayer, Long> LAST_ACTION = new WeakHashMap<>();
    private static final Map<ServerPlayer, Long> LAST_BATCH = new WeakHashMap<>();

    private OperationGuard() {
    }

    public static boolean acceptRequest(ServerPlayer player, boolean batch) {
        if (player.isSpectator() || !player.mayBuild()) {
            return false;
        }
        long tick = player.level().getGameTime();
        Map<ServerPlayer, Long> requests = batch ? LAST_BATCH : LAST_ACTION;
        Long previous = requests.get(player);
        if (previous != null && tick >= previous && tick - previous < (batch ? 20 : 2)) {
            return false;
        }
        requests.put(player, tick);
        return true;
    }

    public static boolean canUsePosition(Player player, BlockPos pos, boolean direct) {
        if (!(player instanceof ServerPlayer serverPlayer) || player.isSpectator() || !player.mayBuild()) {
            return false;
        }
        var level = serverPlayer.serverLevel();
        if (level.isOutsideBuildHeight(pos) || !level.hasChunkAt(pos) || !level.mayInteract(player, pos)) {
            return false;
        }
        if (direct) {
            return player.canReach(pos, 1);
        }
        return pos.distToCenterSqr(player.getX(), player.getY(), player.getZ()) <= OperationLimits.MAX_DISTANCE * OperationLimits.MAX_DISTANCE;
    }

    public static boolean canUseTarget(Player player, BlockEntity tile, boolean direct) {
        return tile != null && !tile.isRemoved() && tile.getLevel() == player.level()
              && canUsePosition(player, tile.getBlockPos(), direct)
              && ISecurityUtils.INSTANCE.canAccessOrDisplayError(player, tile);
    }
}
