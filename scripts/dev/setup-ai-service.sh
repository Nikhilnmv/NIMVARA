#!/bin/bash

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_ROOT="$(cd "${SCRIPT_DIR}/../.." && pwd)"
AI_DIR="${PROJECT_ROOT}/services/ai-service"
VENV_DIR="${AI_DIR}/.venv"
PYTHON_BIN="${AI_PYTHON_BIN:-}"

if [ ! -d "${AI_DIR}" ]; then
    echo "Error: AI service directory not found at ${AI_DIR}"
    exit 1
fi

if [ -z "${PYTHON_BIN}" ]; then
    if command -v python3.11 >/dev/null 2>&1; then
        PYTHON_BIN="$(command -v python3.11)"
    elif [ -x "/opt/homebrew/bin/python3.11" ]; then
        PYTHON_BIN="/opt/homebrew/bin/python3.11"
    else
        echo "Error: Python 3.11 is required for the AI service."
        echo "Install it first, for example:"
        echo "  brew install python@3.11"
        exit 1
    fi
fi

echo "Using Python runtime: ${PYTHON_BIN}"
"${PYTHON_BIN}" --version

if [ ! -d "${VENV_DIR}" ]; then
    echo "Creating AI virtual environment at ${VENV_DIR}"
    "${PYTHON_BIN}" -m venv "${VENV_DIR}"
fi

# shellcheck disable=SC1091
. "${VENV_DIR}/bin/activate"

python --version
python -m pip install --upgrade pip setuptools wheel
python -m pip install -r "${AI_DIR}/requirements.txt"

echo "AI service environment is ready."
echo "Next:"
echo "  ${PROJECT_ROOT}/scripts/dev/run-ai-service.sh"
