#!/bin/bash

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_ROOT="$(cd "${SCRIPT_DIR}/../.." && pwd)"
BACKEND_DIR="${PROJECT_ROOT}/apps/backend"
MAVEN_CMD="${BACKEND_DIR}/scripts/mvn-java21.sh"
COMPOSE_FILE="${PROJECT_ROOT}/infra/docker/postgres.local.yml"

if [ ! -d "${BACKEND_DIR}" ]; then
    echo "Error: backend directory not found at ${BACKEND_DIR}"
    exit 1
fi

if [ -f "${PROJECT_ROOT}/.env" ]; then
    echo "Loading environment variables from .env"
    set -a
    # shellcheck disable=SC1091
    . "${PROJECT_ROOT}/.env"
    set +a
fi

if [ ! -x "${MAVEN_CMD}" ]; then
    echo "Error: ${MAVEN_CMD} is missing or not executable."
    exit 1
fi

SERVER_PORT="${SERVER_PORT:-8080}"

if lsof -Pi :"${SERVER_PORT}" -sTCP:LISTEN -t >/dev/null 2>&1; then
    echo "Error: port ${SERVER_PORT} is already in use."
    echo "Stop the existing process or change SERVER_PORT before rerunning."
    exit 1
fi

DB_URL="${DB_URL:-jdbc:postgresql://localhost:5433/nimvara}"
DB_USERNAME="${DB_USERNAME:-postgres}"
DB_PASSWORD="${DB_PASSWORD:-postgres}"
EMAIL_MODE="${EMAIL_MODE:-console}"
MAIL_USERNAME="${MAIL_USERNAME:-}"
MAIL_PASSWORD="${MAIL_PASSWORD:-}"
MAIL_FROM="${MAIL_FROM:-}"
APP_BASE_URL="${APP_BASE_URL:-http://localhost:${SERVER_PORT}}"
SEED_ENABLED="${SEED_ENABLED:-true}"
SPRING_PROFILES_ACTIVE="${SPRING_PROFILES_ACTIVE:-local}"

compose_up_postgres() {
    if command -v docker >/dev/null 2>&1 && docker compose version >/dev/null 2>&1; then
        docker compose -f "${COMPOSE_FILE}" up -d postgres
        return 0
    fi

    if command -v docker-compose >/dev/null 2>&1; then
        docker-compose -f "${COMPOSE_FILE}" up -d postgres
        return 0
    fi

    return 1
}

wait_for_postgres() {
    local attempts=30
    local status=""

    while [ "${attempts}" -gt 0 ]; do
        if docker inspect -f '{{.State.Health.Status}}' nimvara-postgres >/dev/null 2>&1; then
            status=$(docker inspect -f '{{.State.Health.Status}}' nimvara-postgres 2>/dev/null || true)
            if [ "${status}" = "healthy" ]; then
                return 0
            fi
        fi

        if nc -z localhost 5433 >/dev/null 2>&1; then
            return 0
        fi

        attempts=$((attempts - 1))
        sleep 2
    done

    return 1
}

if nc -z localhost 5433 >/dev/null 2>&1; then
    echo "PostgreSQL already reachable on localhost:5433"
else
    echo "Starting local PostgreSQL container"
    if ! compose_up_postgres; then
        echo "Error: PostgreSQL is not running on localhost:5433 and Docker Compose is unavailable."
        echo "Start PostgreSQL manually or install Docker Desktop, then rerun ./run.sh."
        exit 1
    fi

    if ! wait_for_postgres; then
        echo "Error: PostgreSQL did not become ready in time."
        exit 1
    fi
fi

echo "Backend profile: ${SPRING_PROFILES_ACTIVE}"
echo "Backend DB URL: ${DB_URL}"
echo "Email mode: ${EMAIL_MODE}"
echo "Java/Maven runtime:"
"${MAVEN_CMD}" -version

cd "${BACKEND_DIR}"

DB_URL="${DB_URL}" \
DB_USERNAME="${DB_USERNAME}" \
DB_PASSWORD="${DB_PASSWORD}" \
EMAIL_MODE="${EMAIL_MODE}" \
MAIL_USERNAME="${MAIL_USERNAME}" \
MAIL_PASSWORD="${MAIL_PASSWORD}" \
MAIL_FROM="${MAIL_FROM}" \
SERVER_PORT="${SERVER_PORT}" \
APP_BASE_URL="${APP_BASE_URL}" \
SEED_ENABLED="${SEED_ENABLED}" \
SPRING_PROFILES_ACTIVE="${SPRING_PROFILES_ACTIVE}" \
"${MAVEN_CMD}" spring-boot:run
