package com.reddit.vote.vote;

import java.util.Arrays;

import com.reddit.vote.exception.SpringRedditException;

public enum VoteType {
    UPVOTE(1), DOWNVOTE(-1);

    private final int direction;

    VoteType(int direction) {
        this.direction = direction;
    }

    public int getDirection() {
        return direction;
    }

    public static VoteType lookup(Integer direction) {
        return Arrays.stream(values())
                .filter(value -> value.direction == direction)
                .findAny()
                .orElseThrow(() -> new SpringRedditException("Vote not found"));
    }
}
