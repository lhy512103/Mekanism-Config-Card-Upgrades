package com.lhy.mekccupgrades.compat.ae2;

import com.lhy.mekccupgrades.MekConfigCardUpgradesMod;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.fml.ModList;
import org.jetbrains.annotations.Nullable;
import top.theillusivec4.curios.api.CuriosApi;

final class Ae2Reflection {
    static final String MOD_ID = "ae2";

    private static final String AE_ITEM_KEY = "appeng.api.stacks.AEItemKey";
    private static final String ACTIONABLE = "appeng.api.config.Actionable";
    private static final String ACTION_SOURCE = "appeng.api.networking.security.IActionSource";
    private static final Set<String> REPORTED_FAILURES = ConcurrentHashMap.newKeySet();
    private static final String STORAGE_HELPER = "appeng.api.storage.StorageHelper";
    private static final String CRAFT_AMOUNT_MENU = "appeng.menu.me.crafting.CraftAmountMenu";
    private static final String MENU_LOCATORS = "appeng.menu.locator.MenuLocators";
    private static final String I_GRID = "appeng.api.networking.IGrid";
    private static final String I_GRID_NODE = "appeng.api.networking.IGridNode";
    private static final String I_WAP = "appeng.api.implementations.blockentities.IWirelessAccessPoint";
    private static final String AE_KEY = "appeng.api.stacks.AEKey";
    private static final String I_CRAFTING_SERVICE = "appeng.api.networking.crafting.ICraftingService";
    private static final String ME_STORAGE = "appeng.api.storage.MEStorage";
    private static final String I_ENERGY_SOURCE = "appeng.api.networking.energy.IEnergySource";
    private static final String GRID_LINKABLES = "appeng.api.features.GridLinkables";
    private static final String I_GRID_LINKABLE_HANDLER = "appeng.api.features.IGridLinkableHandler";

    /**
     * All tiers successfully loaded (storage read + extract + crafting query + craft UI). Used by {@link Ae2MaterialBridge#isAvailable()}.
     */
    private static Boolean fullIntegrationLoaded;

    private static Boolean storageReadLoaded;
    private static Boolean storageExtractLoaded;
    private static Boolean craftingQueryLoaded;
    private static Boolean craftUiLoaded;
    /** {@link appeng.api.implementations.blockentities.IWirelessAccessPoint} type only (shift-click bind target detection). */
    private static Boolean wirelessTypeLoaded;

    /** WAP → actionable node → grid bridge for {@link #getGridFromWirelessAccessPoint}. */
    private static Boolean wirelessGridBridgeLoaded;

    /** {@link appeng.api.features.GridLinkables#register} only — matches AE2wtlib / vanilla wireless terminal linking slot. */
    private static Boolean gridLinkablesApiLoaded;

    private static Class<?> aeItemKeyClass;
    private static Class<?> actionableClass;
    private static Method actionSourceOfPlayer;
    private static Class<?> storageHelperClass;
    private static Class<?> craftAmountMenuClass;
    private static Class<?> menuLocatorsClass;
    private static Class<?> gridClass;
    private static Class<?> gridNodeClass;
    private static Class<?> wirelessAccessPointClass;
    private static Class<?> aeKeyClass;
    private static Class<?> craftingServiceClass;
    private static Class<?> meStorageClass;
    private static Class<?> energySourceClass;
    private static Class<?> gridLinkablesClass;
    private static Class<?> gridLinkableHandlerClass;
    private static Class<?> menuLocatorClass;
    private static Object actionableModulate;
    private static Method aeItemKeyOf;
    private static Method poweredExtraction;
    private static Method gridGetStorageService;
    private static Method gridGetEnergyService;
    private static Method storageServiceGetInventory;
    private static Method gridGetCraftingService;
    private static Method getCraftables;
    private static Method gridNodeGetGrid;
    private static Method wapGetActionableNode;
    private static Method getAvailableStacks;
    private static Method keyCounterGet;
    private static Method gridLinkablesRegister;
    private static Method menuLocatorsForInventorySlot;
    private static Method menuLocatorLocate;
    private static Class<?> wirelessTerminalMenuHostClass;
    private static Method menuHostGetActionableNode;
    private static Method craftAmountOpen;
    @Nullable
    private static Constructor<?> wtlibCurioLocatorCtor;

    private Ae2Reflection() {
    }

