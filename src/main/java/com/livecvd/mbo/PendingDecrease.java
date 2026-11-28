
package com.livecvd.mbo;

public class PendingDecrease {

    private final String orderId;

    // true = Passive Bid, false = Passive Ask
    private final boolean passiveBuy;

    private final long priceTicks;

    private final int originalDecrease;
    private int remainingDecrease;

    private final long decreaseTimeNs;
    private final long eventSerial;

    private final long orderCreationTimeNs;

    private final long confirmationDeadlineNs;

    private boolean completed;

    public PendingDecrease(
            String orderId,
            boolean passiveBuy,
            long priceTicks,
            int decreaseQuantity,
            long decreaseTimeNs,
            long eventSerial,
            long orderCreationTimeNs,
            long confirmationWindowNs) {

        if (orderId == null || orderId.isBlank()) {
            throw new IllegalArgumentException("Invalid order ID");
        }

        if (priceTicks <= 0) {
            throw new IllegalArgumentException("Invalid price");
        }

        if (decreaseQuantity <= 0) {
            throw new IllegalArgumentException("Invalid decrease quantity");
        }

        if (decreaseTimeNs < orderCreationTimeNs) {
            throw new IllegalArgumentException("Invalid order timestamps");
        }

        if (confirmationWindowNs <= 0) {
            throw new IllegalArgumentException("Invalid confirmation window");
        }

        this.orderId = orderId;
        this.passiveBuy = passiveBuy;
        this.priceTicks = priceTicks;

        this.originalDecrease = decreaseQuantity;
        this.remainingDecrease = decreaseQuantity;

        this.decreaseTimeNs = decreaseTimeNs;
        this.eventSerial = eventSerial;

        this.orderCreationTimeNs = orderCreationTimeNs;

        if (Long.MAX_VALUE - decreaseTimeNs < confirmationWindowNs) {
            this.confirmationDeadlineNs = Long.MAX_VALUE;
        } else {
            this.confirmationDeadlineNs =
                    decreaseTimeNs + confirmationWindowNs;
        }
    }

    public String getOrderId() {
        return orderId;
    }

    public boolean isPassiveBuy() {
        return passiveBuy;
    }

    public long getPriceTicks() {
        return priceTicks;
    }

    public int getOriginalDecrease() {
        return originalDecrease;
    }

    public synchronized int getRemainingDecrease() {
        return remainingDecrease;
    }

    public long getDecreaseTimeNs() {
        return decreaseTimeNs;
    }

    public long getEventSerial() {
        return eventSerial;
    }

    public long getOrderCreationTimeNs() {
        return orderCreationTimeNs;
    }

    public long getConfirmationDeadlineNs() {
        return confirmationDeadlineNs;
    }

    public synchronized int confirm(int matchedVolume) {

        if (completed || matchedVolume <= 0) {
            return 0;
        }

        int confirmed = Math.min(matchedVolume, remainingDecrease);

        remainingDecrease -= confirmed;

        if (remainingDecrease == 0) {
            completed = true;
        }

        return confirmed;
    }

    public synchronized boolean isCompleted() {
        return completed;
    }

    public synchronized boolean isExpired(long currentTimeNs) {
        return currentTimeNs > confirmationDeadlineNs;
    }

    public synchronized int getConfirmedVolume() {
        return originalDecrease - remainingDecrease;
    }
}
