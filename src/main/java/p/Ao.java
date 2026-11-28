package p;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import com.livecvd.settings.SettingsModel;

import velox.api.layer1.data.InstrumentInfo;
import velox.api.layer1.data.TradeInfo;

public final class Ao {
    private static final long UNKNOWN_PRICE_LEVEL = Long.MIN_VALUE;
    private static final int CALLBACK_EVICTION_SCAN_BUDGET = 64;
    private final p.A bboCache;
    private final Ap eventSequencer;
    private final p.Ab dataIntegrityMonitor;
    private final p.Aa confidence = new p.Aa();
    private final Object tradeLock = new Object();
    private final Map<Long, ArrayDeque<Ae>> tradesByPrice = new HashMap<Long, ArrayDeque<Ae>>();
    private final ArrayDeque<Ae> chronologicalTrades = new ArrayDeque();
    private int retainedTradeCount;
    private volatile long lastTradePriceLevel = Long.MIN_VALUE;
    private volatile long lastTradeSize;
    private volatile long lastTradeSeenNs;
    private volatile long lastTradeEventSerial;
    private final AtomicLong receivedTradeCount = new AtomicLong();
    private final AtomicLong retainedVerifiedTradeCount = new AtomicLong();
    private final AtomicLong unresolvedPriceDomainCount = new AtomicLong();
    private final AtomicLong invalidPriceLevelCount = new AtomicLong();
    private final AtomicLong missingAggressorSideCount = new AtomicLong();
    private final AtomicLong unresolvedAggressorCount = new AtomicLong();
    private final AtomicLong sideMismatchSkipCount = new AtomicLong();
    private final AtomicLong consumedTradeVolume = new AtomicLong();
    private final AtomicLong droppedTradeReferenceCount = new AtomicLong();
    private final AtomicLong contractContradictionCount = new AtomicLong();
    private final AtomicLong contractGenerationResetCount = new AtomicLong();
    private final AtomicLong invalidatedTradeReferenceCount = new AtomicLong();
    private final AtomicLong generationMismatchSkipCount = new AtomicLong();
    private final AtomicLong preDecreaseTradeSkipCount = new AtomicLong();
    private final AtomicLong futureTradeSkipCount = new AtomicLong();
    private final AtomicLong outOfOrderSerialSkipCount = new AtomicLong();
    private final AtomicLong sameTimestampPreSerialMatchCount = new AtomicLong();
    private final AtomicLong matchedTradeReferenceCount = new AtomicLong();
    private final AtomicLong unverifiedContractReferenceDropCount = new AtomicLong();
    private final AtomicLong cleanupPassCount = new AtomicLong();
    private final AtomicLong cleanupInspectedCount = new AtomicLong();
    private final AtomicLong cleanupRemovedCount = new AtomicLong();
    private final AtomicLong cleanupBudgetExhaustedCount = new AtomicLong();
    private final AtomicLong maxCleanupInspectedPerPass = new AtomicLong();
    private final AtomicLong callbackNewestDropFallbackCount = new AtomicLong();
    private volatile long lastCleanupInspected;
    private volatile long lastCleanupRemoved;
    private volatile long oldestRetainedAgeNs;

    public Ao(p.A a, Ap ap) {
        this(a, ap, new p.Ab());
    }

    public Ao(p.A a, Ap ap, p.Ab ab) {
        if (a == null || ap == null || ab == null) {
            throw new IllegalArgumentException("Dependencies must not be null");
        }
        this.bboCache = a;
        this.eventSequencer = ap;
        this.dataIntegrityMonitor = ab;
    }

