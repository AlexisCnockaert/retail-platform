package com.retail.stock;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.retail.config.KafkaTopics;
import com.retail.order.OrderEvent;
import com.retail.order.OrderLineItem;
import com.retail.order.OrderService;
import com.retail.support.AbstractIntegrationTest;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Properties;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class StockKafkaIntegrationTest extends AbstractIntegrationTest {

    @MockitoBean
    private StockService stockService;

    @MockitoBean
    private OrderService orderService;

    @Autowired
    private StockEventConsumer stockEventConsumer;

    @Test
    void publishesStockUpdatedJsonToKafka() throws Exception {
        try (KafkaConsumer<String, String> consumer = newConsumer()) {
            consumer.subscribe(List.of(KafkaTopics.STOCK_UPDATED));

            OrderEvent event = new OrderEvent(
                    "order-1",
                    "customer-1",
                    List.of(new OrderLineItem("product-1", "SKU-1", 2,
                            BigDecimal.valueOf(10))),
                    BigDecimal.valueOf(20),
                    Instant.now());

            stockEventConsumer.onOrderPlaced(event, 0, 1);

            JsonNode payload = null;
            long deadline = System.nanoTime() + Duration.ofSeconds(15).toNanos();
            while (System.nanoTime() < deadline && payload == null) {
                for (ConsumerRecord<String, String> record :
                        consumer.poll(Duration.ofMillis(500))) {
                    JsonNode candidate =
                            new ObjectMapper().readTree(record.value());
                    if ("product-1".equals(candidate.path("productId").asText())) {
                        payload = candidate;
                        break;
                    }
                }
            }

            assertThat(payload).isNotNull();
            assertThat(payload.path("productId").asText()).isEqualTo("product-1");
            assertThat(payload.path("sku").asText()).isEqualTo("SKU-1");
            assertThat(payload.path("quantityChanged").asInt()).isEqualTo(2);
            assertThat(payload.path("reason").asText()).isEqualTo("ORDER");
            assertThat(payload.path("occurredAt").isTextual()).isTrue();
        }
    }

    private KafkaConsumer<String, String> newConsumer() {
        Properties properties = new Properties();
        properties.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG,
                kafka.getBootstrapServers());
        properties.put(ConsumerConfig.GROUP_ID_CONFIG,
                "stock-kafka-test-" + UUID.randomUUID());
        properties.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG,
                StringDeserializer.class);
        properties.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG,
                StringDeserializer.class);
        properties.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        return new KafkaConsumer<>(properties);
    }
}
