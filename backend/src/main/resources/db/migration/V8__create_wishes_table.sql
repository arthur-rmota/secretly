CREATE TABLE wishes (
    id UUID PRIMARY KEY,

    participant_id UUID NOT NULL,

    name VARCHAR(120) NOT NULL,

    description VARCHAR(1000),

    image_key VARCHAR(255),

    created_at TIMESTAMP WITH TIME ZONE NOT NULL,

    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,

    CONSTRAINT fk_wishes_participant
        FOREIGN KEY (participant_id)
        REFERENCES participants(id)
        ON DELETE CASCADE,

    CONSTRAINT ck_wishes_name
        CHECK (LENGTH(TRIM(name)) > 0)
);

CREATE INDEX idx_wishes_participant_id
    ON wishes(participant_id);