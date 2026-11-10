package com.lhy.mekccupgrades.security;

/** Server-side work limits, independent of client selection and coordinate arithmetic overflow. */
public final class OperationLimits {
    public static final int MAX_EDGE = 32;
    public static final int MAX_VOLUME = 4096;
    public static final int MAX_TARGETS = 256;
    public static final int MAX_DISTANCE = 32;

    private OperationLimits() {
    }

    public static boolean validBox(int x1, int y1, int z1, int x2, int y2, int z2) {
        long x = Math.abs((long) x1 - x2) + 1;
        long y = Math.abs((long) y1 - y2) + 1;
        long z = Math.abs((long) z1 - z2) + 1;
        return x <= MAX_EDGE && y <= MAX_EDGE && z <= MAX_EDGE && x * y * z <= MAX_VOLUME;
    }
}
