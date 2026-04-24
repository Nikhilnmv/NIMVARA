#!/bin/bash

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" &> /dev/null && pwd)"
cd "$SCRIPT_DIR" || exit 1

MODE="api"
CLEAN="false"
HOST="${AI_HOST:-0.0.0.0}"
PORT="${AI_PORT:-8000}"
CACHE_DIR="${SCRIPT_DIR}/.cache"
PYTHON_CMD="python3"

for arg in "$@"; do
    case "${arg}" in
        --clean)
            CLEAN="true"
            ;;
        --tracker|--camera)
            MODE="tracker"
            ;;
        --api)
            MODE="api"
            ;;
        *)
            echo "Unknown argument: ${arg}"
            echo "Usage: ./run.sh [--api|--tracker] [--clean]"
            exit 1
            ;;
    esac
done

if [ "${CLEAN}" = "true" ]; then
    echo "Cleaning previous session data and logs"
    mkdir -p sessions logs data/screenshots
    rm -rf sessions/* logs/* data/screenshots/*
fi

mkdir -p "${CACHE_DIR}/matplotlib" "${CACHE_DIR}/fontconfig"
export MPLCONFIGDIR="${CACHE_DIR}/matplotlib"
export XDG_CACHE_HOME="${CACHE_DIR}"

if [ -d "venv" ]; then
    # shellcheck disable=SC1091
    . venv/bin/activate
    PYTHON_CMD="python"
elif [ -d ".venv" ]; then
    # shellcheck disable=SC1091
    . .venv/bin/activate
    PYTHON_CMD="python"
elif command -v python3.11 >/dev/null 2>&1; then
    PYTHON_CMD="python3.11"
fi

PYTHON_VERSION="$(${PYTHON_CMD} -c 'import sys; print(f"{sys.version_info.major}.{sys.version_info.minor}")')"

if [ "${PYTHON_VERSION}" != "3.11" ] && [ ! -d ".venv" ] && [ ! -d "venv" ]; then
    echo "Warning: AI service is running without a Python 3.11 virtual environment."
    echo "Current runtime: ${PYTHON_CMD} (${PYTHON_VERSION})"
    echo "Recommended fix:"
    echo "  ../../scripts/dev/setup-ai-service.sh"
fi

if [ "${MODE}" = "tracker" ]; then
    echo "Starting Nimvara AI tracker"
    exec "${PYTHON_CMD}" app/main.py
fi

echo "Starting Nimvara AI FastAPI service on ${HOST}:${PORT}"
exec "${PYTHON_CMD}" -m uvicorn app.api.app:app --host "${HOST}" --port "${PORT}"
