package com.lhy.mekccupgrades.network;

import com.lhy.mekccupgrades.integration.mekanism.BagWindowContainerAccess;
import com.lhy.mekccupgrades.security.OperationGuard;
import com.lhy.mekccupgrades.integration.mekanism.BagWindowInventorySlot;
import java.util.List;
import java.util.ArrayList;
import com.lhy.mekccupgrades.compat.ae2.Ae2MaterialBridge;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.Upgrade;
import mekanism.common.inventory.container.tile.MekanismTileContainer;
import mekanism.common.tile.component.TileComponentUpgrade;
import mekanism.common.util.UpgradeUtils;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record BagWindowActionPacket(ActionType actionType, int containerId) {
    public enum ActionType {
        INSERT_SUPPORTED,
        EXTRACT_ALL
    }

    public static void encode(BagWindowActionPacket packet, FriendlyByteBuf buffer) {
        buffer.writeEnum(packet.actionType);
        buffer.writeVarInt(packet.containerId);
    }

    public static BagWindowActionPacket decode(FriendlyByteBuf buffer) {
        return new BagWindowActionPacket(buffer.readEnum(ActionType.class), buffer.readVarInt());
    }

    public static void handle(BagWindowActionPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null || !OperationGuard.acceptRequest(player, false)) {
                return;
            }
            AbstractContainerMenu menu = player.containerMenu;
            if (!(menu instanceof MekanismTileContainer<?> tileContainer) || !(menu instanceof BagWindowContainerAccess access)) {
                return;
            }
            if (menu.containerId != packet.containerId || !menu.stillValid(player)
                  || !tileContainer.getTileEntity().supportsUpgrades()
                  || !OperationGuard.canUseTarget(player, tileContainer.getTileEntity(), false)) {
                return;
            }
            TileComponentUpgrade component = tileContainer.getTileEntity().getComponent();
            List<BagWindowInventorySlot> bagSlots = access.mekccupgrades$getBagBackingSlots();
            if (!menu.stillValid(player) || bagSlots.isEmpty() || !bagSlots.get(0).isAvailable()) {
                return;
            }
            try {
                switch (packet.actionType) {
                    case INSERT_SUPPORTED -> insertSupportedUpgrades(player, component, bagSlots);
                    case EXTRACT_ALL -> extractAllUpgrades(player, component, bagSlots);
                }
            } catch (RuntimeException exception) {
                com.lhy.mekccupgrades.MekConfigCardUpgradesMod.LOGGER.error("Bag upgrade operation failed", exception);
                player.sendSystemMessage(net.minecraft.network.chat.Component.translatable("message.mekccupgrades.config_card.internal_error"));
            } finally {
                access.mekccupgrades$saveBagWindow(player);
                menu.broadcastChanges();
            }
        });
        context.setPacketHandled(true);
    }

    private static void insertSupportedUpgrades(ServerPlayer player, TileComponentUpgrade component, List<BagWindowInventorySlot> bagSlots) {
        for (Upgrade upgrade : component.getSupportedTypes()) {
            int needed = upgrade.getMax() - component.getUpgrades(upgrade);
            if (needed <= 0) {
                continue;
            }
            Item upgradeItem = UpgradeUtils.getStack(upgrade).getItem();
            int available = countMatching(bagSlots, upgradeItem);
            int toInsert = Math.min(needed, available);
            if (toInsert <= 0) {
                continue;
            }
            List<ItemStack> reserved = extractMatching(bagSlots, upgradeItem, toInsert);
            int extracted = reserved.stream().mapToInt(ItemStack::getCount).sum();
            if (extracted == 0) {
                continue;
            }
            int before = component.getUpgrades(upgrade);
            try {
                component.addUpgrades(upgrade, extracted);
            } finally {
                int installed = Math.max(0, Math.min(extracted, component.getUpgrades(upgrade) - before));
                for (ItemStack material : reserved) {
                    int consumed = Math.min(installed, material.getCount());
                    installed -= consumed;
                    material.shrink(consumed);
                    moveSlotStackToBagOrInventory(player, bagSlots, material);
                }
            }
        }
    }

    private static void extractAllUpgrades(ServerPlayer player, TileComponentUpgrade component, List<BagWindowInventorySlot> bagSlots) {
        moveSlotStackToBagOrInventory(player, bagSlots,
              component.getUpgradeSlot().extractItem(Integer.MAX_VALUE, Action.EXECUTE, AutomationType.MANUAL));
        moveSlotStackToBagOrInventory(player, bagSlots,
              component.getUpgradeOutputSlot().extractItem(Integer.MAX_VALUE, Action.EXECUTE, AutomationType.MANUAL));
        for (Upgrade upgrade : component.getSupportedTypes()) {
            int safety = 0;
            while (component.getUpgrades(upgrade) > 0 && safety++ < upgrade.getMax()) {
                int before = component.getUpgrades(upgrade);
                try {
                    component.removeUpgrade(upgrade, true);
                } finally {
                    int removed = Math.max(0, before - component.getUpgrades(upgrade));
                    ItemStack output = component.getUpgradeOutputSlot().extractItem(Integer.MAX_VALUE, Action.EXECUTE, AutomationType.MANUAL);
                    int produced = output.is(UpgradeUtils.getStack(upgrade).getItem()) ? output.getCount() : 0;
                    moveSlotStackToBagOrInventory(player, bagSlots, output);
                    if (removed > produced) {
                        moveSlotStackToBagOrInventory(player, bagSlots, UpgradeUtils.getStack(upgrade, removed - produced));
                    }
                }
                if (component.getUpgrades(upgrade) >= before) {
                    break;
                }
            }
        }
    }

    private static void moveSlotStackToBagOrInventory(ServerPlayer player, List<BagWindowInventorySlot> bagSlots, ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        ItemStack remainder = insertIntoBagSlots(bagSlots, stack.copy());
        if (!remainder.isEmpty()) {
            Ae2MaterialBridge.refund(player, remainder);
        }
    }

    private static ItemStack insertIntoBagSlots(List<BagWindowInventorySlot> bagSlots, ItemStack stack) {
        ItemStack remainder = stack;
        for (BagWindowInventorySlot bagSlot : bagSlots) {
            remainder = bagSlot.insertItem(remainder, Action.EXECUTE, AutomationType.MANUAL);
            if (remainder.isEmpty()) {
                return ItemStack.EMPTY;
            }
        }
        return remainder;
    }

    private static int countMatching(List<BagWindowInventorySlot> bagSlots, Item item) {
        int total = 0;
        for (BagWindowInventorySlot bagSlot : bagSlots) {
            ItemStack stack = bagSlot.getStack();
            if (!stack.isEmpty() && stack.is(item)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    private static List<ItemStack> extractMatching(List<BagWindowInventorySlot> bagSlots, Item item, int amount) {
        List<ItemStack> extracted = new ArrayList<>();
        int remaining = amount;
        for (BagWindowInventorySlot bagSlot : bagSlots) {
            ItemStack stack = bagSlot.getStack();
            if (stack.isEmpty() || !stack.is(item)) {
                continue;
            }
            ItemStack removed = bagSlot.extractItem(remaining, Action.EXECUTE, AutomationType.MANUAL);
            if (!removed.isEmpty()) {
                extracted.add(removed);
                remaining -= removed.getCount();
            }
            if (remaining <= 0) {
                break;
            }
        }
        return extracted;
    }
}
