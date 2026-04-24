# Nimvara Scripts Reference

> Complete reference for all scripts in the Nimvara repository.

---

## Quick Reference

| Script | Purpose |
| --- | --- |
| `./build.sh` | Build the backend JAR |
| `./run.sh` | Start PostgreSQL + backend |
| `./scripts/dev/run-ai-service.sh --api` | Start the AI service |
| `./scripts/maintenance/stop.sh` | Stop all services |
| `./scripts/maintenance/clean-data.sh` | Full data reset |

---

## Development Scripts (`scripts/dev/`)

### `build-backend.sh`
Builds the Spring Boot backend using Maven with Java 21.

```bash
./scripts/dev/build-backend.sh
# or use the root wrapper:
./build.sh
```

- Runs `mvn clean package -DskipTests`
- Uses the Java 21 Maven wrapper at `apps/backend/scripts/mvn-java21.sh`

---

### `run-backend.sh`
Starts the complete backend environment.

```bash
./scripts/dev/run-backend.sh
# or use the root wrapper:
./run.sh
```

Steps performed:
1. Sources `.env` for configuration
2. Starts PostgreSQL via Docker Compose
3. Waits for database to be ready
4. Runs `mvn spring-boot:run` with the `local` profile

---

### `setup-ai-service.sh`
One-time setup for the Python AI service.

```bash
./scripts/dev/setup-ai-service.sh
```

- Creates a Python 3.11 virtual environment
- Installs all dependencies from `services/ai-service/requirements.txt`

---

### `run-ai-service.sh`
Starts the FastAPI AI service.

```bash
./scripts/dev/run-ai-service.sh --api      # API-only mode
./scripts/dev/run-ai-service.sh --tracker   # Tracker mode with webcam
```

Delegates to `services/ai-service/run.sh`.

---

## Maintenance Scripts (`scripts/maintenance/`)

### `stop.sh`
Stops all running Nimvara services.

```bash
./scripts/maintenance/stop.sh
```

- Stops backend on port 8080
- Stops AI service on port 8000
- Uses graceful shutdown (SIGTERM → SIGKILL after 5s timeout)
- Prints hint for stopping PostgreSQL

---

### `clean-data.sh`
Wipes all data for a fresh start.

```bash
./scripts/maintenance/clean-data.sh           # Interactive (asks for confirmation)
./scripts/maintenance/clean-data.sh --force   # Skip confirmation (for CI)
```

- Kills the backend process
- Clears the `uploads/` directory
- Drops and recreates the PostgreSQL schema

> ⚠️ **Warning:** This permanently deletes all data.

---

### `setup-email.sh`
Interactive wizard to configure Gmail SMTP in `.env`.

```bash
./scripts/maintenance/setup-email.sh
```

- Prompts for Gmail address and App Password
- Generates or updates `.env` with SMTP configuration

---

## Backend Internal Scripts (`apps/backend/scripts/`)

### `mvn-java21.sh`
Maven wrapper that ensures Java 21 is used for builds.

Used internally by `build-backend.sh` and `run-backend.sh`.

---

## AI Service Scripts (`services/ai-service/`)

### `run.sh`
Direct AI service launcher.

```bash
cd services/ai-service
./run.sh --api      # API mode (Uvicorn on port 8000)
./run.sh --tracker  # Tracker mode with webcam display
```

### `clean_data.sh`
Clears AI-generated session data only (logs, screenshots, session files).

```bash
./services/ai-service/clean_data.sh
```

> Note: This does NOT touch the database. Use `scripts/maintenance/clean-data.sh` for a full reset.
