package com.direwolf20.buildinggadgets2.common.events;

import java.util.ArrayList;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Compile-only stub fragment (BuildType + list fields referenced by reflection). */
@SuppressWarnings("unused")
public final class ServerBuildList {
    public enum BuildType {
        BUILD,
        EXCHANGE,
        DESTROY,
        UNDO_DESTROY,
        CUT
    }

    public Level level;
    public ArrayList<?> statePosList;
    public UUID playerUUID;
    public ItemStack gadget;
    public ServerBuildList.BuildType buildType;
    public BlockPos lookingAt;
}