    /**
     * Full ME interaction (paste validation extract + craft UI). Each tier can fail independently from binding / GridLinkables.
     */
    static boolean isAvailable() {
        if (fullIntegrationLoaded != null) {
            return fullIntegrationLoaded;
        }
        if (!ModList.get().isLoaded(MOD_ID)) {
            fullIntegrationLoaded = false;
            return false;
        }
        boolean ok = ensureWirelessGridBridge()
              && ensureStorageReadReflection()
              && ensureStorageExtractReflection()
              && ensureCraftingQueryReflection()
              && ensureCraftUiReflection();
        fullIntegrationLoaded = ok;
        return ok;
    }

    private static boolean ensureStorageReadReflection() {
        if (storageReadLoaded != null) {
            return storageReadLoaded;
        }
        if (!ModList.get().isLoaded(MOD_ID)) {
            storageReadLoaded = false;
            return false;
        }
        try {
            gridClass = load(I_GRID);
            aeItemKeyClass = load(AE_ITEM_KEY);
            aeKeyClass = load(AE_KEY);
            meStorageClass = load(ME_STORAGE);
            aeItemKeyOf = aeItemKeyClass.getMethod("of", ItemStack.class);
            gridGetStorageService = gridClass.getMethod("getStorageService");
            storageServiceGetInventory = load("appeng.api.networking.storage.IStorageService").getMethod("getInventory");
            getAvailableStacks = meStorageClass.getMethod("getAvailableStacks");
            Class<?> keyCounterClass = load("appeng.api.stacks.KeyCounter");
            keyCounterGet = keyCounterClass.getMethod("get", aeKeyClass);
            storageReadLoaded = true;
            return true;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException t) {
            warnOnce("initializing storage read API; storage queries disabled", t);
            storageReadLoaded = false;
            return false;
        }
    }

    private static boolean ensureStorageExtractReflection() {
        if (storageExtractLoaded != null) {
            return storageExtractLoaded;
        }
        if (!ensureStorageReadReflection()) {
            storageExtractLoaded = false;
            return false;
        }
        try {
            actionableClass = load(ACTIONABLE);
            Class<?> actionSourceClass = load(ACTION_SOURCE);
            actionSourceOfPlayer = actionSourceClass.getMethod("ofPlayer", Player.class, load("appeng.api.networking.security.IActionHost"));
            storageHelperClass = load(STORAGE_HELPER);
            energySourceClass = load(I_ENERGY_SOURCE);
            actionableModulate = Enum.valueOf((Class<Enum>) actionableClass.asSubclass(Enum.class), "MODULATE");
            poweredExtraction = storageHelperClass.getMethod("poweredExtraction", energySourceClass, meStorageClass, aeKeyClass, long.class, actionSourceClass, actionableClass);
            gridGetEnergyService = gridClass.getMethod("getEnergyService");
            storageExtractLoaded = true;
            return true;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException t) {
            warnOnce("initializing storage extraction API; ME extraction disabled", t);
            storageExtractLoaded = false;
            return false;
        }
    }

    private static boolean ensureCraftingQueryReflection() {
        if (craftingQueryLoaded != null) {
            return craftingQueryLoaded;
        }
        if (!ensureStorageReadReflection()) {
            craftingQueryLoaded = false;
            return false;
        }
        try {
            craftingServiceClass = load(I_CRAFTING_SERVICE);
            gridGetCraftingService = gridClass.getMethod("getCraftingService");
            getCraftables = craftingServiceClass.getMethod("getCraftables", load("appeng.api.storage.AEKeyFilter"));
            craftingQueryLoaded = true;
            return true;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException t) {
            warnOnce("initializing crafting query API; craftability queries disabled", t);
            craftingQueryLoaded = false;
            return false;
        }
    }

    private static boolean ensureCraftUiReflection() {
        if (craftUiLoaded != null) {
            return craftUiLoaded;
        }
        if (!ensureStorageReadReflection()) {
            craftUiLoaded = false;
            return false;
        }
        try {
            craftAmountMenuClass = load(CRAFT_AMOUNT_MENU);
            menuLocatorsClass = load(MENU_LOCATORS);
            menuLocatorClass = load("appeng.menu.locator.MenuLocator");
            menuLocatorsForInventorySlot = menuLocatorsClass.getMethod("forInventorySlot", int.class);
            wirelessTerminalMenuHostClass = load("appeng.helpers.WirelessTerminalMenuHost");
            menuLocatorLocate = menuLocatorClass.getMethod("locate", Player.class, Class.class);
            menuHostGetActionableNode = wirelessTerminalMenuHostClass.getMethod("getActionableNode");
            wtlibCurioLocatorCtor = resolveWtlibCurioLocatorCtor();
            craftAmountOpen = craftAmountMenuClass.getMethod("open", ServerPlayer.class, menuLocatorClass, aeKeyClass, int.class);
            craftUiLoaded = true;
            return true;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException t) {
            warnOnce("initializing crafting menu API; crafting UI disabled", t);
            craftUiLoaded = false;
            return false;
        }
    }

