package com.reddit.vote.vote;

import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.reddit.vote.event.EventPublisher;
import com.reddit.vote.event.Topics;
import com.reddit.vote.event.VoteCastEvent;
import com.reddit.vote.exception.SpringRedditException;
import com.reddit.vote.knownpost.KnownPostRepository;
import com.reddit.vote.security.AuthUser;
import com.reddit.vote.security.CurrentUser;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class VoteService {

    private final VoteRepository voteRepository;
    private final KnownPostRepository knownPosts;
    private final CurrentUser currentUser;
    private final EventPublisher eventPublisher;

    @Transactional
    public void vote(VoteRequest request) {
        Long postId = request.getPostId();
        VoteType voteType = request.getVoteType();
        if (postId == null || voteType == null) {
            throw new SpringRedditException("postId and voteType are required");
        }
        if (!knownPosts.existsById(postId)) {
            throw new SpringRedditException("Post not found with id: " + postId);
        }

        AuthUser user = currentUser.get();
        int delta = voteType.getDirection();

        Vote vote = voteRepository.findByPostIdAndUserId(postId, user.userId()).orElse(null);
        if (vote == null) {
            vote = new Vote();
            vote.setPostId(postId);
            vote.setUserId(user.userId());
        } else if (vote.getVoteType() == voteType) {
            throw new SpringRedditException("You have already " + voteType + "'d for this post");
        } else {
            delta *= 2; // switching up <-> down swings the score by 2
        }
        vote.setVoteType(voteType);
        voteRepository.save(vote);

        // content-service applies the delta to the post's vote_count
        eventPublisher.publish(Topics.VOTE_CAST, String.valueOf(postId),
                new VoteCastEvent(UUID.randomUUID(), postId, user.userId(), voteType.name(), delta, Instant.now()));
    }
}
