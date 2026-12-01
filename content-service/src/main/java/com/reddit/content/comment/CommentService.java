package com.reddit.content.comment;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.reddit.content.event.CommentCreatedEvent;
import com.reddit.content.event.EventPublisher;
import com.reddit.content.event.Topics;
import com.reddit.content.exception.SpringRedditException;
import com.reddit.content.post.Post;
import com.reddit.content.post.PostRepository;
import com.reddit.content.security.AuthUser;
import com.reddit.content.security.CurrentUser;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class CommentService {

    private final CommentRepository commentRepository;
    private final PostRepository postRepository;
    private final CurrentUser currentUser;
    private final EventPublisher eventPublisher;

    @Transactional
    public void createComment(CommentRequest request) {
        Post post = postRepository.findById(request.getPostId())
                .orElseThrow(() -> new SpringRedditException("Post not found"));
        AuthUser user = currentUser.get();

        Comment comment = new Comment();
        comment.setText(request.getText());
        comment.setPost(post);
        comment.setAuthorId(user.userId());
        comment.setAuthorUsername(user.username());
        comment.setCreatedDate(Instant.now());
        commentRepository.save(comment);

        // notification-service turns this event into an e-mail to the post author
        eventPublisher.publish(Topics.COMMENT_CREATED, String.valueOf(post.getPostId()),
                new CommentCreatedEvent(UUID.randomUUID(), comment.getCommentId(), post.getPostId(),
                        post.getPostName(), post.getAuthorId(), user.userId(), user.username(), Instant.now()));
    }

    @Transactional(readOnly = true)
    public List<CommentResponse> getCommentsForPost(Long postId) {
        Post post = postRepository.findById(postId)
                .orElseThrow(() -> new SpringRedditException("Post not found"));
        return commentRepository.findByPost(post).stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<CommentResponse> getCommentsByUsername(String username) {
        return commentRepository.findAllByAuthorUsername(username).stream().map(this::toResponse).toList();
    }

    private CommentResponse toResponse(Comment comment) {
        return CommentResponse.builder()
                .commentId(comment.getCommentId())
                .text(comment.getText())
                .postId(comment.getPost() != null ? comment.getPost().getPostId() : null)
                .postName(comment.getPost() != null ? comment.getPost().getPostName() : null)
                .userId(comment.getAuthorId())
                .username(comment.getAuthorUsername())
                .createdDate(comment.getCreatedDate())
                .build();
    }
}
