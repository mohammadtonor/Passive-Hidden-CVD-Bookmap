package p;

public final class Au {
    public static final long NS_PER_SECOND = 1000000000L;
    public static final long NS_PER_MS = 1000000L;
    public static final double MAX_DELTA_ABS = 1.0E9;
    public static final int DELTA_SCALE = 4;
    public static final double MAX_CUMULATIVE_ABS = 1.0E12;
    public static final double BASE_MULTIPLIER = 1.0;
    public static final double LOG_BASE = Math.E;
    public static final double MIN_WEIGHT = 0.1;
    public static final double MAX_WEIGHT = 2.5;
    public static final double[] WEIGHT_LOOKUP = new double[]{1.0, 1.05, 1.12, 1.19, 1.27, 1.35, 1.44, 1.53, 1.63, 1.73, 1.84, 1.95, 2.07, 2.19, 2.32, 2.45, 2.5, 2.5, 2.5, 2.5};
    public static final int[] DECOY_LOOKUP = new int[]{26, 43, 60, 77, 94, 111, 112, 129, 146, 163, 180, 197, 214, 231, 248, 9};

    private Au() {
    }
}


