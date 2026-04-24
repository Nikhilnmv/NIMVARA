ALTER TABLE session_reports
    ADD COLUMN report_source VARCHAR(50);

UPDATE session_reports
SET report_source = 'MANUAL'
WHERE report_source IS NULL;

ALTER TABLE session_reports
    ALTER COLUMN report_source SET NOT NULL;

ALTER TABLE session_reports
    ALTER COLUMN report_source SET DEFAULT 'MANUAL';

ALTER TABLE session_reports
    ADD COLUMN summary_text TEXT;

UPDATE session_reports
SET summary_text = COALESCE(summary_text, 'Manual focus session tracked natively in backend.')
WHERE summary_text IS NULL;
