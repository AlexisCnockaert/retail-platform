package com.retail.notification;

public record StockUpdatedEvent(
        String productId,
        String sku,
        int quantityChanged,
        String reason,
        String occurredAt
) {}