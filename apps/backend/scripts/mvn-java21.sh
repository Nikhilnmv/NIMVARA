#!/bin/bash

set -euo pipefail

if ! command -v mvn >/dev/null 2>&1; then
    echo "Error: Maven is not installed or not on PATH."
    exit 1
fi

JAVA_21_HOME=""

if [ -n "${JAVA_HOME:-}" ] && [ -x "${JAVA_HOME}/bin/java" ]; then
    CURRENT_MAJOR=$("${JAVA_HOME}/bin/java" -version 2>&1 | awk -F[\".] '/version/ {print $2}')
    if [ "${CURRENT_MAJOR}" = "21" ]; then
        JAVA_21_HOME="${JAVA_HOME}"
    fi
fi

if [ -z "${JAVA_21_HOME}" ] && [ -x /usr/libexec/java_home ]; then
    JAVA_21_HOME=$(/usr/libexec/java_home -v 21 2>/dev/null || true)
fi

if [ -z "${JAVA_21_HOME}" ] && command -v java >/dev/null 2>&1; then
    CURRENT_MAJOR=$(java -version 2>&1 | awk -F[\".] '/version/ {print $2}')
    if [ "${CURRENT_MAJOR}" = "21" ]; then
        JAVA_21_HOME=$(dirname "$(dirname "$(command -v java)")")
    fi
fi

if [ -z "${JAVA_21_HOME}" ]; then
    echo "Error: Java 21 was not found."
    echo "Install a JDK 21 and rerun this command."
    exit 1
fi

export JAVA_HOME="${JAVA_21_HOME}"
export PATH="${JAVA_HOME}/bin:${PATH}"

echo "Using Java 21: ${JAVA_HOME}"
exec mvn "$@"
