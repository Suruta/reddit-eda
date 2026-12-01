package com.reddit.notification.event;

import java.time.Instant;
import java.util.UUID;

public record CommentCreatedEvent(UUID eventId, Long commentId, Long postId, String postName,
                                  Long postAuthorId, Long commenterId, String commenterUsername,
                                  Instant occurredAt) {
}
