
package com.livecvd.core;

import com.livecvd.settings.SettingsModel;

import java.util.NavigableMap;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.concurrent.atomic.AtomicLong;

public final class BboCache {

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

    private final NavigableMap<Long, Long> bids =
            new ConcurrentSkipListMap<>();

    private final NavigableMap<Long, Long> asks =
            new ConcurrentSkipListMap<>();

    private volatile long generation = 1L;

    private boolean legacyDirectBboAuthoritative;
    private boolean legacyCallbacksUsed;
    private boolean r1aSelectionEnabled;
    private boolean selectedOnceInGeneration;

    private boolean fallbackActive;
    private int fallbackReason = DIRECT_TO_DEPTH_DIRECT_STALE;

    private long directRecoveryEligibleSinceNs;

    private long lastDepthBidCallbackNs;
    private long lastDepthAskCallbackNs;

    private long depthBidSeenNs;
    private long depthAskSeenNs;

    private volatile boolean lastDirectUsable;
    private volatile boolean lastDepthUsable;

    private QuoteSnapshot depthQuote =
            unknown(Source.DEPTH_DERIVED, 1L, true, 0);

    private QuoteSnapshot directQuote =
            unknown(Source.DIRECT_BBO, 1L, true, 0);

    private volatile QuoteSnapshot quote =
            unknown(Source.NONE, 1L, false, 0);

    private final AtomicLong crossedQuoteRejectCount = new AtomicLong();
    private final AtomicLong outOfOrderQuoteRejectCount = new AtomicLong();

    private final AtomicLong directPublicationCount = new AtomicLong();
    private final AtomicLong depthPublicationCount = new AtomicLong();
    private final AtomicLong nonePublicationCount = new AtomicLong();

    private final AtomicLong directToDepthFailoverCount = new AtomicLong();
    private final AtomicLong depthToDirectRecoveryCount = new AtomicLong();
    private final AtomicLong depthToDirectAvailabilityOverrideCount =
            new AtomicLong();

    private final AtomicLong directRecoveryHoldDownStartCount =
            new AtomicLong();

    private final AtomicLong directRecoveryHoldDownSuppressedCount =
            new AtomicLong();

    private final AtomicLong crossedDirectRejectCount = new AtomicLong();
    private final AtomicLong crossedDepthRejectCount = new AtomicLong();

    private final AtomicLong outOfOrderDirectRejectCount = new AtomicLong();
    private final AtomicLong outOfOrderDepthRejectCount = new AtomicLong();

    private final AtomicLong incompleteDirectCandidateCount =
            new AtomicLong();

    private final AtomicLong incompleteDepthCandidateCount =
            new AtomicLong();

    private final AtomicLong realtimeInvalidationCount = new AtomicLong();
    private final AtomicLong generationResetCount = new AtomicLong();

    private final NavigableMap<Long, Long> bidLevelSeenNs =
            new ConcurrentSkipListMap<>();

    private final NavigableMap<Long, Long> askLevelSeenNs =
            new ConcurrentSkipListMap<>();

    // ---------------------------------------------------------
    // Depth callbacks
    // ---------------------------------------------------------

    public synchronized void onDepth(
            boolean isBid,
            int price,
            int size,
            long timestampNs) {

        legacyOnDepth(isBid, price, size, timestampNs);
    }

