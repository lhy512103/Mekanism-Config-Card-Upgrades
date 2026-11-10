package com.lhy.mekccupgrades.item;

import com.lhy.mekccupgrades.compat.ae2.Ae2MaterialBridge;
import com.lhy.mekccupgrades.compat.CuriosCompat;
import com.lhy.mekccupgrades.registration.ModItems;
import com.lhy.mekccupgrades.menu.CardSlotBagMenu;
import java.util.ArrayList;
import mekanism.api.Upgrade;
import mekanism.common.item.ItemTierInstaller;
import mekanism.common.util.UpgradeUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.network.NetworkHooks;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import org.jetbrains.annotations.Nullable;

public class CardSlotBagItem extends Item {
    private static final String BAG_ITEMS_KEY = "CardSlotBagItems";
    private static final String AE_NATIVE_BINDING_KEY = "accessPoint";
    private static final String AE_NATIVE_DIMENSION_KEY = "dim";
    private static final String AE_NATIVE_POS_KEY = "pos";
    private static final String AE_BINDING_KEY = "Ae2WirelessAccessPoint";
    private static final String AE_DIMENSION_KEY = "Dimension";
    private static final String AE_POS_KEY = "Pos";
    public static final int BAG_SIZE = 27;

    public CardSlotBagItem(Properties properties) {
        super(properties);
    }

    public static boolean tryOpenFromConfigCard(ServerPlayer player) {
        BagLocation location = findFirstBagLocation(player);
        if (location == null) {
            player.sendSystemMessage(Component.translatable("message.mekccupgrades.card_slot_bag.not_found"));
            return false;
        }
        openMenu(player, location);
        return true;
    }

