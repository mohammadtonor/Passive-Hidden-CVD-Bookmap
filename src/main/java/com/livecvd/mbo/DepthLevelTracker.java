package com.livecvd.mbo;

import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

public final class DepthLevelTracker {

    private final Map<Long, Long> bidLevels = new HashMap<>();
    private final Map<Long, Long> askLevels = new HashMap<>();

    private final Map<String, OrderData> orders = new HashMap<>();

    private void addLevelVolume(
            Map<Long, Long> levels,
            long priceTicks,
            long quantity) {

        if (quantity <= 0) {
            return;
        }

        levels.merge(
                priceTicks,
                quantity,
                Math::addExact
        );
    }

    private void removeLevelVolume(
            Map<Long, Long> levels,
            long priceTicks,
            long quantity) {

        if (quantity <= 0) {
            return;
        }

        Long current = levels.get(priceTicks);

        if (current == null) {
            return;
        }

        if (quantity >= current) {
            levels.remove(priceTicks);
        } else {
            levels.put(
                    priceTicks,
                    current - quantity
            );
        }
    }

    public synchronized void addOrder(OrderData order) {

        if (order == null ||
                order.getPriceTicks() <= 0 ||
                order.getRemainingQuantity() <= 0) {
            return;
        }

        String orderId = order.getOrderId();

        if (orderId == null || orders.containsKey(orderId)) {
            return;
        }

        OrderData depthOrder = new OrderData(
                order.getOrderId(),
                order.isBuy(),
                order.getPriceTicks(),
                order.getRemainingQuantity(),
                order.getCreationTimeNs()
        );

        orders.put(orderId, depthOrder);

        Map<Long, Long> levels = order.isBuy()
                ? bidLevels
                : askLevels;

        addLevelVolume(
                levels,
                order.getPriceTicks(),
                order.getRemainingQuantity()
        );
    }

    public synchronized OrderData removeOrder(String orderId) {

        if (orderId == null) {
            return null;
        }

        OrderData order = orders.remove(orderId);

        if (order == null) {
            return null;
        }

        Map<Long, Long> levels = order.isBuy()
                ? bidLevels
                : askLevels;

        removeLevelVolume(
                levels,
                order.getPriceTicks(),
                order.getRemainingQuantity()
        );

        return order;
    }

    public synchronized boolean replaceOrder(
            String orderId,
            boolean newBuy,
            long newPriceTicks,
            long newQuantity,
            long timestampNs) {

        if (orderId == null ||
                newPriceTicks <= 0 ||
                newQuantity < 0) {
            return false;
        }

        OrderData order = orders.get(orderId);

        if (order == null) {
            return false;
        }

        // Remove old volume from its previous level
        Map<Long, Long> oldLevels = order.isBuy()
                ? bidLevels
                : askLevels;

        removeLevelVolume(
                oldLevels,
                order.getPriceTicks(),
                order.getRemainingQuantity()
        );

        // Update order state
        order.update(
                newBuy,
                newPriceTicks,
                newQuantity,
                timestampNs
        );

        // Remove fully depleted order
        if (newQuantity == 0) {
            orders.remove(orderId);
            return true;
        }

        // Add new volume to its new level
        Map<Long, Long> newLevels = newBuy
                ? bidLevels
                : askLevels;

        addLevelVolume(
                newLevels,
                newPriceTicks,
                newQuantity
        );

        return true;
    }

    public synchronized long getBestBidPrice() {
        return bidLevels.keySet()
                .stream()
                .mapToLong(Long::longValue)
                .max()
                .orElse(0L);
    }

    public synchronized long getBestAskPrice() {
        return askLevels.keySet()
                .stream()
                .mapToLong(Long::longValue)
                .min()
                .orElse(0L);
    }

    public synchronized long getBestBidSize() {
        return bidLevels.getOrDefault(
                getBestBidPrice(),
                0L
        );
    }

    public synchronized long getBestAskSize() {
        return askLevels.getOrDefault(
                getBestAskPrice(),
                0L
        );
    }

    public synchronized long getLevelVolume(
            boolean isBid,
            long priceTicks) {

        Map<Long, Long> levels = isBid
                ? bidLevels
                : askLevels;

        return levels.getOrDefault(priceTicks, 0L);
    }

    public synchronized void clear() {
        orders.clear();
        bidLevels.clear();
        askLevels.clear();
    }

    public synchronized int getOrderCount() {
        return orders.size();
    }



}