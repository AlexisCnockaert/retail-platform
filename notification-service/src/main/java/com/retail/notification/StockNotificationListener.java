package com.retail.notification;

import org.springframework.kafka.annotation.KafkaListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class StockNotificationListener {

    private static final Logger log = LoggerFactory.getLogger(StockNotificationListener.class);

    @KafkaListener(topics = "stock.updated")
    public void onStockUpdated(StockUpdatedEvent event) {
        log.info("Stock updated for product {}, sending notification...", event.productId());
    }
}