    public void onTrade(double d, int n, TradeInfo tradeInfo, long l, InstrumentInfo instrumentInfo, SettingsModel settingsModel) {
        if (l <= 0L || n <= 0 || settingsModel == null) {
            return;
        }
        boolean bl = this.eventSequencer.executeSerialMutation(() -> !this.dataIntegrityMonitor.blocksNormalMarketMutation(), l2 -> this.onTradeAdmitted(d, n, tradeInfo, l, instrumentInfo, settingsModel, l2));
        if (!bl) {
            this.dataIntegrityMonitor.recordSuppressedMarketMutation();
            this.dataIntegrityMonitor.recordSuppressedTradeEvidence(n);
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private void onTradeAdmitted(double d, int n, TradeInfo tradeInfo, long l, InstrumentInfo instrumentInfo, SettingsModel settingsModel, long l2) {
        Ad ad;
        this.receivedTradeCount.incrementAndGet();
        p.Ab.R1cReservationIdentity ab = null;
        if (this.getRetainedTradeCount() >= Math.max(1, settingsModel.maxTradeReferences) && (ab = this.dataIntegrityMonitor.reserveExactIssueIdentity("TRADE_REFERENCE_CAPACITY_EVIDENCE_LOSS", "TRADE", "REFERENCE_ADMISSION", l, l2, "price=" + Double.toString(d), 0L, this.confidence.contractGeneration(), false, Math.max(1, settingsModel.maxTradeReferences), this.getRetainedTradeCount(), 0)) == null) {
            this.dataIntegrityMonitor.recordSuppressedTradeEvidence(n);
            return;
        }
        boolean bl = this.dataIntegrityMonitor.isMatchingEvidenceRetentionAllowed() && this.dataIntegrityMonitor.acceptsValidationSerial(l2);
        Object object = this.tradeLock;
        synchronized (object) {
            ad = this.onTradeLocked(d, n, tradeInfo, l, instrumentInfo, settingsModel, l2, bl);
        }
        if (ad.contradictionReason() != null) {
            if (ab != null) {
                this.dataIntegrityMonitor.cancelIssueReservation(ab);
            }
            if ("CONTRACT_GENERATION_EXHAUSTED".equals(ad.contradictionReason())) {
                this.dataIntegrityMonitor.reportIncompleteOrderBook("CONTRACT_GENERATION_EXHAUSTED", l);
            } else {
                this.dataIntegrityMonitor.reportContractContradiction(ad.contradictionReason(), l);
            }
            return;
        }
        object = ad.capacityOutcome();
        if (object == null) {
            if (ab != null) {
                this.dataIntegrityMonitor.cancelIssueReservation(ab);
            }
            if (ad.suppressedEvidence()) {
                this.dataIntegrityMonitor.recordSuppressedTradeEvidence(n);
            }
            return;
        }
        if (((Aa)object).safeCleanups() > 0) {
            this.dataIntegrityMonitor.recordSafeTradeCleanupCount(((Aa)object).safeCleanups());
        }
        if (((Aa)object).admitted()) {
            if (ab != null) {
                this.dataIntegrityMonitor.cancelIssueReservation(ab);
            }
            return;
        }
        if (ab == null) {
            ab = this.dataIntegrityMonitor.reserveExactIssueIdentity("TRADE_REFERENCE_CAPACITY_EVIDENCE_LOSS", "TRADE", "REFERENCE_ADMISSION", l, l2, "price=" + Double.toString(d), 0L, this.confidence.contractGeneration(), false, Math.max(1, settingsModel.maxTradeReferences), this.getRetainedTradeCount(), 0);
        }
        if (ab == null) {
            return;
        }
        Ae ae = ((Aa)object).lostReference();
        boolean bl2 = ((Aa)object).newestRejected();
        long l3 = ae == null ? (long)n : Math.max(1L, ae.remainingVolume);
        boolean bl3 = ae != null && ae.aggressorIsBuy;
        this.dataIntegrityMonitor.recordTradeOverflowVolume(bl3, l3);
        this.dataIntegrityMonitor.finalizeIssueReservation(ab, 2L, false, "TRADE_REFERENCE_CAPACITY_EVIDENCE_LOSS", "NEW_EPOCH_AFTER_ACCEPTED_RECOVERY", bl2 || ae == null ? 0L : ae.timestampNs, bl2 || ae == null ? 0L : ae.eventSerial, bl2 || ae == null ? "NONE" : Long.toString(ae.priceLevel), l, 0L, this.confidence.contractGeneration(), 64, bl2, false, settingsModel.maxTradeReferences, settingsModel.maxTradeReferences, this.getRetainedTradeCount(), 0, 0, "5b699f31236129849dee354bc6d8ef57e6b97f09e24f85f065c3a76af7095f22", "R1C-EVIDENCE-20260721-5B699F31-C973816A", "TRADE_REFERENCE_OVERFLOW");
    }

    private Ad onTradeLocked(double d, int n, TradeInfo tradeInfo, long l2, InstrumentInfo instrumentInfo, SettingsModel settingsModel, long l3, boolean bl) {
        p.Aa.Ab ab;
        long l4;
        p.Aa.Ag ag;
        p.A.QuoteSnapshot a = this.bboCache.capture();
        long l5 = this.confidence.contractGeneration();
        boolean bl2 = this.confidence.priceState() == p.Aa.Ac.VERIFIED;
        Double d2 = instrumentInfo == null ? null : Double.valueOf(instrumentInfo.pips);
        try {
            ag = this.confidence.observePrice(d, d2, a, l2, l5, settingsModel);
        }
        catch (IllegalStateException illegalStateException) {
            if ("CONTRACT_GENERATION_EXHAUSTED".equals(illegalStateException.getMessage())) {
                return new Ad("CONTRACT_GENERATION_EXHAUSTED", null, false);
            }
            throw illegalStateException;
        }
        if (ag.contradicted()) {
            this.contractContradictionCount.incrementAndGet();
            this.contractGenerationResetCount.incrementAndGet();
            this.clearReferencesLocked(true);
            return new Ad("PRICE_CONTRACT_VERIFIED_CONTRADICTION", null, false);
        }
        if (!ag.decisive()) {
            this.unresolvedPriceDomainCount.incrementAndGet();
            if (!Double.isFinite(d)) {
                this.invalidPriceLevelCount.incrementAndGet();
            }
            return new Ad(null, null, false);
        }
        this.lastTradePriceLevel = l4 = ag.normalizedLevel();
        this.lastTradeSize = n;
        this.lastTradeSeenNs = l2;
        this.lastTradeEventSerial = l3;
        if (ag.promoted() || !bl2) {
            this.unverifiedContractReferenceDropCount.incrementAndGet();
            return new Ad(null, null, false);
        }
        if (tradeInfo == null) {
            this.missingAggressorSideCount.incrementAndGet();
            return new Ad(null, null, false);
        }
        boolean bl3 = tradeInfo.isBidAggressor;
        try {
            ab = this.confidence.observeAggressor(bl3, l4, a, l2, this.confidence.contractGeneration(), settingsModel, true);
        }
        catch (IllegalStateException illegalStateException) {
            if ("CONTRACT_GENERATION_EXHAUSTED".equals(illegalStateException.getMessage())) {
                return new Ad("CONTRACT_GENERATION_EXHAUSTED", null, false);
            }
            throw illegalStateException;
        }
        if (ab.contradicted()) {
            this.contractContradictionCount.incrementAndGet();
            this.contractGenerationResetCount.incrementAndGet();
            this.clearReferencesLocked(true);
            return new Ad("AGGRESSOR_CONTRACT_VERIFIED_CONTRADICTION", null, false);
        }
        if (!ab.decisive() || ab.aggressorIsBuy() == null) {
            this.unresolvedAggressorCount.incrementAndGet();
            return new Ad(null, null, false);
        }
        if (ab.promoted()) {
            this.unverifiedContractReferenceDropCount.incrementAndGet();
            return new Ad(null, null, false);
        }
        if (!this.confidence.contractVerified() || !bl) {
            this.unverifiedContractReferenceDropCount.incrementAndGet();
            return new Ad(null, null, true);
        }
        Ae ae = new Ae(l4, l2, l3, this.confidence.contractGeneration(), n, ab.aggressorIsBuy());
        Aa aa = this.ensureCapacityForAdmissionLocked(ae, settingsModel.maxTradeReferences, settingsModel.fillConfirmationWindowNs, l2);
        if (aa.admitted() || aa.lostReference() != null && !aa.newestRejected()) {
            this.chronologicalTrades.addLast(ae);
            this.tradesByPrice.computeIfAbsent(l4, l -> new ArrayDeque()).addLast(ae);
            ++this.retainedTradeCount;
            this.retainedVerifiedTradeCount.incrementAndGet();
            if (!aa.admitted()) {
                aa = new Aa(false, aa.safeCleanups(), aa.lostReference(), false);
            }
        }
        return new Ad(null, aa, false);
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public long consumeMatchingVolume(long l, boolean bl, long l2, long l3, long l4, long l5, long l6, long l7) {
        long l8;
        boolean bl2;
        if (l == Long.MIN_VALUE || l2 <= 0L || l3 <= 0L || l4 <= 0L || l5 <= 0L || l6 <= 0L || l7 <= 0L) {
            return 0L;
        }
        boolean bl3 = bl2 = this.dataIntegrityMonitor.isMatchingConsumptionAllowed() && this.dataIntegrityMonitor.acceptsValidationSerial(l3);
        if (!bl2) {
            return 0L;
        }
        boolean bl4 = !bl;
        long l9 = 0L;
        long l10 = 0L;
        Object object = this.tradeLock;
        synchronized (object) {
            l8 = this.confidence.contractGeneration();
            if (!this.confidence.contractVerified() || l4 != l8) {
                this.generationMismatchSkipCount.incrementAndGet();
                l9 = l4;
            } else {
                ArrayDeque<Ae> arrayDeque = this.tradesByPrice.get(l);
                if (arrayDeque != null) {
                    Iterator<Ae> iterator = arrayDeque.iterator();
                    while (l10 < l5 && iterator.hasNext()) {
                        long l11;
                        Ae ae = iterator.next();
                        if (!ae.active || ae.remainingVolume == 0L) {
                            iterator.remove();
                            continue;
                        }
                        if (ae.remainingVolume < 0L) break;
                        if (ae.contractGeneration != l4) {
                            this.generationMismatchSkipCount.incrementAndGet();
                            l9 = ae.contractGeneration;
                            this.deactivateLocked(ae, true);
                            iterator.remove();
                            l10 = 0L;
                            break;
                        }
                        if (ae.timestampNs > l7) {
                            this.futureTradeSkipCount.incrementAndGet();
                            continue;
                        }
                        if (ae.timestampNs < l2) {
                            this.preDecreaseTradeSkipCount.incrementAndGet();
                            continue;
                        }
                        try {
                            l11 = Math.subtractExact(ae.timestampNs, l2);
                        }
                        catch (ArithmeticException arithmeticException) {
                            continue;
                        }
                        if (l11 < 0L || l11 > l6) continue;
                        if (ae.timestampNs > l2 && ae.eventSerial <= l3) {
                            this.outOfOrderSerialSkipCount.incrementAndGet();
                            continue;
                        }
                        if (ae.aggressorIsBuy != bl4) {
                            this.sideMismatchSkipCount.incrementAndGet();
                            continue;
                        }
                        long l12 = Math.min(l5 - l10, ae.remainingVolume);
                        if (l12 <= 0L) continue;
                        ae.remainingVolume -= l12;
                        l10 += l12;
                        if (ae.timestampNs == l2 && ae.eventSerial < l3) {
                            this.sameTimestampPreSerialMatchCount.incrementAndGet();
                        }
                        this.matchedTradeReferenceCount.incrementAndGet();
                        if (ae.remainingVolume != 0L) continue;
                        this.deactivateLocked(ae, false);
                        iterator.remove();
                    }
                    if (arrayDeque.isEmpty()) {
                        this.tradesByPrice.remove(l);
                    }
                }
                this.consumedTradeVolume.addAndGet(l10);
            }
        }
        if (l9 != 0L) {
            this.dataIntegrityMonitor.reportContractGenerationMismatch(l9, l8, l7);
            return 0L;
        }
        return l10;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public Ab pruneStaleTradesBounded(long l, long l2, int n) {
        Ab ab;
        Object object = this.tradeLock;
        synchronized (object) {
            ab = this.pruneStaleLocked(l, l2, n);
        }
        if (ab.removed > 0) {
            this.dataIntegrityMonitor.recordSafeTradeCleanupCount(ab.removed);
        }
        if (ab.budgetExhausted) {
            this.dataIntegrityMonitor.recordBoundedWorkExhausted();
        }
        return ab;
    }

    public void pruneStaleTrades(long l, long l2) {
        this.pruneStaleTradesBounded(l, l2, Integer.MAX_VALUE);
    }

    private Ab pruneStaleLocked(long l, long l2, int n) {
        boolean bl;
        int n2 = 0;
        int n3 = 0;
        int n4 = Math.max(0, n);
        long l3 = Ao.safeDoubleWindow(l2);
        while (n2 < n4 && !this.chronologicalTrades.isEmpty()) {
            Ae ae = this.chronologicalTrades.peekFirst();
            ++n2;
            if (ae == null) {
                this.chronologicalTrades.pollFirst();
                continue;
            }
            if (!this.isSafeCleanup(ae, l, l3, this.confidence.contractGeneration())) break;
            this.chronologicalTrades.pollFirst();
            if (!this.deactivateLocked(ae, true)) continue;
            ++n3;
        }
        boolean bl2 = bl = n2 >= n4 && this.hasSafeHead(l, l3);
        if (bl) {
            this.cleanupBudgetExhaustedCount.incrementAndGet();
        }
        long l4 = this.oldestAge(l);
        this.cleanupPassCount.incrementAndGet();
        this.cleanupInspectedCount.addAndGet(n2);
        this.cleanupRemovedCount.addAndGet(n3);
        Ao.updateMax(this.maxCleanupInspectedPerPass, n2);
        this.lastCleanupInspected = n2;
        this.lastCleanupRemoved = n3;
        this.oldestRetainedAgeNs = l4;
        return new Ab(n2, n3, bl, l4);
    }

    private Aa ensureCapacityForAdmissionLocked(Ae ae, int n, long l, long l2) {
        int n2 = Math.max(1, n);
        if (this.retainedTradeCount < n2) {
            return new Aa(true, 0, null, false);
        }
        long l3 = Ao.safeDoubleWindow(l);
        int n3 = 0;
        Ae ae2 = null;
        for (int i = 0; this.retainedTradeCount >= n2 && i < 64 && !this.chronologicalTrades.isEmpty(); ++i) {
            Ae ae3 = this.chronologicalTrades.peekFirst();
            if (this.isSafeCleanup(ae3, l2, l3, this.confidence.contractGeneration())) {
                this.chronologicalTrades.pollFirst();
                if (!this.deactivateLocked(ae3, true)) continue;
                ++n3;
                continue;
            }
            this.chronologicalTrades.pollFirst();
            if (!this.deactivateLocked(ae3, false)) break;
            ae2 = ae3;
            break;
        }
        if (this.retainedTradeCount < n2) {
            return new Aa(ae2 == null, n3, ae2, false);
        }
        this.callbackNewestDropFallbackCount.incrementAndGet();
        this.droppedTradeReferenceCount.incrementAndGet();
        return new Aa(false, n3, ae, true);
    }

    private boolean isSafeCleanup(Ae ae, long l, long l2, long l3) {
        if (ae == null || !ae.active || ae.remainingVolume == 0L || ae.contractGeneration != l3) {
            return ae == null || ae.remainingVolume >= 0L;
        }
        if (ae.remainingVolume < 0L) {
            return false;
        }
        long l4 = Ao.safeAge(l, ae.timestampNs);
        return l4 >= 0L && l4 > l2;
    }

    private boolean hasSafeHead(long l, long l2) {
        Ae ae = this.chronologicalTrades.peekFirst();
        return ae != null && this.isSafeCleanup(ae, l, l2, this.confidence.contractGeneration());
    }

    private boolean deactivateLocked(Ae ae, boolean bl) {
        if (ae == null || !ae.active) {
            return false;
        }
        ae.active = false;
        this.retainedTradeCount = Math.max(0, this.retainedTradeCount - 1);
        if (!bl) {
            this.droppedTradeReferenceCount.incrementAndGet();
        }
        return true;
    }

    private long oldestAge(long l) {
        Ae ae = this.chronologicalTrades.peekFirst();
        if (ae == null || !ae.active) {
            return 0L;
        }
        long l2 = Ao.safeAge(l, ae.timestampNs);
        return Math.max(0L, l2);
    }

    private static long safeDoubleWindow(long l) {
        if (l <= 0L) {
            return 0L;
        }
        return l > 0x3FFFFFFFFFFFFFFFL ? Long.MAX_VALUE : l * 2L;
    }

    private static long safeAge(long l, long l2) {
        try {
            return Math.subtractExact(l, l2);
        }
        catch (ArithmeticException arithmeticException) {
            return -1L;
        }
    }

    private static void updateMax(AtomicLong atomicLong, long l) {
        long l2;
        do {
            if (l > (l2 = atomicLong.get())) continue;
            return;
        } while (!atomicLong.compareAndSet(l2, l));
    }

    private void clearReferencesLocked(boolean bl) {
        if (bl) {
            this.invalidatedTradeReferenceCount.addAndGet(this.retainedTradeCount);
        }
        this.tradesByPrice.clear();
        this.chronologicalTrades.clear();
        this.retainedTradeCount = 0;
    }

    public boolean hasFreshTradeReference(long l, SettingsModel settingsModel) {
        if (settingsModel == null || this.lastTradePriceLevel == Long.MIN_VALUE || this.lastTradeSeenNs <= 0L || l <= 0L) {
            return false;
        }
        long l2 = Ao.safeAge(l, this.lastTradeSeenNs);
        return l2 >= 0L && l2 <= Math.max(1L, settingsModel.fillConfirmationWindowNs);
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public boolean isContractVerified() {
        Object object = this.tradeLock;
        synchronized (object) {
            return this.confidence.contractVerified();
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public boolean matchingEvidenceUsable(long l) {
        boolean bl = this.dataIntegrityMonitor.isMatchingEvidenceRetentionAllowed() && this.dataIntegrityMonitor.acceptsValidationSerial(l);
        Object object = this.tradeLock;
        synchronized (object) {
            return this.confidence.contractVerified() && bl;
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public boolean publicOutputUsable() {
        boolean bl = this.dataIntegrityMonitor.isOutputUsable();
        Object object = this.tradeLock;
        synchronized (object) {
            return this.confidence.contractVerified() && bl;
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public String getContractStatus() {
        Object object = this.tradeLock;
        synchronized (object) {
            return "generation=" + this.confidence.contractGeneration() + ",priceState=" + String.valueOf((Object)this.confidence.priceState()) + ",priceDomain=" + String.valueOf((Object)this.confidence.priceCandidate()) + ",priceSupport=" + this.confidence.priceSupport() + ",aggressorState=" + String.valueOf((Object)this.confidence.aggressorState()) + ",aggressor=" + String.valueOf((Object)this.confidence.aggressorCandidate()) + ",aggressorSupport=" + this.confidence.aggressorSupport();
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public Ac getPriceDomain() {
        Object object = this.tradeLock;
        synchronized (object) {
            p.Aa.Ae ae = this.confidence.priceCandidate();
            return ae == null ? Ac.UNRESOLVED : Ac.valueOf(ae.name());
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public A getAggressorConvention() {
        Object object = this.tradeLock;
        synchronized (object) {
            p.Aa.A a = this.confidence.aggressorCandidate();
            return a == null ? A.UNRESOLVED : A.valueOf(a.name());
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public long getContractGeneration() {
        Object object = this.tradeLock;
        synchronized (object) {
            return this.confidence.contractGeneration();
        }
    }

    public long getLastTradeTicks() {
        return this.lastTradePriceLevel;
    }

    public long getLastTradeSize() {
        return this.lastTradeSize;
    }

    public long getLastTradeSeenNs() {
        return this.lastTradeSeenNs;
    }

    public long getLastTradeEventSerial() {
        return this.lastTradeEventSerial;
    }

    public long getReceivedTradeCount() {
        return this.receivedTradeCount.get();
    }

    public long getRetainedVerifiedTradeCount() {
        return this.retainedVerifiedTradeCount.get();
    }

    public long getInvalidPriceConversionCount() {
        return this.invalidPriceLevelCount.get();
    }

    public long getUnresolvedPriceDomainCount() {
        return this.unresolvedPriceDomainCount.get();
    }

    public long getMissingAggressorSideCount() {
        return this.missingAggressorSideCount.get();
    }

    public long getUnresolvedAggressorCount() {
        return this.unresolvedAggressorCount.get();
    }

    public long getSideMismatchSkipCount() {
        return this.sideMismatchSkipCount.get();
    }

    public long getConsumedTradeVolume() {
        return this.consumedTradeVolume.get();
    }

    public long getDroppedTradeReferenceCount() {
        return this.droppedTradeReferenceCount.get();
    }

    public long getContractContradictionCount() {
        return this.contractContradictionCount.get();
    }

    public long getContractGenerationResetCount() {
        return this.contractGenerationResetCount.get();
    }

    public long getInvalidatedTradeReferenceCount() {
        return this.invalidatedTradeReferenceCount.get();
    }

    public long getGenerationMismatchSkipCount() {
        return this.generationMismatchSkipCount.get();
    }

    public long getPreDecreaseTradeSkipCount() {
        return this.preDecreaseTradeSkipCount.get();
    }

    public long getFutureTradeSkipCount() {
        return this.futureTradeSkipCount.get();
    }

    public long getOutOfOrderSerialSkipCount() {
        return this.outOfOrderSerialSkipCount.get();
    }

    public long getSameTimestampPreSerialMatchCount() {
        return this.sameTimestampPreSerialMatchCount.get();
    }

    public long getMatchedTradeReferenceCount() {
        return this.matchedTradeReferenceCount.get();
    }

    public long getUnverifiedContractReferenceDropCount() {
        return this.unverifiedContractReferenceDropCount.get();
    }

    public long getCleanupPassCount() {
        return this.cleanupPassCount.get();
    }

    public long getCleanupInspectedCount() {
        return this.cleanupInspectedCount.get();
    }

    public long getCleanupRemovedCount() {
        return this.cleanupRemovedCount.get();
    }

    public long getCleanupBudgetExhaustedCount() {
        return this.cleanupBudgetExhaustedCount.get();
    }

    public long getMaxCleanupInspectedPerPass() {
        return this.maxCleanupInspectedPerPass.get();
    }

    public long getCallbackNewestDropFallbackCount() {
        return this.callbackNewestDropFallbackCount.get();
    }

    public long getLastCleanupInspected() {
        return this.lastCleanupInspected;
    }

    public long getLastCleanupRemoved() {
        return this.lastCleanupRemoved;
    }

    public long getOldestRetainedAgeNs() {
        return this.oldestRetainedAgeNs;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public int getRetainedTradeCount() {
        Object object = this.tradeLock;
        synchronized (object) {
            return this.retainedTradeCount;
        }
    }

    public void clearRecentReferences() {
        this.clearMatchingStateForRecovery();
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public void clearMatchingStateForRecovery() {
        Object object = this.tradeLock;
        synchronized (object) {
            this.lastTradePriceLevel = Long.MIN_VALUE;
            this.lastTradeSize = 0L;
            this.lastTradeSeenNs = 0L;
            this.lastTradeEventSerial = 0L;
            this.clearReferencesLocked(false);
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public void clear() {
        IllegalStateException illegalStateException = null;
        Object object = this.tradeLock;
        synchronized (object) {
            try {
                this.confidence.clearInitial();
            }
            catch (IllegalStateException illegalStateException2) {
                illegalStateException = illegalStateException2;
            }
            if (illegalStateException == null) {
                this.clearReferencesLocked(false);
                this.lastTradePriceLevel = Long.MIN_VALUE;
                this.lastTradeSize = 0L;
                this.lastTradeSeenNs = 0L;
                this.lastTradeEventSerial = 0L;
            }
        }
        if (illegalStateException != null) {
            this.dataIntegrityMonitor.reportIncompleteOrderBook("CONTRACT_GENERATION_EXHAUSTED", Math.max(0L, this.lastTradeSeenNs));
            throw illegalStateException;
        }
        this.receivedTradeCount.set(0L);
        this.retainedVerifiedTradeCount.set(0L);
        this.unresolvedPriceDomainCount.set(0L);
        this.invalidPriceLevelCount.set(0L);
        this.missingAggressorSideCount.set(0L);
        this.unresolvedAggressorCount.set(0L);
        this.sideMismatchSkipCount.set(0L);
        this.consumedTradeVolume.set(0L);
        this.droppedTradeReferenceCount.set(0L);
        this.contractContradictionCount.set(0L);
        this.contractGenerationResetCount.set(0L);
        this.invalidatedTradeReferenceCount.set(0L);
        this.generationMismatchSkipCount.set(0L);
        this.preDecreaseTradeSkipCount.set(0L);
        this.futureTradeSkipCount.set(0L);
        this.outOfOrderSerialSkipCount.set(0L);
        this.sameTimestampPreSerialMatchCount.set(0L);
        this.matchedTradeReferenceCount.set(0L);
        this.unverifiedContractReferenceDropCount.set(0L);
        this.cleanupPassCount.set(0L);
        this.cleanupInspectedCount.set(0L);
        this.cleanupRemovedCount.set(0L);
        this.cleanupBudgetExhaustedCount.set(0L);
        this.maxCleanupInspectedPerPass.set(0L);
        this.callbackNewestDropFallbackCount.set(0L);
        this.lastCleanupInspected = 0L;
        this.lastCleanupRemoved = 0L;
        this.oldestRetainedAgeNs = 0L;
    }

    private record Ad(String contradictionReason, p.Ao.Aa capacityOutcome, boolean suppressedEvidence) {
    }

    private record Aa(boolean admitted, int safeCleanups, Ae lostReference, boolean newestRejected) {
    }

    private static final class Ae {
        private final long priceLevel;
        private final long timestampNs;
        private final long eventSerial;
        private final long contractGeneration;
        private long remainingVolume;
        private final boolean aggressorIsBuy;
        private boolean active = true;

        private Ae(long l, long l2, long l3, long l4, long l5, boolean bl) {
            this.priceLevel = l;
            this.timestampNs = l2;
            this.eventSerial = l3;
            this.contractGeneration = l4;
            this.remainingVolume = l5;
            this.aggressorIsBuy = bl;
        }
    }

    public static final class Ab {
        public final int inspected;
        public final int removed;
        public final boolean budgetExhausted;
        public final long oldestRetainedAgeNs;

        private Ab(int n, int n2, boolean bl, long l) {
            this.inspected = n;
            this.removed = n2;
            this.budgetExhausted = bl;
            this.oldestRetainedAgeNs = l;
        }
    }

    public static enum Ac {
        UNRESOLVED,
        RAW_PRICE_LEVEL,
        REAL_PRICE_DIVIDED_BY_PIPS,
        EQUIVALENT;

    }

    public static enum A {
        UNRESOLVED,
        TRUE_MEANS_BUY,
        TRUE_MEANS_SELL;

    }
}


