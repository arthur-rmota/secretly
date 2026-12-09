ALTER TABLE events
ADD COLUMN invite_code UUID NOT NULL DEFAULT gen_random_uuid();

ALTER TABLE events
ADD CONSTRAINT uk_events_invite_code UNIQUE (invite_code);  