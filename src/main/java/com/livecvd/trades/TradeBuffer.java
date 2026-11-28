
package com.livecvd.trades;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public class TradeBuffer {

    private final List<TradeRecord> trades = new ArrayList<>();

    private final int maxTrades;
    private long droppedTradeCount = 0;

    private static final int PRUNE_BUDGET = 64;

    public TradeBuffer(int maxTrades) {

        if (maxTrades <= 0) {
            throw new IllegalArgumentException("Invalid maxTrades");
        }

        this.maxTrades = maxTrades;
    }

    public synchronized boolean add(
            TradeRecord trade,
            long currentTimeNs,
            long retentionWindowNs) {

        if (trade == null) {
            return false;
        }
        if (retentionWindowNs < 0 || currentTimeNs < 0) {
            return false;
        }
        if (trades.size() >= maxTrades) {
            removeExpiredTrades(currentTimeNs, retentionWindowNs);

            if (trades.size() >= maxTrades) {
                droppedTradeCount++;
                return false;
            }
        }

        trades.add(trade);

        return true;
    }

    public synchronized List<TradeRecord> getMatchingTrades(
            long priceTicks,
            boolean expectedBuyerAggressor,
            long decreaseTimeNs,
            long decreaseEventSerial,
            long confirmationWindowNs,
            long currentFrameNs) {

        List<TradeRecord> matches = new ArrayList<>();

        for (TradeRecord trade : trades) {

            if (trade.isFullyConsumed()) {
                continue;
            }

            if (trade.getPriceTicks() != priceTicks) {
                continue;
            }

            if (trade.isBuyerAggressor() != expectedBuyerAggressor) {
                continue;
            }

            long tradeTime = trade.getTimestampNs();

            if (tradeTime < decreaseTimeNs || tradeTime > currentFrameNs) {
                continue;
            }

            if (tradeTime - decreaseTimeNs > confirmationWindowNs) {
                continue;
            }

            if (tradeTime > decreaseTimeNs &&
                    trade.getEventSerial() <= decreaseEventSerial) {
                continue;
            }

            matches.add(trade);
        }

        return matches;
    }

    public synchronized void removeConsumedTrades() {

        Iterator<TradeRecord> iterator = trades.iterator();

        while (iterator.hasNext()) {

            TradeRecord trade = iterator.next();

            if (trade.isFullyConsumed()) {
                iterator.remove();
            }
        }
    }

    public synchronized void removeExpiredTrades(
            long currentFrameNs,
            long confirmationWindowNs) {

        if (confirmationWindowNs < 0) {
            throw new IllegalArgumentException(
                    "Invalid confirmationWindowNs");
        }
        int inspected = 0;
        Iterator<TradeRecord> iterator = trades.iterator();

        while (iterator.hasNext() && inspected < PRUNE_BUDGET) {
            inspected++;

            TradeRecord trade = iterator.next();

            long tradeTime = trade.getTimestampNs();

            if (currentFrameNs > tradeTime &&
                    currentFrameNs - tradeTime > confirmationWindowNs) {
                iterator.remove();
            } else {
                break;
            }
        }
    }

    public synchronized void clear() {
        trades.clear();
        droppedTradeCount = 0;
    }

    public synchronized int size() {
        return trades.size();
    }

    public synchronized int getMaxTrades() {
        return maxTrades;
    }

    public synchronized long getDroppedTradeCount() {
        return droppedTradeCount;
    }
}

