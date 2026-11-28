package p;

/*
 * Decompiled with CFR 0.152.
 */

import java.util.NavigableMap;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.concurrent.atomic.AtomicLong;
import com.livecvd.settings.SettingsModel;

public final class A {
    private static final long UNKNOWN_BID_TICKS = Long.MIN_VALUE;
    private static final long UNKNOWN_ASK_TICKS = Long.MAX_VALUE;
    public static final int NONE_INITIAL = 0;
    public static final int NONE_NO_USABLE_SOURCE = 1;
    public static final int DIRECT_INITIAL = 2;
    public static final int DEPTH_INITIAL = 3;
    public static final int DIRECT_PREFERRED_BOTH_VALID = 4;
    public static final int DIRECT_RETAINED = 5;
    public static final int DIRECT_TO_DEPTH_DIRECT_STALE = 6;
    public static final int DIRECT_TO_DEPTH_DIRECT_INCOMPLETE = 7;
    public static final int DIRECT_TO_DEPTH_DIRECT_INCOHERENT = 8;
    public static final int DEPTH_RETAINED_HOLD_DOWN = 9;
    public static final int DEPTH_TO_DIRECT_HOLD_DOWN_COMPLETE = 10;
    public static final int DEPTH_TO_DIRECT_AVAILABILITY_OVERRIDE = 11;
    public static final int RESET_GENERATION = 12;
    public static final int RESET_REALTIME_INVALIDATION = 13;
    private static final int DIRECT_ACCEPTED = 1;
    private static final int DEPTH_ACCEPTED = 2;
    private static final int FRESHNESS = 3;
    private static final int DIRECT_REJECTED = 4;
    private static final int DEPTH_REJECTED = 5;
    private final NavigableMap<Long, Long> bids = new ConcurrentSkipListMap<Long, Long>();
    private final NavigableMap<Long, Long> asks = new ConcurrentSkipListMap<Long, Long>();
    private volatile long generation = 1L;
    private boolean legacyDirectBboAuthoritative;
    private boolean legacyCallbacksUsed;
    private boolean r1aSelectionEnabled;
    private boolean selectedOnceInGeneration;
    private boolean fallbackActive;
    private int fallbackReason = 6;
    private long directRecoveryEligibleSinceNs;
    private long lastDepthBidCallbackNs;
    private long lastDepthAskCallbackNs;
    private long depthBidSeenNs;
    private long depthAskSeenNs;
    private volatile boolean lastDirectUsable;
    private volatile boolean lastDepthUsable;
    private QuoteSnapshot depthQuote = p.A.unknown(Aa.DEPTH_DERIVED, 1L, true, 0);
    private QuoteSnapshot directQuote = p.A.unknown(Aa.DIRECT_BBO, 1L, true, 0);
    private volatile QuoteSnapshot quote = p.A.unknown(Aa.NONE, 1L, false, 0);
    private final AtomicLong crossedQuoteRejectCount = new AtomicLong();
    private final AtomicLong outOfOrderQuoteRejectCount = new AtomicLong();
    private final AtomicLong directPublicationCount = new AtomicLong();
    private final AtomicLong depthPublicationCount = new AtomicLong();
    private final AtomicLong nonePublicationCount = new AtomicLong();
    private final AtomicLong directToDepthFailoverCount = new AtomicLong();
    private final AtomicLong depthToDirectRecoveryCount = new AtomicLong();
    private final AtomicLong depthToDirectAvailabilityOverrideCount = new AtomicLong();
    private final AtomicLong directRecoveryHoldDownStartCount = new AtomicLong();
    private final AtomicLong directRecoveryHoldDownSuppressedCount = new AtomicLong();
    private final AtomicLong crossedDirectRejectCount = new AtomicLong();
    private final AtomicLong crossedDepthRejectCount = new AtomicLong();
    private final AtomicLong outOfOrderDirectRejectCount = new AtomicLong();
    private final AtomicLong outOfOrderDepthRejectCount = new AtomicLong();
    private final AtomicLong incompleteDirectCandidateCount = new AtomicLong();
    private final AtomicLong incompleteDepthCandidateCount = new AtomicLong();
    private final AtomicLong realtimeInvalidationCount = new AtomicLong();
    private final AtomicLong generationResetCount = new AtomicLong();

