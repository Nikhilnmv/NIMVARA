# Focus AI Contract

## Purpose

This document defines the contract between the Nimvara Spring Boot backend and the Nimvara AI service for focus-session tracking.

The backend remains the source of truth for:
- authentication and ownership
- focus target validation
- session persistence
- report, event, and screenshot persistence
- points and challenge triggers

The AI service is responsible for:
- webcam tracking
- engagement classification
- timeline generation
- screenshot capture
- raw session analytics export

## Versioned API

Preferred base URL:

- `/api/v1`

Legacy unversioned routes remain available in the AI service for compatibility, but new backend integration uses the versioned paths.

## Health and readiness

`GET /api/v1/health`

The AI service health endpoint now reports both liveness and tracker readiness.
This is the contract the backend Focus Hub uses before allowing session start.

Example ready response:

```json
{
  "status": "running",
  "service": "nimvara-ai-service",
  "ready": true,
  "message": "AI tracking dependencies are available."
}
```

Example not-ready response:

```json
{
  "status": "running",
  "service": "nimvara-ai-service",
  "ready": false,
  "message": "AI tracking runtime is not ready. Missing Python modules: cv2, mediapipe. Current Python: 3.13.6."
}
```

## Start Session

`POST /api/v1/session/start`

Request:

```json
{
  "user_id": 12,
  "target_type": "STANDALONE",
  "target_id": null,
  "target_label": "Independent Focus Session",
  "mode": "gui",
  "window_mode": "small"
}
```

Response:

```json
{
  "session_id": "SESSION_20260409_171500",
  "status": "started",
  "mode": "gui",
  "window_mode": "small",
  "target_type": "STANDALONE",
  "target_id": null
}
```

### Default popup behavior

The normal Nimvara flow starts the AI tracker in GUI mode with the same popup
camera monitor used by the standalone AI tracker. The popup appears
automatically when the session starts and shows:

- live webcam feed
- face mesh and landmarks
- bounding box and head-pose markers
- engagement, fatigue, distraction, and focus overlays

The popup window is the primary place where the student sees live monitoring.
The web app should not replace it with an in-page fake viewer.

## Monitor control

`GET /api/v1/session/{sessionId}/monitor`

Returns:
- current AI monitor mode
- current window mode
- whether the popup window is visible
- whether the tracker thread is still running

`POST /api/v1/session/{sessionId}/monitor`

Request:

```json
{
  "window_mode": "fullscreen"
}
```

This endpoint exists for backend recovery/control, but the normal student flow
relies on the popup tracker window itself rather than a web-page mode selector.

## Stop Session

`POST /api/v1/session/stop`

Request:

```json
{
  "session_id": "SESSION_20260409_171500"
}
```

Response:
- full AI-generated session summary

The backend uses this response as the primary summary payload for final session import.

## Read Report

`GET /api/v1/session/{sessionId}/report`

Returns the full AI summary for active or completed sessions.

## Read Timeline

`GET /api/v1/session/{sessionId}/timeline`

Returns:
- timestamps
- engagement scores
- engagement states

## Read Screenshot Metadata

`GET /api/v1/session/{sessionId}/screenshots`

Returns screenshot metadata only.

## Read Screenshot Binary

`GET /api/v1/session/{sessionId}/screenshots/file/{filename}`

The AI service serves a screenshot file only if that filename is already part of the session's screenshot metadata.

The backend imports screenshot binaries from this endpoint into backend-controlled storage and never exposes raw AI filesystem paths to the user.

## Backend Mapping Rules

### Focus targets

Backend sends:
- `target_type`
- `target_id`
- `target_label`

Supported target types today:
- `STANDALONE`
- `WORKSPACE`
- `COURSE`

### Engagement states

Backend persists the AI state vocabulary directly:
- `FOCUSED`
- `NORMAL`
- `TIRED`
- `DROWSY`
- `DISTRACTED`
- `AWAY`

### Session lifecycle

Normal integrated mode:
1. backend validates target ownership or standalone mode
2. backend checks AI readiness via `/api/v1/health`
3. backend creates local focus session
4. backend starts AI session
5. backend stores `ai_session_id`
6. student stops session from backend
7. backend stops AI session
8. backend imports report, timeline, and screenshots
9. backend finalizes session
10. backend awards points and emits challenge trigger

The preferred product flow is standalone focus. Context-bound sessions remain
supported, but a module or course is not required to start monitoring.

### Popup interaction

Inside the popup tracker window, the student can use the original AI tracker
shortcuts:

- `M` mesh
- `B` bounding box
- `E` eye landmarks
- `O` mouth landmarks
- `H` head pose
- `F` fatigue overlay
- `L` eye stats
- `Y` yawn stats
- `D` distraction overlay
- `V` movement overlay
- `A` activity overlay
- `S` screenshot

### Failure behavior

- If AI start fails: backend session creation rolls back.
- If AI stop fails and no report can be fetched: backend marks the session `STOP_FAILED`.
- If AI stop succeeds but import is incomplete: backend marks the session `STOP_PENDING_IMPORT`.
- Retry import uses the stored `ai_session_id`.

## Storage

Imported screenshots are stored under backend-controlled local storage using paths like:

- `focus-screenshots/user-{userId}/session-{sessionId}/...`

The backend serves screenshots only through authenticated focus routes.
