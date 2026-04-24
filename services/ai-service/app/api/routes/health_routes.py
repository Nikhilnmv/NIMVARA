"""
Health check endpoint for the Nimvara AI Service.

Used by:
  - Spring Boot backend connectivity tests
  - Deployment health probes
  - Monitoring systems
"""

from fastapi import APIRouter
import platform
import sys
import os

sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__)))))
from models.api_models import HealthResponse
from api.runtime_checks import missing_tracking_dependencies, readiness_message, tracking_ready

router = APIRouter()


@router.get("/health", response_model=HealthResponse, tags=["Health"])
async def health_check():
    """
    Returns the service status.
    Used by Spring Boot backend to verify AI service is reachable.
    """
    return HealthResponse(
        status="running",
        service="nimvara-ai-service",
        ready=tracking_ready(),
        message=readiness_message(),
        python_version=platform.python_version(),
        missing_dependencies=missing_tracking_dependencies(),
    )
