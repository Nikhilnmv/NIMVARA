# Nimvara Setup Guide

> Complete guide for setting up and running the Nimvara development environment.

---

## Prerequisites

| Tool | Version | Check |
| --- | --- | --- |
| **Java** | 21+ | `java --version` |
| **Maven** | 3.9+ | `mvn --version` |
| **Python** | 3.11+ | `python3.11 --version` |
| **Docker Desktop** | Latest | `docker --version` |
| **PostgreSQL client** | Any | `psql --version` (for `clean-data.sh`) |

---

## First-Time Setup

### 1. Clone the Repository

```bash
git clone <repo-url>
cd Nimvara
```

### 2. Create Environment File

Copy the example and fill in real values:

```bash
cp .env.example .env
```

Or use the interactive email setup script:

```bash
./scripts/maintenance/setup-email.sh
```

> **Note:** If you don't configure email, set `EMAIL_MODE=console` in `.env` to log verification emails to the console instead of sending them.

### 3. Setup AI Service

```bash
./scripts/dev/setup-ai-service.sh
```

This creates a Python 3.11 virtual environment and installs all dependencies.

### 4. Build the Backend

```bash
./build.sh
```

---

## Running the Application

### Start Backend (Terminal 1)

```bash
./run.sh
```

This automatically:
1. Starts PostgreSQL via Docker Compose (`infra/docker/postgres.local.yml`)
2. Waits for the database to be ready
3. Runs the Spring Boot application with the `local` profile
4. Flyway automatically creates/migrates the database schema
5. Seed data is loaded on first run

**Backend URL:** [http://localhost:8080](http://localhost:8080)

### Start AI Service (Terminal 2)

```bash
./scripts/dev/run-ai-service.sh --api
```

**AI Service URL:** [http://localhost:8000](http://localhost:8000)
**API Docs:** [http://localhost:8000/docs](http://localhost:8000/docs)

---

## Stopping the Application

### Stop All Services

```bash
./scripts/maintenance/stop.sh
```

This stops both the backend (port 8080) and AI service (port 8000) using graceful shutdown.

### Stop PostgreSQL

```bash
docker compose -f infra/docker/postgres.local.yml down
```

---

## Data Reset

### Full Reset (database + uploads)

```bash
./scripts/maintenance/clean-data.sh
```

This will:
- Kill the backend process
- Clear all uploaded files
- Drop and recreate the database schema
- Prompt for confirmation before proceeding (use `--force` to skip)

### AI Data Only (logs, screenshots)

```bash
./services/ai-service/clean_data.sh
```

---

## Default Accounts

The default administration account is generated automatically. All other platform data (courses, challenges, users) will be entirely blank for a realistic, production-like environment.

| Email | Role | Notes |
| --- | --- | --- |
| `admin@nimvara.com` | ADMIN | Default system administrator (Password: `password123`) |

---

## Email Configuration

Nimvara sends verification and parental consent emails. Three modes are supported:

| Mode | `.env` Setting | Behavior |
| --- | --- | --- |
| **Console** | `EMAIL_MODE=console` | Logs emails to console (default for development) |
| **SMTP** | `EMAIL_MODE=smtp` | Sends real emails via Gmail SMTP |
| **File** | `EMAIL_MODE=file` | Writes emails to local files |

To configure Gmail SMTP:

1. Enable 2-Factor Authentication on your Google Account
2. Generate an App Password at [https://myaccount.google.com/apppasswords](https://myaccount.google.com/apppasswords)
3. Run `./scripts/maintenance/setup-email.sh` or manually edit `.env`

---

## Local Endpoints

| Service | URL |
| --- | --- |
| Backend | [http://localhost:8080](http://localhost:8080) |
| Health Check | [http://localhost:8080/actuator/health](http://localhost:8080/actuator/health) |
| AI Service | [http://localhost:8000](http://localhost:8000) |
| AI API Docs | [http://localhost:8000/docs](http://localhost:8000/docs) |
| PostgreSQL | `localhost:5433` (user: `postgres`, password: `postgres`, db: `nimvara`) |

---

## Troubleshooting

### Backend won't start
- Ensure Docker Desktop is running (`docker info`)
- Ensure port 8080 is free (`lsof -i :8080`)
- Check `.env` exists and is valid
- Run `./build.sh` to ensure the JAR is built

### AI service won't start
- Ensure Python 3.11 is installed (`python3.11 --version`)
- Re-run setup: `./scripts/dev/setup-ai-service.sh`
- Ensure port 8000 is free (`lsof -i :8000`)

### Database connection issues
- Ensure PostgreSQL container is running: `docker ps`
- Start it manually: `docker compose -f infra/docker/postgres.local.yml up -d`
- Check connection: `psql -h localhost -p 5433 -U postgres -d nimvara`

### Emails not sending
- Check `EMAIL_MODE` in `.env` — set to `smtp` for real emails
- Verify Gmail App Password is valid
- Check console logs for SMTP connection errors