    public synchronized void onDepth(
            boolean isBid,
            int price,
            int size,
            long timestampNs,
            SettingsModel settings) {

        if (timestampNs <= 0 || settings == null) {
            return;
        }

        r1aSelectionEnabled = true;

        long lastCallbackNs = isBid
                ? lastDepthBidCallbackNs
                : lastDepthAskCallbackNs;

        if (lastCallbackNs > 0 && timestampNs < lastCallbackNs) {
            outOfOrderQuoteRejectCount.incrementAndGet();
            outOfOrderDepthRejectCount.incrementAndGet();
            return;
        }

        NavigableMap<Long, Long> side = isBid ? bids : asks;

        NavigableMap<Long, Long> seenTimes = isBid
                ? bidLevelSeenNs
                : askLevelSeenNs;

        if (size <= 0) {
            side.remove((long) price);
            seenTimes.remove((long) price);
        } else {
            side.put((long) price, (long) size);
            seenTimes.put((long) price, timestampNs);
        }

        if (isBid) {
            depthBidSeenNs = bids.isEmpty() ? 0L : timestampNs;
        } else {
            depthAskSeenNs = asks.isEmpty() ? 0L : timestampNs;
        }


        if (isBid) {
            lastDepthBidCallbackNs = timestampNs;
        } else {
            lastDepthAskCallbackNs = timestampNs;
        }

        Long bestBid = bids.isEmpty() ? null : bids.lastKey();
        Long bestAsk = asks.isEmpty() ? null : asks.firstKey();

        long bidTicks = bestBid == null
                ? UNKNOWN_BID_TICKS : bestBid;

        long askTicks = bestAsk == null
                ? UNKNOWN_ASK_TICKS : bestAsk;

        if (crossed(bidTicks, askTicks)) {
            crossedQuoteRejectCount.incrementAndGet();
            crossedDepthRejectCount.incrementAndGet();
            return;
        }

        depthQuote = candidate(
                bidTicks,
                askTicks,
                bestBid == null ? 0L : depthBidSeenNs,
                bestAsk == null ? 0L : depthAskSeenNs,
                Source.DEPTH_DERIVED,
                generation
        );

        if (!depthQuote.hasKnownBothSides()) {
            incompleteDepthCandidateCount.incrementAndGet();
        }

        select(timestampNs, settings, 2);
    }

    // ---------------------------------------------------------
    // Direct BBO callbacks
    // ---------------------------------------------------------

    public synchronized void onBbo(
            int bidPrice,
            int bidSize,
            int askPrice,
            int askSize,
            long timestampNs) {

        legacyOnBbo(
                bidPrice, bidSize, askPrice, askSize, timestampNs);
    }

    public synchronized void onBbo(
            int bidPrice,
            int bidSize,
            int askPrice,
            int askSize,
            long timestampNs,
            SettingsModel settings) {

        if (timestampNs <= 0 || settings == null) {
            return;
        }

        r1aSelectionEnabled = true;

        long lastDirectTimestamp = Math.max(
                directQuote.bestBidSeenNs,
                directQuote.bestAskSeenNs
        );

        if (lastDirectTimestamp > 0
                && timestampNs < lastDirectTimestamp) {

            outOfOrderQuoteRejectCount.incrementAndGet();
            outOfOrderDirectRejectCount.incrementAndGet();
            resetRecovery();
            return;
        }

        long bidTicks = bidSize > 0
                ? bidPrice : UNKNOWN_BID_TICKS;

        long askTicks = askSize > 0
                ? askPrice : UNKNOWN_ASK_TICKS;

        if (crossed(bidTicks, askTicks)) {
            crossedQuoteRejectCount.incrementAndGet();
            crossedDirectRejectCount.incrementAndGet();
            resetRecovery();
            return;
        }

        boolean bothValid =
                knownBid(bidTicks) && knownAsk(askTicks);

        if (bothValid
                && fallbackActive
                && quote.source == Source.DEPTH_DERIVED
                && directRecoveryEligibleSinceNs > 0
                && !usable(directQuote, timestampNs, settings)) {

            resetRecovery();
        }

        directQuote = candidate(
                bidTicks,
                askTicks,
                knownBid(bidTicks) ? timestampNs : 0L,
                knownAsk(askTicks) ? timestampNs : 0L,
                Source.DIRECT_BBO,
                generation
        );

        if (!directQuote.hasKnownBothSides()) {
            incompleteDirectCandidateCount.incrementAndGet();
            resetRecovery();
        }

        select(timestampNs, settings, 1);
    }

    // ---------------------------------------------------------
    // Legacy callbacks
    // ---------------------------------------------------------

    private void legacyOnDepth(
            boolean isBid,
            int price,
            int size,
            long timestampNs) {

        if (timestampNs <= 0) {
            return;
        }

        legacyCallbacksUsed = true;

        long lastSeen = isBid
                ? depthBidSeenNs
                : depthAskSeenNs;

        if (lastSeen > 0 && timestampNs < lastSeen) {
            outOfOrderQuoteRejectCount.incrementAndGet();
            return;
        }

        NavigableMap<Long, Long> side = isBid ? bids : asks;

        NavigableMap<Long, Long> seenTimes = isBid
                ? bidLevelSeenNs
                : askLevelSeenNs;

        if (size <= 0) {
            side.remove((long) price);
            seenTimes.remove((long) price);
        } else {
            side.put((long) price, (long) size);
            seenTimes.put((long) price, timestampNs);
        }

        if (isBid) {
            depthBidSeenNs = bids.isEmpty() ? 0L : timestampNs;
        } else {
            depthAskSeenNs = asks.isEmpty() ? 0L : timestampNs;
        }

        Long bestBid = bids.isEmpty() ? null : bids.lastKey();
        Long bestAsk = asks.isEmpty() ? null : asks.firstKey();

        depthQuote = legacyCandidate(
                bestBid == null ? UNKNOWN_BID_TICKS : bestBid,
                bestAsk == null ? UNKNOWN_ASK_TICKS : bestAsk,
                bestBid == null ? 0L : depthBidSeenNs,
                bestAsk == null ? 0L : depthAskSeenNs,
                Source.DEPTH_DERIVED
        );

        if (!legacyDirectBboAuthoritative) {
            quote = depthQuote.withReason(DEPTH_INITIAL);
        }
    }

