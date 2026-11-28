package p;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.ReentrantLock;
import com.livecvd.settings.SettingsModel;


public final class Af {
    public static final int MAX_PRUNE_REMOVALS_PER_PASS = 1000;
    public static final int MAX_DEBT_REMOVALS_PER_PASS = 8;
    private final ReentrantLock ownerLock = new ReentrantLock();
    private final Map<String, p.Ae> orders = new LinkedHashMap<>();    private final p.Ad evictionIndex =
            new p.Ad();
    private long registryVersion;
    private long insertionSequence;
    private long runtimeGeneration = 1L;
    private boolean historicalMode = true;
    private final AtomicLong staleStatePruneCount = new AtomicLong();
    private final AtomicLong emergencyEvictionCount = new AtomicLong();
    private final AtomicLong activeEmergencyEvictionCount = new AtomicLong();
    private final AtomicLong unknownReplaceCount = new AtomicLong();
    private final AtomicLong unknownCancelCount = new AtomicLong();
    private final AtomicLong maintenancePassCount = new AtomicLong();
    private final AtomicLong maintenanceInspectedCount = new AtomicLong();
    private final AtomicLong maintenanceBudgetExhaustedCount = new AtomicLong();
    private final AtomicLong safeRemovalCount = new AtomicLong();
    private final AtomicLong admissionRollbackCount = new AtomicLong();
    private final AtomicLong mutationRollbackCount = new AtomicLong();
    private final AtomicLong dueBacklogRejectCount = new AtomicLong();
    private final AtomicLong delayedFillMetadataSkippedVersionMismatchCount = new AtomicLong();
    private volatile long lastMaintenanceInspected;
    private volatile long lastEvictionNs;

    public Af() {
    }

