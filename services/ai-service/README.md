# Nimvara AI Service (services/ai-service)

FastAPI service for focus-session AI processing and integration endpoints.

## Runtime requirement

- Python `3.11`
- A virtual environment under `services/ai-service/.venv`

The tracking stack depends on `opencv-python` and `mediapipe`. Do not use the
system Python `3.13` runtime for the real service setup.

## Recommended setup

From the repo root:

```bash
./scripts/dev/setup-ai-service.sh
```

This creates `services/ai-service/.venv` with Python 3.11 and installs:
- `opencv-python`
- `mediapipe`
- `fastapi`
- `uvicorn`
- the remaining AI service requirements

If Python 3.11 is missing, install it first:

```bash
brew install python@3.11
```

## API mode

```bash
./scripts/dev/run-ai-service.sh --api
```

Health:

```bash
curl -s http://localhost:8000/health
curl -s http://localhost:8000/api/v1/health
```

Expected healthy response:

```json
{
  "status": "running",
  "service": "nimvara-ai-service",
  "ready": true
}
```

If `ready` is `false`, the service is up but the tracker runtime is not usable.
The response will tell you which Python modules are missing.

## Camera popup behavior

The normal Nimvara focus flow starts the same live OpenCV popup window used by
the standalone tracker. It should show:

- webcam feed
- face mesh and landmarks
- bounding box
- head pose
- live engagement/session overlays

Useful popup shortcuts:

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

## Tracker mode (optional)

```bash
./scripts/dev/run-ai-service.sh --tracker
```

## Notes

- Runtime caches are written to `.cache/`.
- `--clean` clears `sessions/`, `logs/`, and `data/screenshots/`.
- Python virtual env directories are intentionally ignored.
- `run.sh` prefers `.venv/bin/python` automatically when present.
- The API now exposes readiness explicitly, so the backend Focus Hub can block
  session start when the AI tracker runtime is unavailable.
