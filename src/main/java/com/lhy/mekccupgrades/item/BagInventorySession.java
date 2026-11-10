package com.lhy.mekccupgrades.item;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandlerModifiable;
import net.minecraftforge.items.ItemStackHandler;

/** A menu lease on one exact bag, never on whichever bag later occupies its old position. */
public final class BagInventorySession implements IItemHandlerModifiable {
    private final Player player;
    private final BagLocation location;
    private final ItemStack owner;
    private final ItemStackHandler inventory;
    private final boolean client;
    private boolean invalid;

    public BagInventorySession(Player player, BagLocation location) {
        this.player = player;
        this.location = location;
        client = player.level().isClientSide();
        owner = location == null ? ItemStack.EMPTY : CardSlotBagItem.getBagStack(player, location);
        // Client inventory is populated exclusively by container slot packets. Player inventory
        // packets may replace the bag ItemStack, and must not invalidate this presentation mirror.
        inventory = client || owner.isEmpty() ? new ItemStackHandler(CardSlotBagItem.BAG_SIZE) : CardSlotBagItem.readHandler(owner);
        invalid = !client && owner.isEmpty();
    }

    public boolean isValid() {
        if (!client && (owner.isEmpty() || CardSlotBagItem.getBagStack(player, location) != owner)) {
            invalid = true;
        }
        return !invalid;
    }

    public void setChanged() {
        if (!client && isValid()) {
            ((BagInventory) inventory).setChanged();
            player.getInventory().setChanged();
        }
    }

    @Override
    public int getSlots() {
        return CardSlotBagItem.BAG_SIZE;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        return isValid() ? inventory.getStackInSlot(slot) : ItemStack.EMPTY;
    }

    @Override
    public void setStackInSlot(int slot, ItemStack stack) {
        if (isValid()) {
            inventory.setStackInSlot(slot, stack);
            setChanged();
        }
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (!isValid() || !CardSlotBagItem.isSupportedBagItem(stack)) {
            return stack;
        }
        ItemStack remainder = inventory.insertItem(slot, stack, simulate);
        if (!simulate) {
            setChanged();
        }
        return remainder;
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        if (!isValid() || amount <= 0) {
            return ItemStack.EMPTY;
        }
        ItemStack extracted = inventory.extractItem(slot, amount, simulate);
        if (!simulate) {
            setChanged();
        }
        return extracted;
    }

    @Override
    public int getSlotLimit(int slot) {
        return isValid() ? inventory.getSlotLimit(slot) : 0;
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return isValid() && CardSlotBagItem.isSupportedBagItem(stack);
    }
}
