"""
Runtime dependency checks for the Nimvara AI service.

The API should be able to boot and answer health probes even when the full
tracking stack is unavailable. These helpers keep that readiness logic in one
place so session routes can fail explicitly instead of crashing at import time.
"""

from __future__ import annotations

import importlib.util
import platform


TRACKING_DEPENDENCIES = (
    "cv2",
    "mediapipe",
    "numpy",
)


def missing_tracking_dependencies() -> list[str]:
    missing: list[str] = []
    for module_name in TRACKING_DEPENDENCIES:
        if importlib.util.find_spec(module_name) is None:
            missing.append(module_name)
    return missing


def tracking_ready() -> bool:
    return not missing_tracking_dependencies()


def readiness_message() -> str:
    missing = missing_tracking_dependencies()
    if not missing:
        return "AI tracking dependencies are available."
    joined = ", ".join(missing)
    return (
        f"AI tracking runtime is not ready. Missing Python modules: {joined}. "
        f"Current Python: {platform.python_version()}."
    )
