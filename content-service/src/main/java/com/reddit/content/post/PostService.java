package com.reddit.content.post;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.reddit.content.event.EventPublisher;
import com.reddit.content.event.PostCreatedEvent;
import com.reddit.content.event.Topics;
import com.reddit.content.exception.SpringRedditException;
import com.reddit.content.security.AuthUser;
import com.reddit.content.security.CurrentUser;
import com.reddit.content.subreddit.Subreddit;
import com.reddit.content.subreddit.SubredditRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class PostService {

    private final PostRepository postRepository;
    private final SubredditRepository subredditRepository;
    private final CurrentUser currentUser;
    private final EventPublisher eventPublisher;

    @Transactional
    public void createPost(PostRequest request) {
        AuthUser user = currentUser.get();
        Post post = new Post();
        apply(post, request);
        post.setAuthorId(user.userId());
        post.setAuthorUsername(user.username());
        post.setCreatedDate(Instant.now());
        postRepository.save(post);

        eventPublisher.publish(Topics.POST_CREATED, String.valueOf(post.getPostId()),
                new PostCreatedEvent(UUID.randomUUID(), post.getPostId(), post.getAuthorId(), Instant.now()));
    }

    @Transactional(readOnly = true)
    public List<PostResponse> getPosts() {
        return postRepository.findAll().stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public PostResponse getPostById(Long id) {
        return toResponse(find(id));
    }

    @Transactional
    public void updatePost(Long id, PostRequest request) {
        Post post = find(id);
        apply(post, request);
        postRepository.save(post);
    }

    @Transactional
    public void deletePost(Long id) {
        postRepository.delete(find(id));
    }

    @Transactional(readOnly = true)
    public List<PostResponse> getPostsBySubredditId(Long subredditId) {
        Subreddit subreddit = subredditRepository.findById(subredditId)
                .orElseThrow(() -> new SpringRedditException("Subreddit not found"));
        return postRepository.findAllBySubreddit(subreddit).stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<PostResponse> getPostsByUsername(String username) {
        return postRepository.findByAuthorUsername(username).stream().map(this::toResponse).toList();
    }

    private void apply(Post post, PostRequest request) {
        Subreddit subreddit = subredditRepository.findByName(request.getSubredditName())
                .orElseThrow(() -> new SpringRedditException("Subreddit not found"));
        post.setPostName(request.getPostName());
        post.setUrl(request.getUrl());
        post.setDescription(request.getDescription());
        post.setSubreddit(subreddit);
    }

    private Post find(Long id) {
        return postRepository.findById(id)
                .orElseThrow(() -> new SpringRedditException("Post not found"));
    }

    private PostResponse toResponse(Post post) {
        return PostResponse.builder()
                .postId(post.getPostId())
                .postName(post.getPostName())
                .url(post.getUrl())
                .description(post.getDescription())
                .voteCount(post.getVoteCount())
                .userId(post.getAuthorId())
                .username(post.getAuthorUsername())
                .subredditId(post.getSubreddit() != null ? post.getSubreddit().getSubredditId() : null)
                .subredditName(post.getSubreddit() != null ? post.getSubreddit().getName() : null)
                .createdDate(post.getCreatedDate())
                .build();
    }
}
