package com.lhy.mekccupgrades.item;

import com.lhy.mekccupgrades.integration.mekanism.BagWindowInventorySlot;
import com.lhy.mekccupgrades.menu.CardSlotBagMenu;
import com.lhy.mekccupgrades.registration.ModItems;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.Upgrade;
import mekanism.common.util.UpgradeUtils;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Framework-free integration assertions, to invoke in a registered Forge/Mekanism server runtime.
 * Deliberately outside production sources; no Gradle/source-set changes are required or supplied.
 * The caller MUST supply an isolated server player with empty inventory and no Curios bags.
 */
public final class BagInventoryRegression {
    public static void run(Player player) {
        require(!player.level().isClientSide(), "server player required");
        require(player.getInventory().items.stream().allMatch(ItemStack::isEmpty), "empty inventory required");
        require(CardSlotBagItem.findFirstBagLocation(player) == null, "no offhand/Curios bag allowed");
        ItemStack bag = new ItemStack(ModItems.CARD_SLOT_BAG.get());
        ItemStack upgrade = UpgradeUtils.getStack(Upgrade.SPEED).copyWithCount(20);
        player.getInventory().items.set(0, bag);
        try {
            BagInventory live = CardSlotBagItem.readHandler(bag);
            live.insertItem(0, upgrade, false);
            require(live == CardSlotBagItem.readHandler(bag), "one capability per stack");
            BagInventorySession session = new BagInventorySession(player, BagLocation.inventory(0));
            BagWindowInventorySlot embedded = new BagWindowInventorySlot(session, 0);
            CardSlotBagMenu menu = new CardSlotBagMenu(100, player.getInventory(), BagLocation.inventory(0));
            require(menu.getSlot(0).getItem().getCount() == 20, "standalone reads live contents");

            require(CardSlotBagItem.consumeFromBags(player.getInventory(), s -> s.is(upgrade.getItem()), 7), "external consume");
            require(embedded.getCount() == 13 && menu.getSlot(0).getItem().getCount() == 13, "both views see consumption");
            require(CardSlotBagItem.insertIntoBags(player.getInventory(), upgrade.copyWithCount(4)).isEmpty(), "external insert");
            require(embedded.getCount() == 17 && menu.getSlot(0).getItem().getCount() == 17, "both views see insertion");
            embedded.shrinkStack(3, Action.EXECUTE);
            require(live.getStackInSlot(0).getCount() == 14, "Mekanism shrink delegates");
            menu.getSlot(0).getItem().shrink(2);
            menu.getSlot(0).setChanged();
            require(CardSlotBagItem.readHandler(bag.copy()).getStackInSlot(0).getCount() == 12, "vanilla in-place mutation is immediately persisted");
            require(embedded.extractItem(2, Action.SIMULATE, AutomationType.MANUAL).getCount() == 2 && embedded.getCount() == 12, "simulation does not mutate");

            // Moving the exact object invalidates the old session rather than saving to its former position.
            player.getInventory().items.set(1, bag);
            ItemStack replacement = new ItemStack(ModItems.CARD_SLOT_BAG.get());
            CardSlotBagItem.readHandler(replacement).setStackInSlot(0, upgrade.copyWithCount(5));
            player.getInventory().items.set(0, replacement);
            require(!menu.stillValid(player) && !session.isValid(), "movement/replacement invalidates session");
            require(embedded.extractItem(64, Action.EXECUTE, AutomationType.MANUAL).isEmpty(), "stale view cannot extract");
            require(embedded.insertItem(upgrade, Action.EXECUTE, AutomationType.MANUAL).getCount() == 20, "stale view rejects insertion");
            menu.removed(player);
            require(CardSlotBagItem.readHandler(replacement).getStackInSlot(0).getCount() == 5, "close does not overwrite replacement");
            require(live.getStackInSlot(0).getCount() == 12, "moved bag retains committed contents");

            // Returning the old object does not revive a session that already observed invalidation.
            player.getInventory().items.set(0, bag);
            player.getInventory().items.set(1, ItemStack.EMPTY);
            require(!session.isValid(), "invalid session remains invalid");
            BagInventorySession reopened = new BagInventorySession(player, BagLocation.inventory(0));
            ItemStack dropped = bag.copy();
            bag.setCount(0);
            player.getInventory().items.set(0, ItemStack.EMPTY);
            require(!reopened.isValid() && reopened.extractItem(0, 64, false).isEmpty(), "dropped bag cannot be accessed through menu");
            require(CardSlotBagItem.readHandler(dropped).getStackInSlot(0).getCount() == 12, "drop/copy includes latest contents");
            CardSlotBagItem.readHandler(dropped).extractItem(0, 1, false);
            require(live.getStackInSlot(0).getCount() == 12, "copied stacks do not share capability state");
        } finally {
            player.getInventory().items.set(0, ItemStack.EMPTY);
            player.getInventory().items.set(1, ItemStack.EMPTY);
        }
    }

    private static void require(boolean value, String message) {
        if (!value) {
            throw new AssertionError(message);
        }
    }
}
