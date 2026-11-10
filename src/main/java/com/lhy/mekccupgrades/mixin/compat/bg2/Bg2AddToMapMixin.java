package com.lhy.mekccupgrades.mixin.compat.bg2;

import com.direwolf20.buildinggadgets2.common.events.ServerBuildList;
import com.direwolf20.buildinggadgets2.common.events.ServerTickHandler;
import com.direwolf20.buildinggadgets2.util.datatypes.StatePos;
import com.lhy.mekccupgrades.ConfigCardUpgradeHelper;
import com.lhy.mekccupgrades.compat.BuildingGadgets2Compat;
import com.lhy.mekccupgrades.compat.bg2.Bg2PendingPlacement;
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

/** Captures the card at registration, not after the player may have switched their held items. */
@Mixin(value = ServerTickHandler.class, remap = false)
abstract class Bg2AddToMapMixin {
    private static final String SIG =
          "(Ljava/util/UUID;Lcom/direwolf20/buildinggadgets2/util/datatypes/StatePos;Lnet/minecraft/world/level/Level;BLnet/minecraft/world/entity/player/Player;ZZ"
                + "Lnet/minecraft/world/item/ItemStack;Lcom/direwolf20/buildinggadgets2/common/events/ServerBuildList$BuildType;ZLnet/minecraft/core/BlockPos;)V";

    @Inject(method = "addToMap" + SIG, at = @At("TAIL"))
    private static void mekcc$rememberPendingCardPaste(UUID buildUuid, StatePos statePos, Level level, byte rb,
          Player player, boolean needItems, boolean returnItems, ItemStack gadgetStack, ServerBuildList.BuildType buildType,
          boolean dropContents, BlockPos anchor, CallbackInfo ci) {
        if (!BuildingGadgets2Compat.isLoaded() || statePos == null || !BuildingGadgets2Compat.isPlacementGadgetStack(gadgetStack)
              || !(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer)
              || serverPlayer.level() != serverLevel) {
            return;
        }
        if (buildType != ServerBuildList.BuildType.BUILD && buildType != ServerBuildList.BuildType.EXCHANGE) {
            return;
        }
        ItemStack off = serverPlayer.getOffhandItem();
        ItemStack card = off.getItem() instanceof ItemConfigurationCard
              && (ConfigCardUpgradeHelper.isClearMode(off) || ConfigCardUpgradeHelper.hasCardData(off)) ? off : ItemStack.EMPTY;
        try {
            BlockPos world = Bg2PendingPlacement.resolveQueuedWorld(statePos, anchor);
            // Even unconfigured placement must invalidate a conflicting previously registered operation.
            Bg2PendingPlacement.register(serverLevel, world, buildUuid, serverPlayer.getUUID(), card, Bg2PendingPlacement.resolveState(statePos));
        } catch (ReflectiveOperationException | IllegalArgumentException ignored) {
            // A different BG2 internal layout is unsupported; do not guess a position or target state.
        }
    }
}
