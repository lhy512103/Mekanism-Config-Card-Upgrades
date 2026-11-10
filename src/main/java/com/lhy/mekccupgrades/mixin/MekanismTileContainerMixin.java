package com.lhy.mekccupgrades.mixin;

import com.lhy.mekccupgrades.integration.mekanism.BagWindowContainerAccess;
import com.lhy.mekccupgrades.integration.mekanism.BagWindowInventorySlot;
import com.lhy.mekccupgrades.item.BagInventorySession;
import com.lhy.mekccupgrades.item.BagLocation;
import com.lhy.mekccupgrades.item.CardSlotBagItem;
import java.util.ArrayList;
import java.util.List;
import mekanism.common.inventory.container.MekanismContainer;
import mekanism.common.inventory.container.slot.VirtualInventoryContainerSlot;
import mekanism.common.inventory.container.tile.MekanismTileContainer;
import mekanism.common.registration.impl.ContainerTypeRegistryObject;
import mekanism.common.tile.base.TileEntityMekanism;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = MekanismTileContainer.class, remap = false)
public abstract class MekanismTileContainerMixin extends MekanismContainer implements BagWindowContainerAccess {
    @Shadow
    @Final
    protected TileEntityMekanism tile;

    @Unique
    private final List<VirtualInventoryContainerSlot> mekccupgrades$bagSlots = new ArrayList<>();
    @Unique
    private final List<BagWindowInventorySlot> mekccupgrades$backingBagSlots = new ArrayList<>();

    protected MekanismTileContainerMixin(ContainerTypeRegistryObject<?> type, int id, Inventory inv) {
        super(type, id, inv);
    }

    @Inject(method = "addSlots", at = @At("TAIL"))
    private void mekccupgrades$addBagSlots(CallbackInfo ci) {
        mekccupgrades$bagSlots.clear();
        mekccupgrades$backingBagSlots.clear();
        if (!tile.supportsUpgrades()) {
            return;
        }
        BagLocation bagLocation = CardSlotBagItem.findFirstBagLocation(inv.player);
        // Keep slot indices identical on both sides even if inventory/Curios sync is delayed.
        // Without a bag the server session is permanently disabled, not rebound to a later bag.
        BagInventorySession inventory = new BagInventorySession(inv.player, bagLocation);
        for (int i = 0; i < CardSlotBagItem.BAG_SIZE; i++) {
            BagWindowInventorySlot backingSlot = new BagWindowInventorySlot(inventory, i);
            mekccupgrades$backingBagSlots.add(backingSlot);
            VirtualInventoryContainerSlot containerSlot = backingSlot.createContainerSlot();
            if (bagLocation != null) {
                mekccupgrades$bagSlots.add(containerSlot);
            }
            addSlot(containerSlot);
        }
    }

    @Override
    public List<VirtualInventoryContainerSlot> mekccupgrades$getBagWindowSlots() {
        return mekccupgrades$bagSlots;
    }

    @Override
    public List<BagWindowInventorySlot> mekccupgrades$getBagBackingSlots() {
        return mekccupgrades$backingBagSlots;
    }

    @Override
    public void mekccupgrades$saveBagWindow(Player player) {
        // Compatibility hook only. Every slot mutation is already persisted to its owning bag.
        // Never reconstruct a whole bag from presentation slots, including on menu close.
    }
}
