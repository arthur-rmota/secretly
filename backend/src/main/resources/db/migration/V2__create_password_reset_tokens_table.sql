CREATE TABLE password_reset_tokens (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,

    CONSTRAINT fk_password_reset_tokens_user
        FOREIGN KEY (user_id)
        REFERENCES users(id)
        ON DELETE CASCADE,

    CONSTRAINT uk_password_reset_tokens_hash
        UNIQUE (token_hash),

    CONSTRAINT uk_password_reset_tokens_user
        UNIQUE (user_id)
);

CREATE INDEX idx_password_reset_tokens_expires_at
    ON password_reset_tokens(expires_at);