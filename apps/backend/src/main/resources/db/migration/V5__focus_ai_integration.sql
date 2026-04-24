ALTER TABLE focus_sessions
    ADD COLUMN IF NOT EXISTS finalization_error TEXT;
