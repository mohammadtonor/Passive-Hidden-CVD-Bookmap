package p;

import java.util.ArrayDeque;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import com.livecvd.settings.SettingsModel;
import p.Ao;

public final class Ac {
    private final Af orderTracker;
    private final p.A bboCache;
    private final Ao tradeEventHandler;
    private final Ab dataIntegrityMonitor;
    private final ThreadLocal<Integer> sequencerContextDepth = ThreadLocal.withInitial(() -> 0);
    private final Object pendingLock = new Object();
    private final ArrayDeque<Aa> pendingDecreases = new ArrayDeque();
    private final AtomicLong observedDecreaseCount = new AtomicLong();
    private final AtomicLong totalPassiveVolume = new AtomicLong();
    private final AtomicLong totalPassiveBidVolume = new AtomicLong();
    private final AtomicLong totalPassiveAskVolume = new AtomicLong();
    private final AtomicLong totalPassiveCount = new AtomicLong();
    private final AtomicLong confirmedFillCount = new AtomicLong();
    private final AtomicLong rejectedFillCount = new AtomicLong();
    private final AtomicLong ageRejectedCount = new AtomicLong();
    private final AtomicLong depthRejectedCount = new AtomicLong();
    private final AtomicLong confirmationExpiredCount = new AtomicLong();
    private final AtomicLong pendingOverflowDropCount = new AtomicLong();
    private final AtomicLong orderIdentityMismatchCount = new AtomicLong();
    private final AtomicLong contractGenerationRejectedCount = new AtomicLong();
    private final AtomicLong invalidEventSerialRejectedCount = new AtomicLong();
    private final AtomicLong outOfOrderFrameRejectedCount = new AtomicLong();
    private volatile long lastFrameNs = Long.MIN_VALUE;
    private volatile A lastFrameContribution = A.zero();
    private final AtomicBoolean frameDirty = new AtomicBoolean(false);

    public Ac(Af af, p.A a, Ao ao) {
        this(af, a, ao, new Ab());
    }

    public Ac(Af af, p.A a, Ao ao, Ab ab) {
        if (af == null || a == null || ao == null || ab == null) {
            throw new IllegalArgumentException("Dependencies must not be null");
        }
        this.orderTracker = af;
        this.bboCache = a;
        this.tradeEventHandler = ao;
        this.dataIntegrityMonitor = ab;
    }

    public void enterSequencerMutationContext() {
        this.sequencerContextDepth.set(this.sequencerContextDepth.get() + 1);
    }

    public void exitSequencerMutationContext() {
        int n = this.sequencerContextDepth.get();
        if (n <= 0) {
            throw new IllegalStateException("SEQUENCER_CONTEXT_UNBALANCED");
        }
        if (n == 1) {
            this.sequencerContextDepth.remove();
        } else {
            this.sequencerContextDepth.set(n - 1);
        }
    }

    public boolean isSequencerMutationContextActive() {
        return this.sequencerContextDepth.get() > 0;
    }