    private static QuoteSnapshot unknown(Aa aa, long l, boolean bl, int n) {
        return new QuoteSnapshot(Long.MIN_VALUE, Long.MAX_VALUE, 0L, 0L, aa, l, bl, n);
    }

    public synchronized void onDepth(boolean bl, int n, int n2, long l) {
        this.legacyOnDepth(bl, n, n2, l);
    }

    public synchronized void onDepth(boolean bl, int n, int n2, long l, SettingsModel settingsModel) {
        long l2;
        NavigableMap<Long, Long> navigableMap;
        long l3;
        if (l <= 0L || settingsModel == null) {
            return;
        }
        this.r1aSelectionEnabled = true;
        long l4 = l3 = bl ? this.lastDepthBidCallbackNs : this.lastDepthAskCallbackNs;
        if (l3 > 0L && l < l3) {
            this.outOfOrderQuoteRejectCount.incrementAndGet();
            this.outOfOrderDepthRejectCount.incrementAndGet();
            return;
        }
        NavigableMap<Long, Long> navigableMap2 = navigableMap = bl ? this.bids : this.asks;
        if (n2 <= 0) {
            navigableMap.remove(Long.valueOf(n));
        } else {
            navigableMap.put(Long.valueOf(n), Long.valueOf(n2));
        }
        if (bl) {
            this.lastDepthBidCallbackNs = l;
            this.depthBidSeenNs = navigableMap.isEmpty() ? 0L : l;
        } else {
            this.lastDepthAskCallbackNs = l;
            this.depthAskSeenNs = navigableMap.isEmpty() ? 0L : l;
        }
        Long l5 = this.bids.isEmpty() ? null : (Long)this.bids.lastKey();
        Long l6 = this.asks.isEmpty() ? null : (Long)this.asks.firstKey();
        long l7 = l5 == null ? Long.MIN_VALUE : l5;
        long l8 = l2 = l6 == null ? Long.MAX_VALUE : l6;
        if (p.A.crossed(l7, l2)) {
            this.crossedQuoteRejectCount.incrementAndGet();
            this.crossedDepthRejectCount.incrementAndGet();
            return;
        }
        this.depthQuote = p.A.candidate(l7, l2, l5 == null ? 0L : this.depthBidSeenNs, l6 == null ? 0L : this.depthAskSeenNs, Aa.DEPTH_DERIVED, this.generation);
        if (!this.depthQuote.hasKnownBothSides()) {
            this.incompleteDepthCandidateCount.incrementAndGet();
        }
        this.select(l, settingsModel, 2);
    }

    public synchronized void onBbo(int n, int n2, int n3, int n4, long l) {
        this.legacyOnBbo(n, n2, n3, n4, l);
    }

    public synchronized void onBbo(int n, int n2, int n3, int n4, long l, SettingsModel settingsModel) {
        boolean bl;
        long l2;
        if (l <= 0L || settingsModel == null) {
            return;
        }
        this.r1aSelectionEnabled = true;
        long l3 = Math.max(this.directQuote.bestBidSeenNs, this.directQuote.bestAskSeenNs);
        if (l3 > 0L && l < l3) {
            this.outOfOrderQuoteRejectCount.incrementAndGet();
            this.outOfOrderDirectRejectCount.incrementAndGet();
            this.resetRecovery();
            return;
        }
        long l4 = n2 > 0 ? (long)n : Long.MIN_VALUE;
        long l5 = l2 = n4 > 0 ? (long)n3 : Long.MAX_VALUE;
        if (p.A.crossed(l4, l2)) {
            this.crossedQuoteRejectCount.incrementAndGet();
            this.crossedDirectRejectCount.incrementAndGet();
            this.resetRecovery();
            return;
        }
        boolean bl2 = bl = p.A.knownBid(l4) && p.A.knownAsk(l2);
        if (bl && this.fallbackActive && this.quote.source == Aa.DEPTH_DERIVED && this.directRecoveryEligibleSinceNs > 0L && !this.usable(this.directQuote, l, settingsModel)) {
            this.resetRecovery();
        }
        this.directQuote = p.A.candidate(l4, l2, p.A.knownBid(l4) ? l : 0L, p.A.knownAsk(l2) ? l : 0L, Aa.DIRECT_BBO, this.generation);
        if (!this.directQuote.hasKnownBothSides()) {
            this.incompleteDirectCandidateCount.incrementAndGet();
            this.resetRecovery();
        }
        this.select(l, settingsModel, 1);
    }

