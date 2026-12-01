-- local copy of the contact data of every registered user, filled from user.registered events
CREATE TABLE user_contacts (
    user_id  BIGINT PRIMARY KEY,
    username VARCHAR(255) NOT NULL,
    email    VARCHAR(255) NOT NULL
);

-- log of every notification sent; event_id makes processing idempotent
CREATE TABLE notifications (
    id                BIGSERIAL PRIMARY KEY,
    event_id          UUID NOT NULL UNIQUE,
    recipient_user_id BIGINT NOT NULL,
    type              VARCHAR(32) NOT NULL,
    subject           VARCHAR(255) NOT NULL,
    status            VARCHAR(16) NOT NULL,
    created_at        TIMESTAMP NOT NULL
);
