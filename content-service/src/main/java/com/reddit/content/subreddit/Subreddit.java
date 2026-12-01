package com.reddit.content.subreddit;

import java.time.Instant;
import java.util.List;

import com.reddit.content.post.Post;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "subreddits")
public class Subreddit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long subredditId;

    private String name;
    private String description;
    private Instant createdDate;

    /** id and name of the user who created it (copied from the JWT, no users table here). */
    private Long ownerId;
    private String ownerUsername;

    @OneToMany(mappedBy = "subreddit", fetch = FetchType.LAZY, cascade = CascadeType.REMOVE)
    private List<Post> posts;
}
