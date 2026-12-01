package com.reddit.content.post;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.reddit.content.subreddit.Subreddit;

@Repository
public interface PostRepository extends JpaRepository<Post, Long> {

    List<Post> findAllBySubreddit(Subreddit subreddit);

    List<Post> findByAuthorUsername(String authorUsername);

    /** Atomic increment, safe when several vote events are processed concurrently. */
    @Modifying(clearAutomatically = true)
    @Query("update Post p set p.voteCount = p.voteCount + :delta where p.postId = :postId")
    int addToVoteCount(@Param("postId") Long postId, @Param("delta") int delta);
}
