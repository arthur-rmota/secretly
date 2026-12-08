CREATE TABLE events (
    id UUID PRIMARY KEY,
    host_id UUID NOT NULL,
    name VARCHAR(120) NOT NULL,
    description VARCHAR(1000),
    exchange_date DATE,
    cover_image_key VARCHAR(500),
    budget_min NUMERIC(12, 2),
    budget_max NUMERIC(12, 2),
    status VARCHAR(30) NOT NULL DEFAULT 'OPEN',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,

    CONSTRAINT fk_events_host
        FOREIGN KEY (host_id) REFERENCES users(id),

    CONSTRAINT ck_events_name
        CHECK (LENGTH(TRIM(name)) > 0),

    CONSTRAINT ck_events_budget_min
        CHECK (budget_min >= 0),

    CONSTRAINT ck_events_budget_max
        CHECK (budget_max >= 0),

    CONSTRAINT ck_events_budget_range
        CHECK (budget_max >= budget_min),

    CONSTRAINT ck_events_status
        CHECK (status IN (
            'OPEN',
            'REGISTRATION_CLOSED',
            'DRAWN',
            'CLOSED'
        ))
);

CREATE INDEX idx_events_host_id
    ON events(host_id);