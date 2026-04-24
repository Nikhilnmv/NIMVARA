"""
Pydantic models for the Nimvara AI Service API.

Defines request/response schemas for session control, analytics retrieval,
and health check endpoints. These models provide automatic validation and
serialization for the FastAPI service layer.

Architecture note:
  - AI Service returns engagement analytics + deduction events only.
  - Points calculation is the responsibility of the Spring Boot backend.
"""

from pydantic import BaseModel, Field
from typing import List, Optional, Literal


# ---------------------------------------------------------------------------
# Request Models
# ---------------------------------------------------------------------------

class StartSessionRequest(BaseModel):
    """Request body for POST /session/start."""
    user_id: int = Field(..., description="Nimvara user ID")
    target_type: Literal["STANDALONE", "WORKSPACE", "COURSE"] = Field(..., description="Logical focus target type")
    target_id: Optional[int] = Field(None, description="Target ID within the Nimvara backend")
    target_label: Optional[str] = Field(None, description="Human-readable target title")
    mode: Literal["headless", "gui"] = Field(
        "gui",
        description="Tracking mode — 'headless' (no GUI, default for API) or 'gui' (OpenCV window)"
    )
    window_mode: Literal["hidden", "small", "fullscreen"] = Field(
        "small",
        description="Camera monitor window mode: hidden, small, or fullscreen"
    )


class StopSessionRequest(BaseModel):
    """Request body for POST /session/stop."""
    session_id: str = Field(..., description="Active session ID to stop")


class MonitorModeRequest(BaseModel):
    """Request body for POST /session/{session_id}/monitor."""
    window_mode: Literal["hidden", "small", "fullscreen"] = Field(
        ...,
        description="Desired camera monitor window mode"
    )


# ---------------------------------------------------------------------------
# Embedded Event Models
# ---------------------------------------------------------------------------

class DeductionEvent(BaseModel):
    """
    A deduction-worthy event recorded during a session.
    The AI service only records these events — actual point deductions
    are calculated by the Spring Boot backend.
    """
    time: str = Field(..., description="Timestamp of the event (HH:MM:SS)")
    reason: str = Field(..., description="Event type (e.g. LOOKING_AWAY, YAWN, FACE_LOST)")
    screenshot: Optional[str] = Field(None, description="Screenshot file path, if captured")


class ScreenshotEvent(BaseModel):
    """Metadata for a screenshot captured during a session."""
    time: str = Field(..., description="Capture timestamp (HH:MM:SS)")
    reason: str = Field(..., description="Trigger reason (e.g. LOOKING_AWAY, DISTRACTED)")
    image_path: str = Field(..., description="Relative screenshot file path")


# ---------------------------------------------------------------------------
# Response Models
# ---------------------------------------------------------------------------

class SessionStartResponse(BaseModel):
    """Response returned after starting a new session."""
    session_id: str
    status: str = "started"
    mode: str = "headless"
    window_mode: str = "hidden"
    target_type: Optional[str] = None
    target_id: Optional[int] = None


class MonitorStatusResponse(BaseModel):
    """Current monitor-window state for an active tracking session."""
    session_id: str
    mode: Literal["headless", "gui"] = "gui"
    window_mode: Literal["hidden", "small", "fullscreen"] = "small"
    window_visible: bool = False
    running: bool = False


class SessionSummaryResponse(BaseModel):
    """
    Full analytics payload returned when a session is stopped or when
    requesting a session report.  This is the primary data structure that
    the Nimvara Spring Boot backend consumes.

    Note: No points_earned / points_deducted fields — points are
    calculated by the backend using the analytics + deduction_events.
    """
    session_id: str
    start_time: Optional[str] = None
    end_time: Optional[str] = None

    duration: float = Field(0.0, description="Session duration in seconds")
    duration_formatted: Optional[str] = None

    focus_time: float = 0.0
    distraction_time: float = 0.0
    fatigue_time: float = 0.0
    away_time: float = 0.0

    focus_percentage: float = 0.0
    distraction_percentage: float = 0.0
    fatigue_percentage: float = 0.0
    away_percentage: float = 0.0

    average_engagement: float = 0.0
    peak_engagement: int = 0
    min_engagement: int = 100

    yawn_count: int = 0
    look_away_count: int = 0
    movement_events: int = 0
    state_transitions: int = 0

    deduction_events: List[DeductionEvent] = []
    screenshots: List[ScreenshotEvent] = []
    engagement_scores: List[float] = []
    engagement_states: List[str] = []


class EngagementTimeline(BaseModel):
    """Timeline arrays for charting engagement over time."""
    session_id: str
    timestamps: List[str] = []
    engagement_scores: List[float] = []
    engagement_states: List[str] = []


class HealthResponse(BaseModel):
    """Response for GET /health."""
    status: str = "running"
    service: str = "nimvara-ai-service"
    ready: bool = True
    message: str = "AI service is ready"
    python_version: Optional[str] = None
    missing_dependencies: List[str] = []
