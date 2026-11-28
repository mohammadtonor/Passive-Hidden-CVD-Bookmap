package p;


import com.livecvd.settings.SettingsModel;

public final class Aq {
    private volatile long chartNowNs = 0L;

    private volatile long lastObservedFrameNs = Long.MIN_VALUE;

    private volatile long lastProcessedFrameNs = Long.MIN_VALUE;

    private volatile long lastPruneNs = 0L;

    private volatile long lastPlotNs = Long.MIN_VALUE;

    private volatile long realtimeStartNs = 0L;

    private volatile long runtimeGeneration = 1L;

    private volatile long sameFrameCount = 0L;

    private volatile long olderFrameCount = 0L;

    public synchronized void setChartNowNs(long paramLong) {
        if (paramLong > 0L)
            this.chartNowNs = paramLong;
    }

    public long getChartNowNs() {
        return this.chartNowNs;
    }

    public synchronized void setRealtimeStartNs(long paramLong) {
        this.realtimeStartNs = Math.max(0L, paramLong);
    }

    public long getRealtimeStartNs() {
        return this.realtimeStartNs;
    }

    public long getRuntimeGeneration() {
        return this.runtimeGeneration;
    }

    public long quantizeToFrame(long paramLong1, long paramLong2) {
        return (paramLong1 <= 0L || paramLong2 <= 0L) ? 0L : (paramLong1 - Math.floorMod(paramLong1, paramLong2));
    }

    public synchronized Aa observeFrame(long paramLong) {
        long l = this.lastObservedFrameNs;
        if (paramLong <= 0L)
            return new Aa(A.INVALID, paramLong, l, this.runtimeGeneration);
        if (l == Long.MIN_VALUE) {
            this.lastObservedFrameNs = paramLong;
            return new Aa(A.FIRST_FRAME, paramLong, l, this.runtimeGeneration);
        }
        if (paramLong == l) {
            this.sameFrameCount = saturatingIncrement(this.sameFrameCount);
            return new Aa(A.SAME_FRAME, paramLong, l, this.runtimeGeneration);
        }
        if (paramLong > l) {
            this.lastObservedFrameNs = paramLong;
            return new Aa(A.NEWER_FRAME, paramLong, l, this.runtimeGeneration);
        }
        this.olderFrameCount = saturatingIncrement(this.olderFrameCount);
        return new Aa(A.OLDER_FRAME, paramLong, l, this.runtimeGeneration);
    }

    public long getLastObservedFrameNs() {
        return this.lastObservedFrameNs;
    }

    public long getLastFrameNs() {
        return this.lastProcessedFrameNs;
    }

    public synchronized void setLastFrameNs(long paramLong) {
        markFrameProcessed(paramLong);
    }

    public synchronized void markFrameProcessed(long paramLong) {
        if (paramLong <= 0L)
            return;
        if (this.lastProcessedFrameNs != Long.MIN_VALUE && paramLong < this.lastProcessedFrameNs)
            throw new IllegalArgumentException("Processed frame cannot move backwards");
        this.lastProcessedFrameNs = paramLong;
    }

    public boolean isNewFrame(long paramLong) {
        return (paramLong > 0L && paramLong != this.lastProcessedFrameNs);
    }

    public boolean maintenanceDue(long paramLong1, long paramLong2) {
        if (paramLong1 <= 0L)
            return false;
        if (this.lastPruneNs <= 0L)
            return true;
        long l = paramLong1 - this.lastPruneNs;
        return (l >= Math.max(1L, paramLong2));
    }

    public long getLastPruneNs() {
        return this.lastPruneNs;
    }

    public synchronized void setLastPruneNs(long paramLong) {
        if (paramLong > 0L && (this.lastPruneNs <= 0L || paramLong >= this.lastPruneNs))
            this.lastPruneNs = paramLong;
    }

    public synchronized void resetMaintenance() {
        this.lastPruneNs = 0L;
    }

    public boolean isPlotDue(long paramLong, SettingsModel paramSettingsModel) {
        if (paramLong <= 0L || paramSettingsModel == null)
            return false;
        long l1 = Math.max(1L, paramSettingsModel.updatePeriodNs);
        if (this.lastPlotNs == Long.MIN_VALUE)
            return true;
        long l2 = paramLong - this.lastPlotNs;
        return (l2 >= l1);
    }

    public long getLastPlotNs() {
        return this.lastPlotNs;
    }

    public synchronized void setLastPlotNs(long paramLong) {
        if (paramLong > 0L && (this.lastPlotNs == Long.MIN_VALUE || paramLong >= this.lastPlotNs))
            this.lastPlotNs = paramLong;
    }

    public synchronized void resetPlot() {
        this.lastPlotNs = Long.MIN_VALUE;
    }

    public synchronized void reset() {
        this.chartNowNs = 0L;
        this.lastObservedFrameNs = Long.MIN_VALUE;
        this.lastProcessedFrameNs = Long.MIN_VALUE;
        this.lastPruneNs = 0L;
        this.lastPlotNs = Long.MIN_VALUE;
        this.realtimeStartNs = 0L;
        this.runtimeGeneration = 1L;
        this.sameFrameCount = 0L;
        this.olderFrameCount = 0L;
    }

    public synchronized void resetFrameState() {
        this.lastObservedFrameNs = Long.MIN_VALUE;
        this.lastProcessedFrameNs = Long.MIN_VALUE;
        this.lastPruneNs = 0L;
        this.lastPlotNs = Long.MIN_VALUE;
    }

    public synchronized long beginNewGeneration(long paramLong) {
        if (this.runtimeGeneration == Long.MAX_VALUE)
            throw new IllegalStateException("Runtime generation exhausted");
        this.runtimeGeneration++;
        this.chartNowNs = Math.max(0L, paramLong);
        this.realtimeStartNs = Math.max(0L, paramLong);
        this.lastObservedFrameNs = Long.MIN_VALUE;
        this.lastProcessedFrameNs = Long.MIN_VALUE;
        this.lastPruneNs = 0L;
        this.lastPlotNs = Long.MIN_VALUE;
        return this.runtimeGeneration;
    }

    public long getSameFrameCount() {
        return this.sameFrameCount;
    }

    public long getOlderFrameCount() {
        return this.olderFrameCount;
    }

    private static long saturatingIncrement(long paramLong) {
        return (paramLong == Long.MAX_VALUE) ? Long.MAX_VALUE : (paramLong + 1L);
    }

    public static final class Aa {
        public final Aq.A decision;

        public final long frameNs;

        public final long previousObservedFrameNs;

        public final long generation;

        private Aa(Aq.A param1A, long param1Long1, long param1Long2, long param1Long3) {
            this.decision = param1A;
            this.frameNs = param1Long1;
            this.previousObservedFrameNs = param1Long2;
            this.generation = param1Long3;
        }
    }

    public enum A {
        INVALID, FIRST_FRAME, NEWER_FRAME, SAME_FRAME, OLDER_FRAME;
    }
}