    public void onObservedDecrease(String string, boolean bl, long l, long l2, long l3, long l4, SettingsModel settingsModel) {
        long l5;
        if (string == null || string.isEmpty() || l2 <= 0L || l == Long.MIN_VALUE || l3 <= 0L || settingsModel == null) {
            return;
        }
        if (l4 <= 0L) {
            this.invalidEventSerialRejectedCount.incrementAndGet();
            this.rejectedFillCount.incrementAndGet();
            this.dataIntegrityMonitor.reportInvalidEventSerial(l4, l3);
            return;
        }
        if (!this.dataIntegrityMonitor.isMatchingEvidenceRetentionAllowed()) {
            this.rejectedFillCount.incrementAndGet();
            this.dataIntegrityMonitor.recordSuppressedPendingEvidence(l2);
            return;
        }
        if (this.dataIntegrityMonitor.isRecoveryValidating() && !this.dataIntegrityMonitor.acceptsValidationSerial(l4)) {
            this.invalidEventSerialRejectedCount.incrementAndGet();
            this.rejectedFillCount.incrementAndGet();
            this.dataIntegrityMonitor.reportInvalidEventSerial(l4, l3);
            return;
        }
        Ae.Ab ab = this.orderTracker.findOrderSnapshot(string);
        if (ab == null) {
            this.rejectedFillCount.incrementAndGet();
            return;
        }
        try {
            l5 = Math.max(0L, Math.subtractExact(l3, ab.createNs()));
        }
        catch (ArithmeticException arithmeticException) {
            this.rejectedFillCount.incrementAndGet();
            this.publishPendingAgeInvariant(ab, string, l3, l4, settingsModel);
            return;
        }
        Aa aa = new Aa(string, bl, l, l2, ab.createNs(), l3, l4, this.tradeEventHandler.getContractGeneration(), l5, this.bboCache.capture(), ab.lastMutationRuntimeGeneration(), ab.historicalMode(), ab.identityVersion(), ab.nodeVersion());
        this.observedDecreaseCount.incrementAndGet();
        if (this.enqueueBounded(aa, settingsModel.maxPendingDecreaseEvents)) {
            this.frameDirty.set(true);
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private boolean enqueueBounded(Aa aa, int n) {
        int n2;
        int n3;
        int n4 = Math.max(1, n);
        if (!this.dataIntegrityMonitor.isMatchingEvidenceRetentionAllowed()) {
            this.dataIntegrityMonitor.recordSuppressedPendingEvidence(aa.quantity);
            return false;
        }
        Ab.R1cReservationIdentity ab = null;
        Object object = this.pendingLock;
        synchronized (object) {
            if (this.pendingDecreases.size() < n4) {
                this.pendingDecreases.addLast(aa);
                return true;
            }
        }
        Object object2 = this.pendingLock;
        synchronized (object2) {
            n3 = this.pendingDecreases.size();
        }
        ab = this.dataIntegrityMonitor.reserveExactIssueIdentity("PENDING_CAPACITY_EVIDENCE_LOSS", "PENDING", "CAPACITY_ADMISSION", aa.decreaseNs, aa.eventSerial, aa.orderId, aa.causalRuntimeGeneration, aa.contractGeneration, aa.causalHistoricalMode, n4, n3, 0);
        if (ab == null) {
            return false;
        }
        object2 = null;
        int n5 = 0;
        boolean bl = false;
        boolean bl2 = false;
        Object object3 = this.pendingLock;
        synchronized (object3) {
            n2 = this.pendingDecreases.size();
            if (n2 < n4) {
                this.pendingDecreases.addLast(aa);
                bl = true;
            } else {
                object2 = this.pendingDecreases.pollFirst();
                if (object2 == null) {
                    bl2 = true;
                } else {
                    this.pendingDecreases.addLast(aa);
                    n5 = this.pendingDecreases.size();
                }
            }
        }
        if (bl) {
            this.dataIntegrityMonitor.cancelIssueReservation(ab);
            return true;
        }
        if (bl2 || object2 == null) {
            this.dataIntegrityMonitor.cancelIssueReservation(ab);
            return false;
        }
        this.pendingOverflowDropCount.incrementAndGet();
        this.rejectedFillCount.incrementAndGet();
        this.dataIntegrityMonitor.recordPendingOverflowQuantity(((Aa)object2).isBuy, ((Aa)object2).quantity);
        this.dataIntegrityMonitor.finalizeIssueReservation(ab, 1L, false, "PENDING_CAPACITY_EVIDENCE_LOSS", "NEW_EPOCH_AFTER_ACCEPTED_RECOVERY", ((Aa)object2).decreaseNs, ((Aa)object2).eventSerial, ((Aa)object2).orderId, aa.decreaseNs, aa.causalRuntimeGeneration, aa.contractGeneration, 2, false, aa.causalHistoricalMode, n4, n2, n5, 0, 0, "5b699f31236129849dee354bc6d8ef57e6b97f09e24f85f065c3a76af7095f22", "R1C-EVIDENCE-20260721-5B699F31-C973816A", "PENDING_OVERFLOW");
        return true;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private Aa pollPending() {
        Object object = this.pendingLock;
        synchronized (object) {
            return this.pendingDecreases.pollFirst();
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private int pendingCountSnapshot() {
        Object object = this.pendingLock;
        synchronized (object) {
            return this.pendingDecreases.size();
        }
    }

    public A processFrameContribution(long l, SettingsModel settingsModel) {
        A a;
        if (l <= 0L || settingsModel == null) {
            return A.zero();
        }
        if (!this.dataIntegrityMonitor.isMatchingConsumptionAllowed()) {
            return A.zero();
        }
        if (l == this.lastFrameNs) {
            return this.lastFrameContribution;
        }
        if (this.lastFrameNs != Long.MIN_VALUE && l < this.lastFrameNs) {
            this.outOfOrderFrameRejectedCount.incrementAndGet();
            this.dataIntegrityMonitor.reportOutOfOrderFrame(l, this.lastFrameNs, l);
            return A.zero();
        }
        double d = 0.0;
        double d2 = 0.0;
        int n = this.pendingCountSnapshot();
        for (int i = 0; i < n; ++i) {
            Ae.Ab ab;
            long l2;
            double d3;
            if (!this.dataIntegrityMonitor.isMatchingConsumptionAllowed()) {
                return A.zero();
            }
            Aa aa = this.pollPending();
            if (aa == null) break;
            if (aa.contractGeneration != this.tradeEventHandler.getContractGeneration()) {
                this.rejectedFillCount.incrementAndGet();
                this.contractGenerationRejectedCount.incrementAndGet();
                this.dataIntegrityMonitor.reportContractGenerationMismatch(aa.contractGeneration, this.tradeEventHandler.getContractGeneration(), l);
                return A.zero();
            }
            if (!Ac.passesAgeFilter(aa, settingsModel)) {
                this.rejectedFillCount.incrementAndGet();
                this.ageRejectedCount.incrementAndGet();
                continue;
            }
            if (!Ac.passesCapturedDepthFilter(aa, settingsModel)) {
                this.rejectedFillCount.incrementAndGet();
                this.depthRejectedCount.incrementAndGet();
                continue;
            }
            Ae.Ab ab2 = this.orderTracker.findOrderSnapshot(aa.orderId);
            if (ab2 != null && (ab2.identityVersion() != aa.causalIdentityVersion || this.orderTracker.getRuntimeGeneration() != aa.causalRuntimeGeneration)) {
                this.rejectedFillCount.incrementAndGet();
                this.orderIdentityMismatchCount.incrementAndGet();
                this.dataIntegrityMonitor.reportOrderIdentityReuse("ORDER_IDENTITY_REUSED_BEFORE_CONFIRMATION", l);
                return A.zero();
            }
            long l3 = this.tradeEventHandler.consumeMatchingVolume(aa.priceTicks, aa.isBuy, aa.decreaseNs, aa.eventSerial, aa.contractGeneration, aa.quantity, settingsModel.fillConfirmationWindowNs, l);
            if (!this.dataIntegrityMonitor.isMatchingConsumptionAllowed()) {
                return A.zero();
            }
            if (l3 > 0L && Double.isFinite(d3 = Ac.calculateWeightedMagnitude(l3, aa.isBuy, aa.ageNs, settingsModel)) && d3 > 0.0) {
                if (aa.isBuy) {
                    d += d3;
                    this.totalPassiveBidVolume.addAndGet(l3);
                } else {
                    d2 += d3;
                    this.totalPassiveAskVolume.addAndGet(l3);
                }
                this.totalPassiveVolume.addAndGet(l3);
                this.totalPassiveCount.incrementAndGet();
                this.confirmedFillCount.incrementAndGet();
            }
            if ((l2 = aa.quantity - l3) > 0L) {
                if (Ac.confirmationExpired(aa.decreaseNs, l, settingsModel.fillConfirmationWindowNs)) {
                    this.rejectedFillCount.incrementAndGet();
                    this.confirmationExpiredCount.incrementAndGet();
                } else if (!this.enqueueBounded(aa.withQuantity(l2), settingsModel.maxPendingDecreaseEvents)) {
                    return A.zero();
                }
            }
            if (l3 <= 0L || (ab = this.orderTracker.findOrderSnapshot(aa.orderId)) == null || ab.identityVersion() != aa.causalIdentityVersion || this.orderTracker.getRuntimeGeneration() != aa.causalRuntimeGeneration) continue;
            boolean bl = l2 == 0L && ab.displayed() == 0L;
            Af.Ac ac = this.orderTracker.markFillConfirmedIndexed(aa.orderId, bl, aa.causalRuntimeGeneration, aa.causalHistoricalMode, aa.decreaseNs, aa.eventSerial, aa.causalIdentityVersion, aa.causalNodeVersion, settingsModel);
            if (ac.metadataSkippedVersionMismatch()) {
                this.dataIntegrityMonitor.recordDelayedFillMetadataSkippedVersionMismatch();
            }
            if (ac.staleIdentityOrGeneration()) {
                this.orderIdentityMismatchCount.incrementAndGet();
                this.dataIntegrityMonitor.reportOrderIdentityReuse("ORDER_IDENTITY_REUSED_BEFORE_CONFIRMATION", l);
            }
            if (!ac.hardFailure()) continue;
            this.publishFillTrackerFailure(ac.reason(), aa, l, settingsModel);
            return A.zero();
        }
        this.lastFrameContribution = a = new A(d, d2);
        this.lastFrameNs = l;
        this.frameDirty.set(this.pendingCountSnapshot() > 0);
        return a;
    }

    public double processFrame(long l, SettingsModel settingsModel) {
        return this.processFrameContribution((long)l, (SettingsModel)settingsModel).net;
    }

    private void publishFillTrackerFailure(String string, Aa aa, long l, SettingsModel settingsModel) {
        Ab.R1cReservationIdentity ab;
        String string2 = "MBO_NODE_VERSION_EXHAUSTED".equals(string) ? "MBO_NODE_VERSION_EXHAUSTED" : "MBO_MAP_INDEX_INVARIANT_MISMATCH";
        Ab.A a = Ab.r1cIssueContract(string2);
        int n = this.orderTracker.getOrderCount();
        int n2 = Math.max(0, n - settingsModel.maxMboOrders);
        Ab.R1cReservationIdentity ab2 = ab = "EPISODE_AND_LOSS".equals(a.reservationClass()) ? this.dataIntegrityMonitor.reserveExactIssueIdentity(string2, a.structure(), a.event(), l, aa.eventSerial, aa.orderId, aa.causalRuntimeGeneration, aa.contractGeneration, aa.causalHistoricalMode, settingsModel.maxMboOrders, n, n2) : this.dataIntegrityMonitor.reserveExactEpisodeIdentity(string2, a.structure(), a.event(), l, aa.eventSerial, aa.orderId, aa.causalRuntimeGeneration, aa.contractGeneration, aa.causalHistoricalMode, settingsModel.maxMboOrders, n, n2);
        if (ab == null) {
            return;
        }
        this.dataIntegrityMonitor.finalizeIssueReservation(ab, a.causeMask(), a.hard(), string2, a.epochBehavior(), aa.decreaseNs, aa.eventSerial, aa.orderId, l, aa.causalRuntimeGeneration, aa.contractGeneration, 1, false, aa.causalHistoricalMode, settingsModel.maxMboOrders, this.orderTracker.getOrderCount(), this.orderTracker.getOrderCount(), Math.max(0, this.orderTracker.getOrderCount() - settingsModel.maxMboOrders), Math.max(0, this.orderTracker.getOrderCount() - settingsModel.maxMboOrders), "5b699f31236129849dee354bc6d8ef57e6b97f09e24f85f065c3a76af7095f22", "R1C-EVIDENCE-20260721-5B699F31-C973816A", "DELAYED_FILL_METADATA");
    }

    private void publishPendingAgeInvariant(Ae.Ab ab, String string, long l, long l2, SettingsModel settingsModel) {
        Ab.A a = Ab.r1cIssueContract("MBO_STALE_AGE_TIME_INVARIANT");
        int n = this.orderTracker.getOrderCount();
        int n2 = Math.max(0, n - settingsModel.maxMboOrders);
        Ab.R1cReservationIdentity ab2 = this.dataIntegrityMonitor.reserveExactEpisodeIdentity(a.reason(), a.structure(), a.event(), l, l2, string, ab.lastMutationRuntimeGeneration(), this.tradeEventHandler.getContractGeneration(), ab.historicalMode(), settingsModel.maxMboOrders, n, n2);
        if (ab2 == null) {
            return;
        }
        this.dataIntegrityMonitor.finalizeIssueReservation(ab2, a.causeMask(), a.hard(), a.reason(), a.epochBehavior(), 0L, 0L, "NONE", l, ab.lastMutationRuntimeGeneration(), this.tradeEventHandler.getContractGeneration(), 1, false, ab.historicalMode(), settingsModel.maxMboOrders, n, n, n2, n2, "5b699f31236129849dee354bc6d8ef57e6b97f09e24f85f065c3a76af7095f22", "R1C-EVIDENCE-20260721-5B699F31-C973816A", "PENDING_DECREASE_AGE_INVARIANT");
    }

    private static boolean confirmationExpired(long l, long l2, long l3) {
        long l4 = l2 - l;
        return l4 >= 0L && l4 > Math.max(1L, l3);
    }

    private static boolean passesAgeFilter(Aa aa, SettingsModel settingsModel) {
        double d = (double)aa.ageNs / 1.0E9;
        return Double.isFinite(d) && d >= settingsModel.min_age_sec && d <= settingsModel.max_age_sec;
    }

    private static boolean passesCapturedDepthFilter(Aa aa, SettingsModel settingsModel) {
        long l;
        boolean bl;
        p.A.QuoteSnapshot a = aa.quoteAtDecrease;
        if (a == null) {
            return false;
        }
        boolean bl2 = bl = aa.isBuy ? a.isBestBidUsable(aa.decreaseNs, settingsModel) : a.isBestAskUsable(aa.decreaseNs, settingsModel);
        if (!bl) {
            return false;
        }
        long l2 = l = aa.isBuy ? a.bestBidTicks : a.bestAskTicks;
        if (settingsModel.only_best_bid_ask) {
            return aa.priceTicks == l;
        }
        long l3 = aa.isBuy ? l - aa.priceTicks : aa.priceTicks - l;
        return l3 >= 0L && l3 <= (long)settingsModel.levels_depth;
    }

    private static double calculateWeightedMagnitude(long l, boolean bl, long l2, SettingsModel settingsModel) {
        double d = 1.0;
        if (settingsModel.age_weighting) {
            double d2 = (double)l2 / 1.0E9;
            d = Ai.calculateAgeWeight(d2, settingsModel.min_age_sec, settingsModel.max_age_sec);
        }
        return Math.abs(Ai.calculateDelta(l, d, bl));
    }

    public void resetLiveState() {
        this.clearMatchingStateForRecovery();
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public void clearMatchingStateForRecovery() {
        Object object = this.pendingLock;
        synchronized (object) {
            this.pendingDecreases.clear();
        }
        this.lastFrameNs = Long.MIN_VALUE;
        this.lastFrameContribution = A.zero();
        this.frameDirty.set(false);
    }

    public void clear() {
        this.resetLiveState();
        this.observedDecreaseCount.set(0L);
        this.totalPassiveVolume.set(0L);
        this.totalPassiveBidVolume.set(0L);
        this.totalPassiveAskVolume.set(0L);
        this.totalPassiveCount.set(0L);
        this.confirmedFillCount.set(0L);
        this.rejectedFillCount.set(0L);
        this.ageRejectedCount.set(0L);
        this.depthRejectedCount.set(0L);
        this.confirmationExpiredCount.set(0L);
        this.pendingOverflowDropCount.set(0L);
        this.orderIdentityMismatchCount.set(0L);
        this.contractGenerationRejectedCount.set(0L);
        this.invalidEventSerialRejectedCount.set(0L);
        this.outOfOrderFrameRejectedCount.set(0L);
    }

    public long getObservedDecreaseCount() {
        return this.observedDecreaseCount.get();
    }

    public long getTotalPassiveVolume() {
        return this.totalPassiveVolume.get();
    }

    public long getTotalPassiveBidVolume() {
        return this.totalPassiveBidVolume.get();
    }

    public long getTotalPassiveAskVolume() {
        return this.totalPassiveAskVolume.get();
    }

    public long getTotalPassiveCount() {
        return this.totalPassiveCount.get();
    }

    public long getConfirmedFillCount() {
        return this.confirmedFillCount.get();
    }

    public long getRejectedFillCount() {
        return this.rejectedFillCount.get();
    }

    public long getAgeRejectedCount() {
        return this.ageRejectedCount.get();
    }

    public long getDepthRejectedCount() {
        return this.depthRejectedCount.get();
    }

    public long getConfirmationExpiredCount() {
        return this.confirmationExpiredCount.get();
    }

    public long getPendingOverflowDropCount() {
        return this.pendingOverflowDropCount.get();
    }

    public long getOrderIdentityMismatchCount() {
        return this.orderIdentityMismatchCount.get();
    }

    public long getContractGenerationRejectedCount() {
        return this.contractGenerationRejectedCount.get();
    }

    public long getInvalidEventSerialRejectedCount() {
        return this.invalidEventSerialRejectedCount.get();
    }

    public long getOutOfOrderFrameRejectedCount() {
        return this.outOfOrderFrameRejectedCount.get();
    }

    public int getPendingDecreaseCount() {
        return this.pendingCountSnapshot();
    }

    public double getLastFrameDelta() {
        return this.lastFrameContribution.net;
    }

    public double getLastFramePassiveBid() {
        return this.lastFrameContribution.passiveBid;
    }

    public double getLastFramePassiveAsk() {
        return this.lastFrameContribution.passiveAsk;
    }

    public boolean isFrameDirty() {
        return this.frameDirty.get();
    }

    public static final class A {
        public final double passiveBid;
        public final double passiveAsk;
        public final double net;

        private A(double d, double d2) {
            this.passiveBid = A.finiteNonNegative(d);
            this.passiveAsk = A.finiteNonNegative(d2);
            this.net = this.passiveBid - this.passiveAsk;
        }

        public static A zero() {
            return new A(0.0, 0.0);
        }

        private static double finiteNonNegative(double d) {
            return Double.isFinite(d) && d > 0.0 ? d : 0.0;
        }
    }

    private static final class Aa {
        private final String orderId;
        private final boolean isBuy;
        private final long priceTicks;
        private final long quantity;
        private final long createNs;
        private final long decreaseNs;
        private final long eventSerial;
        private final long contractGeneration;
        private final long ageNs;
        private final p.A.QuoteSnapshot quoteAtDecrease;
        private final long causalRuntimeGeneration;
        private final boolean causalHistoricalMode;
        private final long causalIdentityVersion;
        private final long causalNodeVersion;

        private Aa(String string, boolean bl, long l, long l2, long l3, long l4, long l5, long l6, long l7, p.A.QuoteSnapshot a, long l8, boolean bl2, long l9, long l10) {
            this.orderId = string;
            this.isBuy = bl;
            this.priceTicks = l;
            this.quantity = l2;
            this.createNs = l3;
            this.decreaseNs = l4;
            this.eventSerial = l5;
            this.contractGeneration = l6;
            this.ageNs = l7;
            this.quoteAtDecrease = a;
            this.causalRuntimeGeneration = l8;
            this.causalHistoricalMode = bl2;
            this.causalIdentityVersion = l9;
            this.causalNodeVersion = l10;
        }

        private Aa withQuantity(long l) {
            return new Aa(this.orderId, this.isBuy, this.priceTicks, l, this.createNs, this.decreaseNs, this.eventSerial, this.contractGeneration, this.ageNs, this.quoteAtDecrease, this.causalRuntimeGeneration, this.causalHistoricalMode, this.causalIdentityVersion, this.causalNodeVersion);
        }
    }
}