    private static boolean ensureWirelessType() {
        if (wirelessTypeLoaded != null) {
            return wirelessTypeLoaded;
        }
        if (!ModList.get().isLoaded(MOD_ID)) {
            wirelessTypeLoaded = false;
            return false;
        }
        try {
            wirelessAccessPointClass = load(I_WAP);
            wirelessTypeLoaded = true;
            return true;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException t) {
            warnOnce("initializing wireless access point type; WAP binding disabled", t);
            wirelessTypeLoaded = false;
            return false;
        }
    }

    private static boolean ensureWirelessGridBridge() {
        if (wirelessGridBridgeLoaded != null) {
            return wirelessGridBridgeLoaded;
        }
        if (!ensureWirelessType()) {
            wirelessGridBridgeLoaded = false;
            return false;
        }
        try {
            gridNodeClass = load(I_GRID_NODE);
            wapGetActionableNode = wirelessAccessPointClass.getMethod("getActionableNode");
            gridNodeGetGrid = gridNodeClass.getMethod("getGrid");
            wirelessGridBridgeLoaded = true;
            return true;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException t) {
            warnOnce("initializing wireless grid API; WAP grid access disabled", t);
            wirelessGridBridgeLoaded = false;
            return false;
        }
    }

    private static boolean ensureGridLinkablesApi() {
        if (gridLinkablesApiLoaded != null) {
            return gridLinkablesApiLoaded;
        }
        if (!ModList.get().isLoaded(MOD_ID)) {
            gridLinkablesApiLoaded = false;
            return false;
        }
        try {
            gridLinkablesClass = load(GRID_LINKABLES);
            gridLinkableHandlerClass = load(I_GRID_LINKABLE_HANDLER);
            Class<?> itemLike = load("net.minecraft.world.level.ItemLike");
            gridLinkablesRegister = gridLinkablesClass.getMethod("register", itemLike, gridLinkableHandlerClass);
            gridLinkablesApiLoaded = true;
            return true;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException t) {
            warnOnce("initializing GridLinkables API; terminal-style binding disabled", t);
            gridLinkablesApiLoaded = false;
            return false;
        }
    }

    static boolean isWirelessAccessPoint(Object blockEntity) {
        return ensureWirelessType() && wirelessAccessPointClass != null && wirelessAccessPointClass.isInstance(blockEntity);
    }

    @Nullable
    static Object getGridFromWirelessAccessPoint(Object blockEntity) {
        if (!ensureWirelessGridBridge() || wirelessAccessPointClass == null || !wirelessAccessPointClass.isInstance(blockEntity)) {
            return null;
        }
        try {
            Object node = wapGetActionableNode.invoke(blockEntity);
            return node == null ? null : gridNodeGetGrid.invoke(node);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException failure) {
            warnOnce("resolving WAP grid; treating access point as unavailable", failure);
            return null;
        }
    }

    static long countAvailable(Object grid, ItemStack request) {
        if (!ensureStorageReadReflection() || grid == null || request.isEmpty()) {
            return 0;
        }
        try {
            Object storageService = gridGetStorageService.invoke(grid);
            Object inventory = storageServiceGetInventory.invoke(storageService);
            Object key = aeItemKeyOf.invoke(null, request);
            if (key == null) {
                return 0;
            }
            Object stacks = getAvailableStacks.invoke(inventory);
            Object amount = keyCounterGet.invoke(stacks, key);
            return amount instanceof Number number ? number.longValue() : 0;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException failure) {
            warnOnce("reading ME stock; returning zero available", failure);
            return 0;
        }
    }

    static boolean isCraftable(Object grid, ItemStack request) {
        if (!ensureCraftingQueryReflection() || grid == null || request.isEmpty()) {
            return false;
        }
        try {
            Object key = aeItemKeyOf.invoke(null, request);
            if (key == null) {
                return false;
            }
            Object craftingService = gridGetCraftingService.invoke(grid);
            Set<?> craftables = (Set<?>) getCraftables.invoke(craftingService, java.lang.reflect.Proxy.newProxyInstance(
                  Ae2Reflection.class.getClassLoader(),
                  new Class[]{load("appeng.api.storage.AEKeyFilter")},
                  (proxy, method, args) -> method.getName().equals("matches") && args != null && args.length == 1 && key.equals(args[0])
            ));
            return craftables != null && !craftables.isEmpty();
        } catch (ReflectiveOperationException | LinkageError | RuntimeException failure) {
            warnOnce("querying craftable items; treating request as not craftable", failure);
            return false;
        }
    }

