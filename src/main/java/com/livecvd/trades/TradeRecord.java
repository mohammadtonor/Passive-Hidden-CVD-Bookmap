
package com.livecvd.trades;

public class TradeRecord {

    private final long id;
    private final long priceTicks;
    private final boolean buyerAggressor;
    private final long timestampNs;
    private final long eventSerial;

    private final int originalVolume;
    private int remainingVolume;

    public TradeRecord(
            long id,
            long priceTicks,
            boolean buyerAggressor,
            int volume,
            long timestampNs,
            long eventSerial) {

        if (priceTicks <= 0) {
            throw new IllegalArgumentException("Invalid trade price");
        }

        if (volume <= 0) {
            throw new IllegalArgumentException("Invalid trade volume");
        }

        this.id = id;
        this.priceTicks = priceTicks;
        this.buyerAggressor = buyerAggressor;
        this.originalVolume = volume;
        this.remainingVolume = volume;
        this.timestampNs = timestampNs;
        this.eventSerial = eventSerial;
    }

    public long getId() {
        return id;
    }

    public long getPriceTicks() {
        return priceTicks;
    }

    public boolean isBuyerAggressor() {
        return buyerAggressor;
    }

    public int getOriginalVolume() {
        return originalVolume;
    }

    public synchronized int getRemainingVolume() {
        return remainingVolume;
    }

    public long getTimestampNs() {
        return timestampNs;
    }

    public long getEventSerial() {
        return eventSerial;
    }

    public synchronized int consume(int requestedVolume) {

        if (requestedVolume <= 0 || remainingVolume <= 0) {
            return 0;
        }

        int consumed = Math.min(requestedVolume, remainingVolume);

        remainingVolume -= consumed;

        return consumed;
    }

    public synchronized boolean isFullyConsumed() {
        return remainingVolume == 0;
    }
}
