# Day 11 — FastAPI Service + API Endpoints + Nimvara Integration Layer

Convert the standalone Nimvara AI webcam tracker into a FastAPI microservice that the Nimvara Spring Boot backend can communicate with over REST.

## User Review Required

> [!IMPORTANT]
> **Background Threading for Webcam**: The current `WebcamTracker` runs a blocking `cv2.imshow` GUI loop. For the API service, the webcam tracking must run in a **background thread** without the OpenCV GUI window (headless mode). The OpenCV window will not be used when sessions are started via API — tracking will run purely in the background, processing frames and accumulating engagement data. Is this acceptable, or do you also want the GUI window to open when a session is started via API?

> [!IMPORTANT]
> **Single Session Concurrency**: The current architecture uses a single camera. The API will support only **one active session at a time**. Starting a new session while one is active will return an error. Is this acceptable for your use case?

> [!WARNING]
> **Screenshot Capture**: The current system only saves screenshots when the user manually presses `S`. There is no automatic screenshot-on-deduction logic yet in the codebase. The screenshots endpoint will return screenshots from the `data/screenshots/` directory. We can add a simple auto-capture stub that records the reason, but actual point deduction screenshots would need additional work beyond Day 11. Should we add a placeholder for this?

## Proposed Changes

### Pydantic API Models

#### [NEW] [api_models.py](file:///Users/nikhilsmac/Documents/Projects/Nimvara/Nimvara%20Ai%20service/app/models/api_models.py)

Pydantic models for request/response validation:
- `StartSessionRequest` — `user_id: int`, `module_id: int`
- `StopSessionRequest` — `session_id: str`
- `SessionStartResponse` — `session_id: str`, `status: str`
- `SessionSummaryResponse` — Full analytics payload (duration, focus_time, distraction_time, fatigue_time, away_time, average_engagement, peak/min engagement, events, engagement_scores, engagement_states, screenshots)
- `SessionEvent` — Individual event entry (time, reason, points_deducted, screenshot)
- `ScreenshotEvent` — Screenshot metadata (time, reason, image_path)
- `EngagementTimeline` — Timeline arrays (timestamps, engagement_scores, engagement_states)
- `HealthResponse` — `status: str`, `service: str`

---

### API Service Layer

#### [NEW] [app.py](file:///Users/nikhilsmac/Documents/Projects/Nimvara/Nimvara%20Ai%20service/app/api/app.py)

FastAPI application entry point:
- Create `FastAPI` instance with title, version, CORS middleware
- Register route blueprints from `session_routes`, `analytics_routes`, `health_routes`
- App serves at `0.0.0.0:8000`
- Entry point: `uvicorn app.api.app:app --reload --port 8000`

#### [NEW] [session_routes.py](file:///Users/nikhilsmac/Documents/Projects/Nimvara/Nimvara%20Ai%20service/app/api/routes/session_routes.py)

Session lifecycle endpoints:
- `POST /session/start` — Accepts `StartSessionRequest`, creates a `TrackingService` instance, starts webcam tracking in background thread, returns `session_id` + `status: "started"`
- `POST /session/stop` — Accepts `StopSessionRequest`, stops the active tracking thread, generates session summary via `SessionManager.end_session()`, exports data via `SessionExporter`, returns full `SessionSummaryResponse`

#### [NEW] [analytics_routes.py](file:///Users/nikhilsmac/Documents/Projects/Nimvara/Nimvara%20Ai%20service/app/api/routes/analytics_routes.py)

Session analytics endpoints:
- `GET /session/{session_id}/report` — Returns complete session summary (reads from exported session JSON or in-memory if session just ended)
- `GET /session/{session_id}/timeline` — Returns `EngagementTimeline` (timestamps, scores, states arrays)
- `GET /session/{session_id}/screenshots` — Returns list of `ScreenshotEvent` objects

#### [NEW] [health_routes.py](file:///Users/nikhilsmac/Documents/Projects/Nimvara/Nimvara%20Ai%20service/app/api/routes/health_routes.py)

Health check endpoint:
- `GET /health` — Returns `{ "status": "running", "service": "nimvara-ai-service" }`

#### [NEW] [\_\_init\_\_.py](file:///Users/nikhilsmac/Documents/Projects/Nimvara/Nimvara%20Ai%20service/app/api/__init__.py)

Package init for `api`.

#### [NEW] [\_\_init\_\_.py](file:///Users/nikhilsmac/Documents/Projects/Nimvara/Nimvara%20Ai%20service/app/api/routes/__init__.py)

Package init for `api.routes`.

---

### Tracking Service (Background Webcam Processing)

