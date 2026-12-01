CREATE TABLE subreddits (
    subreddit_id BIGSERIAL PRIMARY KEY,
    name         VARCHAR(255) UNIQUE,
    description  TEXT,
    created_date TIMESTAMP,
    owner_id     BIGINT,
    owner_username VARCHAR(255)
);

CREATE TABLE posts (
    post_id         BIGSERIAL PRIMARY KEY,
    post_name       VARCHAR(255) UNIQUE,
    url             VARCHAR(255),
    description     TEXT,
    vote_count      INTEGER NOT NULL DEFAULT 0,
    author_id       BIGINT,
    author_username VARCHAR(255),
    created_date    TIMESTAMP,
    subreddit_id    BIGINT,
    CONSTRAINT fk_posts_subreddit FOREIGN KEY (subreddit_id) REFERENCES subreddits(subreddit_id)
);

CREATE TABLE comments (
    comment_id      BIGSERIAL PRIMARY KEY,
    text            TEXT NOT NULL,
    created_date    TIMESTAMP,
    post_id         BIGINT,
    author_id       BIGINT,
    author_username VARCHAR(255),
    CONSTRAINT fk_comments_post FOREIGN KEY (post_id) REFERENCES posts(post_id)
);

-- ids of events already applied, so a redelivered Kafka message is ignored
CREATE TABLE processed_events (
    event_id     UUID PRIMARY KEY,
    processed_at TIMESTAMP NOT NULL
);
