CREATE TABLE participants (
    id UUID PRIMARY KEY,
    event_id UUID NOT NULL,
    user_id UUID,
    name VARCHAR(120) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,

    CONSTRAINT fk_participants_event
        FOREIGN KEY (event_id) REFERENCES events(id)
        ON DELETE CASCADE,

    CONSTRAINT fk_participants_user
        FOREIGN KEY (user_id) REFERENCES users(id),

    CONSTRAINT uk_participants_event_user
        UNIQUE (event_id, user_id),

    CONSTRAINT ck_participants_name
        CHECK (LENGTH(TRIM(name)) > 0)
);

CREATE INDEX idx_participants_user_id
    ON participants(user_id);