    private void legacyOnDepth(boolean bl, int n, int n2, long l) {
        NavigableMap<Long, Long> navigableMap;
        long l2;
        if (l <= 0L) {
            return;
        }
        this.legacyCallbacksUsed = true;
        long l3 = l2 = bl ? this.depthBidSeenNs : this.depthAskSeenNs;
        if (l2 > 0L && l < l2) {
            this.outOfOrderQuoteRejectCount.incrementAndGet();
            return;
        }
        NavigableMap<Long, Long> navigableMap2 = navigableMap = bl ? this.bids : this.asks;
        if (n2 <= 0) {
            navigableMap.remove(Long.valueOf(n));
        } else {
            navigableMap.put(Long.valueOf(n), Long.valueOf(n2));
        }
        if (bl) {
            this.depthBidSeenNs = navigableMap.isEmpty() ? 0L : l;
        } else {
            this.depthAskSeenNs = navigableMap.isEmpty() ? 0L : l;
        }
        Long l4 = this.bids.isEmpty() ? null : (Long)this.bids.lastKey();
        Long l5 = this.asks.isEmpty() ? null : (Long)this.asks.firstKey();
        this.depthQuote = this.legacyCandidate(l4 == null ? Long.MIN_VALUE : l4, l5 == null ? Long.MAX_VALUE : l5, l4 == null ? 0L : this.depthBidSeenNs, l5 == null ? 0L : this.depthAskSeenNs, Aa.DEPTH_DERIVED);
        if (!this.legacyDirectBboAuthoritative) {
            this.quote = this.depthQuote.withReason(3);
        }
    }

    private void legacyOnBbo(int n, int n2, int n3, int n4, long l) {
        if (l <= 0L) {
            return;
        }
        this.legacyCallbacksUsed = true;
        long l2 = Math.max(this.directQuote.bestBidSeenNs, this.directQuote.bestAskSeenNs);
        if (l2 > 0L && l < l2) {
            this.outOfOrderQuoteRejectCount.incrementAndGet();
            return;
        }
        this.legacyDirectBboAuthoritative = true;
        long l3 = n2 > 0 ? (long)n : Long.MIN_VALUE;
        long l4 = n4 > 0 ? (long)n3 : Long.MAX_VALUE;
        this.directQuote = this.legacyCandidate(l3, l4, p.A.knownBid(l3) ? l : 0L, p.A.knownAsk(l4) ? l : 0L, Aa.DIRECT_BBO);
        this.quote = this.directQuote.withReason(2);
    }

    private QuoteSnapshot legacyCandidate(long l, long l2, long l3, long l4, Aa aa) {
        if (p.A.crossed(l, l2)) {
            this.crossedQuoteRejectCount.incrementAndGet();
            if (aa == Aa.DIRECT_BBO) {
                this.crossedDirectRejectCount.incrementAndGet();
            } else {
                this.crossedDepthRejectCount.incrementAndGet();
            }
            return p.A.unknown(aa, this.generation, false, 0);
        }
        return p.A.candidate(l, l2, l3, l4, aa, this.generation);
    }

    private void select(long l, SettingsModel settingsModel, int n) {
        boolean bl = this.usable(this.directQuote, l, settingsModel);
        boolean bl2 = this.usable(this.depthQuote, l, settingsModel);
        this.lastDirectUsable = bl;
        this.lastDepthUsable = bl2;
        if (!this.selectedOnceInGeneration) {
            if (bl) {
                this.selectedOnceInGeneration = true;
                this.publishCandidate(this.directQuote, bl2 ? 4 : 2);
            } else if (bl2) {
                this.selectedOnceInGeneration = true;
                this.publishCandidate(this.depthQuote, 3);
            } else {
                this.publishNone(0);
            }
            return;
        }
        if (this.quote.source == Aa.DIRECT_BBO) {
            this.selectDirect(l, settingsModel, bl, bl2);
        } else if (this.quote.source == Aa.DEPTH_DERIVED) {
            this.selectDepth(l, settingsModel, n, bl, bl2);
        } else {
            this.selectNone(l, settingsModel, n, bl, bl2);
        }
    }

