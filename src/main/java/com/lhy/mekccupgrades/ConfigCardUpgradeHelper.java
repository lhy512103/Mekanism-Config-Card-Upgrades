package com.lhy.mekccupgrades;

import com.lhy.mekccupgrades.compat.ae2.Ae2MaterialBridge;
import com.lhy.mekccupgrades.item.CardSlotBagItem;
import com.lhy.mekccupgrades.security.OperationGuard;
import com.lhy.mekccupgrades.security.OperationLimits;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.EnumMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import mekanism.api.IConfigCardAccess;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.NBTConstants;
import mekanism.api.Upgrade;
import mekanism.api.security.ISecurityUtils;
import mekanism.api.text.EnumColor;
import mekanism.api.text.TextComponentUtil;
import mekanism.api.tier.BaseTier;
import mekanism.common.MekanismLang;
import mekanism.common.advancements.MekanismCriteriaTriggers;
import mekanism.common.block.attribute.Attribute;
import mekanism.common.block.attribute.AttributeFactoryType;
import mekanism.common.block.attribute.AttributeUpgradeable;
import mekanism.common.capabilities.Capabilities;
import mekanism.common.item.ItemTierInstaller;
import mekanism.common.item.ItemConfigurationCard;
import mekanism.common.tile.base.TileEntityMekanism;
import mekanism.common.tile.component.TileComponentUpgrade;
import mekanism.common.tile.interfaces.IUpgradeTile;
import mekanism.common.tile.interfaces.ITierUpgradable;
import mekanism.common.tile.interfaces.ITileDirectional;
import mekanism.common.upgrade.IUpgradeData;
import mekanism.common.util.CapabilityUtils;
import mekanism.common.util.ItemDataUtils;
import mekanism.common.util.MekanismUtils;
import mekanism.common.util.UpgradeUtils;
import mekanism.common.util.WorldUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

public final class ConfigCardUpgradeHelper {
    public static final String UPGRADE_COPY_KEY = "mekccupgrades";
    public static final String FACTORY_TIER_COPY_KEY = "mekccupgrades_factory_tier";
    public static final String EXTRA_FACTORY_TIER_COPY_KEY = "mekccupgrades_extra_factory_tier";
    public static final String PASTE_MODE_KEY = "mekccupgrades_paste_mode";
    public static final String FUZZY_MODE_KEY = "mekccupgrades_fuzzy_mode";
    private static final String[] EXTRA_ATTRIBUTE_UPGRADEABLE_CLASSES = {
          "com.jerry.mekanism_extras.common.block.attribute.ExtraAttributeUpgradeable",
          "com.jerry.mekextras.common.block.attribute.ExtraAttributeUpgradeable"
    };
    private static final String[] EXTRA_ATTRIBUTE_CLASSES = {
          "com.jerry.mekanism_extras.common.block.attribute.ExtraAttribute",
          "com.jerry.mekextras.common.block.attribute.ExtraAttribute"
    };
    private static final String[] EXTRA_ITEM_TIER_INSTALLER_CLASSES = {
          "com.jerry.mekanism_extras.common.item.ExtraItemTierInstaller",
          "com.jerry.mekextras.common.item.ExtraItemTierInstaller"
    };
    private static final String[] EVOLVED_ITEM_TIER_INSTALLER_CLASSES = {
          "fr.iglee42.evolvedmekanism.items.ItemTierInstaller"
    };
    private static final List<String> EVOLVED_EXTRA_TIER_NAMES = List.of("overclocked", "quantum", "dense", "multiversal");
    private static final List<String> EXTRAS_EXTRA_TIER_NAMES = List.of("absolute", "supreme", "cosmic", "infinite");
    private static final List<String> EXTRA_TIER_NAMES = List.of("overclocked", "quantum", "dense", "multiversal", "absolute", "supreme", "cosmic", "infinite");
    private static final String MORE_MACHINE_FACTORY_TYPE = "com.jerry.mekmm.common.block.attribute.AttributeMoreMachineFactoryType";
    private static final String ADVANCED_FACTORY_TYPE = "com.jerry.mekaf.common.block.attribute.AttributeAdvancedFactoryType";
    private static final String MORE_MACHINE_NAMESPACE = "mekmm";
    private static final List<String> RECIPE_FACTORY_TIER_ORDER = List.of(
          "basic", "advanced", "elite", "ultimate",
          "overclocked", "quantum", "dense", "multiversal", "creative"
    );
    private static final Map<String, String> RECIPE_FACTORY_BASE_BLOCKS = Map.ofEntries(
          Map.entry("oxidizing", "chemical_oxidizer"),
          Map.entry("chemical_infusing", "chemical_infuser"),
          Map.entry("dissolving", "chemical_dissolution_chamber"),
          Map.entry("washing", "chemical_washer"),
          Map.entry("crystallizing", "chemical_crystallizer"),
          Map.entry("pressurised_reacting", "pressurized_reaction_chamber"),
          Map.entry("centrifuging", "isotopic_centrifuge"),
          Map.entry("liquifying", "nutritional_liquifier"),
          Map.entry("recycling", "recycler"),
          Map.entry("planting", "planting_station"),
          Map.entry("stamping", "cnc_stamper"),
          Map.entry("lathing", "cnc_lathe"),
          Map.entry("rolling_mill", "cnc_rolling_mill"),
          Map.entry("replicating", "replicator")
    );
    private static final Map<String, FactoryRecipeMaterials> RECIPE_FACTORY_MATERIALS = Map.ofEntries(
          Map.entry("basic", new FactoryRecipeMaterials(
                new String[]{"forge:ingots/iron"},
                new String[]{"mekanism:alloys/basic"},
                new String[]{"forge:circuits/basic"}
          )),
          Map.entry("advanced", new FactoryRecipeMaterials(
                new String[]{"forge:ingots/osmium"},
                new String[]{"mekanism:alloys/infused"},
                new String[]{"forge:circuits/advanced"}
          )),
          Map.entry("elite", new FactoryRecipeMaterials(
                new String[]{"forge:ingots/gold"},
                new String[]{"mekanism:alloys/reinforced"},
                new String[]{"forge:circuits/elite"}
          )),
          Map.entry("ultimate", new FactoryRecipeMaterials(
                new String[]{"forge:gems/diamond"},
                new String[]{"mekanism:alloys/atomic"},
                new String[]{"forge:circuits/ultimate"}
          )),
          Map.entry("overclocked", new FactoryRecipeMaterials(
                new String[]{"forge:ingots/uranium"},
                new String[]{"forge:alloys/overclocked"},
                new String[]{"forge:circuits/overclocked"}
          )),
          Map.entry("quantum", new FactoryRecipeMaterials(
                new String[]{"forge:ingots/tin"},
                new String[]{"forge:alloys/quantum"},
                new String[]{"forge:circuits/quantum"}
          )),
          Map.entry("dense", new FactoryRecipeMaterials(
                new String[]{"forge:ingots/bronze"},
                new String[]{"forge:alloys/dense"},
                new String[]{"forge:circuits/dense"}
          )),
          Map.entry("multiversal", new FactoryRecipeMaterials(
                new String[]{"forge:ingots/netherite"},
                new String[]{"forge:alloys/multiversal"},
                new String[]{"forge:circuits/multiversal"}
          )),
          Map.entry("creative", new FactoryRecipeMaterials(
                new String[]{"forge:nether_stars"},
                new String[]{"evolvedmekanism:alloys/creative", "forge:alloys/creative"},
                new String[]{"forge:circuits/creative"}
          ))
    );

    private enum AreaApplyKind {
        BATCH,
        CHAIN
    }

    public enum PasteMode {
        PRECISE(EnumColor.AQUA),
        FUZZY(EnumColor.AQUA),
        CLEAR(EnumColor.RED),
        FACTORY(EnumColor.AQUA);

        private final EnumColor messageColor;

        PasteMode(EnumColor messageColor) {
            this.messageColor = messageColor;
        }

        public Component modeDisplayName() {
            return Component.translatable("mekccupgrades.paste_mode." + name().toLowerCase(Locale.ROOT));
        }

        public EnumColor messageColor() {
            return messageColor;
        }

        public PasteMode next() {
            return switch (this) {
                case PRECISE -> FUZZY;
                case FUZZY -> CLEAR;
                case CLEAR -> FACTORY;
                case FACTORY -> PRECISE;
            };
        }

        public static PasteMode byIndex(int index) {
            PasteMode[] values = values();
            if (index < 0 || index >= values.length) {
                return PRECISE;
            }
            return values[index];
        }
    }

    private ConfigCardUpgradeHelper() {
    }

    public static CompoundTag appendUpgradeData(IUpgradeTile tile, CompoundTag data) {
        if (!tile.supportsUpgrades()) {
            return data;
        }
        CompoundTag upgradeData = new CompoundTag();
        Upgrade.saveMap(getInstalledUpgrades(tile.getComponent()), upgradeData);
        data.put(UPGRADE_COPY_KEY, upgradeData);
        return data;
    }

    public static CompoundTag appendFactoryData(BlockEntity tile, CompoundTag data) {
        BlockState state = tile.getBlockState();
        BaseTier standardTier = getCurrentStandardFactoryTier(state);
        String extraTier = getCurrentExtraFactoryTierSerialized(tile);
        if (extraTier != null) {
            data.putString(EXTRA_FACTORY_TIER_COPY_KEY, extraTier);
            data.remove(FACTORY_TIER_COPY_KEY);
        } else if (standardTier != null && isStandardFactory(state)) {
            data.putString(FACTORY_TIER_COPY_KEY, standardTier == null ? BaseTier.BASIC.getSerializedName() : standardTier.getSerializedName());
            data.remove(EXTRA_FACTORY_TIER_COPY_KEY);
        } else {
            data.remove(FACTORY_TIER_COPY_KEY);
            data.remove(EXTRA_FACTORY_TIER_COPY_KEY);
        }
        return data;
    }

    public static boolean hasUpgradeData(CompoundTag data) {
        return data.contains(UPGRADE_COPY_KEY);
    }

    public static boolean hasFactoryData(CompoundTag data) {
        return data.contains(FACTORY_TIER_COPY_KEY, Tag.TAG_STRING) || data.contains(EXTRA_FACTORY_TIER_COPY_KEY, Tag.TAG_STRING);
    }

    @Nullable
    public static BaseTier getStoredFactoryTier(CompoundTag data) {
        if (data.contains(FACTORY_TIER_COPY_KEY, Tag.TAG_STRING)) {
            String serializedName = data.getString(FACTORY_TIER_COPY_KEY);
            for (BaseTier tier : BaseTier.values()) {
                if (tier.getSerializedName().equals(serializedName)) {
                    return tier;
                }
            }
        }
        String dataName = getStoredDataName(data);
        if (dataName != null) {
            for (BaseTier tier : BaseTier.values()) {
                if (dataName.contains(tier.getSerializedName())) {
                    return tier;
                }
            }
        }
        return null;
    }

    @Nullable
    public static String getStoredExtraFactoryTier(CompoundTag data) {
        if (data.contains(EXTRA_FACTORY_TIER_COPY_KEY, Tag.TAG_STRING)) {
            return data.getString(EXTRA_FACTORY_TIER_COPY_KEY);
        }
        BlockEntityType<?> storedType = getStoredTileType(data);
        if (storedType == null) {
            return null;
        }
        ResourceLocation key = ForgeRegistries.BLOCK_ENTITY_TYPES.getKey(storedType);
        if (key == null) {
            return inferExtraTierFromString(getStoredDataName(data));
        }
        String inferred = inferExtraTierFromString(key.getPath());
        if (inferred != null) {
            return inferred;
        }
        String dataName = getStoredDataName(data);
        return inferExtraTierFromString(dataName);
    }

    public static CompoundTag getConfigurationOnlyData(CompoundTag data) {
        CompoundTag copy = data.copy();
        copy.remove(UPGRADE_COPY_KEY);
        copy.remove(FACTORY_TIER_COPY_KEY);
        copy.remove(EXTRA_FACTORY_TIER_COPY_KEY);
        return copy;
    }

    public static boolean hasCardData(ItemStack stack) {
        CompoundTag data = ItemDataUtils.getCompound(stack, NBTConstants.DATA);
        return !data.isEmpty() && (getStoredTileType(data) != null || hasUpgradeData(data) || hasFactoryData(data));
    }

    public static boolean canUseBatchMode(ItemStack stack) {
        return isClearMode(stack) || hasCardData(stack);
    }

    public static PasteMode getPasteMode(ItemStack stack) {
        CompoundTag dataMap = ItemDataUtils.getDataMapIfPresent(stack);
        if (dataMap != null && dataMap.contains(PASTE_MODE_KEY, Tag.TAG_INT)) {
            return PasteMode.byIndex(dataMap.getInt(PASTE_MODE_KEY));
        }
        return ItemDataUtils.getBoolean(stack, FUZZY_MODE_KEY) ? PasteMode.FUZZY : PasteMode.PRECISE;
    }

