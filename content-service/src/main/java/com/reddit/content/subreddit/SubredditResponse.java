package com.reddit.content.subreddit;

import java.time.Instant;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class SubredditResponse {
    private Long subredditId;
    private String name;
    private String description;
    private Long userId;
    private Instant createdDate;
}
