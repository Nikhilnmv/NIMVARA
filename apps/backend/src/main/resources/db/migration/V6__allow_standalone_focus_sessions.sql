ALTER TABLE focus_sessions
    DROP CONSTRAINT IF EXISTS chk_focus_sessions_context;

ALTER TABLE focus_sessions
    ADD CONSTRAINT chk_focus_sessions_context CHECK (
        (context_type = 'STANDALONE'
            AND workspace_module_id IS NULL
            AND course_enrollment_id IS NULL
            AND course_lesson_id IS NULL)
        OR
        (context_type = 'WORKSPACE'
            AND workspace_module_id IS NOT NULL
            AND course_enrollment_id IS NULL)
        OR
        (context_type = 'COURSE'
            AND workspace_module_id IS NULL
            AND course_enrollment_id IS NOT NULL)
    );
