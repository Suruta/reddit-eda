package com.reddit.content.event;

import java.time.Instant;
import java.util.UUID;

public record VoteCastEvent(UUID eventId, Long postId, Long userId,
                            String voteType, int delta, Instant occurredAt) {
}
