package com.retail.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class EnrichmentTopicsConfig {

    @Bean
    public NewTopic productCreatedTopic() {
        return TopicBuilder.name(KafkaTopics.PRODUCT_CREATED)
                .partitions(3)
                .replicas(1)
                .build();
    }

    @Bean
    public NewTopic productUpdatedTopic() {
        return TopicBuilder.name(KafkaTopics.PRODUCT_UPDATED)
                .partitions(3)
                .replicas(1)
                .build();
    }
}
