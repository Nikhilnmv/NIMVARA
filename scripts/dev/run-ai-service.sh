#!/bin/bash

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_ROOT="$(cd "${SCRIPT_DIR}/../.." && pwd)"
AI_DIR="${PROJECT_ROOT}/services/ai-service"

if [ ! -d "${AI_DIR}" ]; then
    echo "Error: AI service directory not found at ${AI_DIR}"
    exit 1
fi

cd "${AI_DIR}"
exec ./run.sh "$@"
