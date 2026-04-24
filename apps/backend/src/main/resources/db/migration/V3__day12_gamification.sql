-- Day 12 Migration: Gamification Hardening

-- Update challenges to support structured types and repeatability
ALTER TABLE challenges 
ADD COLUMN rule_parameters VARCHAR(1000),
ADD COLUMN repeatable BOOLEAN NOT NULL DEFAULT FALSE;

-- Update challenge_completions for true idempotency based on keys
ALTER TABLE challenge_completions 
DROP CONSTRAINT IF EXISTS uq_challenge_completions_challenge_user;

ALTER TABLE challenge_completions
ADD COLUMN completion_key VARCHAR(255);

-- Pre-populate the completion key for existing completion rows (if any)
UPDATE challenge_completions 
SET completion_key = 'LEGACY_COMPLETION'
WHERE completion_key IS NULL;

ALTER TABLE challenge_completions
ALTER COLUMN completion_key SET NOT NULL;

-- New uniqueness based on user + challenge + completion window/key
ALTER TABLE challenge_completions 
ADD CONSTRAINT uq_challenge_completions_key UNIQUE (challenge_id, user_id, completion_key);
