CREATE TABLE tokens (
    token_id    BIGSERIAL PRIMARY KEY,
    token       VARCHAR(255) NOT NULL UNIQUE,
    expiry_date TIMESTAMP,
    user_id     BIGINT,
    CONSTRAINT fk_tokens_user FOREIGN KEY (user_id) REFERENCES users(user_id)
);
