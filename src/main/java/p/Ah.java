package p;


import java.util.concurrent.atomic.AtomicReference;

public final class Ah {
    private final AtomicReference<A> state;

    public Ah() {
        this(0.0);
    }

    public Ah(double initialCumulativeSum) {
        double initial = Double.isFinite(initialCumulativeSum)
                ? clampCumulative(initialCumulativeSum)
                : 0.0;

        this.state = new AtomicReference<>(
                new A(initial, 0L, 0L));
    }

    public void addDelta(double d, long l) {
        double d2;
        A a;
        A a2;
        if (!Double.isFinite(d)) {
            return;
        }
        do {
            a2 = this.state.get();
            d2 = Ah.saturatingAdd(a2.cumulativeSum, d);
        } while (!this.state.compareAndSet(a2, a = new A(d2 = Ah.clampCumulative(d2), l, a2.updateCount + 1L)));
    }

    public void reset() {
        this.state.set(new A(0.0, 0L, 0L));
    }

    public double getCumulativeSum() {
        return this.state.get().cumulativeSum;
    }

    public long getLastUpdateNs() {
        return this.state.get().lastUpdateNs;
    }

    public long getUpdateCount() {
        return this.state.get().updateCount;
    }

    private static double saturatingAdd(double d, double d2) {
        if (Math.abs(d) < 1.0E100 && Math.abs(d2) < 1.0E100) {
            return d + d2;
        }
        if (d2 > 0.0 && d > Double.MAX_VALUE - d2) {
            return 8.988465674311579E307;
        }
        if (d2 < 0.0 && d < -1.7976931348623157E308 - d2) {
            return -8.988465674311579E307;
        }
        double d3 = d + d2;
        if (!Double.isFinite(d3)) {
            return d2 > 0.0 ? 8.988465674311579E307 : -8.988465674311579E307;
        }
        return d3;
    }

    private static double clampCumulative(double d) {
        double d2 = 1.0E12;
        if (d > d2) {
            return d2;
        }
        if (d < -d2) {
            return -d2;
        }
        return d;
    }

    private static final class A {
        final double cumulativeSum;
        final long lastUpdateNs;
        final long updateCount;

        A(double d, long l, long l2) {
            this.cumulativeSum = d;
            this.lastUpdateNs = l;
            this.updateCount = l2;
        }
    }
}

