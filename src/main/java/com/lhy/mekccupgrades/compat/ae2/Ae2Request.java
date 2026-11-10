package com.lhy.mekccupgrades.compat.ae2;

import net.minecraft.world.item.ItemStack;

public record Ae2Request(ItemStack requestedStack, int amount, boolean craftable) {
}
