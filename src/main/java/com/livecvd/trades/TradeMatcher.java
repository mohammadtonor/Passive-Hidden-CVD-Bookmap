
package com.livecvd.trades;

import com.livecvd.mbo.PendingDecrease;

import java.util.List;

public class TradeMatcher {

    private static final long DEFAULT_MIN_AGE_NS = 500_000_000L;
    private static final long DEFAULT_MAX_AGE_NS = 2_000_000_000L;

    private final long minAgeNs;
    private final long maxAgeNs;

    public TradeMatcher() {
        this(DEFAULT_MIN_AGE_NS, DEFAULT_MAX_AGE_NS);
    }

    public TradeMatcher(long minAgeNs, long maxAgeNs) {

        if (minAgeNs < 0 || maxAgeNs < minAgeNs) {
            throw new IllegalArgumentException("Invalid order age range");
        }

        this.minAgeNs = minAgeNs;
        this.maxAgeNs = maxAgeNs;
    }

    public int match(
            PendingDecrease pending,
            TradeBuffer tradeBuffer,
            long currentFrameNs) {

        if (pending == null || tradeBuffer == null) {
            return 0;
        }

        synchronized (pending) {

            if (pending.isCompleted()) {
                return 0;
            }

            int remaining = pending.getRemainingDecrease();

            if (remaining <= 0) {
                return 0;
            }
            // Order age is measured when the MBO decrease is observed.
            long orderAgeNs =
                    pending.getDecreaseTimeNs()
                            - pending.getOrderCreationTimeNs();

// Only accept orders aged between 0.5 and 2 seconds.
            if (orderAgeNs < minAgeNs || orderAgeNs > maxAgeNs) {
                return 0;
            }
            // Passive Bid requires Sell Aggressor.
            // Passive Ask requires Buy Aggressor.
            boolean expectedBuyerAggressor = !pending.isPassiveBuy();

            List<TradeRecord> candidates =
                    tradeBuffer.getMatchingTrades(
                            pending.getPriceTicks(),
                            expectedBuyerAggressor,
                            pending.getDecreaseTimeNs(),
                            pending.getEventSerial(),
                            pending.getConfirmationDeadlineNs()
                                    - pending.getDecreaseTimeNs(),
                            currentFrameNs
                    );

            int totalMatched = 0;

            for (TradeRecord trade : candidates) {

                if (remaining <= 0) {
                    break;
                }


                if (trade.getTimestampNs() > pending.getConfirmationDeadlineNs()) {
                    continue;
                }

                int consumed = trade.consume(remaining);

                if (consumed <= 0) {
                    continue;
                }

                int confirmed = pending.confirm(consumed);

                totalMatched += confirmed;
                remaining -= confirmed;
            }

            tradeBuffer.removeConsumedTrades();

            return totalMatched;
        }
    }

    public long getMinAgeNs() {
        return minAgeNs;
    }

    public long getMaxAgeNs() {
        return maxAgeNs;
    }
}
