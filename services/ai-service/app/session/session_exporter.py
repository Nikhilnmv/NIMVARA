import os
import json
import csv
import datetime
import logging

logger = logging.getLogger(__name__)

BASE_DIR = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
SESSIONS_DIR = os.path.join(BASE_DIR, "sessions")


class SessionExporter:
    """
    Exports session data produced by SessionManager to disk in JSON and CSV
    formats, organised under a per-session folder.

    Folder structure produced:
        sessions/
            SESSION_YYYYMMDD_HHMMSS/
                session_summary.json
                engagement_scores.csv
                engagement_states.csv
                session_log.json
    """

    def __init__(self, sessions_root=None):
        self.sessions_root = sessions_root or SESSIONS_DIR

    # ------------------------------------------------------------------
    # Public API
    # ------------------------------------------------------------------

    def export(self, session_manager):
        """
        Full export pipeline — writes all session artefacts to disk.

        Args:
            session_manager: A SessionManager instance (session must be ended).
        Returns:
            Path to the session export folder, or None on failure.
        """
        if session_manager.session_id is None:
            logger.warning("Cannot export: no session ID.")
            return None

        summary = session_manager.generate_session_summary()
        session_dir = self._ensure_session_dir(session_manager.session_id)

        self._export_session_summary(session_dir, summary)
        self._export_engagement_scores_csv(session_dir, session_manager.engagement_score_history)
        self._export_engagement_states_csv(session_dir, session_manager.engagement_state_history)
        self._export_session_log(session_dir, session_manager)

        logger.info(f"Session data exported to {session_dir}")
        return session_dir

    def get_api_payload(self, session_manager):
        """
        Return a JSON-serialisable dictionary suitable for sending to a
        backend API (e.g., Nimvara Spring Boot service).
        """
        summary = session_manager.generate_session_summary()
        # Trim large arrays for the API payload
        api_data = dict(summary)
        # Keep only last 500 score/state entries to bound payload size
        api_data["engagement_scores"] = api_data["engagement_scores"][-500:]
        api_data["engagement_states"] = api_data["engagement_states"][-500:]
        api_data["_api_version"] = "1.0"
        api_data["_exported_at"] = datetime.datetime.now().isoformat()
        return api_data

    # ------------------------------------------------------------------
    # Internal helpers
    # ------------------------------------------------------------------

    def _ensure_session_dir(self, session_id):
        path = os.path.join(self.sessions_root, session_id)
        os.makedirs(path, exist_ok=True)
        return path

    def _export_session_summary(self, session_dir, summary):
        filepath = os.path.join(session_dir, "session_summary.json")
        with open(filepath, "w") as f:
            json.dump(summary, f, indent=2)
        logger.info(f"  → session_summary.json")

    def _export_engagement_scores_csv(self, session_dir, score_history):
        filepath = os.path.join(session_dir, "engagement_scores.csv")
        with open(filepath, "w", newline="") as f:
            writer = csv.writer(f)
            writer.writerow(["timestamp", "engagement_score"])
            for entry in score_history:
                ts = datetime.datetime.fromtimestamp(entry["timestamp"]).isoformat()
                writer.writerow([ts, entry["score"]])
        logger.info(f"  → engagement_scores.csv  ({len(score_history)} rows)")

    def _export_engagement_states_csv(self, session_dir, state_history):
        filepath = os.path.join(session_dir, "engagement_states.csv")
        with open(filepath, "w", newline="") as f:
            writer = csv.writer(f)
            writer.writerow(["timestamp", "engagement_state"])
            for entry in state_history:
                ts = datetime.datetime.fromtimestamp(entry["timestamp"]).isoformat()
                writer.writerow([ts, entry["state"]])
        logger.info(f"  → engagement_states.csv  ({len(state_history)} rows)")

    def _export_session_log(self, session_dir, session_manager):
        """
        Writes a comprehensive session log JSON containing all history arrays
        (scores, states, fatigue, distraction, activity).
        """
        filepath = os.path.join(session_dir, "session_log.json")

        def _serialize_history(history):
            """Convert timestamps to ISO strings for JSON."""
            out = []
            for entry in history:
                row = dict(entry)
                row["timestamp"] = datetime.datetime.fromtimestamp(row["timestamp"]).isoformat()
                out.append(row)
            return out

        log_data = {
            "session_id": session_manager.session_id,
            "engagement_scores": _serialize_history(session_manager.engagement_score_history),
            "engagement_states": _serialize_history(session_manager.engagement_state_history),
            "fatigue_history": _serialize_history(session_manager.fatigue_history),
            "distraction_history": _serialize_history(session_manager.distraction_history),
            "activity_history": _serialize_history(session_manager.activity_history),
        }

        with open(filepath, "w") as f:
            json.dump(log_data, f, indent=2)
        logger.info(f"  → session_log.json")
