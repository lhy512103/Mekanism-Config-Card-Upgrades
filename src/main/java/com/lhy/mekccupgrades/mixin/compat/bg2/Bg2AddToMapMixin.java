package com.lhy.mekccupgrades.mixin.compat.bg2;

import com.direwolf20.buildinggadgets2.common.events.ServerBuildList;
import com.direwolf20.buildinggadgets2.common.events.ServerTickHandler;
import com.direwolf20.buildinggadgets2.util.datatypes.StatePos;
import com.lhy.mekccupgrades.ConfigCardUpgradeHelper;
import com.lhy.mekccupgrades.compat.BuildingGadgets2Compat;
import com.lhy.mekccupgrades.compat.bg2.Bg2PendingPlacement;
import java.lang.ReflectiveOperationException;
import java.util.UUID;
import mekanism.common.item.ItemConfigurationCard;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * When BG queues a construction preview tile, stash the Mek configuration-card linkage for that world coordinate.
 */
@Mixin(value = ServerTickHandler.class, remap = false)
abstract class Bg2AddToMapMixin {

    private static final String SIG =
          "(Ljava/util/UUID;Lcom/direwolf20/buildinggadgets2/util/datatypes/StatePos;Lnet/minecraft/world/level/Level;BLnet/minecraft/world/entity/player/Player;ZZ"
                + "Lnet/minecraft/world/item/ItemStack;Lcom/direwolf20/buildinggadgets2/common/events/ServerBuildList$BuildType;ZLnet/minecraft/core/BlockPos;)V";

    @Inject(method = "addToMap" + SIG, at = @At("TAIL"))
    private static void mekcc$rememberPendingCardPaste(UUID ignoredBuildUuid, StatePos statePos, Level level, byte rb,
          Player player, boolean needItems, boolean returnItems, ItemStack gadgetStack, ServerBuildList.BuildType buildType,
          boolean dropContents, BlockPos anchor, CallbackInfo ci) {
        if (!BuildingGadgets2Compat.isLoaded() || statePos == null || level.isClientSide() || gadgetStack == null) {
            return;
        }
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        ItemStack heldMain = serverPlayer.getMainHandItem();
        if (!BuildingGadgets2Compat.isPlacementGadgetStack(heldMain) || !ItemStack.isSameItem(heldMain, gadgetStack)) {
            return;
        }
        ItemStack off = serverPlayer.getOffhandItem();
        if (!(off.getItem() instanceof ItemConfigurationCard)) {
            return;
        }
        if (!(ConfigCardUpgradeHelper.isClearMode(off) || ConfigCardUpgradeHelper.hasCardData(off))) {
            return;
        }
        if (buildType != ServerBuildList.BuildType.BUILD && buildType != ServerBuildList.BuildType.EXCHANGE) {
            return;
        }
        try {
            BlockPos world = Bg2PendingPlacement.resolveQueuedWorld(statePos, anchor);
            Bg2PendingPlacement.register(serverLevel, world, serverPlayer.getUUID(), buildType == ServerBuildList.BuildType.EXCHANGE);
        } catch (ReflectiveOperationException ignored) {
        }
    }
}
