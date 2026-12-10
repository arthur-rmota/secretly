ALTER TABLE participants
    ADD CONSTRAINT uq_participants_event_id_id
    UNIQUE (event_id, id);

CREATE TABLE draw_results (
    id UUID PRIMARY KEY,
    event_id UUID NOT NULL,
    giver_id UUID NOT NULL,
    receiver_id UUID NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,

    CONSTRAINT fk_draw_results_event
        FOREIGN KEY (event_id)
        REFERENCES events(id),

    CONSTRAINT fk_draw_results_giver
        FOREIGN KEY (event_id, giver_id)
        REFERENCES participants(event_id, id),

    CONSTRAINT fk_draw_results_receiver
        FOREIGN KEY (event_id, receiver_id)
        REFERENCES participants(event_id, id),

    CONSTRAINT uq_draw_results_giver
        UNIQUE (event_id, giver_id),

    CONSTRAINT uq_draw_results_receiver
        UNIQUE (event_id, receiver_id),

    CONSTRAINT chk_draw_results_no_self
        CHECK (giver_id <> receiver_id)
);