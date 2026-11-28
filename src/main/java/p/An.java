package p;

/*
 * Decompiled with CFR 0.152.
 */

import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import com.livecvd.settings.SettingsModel;
import p.Ab;
import p.Ac;
import p.Ae;
import p.Af;
import p.Ap;

public final class An {
    private static final String SOURCE_SHA = "5b699f31236129849dee354bc6d8ef57e6b97f09e24f85f065c3a76af7095f22";
    private static final String EXECUTION_ID = "R1C-EVIDENCE-20260721-5B699F31-C973816A";
    private static final Set<String> LOSS_ALLOCATING_HARD_REASONS = Set.of("MBO_CAPACITY_ADMISSION_REJECTED_NO_SAFE_VICTIM", "MBO_INSERTION_SEQUENCE_EXHAUSTED", "MBO_NODE_VERSION_EXHAUSTED");
    private final Af orderTracker;
    private final Ac fillAggregator;
    private final Ap eventSequencer;
    private final Ab dataIntegrityMonitor;
    private final AtomicLong sendCount = new AtomicLong();
    private final AtomicLong replaceCount = new AtomicLong();
    private final AtomicLong cancelCount = new AtomicLong();
    private final AtomicLong unknownReplaceCount = new AtomicLong();
    private final AtomicLong unknownCancelCount = new AtomicLong();
    private final AtomicLong outOfOrderCount = new AtomicLong();
    private final AtomicLong observedDecreaseCount = new AtomicLong();
    private final AtomicLong cancelStateRemovalCount = new AtomicLong();
    private final AtomicLong replaceUpCount = new AtomicLong();
    private final AtomicLong repriceCount = new AtomicLong();
    private final AtomicLong repriceWithDecreaseCount = new AtomicLong();
    private volatile long lastMboEventNs;
    private volatile long lastMboEventSerial;
    private volatile boolean mboSeenSinceSourceReset;

    public An(Af af, Ac ac, Ap ap) {
        this(af, ac, ap, new Ab());
    }

    public An(Af af, Ac ac, Ap ap, Ab ab) {
        if (af == null || ac == null || ap == null || ab == null) {
            throw new IllegalArgumentException("Dependencies must not be null");
        }
        this.orderTracker = af;
        this.fillAggregator = ac;
        this.eventSequencer = ap;
        this.dataIntegrityMonitor = ab;
    }

    public void onSend(String string, boolean bl, int n, int n2, long l, SettingsModel settingsModel) {
        if (string == null || string.isEmpty() || l <= 0L || n2 < 0 || settingsModel == null) {
            return;
        }
        boolean bl2 = this.eventSequencer.executeSerialMutation(() -> !this.dataIntegrityMonitor.blocksNormalMarketMutation(), l2 -> this.onSendAdmitted(string, bl, n, n2, l, settingsModel, l2));
        if (!bl2) {
            this.dataIntegrityMonitor.recordSuppressedMarketMutation();
        }
    }

    private void onSendAdmitted(String string, boolean bl, int n, int n2, long l, SettingsModel settingsModel, long l2) {
        this.markMboEvent(l, l2);
        this.sendCount.incrementAndGet();
        int n3 = this.orderTracker.getOrderCount();
        Af.A a = this.orderTracker.admitSend(string, bl, n, n2, l, l2, settingsModel);
        if (a.victim() != null && a.admittedSuccessfully()) {
            this.dataIntegrityMonitor.recordSafeMboRemoval();
        }
        if (a.boundedWorkExhausted()) {
            this.dataIntegrityMonitor.recordBoundedWorkExhausted();
        }
        if (a.requiresHardIssue()) {
            this.publishHardMboIssue(a.reason(), "SEND_ADMISSION", string, a.victim(), l, l2, a.workUnits(), a.boundedWorkExhausted(), n3, settingsModel);
            return;
        }
        if (a.status() == Af.Aa.REJECTED_IDENTITY_REUSE) {
            this.dataIntegrityMonitor.reportOrderIdentityReuse(a.reason(), l);
        }
    }

    public void onReplace(String string, int n, int n2, long l, SettingsModel settingsModel) {
        if (string == null || string.isEmpty() || l <= 0L || n2 < 0 || settingsModel == null) {
            return;
        }
        boolean bl = this.eventSequencer.executeSerialMutation(() -> !this.dataIntegrityMonitor.blocksNormalMarketMutation(), l2 -> this.onReplaceAdmitted(string, n, n2, l, settingsModel, l2));
        if (!bl) {
            this.dataIntegrityMonitor.recordSuppressedMarketMutation();
        }
    }

