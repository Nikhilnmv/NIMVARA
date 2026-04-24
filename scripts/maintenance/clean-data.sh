#!/bin/bash

# clean-data.sh
# Wipes all Nimvara data (DB and Uploads) for a fresh start.
# Usage: ./clean-data.sh [--force]

set -e

# Configuration
DB_HOST=${DB_HOST:-localhost}
DB_PORT=${DB_PORT:-5433}
DB_NAME=${DB_NAME:-nimvara}
DB_USER=${DB_USER:-postgres}
export PGPASSWORD=${DB_PASSWORD:-postgres}

echo "========================================================"
echo "  ⚠️  Nimvara Data Wipe Utility"
echo "========================================================"
echo ""
echo "  This will PERMANENTLY DELETE:"
echo "    • All database tables and data"
echo "    • All uploaded files"
echo ""

# Confirmation prompt (unless --force is passed)
if [ "$1" != "--force" ]; then
    read -p "  Are you sure you want to continue? (y/N) " -n 1 -r
    echo ""
    if [[ ! $REPLY =~ ^[Yy]$ ]]; then
        echo ""
        echo "  ❌ Aborted."
        exit 0
    fi
fi
echo ""

# 1. Kill backend if running
echo "[1/3] Checking for running backend process on port 8080..."
PID=$(lsof -ti:8080 2>/dev/null || true)
if [ ! -z "$PID" ]; then
    echo "      Killing PID $PID..."
    kill -9 $PID 2>/dev/null || true
    echo "      ✅ Process stopped."
else
    echo "      No process found on port 8080."
fi

# 2. Clear Uploads
echo "[2/3] Clearing uploads directory..."
SCRIPT_DIR="$( cd "$( dirname "${BASH_SOURCE[0]}" )" && pwd )"
PROJECT_ROOT="$( dirname "$( dirname "$SCRIPT_DIR" )" )"
UPLOAD_DIR="$PROJECT_ROOT/apps/backend/uploads"

if [ -d "$UPLOAD_DIR" ]; then
    rm -rf "$UPLOAD_DIR"/*
    echo "      ✅ Uploads cleared."
else
    mkdir -p "$UPLOAD_DIR"
    echo "      ✅ Uploads directory created."
fi
touch "$UPLOAD_DIR/.gitkeep"

# 3. Reset Database Schema
echo "[3/3] Resetting database schema..."
psql -h $DB_HOST -p $DB_PORT -U $DB_USER -d $DB_NAME -c "DROP SCHEMA public CASCADE; CREATE SCHEMA public;"

echo "========================================================"
echo "  ✅ System reset complete."
echo "  All database tables and uploaded files have been deleted."
echo "  Run ./run.sh to restart (Flyway will recreate the schema)."
echo "========================================================"
