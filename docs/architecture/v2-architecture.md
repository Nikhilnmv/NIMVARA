# Nimvara V2 Architecture Blueprint

## Purpose

This document freezes the Nimvara V2 architecture for the semester showcase build.

The goal is not an ideal future platform. The goal is a clean, local-first, finishable architecture that reuses the working parts of the current repo and removes ambiguity before Day 3 schema work.

## Repo Reality On Day 2

### Current backend surface

The current Spring Boot monolith already has real packages for:

- `auth`
- `user`
- `consent`
- `dashboard`
- `workspace`
- `session`
- `reward`
- `admin`
- `common`
- `config`

The working foundation today is:

- authentication via Spring Security
- signup, login, email verification, and role handling
- parental consent flow
- personal study boards, notes, and tasks
- focus sessions tied to study boards
- rewards and redemptions
- a personal dashboard

The weak or missing areas today are:

- course system
- admin panel beyond a placeholder page
- challenge system
- backend-side analytics read model
- backend persistence for AI session reports and screenshots

### Current database reality

Flyway migrations currently create:

- `users`
- `study_boards`
- `notes`
- `tasks`
- `focus_sessions`
- `rewards`
- `reward_redemptions`
- `parental_consent_requests`
- `email_verification_tokens`

This is enough to reuse identity, workspace basics, focus-session basics, and rewards basics. It is not enough for courses, personal course progress, admin content management, or a ledger-based points system.

### Current AI service reality

The FastAPI service already exposes:

- `GET /health`
- `POST /session/start`
- `POST /session/stop`
- `GET /session/{id}/report`
- `GET /session/{id}/timeline`
- `GET /session/{id}/screenshots`

Its existing payload is useful and should be reused. The AI service already returns engagement analytics, deduction events, and screenshot metadata. It should stay limited to tracking and analytics production. It should not own rewards, points, or student/product rules.

### VS platform reference usage

The VS reference project is useful only for:

- admin information architecture
- sectioned analytics pages
- content management patterns

It is not a source for:

- infra decisions
- queues or workers
- Redis
- ClickHouse
- microservice decomposition
- deployment patterns

## Frozen Architecture Decisions

1. Nimvara V2 remains a Spring Boot monolith with Thymeleaf and Spring Security.
2. The FastAPI AI service remains a separate local service.
3. Auth, signup, login, email verification, roles, and parental consent are reused, not rebuilt.
4. Student workspace and admin-created courses are separate domains.
5. Admin never gets learner-by-learner course progress views.
6. Student progress exists, but it is a student-facing concern only.
7. Points move to a ledger model. `users.points_balance` is transitional only and not the long-term source of truth.
8. Analytics stay relational and query-driven inside the monolith. No analytics warehouse is added for the showcase.
9. File and video handling stays local-first. The database stores metadata; files live on disk.
10. The admin side stays intentionally small: content management, reward management, challenge management, and aggregate course metrics.

## Keep / Refactor / Rebuild / Defer Map

| Area | Decision | Why |
| --- | --- | --- |
| Authentication | KEEP with small changes | Spring Security login flow already works and is integrated with consent gating. |
| User and role handling | KEEP with small changes | `users`, `UserRole`, and current account state fields are usable. |
| Email verification | KEEP with small changes | Token workflow is already implemented and should remain the account activation path. |
| Parental consent | KEEP with small changes | Existing policy and token-based consent flow already matches the compliance requirement. |
| Dashboard | REFACTOR heavily | The current dashboard is a good shell, but V2 needs student analytics, course summaries, and rewards summaries from new domains. |
| Workspace | REFACTOR heavily | Current study boards/notes/tasks are solid, but the V2 workspace needs modules, files, assignments, and timetable entries. |
| Course system | REBUILD cleanly | Courses do not exist as a real domain yet. |
| Focus tracking | REFACTOR heavily | Current focus sessions only attach to study boards and use simple engagement state. V2 needs AI-backed reports and broader context links. |
| Session reports | REBUILD cleanly | Backend persistence and query models for AI reports do not exist yet. |
| Analytics engine | REBUILD cleanly | V2 needs a read-model layer, but only with SQL queries and service DTOs. |
| Rewards | REFACTOR heavily | Reward catalog and redemption patterns exist, but they must move onto a ledger-backed points model. |
| Points storage | REBUILD cleanly | A ledger is required; a direct balance field is not acceptable as the source of truth. |
| Challenges | REBUILD cleanly | No real challenge system exists yet. |
| Admin panel | REBUILD cleanly | Current admin is placeholder-only. |
| File/video uploads | REBUILD cleanly | Needed for workspace/course content, but keep it local filesystem plus metadata. |
| Advanced analytics infra | DEFER | Not needed for a local semester showcase. |
| Parent portal/dashboard | DEFER | Existing consent flow works without a parent-facing product surface. |