    public static boolean isFuzzyMode(ItemStack stack) {
        return getPasteMode(stack) == PasteMode.FUZZY;
    }

    public static boolean isClearMode(ItemStack stack) {
        return getPasteMode(stack) == PasteMode.CLEAR;
    }

    public static boolean isFactoryMode(ItemStack stack) {
        return getPasteMode(stack) == PasteMode.FACTORY;
    }

    public static PasteMode togglePasteMode(ItemStack stack) {
        PasteMode nextMode = getPasteMode(stack).next();
        ItemDataUtils.setInt(stack, PASTE_MODE_KEY, nextMode.ordinal());
        return nextMode;
    }

    public static Component getModeSwitchMessage(PasteMode mode) {
        return Component.translatable("message.mekccupgrades.mode_switched", mode.modeDisplayName());
    }

    public static boolean canStackCleanFactory(ItemStack stack) {
        CompoundTag dataMap = ItemDataUtils.getDataMapIfPresent(stack);
        return dataMap == null || dataMap.isEmpty();
    }

    @Nullable
    public static BlockEntityType<?> getStoredTileType(CompoundTag data) {
        if (!data.contains(NBTConstants.DATA_TYPE, Tag.TAG_STRING)) {
            return null;
        }
        ResourceLocation tileRegistryName = ResourceLocation.tryParse(data.getString(NBTConstants.DATA_TYPE));
        return tileRegistryName == null ? null : ForgeRegistries.BLOCK_ENTITY_TYPES.getValue(tileRegistryName);
    }

    @Nullable
    private static String getStoredDataName(CompoundTag data) {
        return data.contains(NBTConstants.DATA_NAME, Tag.TAG_STRING) ? data.getString(NBTConstants.DATA_NAME) : null;
    }

    /**
     * Mekanism's default {@link IConfigCardAccess#isConfigurationDataCompatible} only allows the exact same
     * {@link BlockEntityType}. Addon factories (e.g. More Machine quantum tiers) use different registry IDs for the same
     * machine line as base Mekanism; normalize paths so chemical_infuser matches quantum_chemical_infusing_factory, etc.
     */
    private static String normalizeMachineFamilyPath(String path) {
        String p = path.toLowerCase(Locale.ROOT);
        String[] tierPrefixes = {
              "quantum_", "ultimate_", "overclocked_", "infinite_", "absolute_", "cosmic_", "supreme_",
              "elite_", "advanced_", "basic_"
        };
        boolean changed;
        do {
            changed = false;
            for (String pre : tierPrefixes) {
                if (p.startsWith(pre)) {
                    p = p.substring(pre.length());
                    changed = true;
                    break;
                }
            }
        } while (changed);
        if (p.endsWith("_infusing_factory")) {
            p = p.replace("_infusing_factory", "_infuser");
        } else if (p.endsWith("_factory")) {
            p = p.substring(0, p.length() - "_factory".length());
        }
        return p;
    }

    private static boolean isConfigurationCompatibleForPaste(IConfigCardAccess access, BlockEntityType<?> storedType) {
        if (access.isConfigurationDataCompatible(storedType)) {
            return true;
        }
        BlockEntityType<?> targetType = access.getConfigurationDataType();
        ResourceLocation storedId = ForgeRegistries.BLOCK_ENTITY_TYPES.getKey(storedType);
        ResourceLocation targetId = ForgeRegistries.BLOCK_ENTITY_TYPES.getKey(targetType);
        if (storedId == null || targetId == null) {
            return false;
        }
        return storedId.getNamespace().equals(targetId.getNamespace())
              && normalizeMachineFamilyPath(storedId.getPath()).equals(normalizeMachineFamilyPath(targetId.getPath()));
    }

    @Nullable
    public static Component pasteCardToTarget(Player player, BlockEntity tile, Direction side, ItemStack stack, boolean sendSuccessMessage) {
        BlockState initialState = tile.getBlockState();
        Component failure;
        try {
            failure = pasteCardToTargetUnchecked(player, tile, side, stack, sendSuccessMessage);
        } catch (RuntimeException exception) {
            MekConfigCardUpgradesMod.LOGGER.error("Configuration card operation failed at {}", tile.getBlockPos(), exception);
            failure = Component.translatable("message.mekccupgrades.config_card.internal_error");
        }
        if (failure != null && !isFactoryMode(stack) && tile.getLevel() == player.level()
              && player.level().hasChunkAt(tile.getBlockPos())
              && (player.level().getBlockState(tile.getBlockPos()) != initialState || player.level().getBlockEntity(tile.getBlockPos()) != tile)) {
            return Component.translatable("message.mekccupgrades.factory.partial_failure", failure);
        }
        return failure;
    }

    @Nullable
    private static Component pasteCardToTargetUnchecked(Player player, BlockEntity tile, Direction side, ItemStack stack, boolean sendSuccessMessage) {
        if (!OperationGuard.canUseTarget(player, tile, false)) {
            return Component.translatable("message.mekccupgrades.paste.no_access");
        }
        if (isClearMode(stack)) {
            return clearUpgradesFromTarget(player, tile, sendSuccessMessage);
        }
        CompoundTag data = ItemDataUtils.getCompound(stack, NBTConstants.DATA);
        if (data.isEmpty()) {
            return Component.translatable("message.mekccupgrades.paste.no_data");
        }
        if (isFactoryMode(stack)) {
            return applyFactoryTierToTarget(player, tile, stack, sendSuccessMessage);
        }
        if (isFuzzyMode(stack)) {
            if (!hasUpgradeData(data)) {
                return Component.translatable("message.mekccupgrades.paste.no_upgrade_data");
            }
            if (!(tile instanceof IUpgradeTile upgradeTile) || !upgradeTile.supportsUpgrades()) {
                return Component.translatable("message.mekccupgrades.paste.target_no_upgrades");
            }
            List<Upgrade> unsupported = getUnsupportedDesiredUpgrades(upgradeTile.getComponent(), getStoredUpgrades(data));
            Component failure = validateFuzzyPaste(player, upgradeTile, data);
            if (failure != null) {
                return failure;
            }
            Component applyFailure = applyStoredUpgrades(player, upgradeTile, data, true);
            if (applyFailure != null) {
                return applyFailure;
            }
            if (sendSuccessMessage) {
                player.sendSystemMessage(MekanismUtils.logFormat(EnumColor.DARK_GREEN, Component.translatable("message.mekccupgrades.paste.fuzzy_success")));
                if (!unsupported.isEmpty()) {
                    player.sendSystemMessage(MekanismUtils.logFormat(EnumColor.YELLOW, buildUnsupportedUpgradeMessage(tile, unsupported)));
                }
                if (player instanceof ServerPlayer serverPlayer) {
                    MekanismCriteriaTriggers.CONFIGURATION_CARD.trigger(serverPlayer, false);
                }
            }
            return null;
        }
        Optional<IConfigCardAccess> configCardSupport = CapabilityUtils.getCapability(tile, Capabilities.CONFIG_CARD, side).resolve();
        if (configCardSupport.isEmpty()) {
            return Component.translatable("message.mekccupgrades.paste.no_config_card");
        }
        BlockEntityType<?> storedType = getStoredTileType(data);
        if (storedType == null) {
            return Component.translatable("message.mekccupgrades.paste.invalid_data");
        }
        IConfigCardAccess configCardAccess = configCardSupport.get();
        boolean compatibleBeforeFactory = isConfigurationCompatibleForPaste(configCardAccess, storedType);
        if (hasFactoryData(data)) {
            // Precise mode should only apply factory tier for compatible machine families.
            if (!compatibleBeforeFactory) {
                return MekanismLang.CONFIG_CARD_UNEQUAL.translate();
            }
            if (hasUpgradeData(data) && getStoredExtraFactoryTier(data) == null && !canBridgeToRecipeFactory(tile, data)) {
                Component materialFailure = validateUpgradeMaterialsBeforeFactory(player, tile, data);
                if (materialFailure != null) {
                    return materialFailure;
                }
            }
            Component factoryFailure = applyFactoryTierToTarget(player, tile, stack, false);
            if (factoryFailure != null) {
                return factoryFailure;
            }
            BlockEntity refreshed = player.level().getBlockEntity(tile.getBlockPos());
            if (refreshed == null) {
                return Component.translatable("message.mekccupgrades.paste.target_missing");
            }
            tile = refreshed;
            configCardSupport = CapabilityUtils.getCapability(tile, Capabilities.CONFIG_CARD, side).resolve();
            if (configCardSupport.isEmpty()) {
                return Component.translatable("message.mekccupgrades.paste.no_config_card");
            }
            configCardAccess = configCardSupport.get();
        }
        if (!isConfigurationCompatibleForPaste(configCardAccess, storedType)) {
            return MekanismLang.CONFIG_CARD_UNEQUAL.translate();
        }
        IUpgradeTile upgradeTile = tile instanceof IUpgradeTile typedUpgradeTile && typedUpgradeTile.supportsUpgrades() ? typedUpgradeTile : null;
        if (hasUpgradeData(data)) {
            if (upgradeTile == null) {
                return Component.translatable("message.mekccupgrades.paste.target_no_upgrades");
            }
            Component failure = validatePaste(player, upgradeTile, data);
            if (failure != null) {
                return failure;
            }
        }
        if (hasUpgradeData(data) && upgradeTile != null) {
            Component applyFailure = applyStoredUpgrades(player, upgradeTile, data, false);
            if (applyFailure != null) {
                return applyFailure;
            }
        }
        configCardAccess.setConfigurationData(player, getConfigurationOnlyData(data));
        configCardAccess.configurationDataSet();
        if (sendSuccessMessage) {
            player.sendSystemMessage(MekanismUtils.logFormat(EnumColor.DARK_GREEN,
                  MekanismLang.CONFIG_CARD_SET.translate(EnumColor.INDIGO, TextComponentUtil.translate(data.getString(NBTConstants.DATA_NAME)))));
            if (player instanceof ServerPlayer serverPlayer) {
                MekanismCriteriaTriggers.CONFIGURATION_CARD.trigger(serverPlayer, false);
            }
        }
        return null;
    }

