package p;


import com.livecvd.settings.SettingsModel;
import p.Ab;
import p.Ac;
import p.Ah;
import p.An;
import p.Ao;

public final class Aj {
    private final Ac fillAggregator;
    private final An mboRouter;
    private final Ao tradeHandler;
    private final Ab dataIntegrityMonitor;
    private Ah committedBidAccumulator = new Ah();
    private Ah committedAskAccumulator = new Ah();
    private Ah pendingBidAccumulator;
    private Ah pendingAskAccumulator;
    private volatile long committedEpoch = 1L;
    private volatile long pendingEpoch;
    private volatile long archivedEpoch;
    private volatile long pendingBoundarySerial;
    private volatile long pendingBoundaryFrameNs = Long.MIN_VALUE;
    private volatile long pendingRecoverySequence;
    private volatile long epochCommitCount;
    private volatile long epochRollbackCount;
    private volatile long epochStartPublicationCount;
    private volatile String lastStatus = "NOT_COMPUTED";
    private volatile long lastAccumulatedFrameNs = Long.MIN_VALUE;
    private volatile A lastResult = A.invalid("NOT_COMPUTED", Ab.Ad.OK);

    public Aj(Ac ac, An an, Ao ao) {
        this(ac, an, ao, new Ab());
    }

    public Aj(Ac ac, An an, Ao ao, Ab ab) {
        if (ac == null || an == null || ao == null || ab == null) {
            throw new IllegalArgumentException("Dependencies must not be null");
        }
        this.fillAggregator = ac;
        this.mboRouter = an;
        this.tradeHandler = ao;
        this.dataIntegrityMonitor = ab;
        this.committedEpoch = ab.getCommittedEpoch();
    }

    public synchronized A compute(long l, SettingsModel settingsModel) {
        if (l <= 0L || settingsModel == null) {
            return this.invalid("INVALID_FRAME_OR_SETTINGS", Ab.Ad.OK);
        }
        if (this.lastAccumulatedFrameNs != Long.MIN_VALUE && l < this.lastAccumulatedFrameNs) {
            this.dataIntegrityMonitor.reportOutOfOrderFrame(l, this.lastAccumulatedFrameNs, l);
            return this.invalidFromIntegrity();
        }
        Ab.Ac ac = this.dataIntegrityMonitor.snapshot();
        if (this.pendingEpoch != 0L && !ac.isRecoveryValidating()) {
            this.rollbackPending("RECOVERY_STATE_CHANGED_BEFORE_COMMIT", l);
            return this.invalidFromIntegrity();
        }
        if (ac.isRecoveryValidating()) {
            return this.validateAndCommitPendingEpoch(l, settingsModel, ac);
        }
        if (!ac.isOutputUsable()) {
            return this.invalid("DATA_INTEGRITY:" + ac.describe(), ac.status);
        }
        return this.computeCommitted(l, settingsModel, false, 0L, 0L);
    }

    private A computeCommitted(long l, SettingsModel settingsModel, boolean bl, long l2, long l3) {
        if (!this.mboRouter.isMboFresh(l, settingsModel)) {
            return this.invalid("NO_FRESH_MBO", Ab.Ad.OK);
        }
        if (!this.tradeHandler.isContractVerified()) {
            return this.invalid("TRADE_CONTRACT_UNVERIFIED:" + this.tradeHandler.getContractStatus(), Ab.Ad.OK);
        }
        if (l == this.lastAccumulatedFrameNs && this.lastResult.valid) {
            return this.lastResult;
        }
        Ac.A a = this.fillAggregator.processFrameContribution(l, settingsModel);
        if (!Aj.finite(a)) {
            return this.invalid("NON_FINITE_FRAME_CONTRIBUTION", Ab.Ad.OK);
        }
        Ab.Ac ac = this.dataIntegrityMonitor.snapshot();
        if (!ac.isOutputUsable()) {
            return this.invalid("DATA_INTEGRITY:" + ac.describe(), ac.status);
        }
        this.committedBidAccumulator.addDelta(a.passiveBid, l);
        this.committedAskAccumulator.addDelta(a.passiveAsk, l);
        return this.publishCommitted(l, a, bl, l2, l3);
    }

    public synchronized boolean beginPendingRecoveryEpoch(long l, long l2, long l3, long l4) {
        if (!this.dataIntegrityMonitor.isRecoveryValidating() || l <= this.committedEpoch || l != this.dataIntegrityMonitor.getPendingEpoch() || l2 != this.dataIntegrityMonitor.getValidationBoundarySerial()) {
            return false;
        }
        this.pendingBidAccumulator = new Ah(
                this.committedBidAccumulator.getCumulativeSum());

        this.pendingAskAccumulator = new Ah(
                this.committedAskAccumulator.getCumulativeSum());
        this.pendingEpoch = l;
        this.pendingBoundarySerial = l2;
        this.pendingBoundaryFrameNs = l3;
        this.pendingRecoverySequence = l4;
        return true;
    }

