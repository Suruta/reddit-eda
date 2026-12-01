package com.reddit.content.event;

import java.time.Instant;
import java.util.UUID;

public record PostCreatedEvent(UUID eventId, Long postId, Long authorId, Instant occurredAt) {
}
