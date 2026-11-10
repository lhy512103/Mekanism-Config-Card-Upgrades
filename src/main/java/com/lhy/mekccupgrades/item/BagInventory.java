package com.lhy.mekccupgrades.item;

import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

/** The one mutable inventory belonging to a bag stack. NBT is its persisted form, not a menu snapshot. */
public final class BagInventory extends ItemStackHandler {
    private final ItemStack owner;

    private BagInventory(ItemStack owner) {
        super(CardSlotBagItem.BAG_SIZE);
        this.owner = owner;
        CompoundTag tag = owner.getTag();
        if (tag != null && tag.contains(CardSlotBagItem.BAG_ITEMS_KEY)) {
            deserializeNBT(tag.getCompound(CardSlotBagItem.BAG_ITEMS_KEY));
        }
    }

    @Override
    public void setSize(int size) {
        // Old or malformed NBT must never change the menu's fixed slot count.
        super.setSize(CardSlotBagItem.BAG_SIZE);
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return CardSlotBagItem.isSupportedBagItem(stack);
    }

    @Override
    protected void onContentsChanged(int slot) {
        setChanged();
    }

    /** Also called after vanilla mutates a slot's returned ItemStack in place. */
    public void setChanged() {
        owner.getOrCreateTag().put(CardSlotBagItem.BAG_ITEMS_KEY, serializeNBT());
    }

    public static ICapabilityProvider provider(ItemStack owner) {
        return new ICapabilityProvider() {
            // ItemStack.copy installs its tag AFTER constructing capabilities. Do not load eagerly.
            private final LazyOptional<BagInventory> inventory = LazyOptional.of(() -> new BagInventory(owner));

            @Override
            public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction side) {
                return capability == ForgeCapabilities.ITEM_HANDLER ? inventory.cast() : LazyOptional.empty();
            }
        };
    }
}
