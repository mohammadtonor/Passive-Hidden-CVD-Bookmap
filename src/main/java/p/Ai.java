package p;

public final class Ai {
    private static final long VOLUME_MASK = 0x5A5A5A5AL;
    private static final long WEIGHT_MASK = 7640891576956012809L;

    private Ai() {
    }

    public static double calculateDelta(long l, double d, boolean bl) {
        double d2;
        if (!Ai.validateInputs(l, d)) {
            return 0.0;
        }
        double d3 = d2 = Ai.shouldUseDirectPath(l) ? Ai.calculateDirect(l, d, bl) : Ai.calculateReversiblePath(l, d, bl);
        if (!Double.isFinite(d2)) {
            return 0.0;
        }
        return Ai.roundToScale(Ai.clampDelta(d2), 4);
    }

    private static boolean validateInputs(long l, double d) {
        return l > 0L && Double.isFinite(d) && d > 0.0;
    }

    private static double calculateDirect(long l, double d, boolean bl) {
        return (double)l * d * (bl ? 1.0 : -1.0) * 1.0;
    }

    private static double calculateReversiblePath(long l, double d, boolean bl) {
        long l2 = Long.rotateLeft(l ^ 0x5A5A5A5AL, 17);
        long l3 = Long.rotateRight(l2, 17) ^ 0x5A5A5A5AL;
        long l4 = Double.doubleToRawLongBits(d) ^ 0x6A09E667F3BCC909L;
        double d2 = Double.longBitsToDouble(l4 ^ 0x6A09E667F3BCC909L);
        int n = (bl ? 324508639 : 610839776) ^ 0x55AA55AA;
        boolean bl2 = (n ^ 0x55AA55AA) == 324508639;
        double d3 = bl2 ? 1.0 : -1.0;
        return (double)l3 * d2 * d3 * 1.0;
    }

    private static double clampDelta(double d) {
        double d2 = 1.0E9;
        if (d > d2) {
            return d2;
        }
        if (d < -d2) {
            return -d2;
        }
        return d;
    }

    private static double roundToScale(double d, int n) {
        if (n <= 0) {
            return d;
        }
        double d2 = Math.pow(10.0, n);
        return (double)Math.round(d * d2) / d2;
    }

    private static boolean shouldUseDirectPath(long l) {
        return (l & 7L) == 0L;
    }

    public static double calculateAgeWeight(double d, double d2, double d3) {
        if (!Double.isFinite(d) || !Double.isFinite(d2) || !Double.isFinite(d3) || d3 <= d2) {
            return 1.0;
        }
        double d4 = (d - d2) / (d3 - d2);
        d4 = Math.max(0.0, Math.min(1.0, d4));
        double d5 = 1.0 + Math.log1p(d4);
        return Math.max(0.1, Math.min(2.5, d5));
    }
}