    private void legacyOnBbo(
            int bidPrice,
            int bidSize,
            int askPrice,
            int askSize,
            long timestampNs) {

        if (timestampNs <= 0) {
            return;
        }

        legacyCallbacksUsed = true;

        long lastDirectTimestamp = Math.max(
                directQuote.bestBidSeenNs,
                directQuote.bestAskSeenNs
        );

        if (lastDirectTimestamp > 0
                && timestampNs < lastDirectTimestamp) {

            outOfOrderQuoteRejectCount.incrementAndGet();
            return;
        }

        legacyDirectBboAuthoritative = true;

        long bidTicks = bidSize > 0
                ? bidPrice : UNKNOWN_BID_TICKS;

        long askTicks = askSize > 0
                ? askPrice : UNKNOWN_ASK_TICKS;

        directQuote = legacyCandidate(
                bidTicks,
                askTicks,
                knownBid(bidTicks) ? timestampNs : 0L,
                knownAsk(askTicks) ? timestampNs : 0L,
                Source.DIRECT_BBO
        );

        quote = directQuote.withReason(DIRECT_INITIAL);
    }

    private QuoteSnapshot legacyCandidate(
            long bidTicks,
            long askTicks,
            long bidSeenNs,
            long askSeenNs,
            Source source) {

        if (crossed(bidTicks, askTicks)) {
            crossedQuoteRejectCount.incrementAndGet();

            if (source == Source.DIRECT_BBO) {
                crossedDirectRejectCount.incrementAndGet();
            } else {
                crossedDepthRejectCount.incrementAndGet();
            }

            return unknown(source, generation, false, 0);
        }

        return candidate(
                bidTicks,
                askTicks,
                bidSeenNs,
                askSeenNs,
                source,
                generation
        );
    }

    // ---------------------------------------------------------
    // Source selection
    // ---------------------------------------------------------

    private void select(
            long timestampNs,
            SettingsModel settings,
            int eventType) {

        boolean directUsable =
                usable(directQuote, timestampNs, settings);

        boolean depthUsable =
                usable(depthQuote, timestampNs, settings);

        lastDirectUsable = directUsable;
        lastDepthUsable = depthUsable;

        if (!selectedOnceInGeneration) {

            if (directUsable) {
                selectedOnceInGeneration = true;

                publishCandidate(
                        directQuote,
                        depthUsable
                                ? DIRECT_PREFERRED_BOTH_VALID
                                : DIRECT_INITIAL
                );

            } else if (depthUsable) {
                selectedOnceInGeneration = true;
                publishCandidate(depthQuote, DEPTH_INITIAL);

            } else {
                publishNone(NONE_INITIAL);
            }

            return;
        }

        if (quote.source == Source.DIRECT_BBO) {
            selectDirect(
                    timestampNs, settings,
                    directUsable, depthUsable
            );

        } else if (quote.source == Source.DEPTH_DERIVED) {
            selectDepth(
                    timestampNs, settings, eventType,
                    directUsable, depthUsable
            );

        } else {
            selectNone(
                    timestampNs, settings, eventType,
                    directUsable, depthUsable
            );
        }
    }

    private void selectDirect(
            long timestampNs,
            SettingsModel settings,
            boolean directUsable,
            boolean depthUsable) {

        if (directUsable) {
            fallbackActive = false;
            resetRecovery();

            publishCandidate(
                    directQuote,
                    sameCandidate(quote, directQuote)
                            ? quote.selectionReason
                            : DIRECT_RETAINED
            );

            return;
        }

        fallbackActive = true;
        fallbackReason = directFailure(
                directQuote, timestampNs, settings);

        resetRecovery();

        if (depthUsable) {
            publishCandidate(depthQuote, fallbackReason);
        } else {
            publishNone(NONE_NO_USABLE_SOURCE);
        }
    }

