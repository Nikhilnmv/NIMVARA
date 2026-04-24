# Nimvara V2 Domain Model

## Purpose

This document defines the stable schema direction for the semester showcase. It is the Day 2 freeze point for Day 3 migrations and entity work.

The target is a practical relational model that works well in PostgreSQL and does not require analytics infrastructure or a separate event platform.

## Modeling Rules

1. Reuse existing identity and compliance tables where possible.
2. Keep workspace data separate from course data.
3. Keep AI data separate from rewards logic.
4. Use explicit foreign keys instead of a vague polymorphic `context_id` pattern where integrity matters.
5. Store file metadata in PostgreSQL and keep actual files on disk.
6. Use `points_ledger` as the source of truth for balances.
7. Keep analytics as read queries over transactional tables, not separate pipelines.

## Core Entity Set

### Identity and compliance

| Entity | Purpose | Key notes |
| --- | --- | --- |
| `users` | Core account table for students and admins | Keep current table. Keep `role`, `email_verified`, `enabled`, `age`, `jurisdiction`, `parental_consent_approved`. Treat `points_balance` as deprecated once ledger exists. |
| `email_verification_tokens` | Account activation tokens | Keep current design. |
| `parental_consent_requests` | Underage consent workflow | Keep current design. Continue token-based consent rather than building a parent portal. |

### Student workspace

| Entity | Purpose | Key notes |
| --- | --- | --- |
| `workspace_modules` | Student-owned workspace containers | Rename/evolve `study_boards` into this concept. One module groups notes, tasks, files, assignments, and focus sessions. |
| `workspace_notes` | Freeform student notes | Direct evolution of current `notes`. |
| `workspace_tasks` | Student planning tasks | Direct evolution of current `tasks`. |
| `workspace_files` | Uploaded student file metadata | First-class table because files need their own metadata and lifecycle. Store path, original name, mime type, size, uploaded at. |
| `workspace_assignments` | Student-owned assignment tracking | Separate from course assignments. Used for personal planning or manual uploads. |
| `timetable_entries` | Student timetable/calendar items | Lightweight calendar rows for showcase planning and dashboard reminders. |

### Courses and learning content

| Entity | Purpose | Key notes |
| --- | --- | --- |
| `courses` | Admin-managed course catalog | Title, description, publish status, thumbnail path, created by admin, rating aggregates may be queried rather than denormalized initially. |
| `course_sections` | Logical groupings inside a course | Avoid naming collision with workspace modules. |
| `course_lessons` | Ordered lesson containers | Student lesson completion is tracked against this table. |
| `course_content_items` | Lesson content metadata | Use a single table for `VIDEO`, `FILE`, `LINK`, `TEXT`. This keeps videos/files simple and countable. |
| `course_assignments` | Structured course work | Separate table because assignments need due dates and submission state. |
| `course_enrollments` | Student enrollment records | Owns student-to-course relationship and personal course completion percentage. |
| `course_lesson_progress` | Student lesson completion records | Student-facing only. Admin must not get learner-level views from this. |
| `course_assignment_submissions` | Student assignment state or uploads | Student-facing progress artifact. Keep simple for showcase: submitted flag, submitted at, optional file path or text response. |
| `course_ratings` | Student course ratings and review text | One rating per student per course. Used for course-level aggregates. |

### Focus tracking and AI reports

| Entity | Purpose | Key notes |
| --- | --- | --- |
| `focus_sessions` | Backend-owned session record | This replaces the current board-only focus model with a broader context-aware model. |
| `focus_session_reports` | Imported AI summary metrics | Stores final session metrics from the FastAPI summary/report payload. |
| `focus_session_events` | Event timeline rows | Stores deduction-worthy events and other notable transitions needed for review or charts. |
| `focus_screenshots` | Screenshot metadata | Stores relative path, capture reason, and session reference only. No image blobs in PostgreSQL. |

### Gamification

| Entity | Purpose | Key notes |
| --- | --- | --- |
| `points_ledger` | Source of truth for all point movement | Positive and negative entries only. Balance is `SUM(delta_points)`. |
| `rewards` | Reward catalog | Keep current table and extend for admin management if needed. |
| `reward_redemptions` | Reward claim records | Keep current table, but add a `points_ledger_id` reference when the ledger lands. |
| `challenges` | Admin-created challenge definitions | Store type, target, point reward, active dates, and active flag. |
| `challenge_completions` | Student challenge completion records | One row per earned completion. Link to ledger entry. |

## Stable Relationship Decisions

### Workspace modules vs courses

These are different product concepts and stay different in the schema.

- `workspace_modules` are personal, student-owned, flexible, and private.
- `courses` are admin-created, structured, publishable learning products.
- A workspace module may help a student study for a course, but it is not the course itself.
- Do not overload the workspace tables to become the course system.

### How focus sessions link to workspace or courses

Use explicit nullable foreign keys plus a small context enum on `focus_sessions`.

Recommended fields:

- `context_type` with values `WORKSPACE` or `COURSE`
- `workspace_module_id` nullable
- `course_enrollment_id` nullable
- `course_lesson_id` nullable

Rules:

- workspace focus session: `context_type = WORKSPACE`, `workspace_module_id` present, course fields null
- course focus session: `context_type = COURSE`, `course_enrollment_id` present, `course_lesson_id` optional but preferred

Why this direction:

- it preserves SQL integrity with real foreign keys
- it avoids a weak generic `context_id`
- it keeps course focus time attached to a student enrollment, which is the correct personal-progress context

### Focus session structure

`focus_sessions` should hold the lifecycle and ownership fields:

- `id`
- `user_id`
- `ai_session_id`
- `context_type`
- `workspace_module_id`
- `course_enrollment_id`
- `course_lesson_id`
- `started_at`
- `ended_at`
- `duration_seconds`
- `status`
- `source` such as `MANUAL` or `AI_IMPORTED`

`focus_session_reports` should hold aggregated metrics:

- `focus_session_id`
- `focus_time_seconds`
- `distraction_time_seconds`
- `fatigue_time_seconds`
- `away_time_seconds`
- `focus_percentage`
- `distraction_percentage`
- `fatigue_percentage`
- `away_percentage`
- `average_engagement`
- `peak_engagement`
- `min_engagement`
- `yawn_count`
- `look_away_count`
- `movement_events`
- `state_transitions`
- optional `ai_summary_json` for local debugging and future-proofing

`focus_session_events` should hold event rows such as:

- `event_type`
- `occurred_at_second`
- `reason`
- `engagement_score`
- `engagement_state`
- `screenshot_id` nullable

### Ratings

`course_ratings` is the rating source of truth.

Recommended fields:

- `course_id`
- `user_id`
- `rating_value`
- `review_text` nullable
- `created_at`
- `updated_at`

Rules:

- one rating per student per course
- admin sees only aggregate stats: `AVG(rating_value)` and `COUNT(*)`
- student identity is not exposed in admin analytics pages

### Points ledger

`points_ledger` replaces `users.points_balance` as the balance source of truth.

Recommended fields:

- `id`
- `user_id`
- `delta_points`
- `entry_type` such as `FOCUS_EARNED`, `CHALLENGE_EARNED`, `REWARD_REDEEMED`, `ADMIN_ADJUSTMENT`
- `source_type` such as `FOCUS_SESSION`, `CHALLENGE_COMPLETION`, `REWARD_REDEMPTION`
- `source_id`
- `description`
- `created_at`

Rules:

- reward redemption inserts a negative entry
- focus session completion inserts a positive entry
- challenge completion inserts a positive entry
- balance queries sum the ledger
- `users.points_balance` may remain temporarily during migration, but should stop being read once the ledger is live

### Challenge completion

`challenge_completions` records an actual earned completion event.

Recommended fields:

- `challenge_id`
- `user_id`
- `completed_at`
- `status`
- `points_ledger_id`
- `source_type`
- `source_id`

V2 challenge types should stay small:

- `FOCUS_MINUTES`
- `SESSION_COUNT`
- `TASKS_COMPLETED`
- `LESSONS_COMPLETED`

Recurring challenge engines are out of scope.

### Files and videos

Use split ownership with simple metadata.

- workspace files: first-class `workspace_files`
- course videos/files: `course_content_items`
- course assignments: separate `course_assignments`

This is the cleanest finishable direction because:

- files and videos need metadata, but not a complex asset platform
- course assignments behave differently from passive content
- admin content counts become easy to query by content type

Do not store large file blobs in PostgreSQL.

## Analytics Generation Direction

No separate analytics database is needed.

Student analytics should come from live relational queries over:

- `course_enrollments`
- `course_lesson_progress`
- `course_assignment_submissions`
- `focus_sessions`
- `focus_session_reports`
- `points_ledger`
- `workspace_tasks`

Admin analytics should come from aggregate queries over:

- `courses`
- `course_enrollments`
- `course_ratings`
- `course_content_items`
- `course_assignments`

Admin analytics must not query or display student-by-student course completion.

## Current-To-Target Mapping

| Current table/entity | Day 2 target direction |
| --- | --- |
| `users` | Keep and extend carefully. Preserve auth/compliance fields. |
| `users.points_balance` | Deprecate after `points_ledger` exists. |
| `study_boards` | Evolve into `workspace_modules`. |
| `notes` | Evolve into `workspace_notes`. |
| `tasks` | Evolve into `workspace_tasks`. |
| `focus_sessions` | Expand into context-aware focus sessions plus report/event/screenshot tables. |
| `rewards` | Keep. |
| `reward_redemptions` | Keep and link to ledger later. |
| `email_verification_tokens` | Keep. |
| `parental_consent_requests` | Keep. |

## Schema Freeze Summary

Day 3 should build toward this shape:

- current auth/compliance tables retained
- workspace promoted from boards to modules
- courses added as a separate domain
- focus sessions expanded to handle workspace and course contexts
- points moved to a ledger
- analytics kept as query services, not infrastructure
