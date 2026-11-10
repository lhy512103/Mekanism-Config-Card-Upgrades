import com.lhy.mekccupgrades.security.OperationLimits;

/** Exercises the actual production coordinate limits without loading a game runtime. */
public final class OperationLimitsContractTest {
    public static void main(String[] args) {
        check(true, 0, 0, 0, 0, 0, 0);
        check(true, 0, 0, 0, 15, 15, 15);
        check(true, 15, 15, 15, 0, 0, 0);
        check(true, -16, -16, -16, -1, -1, -1);
        check(true, 0, 0, 0, 31, 15, 7);
        check(false, 0, 0, 0, 31, 15, 8);
        check(false, 0, 0, 0, 32, 0, 0);
        check(false, 0, 0, 0, 31, 31, 31);
        check(false, Integer.MIN_VALUE, 0, 0, Integer.MAX_VALUE, 0, 0);
        check(false, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE);
        System.out.println("PASS: 10 production OperationLimits boundary cases");
    }

    private static void check(boolean expected, int x1, int y1, int z1, int x2, int y2, int z2) {
        if (OperationLimits.validBox(x1, y1, z1, x2, y2, z2) != expected) {
            throw new AssertionError("Unexpected limit result at " + x1 + "," + y1 + "," + z1 + " -> " + x2 + "," + y2 + "," + z2);
        }
    }
}
