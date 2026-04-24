"""
Session lifecycle endpoints — start and stop tracking sessions.

POST /session/start  →  Create a new tracking session (headless or GUI)
POST /session/stop   →  Stop the active session and return analytics JSON

Concurrency: Only one session may be active at a time (single camera).
"""

from fastapi import APIRouter, HTTPException
import datetime
import sys
import os

sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__)))))
from models.api_models import (
    StartSessionRequest,
    StopSessionRequest,
    MonitorModeRequest,
    MonitorStatusResponse,
    SessionStartResponse,
    SessionSummaryResponse,
    DeductionEvent,
    ScreenshotEvent,
)
from api.runtime_checks import missing_tracking_dependencies, readiness_message, tracking_ready

if False:  # pragma: no cover
    from api.tracking_service import TrackingService

router = APIRouter(prefix="/session", tags=["Session"])

# ---------------------------------------------------------------------------
# Module-level session store (single active session)
# ---------------------------------------------------------------------------
_active_service: "TrackingService | None" = None
_completed_sessions: dict[str, "TrackingService"] = {}
_MAX_COMPLETED_SESSIONS = 50


def _evict_oldest_completed():
    """Remove oldest completed sessions when capacity is exceeded."""
    while len(_completed_sessions) > _MAX_COMPLETED_SESSIONS:
        oldest_key = next(iter(_completed_sessions))
        del _completed_sessions[oldest_key]


def _get_active_service() -> "TrackingService | None":
    return _active_service


def _get_session_service(session_id: str) -> "TrackingService | None":
    """Look up a service by session_id (active or completed)."""
    global _active_service
    if _active_service and _active_service.session_id == session_id:
        return _active_service
    return _completed_sessions.get(session_id)


def _build_tracking_service(*, session_id: str, user_id: int, target_type: str, target_id: int | None,
                            target_label: str | None, mode: str, window_mode: str):
    if not tracking_ready():
        raise HTTPException(
            status_code=503,
            detail={
                "error": "tracking_runtime_unavailable",
                "message": readiness_message(),
                "missing_dependencies": missing_tracking_dependencies(),
            },
        )

    try:
        from api.tracking_service import TrackingService
    except ModuleNotFoundError as exception:
        raise HTTPException(
            status_code=503,
            detail={
                "error": "tracking_runtime_unavailable",
                "message": f"Tracking runtime import failed: {exception}",
                "missing_dependencies": missing_tracking_dependencies(),
            },
        ) from exception

    return TrackingService(
        session_id=session_id,
        user_id=user_id,
        target_type=target_type,
        target_id=target_id,
        target_label=target_label,
        mode=mode,
        window_mode=window_mode,
    )


# ---------------------------------------------------------------------------
# Endpoints
# ---------------------------------------------------------------------------

@router.post("/start", response_model=SessionStartResponse)
async def start_session(request: StartSessionRequest):
    """
    Start a new focus tracking session.

    - Only one session can be active at a time.
    - Default mode is ``gui`` with a small popup window.
    - Standalone sessions are valid and do not require a target_id.
    """
    global _active_service

    if _active_service:
        raise HTTPException(
            status_code=409,
            detail={
                "error": "session_already_active",
                "active_session_id": _active_service.session_id,
                "message": "A session is already active. Stop it before starting another one."
            }
        )

    # Generate session ID
    now = datetime.datetime.now()
    session_id = f"SESSION_{now.strftime('%Y%m%d_%H%M%S')}"

    service = _build_tracking_service(
        session_id=session_id,
        user_id=request.user_id,
        target_type=request.target_type,
        target_id=request.target_id,
        target_label=request.target_label,
        mode=request.mode,
        window_mode=request.window_mode,
    )
    try:
        service.start()
    except RuntimeError as exception:
        raise HTTPException(
            status_code=503,
            detail={
                "error": "tracking_start_failed",
                "message": str(exception),
            },
        ) from exception
    _active_service = service

    return SessionStartResponse(
        session_id=session_id,
        status="started",
        mode=request.mode,
        window_mode=request.window_mode,
        target_type=request.target_type,
        target_id=request.target_id,
    )


@router.get("/{session_id}/monitor", response_model=MonitorStatusResponse)
async def get_monitor_status(session_id: str):
    service = _get_session_service(session_id)
    if not service:
        raise HTTPException(
            status_code=404,
            detail={
                "error": "session_not_found",
                "message": f"No session with ID '{session_id}'"
            }
        )

    return MonitorStatusResponse(**service.get_monitor_status())


@router.post("/{session_id}/monitor", response_model=MonitorStatusResponse)
async def update_monitor_status(session_id: str, request: MonitorModeRequest):
    service = _get_active_service()
    if not service or service.session_id != session_id:
        raise HTTPException(
            status_code=404,
            detail={
                "error": "session_not_found",
                "message": f"No active session with ID '{session_id}'"
            }
        )

    if not service.is_running:
        raise HTTPException(
            status_code=409,
            detail={
                "error": "session_not_running",
                "message": "Cannot update monitor settings because the tracker is no longer running."
            }
        )

    return MonitorStatusResponse(**service.set_window_mode(request.window_mode))


@router.post("/stop", response_model=SessionSummaryResponse)
async def stop_session(request: StopSessionRequest):
    """
    Stop an active tracking session and return the full analytics JSON.

    The response contains engagement analytics + deduction events.
    The Spring Boot backend uses this to calculate points and store reports.
    """
    global _active_service

    if not _active_service or _active_service.session_id != request.session_id:
        raise HTTPException(
            status_code=404,
            detail={
                "error": "session_not_found",
                "message": f"No active session with ID '{request.session_id}'"
            }
        )

    summary = _active_service.stop()

    # Move to completed sessions store (with eviction)
    _completed_sessions[request.session_id] = _active_service
    _active_service = None
    _evict_oldest_completed()

    # Build response
    return SessionSummaryResponse(
        session_id=summary.get("session_id", request.session_id),
        start_time=summary.get("start_time"),
        end_time=summary.get("end_time"),
        duration=summary.get("duration", 0),
        duration_formatted=summary.get("duration_formatted"),
        focus_time=summary.get("focus_time", 0),
        distraction_time=summary.get("distraction_time", 0),
        fatigue_time=summary.get("fatigue_time", 0),
        away_time=summary.get("away_time", 0),
        focus_percentage=summary.get("focus_percentage", 0),
        distraction_percentage=summary.get("distraction_percentage", 0),
        fatigue_percentage=summary.get("fatigue_percentage", 0),
        away_percentage=summary.get("away_percentage", 0),
        average_engagement=summary.get("average_engagement", 0),
        peak_engagement=summary.get("peak_engagement", 0),
        min_engagement=summary.get("min_engagement", 100),
        yawn_count=summary.get("yawn_count", 0),
        look_away_count=summary.get("look_away_count", 0),
        movement_events=summary.get("movement_events", 0),
        state_transitions=summary.get("state_transitions", 0),
        deduction_events=[
            DeductionEvent(**e) for e in summary.get("deduction_events", [])
        ],
        screenshots=[
            ScreenshotEvent(**s) for s in summary.get("screenshots", [])
        ],
        engagement_scores=summary.get("engagement_scores", []),
        engagement_states=summary.get("engagement_states", []),
    )
