# Dev Scripts

- `build-backend.sh` - build Spring backend using Java 21 wrapper
- `run-backend.sh` - start local PostgreSQL (if needed) and run backend
- `setup-ai-service.sh` - create `services/ai-service/.venv` with Python 3.11 and install AI dependencies
- `run-ai-service.sh` - start the AI service using the repo-local AI runtime

Root `build.sh` and `run.sh` delegate to these scripts.
