ALTER TABLE participants
ADD COLUMN access_token_hash VARCHAR(64);

ALTER TABLE participants
ADD CONSTRAINT uk_participants_access_token_hash
UNIQUE (access_token_hash);