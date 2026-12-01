package com.reddit.notification.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

import com.reddit.notification.event.Topics;

/**
 * Declares every topic this service produces or consumes (creation is idempotent),
 * and retries failed consumer records 3 times before skipping them.
 */
@Configuration
public class KafkaConfig {

    @Bean
    NewTopic userRegisteredTopic() {
        return topic(Topics.USER_REGISTERED);
    }

    @Bean
    NewTopic commentCreatedTopic() {
        return topic(Topics.COMMENT_CREATED);
    }

    @Bean
    DefaultErrorHandler errorHandler() {
        return new DefaultErrorHandler(new FixedBackOff(1000L, 3));
    }

    private static NewTopic topic(String name) {
        return TopicBuilder.name(name).partitions(3).replicas(1).build();
    }
}