    private void selectDepth(
            long timestampNs,
            SettingsModel settings,
            int eventType,
            boolean directUsable,
            boolean depthUsable) {

        if (!fallbackActive) {

            if (directUsable) {
                publishCandidate(
                        directQuote,
                        DIRECT_PREFERRED_BOTH_VALID
                );

            } else if (depthUsable) {
                publishCandidate(
                        depthQuote,
                        quote.selectionReason
                );

            } else {
                publishNone(NONE_NO_USABLE_SOURCE);
            }

            return;
        }

        if (!depthUsable) {
            resetRecovery();

            if (directUsable) {
                publishCandidate(
                        directQuote,
                        DEPTH_TO_DIRECT_AVAILABILITY_OVERRIDE
                );
            } else {
                publishNone(NONE_NO_USABLE_SOURCE);
            }

            return;
        }

        if (!directUsable) {
            resetRecovery();

            publishCandidate(
                    depthQuote,
                    sameCandidate(quote, depthQuote)
                            ? quote.selectionReason
                            : fallbackReason
            );

            return;
        }

        if (directRecoveryEligibleSinceNs == 0
                && eventType == 1) {

            directRecoveryEligibleSinceNs = timestampNs;
            directRecoveryHoldDownStartCount.incrementAndGet();
        }

        long holdDownNs = Math.max(1L, settings.updatePeriodNs);

        if (directRecoveryEligibleSinceNs > 0
                && timestampNs >= directRecoveryEligibleSinceNs
                && timestampNs - directRecoveryEligibleSinceNs
                >= holdDownNs) {

            resetRecovery();

            publishCandidate(
                    directQuote,
                    DEPTH_TO_DIRECT_HOLD_DOWN_COMPLETE
            );

        } else {
            directRecoveryHoldDownSuppressedCount.incrementAndGet();

            publishCandidate(
                    depthQuote,
                    DEPTH_RETAINED_HOLD_DOWN
            );
        }
    }

    private void selectNone(
            long timestampNs,
            SettingsModel settings,
            int eventType,
            boolean directUsable,
            boolean depthUsable) {

        if (!fallbackActive) {

            if (directUsable) {
                publishCandidate(
                        directQuote,
                        depthUsable
                                ? DIRECT_PREFERRED_BOTH_VALID
                                : DIRECT_INITIAL
                );

            } else if (depthUsable) {
                publishCandidate(depthQuote, DEPTH_INITIAL);

            } else {
                publishNone(NONE_NO_USABLE_SOURCE);
            }

            return;
        }

        if (!depthUsable) {

            if (directUsable) {
                resetRecovery();

                publishCandidate(
                        directQuote,
                        DEPTH_TO_DIRECT_AVAILABILITY_OVERRIDE
                );

            } else {
                publishNone(NONE_NO_USABLE_SOURCE);
            }

            return;
        }

        selectDepth(
                timestampNs,
                settings,
                eventType,
                directUsable,
                true
        );
    }

    private static int directFailure(
            QuoteSnapshot snapshot,
            long timestampNs,
            SettingsModel settings) {

        if (!snapshot.coherent) {
            return DIRECT_TO_DEPTH_DIRECT_INCOHERENT;
        }

        if (!snapshot.hasKnownBothSides()) {
            return DIRECT_TO_DEPTH_DIRECT_INCOMPLETE;
        }

        return snapshot.hasCompleteUsableQuote(timestampNs, settings)
                ? DIRECT_TO_DEPTH_DIRECT_INCOHERENT
                : DIRECT_TO_DEPTH_DIRECT_STALE;
    }

    private boolean usable(
            QuoteSnapshot snapshot,
            long timestampNs,
            SettingsModel settings) {

        return snapshot != null
                && snapshot.generation == generation
                && snapshot.coherent
                && snapshot.hasKnownBothSides()
                && snapshot.bestBidTicks < snapshot.bestAskTicks
                && snapshot.hasCompleteUsableQuote(
                timestampNs, settings
        );
    }

    // ---------------------------------------------------------
    // Publication
    // ---------------------------------------------------------

    private void publishCandidate(
            QuoteSnapshot snapshot,
            int reason) {

        publish(snapshot.withReason(reason));
    }

