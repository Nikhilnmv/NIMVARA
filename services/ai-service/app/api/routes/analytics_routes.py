"""
Analytics retrieval endpoints — query data from active or completed sessions.

GET /session/{session_id}/report      →  Full session summary
GET /session/{session_id}/timeline    →  Engagement score/state over time
GET /session/{session_id}/screenshots →  Screenshot event metadata
"""

from fastapi import APIRouter, HTTPException
from fastapi.responses import FileResponse
import os
import json
import sys

sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__)))))
from models.api_models import (
    SessionSummaryResponse,
    EngagementTimeline,
    ScreenshotEvent,
    DeductionEvent,
)
from api.routes.session_routes import _get_session_service, _get_active_service

router = APIRouter(prefix="/session", tags=["Analytics"])

_PROJECT_ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__)))))
_SESSIONS_DIR = os.path.join(_PROJECT_ROOT, "sessions")


def _find_service_or_disk(session_id: str):
    """
    Try to find session data — first from in-memory service instances,
    then fall back to exported JSON on disk.
    Returns (service_or_None, disk_summary_or_None).
    """
    svc = _get_session_service(session_id)
    if svc:
        return svc, None

    # Fall back to disk
    summary_path = os.path.join(_SESSIONS_DIR, session_id, "session_summary.json")
    if os.path.exists(summary_path):
        with open(summary_path, "r") as f:
            return None, json.load(f)

    return None, None


# ---------------------------------------------------------------------------
# Endpoints
# ---------------------------------------------------------------------------

@router.get("/{session_id}/report", response_model=SessionSummaryResponse)
async def get_session_report(session_id: str):
    """
    Return the full session summary for a given session ID.
    Works for both active (in-memory) and completed (disk-exported) sessions.
    """
    svc, disk_summary = _find_service_or_disk(session_id)

    if svc:
        summary = svc.get_summary()
        if summary is None:
            raise HTTPException(status_code=404, detail=f"Session '{session_id}' summary is not yet available")
    elif disk_summary:
        summary = disk_summary
    else:
        raise HTTPException(status_code=404, detail=f"Session '{session_id}' not found")

    return SessionSummaryResponse(
        session_id=summary.get("session_id", session_id),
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
            DeductionEvent(**e) if isinstance(e, dict) else e
            for e in summary.get("deduction_events", [])
        ],
        screenshots=[
            ScreenshotEvent(**s) if isinstance(s, dict) else s
            for s in summary.get("screenshots", [])
        ],
        engagement_scores=summary.get("engagement_scores", []),
        engagement_states=summary.get("engagement_states", []),
    )


@router.get("/{session_id}/timeline", response_model=EngagementTimeline)
async def get_engagement_timeline(session_id: str):
    """
    Return engagement score + state arrays over time for charting.
    Available for active (live) and completed sessions.
    """
    svc, disk_summary = _find_service_or_disk(session_id)

    if svc:
        timeline = svc.get_timeline()
        return EngagementTimeline(**timeline)

    if disk_summary:
        # Disk export doesn't have timestamps array — derive from session log
        log_path = os.path.join(_SESSIONS_DIR, session_id, "session_log.json")
        timestamps = []
        scores = []
        states = []
        if os.path.exists(log_path):
            with open(log_path, "r") as f:
                log_data = json.load(f)
            for entry in log_data.get("engagement_scores", []):
                timestamps.append(entry.get("timestamp", ""))
                scores.append(entry.get("score", 0))
            for entry in log_data.get("engagement_states", []):
                states.append(entry.get("state", "NORMAL"))
        else:
            scores = disk_summary.get("engagement_scores", [])
            states = disk_summary.get("engagement_states", [])

        return EngagementTimeline(
            session_id=session_id,
            timestamps=timestamps,
            engagement_scores=scores,
            engagement_states=states,
        )

    raise HTTPException(status_code=404, detail=f"Session '{session_id}' not found")


@router.get("/{session_id}/screenshots", response_model=list[ScreenshotEvent])
async def get_session_screenshots(session_id: str):
    """
    Return list of auto-captured screenshot events for a session.
    """
    svc, disk_summary = _find_service_or_disk(session_id)

    if svc:
        events = svc.get_screenshots()
        return [ScreenshotEvent(**s) if isinstance(s, dict) else s for s in events]

    if disk_summary:
        raw = disk_summary.get("screenshots", [])
        return [ScreenshotEvent(**s) if isinstance(s, dict) else s for s in raw]

    raise HTTPException(status_code=404, detail=f"Session '{session_id}' not found")


@router.get("/{session_id}/screenshots/file/{filename}")
async def get_session_screenshot_file(session_id: str, filename: str):
    """
    Return a screenshot binary only when the filename is already part of the
    session's screenshot metadata. This keeps file access scoped to exported
    session artefacts instead of arbitrary filesystem paths.
    """
    svc, disk_summary = _find_service_or_disk(session_id)

    if svc:
        screenshots = svc.get_screenshots()
    elif disk_summary:
        screenshots = disk_summary.get("screenshots", [])
    else:
        raise HTTPException(status_code=404, detail=f"Session '{session_id}' not found")

    allowed_paths = {
        os.path.basename((item.get("image_path") if isinstance(item, dict) else item.image_path) or "")
        for item in screenshots
    }
    if filename not in allowed_paths:
        raise HTTPException(status_code=404, detail="Screenshot not found for session")

    image_path = os.path.join(_PROJECT_ROOT, "data", "screenshots", filename)
    if not os.path.exists(image_path):
        raise HTTPException(status_code=404, detail="Screenshot file missing")

    return FileResponse(image_path, media_type="image/png", filename=filename)
