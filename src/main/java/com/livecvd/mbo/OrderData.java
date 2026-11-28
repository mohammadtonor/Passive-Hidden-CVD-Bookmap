
package com.livecvd.mbo;

public class OrderData {

    private final String orderId;
    private final long creationTimeNs;

    private boolean buy;
    private long priceTicks;
    private long remainingQuantity;
    private long lastUpdateTimeNs;

    public OrderData(
            String orderId,
            boolean buy,
            long priceTicks,
            long quantity,
            long timestampNs) {

        if (orderId == null || orderId.isEmpty()) {
            throw new IllegalArgumentException("Invalid orderId");
        }

        if (quantity <= 0) {
            throw new IllegalArgumentException("Invalid quantity");
        }

        this.orderId = orderId;
        this.buy = buy;
        this.priceTicks = priceTicks;
        this.remainingQuantity = quantity;

        this.creationTimeNs = timestampNs;
        this.lastUpdateTimeNs = timestampNs;
    }

    public String getOrderId() {
        return orderId;
    }

    public boolean isBuy() {
        return buy;
    }

    public long getPriceTicks() {
        return priceTicks;
    }

    public long getRemainingQuantity() {
        return remainingQuantity;
    }

    public long getCreationTimeNs() {
        return creationTimeNs;
    }

    public long getLastUpdateTimeNs() {
        return lastUpdateTimeNs;
    }

    public void update(
            boolean buy,
            long priceTicks,
            long quantity,
            long timestampNs) {

        this.buy = buy;
        this.priceTicks = priceTicks;
        this.remainingQuantity = quantity;
        this.lastUpdateTimeNs = timestampNs;
    }

    public void setRemainingQuantity(long quantity) {
        this.remainingQuantity = quantity;
    }
}
