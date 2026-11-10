package com.lhy.mekccupgrades.mixin.compat.bg2;

import com.direwolf20.buildinggadgets2.common.blockentities.RenderBlockBE;
import com.lhy.mekccupgrades.compat.bg2.Bg2PasteScheduler;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * After BG2 materialises the destination block entity, enqueue a deferred Mek paste (off-hand configuration card).
 */
@Mixin(value = RenderBlockBE.class, remap = false)
abstract class Bg2RenderBlockBeMixin {

    @Inject(method = "setRealBlock", at = @At("TAIL"))
    private void mekcc$configCardAfterGadgetPlace(BlockState realBlock, CallbackInfo ci) {
        BlockEntity self = (BlockEntity) (Object) this;
        if (self == null || self.getLevel() == null || self.getLevel().isClientSide()) {
            return;
        }
        if (!(self.getLevel() instanceof ServerLevel serverLevel)) {
            return;
        }
        BlockEntity refreshed = serverLevel.getBlockEntity(self.getBlockPos());
        Bg2PasteScheduler.enqueueAfterGadgetPlace(serverLevel, refreshed != null ? refreshed : self, realBlock);
    }
}
