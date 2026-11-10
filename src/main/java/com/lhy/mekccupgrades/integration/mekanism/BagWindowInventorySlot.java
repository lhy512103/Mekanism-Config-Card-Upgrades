package com.lhy.mekccupgrades.integration.mekanism;

import com.lhy.mekccupgrades.item.BagInventorySession;
import com.lhy.mekccupgrades.item.CardSlotBagItem;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.common.inventory.container.SelectedWindowData;
import mekanism.common.inventory.container.SelectedWindowData.WindowType;
import mekanism.common.inventory.container.slot.VirtualInventoryContainerSlot;
import mekanism.common.inventory.slot.BasicInventorySlot;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/** BasicInventorySlot's current field is deliberately unused: every operation delegates to the bag. */
public class BagWindowInventorySlot extends BasicInventorySlot {
    private final BagInventorySession inventory;
    private final int index;

    public BagWindowInventorySlot(BagInventorySession inventory, int index) {
        super(alwaysTrueBi, (stack, automationType) -> CardSlotBagItem.isSupportedBagItem(stack), CardSlotBagItem::isSupportedBagItem, null, 0, 0);
        this.inventory = inventory;
        this.index = index;
    }

    public boolean isAvailable() {
        return inventory.isValid();
    }

    @Override
    public ItemStack getStack() {
        return inventory.getStackInSlot(index);
    }

    @Override
    public int getCount() {
        return getStack().getCount();
    }

    @Override
    public boolean isEmpty() {
        return getStack().isEmpty();
    }

    @Override
    public void setStack(ItemStack stack) {
        if (!stack.isEmpty() && !isItemValid(stack)) {
            throw new IllegalArgumentException("Unsupported card slot bag item");
        }
        setStackUnchecked(stack);
    }

    @Override
    protected void setStackUnchecked(ItemStack stack) {
        inventory.setStackInSlot(index, stack.copy());
    }

    @Override
    public ItemStack insertItem(ItemStack stack, Action action, AutomationType automationType) {
        // Copy input: Forge's handler may retain it, whereas Mekanism callers own their input.
        return inventory.insertItem(index, stack.copy(), action.simulate());
    }

    @Override
    public ItemStack extractItem(int amount, Action action, AutomationType automationType) {
        return inventory.extractItem(index, amount, action.simulate());
    }

    @Override
    public int getLimit(ItemStack stack) {
        return Math.min(inventory.getSlotLimit(index), super.getLimit(stack));
    }

    @Override
    public int setStackSize(int amount, Action action) {
        ItemStack stack = getStack();
        if (stack.isEmpty()) {
            return 0;
        }
        int count = Math.max(0, Math.min(amount, getLimit(stack)));
        if (action.execute() && count != stack.getCount()) {
            inventory.setStackInSlot(index, stack.copyWithCount(count));
        }
        return count;
    }

    @Override
    public int growStack(int amount, Action action) {
        int count = getCount();
        return setStackSize(count + amount, action) - count;
    }

    @Override
    public void onContentsChanged() {
        // ContainerSlot.setChanged also reaches here after vanilla mutates getStack() in place.
        inventory.setChanged();
    }

    @Override
    public CompoundTag serializeNBT() {
        CompoundTag tag = new CompoundTag();
        if (!isEmpty()) {
            tag.put("Item", getStack().serializeNBT());
        }
        return tag;
    }

    @Override
    public void deserializeNBT(CompoundTag tag) {
        setStackUnchecked(tag.contains("Item", 10) ? ItemStack.of(tag.getCompound("Item")) : ItemStack.EMPTY);
    }

    @Override
    public VirtualInventoryContainerSlot createContainerSlot() {
        return new VirtualInventoryContainerSlot(this, new SelectedWindowData(WindowType.UPGRADE), getSlotOverlay(), this::setStackUnchecked);
    }
}