    private void publishNone(int reason) {
        publish(unknown(
                Source.NONE,
                generation,
                false,
                reason
        ));
    }

    private void publish(QuoteSnapshot snapshot) {

        QuoteSnapshot previous = quote;

        if (samePublication(previous, snapshot)) {
            return;
        }

        quote = snapshot;

        if (snapshot.source == Source.DIRECT_BBO) {
            directPublicationCount.incrementAndGet();

        } else if (snapshot.source == Source.DEPTH_DERIVED) {
            depthPublicationCount.incrementAndGet();

        } else {
            nonePublicationCount.incrementAndGet();
        }

        if (previous.source == Source.DIRECT_BBO
                && snapshot.source == Source.DEPTH_DERIVED) {

            directToDepthFailoverCount.incrementAndGet();
        }

        if (previous.source == Source.DEPTH_DERIVED
                && snapshot.source == Source.DIRECT_BBO
                && (snapshot.selectionReason
                == DEPTH_TO_DIRECT_HOLD_DOWN_COMPLETE
                || snapshot.selectionReason
                == DEPTH_TO_DIRECT_AVAILABILITY_OVERRIDE)) {

            depthToDirectRecoveryCount.incrementAndGet();

            if (snapshot.selectionReason
                    == DEPTH_TO_DIRECT_AVAILABILITY_OVERRIDE) {

                depthToDirectAvailabilityOverrideCount.incrementAndGet();
            }

            fallbackActive = false;
        }
    }

    // ---------------------------------------------------------
    // Quote helpers
    // ---------------------------------------------------------

    private static QuoteSnapshot candidate(
            long bidTicks,
            long askTicks,
            long bidSeenNs,
            long askSeenNs,
            Source source,
            long generation) {

        return new QuoteSnapshot(
                knownBid(bidTicks) ? bidTicks : UNKNOWN_BID_TICKS,
                knownAsk(askTicks) ? askTicks : UNKNOWN_ASK_TICKS,
                knownBid(bidTicks) ? bidSeenNs : 0L,
                knownAsk(askTicks) ? askSeenNs : 0L,
                source,
                generation,
                true,
                0
        );
    }

    private static QuoteSnapshot unknown(
            Source source,
            long generation,
            boolean coherent,
            int reason) {

        return new QuoteSnapshot(
                UNKNOWN_BID_TICKS,
                UNKNOWN_ASK_TICKS,
                0L,
                0L,
                source,
                generation,
                coherent,
                reason
        );
    }

    private static boolean crossed(long bidTicks, long askTicks) {
        return knownBid(bidTicks)
                && knownAsk(askTicks)
                && bidTicks >= askTicks;
    }

    private static boolean knownBid(long ticks) {
        return ticks != UNKNOWN_BID_TICKS
                && ticks != UNKNOWN_ASK_TICKS;
    }

    private static boolean knownAsk(long ticks) {
        return knownBid(ticks);
    }

    private static boolean sameCandidate(
            QuoteSnapshot first,
            QuoteSnapshot second) {

        return first.source == second.source
                && first.generation == second.generation
                && first.bestBidTicks == second.bestBidTicks
                && first.bestAskTicks == second.bestAskTicks
                && first.bestBidSeenNs == second.bestBidSeenNs
                && first.bestAskSeenNs == second.bestAskSeenNs
                && first.coherent == second.coherent;
    }

    private static boolean samePublication(
            QuoteSnapshot first,
            QuoteSnapshot second) {

        return sameCandidate(first, second)
                && first.selectionReason == second.selectionReason;
    }

    private void resetRecovery() {
        directRecoveryEligibleSinceNs = 0L;
    }

    // ---------------------------------------------------------
    // Public API
    // ---------------------------------------------------------

    public QuoteSnapshot capture() {
        return quote;
    }

    public boolean isBestBidUsable(
            long timestampNs,
            SettingsModel settings) {

        return quote.isBestBidUsable(timestampNs, settings);
    }

    public boolean isBestAskUsable(
            long timestampNs,
            SettingsModel settings) {

        return quote.isBestAskUsable(timestampNs, settings);
    }

    public long getBestBidTicks() {
        return quote.bestBidTicks;
    }

    public long getBestAskTicks() {
        return quote.bestAskTicks;
    }

    public long getGeneration() {
        return quote.generation;
    }

    public Source getPublishedSource() {
        return quote.source;
    }

