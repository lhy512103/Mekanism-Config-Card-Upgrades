package com.lhy.mekccupgrades.compat.ae2;

import com.lhy.mekccupgrades.item.CardSlotBagItem;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

public final class Ae2MaterialBridge {
    private Ae2MaterialBridge() {
    }

    public static boolean isAvailable() {
        return Ae2Reflection.isAvailable();
    }

    public static boolean canBind(BlockEntity blockEntity) {
        return Ae2Reflection.isWirelessAccessPoint(blockEntity);
    }

    @Nullable
    public static Object getGrid(BlockEntity blockEntity) {
        return Ae2Reflection.getGridFromWirelessAccessPoint(blockEntity);
    }

    public static int countAccessible(Inventory inventory, ItemStack request, @Nullable BlockEntity boundWap) {
        if (request.isEmpty()) {
            return 0;
        }
        long total = countInPlayerInventory(inventory, candidate -> ItemStack.isSameItemSameTags(candidate, request));
        total += CardSlotBagItem.countStacksMatchingAllCardSlotBags(inventory, candidate -> ItemStack.isSameItemSameTags(candidate, request));
        if (boundWap != null) {
            total += Math.max(0, Math.min(Integer.MAX_VALUE, Ae2Reflection.countAvailable(Ae2Reflection.getGridFromWirelessAccessPoint(boundWap), request)));
        }
        return (int) Math.min(Integer.MAX_VALUE, total);
    }

    public static boolean consumeAccessible(Player player, ItemStack request, int amount, @Nullable BlockEntity boundWap) {
        if (amount <= 0) {
            return true;
        }
        int extracted = extractAccessible(player, request, amount, boundWap);
        if (extracted == amount) {
            return true;
        }
        refund(player, request.copyWithCount(extracted));
        return false;
    }

    /** Returns only the amount actually removed, never a simulated stock count. */
    public static int extractAccessible(Player player, ItemStack request, int amount, @Nullable BlockEntity boundWap) {
        if (request.isEmpty() || amount <= 0) {
            return 0;
        }
        int remaining = removeFromPlayerInventory(player.getInventory(), candidate -> ItemStack.isSameItemSameTags(candidate, request), amount);
        if (remaining > 0) {
            int bagCount = Math.min(remaining, CardSlotBagItem.countStacksMatchingAllCardSlotBags(player.getInventory(), candidate -> ItemStack.isSameItemSameTags(candidate, request)));
            if (bagCount > 0) {
                if (CardSlotBagItem.consumeFromBags(player.getInventory(), candidate -> ItemStack.isSameItemSameTags(candidate, request), bagCount)) {
                    remaining -= bagCount;
                }
            }
        }
        if (remaining > 0 && boundWap != null) {
            long extracted = Ae2Reflection.extract(player, boundWap, request, remaining);
            remaining -= (int) Math.max(0, Math.min(remaining, extracted));
        }
        player.getInventory().setChanged();
        return amount - remaining;
    }

    public static void refund(Player player, ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        ItemStack remainder = CardSlotBagItem.insertIntoBags(player.getInventory(), stack);
        Inventory inventory = player.getInventory();
        // Inventory.add discards overflow in creative mode; preserve refunds in every game mode.
        for (List<ItemStack> section : List.of(inventory.items, inventory.offhand)) {
            for (ItemStack existing : section) {
                if (!existing.isEmpty() && ItemStack.isSameItemSameTags(existing, remainder)) {
                    int moved = Math.min(remainder.getCount(), Math.max(0, existing.getMaxStackSize() - existing.getCount()));
                    existing.grow(moved);
                    remainder.shrink(moved);
                }
            }
        }
        for (List<ItemStack> section : List.of(inventory.items, inventory.offhand)) {
            for (int slot = 0; slot < section.size() && !remainder.isEmpty(); slot++) {
                if (section.get(slot).isEmpty()) {
                    int moved = Math.min(remainder.getCount(), remainder.getMaxStackSize());
                    section.set(slot, remainder.copyWithCount(moved));
                    remainder.shrink(moved);
                }
            }
        }
        if (!remainder.isEmpty()) {
            player.drop(remainder, false);
        }
        inventory.setChanged();
    }

    public static int countAccessible(Inventory inventory, Item item, @Nullable BlockEntity boundWap) {
        ItemStack request = new ItemStack(item);
        return countAccessible(inventory, request, boundWap);
    }

    public static int countAccessibleMatching(Inventory inventory, Predicate<ItemStack> matcher) {
        return countInPlayerInventory(inventory, matcher) + CardSlotBagItem.countStacksMatchingAllCardSlotBags(inventory, matcher);
    }