    private void selectDirect(long l, SettingsModel settingsModel, boolean bl, boolean bl2) {
        if (bl) {
            this.fallbackActive = false;
            this.resetRecovery();
            this.publishCandidate(this.directQuote, p.A.sameCandidate(this.quote, this.directQuote) ? this.quote.selectionReason : 5);
            return;
        }
        this.fallbackActive = true;
        this.fallbackReason = p.A.directFailure(this.directQuote, l, settingsModel);
        this.resetRecovery();
        if (bl2) {
            this.publishCandidate(this.depthQuote, this.fallbackReason);
        } else {
            this.publishNone(1);
        }
    }

    private void selectDepth(long l, SettingsModel settingsModel, int n, boolean bl, boolean bl2) {
        if (!this.fallbackActive) {
            if (bl) {
                this.publishCandidate(this.directQuote, 4);
            } else if (bl2) {
                this.publishCandidate(this.depthQuote, this.quote.selectionReason);
            } else {
                this.publishNone(1);
            }
            return;
        }
        if (!bl2) {
            this.resetRecovery();
            if (bl) {
                this.publishCandidate(this.directQuote, 11);
            } else {
                this.publishNone(1);
            }
            return;
        }
        if (!bl) {
            this.resetRecovery();
            this.publishCandidate(this.depthQuote, p.A.sameCandidate(this.quote, this.depthQuote) ? this.quote.selectionReason : this.fallbackReason);
            return;
        }
        if (this.directRecoveryEligibleSinceNs == 0L && n == 1) {
            this.directRecoveryEligibleSinceNs = l;
            this.directRecoveryHoldDownStartCount.incrementAndGet();
        }
        long l2 = Math.max(1L, settingsModel.updatePeriodNs);
        if (this.directRecoveryEligibleSinceNs > 0L && l >= this.directRecoveryEligibleSinceNs && l - this.directRecoveryEligibleSinceNs >= l2) {
            this.resetRecovery();
            this.publishCandidate(this.directQuote, 10);
        } else {
            this.directRecoveryHoldDownSuppressedCount.incrementAndGet();
            this.publishCandidate(this.depthQuote, 9);
        }
    }

    private void selectNone(long l, SettingsModel settingsModel, int n, boolean bl, boolean bl2) {
        if (!this.fallbackActive) {
            if (bl) {
                this.publishCandidate(this.directQuote, bl2 ? 4 : 2);
            } else if (bl2) {
                this.publishCandidate(this.depthQuote, 3);
            } else {
                this.publishNone(1);
            }
            return;
        }
        if (!bl2) {
            if (bl) {
                this.resetRecovery();
                this.publishCandidate(this.directQuote, 11);
            } else {
                this.publishNone(1);
            }
            return;
        }
        this.selectDepth(l, settingsModel, n, bl, true);
    }

    private static int directFailure(QuoteSnapshot a, long l, SettingsModel settingsModel) {
        if (!a.coherent) {
            return 8;
        }
        if (!a.hasKnownBothSides()) {
            return 7;
        }
        return a.hasCompleteUsableQuote(l, settingsModel) ? 8 : 6;
    }

    private boolean usable(QuoteSnapshot a, long l, SettingsModel settingsModel) {
        return a != null && a.generation == this.generation && a.coherent && a.hasKnownBothSides() && a.bestBidTicks < a.bestAskTicks && a.hasCompleteUsableQuote(l, settingsModel);
    }

    private void publishCandidate(QuoteSnapshot a, int n) {
        this.publish(a.withReason(n));
    }

    private void publishNone(int n) {
        this.publish(p.A.unknown(Aa.NONE, this.generation, false, n));
    }

