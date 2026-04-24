# Nimvara V2 Schema Freeze

## Decision Overview
This document freezes the Nimvara V2 schema. As of Day 3, we have successfully replaced the legacy MVP Flyway migrations with a clean V2 baseline (`V1__create_v2_schema.sql`). 

## Final Entity List
### Identity & Compliance
- `users`: Preserved auth fields (`role`, `email_verified`, `enabled`). `points_balance` is deprecated.
- `email_verification_tokens`: Preserved.
- `parental_consent_requests`: Preserved.

### Workspace
- `workspace_modules`: Promoted from `study_boards`. Student-owned study containers.
- `workspace_notes`: Evolved from `notes`.
- `workspace_tasks`: Evolved from `tasks`.
- `workspace_files`: New table for uploaded student file metadata.
- `workspace_assignments`: New table for personal assignment tracking.
- `timetable_entries`: Lightweight calendar rows.

### Courses
- `courses` (Admin managed)
- `course_sections`
- `course_lessons`
- `course_content_items`: Unified metadata for VIDEO, FILE, LINK, TEXT.
- `course_assignments`: Specific course work submissions.
- `course_enrollments`: Student to course linkage with progress.
- `course_lesson_progress`: Track lesson completion per enrollment.
- `course_assignment_submissions`
- `course_ratings`: Student reviews.

### Focus & Analytics
- `focus_sessions`: Enhanced with `context_type` (WORKSPACE or COURSE), linked to explicit IDs.
- `session_reports`: Imported AI summary metrics.
- `session_events`: Notably tracked deduction/focus transitions.
- `session_screenshots`: Capture metadata.

### Gamification
- `points_ledger`: Source of truth for points, completely replacing `users.points_balance`. Includes source typing.
- `challenges`: Built for admin configs (e.g. FOCUS_MINUTES).
- `challenge_completions`: Earned completion records.
- `rewards`: Main catalog.
- `reward_redemptions`: Now linked to `points_ledger_id`.

## Key Relationships
1. **Focus Sessions to Study Context**: `focus_sessions` uses an explicit nullable foreign key schema instead of polymorphic structures. Features `context_type`, `workspace_module_id`, and `course_enrollment_id`.
2. **File References**: No blobs are stored in Postgres; `course_content_items` and `workspace_files` point securely to paths managed locally.

## Naming & Compatibility Decisions
- Repositories now use standard naming, clearly prefixing domains (e.g., `CourseLessonRepository`).
- Legacy routes and logic might fail momentarily if tightly coupled to `points_balance`, though the `SeedDataLoader` attempts to keep start-up smooth.

## Local Reset Steps
As the initial V1 migration replaces all previous ones:
1. Drop your current Postgres `nimvara` database.
2. Recreate the database: `CREATE DATABASE nimvara;`
3. Run `mvn spring-boot:run` to apply the clean Flyway baseline setup.
