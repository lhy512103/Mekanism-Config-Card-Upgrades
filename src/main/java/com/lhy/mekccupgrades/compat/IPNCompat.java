package com.lhy.mekccupgrades.compat;

import java.lang.reflect.Method;
import net.minecraftforge.fml.ModList;

public final class IPNCompat {
    private IPNCompat() {
    }

    public static void ignoreScreenForLockOverlay(Class<?> screenClass) {
        if (screenClass == null || !ModList.get().isLoaded("inventoryprofilesnext")) {
            return;
        }
        // IPN can reset its hint cache on reload; reapply to the current in-memory hint each time.
        // Never create, rewrite, or repair IPN's persistent integration-hint files.
        applyRuntimeIgnore(screenClass);
    }

    private static void applyRuntimeIgnore(Class<?> screenClass) {
        try {
            Class<?> hintsManagerClass = Class.forName("org.anti_ad.mc.ipnext.integration.HintsManagerNG");
            Object hintsManager = hintsManagerClass.getField("INSTANCE").get(null);
            Method getHints = hintsManagerClass.getMethod("getHints", Class.class);
            Object hintClassData = getHints.invoke(hintsManager, screenClass);
            if (hintClassData == null) {
                return;
            }
            // These setters only update runtime fields; do not mark dirty or invoke IPN save APIs.
            Method setIgnore = hintClassData.getClass().getMethod("setIgnore", boolean.class);
            setIgnore.invoke(hintClassData, true);
            try {
                Method setForce = hintClassData.getClass().getMethod("setForce", boolean.class);
                setForce.invoke(hintClassData, true);
            } catch (ReflectiveOperationException | LinkageError | SecurityException ignored) {
                // Optional mutator: keep the runtime ignore even when this API is unavailable.
            }
        } catch (ReflectiveOperationException | LinkageError | SecurityException ignored) {
            // Optional integration: incompatible IPN versions must not break the screen.
        }
    }
}
