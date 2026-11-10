# Compiles the REAL production bridge, not a copied implementation.
# Dependencies below are deliberately small test doubles, not game integration tests.
[CmdletBinding()]
param()
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
$temp = Join-Path ([System.IO.Path]::GetTempPath()) ('mekcc-bridge-contract-' + [guid]::NewGuid().ToString('N'))
$classes = Join-Path $temp 'classes'
New-Item -ItemType Directory -Path $classes -Force | Out-Null
$stubs = @{
'org/jetbrains/annotations/Nullable.java' = @'
package org.jetbrains.annotations;
public @interface Nullable {}
'@
'net/minecraft/world/item/Item.java' = @'
package net.minecraft.world.item;
public final class Item {
    public final String name;
    public final int maxStack;
    public Item(String name) { this(name, 64); }
    public Item(String name, int maxStack) { this.name = name; this.maxStack = maxStack; }
}
'@
'net/minecraft/world/item/ItemStack.java' = @'
package net.minecraft.world.item;
import java.util.Objects;
public final class ItemStack {
    public static final ItemStack EMPTY = new ItemStack(null, 0);
    private final Item item;
    private int count;
    // A value-based stand-in for NBT equality; NOT a CompoundTag implementation.
    public String tag;
    public ItemStack(Item item) { this(item, 1); }
    public ItemStack(Item item, int count) { this.item = item; this.count = count; }
    public boolean isEmpty() { return item == null || count <= 0; }
    public Item getItem() { return item; }
    public int getCount() { return isEmpty() ? 0 : count; }
    public int getMaxStackSize() { return item == null ? 64 : item.maxStack; }
    public void setCount(int amount) { if (this != EMPTY) count = amount; }
    public void shrink(int amount) { setCount(count - amount); }
    public void grow(int amount) { setCount(count + amount); }
    public ItemStack copy() { return copyWithCount(getCount()); }
    public ItemStack copyWithCount(int amount) {
        if (isEmpty()) return EMPTY;
        ItemStack result = new ItemStack(item, amount); result.tag = tag; return result;
    }
    public static boolean isSameItemSameTags(ItemStack a, ItemStack b) {
        if (a.isEmpty() || b.isEmpty()) return a.isEmpty() && b.isEmpty();
        return a.item == b.item && Objects.equals(a.tag, b.tag);
    }
}
'@
'net/minecraft/world/entity/player/Inventory.java' = @'
package net.minecraft.world.entity.player;
import java.util.*;
import net.minecraft.world.item.ItemStack;
public final class Inventory {
    public final Player player;
    public final List<ItemStack> items = new ArrayList<>(Collections.nCopies(3, ItemStack.EMPTY));
    public final List<ItemStack> offhand = new ArrayList<>(Collections.nCopies(1, ItemStack.EMPTY));
    public final List<ItemStack> bags = new ArrayList<>();
    public int changed;
    public boolean rejectBagExtraction;
    public Inventory(Player player) { this.player = player; }
    public void setChanged() { changed++; }
    // Models the relevant vanilla behavior: add does NOT fill an empty offhand,
    // and creative overflow is consumed, not returned for dropping.
    public boolean add(ItemStack stack) {
        int before = stack.getCount();
        for (List<ItemStack> section : List.of(items, offhand)) {
            for (ItemStack slot : section) {
                if (!slot.isEmpty() && ItemStack.isSameItemSameTags(slot, stack)) {
                    int n = Math.min(stack.getCount(), Math.max(0, slot.getMaxStackSize() - slot.getCount()));
                    slot.grow(n); stack.shrink(n);
                }
            }
        }
        for (int i = 0; i < items.size() && !stack.isEmpty(); i++) {
            if (items.get(i).isEmpty()) {
                int n = Math.min(stack.getCount(), stack.getMaxStackSize());
                items.set(i, stack.copyWithCount(n)); stack.shrink(n);
            }
        }
        if (!stack.isEmpty() && player.getAbilities().instabuild) stack.setCount(0);
        return stack.getCount() < before;
    }
}
'@
'net/minecraft/world/entity/player/Player.java' = @'
package net.minecraft.world.entity.player;
import java.util.*;
import net.minecraft.world.item.ItemStack;
public class Player {
    public static final class Abilities { public boolean instabuild; }
    private final Abilities abilities = new Abilities();
    private final Inventory inventory = new Inventory(this);
    public final List<ItemStack> drops = new ArrayList<>();
    public Inventory getInventory() { return inventory; }
    public Abilities getAbilities() { return abilities; }
    public void drop(ItemStack stack, boolean random) { drops.add(stack.copy()); }
}
'@
'net/minecraft/server/level/ServerPlayer.java' = @'
package net.minecraft.server.level;
public final class ServerPlayer extends net.minecraft.world.entity.player.Player {}
'@
'net/minecraft/world/level/block/entity/BlockEntity.java' = @'
package net.minecraft.world.level.block.entity;
public final class BlockEntity {}
'@
'net/minecraftforge/registries/ForgeRegistries.java' = @'
package net.minecraftforge.registries;
import java.util.*;
import net.minecraft.world.item.Item;
public final class ForgeRegistries {
    public static final Registry ITEMS = new Registry();
    public static final class Registry {
        public final List<Item> values = new ArrayList<>();
        public Collection<Item> getValues() { return values; }
    }
}
'@
'com/lhy/mekccupgrades/item/CardSlotBagItem.java' = @'
package com.lhy.mekccupgrades.item;
import java.util.function.Predicate;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
public final class CardSlotBagItem {
    public static int countStacksMatchingAllCardSlotBags(Inventory inv, Predicate<ItemStack> matcher) {
        return inv.bags.stream().filter(s -> !s.isEmpty() && matcher.test(s)).mapToInt(ItemStack::getCount).sum();
    }
    public static boolean consumeFromBags(Inventory inv, Predicate<ItemStack> matcher, int amount) {
        if (inv.rejectBagExtraction || countStacksMatchingAllCardSlotBags(inv, matcher) < amount) return false;
        int left = amount;
        for (ItemStack slot : inv.bags) {
            if (!slot.isEmpty() && matcher.test(slot)) {
                int n = Math.min(left, slot.getCount()); slot.shrink(n); left -= n;
            }
        }
        return left == 0;
    }
    public static ItemStack insertIntoBags(Inventory inv, ItemStack stack) {
        ItemStack left = stack.copy();
        for (int i = 0; i < inv.bags.size() && !left.isEmpty(); i++) {
            ItemStack slot = inv.bags.get(i);
            if (slot.isEmpty()) {
                int n = Math.min(left.getCount(), left.getMaxStackSize());
                inv.bags.set(i, left.copyWithCount(n)); left.shrink(n);
            } else if (ItemStack.isSameItemSameTags(slot, left)) {
                int n = Math.min(left.getCount(), Math.max(0, slot.getMaxStackSize() - slot.getCount()));
                slot.grow(n); left.shrink(n);
            }
        }
        return left;
    }
}
'@
'com/lhy/mekccupgrades/compat/ae2/Ae2Reflection.java' = @'
package com.lhy.mekccupgrades.compat.ae2;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
public final class Ae2Reflection {
    public static long advertised, stock, extractionLimit, extracted;
    public static boolean negativeResponse;
    public static void reset() { advertised = stock = extracted = 0; extractionLimit = Long.MAX_VALUE; negativeResponse = false; }
    public static boolean isAvailable() { return true; }
    public static boolean isWirelessAccessPoint(Object wap) { return wap != null; }
    public static Object getGridFromWirelessAccessPoint(Object wap) { return wap; }
    public static long countAvailable(Object grid, ItemStack request) { return advertised; }
    public static long extract(Player player, Object wap, ItemStack request, long amount) {
        if (negativeResponse) return -1;
        long n = Math.min(amount, Math.min(stock, extractionLimit)); stock -= n; extracted += n; return n;
    }
    public static boolean isCraftable(Object grid, ItemStack request) { return false; }
    public static boolean openCraftAmount(Player player, Object wap, ItemStack request, int amount) { return false; }
}
'@
}
foreach ($entry in $stubs.GetEnumerator()) {
    $file = Join-Path $temp $entry.Key
    New-Item -ItemType Directory -Path (Split-Path $file) -Force | Out-Null
    [System.IO.File]::WriteAllText($file, $entry.Value)
}
$bridge = Join-Path $root 'src/main/java/com/lhy/mekccupgrades/compat/ae2/Ae2MaterialBridge.java'
$request = Join-Path $root 'src/main/java/com/lhy/mekccupgrades/compat/ae2/Ae2Request.java'
$test = Join-Path $PSScriptRoot 'Ae2BridgeContractTest.java'
$before = (Get-FileHash $bridge -Algorithm SHA256).Hash
$sources = @($stubs.Keys | ForEach-Object { Join-Path $temp $_ }) + @($bridge, $request, $test)
Write-Host "Production bridge SHA256: $before"
Write-Host "Isolated output: $temp"
& javac --release 17 -encoding UTF-8 -d $classes @sources
if ($LASTEXITCODE -ne 0) { throw "Contract test compilation failed ($LASTEXITCODE)" }
& java -ea -cp $classes com.lhy.mekccupgrades.compat.ae2.Ae2BridgeContractTest
if ($LASTEXITCODE -ne 0) { throw "Contract test execution failed ($LASTEXITCODE)" }
if ((Get-FileHash $bridge -Algorithm SHA256).Hash -ne $before) { throw 'Production bridge changed during the test; rerun on a frozen source.' }
Write-Host 'PASS: production source unchanged; no Gradle/game build performed.'
# Keep uniquely named temporary artifacts for diagnosis; nothing in the workspace is deleted.