    public static BagLocation findFirstBagLocation(Player player) {
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.items.size(); i++) {
            if (isBag(inventory.items.get(i))) {
                return BagLocation.inventory(i);
            }
        }
        for (int i = 0; i < inventory.offhand.size(); i++) {
            if (isBag(inventory.offhand.get(i))) {
                return BagLocation.offhand(i);
            }
        }
        return CuriosCompat.findFirstBag(player);
    }

    public static boolean isBag(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() == ModItems.CARD_SLOT_BAG.get();
    }

    public static boolean isSupportedBagItem(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        Item item = stack.getItem();
        if (item instanceof ItemTierInstaller) {
            return true;
        }
        String className = item.getClass().getName();
        if (className.contains("ExtraItemTierInstaller")) {
            return true;
        }
        for (Upgrade upgrade : Upgrade.values()) {
            if (UpgradeUtils.getStack(upgrade).is(item)) {
                return true;
            }
        }
        return false;
    }

    public static void appendBagContentsToSimulation(Inventory inventory, List<ItemStack> slots, Map<Item, Integer> counts) {
        forEachBagLocation(inventory.player, location -> {
            ItemStack stack = getBagStack(inventory.player, location);
            if (stack.isEmpty()) {
                return;
            }
            ItemStackHandler handler = readHandler(stack);
            for (int i = 0; i < handler.getSlots(); i++) {
                ItemStack copy = handler.getStackInSlot(i).copy();
                slots.add(copy);
                if (!copy.isEmpty()) {
                    counts.merge(copy.getItem(), copy.getCount(), Integer::sum);
                }
            }
        });
    }

    public static boolean consumeFromBags(Inventory inventory, Predicate<ItemStack> matcher, int amount) {
        if (inventory.player == null) {
            return false;
        }
        int total = countStacksMatchingAllCardSlotBags(inventory, matcher);
        if (total < amount) {
            return false;
        }
        int remaining = amount;
        Player player = inventory.player;
        for (BagLocation location : getAllBagLocations(player)) {
            ItemStack bag = getBagStack(player, location);
            if (bag.isEmpty()) {
                continue;
            }
            ItemStackHandler handler = readHandler(bag);
            boolean changed = false;
            for (int slot = 0; slot < handler.getSlots() && remaining > 0; slot++) {
                ItemStack inSlot = handler.getStackInSlot(slot);
                if (!inSlot.isEmpty() && matcher.test(inSlot)) {
                    int toExtract = Math.min(remaining, inSlot.getCount());
                    handler.extractItem(slot, toExtract, false);
                    remaining -= toExtract;
                    changed = true;
                }
            }
            if (changed) {
                writeHandler(player, location, handler);
            }
            if (remaining <= 0) {
                inventory.setChanged();
                return true;
            }
        }
        inventory.setChanged();
        return remaining <= 0;
    }

    public static boolean hasInBags(Inventory inventory, Predicate<ItemStack> matcher, int amount) {
        return countStacksMatchingAllCardSlotBags(inventory, matcher) >= amount;
    }

    /**
     * Live scan of every stack stored in equipped card slot bags (inventory / off-hand / Curios belts).
     * This is the single source of truth for bag matching elsewhere (e.g. AE2 bridge).
     */
    public static int countStacksMatchingAllCardSlotBags(Inventory inventory, Predicate<ItemStack> matcher) {
        if (inventory.player == null) {
            return 0;
        }
        int[] total = {0};
        forEachBagLocation(inventory.player, location -> {
            ItemStack bag = getBagStack(inventory.player, location);
            if (bag.isEmpty()) {
                return;
            }
            ItemStackHandler handler = readHandler(bag);
            for (int slot = 0; slot < handler.getSlots(); slot++) {
                ItemStack inSlot = handler.getStackInSlot(slot);
                if (!inSlot.isEmpty() && matcher.test(inSlot)) {
                    total[0] += inSlot.getCount();
                }
            }
        });
        return total[0];
    }

    public static ItemStack insertIntoBags(Inventory inventory, ItemStack stack) {
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack remaining = stack.copy();
        Player player = inventory.player;
        for (BagLocation location : getAllBagLocations(player)) {
            ItemStack bag = getBagStack(player, location);
            if (bag.isEmpty()) {
                continue;
            }
            ItemStackHandler handler = readHandler(bag);
            boolean changed = false;
            for (int slot = 0; slot < handler.getSlots() && !remaining.isEmpty(); slot++) {
                ItemStack before = remaining;
                remaining = handler.insertItem(slot, remaining, false);
                if (remaining.getCount() != before.getCount()) {
                    changed = true;
                }
            }
            if (changed) {
                writeHandler(player, location, handler);
            }
            if (remaining.isEmpty()) {
                inventory.setChanged();
                return ItemStack.EMPTY;
            }
        }
        inventory.setChanged();
        return remaining;
    }

    public static ItemStackHandler readHandler(ItemStack bagStack) {
        ItemStackHandler handler = new ItemStackHandler(BAG_SIZE);
        CompoundTag tag = bagStack.getTag();
        if (tag != null && tag.contains(BAG_ITEMS_KEY)) {
            handler.deserializeNBT(tag.getCompound(BAG_ITEMS_KEY));
        }
        return handler;
    }

    public static void writeHandler(ItemStack bagStack, ItemStackHandler handler) {
        CompoundTag tag = bagStack.getOrCreateTag();
        tag.put(BAG_ITEMS_KEY, handler.serializeNBT());
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null || !player.isShiftKeyDown()) {
            return super.useOn(context);
        }
        Level level = context.getLevel();
        if (level.isClientSide()) {
            return InteractionResult.sidedSuccess(true);
        }
        BlockEntity blockEntity = level.getBlockEntity(context.getClickedPos());
        if (blockEntity == null || !Ae2MaterialBridge.canBind(blockEntity)) {
            return super.useOn(context);
        }
        ItemStack bag = context.getItemInHand();
        bindWirelessAccessPoint(bag, level.dimension(), context.getClickedPos());
        player.sendSystemMessage(Component.translatable("message.mekccupgrades.card_slot_bag.ae_bound",
              context.getClickedPos().getX(), context.getClickedPos().getY(), context.getClickedPos().getZ()));
        return InteractionResult.sidedSuccess(false);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        AeBinding binding = getAeBinding(stack);
        if (binding == null) {
            tooltip.add(Component.translatable("tooltip.mekccupgrades.card_slot_bag.ae_unbound").withStyle(ChatFormatting.GRAY));
            return;
        }
        tooltip.add(Component.translatable("tooltip.mekccupgrades.card_slot_bag.ae_bound",
              binding.dimension().location().toString(),
              binding.pos().getX(), binding.pos().getY(), binding.pos().getZ()).withStyle(ChatFormatting.AQUA));
    }

    public static ItemStack getBagStack(Player player, BagLocation location) {
        return switch (location.storageType()) {
            case INVENTORY -> location.slotIndex() >= 0 && location.slotIndex() < player.getInventory().items.size() && isBag(player.getInventory().items.get(location.slotIndex()))
                  ? player.getInventory().items.get(location.slotIndex()) : ItemStack.EMPTY;
            case OFFHAND -> location.slotIndex() >= 0 && location.slotIndex() < player.getInventory().offhand.size() && isBag(player.getInventory().offhand.get(location.slotIndex()))
                  ? player.getInventory().offhand.get(location.slotIndex()) : ItemStack.EMPTY;
            case CURIOS -> CuriosCompat.getBagStack(player, location);
        };
    }

    public static void writeHandler(Player player, BagLocation location, ItemStackHandler handler) {
        ItemStack bagStack = getBagStack(player, location).copy();
        if (bagStack.isEmpty()) {
            return;
        }
        writeHandler(bagStack, handler);
        switch (location.storageType()) {
            case INVENTORY -> {
                player.getInventory().items.set(location.slotIndex(), bagStack);
                player.getInventory().setChanged();
            }
            case OFFHAND -> {
                player.getInventory().offhand.set(location.slotIndex(), bagStack);
                player.getInventory().setChanged();
            }
            case CURIOS -> CuriosCompat.setBagStack(player, location, bagStack);
        }
    }

    public static void openMenu(ServerPlayer player, BagLocation location) {
        NetworkHooks.openScreen(player, new CardSlotBagMenu.Provider(location), location::write);
    }

    public static void bindWirelessAccessPoint(ItemStack bagStack, ResourceKey<Level> dimension, BlockPos pos) {
        writeNativeBinding(bagStack, dimension, pos);
        writeLegacyBinding(bagStack, dimension, pos);
    }

    public static void clearWirelessAccessPointBinding(ItemStack bagStack) {
        CompoundTag tag = bagStack.getTag();
        if (tag == null) {
            return;
        }
        tag.remove(AE_NATIVE_BINDING_KEY);
        tag.remove(AE_BINDING_KEY);
        if (tag.isEmpty()) {
            bagStack.setTag(null);
        }
    }

    @Nullable
    public static AeBinding getAeBinding(ItemStack bagStack) {
        AeBinding nativeBinding = readNativeBinding(bagStack);
        return nativeBinding != null ? nativeBinding : readLegacyBinding(bagStack);
    }

    private static void writeNativeBinding(ItemStack bagStack, ResourceKey<Level> dimension, BlockPos pos) {
        CompoundTag nativeTag = new CompoundTag();
        nativeTag.putString(AE_NATIVE_DIMENSION_KEY, dimension.location().toString());
        nativeTag.putLong(AE_NATIVE_POS_KEY, pos.asLong());
        bagStack.getOrCreateTag().put(AE_NATIVE_BINDING_KEY, nativeTag);
    }

    private static void writeLegacyBinding(ItemStack bagStack, ResourceKey<Level> dimension, BlockPos pos) {
        CompoundTag bindingTag = new CompoundTag();
        bindingTag.putString(AE_DIMENSION_KEY, dimension.location().toString());
        bindingTag.putLong(AE_POS_KEY, pos.asLong());
        bagStack.getOrCreateTag().put(AE_BINDING_KEY, bindingTag);
    }

    @Nullable
    private static AeBinding readNativeBinding(ItemStack bagStack) {
        CompoundTag tag = bagStack.getTag();
        if (tag == null || !tag.contains(AE_NATIVE_BINDING_KEY)) {
            return null;
        }
        CompoundTag nativeTag = tag.getCompound(AE_NATIVE_BINDING_KEY);
        ResourceLocation dimensionId = ResourceLocation.tryParse(nativeTag.getString(AE_NATIVE_DIMENSION_KEY));
        if (dimensionId == null || !nativeTag.contains(AE_NATIVE_POS_KEY)) {
            return null;
        }
        return new AeBinding(ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, dimensionId), BlockPos.of(nativeTag.getLong(AE_NATIVE_POS_KEY)));
    }

    @Nullable
    private static AeBinding readLegacyBinding(ItemStack bagStack) {
        CompoundTag tag = bagStack.getTag();
        if (tag == null || !tag.contains(AE_BINDING_KEY)) {
            return null;
        }
        CompoundTag bindingTag = tag.getCompound(AE_BINDING_KEY);
        ResourceLocation dimensionId = ResourceLocation.tryParse(bindingTag.getString(AE_DIMENSION_KEY));
        if (dimensionId == null || !bindingTag.contains(AE_POS_KEY)) {
            return null;
        }
        return new AeBinding(ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, dimensionId), BlockPos.of(bindingTag.getLong(AE_POS_KEY)));
    }

    @Nullable
    public static BlockEntity getBoundWirelessAccessPoint(Player player, ItemStack bagStack) {
        AeBinding binding = getAeBinding(bagStack);
        if (binding == null || !player.level().dimension().equals(binding.dimension())) {
            return null;
        }
        BlockEntity blockEntity = player.level().getBlockEntity(binding.pos());
        return blockEntity != null && Ae2MaterialBridge.canBind(blockEntity) ? blockEntity : null;
    }

    @Nullable
    public static BlockEntity getFirstBoundWirelessAccessPoint(Player player) {
        for (BagLocation location : getAllBagLocations(player)) {
            ItemStack bag = getBagStack(player, location);
            if (bag.isEmpty()) {
                continue;
            }
            BlockEntity blockEntity = getBoundWirelessAccessPoint(player, bag);
            if (blockEntity != null) {
                return blockEntity;
            }
        }
        return null;
    }

    private static List<BagLocation> getAllBagLocations(Player player) {
        List<BagLocation> locations = new ArrayList<>();
        forEachBagLocation(player, locations::add);
        return locations;
    }

    private static void forEachBagLocation(Player player, java.util.function.Consumer<BagLocation> consumer) {
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.items.size(); i++) {
            if (isBag(inventory.items.get(i))) {
                consumer.accept(BagLocation.inventory(i));
            }
        }
        for (int i = 0; i < inventory.offhand.size(); i++) {
            if (isBag(inventory.offhand.get(i))) {
                consumer.accept(BagLocation.offhand(i));
            }
        }
        CuriosCompat.forEachBag(player, consumer);
    }

    public record AeBinding(ResourceKey<Level> dimension, BlockPos pos) {
    }
}