    public static void batchPasteFromCard(ServerPlayer player, InteractionHand hand, BlockPos firstPos, BlockPos secondPos, Direction side) {
        Level level = player.level();
        ItemStack stack = player.getItemInHand(hand);
        if (!(stack.getItem() instanceof ItemConfigurationCard) || !OperationGuard.acceptRequest(player, true)) {
            return;
        }
        if (!OperationLimits.validBox(firstPos.getX(), firstPos.getY(), firstPos.getZ(), secondPos.getX(), secondPos.getY(), secondPos.getZ())
              || !OperationGuard.canUsePosition(player, firstPos, false) || !OperationGuard.canUsePosition(player, secondPos, false)) {
            player.sendSystemMessage(Component.translatable("message.mekccupgrades.batch.invalid_area"));
            return;
        }
        boolean clearMode = isClearMode(stack);
        boolean factoryMode = isFactoryMode(stack);
        if (!clearMode && !hasCardData(stack)) {
            player.sendSystemMessage(MekanismUtils.logFormat(EnumColor.RED, Component.translatable("message.mekccupgrades.batch.no_card_data")));
            return;
        }
        int minX = Math.min(firstPos.getX(), secondPos.getX());
        int minY = Math.min(firstPos.getY(), secondPos.getY());
        int minZ = Math.min(firstPos.getZ(), secondPos.getZ());
        int maxX = Math.max(firstPos.getX(), secondPos.getX());
        int maxY = Math.max(firstPos.getY(), secondPos.getY());
        int maxZ = Math.max(firstPos.getZ(), secondPos.getZ());
        List<BlockEntity> targets = new ArrayList<>();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        CompoundTag data = ItemDataUtils.getCompound(stack, NBTConstants.DATA);
        BlockEntityType<?> storedType = getStoredTileType(data);
        boolean fuzzy = isFuzzyMode(stack);
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    cursor.set(x, y, z);
                    if (!OperationGuard.canUsePosition(player, cursor, false)) {
                        continue;
                    }
                    BlockEntity target = level.getBlockEntity(cursor);
                    if (target == null) {
                        continue;
                    }
                    if (clearMode) {
                        if (!(target instanceof IUpgradeTile upgradeTile) || !upgradeTile.supportsUpgrades() || !hasInstalledUpgrades(upgradeTile.getComponent())) {
                            continue;
                        }
                    } else if (factoryMode) {
                        if (!canTargetFactoryTier(target, data)) {
                            continue;
                        }
                    } else if (fuzzy) {
                        if (!(target instanceof IUpgradeTile upgradeTile) || !upgradeTile.supportsUpgrades()) {
                            continue;
                        }
                    } else {
                        Optional<IConfigCardAccess> support = CapabilityUtils.getCapability(target, Capabilities.CONFIG_CARD, side).resolve();
                        if (support.isEmpty() || storedType == null || !isConfigurationCompatibleForPaste(support.get(), storedType)) {
                            continue;
                        }
                    }
                    targets.add(target);
                    if (targets.size() > OperationLimits.MAX_TARGETS) {
                        player.sendSystemMessage(Component.translatable("message.mekccupgrades.batch.too_many_targets", OperationLimits.MAX_TARGETS));
                        return;
                    }
                }
            }
        }
        handleBatchTargets(player, stack, side, firstPos, targets, clearMode, factoryMode, isFuzzyMode(stack), data, AreaApplyKind.BATCH);
    }

    public static void batchPasteFromPositions(ServerPlayer player, InteractionHand hand, BlockPos origin, Collection<BlockPos> positions, Direction side) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(stack.getItem() instanceof ItemConfigurationCard) || !OperationGuard.acceptRequest(player, true)
              || !OperationGuard.canUsePosition(player, origin, true)) {
            return;
        }
        if (positions.size() > OperationLimits.MAX_TARGETS) {
            player.sendSystemMessage(Component.translatable("message.mekccupgrades.batch.too_many_targets", OperationLimits.MAX_TARGETS));
            return;
        }
        boolean clearMode = isClearMode(stack);
        boolean factoryMode = isFactoryMode(stack);
        if (!clearMode && !hasCardData(stack)) {
            player.sendSystemMessage(MekanismUtils.logFormat(EnumColor.RED, Component.translatable("message.mekccupgrades.chain.no_card_data")));
            return;
        }
        CompoundTag data = ItemDataUtils.getCompound(stack, NBTConstants.DATA);
        BlockEntityType<?> storedType = getStoredTileType(data);
        boolean fuzzy = isFuzzyMode(stack);
        List<BlockEntity> targets = new ArrayList<>();
        for (BlockPos pos : new LinkedHashSet<>(positions)) {
            if (!OperationGuard.canUsePosition(player, pos, false)) {
                continue;
            }
            BlockEntity target = player.level().getBlockEntity(pos);
            if (target == null) {
                continue;
            }
            if (clearMode) {
                if (!(target instanceof IUpgradeTile upgradeTile) || !upgradeTile.supportsUpgrades() || !hasInstalledUpgrades(upgradeTile.getComponent())) {
                    continue;
                }
            } else if (factoryMode) {
                if (!canTargetFactoryTier(target, data)) {
                    continue;
                }
            } else if (fuzzy) {
                if (!(target instanceof IUpgradeTile upgradeTile) || !upgradeTile.supportsUpgrades()) {
                    continue;
                }
            } else {
                Optional<IConfigCardAccess> support = CapabilityUtils.getCapability(target, Capabilities.CONFIG_CARD, side).resolve();
                if (support.isEmpty() || storedType == null || !isConfigurationCompatibleForPaste(support.get(), storedType)) {
                    continue;
                }
            }
            targets.add(target);
        }
        handleBatchTargets(player, stack, side, origin, targets, clearMode, factoryMode, fuzzy, data, AreaApplyKind.CHAIN);
    }

    private static void handleBatchTargets(ServerPlayer player, ItemStack stack, Direction side, BlockPos origin, List<BlockEntity> targets, boolean clearMode, boolean factoryMode, boolean fuzzy, CompoundTag data, AreaApplyKind volume) {
        targets.sort(Comparator.comparingDouble(tile -> tile.getBlockPos().distSqr(origin)));
        if (targets.isEmpty()) {
            Component message = Component.translatable(switch (volume) {
                case BATCH -> clearMode ? "message.mekccupgrades.batch.none_clear"
                      : factoryMode ? "message.mekccupgrades.batch.none_factory"
                      : "message.mekccupgrades.batch.none_paste";
                case CHAIN -> clearMode ? "message.mekccupgrades.chain.none_clear"
                      : factoryMode ? "message.mekccupgrades.chain.none_factory"
                      : "message.mekccupgrades.chain.none_paste";
            });
            player.sendSystemMessage(MekanismUtils.logFormat(EnumColor.RED, message));
            return;
        }
        int successCount = 0;
        Set<Component> skippedMessages = new LinkedHashSet<>();
        for (BlockEntity target : targets) {
            if (fuzzy && target instanceof IUpgradeTile upgradeTile) {
                List<Upgrade> unsupported = getUnsupportedDesiredUpgrades(upgradeTile.getComponent(), getStoredUpgrades(data));
                if (!unsupported.isEmpty()) {
                    skippedMessages.add(buildUnsupportedUpgradeMessage(target, unsupported));
                }
            }
            Component failure = pasteCardToTarget(player, target, side, stack, false);
            if (failure != null) {
                BlockPos failedPos = target.getBlockPos();
                if (fuzzy && !skippedMessages.isEmpty()) {
                    sendSkippedUpgradeMessages(player, skippedMessages);
                }
                String stoppedKey = switch (volume) {
                    case BATCH -> clearMode ? "message.mekccupgrades.batch.stopped_clear"
                          : factoryMode ? "message.mekccupgrades.batch.stopped_factory"
                          : "message.mekccupgrades.batch.stopped_paste";
                    case CHAIN -> clearMode ? "message.mekccupgrades.chain.stopped_clear"
                          : factoryMode ? "message.mekccupgrades.chain.stopped_factory"
                          : "message.mekccupgrades.chain.stopped_paste";
                };
                player.sendSystemMessage(MekanismUtils.logFormat(EnumColor.RED,
                      Component.translatable(stoppedKey, failedPos.getX(), failedPos.getY(), failedPos.getZ(), failure)));
                return;
            }
            successCount++;
        }
        if (successCount > 0) {
            MekanismCriteriaTriggers.CONFIGURATION_CARD.trigger(player, false);
            String doneKey = switch (volume) {
                case BATCH -> clearMode ? "message.mekccupgrades.batch.done_clear"
                      : factoryMode ? "message.mekccupgrades.batch.done_factory"
                      : "message.mekccupgrades.batch.done_paste";
                case CHAIN -> clearMode ? "message.mekccupgrades.chain.done_clear"
                      : factoryMode ? "message.mekccupgrades.chain.done_factory"
                      : "message.mekccupgrades.chain.done_paste";
            };
            Component success = Component.translatable(doneKey, successCount);
            player.sendSystemMessage(MekanismUtils.logFormat(EnumColor.DARK_GREEN, success));
            if (fuzzy && !skippedMessages.isEmpty()) {
                sendSkippedUpgradeMessages(player, skippedMessages);
            }
        }
    }

    public static void handleBlockAction(ServerPlayer player, InteractionHand hand, BlockPos pos, Direction side) {
        Level level = player.level();
        if (!OperationGuard.acceptRequest(player, false) || !OperationGuard.canUsePosition(player, pos, true)) {
            return;
        }
        ItemStack stack = player.getItemInHand(hand);
        if (!(stack.getItem() instanceof ItemConfigurationCard)) {
            return;
        }
        Collection<BlockPos> ultiminePositions = UltimineCompat.isPressed(player) ? UltimineCompat.getCachedPositions(player, pos, side) : List.of();
        if (!ultiminePositions.isEmpty()) {
            batchPasteFromPositions(player, hand, pos, ultiminePositions, side);
            return;
        }
        BlockEntity tile = level.getBlockEntity(pos);
        if (tile == null) {
            return;
        }
        if (!canUseBatchMode(stack)) {
            return;
        }
        Component failure = pasteCardToTarget(player, tile, side, stack, true);
        if (failure != null) {
            player.sendSystemMessage(MekanismUtils.logFormat(EnumColor.RED, failure));
        }
    }

    @Nullable
    public static Component clearUpgradesFromTarget(Player player, BlockEntity tile, boolean sendSuccessMessage) {
        if (!OperationGuard.canUseTarget(player, tile, false)) {
            return Component.translatable("message.mekccupgrades.paste.no_access");
        }
        if (!(tile instanceof IUpgradeTile upgradeTile) || !upgradeTile.supportsUpgrades()) {
            return Component.translatable("message.mekccupgrades.clear.target_no_upgrades");
        }
        TileComponentUpgrade component = upgradeTile.getComponent();
        if (!hasInstalledUpgrades(component)) {
            return Component.translatable("message.mekccupgrades.clear.no_upgrades");
        }
        Component failure = validateClear(player, upgradeTile);
        if (failure != null) {
            return failure;
        }
        Component applyFailure = applyClear(player, upgradeTile);
        if (applyFailure != null) {
            return applyFailure;
        }
        if (sendSuccessMessage) {
            player.sendSystemMessage(MekanismUtils.logFormat(EnumColor.DARK_GREEN, Component.translatable("message.mekccupgrades.clear.success")));
        }
        return null;
    }

    @Nullable
    public static Component validatePaste(Player player, IUpgradeTile tile, CompoundTag data) {
        if (!tile.supportsUpgrades()) {
            return null;
        }
        TileComponentUpgrade component = tile.getComponent();
        Map<Upgrade, Integer> desired = getStoredUpgrades(data);
        InventorySimulation inventory = new InventorySimulation(player.getInventory());
        BlockEntity boundWap = CardSlotBagItem.getFirstBoundWirelessAccessPoint(player);
        for (Upgrade upgrade : Upgrade.values()) {
            int current = component.getUpgrades(upgrade);
            int target = desired.getOrDefault(upgrade, 0);
            if (target > 0 && !component.supports(upgrade)) {
                Component tileName = tile instanceof BlockEntity be ? be.getBlockState().getBlock().getName() : Component.translatable("message.mekccupgrades.generic_machine");
                return Component.translatable("message.mekccupgrades.paste.tile_no_upgrade", tileName, UpgradeUtils.getStack(upgrade).getHoverName());
            }
            if (!player.getAbilities().instabuild) {
                if (target > current && !inventory.remove(UpgradeUtils.getStack(upgrade), target - current)) {
                    int need = target - current;
                    ItemStack request = UpgradeUtils.getStack(upgrade, need);
                    if (boundWap != null && Ae2MaterialBridge.countAccessible(player.getInventory(), request, boundWap) >= need) {
                        continue;
                    }
                    return openCraftRequestOrMissing(player, boundWap, request, Component.translatable("message.mekccupgrades.paste.missing_upgrade", UpgradeUtils.getStack(upgrade).getHoverName()));
                }

            }
        }
        return validateUpgradeReturns(player, component, desired, inventory, false);
    }

    @Nullable
    public static Component validateFuzzyPaste(Player player, IUpgradeTile tile, CompoundTag data) {
        if (!tile.supportsUpgrades()) {
            return null;
        }
        TileComponentUpgrade component = tile.getComponent();
        Map<Upgrade, Integer> desired = getStoredUpgrades(data);
        InventorySimulation inventory = new InventorySimulation(player.getInventory());
        BlockEntity boundWap = CardSlotBagItem.getFirstBoundWirelessAccessPoint(player);
        for (Upgrade upgrade : Upgrade.values()) {
            if (!component.supports(upgrade)) {
                continue;
            }
            int current = component.getUpgrades(upgrade);
            int target = desired.getOrDefault(upgrade, 0);
            if (!player.getAbilities().instabuild) {
                if (target > current && !inventory.remove(UpgradeUtils.getStack(upgrade), target - current)) {
                    int need = target - current;
                    ItemStack request = UpgradeUtils.getStack(upgrade, need);
                    if (boundWap != null && Ae2MaterialBridge.countAccessible(player.getInventory(), request, boundWap) >= need) {
                        continue;
                    }
                    return openCraftRequestOrMissing(player, boundWap, request, Component.translatable("message.mekccupgrades.paste.missing_upgrade", UpgradeUtils.getStack(upgrade).getHoverName()));
                }

            }
        }
        return validateUpgradeReturns(player, component, desired, inventory, true);
    }

    @Nullable
    private static Component validateUpgradeReturns(Player player, TileComponentUpgrade component, Map<Upgrade, Integer> desired,
          InventorySimulation inventory, boolean fuzzy) {
        if (player.getAbilities().instabuild) {
            return null;
        }
        boolean removing = false;
        for (Upgrade upgrade : Upgrade.values()) {
            if ((!fuzzy || component.supports(upgrade)) && component.getUpgrades(upgrade) > desired.getOrDefault(upgrade, 0)) {
                removing = true;
                break;
            }
        }
        if (removing && !inventory.insert(component.getUpgradeOutputSlot().getStack())) {
            return Component.translatable("message.mekccupgrades.paste.inventory_full");
        }
        for (Upgrade upgrade : Upgrade.values()) {
            if (fuzzy && !component.supports(upgrade)) {
                continue;
            }
            int returned = component.getUpgrades(upgrade) - desired.getOrDefault(upgrade, 0);
            if (returned > 0 && !inventory.insert(UpgradeUtils.getStack(upgrade, returned))) {
                return Component.translatable("message.mekccupgrades.paste.inventory_full");
            }
        }
        return null;
    }

    @Nullable
    public static Component validateClear(Player player, IUpgradeTile tile) {
        if (!tile.supportsUpgrades()) {
            return null;
        }
        if (player.getAbilities().instabuild) {
            return null;
        }
        TileComponentUpgrade component = tile.getComponent();
        InventorySimulation inventory = new InventorySimulation(player.getInventory());
        if (!inventory.insert(component.getUpgradeOutputSlot().getStack())) {
            return Component.translatable("message.mekccupgrades.clear.inventory_full");
        }
        for (Upgrade upgrade : Upgrade.values()) {
            int current = component.getUpgrades(upgrade);
            if (current > 0 && !inventory.insert(UpgradeUtils.getStack(upgrade, current))) {
                return Component.translatable("message.mekccupgrades.clear.inventory_full");
            }
        }
        return null;
    }

    @Nullable
    private static Component applyStoredUpgrades(Player player, IUpgradeTile tile, CompoundTag data, boolean fuzzy) {
        TileComponentUpgrade component = tile.getComponent();
        Map<Upgrade, Integer> desired = getStoredUpgrades(data);
        Map<Upgrade, Integer> reserved = new EnumMap<>(Upgrade.class);
        BlockEntity boundWap = CardSlotBagItem.getFirstBoundWirelessAccessPoint(player);
        try {
            // Reserve every addition before changing any installed upgrades.
            for (Upgrade upgrade : Upgrade.values()) {
                if (fuzzy && !component.supports(upgrade)) {
                    continue;
                }
                int needed = desired.getOrDefault(upgrade, 0) - component.getUpgrades(upgrade);
                if (needed > 0 && !player.getAbilities().instabuild) {
                    ItemStack request = UpgradeUtils.getStack(upgrade, needed);
                    if (!Ae2MaterialBridge.consumeAccessible(player, request, needed, boundWap)) {
                        return Component.translatable("message.mekccupgrades.paste.missing_upgrade", request.getHoverName());
                    }
                    reserved.put(upgrade, needed);
                }
            }
            for (Upgrade upgrade : Upgrade.values()) {
                if (fuzzy && !component.supports(upgrade)) {
                    continue;
                }
                if (!removeUpgradesTo(player, component, upgrade, desired.getOrDefault(upgrade, 0))) {
                    return Component.translatable("message.mekccupgrades.config_card.internal_error");
                }
            }
            for (Upgrade upgrade : Upgrade.values()) {
                if (fuzzy && !component.supports(upgrade)) {
                    continue;
                }
                int needed = desired.getOrDefault(upgrade, 0) - component.getUpgrades(upgrade);
                if (needed > 0) {
                    int before = component.getUpgrades(upgrade);
                    int added;
                    try {
                        component.addUpgrades(upgrade, needed);
                    } finally {
                        // Mekanism updates its count before recalculation callbacks, which may throw.
                        int installed = Math.max(0, Math.min(needed, component.getUpgrades(upgrade) - before));
                        if (!player.getAbilities().instabuild) {
                            reserved.computeIfPresent(upgrade, (key, amount) -> Math.max(0, amount - installed));
                        }
                    }
                    added = component.getUpgrades(upgrade) - before;
                    if (added != needed) {
                        return Component.translatable("message.mekccupgrades.config_card.internal_error");
                    }
                }
            }
            return null;
        } finally {
            for (Map.Entry<Upgrade, Integer> entry : reserved.entrySet()) {
                if (entry.getValue() > 0) {
                    Ae2MaterialBridge.refund(player, UpgradeUtils.getStack(entry.getKey(), entry.getValue()));
                }
            }
            player.getInventory().setChanged();
        }
    }

    private static boolean removeUpgradesTo(Player player, TileComponentUpgrade component, Upgrade upgrade, int target) {
        int current = component.getUpgrades(upgrade);
        while (current > target) {
            // Preserve existing output before asking Mekanism to put a removed upgrade there.
            drainUpgradeOutput(player, component);
            try {
                component.removeUpgrade(upgrade, false);
            } finally {
                int removed = Math.max(0, current - component.getUpgrades(upgrade));
                ItemStack output = component.getUpgradeOutputSlot().extractItem(Integer.MAX_VALUE, Action.EXECUTE, AutomationType.MANUAL);
                int produced = output.is(UpgradeUtils.getStack(upgrade).getItem()) ? output.getCount() : 0;
                Ae2MaterialBridge.refund(player, output);
                // A recalculation exception can happen after the count changed but before output insertion.
                if (removed > produced) {
                    Ae2MaterialBridge.refund(player, UpgradeUtils.getStack(upgrade, removed - produced));
                }
            }
            int remaining = component.getUpgrades(upgrade);
            if (remaining >= current) {
                return false;
            }
            current = remaining;
        }
        return true;
    }

    private static void drainUpgradeOutput(Player player, TileComponentUpgrade component) {
        ItemStack extracted = component.getUpgradeOutputSlot().extractItem(Integer.MAX_VALUE, Action.EXECUTE, AutomationType.MANUAL);
        if (!extracted.isEmpty()) {
            Ae2MaterialBridge.refund(player, extracted);
        }
    }

    @Nullable
    private static Component applyClear(Player player, IUpgradeTile tile) {
        TileComponentUpgrade component = tile.getComponent();
        for (Upgrade upgrade : Upgrade.values()) {
            if (!removeUpgradesTo(player, component, upgrade, 0)) {
                return Component.translatable("message.mekccupgrades.config_card.internal_error");
            }
        }
        return null;
    }

    public static boolean fillSupportedUpgrades(Player player, IUpgradeTile tile) {
        if (!(tile instanceof BlockEntity blockEntity) || !OperationGuard.canUseTarget(player, blockEntity, false)) {
            return false;
        }
        if (!tile.supportsUpgrades()) {
            return false;
        }
        TileComponentUpgrade component = tile.getComponent();
        boolean changed = false;
        for (Upgrade upgrade : Upgrade.values()) {
            if (!component.supports(upgrade)) {
                continue;
            }
            int current = component.getUpgrades(upgrade);
            int needed = upgrade.getMax() - current;
            if (needed <= 0) {
                continue;
            }
            int toAdd = needed;
            if (!player.getAbilities().instabuild) {
                toAdd = Math.min(needed, countInInventory(player.getInventory(), UpgradeUtils.getStack(upgrade).getItem(), CardSlotBagItem.getFirstBoundWirelessAccessPoint(player)));
                if (toAdd <= 0) {
                    continue;
                }
                toAdd = Ae2MaterialBridge.extractAccessible(player, UpgradeUtils.getStack(upgrade, toAdd), toAdd,
                      CardSlotBagItem.getFirstBoundWirelessAccessPoint(player));
                if (toAdd <= 0) {
                    continue;
                }
            }
            int before = component.getUpgrades(upgrade);
            try {
                component.addUpgrades(upgrade, toAdd);
            } finally {
                int installed = Math.max(0, Math.min(toAdd, component.getUpgrades(upgrade) - before));
                if (!player.getAbilities().instabuild && installed < toAdd) {
                    Ae2MaterialBridge.refund(player, UpgradeUtils.getStack(upgrade, toAdd - installed));
                }
            }
            if (component.getUpgrades(upgrade) > before) {
                changed = true;
            }
        }
        if (changed) {
            player.getInventory().setChanged();
        }
        return changed;
    }

    private static int countInInventory(Inventory inventory, Item item, @Nullable BlockEntity boundWap) {
        return Ae2MaterialBridge.countAccessible(inventory, item, boundWap);
    }

    @Nullable
    private static Component applyFactoryTierToTarget(Player player, BlockEntity tile, ItemStack stack, boolean sendSuccessMessage) {
        Level level = player.level();
        BlockPos pos = tile.getBlockPos();
        BlockState initialState = level.getBlockState(pos);
        Component failure;
        try {
            failure = applyFactoryTierToTargetUnchecked(player, tile, stack, sendSuccessMessage);
        } catch (RuntimeException exception) {
            MekConfigCardUpgradesMod.LOGGER.error("Factory upgrade failed at {}", pos, exception);
            failure = Component.translatable("message.mekccupgrades.config_card.internal_error");
        }
        if (failure != null && (level.getBlockState(pos) != initialState || level.getBlockEntity(pos) != tile)) {
            return Component.translatable("message.mekccupgrades.factory.partial_failure", failure);
        }
        return failure;
    }

    @Nullable
    private static Component applyFactoryTierToTargetUnchecked(Player player, BlockEntity tile, ItemStack stack, boolean sendSuccessMessage) {
        CompoundTag data = ItemDataUtils.getCompound(stack, NBTConstants.DATA);
        String extraTier = getStoredExtraFactoryTier(data);
        if (extraTier != null) {
            return applyExtraFactoryTierToTarget(player, tile, extraTier, sendSuccessMessage);
        }
        BaseTier desiredTier = getStoredFactoryTier(data);
        if (desiredTier == null) {
            return Component.translatable("message.mekccupgrades.factory.no_tier_on_card");
        }
        if (!canTargetFactoryTier(tile, data)) {
            return Component.translatable("message.mekccupgrades.factory.target_not_compatible");
        }
        if (canBridgeToRecipeFactory(tile, data)) {
            Component recipeFailure = upgradeRecipeFactoryTowardTier(player, tile, desiredTier, data);
            if (recipeFailure != null) {
                return recipeFailure;
            }
            if (sendSuccessMessage) {
                player.sendSystemMessage(MekanismUtils.logFormat(EnumColor.DARK_GREEN, Component.translatable("message.mekccupgrades.factory.success")));
            }
            return null;
        }
        Component standardFailure = upgradeStandardFactoryTowardTier(player, tile, desiredTier);
        if (standardFailure != null) {
            return standardFailure;
        }
        if (sendSuccessMessage) {
            player.sendSystemMessage(MekanismUtils.logFormat(EnumColor.DARK_GREEN, Component.translatable("message.mekccupgrades.factory.success")));
        }
        return null;
    }

    private static boolean canTargetFactoryTier(BlockEntity tile, CompoundTag data) {
        String storedExtraTier = getStoredExtraFactoryTier(data);
        if (storedExtraTier != null) {
            return canExtraFactoryUpgrade(tile, storedExtraTier) || canBridgeStandardFactoryToExtra(tile) || canBridgeToStandardFactory(tile);
        }
        return getStoredFactoryTier(data) != null && (isStandardFactory(tile.getBlockState()) || canBridgeToStandardFactory(tile) || canBridgeToRecipeFactory(tile, data));
    }

    /**
     * Applies Mekanism standard factory tier installers until {@code desiredTier} is reached (or failure).
     * Used by factory mode and by bridging toward extended (Mekanism Extras) factory tiers.
     */
    @Nullable
    private static Component upgradeStandardFactoryTowardTier(Player player, BlockEntity tile, BaseTier desiredTier) {
        BaseTier currentTier = getCurrentStandardFactoryTier(tile.getBlockState());
        if (currentTier == desiredTier) {
            return null;
        }
        if (currentTier != null && currentTier.ordinal() > desiredTier.ordinal()) {
            return Component.translatable("message.mekccupgrades.factory.target_tier_higher");
        }
        for (BaseTier tier : BaseTier.values()) {
            if (tier == BaseTier.CREATIVE) {
                continue;
            }
            if ((currentTier != null && tier.ordinal() <= currentTier.ordinal()) || tier.ordinal() > desiredTier.ordinal()) {
                continue;
            }
            Component failure = applyTierInstallerStep(player, tile.getBlockPos(), tier);
            if (failure != null) {
                return failure;
            }
            BlockEntity refreshed = player.level().getBlockEntity(tile.getBlockPos());
            if (refreshed == null) {
                return Component.translatable("message.mekccupgrades.factory.tile_missing_after");
            }
            tile = refreshed;
            currentTier = getCurrentStandardFactoryTier(tile.getBlockState());
        }
        BaseTier finalTier = getCurrentStandardFactoryTier(player.level().getBlockState(tile.getBlockPos()));
        if (finalTier != desiredTier) {
            return Component.translatable("message.mekccupgrades.factory.final_tier_mismatch");
        }
        return null;
    }

    /** Materials only: tier changes can alter supported upgrades and return-slot capacity. */
    @Nullable
    private static Component validateUpgradeMaterialsBeforeFactory(Player player, BlockEntity tile, CompoundTag data) {
        if (player.getAbilities().instabuild) {
            return null;
        }
        TileComponentUpgrade component = tile instanceof IUpgradeTile upgradeTile && upgradeTile.supportsUpgrades()
              ? upgradeTile.getComponent() : null;
        BlockEntity boundWap = CardSlotBagItem.getFirstBoundWirelessAccessPoint(player);
        for (Map.Entry<Upgrade, Integer> entry : getStoredUpgrades(data).entrySet()) {
            int installed = component == null ? 0 : component.getUpgrades(entry.getKey());
            int needed = entry.getValue() - installed;
            if (needed > 0) {
                ItemStack request = UpgradeUtils.getStack(entry.getKey(), needed);
                if (Ae2MaterialBridge.countAccessible(player.getInventory(), request, boundWap) < needed) {
                    return openCraftRequestOrMissing(player, boundWap, request,
                          Component.translatable("message.mekccupgrades.paste.missing_upgrade", request.getHoverName()));
                }
            }
        }
        // This is a preflight, not a reservation: applyStoredUpgrades still checks actual extraction after upgrading.
        return null;
    }

    @Nullable
    private static Component applyTierInstallerStep(Player player, BlockPos pos, BaseTier toTier) {
        Level level = player.level();
        BlockState state = level.getBlockState(pos);
        if (Attribute.get(state.getBlock(), AttributeUpgradeable.class) == null) {
            return Component.translatable("message.mekccupgrades.factory.no_standard_upgrade_attr");
        }
        BaseTier fromTier = Attribute.getBaseTier(state.getBlock());
        BlockEntity tile = WorldUtils.getTileEntity(level, pos);
        if (!(tile instanceof ITierUpgradable)) {
            return Component.translatable("message.mekccupgrades.factory.no_standard_upgrade_attr");
        }
        if (tile instanceof TileEntityMekanism tileMek && !tileMek.playersUsing.isEmpty()) {
            return Component.translatable("message.mekccupgrades.factory.in_use");
        }
        ItemStack selected = findTierInstaller(player, fromTier, toTier);
        ItemStack request = selected.isEmpty() ? resolveStandardTierInstallerRequest(toTier) : selected.copyWithCount(1);
        if (!(request.getItem() instanceof ItemTierInstaller installer)
              || installer.getFromTier() != fromTier || installer.getToTier() != toTier) {
            return Component.translatable("message.mekccupgrades.factory.cannot_apply_installer", installerLabel(toTier));
        }
        request = request.copyWithCount(1);
        BlockEntity boundWap = CardSlotBagItem.getFirstBoundWirelessAccessPoint(player);
        boolean reserved = !player.isCreative();
        if (reserved && !Ae2MaterialBridge.consumeAccessible(player, request, 1, boundWap)) {
            return openCraftRequestOrMissing(player, boundWap, request,
                  Component.translatable("message.mekccupgrades.factory.missing_installer", installerLabel(toTier)));
        }
        try {
            // Mekanism owns export/restore, facing, GUI-use checks, synchronization and temporary-stack consumption.
            ItemStack installerStack = request.copy();
            UseOnContext context = new UseOnContext(level, player, InteractionHand.MAIN_HAND, installerStack,
                  new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
            installer.useOn(context);
            BlockEntity upgradedTile = WorldUtils.getTileEntity(level, pos);
            if (upgradedTile == null) {
                return Component.translatable("message.mekccupgrades.factory.tile_missing_after");
            }
            if (getCurrentStandardFactoryTier(level.getBlockState(pos)) != toTier) {
                return Component.translatable("message.mekccupgrades.factory.cannot_apply_installer", installerLabel(toTier));
            }
            return null;
        } finally {
            // Refund only a true no-op. A replacement/partial upgrade keeps its paid installer even if native useOn throws.
            // Never restore old block-entity NBT onto a possibly different block type.
            if (reserved && level.getBlockState(pos) == state && level.getBlockEntity(pos) == tile) {
                Ae2MaterialBridge.refund(player, request);
            }
        }
    }

    @Nullable
    private static Component applyExtraFactoryTierToTarget(Player player, BlockEntity tile, String desiredTier, boolean sendSuccessMessage) {
        List<String> tierChain = extraFactoryUpgradeChain(desiredTier);
        if (tierChain.isEmpty()) {
            return Component.translatable("message.mekccupgrades.factory.extra_tier_unsupported", desiredTier);
        }
        if (!canExtraFactoryUpgrade(tile, desiredTier)) {
            Component bridgeFailure = bridgeStandardFactoryToExtra(player, tile.getBlockPos(), desiredTier);
            if (bridgeFailure != null) {
                return bridgeFailure;
            }
            BlockEntity bridgedTile = player.level().getBlockEntity(tile.getBlockPos());
            if (bridgedTile == null) {
                return Component.translatable("message.mekccupgrades.factory.tile_missing_after");
            }
            tile = bridgedTile;
        }
        if (!canExtraFactoryUpgrade(tile, desiredTier)) {
            return Component.translatable("message.mekccupgrades.factory.extra_not_supported");
        }
        String currentTier = getCurrentExtraFactoryTierSerialized(tile);
        if (desiredTier.equals(currentTier)) {
            if (sendSuccessMessage) {
                player.sendSystemMessage(MekanismUtils.logFormat(EnumColor.DARK_GREEN, Component.translatable("message.mekccupgrades.factory.success")));
            }
            return null;
        }
        for (String tier : tierChain) {
            if ((currentTier != null && extraTierIndex(tier) <= extraTierIndex(currentTier)) || extraTierIndex(tier) > extraTierIndex(desiredTier)) {
                continue;
            }
            Component failure = applyExtraTierInstallerStep(player, tile.getBlockPos(), tier);
            if (failure != null) {
                return failure;
            }
        }
        BlockEntity finalTile = player.level().getBlockEntity(tile.getBlockPos());
        String finalTier = finalTile == null ? null : getCurrentExtraFactoryTierSerialized(finalTile);
        if (!desiredTier.equals(finalTier)) {
            return Component.translatable("message.mekccupgrades.factory.final_tier_mismatch");
        }
        if (sendSuccessMessage) {
            player.sendSystemMessage(MekanismUtils.logFormat(EnumColor.DARK_GREEN, Component.translatable("message.mekccupgrades.factory.success")));
        }
        return null;
    }

    @Nullable
    private static Component bridgeStandardFactoryToExtra(Player player, BlockPos pos, String desiredTier) {
        BlockEntity tile = player.level().getBlockEntity(pos);
        if (tile == null) {
            return Component.translatable("message.mekccupgrades.factory.recipe_no_machine");
        }
        BlockState state = tile.getBlockState();
        if (!isStandardFactory(state)) {
            if (!canBridgeToStandardFactory(tile)) {
                return Component.translatable("message.mekccupgrades.factory.extra_not_supported");
            }
            Component bridgeToStandard = upgradeStandardFactoryTowardTier(player, tile, BaseTier.ULTIMATE);
            if (bridgeToStandard != null) {
                return bridgeToStandard;
            }
            tile = player.level().getBlockEntity(pos);
            if (tile == null) {
                return Component.translatable("message.mekccupgrades.factory.tile_missing_after");
            }
            state = tile.getBlockState();
        }
        if (!canBridgeStandardFactoryToExtra(tile)) {
            return Component.translatable("message.mekccupgrades.factory.extra_not_supported");
        }
        BaseTier currentTier = getCurrentStandardFactoryTier(tile.getBlockState());
        for (BaseTier tier : BaseTier.values()) {
            if (tier == BaseTier.CREATIVE || tier.ordinal() > BaseTier.ULTIMATE.ordinal()) {
                continue;
            }
            if (currentTier != null && tier.ordinal() <= currentTier.ordinal()) {
                continue;
            }
            Component failure = applyTierInstallerStep(player, pos, tier);
            if (failure != null) {
                return failure;
            }
            tile = player.level().getBlockEntity(pos);
            if (tile == null) {
                return Component.translatable("message.mekccupgrades.factory.tile_missing_after");
            }
            if (canExtraFactoryUpgrade(tile, desiredTier)) {
                return null;
            }
            currentTier = getCurrentStandardFactoryTier(tile.getBlockState());
        }
        return canExtraFactoryUpgrade(tile, desiredTier) ? null : Component.translatable("message.mekccupgrades.factory.extra_not_supported");
    }

    @Nullable
    private static Component applyExtraTierInstallerStep(Player player, BlockPos pos, String toTier) {
        Level level = player.level();
        BlockState state = level.getBlockState(pos);
        BlockEntity tile = WorldUtils.getTileEntity(level, pos);
        String fromTier = resolveExtraFactoryFromTier(state, tile, toTier);
        // Evolved Mekanism extra tiers must use invokeStandardExtraUpgradeResult. When Mekanism Extras is also
        // installed, getExtraUpgradeable(state) is often non-null on base Mek blocks; routing only to Extras'
        // invokeExtraUpgradeResult yields null for tier names like "overclocked" (Evolved Mekanism).
        BlockState upgradeState = null;
        if (isEvolvedExtraTier(toTier)) {
            upgradeState = invokeStandardExtraUpgradeResult(state, toTier);
        }
        if ((upgradeState == null || upgradeState == state) && isMekanismExtrasTier(toTier)) {
            Object extraUpgradeable = getExtraUpgradeable(state);
            if (extraUpgradeable != null) {
                upgradeState = invokeExtraUpgradeResult(extraUpgradeable, state, toTier);
            }
        }
        if (upgradeState == null) {
            return Component.translatable("message.mekccupgrades.factory.extra_no_path");
        }
        if (state == upgradeState) {
            return Component.translatable("message.mekccupgrades.factory.cannot_apply_installer", installerLabel(toTier));
        }
        if (!(tile instanceof ITierUpgradable tierUpgradable)) {
            return Component.translatable("message.mekccupgrades.factory.extra_no_extra_installer");
        }
        if (tile instanceof TileEntityMekanism tileMek && !tileMek.playersUsing.isEmpty()) {
            return Component.translatable("message.mekccupgrades.factory.in_use");
        }
        IUpgradeData upgradeData = tierUpgradable.getUpgradeData();
        if (upgradeData == null) {
            return tierUpgradable.canBeUpgraded() ? Component.translatable("message.mekccupgrades.factory.no_upgrade_export") : Component.translatable("message.mekccupgrades.factory.not_upgradeable");
        }
        ItemStack selected = findExtraTierInstaller(player, fromTier, toTier);
        ItemStack request = selected.isEmpty() ? resolveExtraTierInstallerRequest(toTier) : selected.copyWithCount(1);
        if (request.isEmpty() || !matchesExtraTierInstaller(request, fromTier, toTier)) {
            return Component.translatable("message.mekccupgrades.factory.extra_no_extra_installer");
        }
        request = request.copyWithCount(1);
        BlockEntity boundWap = CardSlotBagItem.getFirstBoundWirelessAccessPoint(player);
        boolean reserved = !player.isCreative();
        if (reserved && !Ae2MaterialBridge.consumeAccessible(player, request, 1, boundWap)) {
            return openCraftRequestOrMissing(player, boundWap, request,
                  Component.translatable("message.mekccupgrades.factory.missing_installer", installerLabel(toTier)));
        }
        try {
            level.setBlockAndUpdate(pos, upgradeState);
            TileEntityMekanism upgradedTile = WorldUtils.getTileEntity(TileEntityMekanism.class, level, pos);
            if (upgradedTile == null) {
                return Component.translatable("message.mekccupgrades.factory.tile_missing_after");
            }
            if (tile instanceof ITileDirectional directional && directional.isDirectional()) {
                upgradedTile.setFacing(directional.getDirection());
            }
            upgradedTile.parseUpgradeData(upgradeData);
            upgradedTile.sendUpdatePacket();
            upgradedTile.setChanged();
            if (!toTier.equals(getCurrentExtraFactoryTierSerialized(upgradedTile))) {
                return Component.translatable("message.mekccupgrades.factory.final_tier_mismatch");
            }
            return null;
        } finally {
            // An unchanged target did not spend the reserved installer; changed targets must not upgrade for free.
            if (reserved && level.getBlockState(pos) == state && level.getBlockEntity(pos) == tile) {
                Ae2MaterialBridge.refund(player, request);
            }
        }
    }

    private static ItemStack findTierInstaller(Player player, @Nullable BaseTier fromTier, BaseTier toTier) {
        for (List<ItemStack> section : List.of(player.getInventory().items, player.getInventory().offhand)) {
            for (ItemStack candidate : section) {
                if (candidate.getItem() instanceof ItemTierInstaller installer && installer.getFromTier() == fromTier && installer.getToTier() == toTier) {
                    return candidate;
                }
            }
        }
        return ItemStack.EMPTY;
    }

    private static ItemStack findExtraTierInstaller(Player player, @Nullable String fromTier, String toTier) {
        for (List<ItemStack> section : List.of(player.getInventory().items, player.getInventory().offhand)) {
            for (ItemStack candidate : section) {
                if (matchesExtraTierInstaller(candidate, fromTier, toTier)) {
                    return candidate;
                }
            }
        }
        return ItemStack.EMPTY;
    }

    private static Component installerLabel(BaseTier toTier) {
        return Component.translatable("message.mekccupgrades.factory.installer_label", toTier.getSimpleName());
    }

    private static Component installerLabel(String toTier) {
        return Component.translatable("message.mekccupgrades.factory.installer_label", toTier);
    }

    private static ItemStack resolveStandardTierInstallerRequest(BaseTier toTier) {
        Item installer = ForgeRegistries.ITEMS.getValue(ResourceLocation.fromNamespaceAndPath("mekanism", toTier.getSerializedName() + "_tier_installer"));
        return installer == null ? ItemStack.EMPTY : new ItemStack(installer);
    }

    private static ItemStack resolveExtraTierInstallerRequest(String toTier) {
        String namespace = isEvolvedExtraTier(toTier) ? "evolvedmekanism" : "mekanism_extras";
        Item installer = ForgeRegistries.ITEMS.getValue(ResourceLocation.fromNamespaceAndPath(namespace, toTier + "_tier_installer"));
        if (installer == null && isMekanismExtrasTier(toTier)) {
            installer = ForgeRegistries.ITEMS.getValue(ResourceLocation.fromNamespaceAndPath("mekextras", toTier + "_tier_installer"));
        }
        return installer == null ? ItemStack.EMPTY : new ItemStack(installer);
    }

    private static boolean isStandardFactory(BlockState state) {
        return Attribute.has(state.getBlock(), AttributeFactoryType.class)
              || hasAttribute(state, MORE_MACHINE_FACTORY_TYPE)
              || hasAttribute(state, ADVANCED_FACTORY_TYPE);
    }

    @Nullable
    private static BaseTier getCurrentStandardFactoryTier(BlockState state) {
        return isStandardFactory(state) ? Attribute.getBaseTier(state.getBlock()) : null;
    }

    private static boolean canExtraFactoryUpgrade(BlockEntity tile, String desiredTier) {
        BlockState state = tile.getBlockState();
        return getCurrentExtraFactoryTierSerialized(tile) != null
              || getExtraUpgradeable(state) != null
              || canApplyStandardExtraTierStep(state, desiredTier);
    }

    private static boolean canBridgeToStandardFactory(BlockEntity tile) {
        return tile instanceof ITierUpgradable && Attribute.get(tile.getBlockState().getBlock(), AttributeUpgradeable.class) != null;
    }

    private static boolean canBridgeToRecipeFactory(BlockEntity tile, CompoundTag data) {
        String family = getStoredRecipeFactoryFamily(data);
        if (family == null || !RECIPE_FACTORY_BASE_BLOCKS.containsKey(family)) {
            return false;
        }
        ResourceLocation blockId = ForgeRegistries.BLOCKS.getKey(tile.getBlockState().getBlock());
        if (blockId == null) {
            return false;
        }
        String path = blockId.getPath();
        return path.equals(RECIPE_FACTORY_BASE_BLOCKS.get(family)) || family.equals(recipeFactoryFamilyFromPath(path));
    }

    @Nullable
    private static Component upgradeRecipeFactoryTowardTier(Player player, BlockEntity tile, BaseTier desiredTier, CompoundTag data) {
        String family = getStoredRecipeFactoryFamily(data);
        if (family == null) {
            return Component.translatable("message.mekccupgrades.factory.recipe_family_unknown");
        }
        String desiredTierName = desiredTier.getSerializedName();
        int desiredTierIndex = RECIPE_FACTORY_TIER_ORDER.indexOf(desiredTierName);
        if (desiredTierIndex < 0) {
            return Component.translatable("message.mekccupgrades.factory.recipe_tier_unsupported", desiredTierName);
        }
        String currentFamily = currentRecipeFactoryFamily(tile);
        String currentTierName = currentRecipeFactoryTierName(tile);
        if (currentFamily != null && !family.equals(currentFamily)) {
            return Component.translatable("message.mekccupgrades.factory.recipe_wrong_family");
        }
        int currentTierIndex = currentTierName == null ? -1 : RECIPE_FACTORY_TIER_ORDER.indexOf(currentTierName);
        if (currentTierIndex > desiredTierIndex) {
            return Component.translatable("message.mekccupgrades.factory.target_tier_higher");
        }
        for (int i = currentTierIndex + 1; i <= desiredTierIndex; i++) {
            String nextTierName = RECIPE_FACTORY_TIER_ORDER.get(i);
            Component failure = applyRecipeFactoryStep(player, tile.getBlockPos(), family, nextTierName);
            if (failure != null) {
                return failure;
            }
            BlockEntity refreshed = player.level().getBlockEntity(tile.getBlockPos());
            if (refreshed == null) {
                return Component.translatable("message.mekccupgrades.factory.tile_missing_after");
            }
            tile = refreshed;
        }
        String finalTier = currentRecipeFactoryTierName(player.level().getBlockEntity(tile.getBlockPos()));
        if (!desiredTierName.equals(finalTier)) {
            return Component.translatable("message.mekccupgrades.factory.final_tier_mismatch");
        }
        return null;
    }

    @Nullable
    private static Component applyRecipeFactoryStep(Player player, BlockPos pos, String family, String toTierName) {
        Level level = player.level();
        BlockEntity tile = level.getBlockEntity(pos);
        if (tile == null) {
            return Component.translatable("message.mekccupgrades.factory.recipe_no_machine");
        }
        if (!(tile instanceof ITierUpgradable tierUpgradable)) {
            return Component.translatable("message.mekccupgrades.factory.recipe_no_tier_upgrade");
        }
        if (tile instanceof TileEntityMekanism tileMek && !tileMek.playersUsing.isEmpty()) {
            return Component.translatable("message.mekccupgrades.factory.in_use");
        }
        FactoryRecipeMaterials materials = RECIPE_FACTORY_MATERIALS.get(toTierName);
        if (materials == null) {
            return Component.translatable("message.mekccupgrades.factory.recipe_step_tier_bad", toTierName);
        }
        ResourceLocation targetBlockId = new ResourceLocation(MORE_MACHINE_NAMESPACE, toTierName + "_" + family + "_factory");
        Block targetBlock = ForgeRegistries.BLOCKS.getValue(targetBlockId);
        if (targetBlock == null) {
            return Component.translatable("message.mekccupgrades.factory.recipe_block_missing", targetBlockId);
        }
        IUpgradeData upgradeData = tierUpgradable.getUpgradeData();
        if (upgradeData == null) {
            return Component.translatable("message.mekccupgrades.factory.no_upgrade_export");
        }
        if (!player.isCreative()) {
            InventorySimulation inventory = new InventorySimulation(player.getInventory());
            if (!inventory.removeMatching(materials.ingotMatcher(), 2)) {
                return openCraftRequestForFirstMatching(player, CardSlotBagItem.getFirstBoundWirelessAccessPoint(player), materials.ingotMatcher(),
                      2, Component.translatable("message.mekccupgrades.factory.recipe_missing_ingots"));
            }
            if (!inventory.removeMatching(materials.circuitMatcher(), 2)) {
                return openCraftRequestForFirstMatching(player, CardSlotBagItem.getFirstBoundWirelessAccessPoint(player), materials.circuitMatcher(),
                      2, Component.translatable("message.mekccupgrades.factory.recipe_missing_circuits"));
            }
            if (!inventory.removeMatching(materials.alloyMatcher(), 4)) {
                return openCraftRequestForFirstMatching(player, CardSlotBagItem.getFirstBoundWirelessAccessPoint(player), materials.alloyMatcher(),
                      4, Component.translatable("message.mekccupgrades.factory.recipe_missing_alloys"));
            }
        }
        BlockState state = level.getBlockState(pos);
        List<ItemStack> receipts = new ArrayList<>();
        boolean replacementAttempted = false;
        try {
            if (!player.isCreative()) {
                if (!reserveLocalMaterials(player, materials.ingotMatcher(), 2, receipts)) {
                    return Component.translatable("message.mekccupgrades.factory.recipe_missing_ingots");
                }
                if (!reserveLocalMaterials(player, materials.circuitMatcher(), 2, receipts)) {
                    return Component.translatable("message.mekccupgrades.factory.recipe_missing_circuits");
                }
                if (!reserveLocalMaterials(player, materials.alloyMatcher(), 4, receipts)) {
                    return Component.translatable("message.mekccupgrades.factory.recipe_missing_alloys");
                }
            }
            BlockState targetState = copySharedState(targetBlock.defaultBlockState(), state);
            replacementAttempted = true;
            level.setBlockAndUpdate(pos, targetState);
            TileEntityMekanism upgradedTile = WorldUtils.getTileEntity(TileEntityMekanism.class, level, pos);
            if (upgradedTile == null) {
                return Component.translatable("message.mekccupgrades.factory.tile_missing_after");
            }
            if (tile instanceof ITileDirectional directional && directional.isDirectional()) {
                upgradedTile.setFacing(directional.getDirection());
            }
            upgradedTile.parseUpgradeData(upgradeData);
            upgradedTile.sendUpdatePacket();
            upgradedTile.setChanged();
            if (!toTierName.equals(currentRecipeFactoryTierName(upgradedTile))) {
                return Component.translatable("message.mekccupgrades.factory.final_tier_mismatch");
            }
            return null;
        } finally {
            // Refund actual item/NBT receipts on failed reservation or a true no-op, never after a partial replacement.
            if (!replacementAttempted || (level.getBlockState(pos) == state && level.getBlockEntity(pos) == tile)) {
                for (ItemStack receipt : receipts) {
                    Ae2MaterialBridge.refund(player, receipt);
                }
            }
        }
    }

    private static boolean canBridgeStandardFactoryToExtra(BlockEntity tile) {
        if (!(tile instanceof ITierUpgradable)) {
            return false;
        }
        BlockState state = tile.getBlockState();
        if (!isStandardFactory(state)) {
            return false;
        }
        BaseTier currentTier = getCurrentStandardFactoryTier(state);
        return currentTier == BaseTier.ULTIMATE || Attribute.get(state.getBlock(), AttributeUpgradeable.class) != null;
    }

    @Nullable
    private static String getCurrentExtraFactoryTierSerialized(BlockState state) {
        String fromId = blockStateId(state);
        String inferred = inferExtraTierFromString(fromId);
        if (inferred != null) {
            return inferred;
        }
        try {
            Class<?> extraAttributeClass = loadFirstClass(EXTRA_ATTRIBUTE_CLASSES);
            if (extraAttributeClass == null) {
                return null;
            }
            Method getAdvanceTier = extraAttributeClass.getMethod("getAdvanceTier", net.minecraft.world.level.block.Block.class);
            Object tier = getAdvanceTier.invoke(null, state.getBlock());
            return tier == null ? null : invokeSerializedName(tier);
        } catch (ReflectiveOperationException ignored) {
            return null;
        }
    }

    @Nullable
    private static String getCurrentExtraFactoryTierSerialized(BlockEntity tile) {
        String inferred = inferExtraTierFromString(describeTile(tile));
        if (inferred != null) {
            return inferred;
        }
        String fromBlock = getCurrentExtraFactoryTierSerialized(tile.getBlockState());
        if (fromBlock != null) {
            return fromBlock;
        }
        try {
            var field = tile.getClass().getField("tier");
            return invokeExtraTierSerializedName(field.get(tile));
        } catch (ReflectiveOperationException ignored) {
            return null;
        }
    }

    @Nullable
    private static Object getExtraUpgradeable(BlockState state) {
        Class<? extends mekanism.common.block.attribute.Attribute> attrClass = loadFirstAttributeClass(EXTRA_ATTRIBUTE_UPGRADEABLE_CLASSES);
        if (attrClass == null) {
            return null;
        }
        return Attribute.get(state.getBlock(), attrClass);
    }

    /**
     * Whether the factory's resolved source tier matches an extra-tier installer's serialized {@code getFromTier()} value.
     * Mek Extras "first hop" installers (serialized from-tier null, e.g. Absolute) bridge from Mek Ultimate factories too.
     */
    private static boolean extraInstallerSerializedFromMatches(@Nullable String resolvedFactoryFromTier, @Nullable String installerFromSerialized) {
        if (installerFromSerialized != null) {
            return resolvedFactoryFromTier != null && resolvedFactoryFromTier.equals(installerFromSerialized);
        }
        return resolvedFactoryFromTier == null || "ultimate".equals(resolvedFactoryFromTier);
    }

    private static boolean matchesExtraTierInstaller(ItemStack stack, @Nullable String fromTier, String toTier) {
        Item item = stack.getItem();
        ResourceLocation key = ForgeRegistries.ITEMS.getKey(item);
        if (matchesExtraTierInstallerByRegistryName(key, fromTier, toTier)) {
            return true;
        }
        Class<?> installerClass = loadFirstClass(EXTRA_ITEM_TIER_INSTALLER_CLASSES);
        if (installerClass != null && installerClass.isInstance(item)) {
            try {
                Method getFromTier = installerClass.getMethod("getFromTier");
                Method getToTier = installerClass.getMethod("getToTier");
                String candidateFrom = invokeExtraTierSerializedName(getFromTier.invoke(item));
                String candidateTo = invokeExtraTierSerializedName(getToTier.invoke(item));
                return toTier.equals(candidateTo) && extraInstallerSerializedFromMatches(fromTier, candidateFrom);
            } catch (ReflectiveOperationException ignored) {
                return false;
            }
        }
        Class<?> evolvedInstallerClass = loadFirstClass(EVOLVED_ITEM_TIER_INSTALLER_CLASSES);
        if (evolvedInstallerClass == null || !evolvedInstallerClass.isInstance(item)) {
            return false;
        }
        try {
            Method getFromTier = evolvedInstallerClass.getMethod("getFromTier");
            Method getToTier = evolvedInstallerClass.getMethod("getToTier");
            String candidateFrom = invokeExtraTierSerializedName(getFromTier.invoke(item));
            String candidateTo = invokeExtraTierSerializedName(getToTier.invoke(item));
            return toTier.equals(candidateTo) && extraInstallerSerializedFromMatches(fromTier, candidateFrom);
        } catch (ReflectiveOperationException ignored) {
            return false;
        }
    }

    @Nullable
    private static BlockState invokeExtraUpgradeResult(Object extraUpgradeable, BlockState state, String toTier) {
        try {
            Method upgradeResult = null;
            for (Method candidate : extraUpgradeable.getClass().getMethods()) {
                Class<?>[] params = candidate.getParameterTypes();
                if (candidate.getName().equals("upgradeResult") && params.length == 2 && params[0] == BlockState.class) {
                    upgradeResult = candidate;
                    break;
                }
            }
            if (upgradeResult == null) {
                return null;
            }
            Object targetTier = getEnumConstantBySerializedName(upgradeResult.getParameterTypes()[1], toTier);
            if (targetTier == null) {
                return null;
            }
            return (BlockState) upgradeResult.invoke(extraUpgradeable, state, targetTier);
        } catch (ReflectiveOperationException ignored) {
            return null;
        }
    }

    @Nullable
    private static BlockState invokeStandardExtraUpgradeResult(BlockState state, String toTier) {
        if (!isEvolvedExtraTier(toTier)) {
            return null;
        }
        // Prefer resolved evolvedmekanism block IDs when registry layout matches our parser; if that misses (some
        // factory families or naming), fall through to Mekanism AttributeUpgradeable (Evolved wires ULTIMATE → overclock+ there).
        if (isStandardFactory(state) && getCurrentStandardFactoryTier(state) == BaseTier.ULTIMATE) {
            BlockState evolvedSwap = findEvolvedFactoryUpgradeState(state, toTier);
            if (evolvedSwap != null && evolvedSwap != state) {
                return evolvedSwap;
            }
        }
        var upgradeableBlock = Attribute.get(state.getBlock(), AttributeUpgradeable.class);
        if (upgradeableBlock == null) {
            return null;
        }
        BaseTier targetTier = findBaseTierBySerializedName(toTier);
        return targetTier == null ? null : upgradeableBlock.upgradeResult(state, targetTier);
    }

    private static boolean canApplyStandardExtraTierStep(BlockState state, String toTier) {
        if (!isEvolvedExtraTier(toTier)) {
            return false;
        }
        BaseTier currentTier = getCurrentStandardFactoryTier(state);
        if (currentTier != BaseTier.ULTIMATE) {
            return false;
        }
        BlockState upgraded = invokeStandardExtraUpgradeResult(state, toTier);
        return upgraded != null && upgraded != state;
    }

    private static List<String> extraFactoryUpgradeChain(String desiredTier) {
        if (isEvolvedExtraTier(desiredTier)) {
            return EVOLVED_EXTRA_TIER_NAMES;
        }
        if (isMekanismExtrasTier(desiredTier)) {
            return EXTRAS_EXTRA_TIER_NAMES;
        }
        return List.of();
    }

    private static int extraTierIndex(String tier) {
        List<String> chain = isEvolvedExtraTier(tier) ? EVOLVED_EXTRA_TIER_NAMES : isMekanismExtrasTier(tier) ? EXTRAS_EXTRA_TIER_NAMES : List.of();
        int index = chain.indexOf(tier);
        return index == -1 ? Integer.MAX_VALUE : index;
    }

    @Nullable
    private static String previousExtraTier(String tier) {
        int index = extraTierIndex(tier);
        if (index == Integer.MAX_VALUE || index == 0) {
            return isEvolvedExtraTier(tier) ? "ultimate" : null;
        }
        List<String> chain = isEvolvedExtraTier(tier) ? EVOLVED_EXTRA_TIER_NAMES : EXTRAS_EXTRA_TIER_NAMES;
        return chain.get(index - 1);
    }

    @Nullable
    private static String invokeSerializedName(@Nullable Object tier) {
        if (tier == null) {
            return null;
        }
        try {
            Method getSerializedName = tier.getClass().getMethod("getSerializedName");
            Object value = getSerializedName.invoke(tier);
            return value instanceof String string ? string : null;
        } catch (ReflectiveOperationException ignored) {
            return null;
        }
    }

    @Nullable
    private static String invokeExtraTierSerializedName(@Nullable Object tier) {
        String serialized = invokeSerializedName(tier);
        if (serialized != null) {
            return serialized;
        }
        if (tier == null) {
            return null;
        }
        try {
            Method getAdvanceTier = tier.getClass().getMethod("getAdvanceTier");
            return invokeSerializedName(getAdvanceTier.invoke(tier));
        } catch (ReflectiveOperationException ignored) {
            return null;
        }
    }

    @Nullable
    private static Object getEnumConstantBySerializedName(Class<?> enumClass, String serializedName) {
        if (!enumClass.isEnum()) {
            return null;
        }
        Object[] constants = enumClass.getEnumConstants();
        if (constants == null) {
            return null;
        }
        for (Object constant : constants) {
            String serialized = invokeExtraTierSerializedName(constant);
            if (serializedName.equals(serialized)) {
                return constant;
            }
            if (constant instanceof Enum<?> enumConstant && serializedName.equals(enumConstant.name().toLowerCase())) {
                return constant;
            }
        }
        return null;
    }

    @Nullable
    private static BaseTier findBaseTierBySerializedName(String serializedName) {
        for (BaseTier tier : BaseTier.values()) {
            if (serializedName.equals(tier.getSerializedName()) || serializedName.equals(tier.name().toLowerCase(Locale.ROOT))) {
                return tier;
            }
        }
        return null;
    }

    private static boolean isEvolvedExtraTier(String tier) {
        return EVOLVED_EXTRA_TIER_NAMES.contains(tier);
    }

    private static boolean isMekanismExtrasTier(String tier) {
        return EXTRAS_EXTRA_TIER_NAMES.contains(tier);
    }

    @Nullable
    private static String resolveExtraFactoryFromTier(BlockState state, @Nullable BlockEntity tile, String toTier) {
        String currentTier = tile == null ? getCurrentExtraFactoryTierSerialized(state) : getCurrentExtraFactoryTierSerialized(tile);
        if (currentTier != null) {
            return currentTier;
        }
        if (isEvolvedExtraTier(toTier) && isStandardFactory(state) && getCurrentStandardFactoryTier(state) == BaseTier.ULTIMATE) {
            return "ultimate";
        }
        return null;
    }

    @Nullable
    private static BlockState findEvolvedFactoryUpgradeState(BlockState state, String toTier) {
        String family = standardFactoryFamilyFromState(state);
        if (family == null) {
            return null;
        }
        ResourceLocation targetId = ResourceLocation.fromNamespaceAndPath("evolvedmekanism", toTier + "_" + family + "_factory");
        Block targetBlock = ForgeRegistries.BLOCKS.getValue(targetId);
        if (targetBlock == null) {
            return null;
        }
        return copySharedState(targetBlock.defaultBlockState(), state);
    }

    @Nullable
    private static String standardFactoryFamilyFromState(BlockState state) {
        ResourceLocation blockId = ForgeRegistries.BLOCKS.getKey(state.getBlock());
        if (blockId == null) {
            return null;
        }
        String path = blockId.getPath().toLowerCase(Locale.ROOT);
        for (String tier : List.of("basic", "advanced", "elite", "ultimate", "overclocked", "quantum", "dense", "multiversal")) {
            if (path.startsWith(tier + "_") && path.endsWith("_factory")) {
                return path.substring(tier.length() + 1, path.length() - "_factory".length());
            }
        }
        return null;
    }

    @Nullable
    private static String inferExtraTierFromString(@Nullable String value) {
        if (value == null) {
            return null;
        }
        for (String tier : EXTRA_TIER_NAMES) {
            if (value.contains(tier)) {
                return tier;
            }
        }
        return null;
    }

    @Nullable
    private static String blockStateId(BlockState state) {
        ResourceLocation blockId = ForgeRegistries.BLOCKS.getKey(state.getBlock());
        return blockId == null ? null : blockId.toString();
    }

    private static boolean isMekanismExtrasInstallerNamespace(String namespace) {
        return "mekanism_extras".equals(namespace) || "mekextras".equals(namespace) || "mekanismextras".equals(namespace);
    }

    private static boolean matchesExtraTierInstallerByRegistryName(@Nullable ResourceLocation key, @Nullable String fromTier, String toTier) {
        if (key == null) {
            return false;
        }
        if (isMekanismExtrasInstallerNamespace(key.getNamespace())) {
            if (!(toTier + "_tier_installer").equals(key.getPath())) {
                return false;
            }
            String expectedFrom = previousExtraTier(toTier);
            // Absolute (and registry edge cases): installer allows null-from; factory may still serialize as Mek Ultimate when pasting onto standard tier.
            return expectedFrom == null ? fromTier == null || "ultimate".equals(fromTier) : expectedFrom.equals(fromTier);
        }
        if ("evolvedmekanism".equals(key.getNamespace())) {
            if (!(toTier + "_tier_installer").equals(key.getPath())) {
                return false;
            }
            String expectedFrom = previousExtraTier(toTier);
            return expectedFrom == null ? fromTier == null || "ultimate".equals(fromTier) : expectedFrom.equals(fromTier);
        }
        return false;
    }

    private static boolean hasAttribute(BlockState state, String className) {
        Class<? extends mekanism.common.block.attribute.Attribute> attrClass = loadAttributeClass(className);
        return attrClass != null && Attribute.has(state.getBlock(), attrClass);
    }

    @Nullable
    private static Class<?> loadClass(String className) {
        try {
            return Class.forName(className, false, Thread.currentThread().getContextClassLoader());
        } catch (Throwable ignored) {
            try {
                return Class.forName(className);
            } catch (Throwable ignoredAgain) {
                return null;
            }
        }
    }

    @Nullable
    private static Class<?> loadFirstClass(String... classNames) {
        for (String className : classNames) {
            Class<?> loaded = loadClass(className);
            if (loaded != null) {
                return loaded;
            }
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    @Nullable
    private static Class<? extends mekanism.common.block.attribute.Attribute> loadAttributeClass(String className) {
        Class<?> loaded = loadClass(className);
        if (loaded == null || !mekanism.common.block.attribute.Attribute.class.isAssignableFrom(loaded)) {
            return null;
        }
        return (Class<? extends mekanism.common.block.attribute.Attribute>) loaded;
    }

    @Nullable
    private static Class<? extends mekanism.common.block.attribute.Attribute> loadFirstAttributeClass(String... classNames) {
        for (String className : classNames) {
            Class<? extends mekanism.common.block.attribute.Attribute> loaded = loadAttributeClass(className);
            if (loaded != null) {
                return loaded;
            }
        }
        return null;
    }

    private static Map<Upgrade, Integer> getStoredUpgrades(CompoundTag data) {
        if (!hasUpgradeData(data)) {
            return Map.of();
        }
        Map<Upgrade, Integer> upgrades = new EnumMap<>(Upgrade.class);
        Upgrade.buildMap(data.getCompound(UPGRADE_COPY_KEY)).forEach((upgrade, amount) -> {
            if (amount > 0) {
                upgrades.put(upgrade, Math.min(amount, upgrade.getMax()));
            }
        });
        return upgrades;
    }

    private static List<Upgrade> getUnsupportedDesiredUpgrades(TileComponentUpgrade component, Map<Upgrade, Integer> desired) {
        List<Upgrade> unsupported = new ArrayList<>();
        for (Upgrade upgrade : Upgrade.values()) {
            if (desired.getOrDefault(upgrade, 0) > 0 && !component.supports(upgrade)) {
                unsupported.add(upgrade);
            }
        }
        return unsupported;
    }

    private static boolean hasInstalledUpgrades(TileComponentUpgrade component) {
        for (Upgrade upgrade : Upgrade.values()) {
            if (component.getUpgrades(upgrade) > 0) {
                return true;
            }
        }
        return false;
    }

    private static Component buildUnsupportedUpgradeMessage(BlockEntity tile, List<Upgrade> unsupported) {
        List<String> names = new ArrayList<>();
        for (Upgrade upgrade : unsupported) {
            names.add(UpgradeUtils.getStack(upgrade).getHoverName().getString());
        }
        return Component.translatable("message.mekccupgrades.fuzzy.skipped_line",
              tile.getBlockState().getBlock().getName(),
              Component.literal(String.join("、", names)));
    }

    private static void sendSkippedUpgradeMessages(Player player, Set<Component> skippedMessages) {
        for (Component skippedMessage : skippedMessages) {
            player.sendSystemMessage(MekanismUtils.logFormat(EnumColor.YELLOW, skippedMessage));
        }
    }

    @Nullable
    private static String getStoredRecipeFactoryFamily(CompoundTag data) {
        BlockEntityType<?> storedType = getStoredTileType(data);
        if (storedType == null) {
            return null;
        }
        ResourceLocation storedId = ForgeRegistries.BLOCK_ENTITY_TYPES.getKey(storedType);
        if (storedId == null || !MORE_MACHINE_NAMESPACE.equals(storedId.getNamespace())) {
            return null;
        }
        String family = recipeFactoryFamilyFromPath(storedId.getPath());
        return family != null && RECIPE_FACTORY_BASE_BLOCKS.containsKey(family) ? family : null;
    }

    @Nullable
    private static String currentRecipeFactoryFamily(@Nullable BlockEntity tile) {
        if (tile == null) {
            return null;
        }
        ResourceLocation blockId = ForgeRegistries.BLOCKS.getKey(tile.getBlockState().getBlock());
        return blockId == null ? null : recipeFactoryFamilyFromPath(blockId.getPath());
    }

    @Nullable
    private static String currentRecipeFactoryTierName(@Nullable BlockEntity tile) {
        if (tile == null) {
            return null;
        }
        ResourceLocation blockId = ForgeRegistries.BLOCKS.getKey(tile.getBlockState().getBlock());
        if (blockId == null) {
            return null;
        }
        String family = recipeFactoryFamilyFromPath(blockId.getPath());
        if (family == null) {
            return null;
        }
        String path = blockId.getPath();
        for (String tier : RECIPE_FACTORY_TIER_ORDER) {
            if (path.startsWith(tier + "_")) {
                return tier;
            }
        }
        return null;
    }

    @Nullable
    private static String recipeFactoryFamilyFromPath(String path) {
        String normalized = path.toLowerCase(Locale.ROOT);
        for (String tier : RECIPE_FACTORY_TIER_ORDER) {
            if (normalized.startsWith(tier + "_")) {
                normalized = normalized.substring(tier.length() + 1);
                break;
            }
        }
        if (!normalized.endsWith("_factory")) {
            return null;
        }
        String family = normalized.substring(0, normalized.length() - "_factory".length());
        return RECIPE_FACTORY_BASE_BLOCKS.containsKey(family) ? family : null;
    }

    private static String describeTile(BlockEntity tile) {
        ResourceLocation blockEntityId = ForgeRegistries.BLOCK_ENTITY_TYPES.getKey(tile.getType());
        ResourceLocation blockId = ForgeRegistries.BLOCKS.getKey(tile.getBlockState().getBlock());
        return (blockId == null ? "<no-block-id>" : blockId.toString()) + "|" + (blockEntityId == null ? "<no-be-id>" : blockEntityId.toString()) + "|" + tile.getClass().getName();
    }

    private static Map<Upgrade, Integer> getInstalledUpgrades(TileComponentUpgrade component) {
        Map<Upgrade, Integer> installed = new EnumMap<>(Upgrade.class);
        for (Upgrade upgrade : component.getInstalledTypes()) {
            installed.put(upgrade, component.getUpgrades(upgrade));
        }
        return installed;
    }

    private static Component openCraftRequestOrMissing(Player player, @Nullable BlockEntity boundWap, ItemStack request, Component fallbackBase) {
        if (player instanceof ServerPlayer serverPlayer && boundWap != null && Ae2MaterialBridge.openCraftingRequest(serverPlayer, boundWap, request, request.getCount())) {
            return Component.translatable("message.mekccupgrades.ae.order_opened", request.getHoverName());
        }
        return boundWap == null
              ? Component.translatable("message.mekccupgrades.ae.missing_bind_suffix", fallbackBase)
              : Component.translatable("message.mekccupgrades.ae.no_pattern_suffix", fallbackBase);
    }

    private static Component openCraftRequestForFirstMatching(Player player, @Nullable BlockEntity boundWap, Predicate<ItemStack> matcher, int amount, Component fallbackBase) {
        if (boundWap == null) {
            return Component.translatable("message.mekccupgrades.ae.missing_bind_suffix", fallbackBase);
        }
        for (Item item : ForgeRegistries.ITEMS.getValues()) {
            ItemStack candidate = new ItemStack(item);
            if (candidate.isEmpty() || !matcher.test(candidate)) {
                continue;
            }
            if (player instanceof ServerPlayer serverPlayer && Ae2MaterialBridge.openCraftingRequest(serverPlayer, boundWap, candidate, amount)) {
                return Component.translatable("message.mekccupgrades.ae.order_opened", candidate.getHoverName());
            }
            break;
        }
        return Component.translatable("message.mekccupgrades.ae.no_pattern_suffix", fallbackBase);
    }

    private static void removeFromInventory(Inventory inventory, Item item, int amount) {
        int remaining = amount;
        for (List<ItemStack> section : List.of(inventory.items, inventory.offhand)) {
            for (ItemStack stack : section) {
                if (remaining <= 0) {
                    return;
                }
                if (stack.is(item)) {
                    int toShrink = Math.min(stack.getCount(), remaining);
                    stack.shrink(toShrink);
                    remaining -= toShrink;
                }
            }
        }
        if (remaining > 0) {
            CardSlotBagItem.consumeFromBags(inventory, candidate -> candidate.is(item), remaining);
        }
    }

    private static boolean reserveLocalMaterials(Player player, Predicate<ItemStack> matcher, int amount, List<ItemStack> receipts) {
        InventorySimulation snapshot = new InventorySimulation(player.getInventory());
        int remaining = amount;
        for (ItemStack candidate : snapshot.slots) {
            if (remaining <= 0) {
                break;
            }
            if (candidate.isEmpty() || !matcher.test(candidate)) {
                continue;
            }
            int requested = Math.min(remaining, candidate.getCount());
            int extracted = Ae2MaterialBridge.extractAccessible(player, candidate.copyWithCount(requested), requested, null);
            if (extracted > 0) {
                receipts.add(candidate.copyWithCount(extracted));
                remaining -= extracted;
            }
        }
        return remaining == 0;
    }

    private static BlockState copySharedState(BlockState targetState, BlockState sourceState) {
        for (Property<?> property : sourceState.getProperties()) {
            targetState = copyProperty(targetState, sourceState, property);
        }
        return targetState;
    }

    private static <T extends Comparable<T>> BlockState copyProperty(BlockState targetState, BlockState sourceState, Property<T> property) {
        if (targetState.hasProperty(property)) {
            return targetState.setValue(property, sourceState.getValue(property));
        }
        return targetState;
    }

    private record FactoryRecipeMaterials(String[] ingotTags, String[] alloyTags, String[] circuitTags) {
        private Predicate<ItemStack> ingotMatcher() {
            return stack -> matchesAnyTag(stack, ingotTags);
        }

        private Predicate<ItemStack> alloyMatcher() {
            return stack -> matchesAnyTag(stack, alloyTags);
        }

        private Predicate<ItemStack> circuitMatcher() {
            return stack -> matchesAnyTag(stack, circuitTags);
        }

        private static boolean matchesAnyTag(ItemStack stack, String[] tagIds) {
            for (String tagId : tagIds) {
                if (stack.is(TagKey.create(Registries.ITEM, new ResourceLocation(tagId)))) {
                    return true;
                }
            }
            return false;
        }
    }

    private static ItemStack giveToInventory(Inventory inventory, ItemStack stack) {
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack afterBags = CardSlotBagItem.insertIntoBags(inventory, stack);
        if (afterBags.isEmpty()) {
            return ItemStack.EMPTY;
        }
        int remaining = afterBags.getCount();
        for (List<ItemStack> section : List.of(inventory.items, inventory.offhand)) {
            for (ItemStack existing : section) {
                if (remaining <= 0) {
                    inventory.setChanged();
                    return ItemStack.EMPTY;
                }
                if (!existing.isEmpty() && ItemStack.isSameItemSameTags(existing, afterBags)) {
                    int space = Math.min(existing.getMaxStackSize(), afterBags.getMaxStackSize()) - existing.getCount();
                    if (space > 0) {
                        int toAdd = Math.min(space, remaining);
                        existing.grow(toAdd);
                        remaining -= toAdd;
                    }
                }
            }
        }
        for (List<ItemStack> section : List.of(inventory.items, inventory.offhand)) {
            for (int i = 0; i < section.size(); i++) {
                if (remaining <= 0) {
                    inventory.setChanged();
                    return ItemStack.EMPTY;
                }
                if (section.get(i).isEmpty()) {
                    int toAdd = Math.min(afterBags.getMaxStackSize(), remaining);
                    section.set(i, afterBags.copyWithCount(toAdd));
                    remaining -= toAdd;
                }
            }
        }
        inventory.setChanged();
        return afterBags.copyWithCount(remaining);
    }

    private static final class InventorySimulation {
        private final Map<Item, Integer> counts = new LinkedHashMap<>();
        private final List<ItemStack> slots = new ArrayList<>();

        private InventorySimulation(Inventory inventory) {
            for (List<ItemStack> section : List.of(inventory.items, inventory.offhand)) {
                for (ItemStack stack : section) {
                    ItemStack copy = stack.copy();
                    slots.add(copy);
                    if (!copy.isEmpty()) {
                        counts.merge(copy.getItem(), copy.getCount(), Integer::sum);
                    }
                }
            }
            CardSlotBagItem.appendBagContentsToSimulation(inventory, slots, counts);
        }

        private boolean remove(ItemStack stack, int amount) {
            int matching = slots.stream().filter(slot -> ItemStack.isSameItemSameTags(slot, stack)).mapToInt(ItemStack::getCount).sum();
            if (matching < amount) {
                return false;
            }
            int remaining = amount;
            for (ItemStack slot : slots) {
                if (remaining <= 0) {
                    break;
                }
                if (ItemStack.isSameItemSameTags(slot, stack)) {
                    int toShrink = Math.min(slot.getCount(), remaining);
                    slot.shrink(toShrink);
                    remaining -= toShrink;
                }
            }
            counts.merge(stack.getItem(), -amount, Integer::sum);
            if (counts.get(stack.getItem()) != null && counts.get(stack.getItem()) <= 0) {
                counts.remove(stack.getItem());
            }
            return true;
        }

        private boolean insert(ItemStack stack) {
            int remaining = stack.getCount();
            for (ItemStack slot : slots) {
                if (remaining <= 0) {
                    return true;
                }
                if (!slot.isEmpty() && ItemStack.isSameItemSameTags(slot, stack)) {
                    int space = Math.min(slot.getMaxStackSize(), stack.getMaxStackSize()) - slot.getCount();
                    if (space > 0) {
                        int toAdd = Math.min(space, remaining);
                        slot.grow(toAdd);
                        remaining -= toAdd;
                    }
                }
            }
            for (int i = 0; i < slots.size(); i++) {
                if (remaining <= 0) {
                    return true;
                }
                ItemStack slot = slots.get(i);
                if (slot.isEmpty()) {
                    int toAdd = Math.min(stack.getMaxStackSize(), remaining);
                    slots.set(i, stack.copyWithCount(toAdd));
                    remaining -= toAdd;
                }
            }
            return remaining <= 0;
        }

        private boolean removeMatching(Predicate<ItemStack> matcher, int amount) {
            int matched = 0;
            for (ItemStack slot : slots) {
                if (!slot.isEmpty() && matcher.test(slot)) {
                    matched += slot.getCount();
                    if (matched >= amount) {
                        break;
                    }
                }
            }
            if (matched < amount) {
                return false;
            }
            int remaining = amount;
            for (ItemStack slot : slots) {
                if (remaining <= 0) {
                    break;
                }
                if (!slot.isEmpty() && matcher.test(slot)) {
                    int toShrink = Math.min(slot.getCount(), remaining);
                    slot.shrink(toShrink);
                    remaining -= toShrink;
                }
            }
            return true;
        }
    }
}