    static long extract(Player player, Object wirelessAccessPoint, ItemStack request, long amount) {
        if (!ensureStorageExtractReflection() || !(player instanceof ServerPlayer) || request.isEmpty() || amount <= 0 || wirelessAccessPoint == null) {
            return 0;
        }
        try {
            Object grid = getGridFromWirelessAccessPoint(wirelessAccessPoint);
            if (grid == null) {
                return 0;
            }
            Object storageService = gridGetStorageService.invoke(grid);
            Object inventory = storageServiceGetInventory.invoke(storageService);
            Object energy = gridGetEnergyService.invoke(grid);
            Object key = aeItemKeyOf.invoke(null, request);
            if (key == null) {
                return 0;
            }
            Object actionSource = actionSourceOfPlayer.invoke(null, player, wirelessAccessPoint);
            Object extracted = poweredExtraction.invoke(null, energy, inventory, key, amount, actionSource, actionableModulate);
            return extracted instanceof Number number ? number.longValue() : 0;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException failure) {
            warnOnce("extracting ME items; extraction could not be confirmed", failure);
            return 0;
        }
    }

    static boolean openCraftAmount(ServerPlayer player, Object wirelessAccessPoint, ItemStack request, int initialAmount) {
        if (wirelessAccessPoint == null || request.isEmpty() || initialAmount <= 0) {
            return false;
        }
        if (!ensureStorageReadReflection()) {
            return false;
        }
        try {
            Object key = aeItemKeyOf.invoke(null, request);
            if (key == null) {
                return false;
            }
            if (!ensureCraftUiReflection()) {
                return false;
            }
            Object locator = resolveCraftAmountMenuLocator(player, wirelessAccessPoint);
            if (locator == null) {
                return false;
            }
            // AE2 owns menu creation, initial item synchronization, and broadcastChanges.
            craftAmountOpen.invoke(null, player, locator, key, initialAmount);
            return craftAmountMenuClass.isInstance(player.containerMenu);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException failure) {
            warnOnce("opening crafting amount menu; menu request failed", failure);
            return false;
        }
    }

    /** Compare grids when {@code ==} fails but AE exposes the same crafting/storage service instances. */
    private static boolean gridsEquivalent(@Nullable Object gridA, @Nullable Object gridB) {
        if (gridA == null || gridB == null) {
            return false;
        }
        if (gridA == gridB) {
            return true;
        }
        if (!ensureCraftingQueryReflection()) {
            return false;
        }
        try {
            Object craftA = gridGetCraftingService.invoke(gridA);
            Object craftB = gridGetCraftingService.invoke(gridB);
            if (craftA != null && craftA == craftB) {
                return true;
            }
            Object storA = gridGetStorageService.invoke(gridA);
            Object storB = gridGetStorageService.invoke(gridB);
            return storA != null && storA == storB;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException t) {
            warnOnce("comparing terminal grids; treating grids as different", t);
            return false;
        }
    }

