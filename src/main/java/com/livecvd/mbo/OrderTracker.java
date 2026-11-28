
package com.livecvd.mbo;

import java.util.HashMap;
import java.util.Map;

public class OrderTracker {

    private final Map<String, OrderData> orders = new HashMap<>();

    // Register new MBO order
    public synchronized void addOrder(OrderData order) {

        if (order == null || order.getOrderId() == null) {
            return;
        }

        orders.put(order.getOrderId(), order);
    }

    // Find order by ID
    public synchronized OrderData getOrder(String orderId) {

        if (orderId == null) {
            return null;
        }

        return orders.get(orderId);
    }

    // Update order and detect a possible passive decrease
    public synchronized PendingDecrease updateOrderAndDetectDecrease(
            String orderId,
            boolean buy,
            long newPriceTicks,
            long newQuantity,
            long timestampNs,
            long eventSerial,
            long confirmationWindowNs) {

        if (orderId == null || newQuantity < 0) {
            return null;
        }

        OrderData order = orders.get(orderId);

        if (order == null) {
            return null;
        }

        long oldQuantity = order.getRemainingQuantity();
        long oldPriceTicks = order.getPriceTicks();
        boolean oldBuy = order.isBuy();

        PendingDecrease pending = null;

        // Any quantity reduction creates a pending decrease.
       // The previous order side and price are used for matching.
        if (newQuantity < oldQuantity) {

            long decrease = oldQuantity - newQuantity;

            try {
                int decreaseQuantity = Math.toIntExact(decrease);

                pending = new PendingDecrease(
                        orderId,
                        oldBuy,
                        oldPriceTicks,
                        decreaseQuantity,
                        timestampNs,
                        eventSerial,
                        order.getCreationTimeNs(),
                        confirmationWindowNs
                );

            } catch (ArithmeticException ex) {
                System.err.println(
                        "[LiveCVD] Decrease quantity exceeds supported range: "
                                + orderId
                );
            }
        }

        // Always update the current order state
        order.update(
                buy,
                newPriceTicks,
                newQuantity,
                timestampNs
        );

        return pending;
    }

    // Existing update method
    public synchronized boolean updateOrder(
            String orderId,
            boolean buy,
            long priceTicks,
            long quantity,
            long timestamp) {

        OrderData order = orders.get(orderId);

        if (order == null) {
            return false;
        }

        order.update(buy, priceTicks, quantity, timestamp);

        return true;
    }

    // Remove order
    public synchronized OrderData removeOrder(String orderId) {

        if (orderId == null) {
            return null;
        }

        return orders.remove(orderId);
    }

    // Get number of active orders
    public synchronized int getOrderCount() {
        return orders.size();
    }

    // Clear all orders
    public synchronized void clear() {
        orders.clear();
    }
}