## Stable Module Boundaries

The target top-level package structure for the monolith is:

- `com.nimvara.auth`
- `com.nimvara.user`
- `com.nimvara.consent`
- `com.nimvara.dashboard`
- `com.nimvara.workspace`
- `com.nimvara.courses`
- `com.nimvara.focus`
- `com.nimvara.analytics`
- `com.nimvara.points`
- `com.nimvara.rewards`
- `com.nimvara.challenges`
- `com.nimvara.admin`
- `com.nimvara.common`
- `com.nimvara.config`

`session` should evolve into `focus`. `reward` should split into `points` and `rewards` as the ledger is introduced.

| Module | Owns | Must not own | Reads | Internal services to expose |
| --- | --- | --- | --- | --- |
| `auth` | login, signup entry, security-facing request handling | user profile editing, parental consent rules, dashboard queries | `user`, `consent` | signup orchestration, authentication success routing |
| `user` | user account entity, roles, account state, profile basics | consent requests, course progress, points rules | none beyond shared common/config | user lookup, account state updates, role checks |
| `consent` | consent policy, consent requests, underage gating | login itself, course logic, rewards | `user` | consent eligibility, request creation, token verification |
| `dashboard` | student dashboard composition only | owning business tables | `workspace`, `courses`, `focus`, `points`, `rewards`, `analytics`, `challenges` | student home view builders and summary DTOs |
| `workspace` | personal workspace modules, notes, tasks, files, assignments, timetable entries | course catalog, admin content management, points | `user`, optionally `focus` read-side summaries | workspace CRUD and student-owned planning services |
| `courses` | course catalog, course sections/lessons/content, enrollments, lesson progress, assignment submissions, ratings | rewards, challenge rules, AI processing | `user`, `focus` read-side summaries | course management, enrollment, progress, rating services |
| `focus` | focus session lifecycle, AI service client, report persistence, screenshots, event storage | dashboard composition, points policy ownership, admin analytics UI | `workspace`, `courses`, `user`, AI service | start/stop session, import AI report, session query APIs |
| `analytics` | query-only aggregates and DTOs for student and admin screens | raw session capture, course CRUD, reward redemption | `courses`, `focus`, `points`, `workspace`, `challenges`, `rewards` | admin course metrics, student analytics summaries |
| `points` | points ledger, balance calculation, source references | reward catalog UI, challenge definitions | `focus`, `challenges`, `rewards`, `user` | credit/debit ledger entry services, balance queries |
| `rewards` | reward catalog and redemption records | balance source-of-truth logic, challenges | `points`, `user` | reward listing, redemption orchestration |
| `challenges` | challenge definitions and completion records | points balance storage, dashboard composition | `points`, `user`, `workspace`, `courses`, `focus` | challenge eligibility, completion, issuance |
| `admin` | admin-only controllers and admin page composition | owning core domain rules or tables | `courses`, `analytics`, `rewards`, `challenges` | admin page/view DTO assembly |
| `common` | shared exceptions, utility DTOs, shared helpers | product-specific rules | any module as utility only | common exception handling and support utilities |
| `config` | Spring configuration, security wiring, local/dev/prod setup, seed setup | business logic | environment only | bean wiring, profile config, seed bootstrap |

## Integration Rules Between Modules

1. `dashboard` and `admin` are composition layers. They read from domain services and analytics services. They do not become dump sites for business logic.
2. `analytics` is query-only. It reads domain tables and returns aggregates. It does not create or mutate focus sessions, enrollments, or rewards.
3. `focus` owns the AI integration boundary. No other module should call the FastAPI service directly.
4. `points` is the only source of truth for balance calculation.
5. `courses` owns student course progress data, but `admin` may only consume aggregate course-level metrics from `analytics`.

## VS Reference Patterns To Reuse

Use these ideas:

- an admin landing page with summary cards
- dedicated admin sections for courses, rewards, challenges, and analytics
- nested content management for course structure
- analytics pages organized by domain rather than one giant dashboard

Do not reuse these ideas:

- platform-wide enterprise metrics obsession
- user-level surveillance pages
- worker pipelines
- clickstream infra
- complex upload/transcode architecture

## Architecture Summary

Nimvara V2 is a single Spring Boot product with one supporting AI service. The backend owns product rules, persistence, and student/admin boundaries. The AI service only supplies focus-session analytics. Courses, workspace, focus, points, rewards, and challenges become separate backend domains with a thin analytics read layer on top.
