# Nimvara V2 Scope And Rules

## Purpose

This document protects the semester build from feature creep and boundary drift.

If a later feature idea conflicts with this file, this file wins unless explicitly replaced by a later architecture decision.

## Frozen Product Rules

1. Nimvara V2 stays local-first and semester-demo-friendly.
2. The backend stays a Spring Boot monolith with Thymeleaf.
3. The AI service stays separate.
4. Existing auth, signup, login, email verification, roles, and parental consent are reused.
5. Student workspace is not the same thing as the course system.
6. Admin manages content, rewards, challenges, and course-level aggregates.
7. Admin does not get learner-by-learner course progress tracking.
8. Student progress and personal analytics remain student-facing concerns.
9. No heavy analytics or streaming infrastructure is introduced for the showcase.

## Student And Admin Boundaries

| Area | Student can do / see | Admin can do / see | Hard rule |
| --- | --- | --- | --- |
| Auth and account | Sign up, log in, verify email, complete consent flow, access role-gated pages | Log in with admin role | Do not rebuild auth or create a separate admin auth stack |
| Workspace | Create and manage personal workspace modules, notes, tasks, files, assignments, timetable entries | No admin ownership of student workspace items | Workspace remains student-owned |
| Courses | Browse published courses, enroll, view lessons, complete lessons, submit assignments, rate courses | Create/edit/publish/archive courses, sections, lessons, content items, assignments | Courses remain admin-managed content, not personal workspace objects |
| Course analytics | See personal completion, lesson completion, assignment completion, personal focus time, personal ratings | See total enrollments, average rating, total rating count, publish status, video/file/assignment counts | Admin must not see per-student completion details |
| Focus metrics | Start/stop focus sessions, see personal session reports and screenshots metadata, view personal focus analytics | See aggregate course-level focus trends only if implemented later as course-level summaries | Admin never gets surveillance-style learner session drill-down for course progress |
| Rewards | See available rewards, redeem rewards, see personal redemption history, see own points balance | Manage reward catalog and view aggregate redemption counts if needed | Balance comes from ledger, not a mutable balance field |
| Challenges | See active challenges, complete eligible challenges, see personal completion state | Create/edit/activate/deactivate challenges | Challenge completion is student-specific, but admin views should stay aggregate |
| Dashboard | See personal dashboard only | See admin dashboard only | Dashboard pages are role-specific composition layers |

## AI Service Boundary

The AI service is responsible for:

- starting and stopping tracking sessions
- returning session analytics payloads
- returning report, timeline, and screenshot metadata

The AI service is not responsible for:

- authentication
- course enrollment
- points awards or deductions
- reward redemption
- challenge completion
- dashboard analytics

All product rules stay in the Spring Boot backend.

## In Scope For The V2 Showcase

- student auth and compliance flows
- student personal workspace
- admin-managed courses
- student enrollment and personal course progress
- AI-backed focus sessions
- AI session report persistence in backend
- student personal analytics
- course-level admin analytics
- points ledger
- rewards and reward redemption
- simple challenges
- local file/video handling with metadata records

## Out Of Scope For The V2 Showcase

- multi-instructor publishing workflows
- advanced role hierarchies
- payment systems
- real ecommerce or premium reward checkout
- deep moderation tooling
- social feed features
- live collaborative editing
- real-time multiplayer classroom features
- discussion forums with moderation queues
- production media pipelines and transcoding workers
- Redis, ClickHouse, Kafka, or worker orchestration
- deployment-grade observability
- multi-tenant organization support
- mobile apps
- offline sync
- parent dashboard or parent accounts beyond consent support
- student-by-student admin progress analytics

## Scope Guards For Future Days

If a proposed change does any of the following, reject it or explicitly defer it:

- merges workspace and courses into one generic content system
- puts points logic inside the AI service
- exposes student course progress to admin pages
- adds infrastructure to solve a local-only problem
- starts UI polishing before schema and service boundaries are stable
- adds a flexible-but-vague generic asset system that slows course/workspace delivery

## Decision Summary

Nimvara V2 is a student product with a small admin console. The student side owns personal progress, focus history, and personal analytics. The admin side owns content and aggregate metrics. That separation is part of the product definition, not just an implementation detail.
