package com.retail.notification;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.kafka.core.KafkaTemplate;
import org.testcontainers.containers.KafkaContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.time.Duration;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(properties = {
        "spring.cloud.config.enabled=false",
        "spring.kafka.consumer.group-id=notification-kafka-test",
        "spring.kafka.consumer.auto-offset-reset=earliest",
        "spring.kafka.consumer.key-deserializer=org.apache.kafka.common.serialization.StringDeserializer",
        "spring.kafka.consumer.value-deserializer=org.springframework.kafka.support.serializer.JsonDeserializer",
        "spring.kafka.consumer.properties.spring.json.trusted.packages=com.retail.notification",
        "spring.kafka.consumer.properties.spring.json.use.type.headers=false",
        "spring.kafka.consumer.properties.spring.json.value.default.type=com.retail.notification.StockUpdatedEvent"
})
class StockNotificationKafkaTest {

    @Container
    @ServiceConnection
    static final KafkaContainer kafka =
            new KafkaContainer(DockerImageName.parse("confluentinc/cp-kafka:7.8.0"));

    @MockitoSpyBean
    private StockNotificationListener listener;

    @Autowired
    private KafkaTemplate<String, String> kafkaTemplate;

    @Test
    void consumesIso8601OccurredAtAsString() throws Exception {
        String occurredAt = "2026-12-14T16:47:43.268Z";
        String payload = """
                {
                  "productId": "product-1",
                  "sku": "SKU-1",
                  "quantityChanged": 2,
                  "reason": "ORDER",
                  "occurredAt": "%s"
                }
                """.formatted(occurredAt);

        kafkaTemplate.send("stock.updated", "product-1", payload).get();

        verify(listener, timeout(Duration.ofSeconds(15).toMillis()).times(1))
                .onStockUpdated(argThat(event ->
                        "product-1".equals(event.productId())
                                && occurredAt.equals(event.occurredAt())));
    }
}
