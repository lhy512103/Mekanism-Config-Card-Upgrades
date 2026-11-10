package com.lhy.mekccupgrades.compat.ae2;

import com.lhy.mekccupgrades.item.CardSlotBagItem;
import com.lhy.mekccupgrades.registration.ModItems;
import net.minecraftforge.fml.ModList;

public final class Ae2GridLinkableCompat {
    private static boolean initialized;

    private Ae2GridLinkableCompat() {
    }

    public static void init() {
        if (initialized) {
            return;
        }
        if (!ModList.get().isLoaded(Ae2Reflection.MOD_ID)) {
            return;
        }
        initialized = Ae2Reflection.registerGridLinkable(ModItems.CARD_SLOT_BAG.get(), new Ae2Reflection.LinkOperations() {
            @Override
            public boolean canLink(net.minecraft.world.item.ItemStack stack) {
                return CardSlotBagItem.isBag(stack);
            }

            @Override
            public void link(net.minecraft.world.item.ItemStack stack, net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension,
                    net.minecraft.core.BlockPos pos) {
                CardSlotBagItem.bindWirelessAccessPoint(stack, dimension, pos);
            }

            @Override
            public void unlink(net.minecraft.world.item.ItemStack stack) {
                CardSlotBagItem.clearWirelessAccessPointBinding(stack);
            }
        });
    }
}
