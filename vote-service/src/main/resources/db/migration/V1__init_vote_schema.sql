-- local copy of "which posts exist", filled from post.created events
CREATE TABLE known_posts (
    post_id BIGINT PRIMARY KEY
);

CREATE TABLE votes (
    vote_id   BIGSERIAL PRIMARY KEY,
    post_id   BIGINT NOT NULL,
    user_id   BIGINT NOT NULL,
    vote_type VARCHAR(16) NOT NULL,
    CONSTRAINT uq_votes_post_user UNIQUE (post_id, user_id)
);
