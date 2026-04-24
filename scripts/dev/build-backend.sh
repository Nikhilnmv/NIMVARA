#!/bin/bash

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_ROOT="$(cd "${SCRIPT_DIR}/../.." && pwd)"
BACKEND_DIR="${PROJECT_ROOT}/apps/backend"
MAVEN_CMD="${BACKEND_DIR}/scripts/mvn-java21.sh"

if [ ! -d "${BACKEND_DIR}" ]; then
    echo "Error: backend directory not found at ${BACKEND_DIR}"
    exit 1
fi

if [ ! -x "${MAVEN_CMD}" ]; then
    echo "Error: ${MAVEN_CMD} is missing or not executable."
    exit 1
fi

cd "${BACKEND_DIR}"

echo "Building backend with Java 21"
"${MAVEN_CMD}" -version
"${MAVEN_CMD}" clean package -DskipTests

echo "Build successful."
echo "Next step: ./run.sh"