    private A validateAndCommitPendingEpoch(long l, SettingsModel settingsModel, Ab.Ac ac) {
        if (this.pendingBidAccumulator == null || this.pendingAskAccumulator == null || this.pendingEpoch == 0L || this.pendingEpoch != ac.pendingEpoch || this.pendingBoundarySerial != ac.validationBoundarySerial || this.pendingBoundaryFrameNs != Long.MIN_VALUE && l <= this.pendingBoundaryFrameNs) {
            this.rollbackPending("PENDING_EPOCH_GUARD_FAILED", l);
            return this.invalidFromIntegrity();
        }
        if (!this.mboRouter.isMboFresh(l, settingsModel) || !this.tradeHandler.isContractVerified()) {
            return this.invalid("RECOVERY_VALIDATION_WAITING_FOR_GUARDS", Ab.Ad.RECOVERY_VALIDATING);
        }
        Ac.A a = this.fillAggregator.processFrameContribution(l, settingsModel);
        if (!Aj.finite(a)) {
            this.rollbackPending("NON_FINITE_RECOVERY_CONTRIBUTION", l);
            return this.invalidFromIntegrity();
        }
        Ab.Ac ac2 = this.dataIntegrityMonitor.snapshot();
        if (!ac2.isRecoveryValidating() || ac2.pendingEpoch != this.pendingEpoch || ac2.activeCauseMask != ac.activeCauseMask) {
            this.rollbackPending("RECOVERY_CAUSE_OR_STATE_CHANGED", l);
            return this.invalidFromIntegrity();
        }
        this.pendingBidAccumulator.addDelta(a.passiveBid, l);
        this.pendingAskAccumulator.addDelta(a.passiveAsk, l);
        long l2 = this.committedEpoch;
        if (!this.dataIntegrityMonitor.commitRecoveryValidation(this.pendingEpoch, l)) {
            this.rollbackPending("RECOVERY_MONITOR_COMMIT_REJECTED", l);
            return this.invalidFromIntegrity();
        }



        this.committedBidAccumulator = this.pendingBidAccumulator;
        this.committedAskAccumulator = this.pendingAskAccumulator;
        this.committedEpoch = this.pendingEpoch;
        this.archivedEpoch = l2;
        this.pendingBidAccumulator = null;
        this.pendingAskAccumulator = null;
        this.pendingEpoch = 0L;
        this.pendingBoundarySerial = 0L;
        this.pendingBoundaryFrameNs = Long.MIN_VALUE;
        ++this.epochCommitCount;
        ++this.epochStartPublicationCount;
        this.lastAccumulatedFrameNs = Long.MIN_VALUE;
        return this.publishCommitted(l, a, true, l2, this.pendingRecoverySequence);
    }

    private A publishCommitted(long l, Ac.A a, boolean bl, long l2, long l3) {
        double d;
        double d2 = this.committedBidAccumulator.getCumulativeSum();
        double d3 = d2 - (d = this.committedAskAccumulator.getCumulativeSum());
        if (!Double.isFinite(d3)) {
            return this.invalid("NON_FINITE_CUMULATIVE_NET", Ab.Ad.OK);
        }
        this.lastStatus = bl ? "RECOVERED_NEW_EPOCH" : "OK";
        this.lastAccumulatedFrameNs = l;
        this.lastResult = A.valid(d3, d2, d, a.passiveBid, a.passiveAsk, this.committedEpoch, bl, l2, l3);
        return this.lastResult;
    }

    private static boolean finite(Ac.A a) {
        return a != null && Double.isFinite(a.passiveBid) && Double.isFinite(a.passiveAsk) && Double.isFinite(a.net);
    }

    public synchronized void discardPendingRecoveryEpoch(String string, long l) {
        this.rollbackPending(string, l);
    }

    private void rollbackPending(String string, long l) {
        this.pendingBidAccumulator = null;
        this.pendingAskAccumulator = null;
        this.pendingEpoch = 0L;
        this.pendingBoundarySerial = 0L;
        this.pendingBoundaryFrameNs = Long.MIN_VALUE;
        this.pendingRecoverySequence = 0L;
        ++this.epochRollbackCount;
        this.dataIntegrityMonitor.failRecoveryValidation(string, l);
    }

    private A invalidFromIntegrity() {
        Ab.Ac ac = this.dataIntegrityMonitor.snapshot();
        return this.invalid("DATA_INTEGRITY:" + ac.describe(), ac.status);
    }

