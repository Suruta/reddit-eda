package com.reddit.vote.knownpost;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import com.reddit.vote.event.PostCreatedEvent;
import com.reddit.vote.event.Topics;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** Remembers which posts exist, so votes can be validated without calling content-service. */
@Slf4j
@Component
@RequiredArgsConstructor
public class PostEventConsumer {

    private final KnownPostRepository knownPosts;

    @KafkaListener(topics = Topics.POST_CREATED, groupId = "vote-service",
            properties = "spring.json.value.default.type=com.reddit.vote.event.PostCreatedEvent")
    public void onPostCreated(PostCreatedEvent event) {
        knownPosts.save(new KnownPost(event.postId())); // idempotent: same id, same row
        log.info("Registered post {}", event.postId());
    }
}
