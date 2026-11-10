package com.direwolf20.buildinggadgets2.common.blockentities;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Compile-only stub — real block entity from BuildingGadgets2. */
@SuppressWarnings("unused")
public class RenderBlockBE extends BlockEntity {
    public RenderBlockBE(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public void setRealBlock(BlockState realBlock) {
        throw new UnsupportedOperationException("compile stub");
    }
}
