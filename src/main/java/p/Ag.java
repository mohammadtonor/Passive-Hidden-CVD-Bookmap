package p;

/*
 * Decompiled with CFR 0.152.
 */

public final class Ag {
    private String lifecycleState = "NEW";
    private boolean computeHistorical;
    private long runtimeGeneration = 1L;
    private long lastFeedEventNs;
    private long lastObservedFrameNs = Long.MIN_VALUE;
    private long lastProcessedFrameNs = Long.MIN_VALUE;
    private long lastCalculatedFrameNs = Long.MIN_VALUE;
    private long lastValidCalculationNs = Long.MIN_VALUE;
    private String lastCalculationStatus = "NOT_RUN";
    private long lastAttemptedPublicationNs = Long.MIN_VALUE;
    private long lastSuccessfulPublicationNs = Long.MIN_VALUE;
    private long lastValidPublicationNs = Long.MIN_VALUE;
    private String lastPublicationType = "NONE";
    private String lastPublicationResult = "NOT_ATTEMPTED";
    private long calculationAttemptCount;
    private long validCalculationCount;
    private long publicationAttemptCount;
    private long publicationSuccessCount;
    private long validPublicationCount;
    private long historicalDisabledFrameCount;
    private long firstContinuityStopFeedNs;
    private long firstContinuityStopFrameNs = Long.MIN_VALUE;
    private long firstContinuityStopGeneration;
    private String firstContinuityStopReason = "NONE";

    public synchronized void recordLifecycle(String string, boolean bl, long l) {
        this.lifecycleState = Ag.normalized(string, "UNKNOWN");
        this.computeHistorical = bl;
        if (l > 0L) {
            this.runtimeGeneration = l;
        }
    }

    public synchronized void beginGeneration(String string, boolean bl, long l) {
        this.recordLifecycle(string, bl, l);
        this.lastFeedEventNs = 0L;
        this.lastObservedFrameNs = Long.MIN_VALUE;
        this.lastProcessedFrameNs = Long.MIN_VALUE;
        this.lastCalculatedFrameNs = Long.MIN_VALUE;
        this.lastValidCalculationNs = Long.MIN_VALUE;
        this.lastCalculationStatus = "NOT_RUN_IN_GENERATION";
        this.lastAttemptedPublicationNs = Long.MIN_VALUE;
        this.lastSuccessfulPublicationNs = Long.MIN_VALUE;
        this.lastValidPublicationNs = Long.MIN_VALUE;
        this.lastPublicationType = "NONE";
        this.lastPublicationResult = "NOT_ATTEMPTED_IN_GENERATION";
    }

    public synchronized void recordFeedEvent(long l) {
        if (l > 0L) {
            this.lastFeedEventNs = l;
        }
    }

    public synchronized void recordObservedFrame(long l, long l2) {
        if (l > 0L) {
            this.lastObservedFrameNs = l;
        }
        if (l2 > 0L) {
            this.runtimeGeneration = l2;
        }
    }

    public synchronized void recordProcessedFrame(long l) {
        if (l > 0L) {
            this.lastProcessedFrameNs = l;
        }
    }

    public synchronized void recordCalculationAttempt(long l) {
        if (l <= 0L) {
            return;
        }
        this.lastCalculatedFrameNs = l;
        this.calculationAttemptCount = Ag.saturatingIncrement(this.calculationAttemptCount);
        this.lastCalculationStatus = "ATTEMPTED";
    }

    public synchronized void recordCalculationResult(long l, boolean bl, String string) {
        if (l <= 0L) {
            return;
        }
        this.lastCalculatedFrameNs = l;
        this.lastCalculationStatus = Ag.normalized(string, bl ? "VALID" : "INVALID");
        if (bl) {
            this.lastValidCalculationNs = l;
            this.validCalculationCount = Ag.saturatingIncrement(this.validCalculationCount);
        }
    }

    public synchronized void recordHistoricalDisabled(long l) {
        if (l > 0L) {
            this.lastCalculatedFrameNs = l;
        }
        this.historicalDisabledFrameCount = Ag.saturatingIncrement(this.historicalDisabledFrameCount);
        this.lastCalculationStatus = "HISTORICAL_COMPUTE_DISABLED_EXPLICIT";
    }

    public synchronized void recordPublicationAttempt(long l, String string) {
        if (l <= 0L) {
            return;
        }
        this.lastAttemptedPublicationNs = l;
        this.lastPublicationType = Ag.normalized(string, "UNKNOWN");
        this.lastPublicationResult = "ATTEMPTED";
        this.publicationAttemptCount = Ag.saturatingIncrement(this.publicationAttemptCount);
    }

    public synchronized void recordPublicationResult(long l, boolean bl, boolean bl2, String string) {
        if (l <= 0L) {
            return;
        }
        this.lastPublicationResult = Ag.normalized(string, bl ? "PUBLISHED" : "REJECTED");
        if (bl) {
            this.lastSuccessfulPublicationNs = l;
            this.publicationSuccessCount = Ag.saturatingIncrement(this.publicationSuccessCount);
            if (bl2) {
                this.lastValidPublicationNs = l;
                this.validPublicationCount = Ag.saturatingIncrement(this.validPublicationCount);
            }
        }
    }

