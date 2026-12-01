package com.reddit.notification.event;

/** Kafka topic names used across the system. */
public final class Topics {

    public static final String USER_REGISTERED = "user.registered";
    public static final String POST_CREATED = "post.created";
    public static final String COMMENT_CREATED = "comment.created";
    public static final String VOTE_CAST = "vote.cast";

    private Topics() {
    }
}
