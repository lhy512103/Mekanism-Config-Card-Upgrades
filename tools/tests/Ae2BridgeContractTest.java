package com.lhy.mekccupgrades.compat.ae2;

import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Executes production Ae2MaterialBridge methods against isolated dependency doubles. */
public final class Ae2BridgeContractTest {
    private static final Item UPGRADE = new Item("upgrade");
    private static final Item FILLER = new Item("filler");
    private static final BlockEntity WAP = new BlockEntity();
    private static int passed;

    public static void main(String[] args) {
        run("partial extract returns actual amount, not advertised stock", () -> {
            Player p = player(2, 3);
            Ae2Reflection.advertised = 100;
            Ae2Reflection.stock = 1;
            eq(105, Ae2MaterialBridge.countAccessible(p.getInventory(), stack(1), WAP), "advertised total");
            eq(6, Ae2MaterialBridge.extractAccessible(p, stack(8), 8, WAP), "actual extracted");
            eq(0, owned(p), "all actual resources removed");
            eq(1, Ae2Reflection.extracted, "AE actual extraction");
        });
        run("partial consume rolls back all extracted sources exactly once", () -> {
            Player p = player(2, 3);
            Ae2Reflection.advertised = 100;
            Ae2Reflection.stock = 1;
            long before = owned(p);
            check(!Ae2MaterialBridge.consumeAccessible(p, stack(8), 8, WAP), "must fail");
            eq(before, owned(p), "inventory+bags+ME+drops conserved");
            eq(6, local(p), "AE extraction returned to local storage, not fabricated");
            check(p.getInventory().changed > 0, "inventory marked changed");
        });
        run("successful consume extracts from main offhand bags and AE", () -> {
            Player p = player(2, 3);
            p.getInventory().offhand.set(0, stack(1));
            Ae2Reflection.stock = Ae2Reflection.advertised = 2;
            check(Ae2MaterialBridge.consumeAccessible(p, stack(8), 8, WAP), "must succeed");
            eq(0, owned(p), "eight resources removed");
            eq(0, p.drops.size(), "success does not refund");
        });
        run("AE permission or power failure cannot manufacture upgrades", () -> {
            Player p = player(0, 0);
            Ae2Reflection.advertised = 500;
            Ae2Reflection.stock = 500;
            Ae2Reflection.extractionLimit = 0;
            eq(0, Ae2MaterialBridge.extractAccessible(p, stack(8), 8, WAP), "actual zero");
            check(!Ae2MaterialBridge.consumeAccessible(p, stack(8), 8, WAP), "consume fails");
            eq(500, owned(p), "ME untouched and no phantom refund");
            eq(0, local(p), "no generated items");
        });
        run("NBT mismatch is neither counted nor consumed", () -> {
            Player p = player(0, 0);
            p.getInventory().items.set(0, tagged(4, "custom-name"));
            p.getInventory().items.set(1, stack(2));
            p.getInventory().bags.add(tagged(3, "custom-name"));
            eq(2, Ae2MaterialBridge.countAccessible(p.getInventory(), stack(1), null), "plain-only count");
            eq(2, Ae2MaterialBridge.extractAccessible(p, stack(8), 8, null), "plain-only extraction");
            eq(7, matching(p, tagged(1, "custom-name")), "tagged stock preserved");
        });
        run("rollback preserves requested NBT and does not merge incompatible stacks", () -> {
            Player p = player(0, 0);
            p.getInventory().items.set(0, tagged(2, "named"));
            p.getInventory().items.set(1, tagged(4, "different"));
            check(!Ae2MaterialBridge.consumeAccessible(p, tagged(3, "named"), 3, null), "partial tagged consume fails");
            eq(2, matching(p, tagged(1, "named")), "named stack refunded");
            eq(4, matching(p, tagged(1, "different")), "other NBT untouched");
        });
        run("bag refusal does not get counted as extraction", () -> {
            Player p = player(1, 3);
            p.getInventory().rejectBagExtraction = true;
            eq(1, Ae2MaterialBridge.extractAccessible(p, stack(4), 4, null), "only main extracted");
            eq(3, local(p), "bag untouched");
        });
        run("survival full inventory refunds overflow as tagged drop", () -> assertFullOverflow(false));
        run("creative full inventory preserves overflow instead of deleting it", () -> assertFullOverflow(true));
        run("empty offhand is used before dropping a refund", () -> {
            Player p = player(0, 0);
            fillMain(p);
            Ae2MaterialBridge.refund(p, tagged(5, "output"));
            eq(5, p.getInventory().offhand.get(0).getCount(), "offhand filled");
            check("output".equals(p.getInventory().offhand.get(0).tag), "NBT preserved");
            eq(0, p.drops.size(), "no unnecessary drop");
        });
        run("refund fills bag before inventory and retains stack limits", () -> {
            Player p = player(0, 0);
            p.getInventory().bags.add(stack(63));
            Ae2MaterialBridge.refund(p, stack(3));
            eq(64, p.getInventory().bags.get(0).getCount(), "bag filled to limit");
            eq(2, p.getInventory().items.get(0).getCount(), "remaining into inventory");
            eq(66, local(p), "refund exact");
        });
        run("oversized refund splits stacks and drops only true overflow", () -> {
            Player p = player(0, 0);
            Ae2MaterialBridge.refund(p, tagged(300, "bulk"));
            eq(300, matching(p, tagged(1, "bulk")), "all stacks and drops conserved");
            eq(44, p.drops.get(0).getCount(), "overflow after four 64 slots");
            for (ItemStack s : p.getInventory().items) check(s.getCount() <= 64, "main stack cap");
            check(p.getInventory().offhand.get(0).getCount() <= 64, "offhand stack cap");
        });
        run("count saturates at int max with large AE stock", () -> {
            Player p = player(2, 3);
            Ae2Reflection.advertised = Long.MAX_VALUE;
            eq(Integer.MAX_VALUE, Ae2MaterialBridge.countAccessible(p.getInventory(), stack(1), WAP), "saturating total");
        });
        run("nonpositive amount empty request and negative AE response are safe", () -> {
            Player p = player(2, 0);
            check(Ae2MaterialBridge.consumeAccessible(p, stack(1), 0, null), "zero request succeeds");
            eq(0, Ae2MaterialBridge.extractAccessible(p, stack(1), -1, null), "negative request extracts nothing");
            check(!Ae2MaterialBridge.consumeAccessible(p, ItemStack.EMPTY, 1, null), "empty positive request fails");
            Ae2Reflection.negativeResponse = true;
            check(!Ae2MaterialBridge.consumeAccessible(p, stack(3), 3, WAP), "negative AE response fails safely");
            eq(2, local(p), "partial local extraction refunded");
        });
        run("fixture reproduces vanilla creative Inventory.add overflow deletion", () -> {
            Player p = player(0, 0);
            fillMain(p);
            p.getInventory().offhand.set(0, new ItemStack(FILLER, 64));
            p.getAbilities().instabuild = true;
            ItemStack overflow = stack(5);
            p.getInventory().add(overflow);
            check(overflow.isEmpty(), "fixture must expose the old refund regression");
            eq(0, matching(p, stack(1)), "fixture did not insert overflow");
        });
        System.out.println("PASS: " + passed + " production bridge contract scenarios");
    }