    private void publish(QuoteSnapshot a) {
        QuoteSnapshot a2 = this.quote;
        if (p.A.samePublication(a2, a)) {
            return;
        }
        this.quote = a;
        if (a.source == Aa.DIRECT_BBO) {
            this.directPublicationCount.incrementAndGet();
        } else if (a.source == Aa.DEPTH_DERIVED) {
            this.depthPublicationCount.incrementAndGet();
        } else {
            this.nonePublicationCount.incrementAndGet();
        }
        if (a2.source == Aa.DIRECT_BBO && a.source == Aa.DEPTH_DERIVED) {
            this.directToDepthFailoverCount.incrementAndGet();
        }
        if (a2.source == Aa.DEPTH_DERIVED && a.source == Aa.DIRECT_BBO && (a.selectionReason == 10 || a.selectionReason == 11)) {
            this.depthToDirectRecoveryCount.incrementAndGet();
            if (a.selectionReason == 11) {
                this.depthToDirectAvailabilityOverrideCount.incrementAndGet();
            }
            this.fallbackActive = false;
        }
    }

    private static QuoteSnapshot candidate(long l, long l2, long l3, long l4, Aa aa, long l5) {
        return new QuoteSnapshot(p.A.knownBid(l) ? l : Long.MIN_VALUE, p.A.knownAsk(l2) ? l2 : Long.MAX_VALUE, p.A.knownBid(l) ? l3 : 0L, p.A.knownAsk(l2) ? l4 : 0L, aa, l5, true, 0);
    }

    private static boolean crossed(long l, long l2) {
        return p.A.knownBid(l) && p.A.knownAsk(l2) && l >= l2;
    }

    private static boolean knownBid(long l) {
        return l != Long.MIN_VALUE && l != Long.MAX_VALUE;
    }

    private static boolean knownAsk(long l) {
        return p.A.knownBid(l);
    }

    private static boolean sameCandidate(QuoteSnapshot a, QuoteSnapshot a2) {
        return a.source == a2.source && a.generation == a2.generation && a.bestBidTicks == a2.bestBidTicks && a.bestAskTicks == a2.bestAskTicks && a.bestBidSeenNs == a2.bestBidSeenNs && a.bestAskSeenNs == a2.bestAskSeenNs && a.coherent == a2.coherent;
    }

    private static boolean samePublication(QuoteSnapshot a, QuoteSnapshot a2) {
        return p.A.sameCandidate(a, a2) && a.selectionReason == a2.selectionReason;
    }

    private void resetRecovery() {
        this.directRecoveryEligibleSinceNs = 0L;
    }

    public QuoteSnapshot capture() {
        return this.quote;
    }

    public boolean isBestBidUsable(long l, SettingsModel settingsModel) {
        return this.quote.isBestBidUsable(l, settingsModel);
    }

    public boolean isBestAskUsable(long l, SettingsModel settingsModel) {
        return this.quote.isBestAskUsable(l, settingsModel);
    }

    public long getBestBidTicks() {
        return this.quote.bestBidTicks;
    }

    public long getBestAskTicks() {
        return this.quote.bestAskTicks;
    }

    public long getGeneration() {
        return this.quote.generation;
    }

    public Aa getPublishedSource() {
        return this.quote.source;
    }

    public int getSelectionReason() {
        return this.quote.selectionReason;
    }

    public String getSelectionReasonName() {
        return p.A.selectionReasonName(this.quote.selectionReason);
    }

