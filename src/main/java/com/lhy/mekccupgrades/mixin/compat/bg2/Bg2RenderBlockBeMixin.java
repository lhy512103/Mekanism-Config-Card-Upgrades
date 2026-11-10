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

/** Official BG2 1.20.1 setRealBlock TAIL follows both state replacement and block-entity NBT restoration. */
@Mixin(value = RenderBlockBE.class, remap = false)
abstract class Bg2RenderBlockBeMixin {
    @Inject(method = "setRealBlock", at = @At("TAIL"))
    private void mekcc$configCardAfterGadgetPlace(BlockState realBlock, CallbackInfo ci) {
        BlockEntity preview = (BlockEntity) (Object) this;
        if (preview.getLevel() instanceof ServerLevel level) {
            // Pass the old preview, so the scheduler can distinguish it from the completed target.
            Bg2PasteScheduler.enqueueAfterGadgetPlace(level, preview, realBlock);
        }
    }
}
