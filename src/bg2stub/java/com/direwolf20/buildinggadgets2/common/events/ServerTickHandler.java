package com.direwolf20.buildinggadgets2.common.events;

import com.direwolf20.buildinggadgets2.util.datatypes.StatePos;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Compile-only stub — real class provided by BuildingGadgets2 at runtime. */
@SuppressWarnings("unused")
public final class ServerTickHandler {
    private ServerTickHandler() {
    }

    public static void addToMap(UUID buildUUID, StatePos statePos, Level level, byte renderType, Player player,
          boolean neededItems, boolean returnItems, ItemStack gadget, ServerBuildList.BuildType buildType, boolean dropContents,
          BlockPos lookingAt) {
    }
}