    public synchronized void recordPublicationSkipped(long l, String string) {
        if (l > 0L) {
            this.lastAttemptedPublicationNs = l;
        }
        this.lastPublicationType = "SKIPPED";
        this.lastPublicationResult = Ag.normalized(string, "SKIPPED");
        this.publicationAttemptCount = Ag.saturatingIncrement(this.publicationAttemptCount);
    }

    public synchronized boolean evaluateFirstStop(long l, boolean bl, boolean bl2, String string, long l2, int n, String string2, String string3) {
        boolean bl3;
        if (this.firstContinuityStopFeedNs > 0L || this.lastFeedEventNs <= 0L || this.lastObservedFrameNs <= 0L) {
            return false;
        }
        if ("HISTORICAL".equals(this.lifecycleState) && !this.computeHistorical) {
            return false;
        }
        long l3 = Math.max(1L, l);
        if (this.lastValidPublicationNs > 0L) {
            bl3 = this.lastObservedFrameNs > this.lastValidPublicationNs && Ag.elapsedAtLeast(this.lastFeedEventNs, this.lastValidPublicationNs, l3);
        } else {
            boolean bl4 = bl3 = this.lastValidCalculationNs > 0L && this.lastObservedFrameNs >= this.lastValidCalculationNs && this.lastAttemptedPublicationNs >= this.lastValidCalculationNs;
        }
        if (!bl3) {
            return false;
        }
        this.firstContinuityStopFeedNs = this.lastFeedEventNs;
        this.firstContinuityStopFrameNs = this.lastObservedFrameNs;
        this.firstContinuityStopGeneration = this.runtimeGeneration;
        this.firstContinuityStopReason = bl2 ? "PUBLICATION_FAIL_CLOSED:type=" + Ag.normalized(string, "UNKNOWN") + ";key=" + l2 + ";mask=" + n : (!bl ? "INDICATOR_REGISTRATION_INCOMPLETE" : (this.lastCalculatedFrameNs < this.lastObservedFrameNs ? "CALCULATION_NOT_REACHED" : (this.lastValidCalculationNs < this.lastObservedFrameNs ? "CALCULATION_INVALID:status=" + Ag.normalized(this.lastCalculationStatus, "UNKNOWN") + ";integrity=" + Ag.normalized(string2, "UNKNOWN") + ";cause=" + Ag.normalized(string3, "NONE") : (this.lastAttemptedPublicationNs < this.lastValidCalculationNs ? "PUBLICATION_NOT_ATTEMPTED" : (this.lastSuccessfulPublicationNs < this.lastAttemptedPublicationNs ? "PUBLICATION_REJECTED:result=" + Ag.normalized(this.lastPublicationResult, "UNKNOWN") : "VALID_PUBLICATION_GAP_EXCEEDED_UPDATE_PERIOD")))));
        return true;
    }

    public synchronized A snapshot() {
        return new A(this.lifecycleState, this.computeHistorical, this.runtimeGeneration, this.lastFeedEventNs, this.lastObservedFrameNs, this.lastProcessedFrameNs, this.lastCalculatedFrameNs, this.lastValidCalculationNs, this.lastCalculationStatus, this.lastAttemptedPublicationNs, this.lastSuccessfulPublicationNs, this.lastValidPublicationNs, this.lastPublicationType, this.lastPublicationResult, this.calculationAttemptCount, this.validCalculationCount, this.publicationAttemptCount, this.publicationSuccessCount, this.validPublicationCount, this.historicalDisabledFrameCount, this.firstContinuityStopFeedNs, this.firstContinuityStopFrameNs, this.firstContinuityStopGeneration, this.firstContinuityStopReason);
    }

    private static boolean elapsedAtLeast(long l, long l2, long l3) {
        if (l < l2) {
            return false;
        }
        try {
            return Math.subtractExact(l, l2) >= l3;
        }
        catch (ArithmeticException arithmeticException) {
            return true;
        }
    }

    private static String normalized(String string, String string2) {
        if (string == null || string.isBlank()) {
            return string2;
        }
        return string.replace('\n', '_').replace('\r', '_').replace(' ', '_');
    }

    private static long saturatingIncrement(long l) {
        return l == Long.MAX_VALUE ? Long.MAX_VALUE : l + 1L;
    }

    public record A(String lifecycleState, boolean computeHistorical, long runtimeGeneration, long lastFeedEventNs, long lastObservedFrameNs, long lastProcessedFrameNs, long lastCalculatedFrameNs, long lastValidCalculationNs, String lastCalculationStatus, long lastAttemptedPublicationNs, long lastSuccessfulPublicationNs, long lastValidPublicationNs, String lastPublicationType, String lastPublicationResult, long calculationAttemptCount, long validCalculationCount, long publicationAttemptCount, long publicationSuccessCount, long validPublicationCount, long historicalDisabledFrameCount, long firstContinuityStopFeedNs, long firstContinuityStopFrameNs, long firstContinuityStopGeneration, String firstContinuityStopReason) {
        public boolean hasContinuityStop() {
            return this.firstContinuityStopFeedNs > 0L;
        }
    }
}