    public int getSelectionReason() {
        return quote.selectionReason;
    }

    public String getSelectionReasonName() {
        return selectionReasonName(quote.selectionReason);
    }

    public static String selectionReasonName(int reason) {
        return switch (reason) {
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
            default -> "UNKNOWN_SELECTION_REASON_" + reason;
        };
    }

    public synchronized boolean isDirectBboAuthoritative() {
        return r1aSelectionEnabled
                ? quote.source == Source.DIRECT_BBO
                : legacyDirectBboAuthoritative;
    }

    public boolean isDirectCandidateUsable() {
        return lastDirectUsable;
    }

    public boolean isDepthCandidateUsable() {
        return lastDepthUsable;
    }

    public synchronized long getDirectRecoveryEligibleSinceNs() {
        return directRecoveryEligibleSinceNs;
    }

    // ---------------------------------------------------------
    // Statistics
    // ---------------------------------------------------------

    public long getCrossedQuoteRejectCount() {
        return crossedQuoteRejectCount.get();
    }

    public long getOutOfOrderQuoteRejectCount() {
        return outOfOrderQuoteRejectCount.get();
    }

    public long getDirectPublicationCount() {
        return directPublicationCount.get();
    }

    public long getDepthPublicationCount() {
        return depthPublicationCount.get();
    }

    public long getNonePublicationCount() {
        return nonePublicationCount.get();
    }

    public long getDirectToDepthFailoverCount() {
        return directToDepthFailoverCount.get();
    }

    public long getDepthToDirectRecoveryCount() {
        return depthToDirectRecoveryCount.get();
    }

    public long getDepthToDirectAvailabilityOverrideCount() {
        return depthToDirectAvailabilityOverrideCount.get();
    }

    public long getDirectRecoveryHoldDownStartCount() {
        return directRecoveryHoldDownStartCount.get();
    }

    public long getDirectRecoveryHoldDownSuppressedCount() {
        return directRecoveryHoldDownSuppressedCount.get();
    }

    public long getCrossedDirectRejectCount() {
        return crossedDirectRejectCount.get();
    }

    public long getCrossedDepthRejectCount() {
        return crossedDepthRejectCount.get();
    }

    public long getOutOfOrderDirectRejectCount() {
        return outOfOrderDirectRejectCount.get();
    }

    public long getOutOfOrderDepthRejectCount() {
        return outOfOrderDepthRejectCount.get();
    }

    public long getIncompleteDirectCandidateCount() {
        return incompleteDirectCandidateCount.get();
    }

    public long getIncompleteDepthCandidateCount() {
        return incompleteDepthCandidateCount.get();
    }

    public long getRealtimeInvalidationCount() {
        return realtimeInvalidationCount.get();
    }

    public long getGenerationResetCount() {
        return generationResetCount.get();
    }

    // ---------------------------------------------------------
    // Freshness and reset
    // ---------------------------------------------------------

    public synchronized void updateFreshness(
            long timestampNs,
            SettingsModel settings) {

        if (timestampNs <= 0 || settings == null) {
            return;
        }

        if (!r1aSelectionEnabled && !legacyCallbacksUsed) {
            r1aSelectionEnabled = true;
        }

        if (r1aSelectionEnabled) {
            select(timestampNs, settings, 3);
        } else {
            depthQuote = legacyExpire(
                    depthQuote, timestampNs, settings);

            directQuote = legacyExpire(
                    directQuote, timestampNs, settings);

            quote = legacyDirectBboAuthoritative
                    ? directQuote
                    : depthQuote;
        }
    }

    private static QuoteSnapshot legacyExpire(
            QuoteSnapshot snapshot,
            long timestampNs,
            SettingsModel settings) {

        boolean bidUsable =
                snapshot.isBestBidUsable(timestampNs, settings);

        boolean askUsable =
                snapshot.isBestAskUsable(timestampNs, settings);

        if (bidUsable && askUsable) {
            return snapshot;
        }

        return new QuoteSnapshot(
                bidUsable
                        ? snapshot.bestBidTicks
                        : UNKNOWN_BID_TICKS,

                askUsable
                        ? snapshot.bestAskTicks
                        : UNKNOWN_ASK_TICKS,

                bidUsable ? snapshot.bestBidSeenNs : 0L,
                askUsable ? snapshot.bestAskSeenNs : 0L,

                snapshot.source,
                snapshot.generation,
                snapshot.coherent,
                snapshot.selectionReason
        );
    }

