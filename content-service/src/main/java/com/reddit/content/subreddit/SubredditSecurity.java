package com.reddit.content.subreddit;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

@Component("subredditSecurity")
@RequiredArgsConstructor
public class SubredditSecurity {

    private final SubredditRepository subredditRepository;

    @Transactional(readOnly = true)
    public boolean isOwner(Long subredditId, String username) {
        return subredditRepository.findById(subredditId)
                .map(s -> username.equals(s.getOwnerUsername()))
                .orElse(false);
    }
}