    private void onReplaceAdmitted(String string, int n, int n2, long l, SettingsModel settingsModel, long l2) {
        this.markMboEvent(l, l2);
        this.replaceCount.incrementAndGet();
        Ae.Ab ab = this.orderTracker.findOrderSnapshot(string);
        if (ab == null) {
            this.unknownReplaceCount.incrementAndGet();
            this.publishHardMboIssue("MBO_MAP_INDEX_INVARIANT_MISMATCH", "UNKNOWN_REPLACE", string, null, l, l2, 0, false, this.orderTracker.getOrderCount(), settingsModel);
            return;
        }
        if (l < ab.lastChangedAtNs()) {
            this.outOfOrderCount.incrementAndGet();
            Af.MutationResult af = this.orderTracker.markUnknownIndexed(string, l, l2, settingsModel);
            String string2 = af.hardFailure() ? af.reason() : "MBO_STALE_AGE_TIME_INVARIANT";
            this.publishHardMboIssue(string2, "OUT_OF_ORDER_REPLACE", string, ab, l, l2, 0, false, this.orderTracker.getOrderCount(), settingsModel);
            return;
        }
        p.Af.Ag ag = this.orderTracker.applyReplaceIndexed(string, n, n2, l, l2, settingsModel);
        if (!ag.found() || ag.hardFailure()) {
            if (!ag.found()) {
                this.unknownReplaceCount.incrementAndGet();
            }
            this.publishHardMboIssue(An.exactTrackerReason(ag.reason()), "REPLACE", string, ag.before(), l, l2, 0, false, this.orderTracker.getOrderCount(), settingsModel);
            return;
        }
        if (!ag.changed()) {
            return;
        }
        A a = An.classifyReplaceEvent(ag.delta(), n, ag.before().priceTicks());
        switch (a.ordinal()) {
            case 2: {
                this.repriceCount.incrementAndGet();
                this.repriceWithDecreaseCount.incrementAndGet();
                this.queueObservedDecrease(string, ag.before(), ag.delta(), l, l2, settingsModel);
                break;
            }
            case 1: {
                this.queueObservedDecrease(string, ag.before(), ag.delta(), l, l2, settingsModel);
                break;
            }
            case 4: {
                this.replaceUpCount.incrementAndGet();
                break;
            }
            case 5: {
                this.repriceCount.incrementAndGet();
                break;
            }
        }
    }

    public void onCancel(String string, long l, SettingsModel settingsModel) {
        if (string == null || string.isEmpty() || l <= 0L || settingsModel == null) {
            return;
        }
        boolean bl = this.eventSequencer.executeSerialMutation(() -> !this.dataIntegrityMonitor.blocksNormalMarketMutation(), l2 -> this.onCancelAdmitted(string, l, settingsModel, l2));
        if (!bl) {
            this.dataIntegrityMonitor.recordSuppressedMarketMutation();
        }
    }

    private void onCancelAdmitted(String string, long l, SettingsModel settingsModel, long l2) {
        this.markMboEvent(l, l2);
        this.cancelCount.incrementAndGet();
        Ae.Ab ab = this.orderTracker.findOrderSnapshot(string);
        if (ab == null) {
            this.unknownCancelCount.incrementAndGet();
            return;
        }
        if (l < ab.lastChangedAtNs()) {
            this.outOfOrderCount.incrementAndGet();
            Af.MutationResult af = this.orderTracker.markUnknownIndexed(string, l, l2, settingsModel);
            String string2 = af.hardFailure() ? af.reason() : "MBO_STALE_AGE_TIME_INVARIANT";
            this.publishHardMboIssue(string2, "OUT_OF_ORDER_CANCEL", string, ab, l, l2, 0, false, this.orderTracker.getOrderCount(), settingsModel);
            return;
        }
        p.Af.Ab ab2 = this.orderTracker.applyCancelIndexed(string, l, l2, settingsModel);
        if (ab2.removed()) {
            this.cancelStateRemovalCount.incrementAndGet();
            return;
        }
        this.unknownCancelCount.incrementAndGet();
        if (ab2.hardFailure()) {
            this.publishHardMboIssue(An.exactTrackerReason(ab2.reason()), "CANCEL", string, ab2.postCancelAudit(), l, l2, 0, false, this.orderTracker.getOrderCount(), settingsModel);
        }
    }

    private void publishHardMboIssue(String string, String string2, String string3, Ae.Ab ab, long l, long l2, int n, boolean bl, int n2, SettingsModel settingsModel) {
        Ab.R1cReservationIdentity ab2;
        String string4 = An.exactTrackerReason(string);
        Ab.A a = Ab.r1cIssueContract(string4);
        if (a == null) {
            throw new IllegalStateException("UNMAPPED_MBO_ISSUE:" + string4);
        }
        int n3 = Math.max(0, n2 - settingsModel.maxMboOrders);
        Ab.R1cReservationIdentity ab3 = ab2 = "EPISODE_AND_LOSS".equals(a.reservationClass()) ? this.dataIntegrityMonitor.reserveExactIssueIdentity(string4, a.structure(), a.event(), l, l2, string3, this.orderTracker.getRuntimeGeneration(), 0L, this.orderTracker.isHistoricalMode(), settingsModel.maxMboOrders, n2, n3) : this.dataIntegrityMonitor.reserveExactEpisodeIdentity(string4, a.structure(), a.event(), l, l2, string3, this.orderTracker.getRuntimeGeneration(), 0L, this.orderTracker.isHistoricalMode(), settingsModel.maxMboOrders, n2, n3);
        if (ab2 == null) {
            return;
        }
        this.dataIntegrityMonitor.finalizeIssueReservation(ab2, a.causeMask(), a.hard(), string4, a.epochBehavior(), ab == null ? 0L : ab.lastChangedAtNs(), ab == null ? 0L : ab.lastEventSerial(), ab == null ? "NONE" : ab.id(), l, this.orderTracker.getRuntimeGeneration(), 0L, n, bl, this.orderTracker.isHistoricalMode(), settingsModel.maxMboOrders, n2, this.orderTracker.getOrderCount(), Math.max(0, n2 - settingsModel.maxMboOrders), Math.max(0, this.orderTracker.getOrderCount() - settingsModel.maxMboOrders), SOURCE_SHA, EXECUTION_ID, "MBO_" + string2);
    }

