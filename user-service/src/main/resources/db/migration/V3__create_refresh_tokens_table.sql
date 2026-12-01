CREATE TABLE refresh_tokens (
    refresh_token_id BIGSERIAL PRIMARY KEY,
    token            TEXT NOT NULL UNIQUE,
    created_date     TIMESTAMP NOT NULL,
    user_id          BIGINT NOT NULL,
    CONSTRAINT fk_refresh_tokens_user FOREIGN KEY (user_id) REFERENCES users(user_id)
);
