#!/bin/bash

# Nimvara Stop Script
# Stops both the Spring Boot backend (port 8080) and AI service (port 8000).
# Uses graceful shutdown (SIGTERM) first, then SIGKILL after a timeout.
#
# Usage: ./stop.sh

echo "=========================================================="
echo "  🛑 Stopping Nimvara Services"
echo "=========================================================="
echo ""

STOPPED=0

stop_port() {
    local port=$1
    local name=$2
    
    if lsof -Pi :$port -sTCP:LISTEN -t >/dev/null 2>&1; then
        PID=$(lsof -ti:$port)
        echo "📍 Found $name on port $port (PID: $PID)"
        
        # Graceful shutdown first (SIGTERM)
        kill -15 $PID 2>/dev/null
        
        # Wait up to 5 seconds for graceful shutdown
        for i in $(seq 1 5); do
            if ! kill -0 $PID 2>/dev/null; then
                echo "   ✅ $name stopped gracefully"
                STOPPED=$((STOPPED + 1))
                return 0
            fi
            sleep 1
        done
        
        # Force kill if still running
        kill -9 $PID 2>/dev/null
        if [ $? -eq 0 ]; then
            echo "   ✅ $name force-stopped (SIGKILL)"
            STOPPED=$((STOPPED + 1))
        else
            echo "   ❌ Failed to stop $name"
        fi
    else
        echo "ℹ️  No $name running on port $port"
    fi
}

# Stop Backend (Spring Boot)
stop_port 8080 "Backend"

# Stop AI Service (FastAPI)
stop_port 8000 "AI Service"

echo ""
if [ $STOPPED -gt 0 ]; then
    echo "  Stopped $STOPPED service(s)."
else
    echo "  No services were running."
fi
echo ""
echo "  💡 To also stop PostgreSQL:"
echo "     docker compose -f infra/docker/postgres.local.yml down"
echo "=========================================================="
