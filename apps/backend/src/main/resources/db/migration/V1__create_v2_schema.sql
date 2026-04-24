-- Nimvara V2 schema baseline
-- Day 3 resets the old MVP Flyway chain and establishes the V2 persistence model.

-- ============================================================================
-- Identity and compliance
-- ============================================================================

CREATE TABLE users (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    email VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(50) NOT NULL,
    age INTEGER,
    jurisdiction VARCHAR(50) NOT NULL DEFAULT 'OTHER',
    parental_consent_approved BOOLEAN NOT NULL DEFAULT FALSE,
    points_balance INTEGER NOT NULL DEFAULT 0,
    email_verified BOOLEAN NOT NULL DEFAULT FALSE,
    enabled BOOLEAN NOT NULL DEFAULT FALSE,
    verification_sent_at TIMESTAMP,
    last_verification_resent_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_users_role ON users(role);

CREATE TABLE email_verification_tokens (
    id BIGSERIAL PRIMARY KEY,
    token VARCHAR(255) NOT NULL UNIQUE,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    expiry_date TIMESTAMP NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    verified_at TIMESTAMP,
    is_used BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE INDEX idx_email_verification_tokens_user_id ON email_verification_tokens(user_id);
CREATE INDEX idx_email_verification_tokens_expiry_date ON email_verification_tokens(expiry_date);

CREATE TABLE parental_consent_requests (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    parent_email VARCHAR(255) NOT NULL,
    token_hash VARCHAR(255) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMP NOT NULL,
    verified_at TIMESTAMP,
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING'
);

CREATE INDEX idx_parental_consent_requests_user_id ON parental_consent_requests(user_id);
CREATE INDEX idx_parental_consent_requests_status ON parental_consent_requests(status);
CREATE INDEX idx_parental_consent_requests_expires_at ON parental_consent_requests(expires_at);

-- ============================================================================
-- Workspace
-- ============================================================================

CREATE TABLE workspace_modules (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    title VARCHAR(255) NOT NULL,
    description VARCHAR(500),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_workspace_modules_user_id ON workspace_modules(user_id);
CREATE INDEX idx_workspace_modules_user_created_at ON workspace_modules(user_id, created_at);

CREATE TABLE workspace_notes (
    id BIGSERIAL PRIMARY KEY,
    workspace_module_id BIGINT NOT NULL REFERENCES workspace_modules(id) ON DELETE CASCADE,
    title VARCHAR(255) NOT NULL,
    content TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_workspace_notes_module_id ON workspace_notes(workspace_module_id);

CREATE TABLE workspace_files (
    id BIGSERIAL PRIMARY KEY,
    workspace_module_id BIGINT NOT NULL REFERENCES workspace_modules(id) ON DELETE CASCADE,
    title VARCHAR(255),
    original_file_name VARCHAR(255) NOT NULL,
    storage_path VARCHAR(500) NOT NULL,
    mime_type VARCHAR(100),
    file_size_bytes BIGINT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_workspace_files_module_id ON workspace_files(workspace_module_id);

CREATE TABLE workspace_tasks (
    id BIGSERIAL PRIMARY KEY,
    workspace_module_id BIGINT NOT NULL REFERENCES workspace_modules(id) ON DELETE CASCADE,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    due_date DATE,
    completed BOOLEAN NOT NULL DEFAULT FALSE,
    completed_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_workspace_tasks_module_id ON workspace_tasks(workspace_module_id);
CREATE INDEX idx_workspace_tasks_due_date ON workspace_tasks(due_date);
CREATE INDEX idx_workspace_tasks_completed ON workspace_tasks(completed);

CREATE TABLE workspace_assignments (
    id BIGSERIAL PRIMARY KEY,
    workspace_module_id BIGINT NOT NULL REFERENCES workspace_modules(id) ON DELETE CASCADE,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    due_at TIMESTAMP,
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    submission_path VARCHAR(500),
    submitted_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_workspace_assignments_module_id ON workspace_assignments(workspace_module_id);
CREATE INDEX idx_workspace_assignments_status ON workspace_assignments(status);

CREATE TABLE timetable_entries (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    start_at TIMESTAMP NOT NULL,
    end_at TIMESTAMP NOT NULL,
    entry_type VARCHAR(50) NOT NULL DEFAULT 'STUDY',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_timetable_entries_time_range CHECK (end_at > start_at)
);

CREATE INDEX idx_timetable_entries_user_start_at ON timetable_entries(user_id, start_at);

-- ============================================================================
-- Courses
-- ============================================================================

CREATE TABLE courses (
    id BIGSERIAL PRIMARY KEY,
    created_by_user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    title VARCHAR(255) NOT NULL,
    slug VARCHAR(255) NOT NULL UNIQUE,
    short_description VARCHAR(500),
    description TEXT,
    thumbnail_path VARCHAR(500),
    publish_status VARCHAR(50) NOT NULL DEFAULT 'DRAFT',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_courses_publish_status ON courses(publish_status);
CREATE INDEX idx_courses_created_by_user_id ON courses(created_by_user_id);

CREATE TABLE course_sections (
    id BIGSERIAL PRIMARY KEY,
    course_id BIGINT NOT NULL REFERENCES courses(id) ON DELETE CASCADE,
    title VARCHAR(255) NOT NULL,
    description VARCHAR(500),
    sort_order INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_course_sections_course_sort UNIQUE (course_id, sort_order)
);

CREATE INDEX idx_course_sections_course_id ON course_sections(course_id);

CREATE TABLE course_lessons (
    id BIGSERIAL PRIMARY KEY,
    course_section_id BIGINT NOT NULL REFERENCES course_sections(id) ON DELETE CASCADE,
    title VARCHAR(255) NOT NULL,
    description VARCHAR(500),
    sort_order INTEGER NOT NULL DEFAULT 0,
    estimated_minutes INTEGER,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_course_lessons_section_sort UNIQUE (course_section_id, sort_order)
);

CREATE INDEX idx_course_lessons_section_id ON course_lessons(course_section_id);

CREATE TABLE course_content_items (
    id BIGSERIAL PRIMARY KEY,
    course_lesson_id BIGINT NOT NULL REFERENCES course_lessons(id) ON DELETE CASCADE,
    content_type VARCHAR(50) NOT NULL,
    title VARCHAR(255) NOT NULL,
    description VARCHAR(500),
    content_text TEXT,
    external_url VARCHAR(500),
    storage_path VARCHAR(500),
    original_file_name VARCHAR(255),
    mime_type VARCHAR(100),
    file_size_bytes BIGINT,
    duration_seconds INTEGER,
    sort_order INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_course_content_items_lesson_sort UNIQUE (course_lesson_id, sort_order)
);

CREATE INDEX idx_course_content_items_lesson_id ON course_content_items(course_lesson_id);
CREATE INDEX idx_course_content_items_content_type ON course_content_items(content_type);

CREATE TABLE course_assignments (
    id BIGSERIAL PRIMARY KEY,
    course_id BIGINT NOT NULL REFERENCES courses(id) ON DELETE CASCADE,
    course_lesson_id BIGINT REFERENCES course_lessons(id) ON DELETE SET NULL,
    title VARCHAR(255) NOT NULL,
    instructions TEXT,
    due_at TIMESTAMP,
    max_points INTEGER,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_course_assignments_course_id ON course_assignments(course_id);
CREATE INDEX idx_course_assignments_lesson_id ON course_assignments(course_lesson_id);

CREATE TABLE course_enrollments (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    course_id BIGINT NOT NULL REFERENCES courses(id) ON DELETE CASCADE,
    status VARCHAR(50) NOT NULL DEFAULT 'ENROLLED',
    joined_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP,
    progress_percent NUMERIC(5,2) NOT NULL DEFAULT 0,
    last_activity_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_course_enrollments_user_course UNIQUE (user_id, course_id),
    CONSTRAINT chk_course_enrollments_progress_percent CHECK (progress_percent >= 0 AND progress_percent <= 100)
);

CREATE INDEX idx_course_enrollments_course_id ON course_enrollments(course_id);
CREATE INDEX idx_course_enrollments_user_id ON course_enrollments(user_id);
CREATE INDEX idx_course_enrollments_status ON course_enrollments(status);

CREATE TABLE course_lesson_progress (
    id BIGSERIAL PRIMARY KEY,
    course_enrollment_id BIGINT NOT NULL REFERENCES course_enrollments(id) ON DELETE CASCADE,
    course_lesson_id BIGINT NOT NULL REFERENCES course_lessons(id) ON DELETE CASCADE,
    completed BOOLEAN NOT NULL DEFAULT FALSE,
    completed_at TIMESTAMP,
    last_viewed_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_course_lesson_progress_enrollment_lesson UNIQUE (course_enrollment_id, course_lesson_id)
);

CREATE INDEX idx_course_lesson_progress_enrollment_id ON course_lesson_progress(course_enrollment_id);
CREATE INDEX idx_course_lesson_progress_lesson_id ON course_lesson_progress(course_lesson_id);

CREATE TABLE course_assignment_submissions (
    id BIGSERIAL PRIMARY KEY,
    course_assignment_id BIGINT NOT NULL REFERENCES course_assignments(id) ON DELETE CASCADE,
    course_enrollment_id BIGINT NOT NULL REFERENCES course_enrollments(id) ON DELETE CASCADE,
    submission_text TEXT,
    submission_path VARCHAR(500),
    status VARCHAR(50) NOT NULL DEFAULT 'NOT_SUBMITTED',
    submitted_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_course_assignment_submissions_assignment_enrollment UNIQUE (course_assignment_id, course_enrollment_id)
);

CREATE INDEX idx_course_assignment_submissions_assignment_id ON course_assignment_submissions(course_assignment_id);
CREATE INDEX idx_course_assignment_submissions_enrollment_id ON course_assignment_submissions(course_enrollment_id);
CREATE INDEX idx_course_assignment_submissions_status ON course_assignment_submissions(status);

CREATE TABLE course_ratings (
    id BIGSERIAL PRIMARY KEY,
    course_id BIGINT NOT NULL REFERENCES courses(id) ON DELETE CASCADE,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    rating_value INTEGER NOT NULL,
    review_text TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_course_ratings_course_user UNIQUE (course_id, user_id),
    CONSTRAINT chk_course_ratings_rating_value CHECK (rating_value >= 1 AND rating_value <= 5)
);

CREATE INDEX idx_course_ratings_course_id ON course_ratings(course_id);
CREATE INDEX idx_course_ratings_user_id ON course_ratings(user_id);

-- ============================================================================
-- Focus and AI persistence
-- ============================================================================

CREATE TABLE focus_sessions (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    ai_session_id VARCHAR(255),
    context_type VARCHAR(50) NOT NULL,
    workspace_module_id BIGINT REFERENCES workspace_modules(id) ON DELETE CASCADE,
    course_enrollment_id BIGINT REFERENCES course_enrollments(id) ON DELETE CASCADE,
    course_lesson_id BIGINT REFERENCES course_lessons(id) ON DELETE SET NULL,
    started_at TIMESTAMP NOT NULL,
    ended_at TIMESTAMP,
    duration_seconds INTEGER,
    status VARCHAR(50) NOT NULL DEFAULT 'ACTIVE',
    source VARCHAR(50) NOT NULL DEFAULT 'MANUAL',
    last_engagement_state VARCHAR(50) NOT NULL DEFAULT 'FOCUSED',
    points_awarded INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_focus_sessions_ai_session_id UNIQUE (ai_session_id),
    CONSTRAINT chk_focus_sessions_context CHECK (
        (context_type = 'WORKSPACE' AND workspace_module_id IS NOT NULL AND course_enrollment_id IS NULL)
        OR
        (context_type = 'COURSE' AND workspace_module_id IS NULL AND course_enrollment_id IS NOT NULL)
    ),
    CONSTRAINT chk_focus_sessions_duration_seconds CHECK (duration_seconds IS NULL OR duration_seconds >= 0)
);

CREATE INDEX idx_focus_sessions_user_started_at ON focus_sessions(user_id, started_at);
CREATE INDEX idx_focus_sessions_workspace_module_id ON focus_sessions(workspace_module_id);
CREATE INDEX idx_focus_sessions_course_enrollment_id ON focus_sessions(course_enrollment_id);
CREATE INDEX idx_focus_sessions_status ON focus_sessions(status);
CREATE UNIQUE INDEX uq_focus_sessions_active_user ON focus_sessions(user_id) WHERE ended_at IS NULL;

CREATE TABLE session_reports (
    id BIGSERIAL PRIMARY KEY,
    focus_session_id BIGINT NOT NULL UNIQUE REFERENCES focus_sessions(id) ON DELETE CASCADE,
    focus_time_seconds INTEGER NOT NULL DEFAULT 0,
    distraction_time_seconds INTEGER NOT NULL DEFAULT 0,
    fatigue_time_seconds INTEGER NOT NULL DEFAULT 0,
    away_time_seconds INTEGER NOT NULL DEFAULT 0,
    focus_percentage NUMERIC(5,2) NOT NULL DEFAULT 0,
    distraction_percentage NUMERIC(5,2) NOT NULL DEFAULT 0,
    fatigue_percentage NUMERIC(5,2) NOT NULL DEFAULT 0,
    away_percentage NUMERIC(5,2) NOT NULL DEFAULT 0,
    average_engagement NUMERIC(5,2) NOT NULL DEFAULT 0,
    peak_engagement INTEGER NOT NULL DEFAULT 0,
    min_engagement INTEGER NOT NULL DEFAULT 0,
    yawn_count INTEGER NOT NULL DEFAULT 0,
    look_away_count INTEGER NOT NULL DEFAULT 0,
    movement_events INTEGER NOT NULL DEFAULT 0,
    state_transitions INTEGER NOT NULL DEFAULT 0,
    ai_summary_json TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE session_screenshots (
    id BIGSERIAL PRIMARY KEY,
    focus_session_id BIGINT NOT NULL REFERENCES focus_sessions(id) ON DELETE CASCADE,
    occurred_at_second INTEGER,
    time_label VARCHAR(50),
    reason VARCHAR(100) NOT NULL,
    image_path VARCHAR(500) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_session_screenshots_focus_session_id ON session_screenshots(focus_session_id);

CREATE TABLE session_events (
    id BIGSERIAL PRIMARY KEY,
    focus_session_id BIGINT NOT NULL REFERENCES focus_sessions(id) ON DELETE CASCADE,
    screenshot_id BIGINT REFERENCES session_screenshots(id) ON DELETE SET NULL,
    event_type VARCHAR(100) NOT NULL,
    occurred_at_second INTEGER,
    time_label VARCHAR(50),
    reason VARCHAR(255),
    engagement_score NUMERIC(5,2),
    engagement_state VARCHAR(50),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_session_events_focus_session_id ON session_events(focus_session_id);
CREATE INDEX idx_session_events_event_type ON session_events(event_type);

-- ============================================================================
-- Gamification
-- ============================================================================

CREATE TABLE points_ledger (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    delta_points INTEGER NOT NULL,
    entry_type VARCHAR(50) NOT NULL,
    source_type VARCHAR(50) NOT NULL,
    source_id BIGINT,
    description VARCHAR(500),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_points_ledger_user_id ON points_ledger(user_id);
CREATE INDEX idx_points_ledger_user_created_at ON points_ledger(user_id, created_at);
CREATE INDEX idx_points_ledger_source ON points_ledger(source_type, source_id);

CREATE TABLE challenges (
    id BIGSERIAL PRIMARY KEY,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    challenge_type VARCHAR(50) NOT NULL,
    target_value INTEGER NOT NULL,
    points_reward INTEGER NOT NULL,
    starts_at TIMESTAMP,
    ends_at TIMESTAMP,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_challenges_active ON challenges(active);
CREATE INDEX idx_challenges_type ON challenges(challenge_type);

CREATE TABLE rewards (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    description VARCHAR(500),
    points_cost INTEGER NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_rewards_points_cost ON rewards(points_cost);
CREATE INDEX idx_rewards_active ON rewards(active);

CREATE TABLE reward_redemptions (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    reward_id BIGINT NOT NULL REFERENCES rewards(id) ON DELETE CASCADE,
    points_ledger_id BIGINT REFERENCES points_ledger(id) ON DELETE SET NULL,
    redeemed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    status VARCHAR(50) NOT NULL DEFAULT 'SUCCESS',
    code VARCHAR(20),
    points_cost INTEGER NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX uq_reward_redemptions_code ON reward_redemptions(code) WHERE code IS NOT NULL;
CREATE INDEX idx_reward_redemptions_user_id ON reward_redemptions(user_id);
CREATE INDEX idx_reward_redemptions_redeemed_at ON reward_redemptions(redeemed_at);

CREATE TABLE challenge_completions (
    id BIGSERIAL PRIMARY KEY,
    challenge_id BIGINT NOT NULL REFERENCES challenges(id) ON DELETE CASCADE,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    status VARCHAR(50) NOT NULL DEFAULT 'COMPLETED',
    source_type VARCHAR(50),
    source_id BIGINT,
    points_ledger_id BIGINT REFERENCES points_ledger(id) ON DELETE SET NULL,
    completed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_challenge_completions_challenge_user UNIQUE (challenge_id, user_id)
);

CREATE INDEX idx_challenge_completions_user_id ON challenge_completions(user_id);
CREATE INDEX idx_challenge_completions_points_ledger_id ON challenge_completions(points_ledger_id);
