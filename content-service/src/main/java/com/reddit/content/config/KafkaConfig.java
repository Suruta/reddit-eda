package com.reddit.content.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

import com.reddit.content.event.Topics;

/**
 * Declares every topic this service produces or consumes (creation is idempotent),
 * and retries failed consumer records 3 times before skipping them.
 */
@Configuration
public class KafkaConfig {

    @Bean
    NewTopic postCreatedTopic() {
        return topic(Topics.POST_CREATED);
    }

    @Bean
    NewTopic commentCreatedTopic() {
        return topic(Topics.COMMENT_CREATED);
    }

    @Bean
    NewTopic voteCastTopic() {
        return topic(Topics.VOTE_CAST);
    }

    @Bean
    DefaultErrorHandler errorHandler() {
        return new DefaultErrorHandler(new FixedBackOff(1000L, 3));
    }

    private static NewTopic topic(String name) {
        return TopicBuilder.name(name).partitions(3).replicas(1).build();
    }
}
