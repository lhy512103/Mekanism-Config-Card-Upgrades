package com.lhy.mekccupgrades.compat;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;
import org.jetbrains.annotations.Nullable;

/**
 * Optional integration when {@code buildinggadgets2} is present; avoids a compile dependency on BG2.
 */
public final class BuildingGadgets2Compat {
    private static final String MOD_ID = "buildinggadgets2";

    private BuildingGadgets2Compat() {
    }

    public static boolean isLoaded() {
        return ModList.get().isLoaded(MOD_ID);
    }

    /** Types that paste or place blocks across an area (excludes destruction-only tools). */
    public static boolean isPlacementGadgetStack(@Nullable ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return switch (stack.getItem().getClass().getSimpleName()) {
            case "GadgetBuilding", "GadgetCopyPaste", "GadgetCutPaste", "GadgetExchanger" -> true;
            default -> false;
        };
    }

    public static boolean gadgetMatchesHeldMainHand(Player player, ItemStack gadgetFromBuildList) {
        ItemStack main = player.getMainHandItem();
        return isPlacementGadgetStack(main) && ItemStack.isSameItem(main, gadgetFromBuildList);
    }
}
