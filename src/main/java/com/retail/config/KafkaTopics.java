package com.retail.config;


public final class KafkaTopics {

    private KafkaTopics() {}

    public static final String ORDER_PLACED   = "order.placed";
    public static final String STOCK_UPDATED  = "stock.updated";
    public static final String PRODUCT_CREATED = "product.created";
    public static final String PRODUCT_UPDATED = "product.updated";
}
