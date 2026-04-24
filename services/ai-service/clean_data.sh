#!/bin/bash

# Script to delete recorded session data
# Targets: logs/, sessions/, and data/screenshots/

# Get the directory where the script is located
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" &> /dev/null && pwd)"

echo "🗑️  Cleaning up session data in: $SCRIPT_DIR"

cd "$SCRIPT_DIR" || exit 1

# Function to clear directory contents safely
clear_dir() {
    local DIR=$1
    if [ -d "$DIR" ]; then
        echo "Cleaning $DIR..."
        rm -rf "$DIR"/*
        # Ensure .gitkeep or similar exists if needed, but usually just clearing is fine
        echo "✅ Cleared $DIR"
    else
        echo "⚠️  Directory $DIR does not exist. Skipping."
    fi
}

# Clear the specified directories
clear_dir "logs"
clear_dir "sessions"
clear_dir "data/screenshots"

echo "✨ Cleanup complete!"
