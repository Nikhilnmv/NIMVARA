# Nimvara V2 Build Order

## Purpose

This is the execution order for Day 3 onward. It is intentionally dependency-first. The goal is to avoid rework and avoid starting UI or analytics work before the schema and domain contracts are stable.

## Non-Negotiable Sequencing Rules

1. Freeze schema direction before major UI implementation.
2. Build points ledger before final reward logic.
3. Build focus session core before deeper AI integration.
4. Build analytics query services before dashboard polish.
5. Build course content structure before admin course UI polish.
6. Build student progress tables before student analytics views.

## Recommended Build Sequence

| Order | Build item | Why it comes here | Do not start before |
| --- | --- | --- | --- |
| 1 | Schema migration set for workspace, courses, focus, points, rewards, challenges | Everything else depends on stable tables and foreign keys | Day 2 architecture docs are accepted |
| 2 | Package/module scaffolding in backend (`courses`, `focus`, `analytics`, `points`, `challenges`) | Keeps implementation aligned with the target module boundaries | Core migration names and entity ownership are fixed |
| 3 | Workspace refactor from boards to workspace modules | Existing student area is already real and should be upgraded early | Workspace table direction is frozen |
| 4 | Course catalog and content management core | Courses are the largest missing domain and affect admin IA, enrollments, and progress | Course tables and content model exist |
| 5 | Enrollment, lesson progress, assignment submission core | Student course behavior depends on this | Course core exists |
| 6 | Focus session refactor in backend | Current sessions are board-only and need context-aware ownership | Workspace and course references exist |
| 7 | AI integration adapter and report import persistence | Should sit on top of the new focus core, not the old one | Focus session core can store context and lifecycle |
| 8 | Points ledger and balance queries | Rewards and challenges must not stay tied to mutable balance state | Focus earning rules and challenge completion hooks exist |
| 9 | Reward redemption refactor onto ledger | Rewards already exist but need the ledger to be correct long-term | Points ledger is the source of truth |
| 10 | Challenge definitions and completion logic | Challenge points must post to the same ledger as focus and rewards | Points ledger exists |
| 11 | Analytics query layer | Dashboards and admin metrics should read from one clear query layer | Course, focus, and points data exist |
| 12 | Student dashboard refactor | Compose real student summaries only after the data exists | Analytics queries exist |
| 13 | Admin dashboard and admin analytics pages | Admin should read aggregate course stats from finalized read models | Courses, ratings, content counts, and analytics queries exist |
| 14 | Final UI polish and showcase cleanup | Safe to polish once core behavior is stable | Major product flows work end-to-end |

## Safe Dependency Chains

### Courses chain

`courses` -> `course_enrollments` -> `course_lesson_progress` -> student course dashboard/widgets

### Focus chain

`focus_sessions` core -> AI integration -> report persistence -> analytics queries -> dashboard cards

### Gamification chain

`points_ledger` -> reward redemption -> challenge completion -> points summaries on dashboard

### Admin chain

course CRUD -> content counts -> rating aggregates -> admin analytics pages

## What Should Not Start Early

- dashboard redesign before analytics queries exist
- admin analytics pages before course aggregates are defined
- challenge UI before challenge completion and ledger posting are real
- reward logic changes before ledger migration exists
- deep AI UI before focus session persistence is stable
- broad template rewrites before the backend contracts settle

## Parallel Work That Is Safe Later

After the schema and package scaffolding are stable, these can happen in parallel:

- workspace UI upgrades and backend CRUD expansion
- course admin CRUD and course student views
- focus report persistence and AI service adapter cleanup
- reward catalog UI and challenge admin UI

Do not run those in parallel before the schema and ownership boundaries are fixed.

## Day 3 Target

Day 3 should produce:

- the first stable migration plan for the new domains
- entity and repository scaffolding aligned to the Day 2 model
- a migration strategy for `study_boards` to `workspace_modules`
- a migration strategy for deprecating `users.points_balance`

If Day 3 starts without these, later days will rework fundamentals and lose time.
