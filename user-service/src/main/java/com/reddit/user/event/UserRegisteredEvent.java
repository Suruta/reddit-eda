package com.reddit.user.event;

import java.time.Instant;
import java.util.UUID;

public record UserRegisteredEvent(UUID eventId, Long userId, String username,
                                  String email, String activationLink, Instant occurredAt) {
}
