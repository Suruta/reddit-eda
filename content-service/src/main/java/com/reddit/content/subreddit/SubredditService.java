package com.reddit.content.subreddit;

import java.time.Instant;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.reddit.content.exception.SpringRedditException;
import com.reddit.content.security.AuthUser;
import com.reddit.content.security.CurrentUser;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class SubredditService {

    private final SubredditRepository subredditRepository;
    private final CurrentUser currentUser;

    @Transactional
    public void createSubreddit(SubredditRequest request) {
        AuthUser user = currentUser.get();
        Subreddit subreddit = new Subreddit();
        apply(subreddit, request);
        subreddit.setOwnerId(user.userId());
        subreddit.setOwnerUsername(user.username());
        subreddit.setCreatedDate(Instant.now());
        subredditRepository.save(subreddit);
    }

    @Transactional(readOnly = true)
    public List<SubredditResponse> getSubreddits() {
        return subredditRepository.findAll().stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public SubredditResponse getSubredditById(Long id) {
        return toResponse(find(id));
    }

    @Transactional
    public void updateSubreddit(Long id, SubredditRequest request) {
        Subreddit subreddit = find(id);
        apply(subreddit, request);
        subredditRepository.save(subreddit);
    }

    @Transactional
    public void deleteSubreddit(Long id) {
        subredditRepository.delete(find(id));
    }

    private void apply(Subreddit subreddit, SubredditRequest request) {
        subreddit.setName(request.getName());
        subreddit.setDescription(request.getDescription());
    }

    private Subreddit find(Long id) {
        return subredditRepository.findById(id)
                .orElseThrow(() -> new SpringRedditException("Subreddit not found"));
    }

    private SubredditResponse toResponse(Subreddit subreddit) {
        return SubredditResponse.builder()
                .subredditId(subreddit.getSubredditId())
                .name(subreddit.getName())
                .description(subreddit.getDescription())
                .userId(subreddit.getOwnerId())
                .createdDate(subreddit.getCreatedDate())
                .build();
    }
}