#### [NEW] [tracking_service.py](file:///Users/nikhilsmac/Documents/Projects/Nimvara/Nimvara%20Ai%20service/app/api/tracking_service.py)

Core service that wraps the existing `WebcamTracker` logic for headless API usage:
- Initializes all detection modules (FaceDetector, EyeTracker, MouthDetector, HeadPoseEstimator, MovementDetector)
- Initializes FeatureAggregator, EngagementScorer, EngagementClassifier
- Initializes SessionManager, SessionLogger, SessionExporter
- Runs the webcam processing loop in a **background thread** (no OpenCV GUI)
- Provides `start()`, `stop()` methods
- `stop()` returns the session summary + export path
- Stores session events, screenshots metadata in-memory for API retrieval
- Auto-captures screenshots on significant engagement drops (looking away, high distraction)

---

### Configuration & Dependencies

#### [MODIFY] [requirements.txt](file:///Users/nikhilsmac/Documents/Projects/Nimvara/Nimvara%20Ai%20service/requirements.txt)

Add (already present but verify):
- `fastapi`
- `uvicorn`
- `pydantic` (bundled with fastapi but explicit)
- `python-multipart` (for form data support)

#### [MODIFY] [README.md](file:///Users/nikhilsmac/Documents/Projects/Nimvara/Nimvara%20Ai%20service/README.md)

Add Day 11 section covering:
- How to run the API server
- All API endpoints with request/response examples
- Integration flow with Nimvara Spring Boot backend
- Session lifecycle via API
- Health check usage
- Example analytics JSON

---

## Architecture

```mermaid
graph TD
    A["Spring Boot<br/>(Nimvara Backend)"] -->|REST API| B["FastAPI<br/>(Nimvara AI Service)"]
    B --> C["TrackingService"]
    C --> D["FaceDetector"]
    C --> E["EyeTracker"]
    C --> F["MouthDetector"]
    C --> G["HeadPoseEstimator"]
    C --> H["MovementDetector"]
    C --> I["FeatureAggregator"]
    C --> J["EngagementScorer"]
    C --> K["EngagementClassifier"]
    C --> L["SessionManager"]
    C --> M["SessionLogger"]
    C --> N["SessionExporter"]
    
    B -->|POST /session/start| C
    B -->|POST /session/stop| C
    B -->|GET /session/report| N
    B -->|GET /session/timeline| L
    B -->|GET /session/screenshots| C
    B -->|GET /health| B
```

## New Files Summary

| File | Purpose |
| --- | --- |
| `app/models/api_models.py` | Pydantic request/response models |
| `app/api/__init__.py` | API package init |
| `app/api/app.py` | FastAPI application entry point |
| `app/api/tracking_service.py` | Background webcam tracking service |
| `app/api/routes/__init__.py` | Routes package init |
| `app/api/routes/session_routes.py` | Session start/stop endpoints |
| `app/api/routes/analytics_routes.py` | Report, timeline, screenshots endpoints |
| `app/api/routes/health_routes.py` | Health check endpoint |

## Open Questions

> [!IMPORTANT]
> 1. **GUI Mode vs Headless**: Should API-triggered sessions run headless (no OpenCV window), or should the webcam GUI also appear? Headless is recommended for server deployment.
> 2. **Points System**: The prompt mentions `points_earned` and `points_deducted` but the current codebase doesn't have a points system. Should we add a basic stub or omit it from the response?
> 3. **Screenshot Auto-Capture**: Should we implement automatic screenshot capture on engagement drops (e.g., LOOKING_AWAY events), or just return any manually captured screenshots?

## Verification Plan

### Automated Tests
1. Start the FastAPI server: `uvicorn app.api.app:app --reload --port 8000`
2. Test health endpoint: `curl http://localhost:8000/health`
3. Test session start: `curl -X POST http://localhost:8000/session/start -H "Content-Type: application/json" -d '{"user_id": 1, "module_id": 3}'`
4. Wait a few seconds for tracking data
5. Test session stop: `curl -X POST http://localhost:8000/session/stop -H "Content-Type: application/json" -d '{"session_id": "<session_id>"}'`
6. Test session report: `curl http://localhost:8000/session/<session_id>/report`
7. Test timeline: `curl http://localhost:8000/session/<session_id>/timeline`
8. Test screenshots: `curl http://localhost:8000/session/<session_id>/screenshots`

### Manual Verification
- Verify all endpoints return proper JSON with correct structure
- Verify session lifecycle works end-to-end via API
- Confirm webcam captures frames in background thread
- Check exported session files are created in `sessions/` directory