    public Af(p.Ab ab) {
        Objects.requireNonNull(ab, "dataIntegrityMonitor");
    }
    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public void updateLifecycleSnapshot(long l, boolean bl) {
        if (l <= 0L) {
            throw new IllegalArgumentException("nextRuntimeGeneration");
        }
        this.ownerLock.lock();
        try {
            this.runtimeGeneration = l;
            this.historicalMode = bl;
        }
        finally {
            this.ownerLock.unlock();
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public p.Ae.Ab findOrderSnapshot(String string) {
        if (string == null) {
            return null;
        }

        this.ownerLock.lock();
        try {
            p.Ae ae = this.orders.get(string);
            return ae == null ? null : this.snapshotOf(ae);
        } finally {
            this.ownerLock.unlock();
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public Map<String, p.Ae.Ab> snapshotAllOrdersForDiagnostics() {
        this.ownerLock.lock();
        try {
            LinkedHashMap<String, p.Ae.Ab> linkedHashMap = new LinkedHashMap<String, p.Ae.Ab>();
            for (Map.Entry<String, p.Ae> entry : this.orders.entrySet()) {
                linkedHashMap.put(entry.getKey(), this.snapshotOf(entry.getValue()));
            }
            Map map = Collections.unmodifiableMap(linkedHashMap);
            return map;
        }
        finally {
            this.ownerLock.unlock();
        }
    }

    public Map<String, p.Ae.Ab> snapshot() {
        return this.snapshotAllOrdersForDiagnostics();
    }

    public int getOrderCount() {
        this.ownerLock.lock();
        try {
            int n = this.orders.size();
            return n;
        }
        finally {
            this.ownerLock.unlock();
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public A admitSend(String string, boolean bl, long l, long l2, long l3, long l4, SettingsModel settingsModel) {
        if (string == null || string.isEmpty() || l3 <= 0L || l4 <= 0L || l2 < 0L || settingsModel == null) {
            return this.rejected(Aa.REJECTED_IDENTITY_REUSE, "INVALID_SEND_INPUT", 0, false, this.registryVersion);
        }
        this.ownerLock.lock();
        try {
            long l5 = this.registryVersion;
            p.Ae ae = this.orders.get(string);
            if (ae != null) {
                p.Ae.Ab ab = this.snapshotOf(ae);
                boolean bl2 = ab.buy() == bl && ab.priceTicks() == l && ab.displayed() == l2 && ab.lastChangedAtNs() == l3;
                A a = new A(Ah.REJECTED_NO_CHANGE, bl2 ? Aa.DUPLICATE_IDEMPOTENT : Aa.REJECTED_IDENTITY_REUSE, null, null, 0, 0, false, l5, this.registryVersion, bl2 ? "IDEMPOTENT_DUPLICATE" : "DUPLICATE_ACTIVE_ORDER_ID_SEND");
                return a;
            }
            if (this.orders.size() > settingsModel.maxMboOrders) {
                A a = this.rejectedLocked(Aa.REJECTED_CAPACITY, "MBO_CAPACITY_DEBT_SETTING_REDUCTION", 0, false, l5);
                return a;
            }
            if (this.insertionSequence == Long.MAX_VALUE) {
                A a = this.rejectedLocked(Aa.REJECTED_SEQUENCE_EXHAUSTED, "MBO_INSERTION_SEQUENCE_EXHAUSTED", 0, false, l5);
                return a;
            }
            int n = 0;
            String string2 = null;
            long l6 = -1L;
            p.Ad.VictimKey ad = null;
            if (this.orders.size() == settingsModel.maxMboOrders) {
                p.Ad.Ab ab;
                try {
                    ab = this.evictionIndex.promoteDue(l3, 64);
                }
                catch (RuntimeException runtimeException) {
                    A a = this.hardAdmissionFailure(l5, p.Af.exactInvariantReason(runtimeException));
                    this.ownerLock.unlock();
                    return a;
                }
                n = ab.promoted();
                if (ab.dueBacklogRemaining()) {
                    this.dueBacklogRejectCount.incrementAndGet();
                    this.maintenanceBudgetExhaustedCount.incrementAndGet();
                    A a = this.rejectedLocked(Aa.REJECTED_DUE_BACKLOG, "MBO_CAPACITY_ADMISSION_REJECTED_NO_SAFE_VICTIM", n, true, l5);
                    return a;
                }
                string2 = this.evictionIndex.peekVictimId();
                l6 = this.evictionIndex.peekVictimNodeVersion();
                ad = this.evictionIndex.peekVictimKey();
                if (string2 == null || ad == null || l6 <= 0L) {
                    A a = this.rejectedLocked(Aa.REJECTED_CAPACITY, "MBO_CAPACITY_ADMISSION_REJECTED_NO_SAFE_VICTIM", n, false, l5);
                    return a;
                }
                p.Ae ae2 = this.orders.get(string2);
                if (!this.matchesExactEligibleRoot(ae2, ad, l6, l3, settingsModel.staleOrderAgeNs)) {
                    A a = this.hardAdmissionFailure(l5, "MBO_MAP_INDEX_INVARIANT_MISMATCH");
                    return a;
                }
            }
            long l7 = this.insertionSequence + 1L;
            p.Ae ae3 = new p.Ae(string, bl, l, l2, l3, this.runtimeGeneration, l4, l7, this.historicalMode);
            LinkedHashMap<String, p.Ae> linkedHashMap = new LinkedHashMap<String, p.Ae>(this.orders);
            p.Ae.Ab ab = string2 == null ? null : this.snapshotOf(this.orders.get(string2));
            try {
                if (string2 != null) {
                    this.orders.remove(string2);
                    this.evictionIndex.remove(string2);
                }
                this.orders.put(string, ae3);
                this.evictionIndex.upsert(ae3, settingsModel.staleOrderAgeNs);
                this.insertionSequence = l7;
                this.synchronizeRegistryVersionLocked();
                this.verifyWholeParityLocked();
                p.Ae.Ab ab2 = this.snapshotOf(ae3);
                if (ab != null) {
                    this.safeRemovalCount.incrementAndGet();
                    this.staleStatePruneCount.incrementAndGet();
                    this.lastEvictionNs = l3;
                }
                A a = new A(Ah.COMMITTED, Aa.ADMITTED, ab2, ab, n, n + (ab == null ? 1 : 2), false, l5, this.registryVersion, "ADMITTED");
                return a;
            }
            catch (RuntimeException runtimeException) {
                block26: {
                    boolean bl3 = this.restoreMapAndIndexLocked(linkedHashMap, settingsModel.staleOrderAgeNs);
                    this.insertionSequence = l7 - 1L;
                    this.admissionRollbackCount.incrementAndGet();
                    if (bl3) break block26;
                    A a = new A(Ah.HARD_INVARIANT_FAILURE, Aa.ABORTED_RESTORED, null, ab, n, n, false, l5, this.registryVersion, "MBO_MAP_INDEX_INVARIANT_MISMATCH");
                    this.ownerLock.unlock();
                    return a;
                }
                A a = new A(Ah.ROLLED_BACK_FAILURE, Aa.ABORTED_RESTORED, null, ab, n, n, false, l5, this.registryVersion, "MBO_ADMISSION_TRANSACTION_ABORTED_PARITY_MISMATCH");
                this.ownerLock.unlock();
                return a;
            }
        }
        finally {
            this.ownerLock.unlock();
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public Ag applyReplaceIndexed(String string, long l, long l2, long l3, long l4, SettingsModel settingsModel) {
        if (string == null || string.isEmpty() || l2 < 0L || l3 <= 0L || l4 <= 0L || settingsModel == null) {
            return new Ag(Ah.REJECTED_NO_CHANGE, false, false, 0L, null, null, this.registryVersion, this.registryVersion, "INVALID_REPLACE_INPUT");
        }
        this.ownerLock.lock();
        try {
            long l5 = this.registryVersion;
            p.Ae ae = this.orders.get(string);
            if (ae == null) {
                this.unknownReplaceCount.incrementAndGet();
                Ag ag = new Ag(Ah.REJECTED_NO_CHANGE, false, false, 0L, null, null, l5, this.registryVersion, "UNKNOWN_REPLACE_ORDER_STATE");
                return ag;
            }
            p.Ae.Ab ab = this.snapshotOf(ae);
            p.Ae.A a = ae.captureMutableImage();
            try {
                long l6 = ae.replace(l, l2, l3, l4, this.runtimeGeneration, this.historicalMode);
                this.evictionIndex.upsert(ae, settingsModel.staleOrderAgeNs);
                this.synchronizeRegistryVersionLocked();
                this.verifyWholeParityLocked();
                p.Ae.Ab ab2 = this.snapshotOf(ae);
                Ag ag = new Ag(Ah.COMMITTED, true, ab2.nodeVersion() != ab.nodeVersion(), l6, ab, ab2, l5, this.registryVersion, "REPLACE_COMMITTED");
                return ag;
            }
            catch (RuntimeException runtimeException) {
                Ag ag = this.rollbackOrderMutationLocked(ae, a, settingsModel.staleOrderAgeNs, l5, ab, runtimeException, true);
                this.ownerLock.unlock();
                return ag;
            }
        }
        finally {
            this.ownerLock.unlock();
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public Ab applyCancelIndexed(String string, long l, long l2, SettingsModel settingsModel) {
        if (string == null || string.isEmpty() || l <= 0L || l2 <= 0L || settingsModel == null) {
            return new Ab(Ah.REJECTED_NO_CHANGE, false, false, null, this.registryVersion, this.registryVersion, "INVALID_CANCEL_INPUT");
        }
        this.ownerLock.lock();
        try {
            long l3 = this.registryVersion;
            p.Ae ae = this.orders.get(string);
            if (ae == null) {
                this.unknownCancelCount.incrementAndGet();
                Ab ab = new Ab(Ah.REJECTED_NO_CHANGE, false, false, null, l3, this.registryVersion, "UNKNOWN_CANCEL_ORDER_STATE");
                return ab;
            }
            LinkedHashMap<String, p.Ae> linkedHashMap = new LinkedHashMap<String, p.Ae>(this.orders);
            p.Ae.A a = ae.captureMutableImage();
            try {
                ae.cancel(l, l2, this.runtimeGeneration, this.historicalMode);
                p.Ae.Ab ab = this.snapshotOf(ae);
                this.orders.remove(string);
                this.evictionIndex.remove(string);
                this.synchronizeRegistryVersionLocked();
                this.verifyWholeParityLocked();
                Ab ab2 = new Ab(Ah.COMMITTED, true, true, ab, l3, this.registryVersion, "CANCEL_COMMITTED_REMOVED");
                return ab2;
            }
            catch (RuntimeException runtimeException) {
                ae.restoreMutableImage(a);
                boolean bl = this.restoreMapAndIndexLocked(linkedHashMap, settingsModel.staleOrderAgeNs);
                this.mutationRollbackCount.incrementAndGet();
                Ab ab = new Ab(bl ? Ah.ROLLED_BACK_FAILURE : Ah.HARD_INVARIANT_FAILURE, true, false, this.snapshotOf(ae), l3, this.registryVersion, bl ? exactRollbackReason(runtimeException) : "MBO_MAP_INDEX_INVARIANT_MISMATCH");
                this.ownerLock.unlock();
                return ab;
            }
        }
        finally {
            this.ownerLock.unlock();
        }
    }

    public MutationResult markActiveIndexed(String string, long l, long l2, SettingsModel settingsModel) {
        return this.mutate(string, l, l2, settingsModel, Ae.ACTIVE);
    }

    public MutationResult markUnknownIndexed(String string, long l, long l2, SettingsModel settingsModel) {
        return this.mutate(string, l, l2, settingsModel, Ae.UNKNOWN);
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public Ac markFillConfirmedIndexed(String string, boolean bl, long l, boolean bl2, long l2, long l3, long l4, long l5, SettingsModel settingsModel) {
        if (string == null || string.isEmpty() || l <= 0L || l2 <= 0L || l3 <= 0L || l4 <= 0L || l5 <= 0L || settingsModel == null) {
            return new Ac(Ah.REJECTED_NO_CHANGE, false, false, false, false, null, null, this.registryVersion, this.registryVersion, "INVALID_FILL_CONFIRMATION_INPUT");
        }
        this.ownerLock.lock();
        try {
            long l6 = this.registryVersion;
            p.Ae ae = this.orders.get(string);
            if (ae == null) {
                Ac ac = new Ac(Ah.REJECTED_NO_CHANGE, false, false, false, true, null, null, l6, this.registryVersion, "STALE_OR_REUSED_ORDER_IDENTITY");
                return ac;
            }
            p.Ae.Ab ab = this.snapshotOf(ae);
            if (ae.insertionSequence != l4 || ae.creationRuntimeGeneration != l) {
                Ac ac = new Ac(Ah.REJECTED_NO_CHANGE, true, false, false, true, ab, ab, l6, this.registryVersion, "STALE_OR_REUSED_ORDER_IDENTITY");
                return ac;
            }
            if (ae.nodeVersion != l5) {
                this.delayedFillMetadataSkippedVersionMismatchCount.incrementAndGet();
                Ac ac = new Ac(Ah.REJECTED_NO_CHANGE, true, false, true, false, ab, ab, l6, this.registryVersion, "DELAYED_FILL_METADATA_SKIPPED_VERSION_MISMATCH");
                return ac;
            }
            p.Ae.A a = ae.captureMutableImage();
            try {
                ae.markFillConfirmed(bl, l2, l3, l, bl2);
                this.evictionIndex.upsert(ae, settingsModel.staleOrderAgeNs);
                this.synchronizeRegistryVersionLocked();
                this.verifyWholeParityLocked();
                p.Ae.Ab ab2 = this.snapshotOf(ae);
                Ac ac = new Ac(Ah.COMMITTED, true, true, false, false, ab, ab2, l6, this.registryVersion, "FILL_CONFIRMATION_COMMITTED");
                return ac;
            }
            catch (RuntimeException runtimeException) {
                ae.restoreMutableImage(a);
                boolean bl3 = this.rebuildIndexLocked(settingsModel.staleOrderAgeNs);
                this.mutationRollbackCount.incrementAndGet();
                Ac ac = new Ac(bl3 ? Ah.ROLLED_BACK_FAILURE : Ah.HARD_INVARIANT_FAILURE, true, false, false, false, ab, this.snapshotOf(ae), l6, this.registryVersion, bl3 ? exactRollbackReason(runtimeException) : "MBO_MAP_INDEX_INVARIANT_MISMATCH");
                this.ownerLock.unlock();
                return ac;
            }
        }
        finally {
            this.ownerLock.unlock();
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public MutationResult removeForMaintenanceIndexed(p.Ad.VictimKey ad, long l, long l2, SettingsModel settingsModel) {
        if (ad == null || l <= 0L || l2 <= 0L || settingsModel == null) {
            return new MutationResult(Ah.REJECTED_NO_CHANGE, false, false, null, null, this.registryVersion, this.registryVersion, "INVALID_MAINTENANCE_REMOVAL_INPUT");
        }
        this.ownerLock.lock();
        try {
            MutationResult af = this.removeExactRootLocked(ad, l, l2, settingsModel, this.registryVersion);
            return af;
        }
        finally {
            this.ownerLock.unlock();
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public Ad maintainIndexed(long l, SettingsModel settingsModel) {
        if (l <= 0L || settingsModel == null) {
            return new Ad(Ah.REJECTED_NO_CHANGE, 0, 0, 0, 0, false, false, null, this.registryVersion, this.registryVersion, "INVALID_MAINTENANCE_INPUT");
        }
        this.ownerLock.lock();
        try {
            p.Ad.Ab ab;
            long l2 = this.registryVersion;
            int n = Math.max(0, this.orders.size() - settingsModel.maxMboOrders);
            int n2 = Math.max(1, settingsModel.orderMaintenanceInspectionBudget);
            try {
                ab = this.evictionIndex.promoteDue(l, n2);
            }
            catch (RuntimeException runtimeException) {
                Ad ad = new Ad(Ah.HARD_INVARIANT_FAILURE, 0, 0, n, n, false, false, null, l2, this.registryVersion, p.Af.exactInvariantReason(runtimeException));
                this.ownerLock.unlock();
                return ad;
            }
            this.maintenancePassCount.incrementAndGet();
            this.maintenanceInspectedCount.addAndGet(ab.promoted());
            this.lastMaintenanceInspected = ab.promoted();
            if (ab.dueBacklogRemaining()) {
                this.maintenanceBudgetExhaustedCount.incrementAndGet();
                Ad ad = new Ad(Ah.REJECTED_NO_CHANGE, ab.promoted(), 0, n, n, true, true, null, l2, this.registryVersion, "DUE_BACKLOG_UNPROVEN_NO_REMOVAL");
                return ad;
            }
            int n3 = n > 0 ? Math.min(8, n) : 1000;
            LinkedHashMap<String, p.Ae> linkedHashMap = new LinkedHashMap<String, p.Ae>(this.orders);
            p.Ae.Ab ab2 = null;
            try {
                int n4;
                for (n4 = 0; n4 < n3; ++n4) {
                    p.Ad.VictimKey ad = this.evictionIndex.peekVictimKey();
                    long l3 = this.evictionIndex.peekVictimNodeVersion();
                    if (ad == null || l3 <= 0L) break;
                    MutationResult af = this.removeExactRootLocked(ad, l3, l, settingsModel, this.registryVersion);
                    if (af.transactionStatus() != Ah.COMMITTED) {
                        throw new IllegalStateException(af.reason());
                    }
                    ab2 = af.before();
                }
                this.verifyWholeParityLocked();
                int n5 = Math.max(0, this.orders.size() - settingsModel.maxMboOrders);
                Ad ad = new Ad(Ah.COMMITTED, ab.promoted(), n4, n, n5, false, false, ab2, l2, this.registryVersion, n5 == 0 ? "MAINTENANCE_COMPLETE" : "CAPACITY_DEBT_REMAINS");
                return ad;
            }
            catch (RuntimeException runtimeException) {
                boolean bl = this.restoreMapAndIndexLocked(linkedHashMap, settingsModel.staleOrderAgeNs);
                this.mutationRollbackCount.incrementAndGet();
                Ad ad = new Ad(bl ? Ah.ROLLED_BACK_FAILURE : Ah.HARD_INVARIANT_FAILURE, ab.promoted(), 0, n, n, false, false, null, l2, this.registryVersion, bl ? exactRollbackReason(runtimeException) : "MBO_MAP_INDEX_INVARIANT_MISMATCH");
                this.ownerLock.unlock();
                return ad;
            }
        }
        finally {
            this.ownerLock.unlock();
        }
    }

    public void pruneStaleOrders(long l, SettingsModel settingsModel, boolean bl) {
        this.maintainIndexed(l, settingsModel);
    }

    public void pruneStaleOrders(long l, SettingsModel settingsModel) {
        this.maintainIndexed(l, settingsModel);
    }

    public void clearForAttachmentReset() {
        this.ownerLock.lock();
        try {
            this.orders.clear();
            this.evictionIndex.clear();
            this.registryVersion = this.evictionIndex.version();
            this.insertionSequence = 0L;
            this.historicalMode = true;
            this.runtimeGeneration = 1L;
        }
        finally {
            this.ownerLock.unlock();
        }
    }

    public void clear() {
        this.clearForAttachmentReset();
        this.staleStatePruneCount.set(0L);
        this.emergencyEvictionCount.set(0L);
        this.activeEmergencyEvictionCount.set(0L);
        this.unknownReplaceCount.set(0L);
        this.unknownCancelCount.set(0L);
        this.maintenancePassCount.set(0L);
        this.maintenanceInspectedCount.set(0L);
        this.maintenanceBudgetExhaustedCount.set(0L);
        this.safeRemovalCount.set(0L);
        this.admissionRollbackCount.set(0L);
        this.mutationRollbackCount.set(0L);
        this.dueBacklogRejectCount.set(0L);
        this.delayedFillMetadataSkippedVersionMismatchCount.set(0L);
        this.lastMaintenanceInspected = 0L;
        this.lastEvictionNs = 0L;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private MutationResult mutate(String string, long l, long l2, SettingsModel settingsModel, Ae ae) {
        if (string == null || string.isEmpty() || l <= 0L || l2 <= 0L || settingsModel == null) {
            return new MutationResult(Ah.REJECTED_NO_CHANGE, false, false, null, null, this.registryVersion, this.registryVersion, "INVALID_MUTATION_INPUT");
        }
        this.ownerLock.lock();
        try {
            long l3 = this.registryVersion;
            p.Ae ae2 = this.orders.get(string);
            if (ae2 == null) {
                MutationResult af = new MutationResult(Ah.REJECTED_NO_CHANGE, false, false, null, null, l3, this.registryVersion, "ORDER_NOT_FOUND");
                return af;
            }
            p.Ae.Ab ab = this.snapshotOf(ae2);
            p.Ae.A a = ae2.captureMutableImage();
            try {
                if (ae == Ae.ACTIVE) {
                    ae2.markActive(l, l2, this.runtimeGeneration, this.historicalMode);
                } else {
                    ae2.markUnknown(l, l2, this.runtimeGeneration, this.historicalMode);
                }
                this.evictionIndex.upsert(ae2, settingsModel.staleOrderAgeNs);
                this.synchronizeRegistryVersionLocked();
                this.verifyWholeParityLocked();
                p.Ae.Ab ab2 = this.snapshotOf(ae2);
                MutationResult af = new MutationResult(Ah.COMMITTED, true, ab2.nodeVersion() != ab.nodeVersion(), ab, ab2, l3, this.registryVersion, ae.name() + "_COMMITTED");
                return af;
            }
            catch (RuntimeException runtimeException) {
                ae2.restoreMutableImage(a);
                boolean bl = this.rebuildIndexLocked(settingsModel.staleOrderAgeNs);
                this.mutationRollbackCount.incrementAndGet();
                MutationResult af = new MutationResult(
                        bl ? Ah.ROLLED_BACK_FAILURE : Ah.HARD_INVARIANT_FAILURE,
                        true,
                        false,
                        ab,
                        this.snapshotOf(ae2),
                        l3,
                        this.registryVersion,
                        bl
                                ? exactRollbackReason(runtimeException)
                                : "MBO_MAP_INDEX_INVARIANT_MISMATCH"
                );
                this.ownerLock.unlock();
                return af;
            }
        }
        finally {
            this.ownerLock.unlock();
        }
    }

    private MutationResult removeExactRootLocked(p.Ad.VictimKey ad, long l, long l2, SettingsModel settingsModel, long l3) {
        p.Ad.VictimKey ad2 = this.evictionIndex.peekVictimKey();
        String string = this.evictionIndex.peekVictimId();
        long l4 = this.evictionIndex.peekVictimNodeVersion();
        if (ad2 == null || string == null || !ad2.equals(ad) || l4 != l) {
            return new MutationResult(Ah.REJECTED_NO_CHANGE, false, false, null, null, l3, this.registryVersion, "MBO_MAP_INDEX_INVARIANT_MISMATCH");
        }
        p.Ae ae = this.orders.get(string);
        if (!this.matchesExactEligibleRoot(ae, ad, l, l2, settingsModel.staleOrderAgeNs)) {
            return new MutationResult(Ah.HARD_INVARIANT_FAILURE, ae != null, false, ae == null ? null : this.snapshotOf(ae), ae == null ? null : this.snapshotOf(ae), l3, this.registryVersion, "MBO_MAP_INDEX_INVARIANT_MISMATCH");
        }
        p.Ae.Ab ab = this.snapshotOf(ae);
        try {
            this.orders.remove(string);
            this.evictionIndex.remove(string);
            this.synchronizeRegistryVersionLocked();
            this.verifyWholeParityLocked();
            this.safeRemovalCount.incrementAndGet();
            this.staleStatePruneCount.incrementAndGet();
            this.lastEvictionNs = l2;
            return new MutationResult(Ah.COMMITTED, true, true, ab, null, l3, this.registryVersion, "MBO_SAFE_ZERO_REMOVAL");
        }
        catch (RuntimeException runtimeException) {
            this.orders.put(string, ae);
            boolean bl = this.rebuildIndexLocked(settingsModel.staleOrderAgeNs);
            this.mutationRollbackCount.incrementAndGet();
            return new MutationResult(bl ? Ah.ROLLED_BACK_FAILURE : Ah.HARD_INVARIANT_FAILURE, true, false, ab, this.snapshotOf(ae), l3, this.registryVersion, bl ? p.Af.exactRollbackReason(runtimeException) : "MBO_MAP_INDEX_INVARIANT_MISMATCH");
        }
    }

    private Ag rollbackOrderMutationLocked(p.Ae ae, p.Ae.A a, long l, long l2, p.Ae.Ab ab, RuntimeException runtimeException, boolean bl) {
        ae.restoreMutableImage(a);
        boolean bl2 = this.rebuildIndexLocked(l);
        this.mutationRollbackCount.incrementAndGet();
        return new Ag(bl2 ? Ah.ROLLED_BACK_FAILURE : Ah.HARD_INVARIANT_FAILURE, bl, false, 0L, ab, this.snapshotOf(ae), l2, this.registryVersion, bl2 ? p.Af.exactRollbackReason(runtimeException) : "MBO_MAP_INDEX_INVARIANT_MISMATCH");
    }

    private boolean matchesExactEligibleRoot(
            p.Ae ae,
            p.Ad.VictimKey ad,
            long l,
            long l2,
            long l3
    ) {
        long l4;

        if (ae == null
                || ae.nodeVersion != l
                || ae.displayed != 0L
                || ae.victimRank() == 255
                || ad == null
                || !ae.id.equals(ad.canonicalOrderId())) {
            return false;
        }

        if (l2 < 0L || ae.lastChangedAtNs < 0L || l3 < 0L) {
            throw new IllegalStateException("MBO_STALE_AGE_TIME_INVARIANT");
        }

        try {
            l4 = Math.subtractExact(l2, ae.lastChangedAtNs);
        } catch (ArithmeticException arithmeticException) {
            throw new IllegalStateException(
                    "MBO_STALE_AGE_TIME_INVARIANT",
                    arithmeticException
            );
        }

        return l4 > l3
                && ad.equals(new p.Ad.VictimKey(
                ae.victimRank(),
                ae.lastMutationRuntimeGeneration,
                ae.lastChangedAtNs,
                ae.lastEventSerial,
                ae.insertionSequence,
                ae.id
        ));
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private A rejected(Aa aa, String string, int n, boolean bl, long l) {
        this.ownerLock.lock();
        try {
            A a = this.rejectedLocked(aa, string, n, bl, l);
            return a;
        }
        finally {
            this.ownerLock.unlock();
        }
    }

    private A rejectedLocked(Aa aa, String string, int n, boolean bl, long l) {
        return new A(Ah.REJECTED_NO_CHANGE, aa, null, null, n, n, bl, l, this.registryVersion, string);
    }

    private A hardAdmissionFailure(long l, String string) {
        return new A(Ah.HARD_INVARIANT_FAILURE, Aa.ABORTED_RESTORED, null, null, 0, 0, false, l, this.registryVersion, string);
    }

    private p.Ae.Ab snapshotOf(p.Ae ae) {
        return ae.snapshot(this.registryVersion, this.evictionIndex.version());
    }

    private boolean restoreMapAndIndexLocked(LinkedHashMap<String, p.Ae> linkedHashMap, long l) {
        try {
            this.orders.clear();
            this.orders.putAll(linkedHashMap);
            this.evictionIndex.rebuild(this.orders.values(), l);
            this.synchronizeRegistryVersionLocked();
            this.verifyWholeParityLocked();
            return true;
        }
        catch (RuntimeException runtimeException) {
            return false;
        }
    }

    private boolean rebuildIndexLocked(long l) {
        try {
            this.evictionIndex.rebuild(this.orders.values(), l);
            this.synchronizeRegistryVersionLocked();
            this.verifyWholeParityLocked();
            return true;
        }
        catch (RuntimeException runtimeException) {
            return false;
        }
    }

    private void verifyWholeParityLocked() {
        if (this.orders.size() != this.evictionIndex.indexedCount()) {
            throw new IllegalStateException("MBO_MAP_INDEX_INVARIANT_MISMATCH");
        }
        for (p.Ae ae : this.orders.values()) {
            if (this.evictionIndex.contains(ae.id, ae.nodeVersion)) continue;
            throw new IllegalStateException("MBO_MAP_INDEX_INVARIANT_MISMATCH");
        }
    }

    private void synchronizeRegistryVersionLocked() {
        long l = this.evictionIndex.version();
        if (l < this.registryVersion) {
            throw new IllegalStateException("MBO_MAP_INDEX_INVARIANT_MISMATCH");
        }
        this.registryVersion = l;
    }

    private static String exactInvariantReason(RuntimeException runtimeException) {
        String string = runtimeException.getMessage();
        if ("MBO_STALE_AGE_TIME_INVARIANT".equals(string) || "MBO_NODE_VERSION_EXHAUSTED".equals(string) || "MBO_MAP_INDEX_INVARIANT_MISMATCH".equals(string)) {
            return string;
        }
        return "MBO_MAP_INDEX_INVARIANT_MISMATCH";
    }

    private static String exactRollbackReason(RuntimeException runtimeException) {
        String string = p.Af.exactInvariantReason(runtimeException);
        return "MBO_NODE_VERSION_EXHAUSTED".equals(string) ? string : "MBO_MAP_INDEX_INVARIANT_MISMATCH";
    }

    public long getEvictionCount() {
        return this.staleStatePruneCount.get() + this.emergencyEvictionCount.get();
    }

    public long getEmergencyEvictionCount() {
        return this.emergencyEvictionCount.get();
    }

    public long getActiveEmergencyEvictionCount() {
        return this.activeEmergencyEvictionCount.get();
    }

    public long getStaleStatePruneCount() {
        return this.staleStatePruneCount.get();
    }

    public long getLastEvictionNs() {
        return this.lastEvictionNs;
    }

    public long getUnknownReplaceCount() {
        return this.unknownReplaceCount.get();
    }

    public long getUnknownCancelCount() {
        return this.unknownCancelCount.get();
    }

    public long getMaintenancePassCount() {
        return this.maintenancePassCount.get();
    }

    public long getMaintenanceInspectedCount() {
        return this.maintenanceInspectedCount.get();
    }

    public long getMaintenanceBudgetExhaustedCount() {
        return this.maintenanceBudgetExhaustedCount.get();
    }

    public long getLastMaintenanceInspected() {
        return this.lastMaintenanceInspected;
    }

    public long getSafeRemovalCount() {
        return this.safeRemovalCount.get();
    }

    public long getAdmissionRollbackCount() {
        return this.admissionRollbackCount.get();
    }

    public long getMutationRollbackCount() {
        return this.mutationRollbackCount.get();
    }

    public long getDueBacklogRejectCount() {
        return this.dueBacklogRejectCount.get();
    }

    public long getDelayedFillMetadataSkippedVersionMismatchCount() {
        return this.delayedFillMetadataSkippedVersionMismatchCount.get();
    }

    public long getRegistryVersion() {
        return this.registryVersion;
    }

    public long getIndexVersion() {
        return this.evictionIndex.version();
    }

    public long getRuntimeGeneration() {
        return this.runtimeGeneration;
    }

    public boolean isHistoricalMode() {
        return this.historicalMode;
    }

    public static enum Aa {
        ADMITTED,
        DUPLICATE_IDEMPOTENT,
        REJECTED_IDENTITY_REUSE,
        REJECTED_CAPACITY,
        REJECTED_DUE_BACKLOG,
        REJECTED_SEQUENCE_EXHAUSTED,
        ABORTED_RESTORED;

    }

    public record A(
            Ah transactionStatus,
            Aa status,
            p.Ae.Ab admitted,
            p.Ae.Ab victim,
            int promotions,
            int workUnits,
            boolean boundedWorkExhausted,
            long beforeRegistryVersion,
            long afterRegistryVersion,
            String reason
    ) {
        public A {
            Objects.requireNonNull(transactionStatus, "transactionStatus");
            Objects.requireNonNull(status, "status");
            Objects.requireNonNull(reason, "reason");
        }

        public boolean admittedSuccessfully() {
            return transactionStatus == Ah.COMMITTED
                    && status == Aa.ADMITTED;
        }

        public boolean requiresHardIssue() {
            return transactionStatus == Ah.ROLLED_BACK_FAILURE
                    || transactionStatus == Ah.HARD_INVARIANT_FAILURE
                    || status == Aa.REJECTED_CAPACITY
                    || status == Aa.REJECTED_DUE_BACKLOG
                    || status == Aa.REJECTED_SEQUENCE_EXHAUSTED
                    || status == Aa.ABORTED_RESTORED;
        }
    }

    public static enum Ah {
        COMMITTED,
        REJECTED_NO_CHANGE,
        ROLLED_BACK_FAILURE,
        HARD_INVARIANT_FAILURE;

    }

    public record Ag(
            Ah transactionStatus,
            boolean found,
            boolean changed,
            long delta,
            p.Ae.Ab before,
            p.Ae.Ab after,
            long beforeRegistryVersion,
            long afterRegistryVersion,
            String reason
    ) {
        public Ag {
            Objects.requireNonNull(transactionStatus, "transactionStatus");
            Objects.requireNonNull(reason, "reason");
        }

        public boolean hardFailure() {
            return transactionStatus == Ah.ROLLED_BACK_FAILURE
                    || transactionStatus == Ah.HARD_INVARIANT_FAILURE;
        }
    }

    public record Ab(
            Ah transactionStatus,
            boolean found,
            boolean removed,
            p.Ae.Ab postCancelAudit,
            long beforeRegistryVersion,
            long afterRegistryVersion,
            String reason
    ) {
        public Ab {
            Objects.requireNonNull(transactionStatus, "transactionStatus");
            Objects.requireNonNull(reason, "reason");
        }

        public boolean hardFailure() {
            return transactionStatus == Ah.ROLLED_BACK_FAILURE
                    || transactionStatus == Ah.HARD_INVARIANT_FAILURE;
        }
    }

    private static enum Ae {
        ACTIVE,
        UNKNOWN;

    }


    public record MutationResult(
            Ah transactionStatus,
            boolean found,
            boolean changed,
            p.Ae.Ab before,
            p.Ae.Ab after,
            long beforeRegistryVersion,
            long afterRegistryVersion,
            String reason
    ) {
        public MutationResult {
            Objects.requireNonNull(transactionStatus, "transactionStatus");
            Objects.requireNonNull(reason, "reason");
        }

        public boolean hardFailure() {
            return transactionStatus == Ah.ROLLED_BACK_FAILURE
                    || transactionStatus == Ah.HARD_INVARIANT_FAILURE;
        }
    }


    public record Ac(
            Ah transactionStatus,
            boolean found,
            boolean mutated,
            boolean metadataSkippedVersionMismatch,
            boolean staleIdentityOrGeneration,
            p.Ae.Ab before,
            p.Ae.Ab after,
            long beforeRegistryVersion,
            long afterRegistryVersion,
            String reason
    ) {
        public Ac {
            Objects.requireNonNull(transactionStatus, "transactionStatus");
            Objects.requireNonNull(reason, "reason");
        }

        public boolean hardFailure() {
            return transactionStatus == Ah.ROLLED_BACK_FAILURE
                    || transactionStatus == Ah.HARD_INVARIANT_FAILURE;
        }
    }

    public record Ad(
            Ah transactionStatus,
            int promoted,
            int removed,
            int debtAtPassStart,
            int debtAtPassEnd,
            boolean dueBacklogRemaining,
            boolean boundedWorkExhausted,
            p.Ae.Ab lastRemovedAudit,
            long beforeRegistryVersion,
            long afterRegistryVersion,
            String reason
    ) {
        public Ad {
            Objects.requireNonNull(transactionStatus, "transactionStatus");
            Objects.requireNonNull(reason, "reason");
        }

        public boolean hardFailure() {
            return transactionStatus == Ah.ROLLED_BACK_FAILURE
                    || transactionStatus == Ah.HARD_INVARIANT_FAILURE;
        }
    }
}
