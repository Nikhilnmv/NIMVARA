"""
TrackingService — process manager for the popup webcam tracker.

The actual OpenCV popup window is created by a dedicated child process so GUI
window creation happens on that process's main thread instead of inside the
FastAPI server thread.
"""

from __future__ import annotations

import datetime
import json
import logging
import os
import subprocess
import sys
import time

logger = logging.getLogger(__name__)

_APP_DIR = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
_PROJECT_ROOT = os.path.dirname(_APP_DIR)
_SESSIONS_DIR = os.path.join(_PROJECT_ROOT, "sessions")
os.makedirs(_SESSIONS_DIR, exist_ok=True)


class TrackingService:
    def __init__(self, session_id: str, user_id: int, target_type: str, target_id: int | None,
                 target_label: str | None = None,
                 mode: str = "gui", window_mode: str = "small", camera_id: int = 0):
        self.session_id = session_id
        self.user_id = user_id
        self.target_type = target_type
        self.target_id = target_id
        self.target_label = target_label
        self.mode = mode
        self.window_mode = window_mode
        self.camera_id = camera_id
        self._process: subprocess.Popen[str] | None = None

        self.session_dir = os.path.join(_SESSIONS_DIR, session_id)
        os.makedirs(self.session_dir, exist_ok=True)
        self.live_summary_path = os.path.join(self.session_dir, "live_summary.json")
        self.startup_status_path = os.path.join(self.session_dir, "startup_status.json")
        self.monitor_status_path = os.path.join(self.session_dir, "monitor_status.json")
        self.control_path = os.path.join(self.session_dir, "control.json")
        self.stop_flag_path = os.path.join(self.session_dir, "stop.flag")
        self.final_summary_path = os.path.join(self.session_dir, "session_summary.json")
        self.session_log_path = os.path.join(self.session_dir, "session_log.json")

    def start(self) -> str:
        self._clear_runtime_files()
        command = [
            sys.executable,
            "-m",
            "app.api.popup_tracking_worker",
            "--session-id", self.session_id,
            "--user-id", str(self.user_id),
            "--target-type", self.target_type,
            "--mode", self.mode,
            "--window-mode", self.window_mode,
            "--camera-id", str(self.camera_id),
        ]
        if self.target_id is not None:
            command.extend(["--target-id", str(self.target_id)])
        if self.target_label:
            command.extend(["--target-label", self.target_label])

        self._process = subprocess.Popen(
            command,
            cwd=_PROJECT_ROOT,
            stdout=subprocess.DEVNULL,
            stderr=subprocess.DEVNULL,
            text=True,
        )

        deadline = time.time() + 10
        while time.time() < deadline:
            if self._process.poll() is not None:
                status = self._read_json(self.startup_status_path)
                raise RuntimeError((status or {}).get("message") or "Popup tracker exited before startup completed")
            status = self._read_json(self.startup_status_path)
            if status:
                if status.get("ready"):
                    return self.session_id
                raise RuntimeError(status.get("message") or "Popup tracker failed during startup")
            time.sleep(0.1)

        self._terminate_process()
        raise RuntimeError("AI tracker startup timed out while opening the popup window")

    def stop(self) -> dict:
        open(self.stop_flag_path, "w").close()
        deadline = time.time() + 20
        while time.time() < deadline:
            if self._process is None or self._process.poll() is not None:
                break
            time.sleep(0.1)
        if self._process is not None and self._process.poll() is None:
            self._terminate_process()

        summary = self.get_summary()
        if summary:
            return summary
        return {"session_id": self.session_id, "error": "no_data"}

    @property
    def is_running(self) -> bool:
        return self._process is not None and self._process.poll() is None

    def get_summary(self) -> dict | None:
        return self._read_json(self.final_summary_path) or self._read_json(self.live_summary_path)

    def get_timeline(self) -> dict:
        summary = self.get_summary() or {}
        if os.path.exists(self.session_log_path):
            with open(self.session_log_path, "r") as handle:
                session_log = json.load(handle)
            return {
                "session_id": self.session_id,
                "timestamps": [self._format_timestamp(item.get("timestamp")) for item in session_log.get("engagement_scores", [])],
                "engagement_scores": [item.get("score", 0) for item in session_log.get("engagement_scores", [])],
                "engagement_states": [item.get("state", "NORMAL") for item in session_log.get("engagement_states", [])],
            }
        return {
            "session_id": self.session_id,
            "timestamps": summary.get("timestamps", []),
            "engagement_scores": summary.get("engagement_scores", []),
            "engagement_states": summary.get("engagement_states", []),
        }

    def get_screenshots(self) -> list[dict]:
        summary = self.get_summary() or {}
        return list(summary.get("screenshots", []))

    def get_deduction_events(self) -> list[dict]:
        summary = self.get_summary() or {}
        return list(summary.get("deduction_events", []))

    def get_monitor_status(self) -> dict:
        status = self._read_json(self.monitor_status_path)
        if status:
            status["running"] = self.is_running
            return status
        return {
            "session_id": self.session_id,
            "mode": self.mode,
            "window_mode": self.window_mode,
            "window_visible": False,
            "running": self.is_running,
        }

    def set_window_mode(self, window_mode: str) -> dict:
        if window_mode not in {"hidden", "small", "fullscreen"}:
            raise ValueError(f"Unsupported window mode: {window_mode}")
        with open(self.control_path, "w") as handle:
            json.dump({"window_mode": window_mode}, handle)
        time.sleep(0.2)
        return self.get_monitor_status()

    def _clear_runtime_files(self):
        for path in (
                self.live_summary_path,
                self.startup_status_path,
                self.monitor_status_path,
                self.control_path,
                self.stop_flag_path,
        ):
            if os.path.exists(path):
                os.remove(path)

    def _terminate_process(self):
        if self._process is None:
            return
        self._process.terminate()
        try:
            self._process.wait(timeout=5)
        except subprocess.TimeoutExpired:
            self._process.kill()
            self._process.wait(timeout=5)

    def _read_json(self, path: str) -> dict | None:
        if not os.path.exists(path):
            return None
        try:
            with open(path, "r") as handle:
                return json.load(handle)
        except json.JSONDecodeError:
            return None

    def _format_timestamp(self, raw: str | None) -> str:
        if not raw:
            return ""
        try:
            return datetime.datetime.fromisoformat(raw).strftime("%H:%M:%S")
        except ValueError:
            return raw
