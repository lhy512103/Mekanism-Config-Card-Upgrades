package com.direwolf20.buildinggadgets2.util.datatypes;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Compile-only stub for Mek Config Card Upgrades mixins (never shipped). */
public final class StatePos {
    public BlockPos pos;

    public BlockState state;

    public StatePos(BlockState state, BlockPos pos) {
        this.state = state;
        this.pos = pos;
    }
}
