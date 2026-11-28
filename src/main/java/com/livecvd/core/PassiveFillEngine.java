
package com.livecvd.core;

import com.livecvd.mbo.PendingDecrease;
import com.livecvd.trades.TradeBuffer;
import com.livecvd.trades.TradeMatcher;
import com.livecvd.trades.TradeRecord;

import java.util.ArrayDeque;

public class PassiveFillEngine {

    private static final int MAX_PENDING = 50_000;
    private static final int MAX_TRADES = 100_000;

    private static final long DEFAULT_MIN_AGE_NS = 500_000_000L;
    private static final long DEFAULT_MAX_AGE_NS = 2_000_000_000L;
    private static final long CONFIRMATION_WINDOW_NS = 250_000_000L;

    private long currentFrameNs = 0;

    private final TradeBuffer tradeBuffer;
    private final TradeMatcher tradeMatcher;

    private final ArrayDeque<PendingDecrease> pendingDecreases =
            new ArrayDeque<>();

    private long passiveBidFilled;
    private long passiveAskFilled;

    public PassiveFillEngine() {
        this.tradeBuffer = new TradeBuffer(MAX_TRADES);

        this.tradeMatcher = new TradeMatcher(
                DEFAULT_MIN_AGE_NS,
                DEFAULT_MAX_AGE_NS
        );
    }

    public synchronized boolean addPending(PendingDecrease pending) {
        if (pending == null) {
            return false;
        }

        if (pendingDecreases.size() >= MAX_PENDING) {
            return false;
        }

        pendingDecreases.addLast(pending);
        return true;
    }

    public synchronized boolean addTrade(TradeRecord trade) {
        if (trade == null) {
            return false;
        }

        long cleanupTimeNs = Math.max(
                currentFrameNs,
                trade.getTimestampNs()
        );

        return tradeBuffer.add(
                trade,
                cleanupTimeNs,
                CONFIRMATION_WINDOW_NS * 2L
        );
    }

    public synchronized Snapshot processFrame(long currentFrameNs) {

        this.currentFrameNs = currentFrameNs;

        int pendingCount = pendingDecreases.size();

        for (int i = 0; i < pendingCount; i++) {

            PendingDecrease pending = pendingDecreases.pollFirst();

            if (pending == null) {
                break;
            }

            if (pending.isCompleted()) {
                continue;
            }

            if (pending.isExpired(currentFrameNs)) {
                continue;
            }

            int matchedVolume = tradeMatcher.match(
                    pending,
                    tradeBuffer,
                    currentFrameNs
            );

            if (matchedVolume > 0) {

                if (pending.isPassiveBuy()) {
                    passiveBidFilled += matchedVolume;
                } else {
                    passiveAskFilled += matchedVolume;
                }
            }

            if (!pending.isCompleted()) {
                pendingDecreases.addLast(pending);
            }
        }

        // اول معاملات مصرف‌شده حذف می‌شوند.
        tradeBuffer.removeConsumedTrades();

        // سپس معاملات منقضی‌شده پاک‌سازی می‌شوند.
        tradeBuffer.removeExpiredTrades(currentFrameNs, CONFIRMATION_WINDOW_NS * 2L);

        long net = passiveBidFilled - passiveAskFilled;

        return new Snapshot(
                passiveBidFilled,
                passiveAskFilled,
                net,
                pendingDecreases.size(),
                tradeBuffer.size(),
                tradeBuffer.getMaxTrades(),
                tradeBuffer.getDroppedTradeCount()
                );
    }

    public synchronized void reset() {
        pendingDecreases.clear();
        tradeBuffer.clear();

        passiveBidFilled = 0;
        passiveAskFilled = 0;
    }

    public static class Snapshot {

        private final long passiveBidFilled;
        private final long passiveAskFilled;
        private final long net;

        private final int pendingCount;
        private final int bufferedTradeCount;
        private final int maxTradeCount;
        private final long droppedTradeCount;

        public Snapshot(
                long passiveBidFilled,
                long passiveAskFilled,
                long net,
                int pendingCount,
                int bufferedTradeCount,
                int maxTradeCount,
                long droppedTradeCount

        ) {
            this.passiveBidFilled = passiveBidFilled;
            this.passiveAskFilled = passiveAskFilled;
            this.net = net;
            this.pendingCount = pendingCount;
            this.bufferedTradeCount = bufferedTradeCount;
            this.droppedTradeCount = droppedTradeCount;
            this.maxTradeCount = maxTradeCount;
        }

        public long getPassiveBidFilled() {
            return passiveBidFilled;
        }

        public long getPassiveAskFilled() {
            return passiveAskFilled;
        }

        public long getNet() {
            return net;
        }

        public int getPendingCount() {
            return pendingCount;
        }

        public int getBufferedTradeCount() {
            return bufferedTradeCount;
        }

        public int getMaxTradeCount() {
            return maxTradeCount;
        }

        public double getTradeBufferUsagePercent() {
            if (maxTradeCount <= 0) {
                return 0.0;
            }

            return (double) bufferedTradeCount
                    / maxTradeCount * 100.0;
        }

        public long getDroppedTradeCount() {
            return droppedTradeCount;
        }

        public boolean isTradeBufferNearCapacity() {
            return getTradeBufferUsagePercent() >= 80.0;
        }

        public boolean hasDroppedTrades() {
            return droppedTradeCount > 0;
        }
    }
}
