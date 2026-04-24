"""
Nimvara AI Service — FastAPI Application Entry Point

The microservice exposes REST endpoints for the Nimvara Spring Boot backend
to control focus tracking sessions and retrieve engagement analytics.

Run with:
    uvicorn app.api.app:app --reload --port 8000

Or from the project root with the helper script:
    ./run.sh --api
"""

import sys
import os
import logging

# ---------------------------------------------------------------------------
# Path setup — ensure app/ is on sys.path so that absolute imports like
# ``from detection.face_detector import FaceDetector`` work inside all
# submodules, matching the import style used by the standalone main.py.
# ---------------------------------------------------------------------------
_APP_DIR = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
if _APP_DIR not in sys.path:
    sys.path.insert(0, _APP_DIR)

from fastapi import FastAPI
from fastapi.middleware.cors import CORSMiddleware

from api.routes import session_routes, analytics_routes, health_routes

# ---------------------------------------------------------------------------
# Logging
# ---------------------------------------------------------------------------
_PROJECT_ROOT = os.path.dirname(_APP_DIR)
_LOG_DIR = os.path.join(_PROJECT_ROOT, "logs")
os.makedirs(_LOG_DIR, exist_ok=True)

logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s - %(levelname)s - %(name)s - %(message)s",
    handlers=[
        logging.FileHandler(os.path.join(_LOG_DIR, "api.log")),
        logging.StreamHandler(sys.stdout),
    ],
)
logger = logging.getLogger(__name__)

# ---------------------------------------------------------------------------
# FastAPI Application
# ---------------------------------------------------------------------------
app = FastAPI(
    title="Nimvara AI Service",
    description=(
        "AI-powered engagement tracking microservice for the Nimvara learning platform. "
        "Provides REST endpoints for starting/stopping focus sessions, "
        "retrieving engagement analytics, and serving session reports."
    ),
    version="1.0.0",
    docs_url="/docs",
    redoc_url="/redoc",
)

# ---------------------------------------------------------------------------
# CORS — allow the Spring Boot backend (and development frontends) to call us
# ---------------------------------------------------------------------------
app.add_middleware(
    CORSMiddleware,
    # Restrict to known callers. Add production origins here when deploying.
    allow_origins=[
        "http://localhost:8080",   # Spring Boot backend
        "http://localhost:3000",   # Frontend dev server (if applicable)
    ],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)

# ---------------------------------------------------------------------------
# Route registration
# ---------------------------------------------------------------------------
for prefix in ("", "/api/v1"):
    app.include_router(health_routes.router, prefix=prefix)
    app.include_router(session_routes.router, prefix=prefix)
    app.include_router(analytics_routes.router, prefix=prefix)

# ---------------------------------------------------------------------------
# Startup / shutdown events
# ---------------------------------------------------------------------------

@app.on_event("startup")
async def on_startup():
    logger.info("=" * 60)
    logger.info("  Nimvara AI Service — Starting")
    logger.info("  Endpoints: /api/v1/health, /api/v1/session/start, /api/v1/session/stop")
    logger.info("  Docs:      http://localhost:8000/docs")
    logger.info("=" * 60)


@app.on_event("shutdown")
async def on_shutdown():
    logger.info("Nimvara AI Service — Shutting down")


# ---------------------------------------------------------------------------
# Direct execution (development convenience)
# ---------------------------------------------------------------------------
if __name__ == "__main__":
    import uvicorn
    uvicorn.run(
        "app.api.app:app",
        host="0.0.0.0",
        port=8000,
        reload=True,
    )