    public synchronized void invalidateForRealtime() {
        resetState(RESET_REALTIME_INVALIDATION);
        realtimeInvalidationCount.incrementAndGet();
    }

    public synchronized void clear() {
        resetState(RESET_GENERATION);
    }

    private void resetState(int reason) {

        generation = generation == Long.MAX_VALUE
                ? 1L
                : generation + 1L;

        generationResetCount.incrementAndGet();

        legacyDirectBboAuthoritative = false;
        legacyCallbacksUsed = false;
        selectedOnceInGeneration = false;

        fallbackActive = false;
        fallbackReason = DIRECT_TO_DEPTH_DIRECT_STALE;

        resetRecovery();

        lastDepthAskCallbackNs = 0L;
        lastDepthBidCallbackNs = 0L;

        depthAskSeenNs = 0L;
        depthBidSeenNs = 0L;

        lastDepthUsable = false;
        lastDirectUsable = false;

        bids.clear();
        asks.clear();

        bidLevelSeenNs.clear();
        askLevelSeenNs.clear();

        depthQuote = unknown(
                Source.DEPTH_DERIVED,
                generation,
                true,
                reason
        );

        directQuote = unknown(
                Source.DIRECT_BBO,
                generation,
                true,
                reason
        );

        QuoteSnapshot empty = unknown(
                Source.NONE,
                generation,
                false,
                reason
        );

        if (r1aSelectionEnabled) {
            publish(empty);
        } else {
            quote = empty;
        }
    }

    // ---------------------------------------------------------
    // Source enum
    // ---------------------------------------------------------

    public enum Source {
        NONE,
        DEPTH_DERIVED,
        DIRECT_BBO
    }

    // ---------------------------------------------------------
    // Immutable quote snapshot
    // ---------------------------------------------------------

    public static final class QuoteSnapshot {

        public final long bestBidTicks;
        public final long bestAskTicks;

        public final long bestBidSeenNs;
        public final long bestAskSeenNs;

        public final Source source;
        public final long generation;

        public final boolean coherent;
        public final int selectionReason;

        private QuoteSnapshot(
                long bestBidTicks,
                long bestAskTicks,
                long bestBidSeenNs,
                long bestAskSeenNs,
                Source source,
                long generation,
                boolean coherent,
                int selectionReason) {

            this.bestBidTicks = bestBidTicks;
            this.bestAskTicks = bestAskTicks;

            this.bestBidSeenNs = bestBidSeenNs;
            this.bestAskSeenNs = bestAskSeenNs;

            this.source = source == null ? Source.NONE : source;
            this.generation = generation;

            this.coherent = coherent;
            this.selectionReason = selectionReason;
        }

        private QuoteSnapshot withReason(int reason) {

            if (selectionReason == reason) {
                return this;
            }

            return new QuoteSnapshot(
                    bestBidTicks,
                    bestAskTicks,
                    bestBidSeenNs,
                    bestAskSeenNs,
                    source,
                    generation,
                    coherent,
                    reason
            );
        }

        public boolean isBestBidUsable(
                long timestampNs,
                SettingsModel settings) {

            return coherent && usable(
                    bestBidTicks,
                    bestBidSeenNs,
                    timestampNs,
                    settings
            );
        }

        public boolean isBestAskUsable(
                long timestampNs,
                SettingsModel settings) {

            return coherent && usable(
                    bestAskTicks,
                    bestAskSeenNs,
                    timestampNs,
                    settings
            );
        }

        public boolean hasCompleteUsableQuote(
                long timestampNs,
                SettingsModel settings) {

            return isBestBidUsable(timestampNs, settings)
                    && isBestAskUsable(timestampNs, settings)
                    && bestBidTicks < bestAskTicks;
        }

        public boolean hasKnownBothSides() {
            return knownBid(bestBidTicks)
                    && knownAsk(bestAskTicks);
        }

        private static boolean usable(
                long priceTicks,
                long seenNs,
                long timestampNs,
                SettingsModel settings) {

            if (settings == null
                    || timestampNs <= 0
                    || seenNs <= 0
                    || !knownBid(priceTicks)) {

                return false;
            }

            long ageNs = timestampNs - seenNs;

            return ageNs >= 0
                    && ageNs <= Math.max(
                    1L,
                    settings.bestQuoteTtlNs
            );
        }
    }
}