    public static String selectionReasonName(int n) {
        return switch (n) {
            case 0 -> "NONE_INITIAL";
            case 1 -> "NONE_NO_USABLE_SOURCE";
            case 2 -> "DIRECT_INITIAL";
            case 3 -> "DEPTH_INITIAL";
            case 4 -> "DIRECT_PREFERRED_BOTH_VALID";
            case 5 -> "DIRECT_RETAINED";
            case 6 -> "DIRECT_TO_DEPTH_DIRECT_STALE";
            case 7 -> "DIRECT_TO_DEPTH_DIRECT_INCOMPLETE";
            case 8 -> "DIRECT_TO_DEPTH_DIRECT_INCOHERENT";
            case 9 -> "DEPTH_RETAINED_HOLD_DOWN";
            case 10 -> "DEPTH_TO_DIRECT_HOLD_DOWN_COMPLETE";
            case 11 -> "DEPTH_TO_DIRECT_AVAILABILITY_OVERRIDE";
            case 12 -> "RESET_GENERATION";
            case 13 -> "RESET_REALTIME_INVALIDATION";
            default -> "UNKNOWN_SELECTION_REASON_" + n;
        };
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public boolean isDirectBboAuthoritative() {
        synchronized (this) {
            return this.r1aSelectionEnabled
                    ? this.quote.source == Aa.DIRECT_BBO
                    : this.legacyDirectBboAuthoritative;
        }
    }

    public boolean isDirectCandidateUsable() {
        return this.lastDirectUsable;
    }

    public boolean isDepthCandidateUsable() {
        return this.lastDepthUsable;
    }

    public synchronized long getDirectRecoveryEligibleSinceNs() {
        return this.directRecoveryEligibleSinceNs;
    }

    public long getCrossedQuoteRejectCount() {
        return this.crossedQuoteRejectCount.get();
    }

    public long getOutOfOrderQuoteRejectCount() {
        return this.outOfOrderQuoteRejectCount.get();
    }

    public long getDirectPublicationCount() {
        return this.directPublicationCount.get();
    }

    public long getDepthPublicationCount() {
        return this.depthPublicationCount.get();
    }

    public long getNonePublicationCount() {
        return this.nonePublicationCount.get();
    }

    public long getDirectToDepthFailoverCount() {
        return this.directToDepthFailoverCount.get();
    }

    public long getDepthToDirectRecoveryCount() {
        return this.depthToDirectRecoveryCount.get();
    }

    public long getDepthToDirectAvailabilityOverrideCount() {
        return this.depthToDirectAvailabilityOverrideCount.get();
    }

    public long getDirectRecoveryHoldDownStartCount() {
        return this.directRecoveryHoldDownStartCount.get();
    }

    public long getDirectRecoveryHoldDownSuppressedCount() {
        return this.directRecoveryHoldDownSuppressedCount.get();
    }

    public long getCrossedDirectRejectCount() {
        return this.crossedDirectRejectCount.get();
    }

    public long getCrossedDepthRejectCount() {
        return this.crossedDepthRejectCount.get();
    }

    public long getOutOfOrderDirectRejectCount() {
        return this.outOfOrderDirectRejectCount.get();
    }

    public long getOutOfOrderDepthRejectCount() {
        return this.outOfOrderDepthRejectCount.get();
    }

    public long getIncompleteDirectCandidateCount() {
        return this.incompleteDirectCandidateCount.get();
    }

    public long getIncompleteDepthCandidateCount() {
        return this.incompleteDepthCandidateCount.get();
    }

    public long getRealtimeInvalidationCount() {
        return this.realtimeInvalidationCount.get();
    }

    public long getGenerationResetCount() {
        return this.generationResetCount.get();
    }

    public synchronized void updateFreshness(long l, SettingsModel settingsModel) {
        if (l <= 0L || settingsModel == null) {
            return;
        }
        if (!this.r1aSelectionEnabled && !this.legacyCallbacksUsed) {
            this.r1aSelectionEnabled = true;
        }
        if (this.r1aSelectionEnabled) {
            this.select(l, settingsModel, 3);
        } else {
            this.depthQuote = p.A.legacyExpire(this.depthQuote, l, settingsModel);
            this.directQuote = p.A.legacyExpire(this.directQuote, l, settingsModel);
            this.quote = this.legacyDirectBboAuthoritative ? this.directQuote : this.depthQuote;
        }
    }

    private static QuoteSnapshot legacyExpire(QuoteSnapshot a, long l, SettingsModel settingsModel) {
        boolean bl = a.isBestBidUsable(l, settingsModel);
        boolean bl2 = a.isBestAskUsable(l, settingsModel);
        if (bl && bl2) {
            return a;
        }
        return new QuoteSnapshot(bl ? a.bestBidTicks : Long.MIN_VALUE, bl2 ? a.bestAskTicks : Long.MAX_VALUE, bl ? a.bestBidSeenNs : 0L, bl2 ? a.bestAskSeenNs : 0L, a.source, a.generation, a.coherent, a.selectionReason);
    }

    public synchronized void invalidateForRealtime() {
        this.resetState(13);
        this.realtimeInvalidationCount.incrementAndGet();
    }

    public synchronized void clear() {
        this.resetState(12);
    }

    private void resetState(int n) {
        this.generation = this.generation == Long.MAX_VALUE ? 1L : this.generation + 1L;
        this.generationResetCount.incrementAndGet();
        this.legacyDirectBboAuthoritative = false;
        this.legacyCallbacksUsed = false;
        this.selectedOnceInGeneration = false;
        this.fallbackActive = false;
        this.fallbackReason = 6;
        this.resetRecovery();
        this.lastDepthAskCallbackNs = 0L;
        this.lastDepthBidCallbackNs = 0L;
        this.depthAskSeenNs = 0L;
        this.depthBidSeenNs = 0L;
        this.lastDepthUsable = false;
        this.lastDirectUsable = false;
        this.bids.clear();
        this.asks.clear();
        this.depthQuote = p.A.unknown(Aa.DEPTH_DERIVED, this.generation, true, n);
        this.directQuote = p.A.unknown(Aa.DIRECT_BBO, this.generation, true, n);
        QuoteSnapshot a = p.A.unknown(Aa.NONE, this.generation, false, n);
        if (this.r1aSelectionEnabled) {
            this.publish(a);
        } else {
            this.quote = a;
        }
    }

    public static enum Aa {
        NONE,
        DEPTH_DERIVED,
        DIRECT_BBO;

    }


    public static final class QuoteSnapshot {
        public final long bestBidTicks;
        public final long bestAskTicks;
        public final long bestBidSeenNs;
        public final long bestAskSeenNs;
        public final Aa source;
        public final long generation;
        public final boolean coherent;
        public final int selectionReason;

        private QuoteSnapshot(
                long l,
                long l2,
                long l3,
                long l4,
                Aa aa,
                long l5,
                boolean bl,
                int n) {

            this.bestBidTicks = l;
            this.bestAskTicks = l2;
            this.bestBidSeenNs = l3;
            this.bestAskSeenNs = l4;
            this.source = aa == null ? Aa.NONE : aa;
            this.generation = l5;
            this.coherent = bl;
            this.selectionReason = n;
        }

        private QuoteSnapshot withReason(int n) {
            return this.selectionReason == n
                    ? this
                    : new QuoteSnapshot(
                    this.bestBidTicks,
                    this.bestAskTicks,
                    this.bestBidSeenNs,
                    this.bestAskSeenNs,
                    this.source,
                    this.generation,
                    this.coherent,
                    n);
        }

        public boolean isBestBidUsable(
                long l, SettingsModel settingsModel) {

            return this.coherent
                    && QuoteSnapshot.usable(
                    this.bestBidTicks,
                    this.bestBidSeenNs,
                    l,
                    settingsModel);
        }

        public boolean isBestAskUsable(
                long l, SettingsModel settingsModel) {

            return this.coherent
                    && QuoteSnapshot.usable(
                    this.bestAskTicks,
                    this.bestAskSeenNs,
                    l,
                    settingsModel);
        }

        public boolean hasCompleteUsableQuote(
                long l, SettingsModel settingsModel) {

            return this.isBestBidUsable(l, settingsModel)
                    && this.isBestAskUsable(l, settingsModel)
                    && this.bestBidTicks < this.bestAskTicks;
        }

        public boolean hasKnownBothSides() {
            return p.A.knownBid(this.bestBidTicks)
                    && p.A.knownAsk(this.bestAskTicks);
        }

        private static boolean usable(
                long l,
                long l2,
                long l3,
                SettingsModel settingsModel) {

            if (settingsModel == null
                    || l3 <= 0L
                    || l2 <= 0L
                    || !p.A.knownBid(l)) {
                return false;
            }

            long l4 = l3 - l2;

            return l4 >= 0L
                    && l4 <= Math.max(
                    1L,
                    settingsModel.bestQuoteTtlNs);
        }
    }

}

