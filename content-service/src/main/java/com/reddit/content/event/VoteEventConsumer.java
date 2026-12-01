package com.reddit.content.event;

import java.time.Instant;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.reddit.content.post.PostRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** Applies votes cast in vote-service to the post's vote_count. */
@Slf4j
@Component
@RequiredArgsConstructor
public class VoteEventConsumer {

    private final PostRepository postRepository;
    private final ProcessedEventRepository processedEvents;

    @KafkaListener(topics = Topics.VOTE_CAST, groupId = "content-service",
            properties = "spring.json.value.default.type=com.reddit.content.event.VoteCastEvent")
    @Transactional
    public void onVoteCast(VoteCastEvent event) {
        if (processedEvents.existsById(event.eventId())) {
            log.info("Duplicate vote event {} ignored", event.eventId());
            return;
        }
        int updated = postRepository.addToVoteCount(event.postId(), event.delta());
        if (updated == 0) {
            log.warn("Vote event {} refers to unknown post {}", event.eventId(), event.postId());
        }
        processedEvents.save(new ProcessedEvent(event.eventId(), Instant.now()));
    }
}
