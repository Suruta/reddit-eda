package com.reddit.content.post;

import java.time.Instant;

import com.reddit.content.subreddit.Subreddit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "posts")
public class Post {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long postId;

    private String postName;
    private String url;

    @Column(columnDefinition = "TEXT")
    private String description;

    /** Maintained by the vote.cast consumer; this service never counts votes itself. */
    private Integer voteCount = 0;

    /** id and name of the author (copied from the JWT, no users table here). */
    private Long authorId;
    private String authorUsername;

    private Instant createdDate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "subreddit_id")
    private Subreddit subreddit;
}