    private static void assertFullOverflow(boolean creative) {
        Player p = player(0, 0);
        fillMain(p);
        p.getInventory().offhand.set(0, new ItemStack(FILLER, 64));
        p.getAbilities().instabuild = creative;
        Ae2MaterialBridge.refund(p, tagged(5, "existing-output"));
        eq(1, p.drops.size(), "one overflow drop");
        eq(5, p.drops.get(0).getCount(), "drop count");
        check("existing-output".equals(p.drops.get(0).tag), "drop NBT");
        eq(5, matching(p, tagged(1, "existing-output")), "output conserved");
    }

    private static Player player(int main, int bag) {
        Player p = new ServerPlayer();
        if (main > 0) p.getInventory().items.set(0, stack(main));
        if (bag > 0) p.getInventory().bags.add(stack(bag));
        return p;
    }
    private static void fillMain(Player p) {
        for (int i = 0; i < p.getInventory().items.size(); i++) p.getInventory().items.set(i, new ItemStack(FILLER, 64));
    }
    private static ItemStack stack(int count) { return new ItemStack(UPGRADE, count); }
    private static ItemStack tagged(int count, String tag) { ItemStack s = stack(count); s.tag = tag; return s; }
    private static long matching(Player p, ItemStack request) {
        long sum = 0;
        Inventory inv = p.getInventory();
        for (List<ItemStack> section : List.of(inv.items, inv.offhand, inv.bags, p.drops)) {
            for (ItemStack s : section) if (!s.isEmpty() && ItemStack.isSameItemSameTags(s, request)) sum += s.getCount();
        }
        return sum;
    }
    private static long local(Player p) { return matching(p, stack(1)); }
    private static long owned(Player p) { return local(p) + Ae2Reflection.stock; }
    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); }
    private static void eq(long expected, long actual, String message) {
        if (expected != actual) throw new AssertionError(message + ": expected " + expected + ", got " + actual);
    }
    private static void run(String name, Runnable scenario) {
        Ae2Reflection.reset();
        try { scenario.run(); passed++; System.out.println("PASS " + name); }
        catch (Throwable failure) { throw new AssertionError("FAIL " + name, failure); }
    }
}