    private A invalid(String string, Ab.Ad ad) {
        this.lastStatus = string;
        this.lastResult = A.invalid(string, ad);
        return this.lastResult;
    }

    public double getCumulativeValue() {
        return this.getCumulativePassiveBid() - this.getCumulativePassiveAsk();
    }

    public double getCumulativePassiveBid() {
        return this.committedBidAccumulator.getCumulativeSum();
    }

    public double getCumulativePassiveAsk() {
        return this.committedAskAccumulator.getCumulativeSum();
    }

    public String getLastStatus() {
        return this.lastStatus;
    }

    public long getLastAccumulatedFrameNs() {
        return this.lastAccumulatedFrameNs;
    }

    public long getCommittedEpoch() {
        return this.committedEpoch;
    }

    public long getPendingEpoch() {
        return this.pendingEpoch;
    }

    public long getArchivedEpoch() {
        return this.archivedEpoch;
    }

    public long getEpochCommitCount() {
        return this.epochCommitCount;
    }

    public long getEpochRollbackCount() {
        return this.epochRollbackCount;
    }

    public long getEpochStartPublicationCount() {
        return this.epochStartPublicationCount;
    }

    public synchronized void onRealtimeStartPreserveCumulative() {
        this.lastStatus = "WAITING_FOR_LIVE_MBO";
        this.lastAccumulatedFrameNs = Long.MIN_VALUE;
        this.lastResult = A.invalid(this.lastStatus, this.dataIntegrityMonitor.snapshot().status);
    }

    public synchronized void onReplayGenerationReset(boolean bl) {
        this.discardPendingLocalOnly();
        if (!bl) {
            this.committedBidAccumulator.reset();
            this.committedAskAccumulator.reset();
        }
        this.lastStatus = "REPLAY_GENERATION_RESET";
        this.lastAccumulatedFrameNs = Long.MIN_VALUE;
        this.lastResult = A.invalid(this.lastStatus, this.dataIntegrityMonitor.snapshot().status);
    }

    public synchronized void clear() {
        this.committedBidAccumulator = new Ah();
        this.committedAskAccumulator = new Ah();
        this.committedEpoch = 1L;
        this.archivedEpoch = 0L;
        this.discardPendingLocalOnly();
        this.epochCommitCount = 0L;
        this.epochRollbackCount = 0L;
        this.epochStartPublicationCount = 0L;
        this.lastAccumulatedFrameNs = Long.MIN_VALUE;
        this.lastStatus = "CLEARED";
        this.lastResult = A.invalid(this.lastStatus, Ab.Ad.OK);
    }

    private void discardPendingLocalOnly() {
        this.pendingBidAccumulator = null;
        this.pendingAskAccumulator = null;
        this.pendingEpoch = 0L;
        this.pendingBoundarySerial = 0L;
        this.pendingBoundaryFrameNs = Long.MIN_VALUE;
        this.pendingRecoverySequence = 0L;
    }

    public static final class A {
        public final boolean valid;
        public final double value;
        public final double netValue;
        public final double passiveBidValue;
        public final double passiveAskValue;
        public final double frameDelta;
        public final double framePassiveBid;
        public final double framePassiveAsk;
        public final String status;
        public final Ab.Ad dataIntegrityStatus;
        public final long cumulativeEpoch;
        public final boolean epochStart;
        public final long archivedEpoch;
        public final long recoverySequence;

        private A(boolean bl, double d, double d2, double d3, double d4, double d5, String string, Ab.Ad ad, long l, boolean bl2, long l2, long l3) {
            this.valid = bl;
            this.value = d;
            this.netValue = d;
            this.passiveBidValue = d2;
            this.passiveAskValue = d3;
            this.framePassiveBid = d4;
            this.framePassiveAsk = d5;
            this.frameDelta = d4 - d5;
            this.status = string == null ? "" : string;
            this.dataIntegrityStatus = ad == null ? Ab.Ad.OK : ad;
            this.cumulativeEpoch = l;
            this.epochStart = bl2;
            this.archivedEpoch = l2;
            this.recoverySequence = l3;
        }

        public static A valid(double d, double d2, double d3, double d4, double d5) {
            return A.valid(d, d2, d3, d4, d5, 1L, false, 0L, 0L);
        }

        private static A valid(double d, double d2, double d3, double d4, double d5, long l, boolean bl, long l2, long l3) {
            return new A(true, d, d2, d3, d4, d5, bl ? "RECOVERED_NEW_EPOCH" : "OK", Ab.Ad.OK, l, bl, l2, l3);
        }

        public static A invalid(String string, Ab.Ad ad) {
            return new A(false, Double.NaN, Double.NaN, Double.NaN, Double.NaN, Double.NaN, string, ad, 0L, false, 0L, 0L);
        }
    }
}