    public static int countAccessibleMatching(Inventory inventory, Predicate<ItemStack> matcher, @Nullable BlockEntity boundWap) {
        int local = countAccessibleMatching(inventory, matcher);
        if (boundWap == null) {
            return local;
        }
        if (local > 0) {
            return local;
        }
        for (Item item : net.minecraftforge.registries.ForgeRegistries.ITEMS.getValues()) {
            ItemStack candidate = new ItemStack(item);
            if (candidate.isEmpty() || !matcher.test(candidate)) {
                continue;
            }
            return local + (int) Math.min(Integer.MAX_VALUE, Ae2Reflection.countAvailable(Ae2Reflection.getGridFromWirelessAccessPoint(boundWap), candidate));
        }
        return local;
    }

    public static boolean consumeAccessibleMatching(Player player, Predicate<ItemStack> matcher, int amount, @Nullable BlockEntity boundWap) {
        if (amount <= 0) {
            return true;
        }
        int remaining = removeFromPlayerInventory(player.getInventory(), matcher, amount);
        if (remaining > 0) {
            int bagCount = Math.min(remaining, CardSlotBagItem.countStacksMatchingAllCardSlotBags(player.getInventory(), matcher));
            if (bagCount > 0) {
                CardSlotBagItem.consumeFromBags(player.getInventory(), matcher, bagCount);
                remaining -= bagCount;
            }
        }
        if (remaining > 0 && boundWap != null) {
            for (Item item : net.minecraftforge.registries.ForgeRegistries.ITEMS.getValues()) {
                ItemStack candidate = new ItemStack(item);
                if (candidate.isEmpty() || !matcher.test(candidate)) {
                    continue;
                }
                long extracted = Ae2Reflection.extract(player, boundWap, candidate, remaining);
                remaining -= (int) Math.min(Integer.MAX_VALUE, extracted);
                break;
            }
        }
        player.getInventory().setChanged();
        return remaining <= 0;
    }

    public static int removeMatchingPreferred(Inventory inventory, Predicate<ItemStack> matcher, int amount) {
        int remaining = removeFromPlayerInventory(inventory, matcher, amount);
        if (remaining > 0) {
            int bagCount = Math.min(remaining, CardSlotBagItem.countStacksMatchingAllCardSlotBags(inventory, matcher));
            if (bagCount > 0) {
                CardSlotBagItem.consumeFromBags(inventory, matcher, bagCount);
                remaining -= bagCount;
            }
        }
        inventory.setChanged();
        return remaining;
    }

    public static List<Ae2Request> findRequestsForMissing(Inventory inventory, List<ItemStack> requests, @Nullable BlockEntity boundWap) {
        List<Ae2Request> result = new ArrayList<>();
        if (boundWap == null) {
            return result;
        }
        Object grid = Ae2Reflection.getGridFromWirelessAccessPoint(boundWap);
        if (grid == null) {
            return result;
        }
        for (ItemStack request : requests) {
            if (request.isEmpty()) {
                continue;
            }
            int local = countInPlayerInventory(inventory, candidate -> ItemStack.isSameItemSameTags(candidate, request))
                  + CardSlotBagItem.countStacksMatchingAllCardSlotBags(inventory, candidate -> ItemStack.isSameItemSameTags(candidate, request));
            int missing = request.getCount() - local;
            if (missing <= 0) {
                continue;
            }
            long available = Ae2Reflection.countAvailable(grid, request);
            if (available >= missing) {
                continue;
            }
            boolean craftable = Ae2Reflection.isCraftable(grid, request);
            result.add(new Ae2Request(request.copyWithCount(missing), missing, craftable));
        }
        return result;
    }

    public static boolean openCraftingRequest(ServerPlayer player, @Nullable BlockEntity boundWap, ItemStack request, int amount) {
        if (boundWap == null || amount <= 0) {
            return false;
        }
        Object grid = Ae2Reflection.getGridFromWirelessAccessPoint(boundWap);
        if (grid == null || !Ae2Reflection.isCraftable(grid, request)) {
            return false;
        }
        return Ae2Reflection.openCraftAmount(player, boundWap, request, amount);
    }

    private static int countInPlayerInventory(Inventory inventory, Predicate<ItemStack> matcher) {
        int total = 0;
        for (List<ItemStack> section : List.of(inventory.items, inventory.offhand)) {
            for (ItemStack stack : section) {
                if (!stack.isEmpty() && matcher.test(stack)) {
                    total += stack.getCount();
                }
            }
        }
        return total;
    }

    private static int removeFromPlayerInventory(Inventory inventory, Predicate<ItemStack> matcher, int amount) {
        int remaining = amount;
        for (List<ItemStack> section : List.of(inventory.items, inventory.offhand)) {
            for (ItemStack stack : section) {
                if (remaining <= 0) {
                    return 0;
                }
                if (!stack.isEmpty() && matcher.test(stack)) {
                    int toShrink = Math.min(stack.getCount(), remaining);
                    stack.shrink(toShrink);
                    remaining -= toShrink;
                }
            }
        }
        return remaining;
    }
}