    /**
     * Resolve a menu locator for {@link appeng.menu.me.crafting.CraftAmountMenu}: linked wireless terminal in player inventory or AE Curios handler slots.
     */
    @Nullable
    private static Object resolveCraftAmountMenuLocator(ServerPlayer player, Object wirelessAccessPoint) {
        Object boundGrid = getGridFromWirelessAccessPoint(wirelessAccessPoint);
        if (boundGrid == null || menuLocatorsForInventorySlot == null) {
            return null;
        }
        try {
            var inv = player.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) {
                Object locator = menuLocatorsForInventorySlot.invoke(null, i);
                Object host = locateWirelessTerminalHost(player, locator);
                if (hostUsesGrid(host, boundGrid)) {
                    return locator;
                }
            }
            if (ModList.get().isLoaded("curios") && wtlibCurioLocatorCtor != null) {
                var curiosHandler = CuriosApi.getCuriosHelper().getCuriosHandler(player).resolve().orElse(null);
                if (curiosHandler != null) {
                    for (var entry : curiosHandler.getCurios().entrySet()) {
                        String identifier = entry.getKey();
                        var stacksHandler = entry.getValue();
                        for (int i = 0; i < stacksHandler.getStacks().getSlots(); i++) {
                            Object locator = wtlibCurioLocatorCtor.newInstance(identifier, i);
                            Object host = locateWirelessTerminalHost(player, locator);
                            if (hostUsesGrid(host, boundGrid)) {
                                return locator;
                            }
                        }
                    }
                }
            }
        } catch (ReflectiveOperationException | LinkageError | RuntimeException failure) {
            warnOnce("finding inventory or Curios terminal locator; no locator returned", failure);
        }
        return null;
    }

    @Nullable
    private static Object locateWirelessTerminalHost(Player player, Object locator) {
        if (locator == null || wirelessTerminalMenuHostClass == null) {
            return null;
        }
        try {
            Object host = menuLocatorLocate.invoke(locator, player, wirelessTerminalMenuHostClass);
            return wirelessTerminalMenuHostClass.isInstance(host) ? host : null;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException t) {
            warnOnce("locating wireless terminal host; this locator was skipped", t);
            return null;
        }
    }

    private static boolean hostUsesGrid(@Nullable Object host, Object boundGrid) {
        if (host == null || boundGrid == null) {
            return false;
        }
        try {
            refreshTerminalHost(host);
            Object actionableGrid = getGridFromActionHost(host);
            return gridsEquivalent(actionableGrid, boundGrid);
        } catch (LinkageError | RuntimeException t) {
            warnOnce("checking terminal grid compatibility; this terminal was skipped", t);
            return false;
        }
    }

    private static void refreshTerminalHost(Object host) {
        for (String methodName : new String[]{"updateConnectedAccessPoint", "updateLinkStatus"}) {
            try {
                Method method = host.getClass().getMethod(methodName);
                method.invoke(host);
            } catch (NoSuchMethodException ignored) {
            } catch (ReflectiveOperationException | LinkageError | RuntimeException failure) {
                warnOnce("refreshing wireless terminal host; refresh failed", failure);
            }
        }
    }

    @Nullable
    private static Object getGridFromActionHost(Object host) {
        try {
            Object node = menuHostGetActionableNode.invoke(host);
            return node == null ? null : gridNodeGetGrid.invoke(node);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException t) {
            warnOnce("reading wireless terminal grid; treating terminal as disconnected", t);
            return null;
        }
    }

    @Nullable
    private static Constructor<?> resolveWtlibCurioLocatorCtor() {
        if (!ModList.get().isLoaded("ae2wtlib")) {
            return null;
        }
        try {
            return load("de.mari_023.ae2wtlib.curio.CurioLocator").getConstructor(String.class, int.class);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException failure) {
            warnOnce("initializing AE2wtlib CurioLocator; Curios terminal lookup disabled", failure);
            return null;
        }
    }

    static boolean registerGridLinkable(Item item, LinkOperations operations) {
        if (!ensureGridLinkablesApi() || item == null || operations == null) {
            return false;
        }
        try {
            Object handler = java.lang.reflect.Proxy.newProxyInstance(
                  Ae2Reflection.class.getClassLoader(),
                  new Class[]{gridLinkableHandlerClass},
                  (proxy, method, args) -> {
                      String name = method.getName();
                      if ("canLink".equals(name)) {
                          return args != null && args.length == 1 && args[0] instanceof ItemStack stack && operations.canLink(stack);
                      }
                      if ("link".equals(name) && args != null && args.length == 2 && args[0] instanceof ItemStack stack && args[1] instanceof GlobalPos globalPos) {
                          operations.link(stack, globalPos.dimension(), globalPos.pos());
                          return null;
                      }
                      if ("unlink".equals(name) && args != null && args.length == 1 && args[0] instanceof ItemStack stack) {
                          operations.unlink(stack);
                          return null;
                      }
                      return method.getDefaultValue();
                  }
            );
            gridLinkablesRegister.invoke(null, item, handler);
            return true;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException t) {
            warnOnce("registering GridLinkables handler; item linking registration failed", t);
            return false;
        }
    }

    private static void warnOnce(String operation, Throwable failure) {
        Throwable cause = failure;
        while (cause instanceof InvocationTargetException invocation && invocation.getCause() != null) {
            cause = invocation.getCause();
        }
        // Reflection wraps target failures: never turn VM shutdown/resource failures into missing stock.
        if (cause instanceof VirtualMachineError fatal) {
            throw fatal;
        }
        if (cause instanceof ThreadDeath fatal) {
            throw fatal;
        }
        if (REPORTED_FAILURES.add(operation)) {
            MekConfigCardUpgradesMod.LOGGER.warn("AE2 compatibility failure while {} (reported once)", operation, cause);
        }
    }

    private static Class<?> load(String name) throws ClassNotFoundException {
        return Class.forName(name);
    }

    interface LinkOperations {
        boolean canLink(ItemStack stack);

        void link(ItemStack stack, ResourceKey<Level> dimension, BlockPos pos);

        void unlink(ItemStack stack);
    }
}