    private static String exactTrackerReason(String string) {
        if ("MBO_CAPACITY_ADMISSION_REJECTED_NO_SAFE_VICTIM".equals(string) || "MBO_CAPACITY_DEBT_SETTING_REDUCTION".equals(string) || "MBO_CAPACITY_INVARIANT_BREACH".equals(string) || "MBO_MAP_INDEX_INVARIANT_MISMATCH".equals(string) || "MBO_INSERTION_SEQUENCE_EXHAUSTED".equals(string) || "MBO_NODE_VERSION_EXHAUSTED".equals(string) || "MBO_STALE_AGE_TIME_INVARIANT".equals(string) || "MBO_ADMISSION_TRANSACTION_ABORTED_PARITY_MISMATCH".equals(string) || "MBO_ACTIVE_AUTHORITATIVE_EVIDENCE_LOSS_DETECTED".equals(string)) {
            return string;
        }
        return "MBO_MAP_INDEX_INVARIANT_MISMATCH";
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private void queueObservedDecrease(String string, Ae.Ab ab, long l, long l2, long l3, SettingsModel settingsModel) {
        this.observedDecreaseCount.incrementAndGet();
        this.fillAggregator.enterSequencerMutationContext();
        try {
            this.fillAggregator.onObservedDecrease(string, ab.buy(), ab.priceTicks(), -l, l2, l3, settingsModel);
        }
        finally {
            this.fillAggregator.exitSequencerMutationContext();
        }
    }

    private static A classifyReplaceEvent(long l, long l2, long l3) {
        boolean bl;
        boolean bl2 = bl = l2 != l3;
        if (l < 0L) {
            return bl ? A.REPRICE_WITH_DECREASE : A.SIZE_DECREASE;
        }
        if (bl) {
            return A.REPRICE_ONLY;
        }
        if (l > 0L) {
            return A.REPLACE_UP;
        }
        return A.DUPLICATE;
    }

    private void markMboEvent(long l, long l2) {
        if (l <= 0L || l2 <= 0L) {
            return;
        }
        this.lastMboEventNs = l;
        this.lastMboEventSerial = l2;
        this.mboSeenSinceSourceReset = true;
    }

    public void resetSourceFreshnessForRealtime() {
        this.lastMboEventNs = 0L;
        this.lastMboEventSerial = 0L;
        this.mboSeenSinceSourceReset = false;
    }

    public boolean isMboFresh(long l, SettingsModel settingsModel) {
        long l2;
        if (settingsModel == null || !this.mboSeenSinceSourceReset || this.lastMboEventNs <= 0L || l <= 0L) {
            return false;
        }
        try {
            l2 = Math.subtractExact(l, this.lastMboEventNs);
        }
        catch (ArithmeticException arithmeticException) {
            return false;
        }
        return l2 >= 0L && l2 <= Math.max(1L, settingsModel.mboFreshWindowNs);
    }

    public long getSendCount() {
        return this.sendCount.get();
    }

    public long getReplaceCount() {
        return this.replaceCount.get();
    }

    public long getCancelCount() {
        return this.cancelCount.get();
    }

    public long getUnknownReplaceCount() {
        return this.unknownReplaceCount.get();
    }

    public long getUnknownCancelCount() {
        return this.unknownCancelCount.get();
    }

    public long getOutOfOrderCount() {
        return this.outOfOrderCount.get();
    }

    public long getObservedDecreaseCount() {
        return this.observedDecreaseCount.get();
    }

    public long getCancelStateRemovalCount() {
        return this.cancelStateRemovalCount.get();
    }

    public long getReplaceUpCount() {
        return this.replaceUpCount.get();
    }

    public long getRepriceCount() {
        return this.repriceCount.get();
    }

    public long getRepriceWithDecreaseCount() {
        return this.repriceWithDecreaseCount.get();
    }

    public long getLastMboEventNs() {
        return this.lastMboEventNs;
    }

    public long getLastMboEventSerial() {
        return this.lastMboEventSerial;
    }

    public boolean hasSeenMboSinceSourceReset() {
        return this.mboSeenSinceSourceReset;
    }

    public static enum A {
        NEW,
        SIZE_DECREASE,
        REPRICE_WITH_DECREASE,
        CANCEL,
        REPLACE_UP,
        REPRICE_ONLY,
        DUPLICATE,
        OUT_OF_ORDER,
        RESET;

    }
}

