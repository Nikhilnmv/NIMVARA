# Nimvara

Smart Adaptive Learning Platform — A Spring Boot + FastAPI monorepo for student productivity, AI-powered focus tracking, course management, and gamified learning.

## Repository Structure

```
Nimvara/
├── apps/backend/          Spring Boot monolith (Java 21, Maven, PostgreSQL)
├── services/ai-service/   FastAPI AI service (Python 3.11, webcam tracking)
├── infra/docker/          Docker Compose for local PostgreSQL
├── scripts/
│   ├── dev/               Build, run, and setup scripts
│   └── maintenance/       Stop, clean, and email configuration
└── docs/                  Architecture, product, and operational docs
```

## Quick Start

```bash
# 1. Build
./build.sh

# 2. Run backend (starts PostgreSQL + Spring Boot)
./run.sh

# 3. Run AI service (separate terminal)
./scripts/dev/setup-ai-service.sh    # first time only
./scripts/dev/run-ai-service.sh --api

# 4. Open browser
open http://localhost:8080
```

## Default Accounts

| Email | Role | Password |
| --- | --- | --- |
| `admin@nimvara.com` | Admin | `password123` |

## Local Endpoints

| Service | URL |
| --- | --- |
| Backend | [localhost:8080](http://localhost:8080) |
| AI Service | [localhost:8000](http://localhost:8000) |
| AI API Docs | [localhost:8000/docs](http://localhost:8000/docs) |
| PostgreSQL | `localhost:5433` |

## Key Commands

| Command | Purpose |
| --- | --- |
| `./build.sh` | Build backend JAR |
| `./run.sh` | Start PostgreSQL + backend |
| `./scripts/maintenance/stop.sh` | Stop all services |
| `./scripts/maintenance/clean-data.sh` | Full data reset |

## Tech Stack

### Backend (Spring Boot Monolith)

| Layer | Technology | Version | Purpose |
| --- | --- | --- | --- |
| Language | Java | 21 (LTS) | Core application language |
| Framework | Spring Boot | 3.4.4 | Application framework, auto-config, embedded server |
| Web Layer | Spring MVC | (via starter-web) | HTTP request routing, controllers |
| Template Engine | Thymeleaf | (via starter-thymeleaf) | Server-side HTML rendering |
| ORM / Data Access | Spring Data JPA + Hibernate | (via starter-data-jpa) | Database abstraction over JDBC |
| Security | Spring Security 6 | (via starter-security) | Authentication, authorization, sessions |
| Validation | Jakarta Bean Validation | (via starter-validation) | Input/form validation annotations |
| Email | Spring Boot Mail | (via starter-mail) | SMTP email (Gmail) for verification & consent |
| Health Monitoring | Spring Boot Actuator | (via starter-actuator) | `/actuator/health`, app info endpoints |
| Boilerplate Reduction | Lombok | 1.18.36 | `@Getter`, `@Builder`, `@RequiredArgsConstructor` |
| Dev Tooling | Spring Boot DevTools | (via starter) | Hot-reload during development |
| Build Tool | Apache Maven | 3.9+ | Dependency management, compilation, packaging |
| Application Server | Embedded Apache Tomcat | (via Spring Boot) | HTTP server baked into the JAR |

### Database

| Component | Technology | Version | Purpose |
| --- | --- | --- | --- |
| Database | PostgreSQL | 16 (Alpine) | Primary relational data store |
| JDBC Driver | PostgreSQL JDBC | (runtime) | Java ↔ PostgreSQL wire protocol |
| Connection Pool | HikariCP | (Spring Boot default) | High-performance JDBC connection pooling |
| Schema Migrations | Flyway | (core + postgresql) | Versioned SQL migrations (V1–V7) |
| Test Database | H2 | (test scope) | In-memory DB for unit tests |

**Schema — 22+ tables across 4 domains:**

- **Identity** — `users`, `email_verification_tokens`, `parental_consent_requests`
- **Workspace** — `workspace_modules`, `workspace_notes`, `workspace_tasks`, `workspace_files`, `timetable_entries`
- **Courses** — `courses`, `course_sections`, `course_lessons`, `course_content_items`, `course_assignments`, `course_enrollments`, `course_lesson_progress`, `course_assignment_submissions`, `course_ratings`
- **Gamification** — `points_ledger`, `challenges`, `rewards`, `reward_redemptions`, `challenge_completions`
- **Focus / AI** — `focus_sessions`, `session_reports`, `session_screenshots`, `session_events`

### AI Sidecar Service (Python)

| Component | Technology | Purpose |
| --- | --- | --- |
| Language | Python 3 | AI/ML processing |
| Web Framework | FastAPI + Uvicorn | REST API for the AI service |
| Computer Vision | OpenCV | Webcam capture, frame processing, image I/O |
| Face / Pose Detection | MediaPipe | Face mesh, landmark detection, eye/mouth tracking |
| Numerical Computing | NumPy | Array operations for ML features |
| Data Processing | Pandas | Session data aggregation and export |
| Data Validation | Pydantic | Request/response schema validation |
| File Upload Handling | python-multipart | Multipart form data parsing |
| Visualization | Matplotlib | Engagement charts and session reports |
| Image Processing | Pillow | Screenshot capture and manipulation |

### Frontend

| Component | Technology | Purpose |
| --- | --- | --- |
| Rendering | Thymeleaf (server-side) | HTML templates with `th:` attributes |
| Security Integration | thymeleaf-extras-springsecurity6 | `sec:authorize` for role-based UI |
| Styling | Vanilla CSS (custom design system) | `nimvara-tokens.css`, `nimvara-ui.css`, `style.css` |
| Typography | Google Fonts — Inter | 400–900 weight range |
| Iconography | Google Material Symbols Outlined | Icon system throughout UI |
| Client-Side JS | Vanilla JavaScript | `theme.js` (dark/light mode), `app.js` (interactions) |
| Theming | CSS custom properties + `data-theme` | Light/dark mode with `localStorage` persistence |

### Infrastructure & DevOps

| Component | Technology | Purpose |
| --- | --- | --- |
| Containerization | Docker | Multi-stage builds for backend |
| DB Container | Docker Compose + `postgres:16-alpine` | Local PostgreSQL via `postgres.local.yml` |
| Build Image | `maven:3.9-eclipse-temurin-21-alpine` | Maven build stage |
| Runtime Image | `eclipse-temurin:21-jre-alpine` | Minimal JRE runtime |
| Scripts | Bash (Zsh compatible) | `build.sh`, `run.sh`, `clean-data.sh` |
| Config Management | `.env` files + Spring profiles | `local`, `dev`, `prod` profile separation |
| Email Provider | Gmail SMTP | Verification & consent emails via App Passwords |

### Testing

| Component | Technology | Purpose |
| --- | --- | --- |
| Test Framework | Spring Boot Test (JUnit 5) | Unit + integration tests |
| Security Testing | Spring Security Test | Auth/role testing utilities |
| Test Database | H2 (in-memory) | Fast isolated test database |

### Architecture Overview

```
┌──────────────────────────────────────────────────────┐
│                     BROWSER                          │
│          HTML/CSS/JS (Thymeleaf-rendered)             │
└──────────────────────┬───────────────────────────────┘
                       │ HTTP
┌──────────────────────▼───────────────────────────────┐
│            SPRING BOOT 3.4.4 (Java 21)               │
│  ┌─────────────┬──────────────┬──────────────────┐   │
│  │ Controllers │   Services   │   Repositories   │   │
│  │ (Spring MVC)│  (Business)  │ (Spring Data JPA)│   │
│  └──────┬──────┴──────┬───────┴────────┬─────────┘   │
│         │ Thymeleaf   │               │ JDBC/Hibernate│
│         ▼             │               ▼              │
│    HTML Templates     │         PostgreSQL 16         │
│    (40+ .html)        │   (Flyway-managed, 22+ tables)│
│                       │                              │
│                       │ HTTP (REST)                   │
│                       ▼                              │
│              Python AI Sidecar                       │
│         (FastAPI + OpenCV + MediaPipe)                │
└──────────────────────────────────────────────────────┘
```

## Documentation

- **[Setup Guide](docs/SETUP.md)** — Full setup, running, and troubleshooting
- **[Scripts Reference](docs/SCRIPTS.md)** — All scripts documented
- **[Architecture](docs/architecture/)** — System design and schema
- **[Docs Index](docs/README.md)** — Complete documentation listing
