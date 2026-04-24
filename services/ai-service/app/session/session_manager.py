import time
import datetime
import uuid
import logging

logger = logging.getLogger(__name__)


class SessionManager:
    """
    Manages the lifecycle of a tracking session.
    
    Responsibilities:
    - Generate unique session IDs
    - Track session start/end times and duration
    - Accumulate session-level metrics from per-frame features
    - Produce a final session summary dictionary
    """

    def __init__(self):
        self.session_id = None
        self.start_time = None
        self.end_time = None
        self.is_active = False

        # Histories (appended every logging interval)
        self.engagement_score_history = []
        self.engagement_state_history = []
        self.fatigue_history = []
        self.distraction_history = []
        self.activity_history = []

        # Cumulative counters
        self.yawn_count = 0
        self.look_away_count = 0
        self.movement_events = 0

        # Peak / min trackers
        self.peak_engagement = 0
        self.min_engagement = 100

        # State duration accumulators (seconds)
        self.focus_time = 0.0
        self.distraction_time = 0.0
        self.fatigue_time = 0.0
        self.away_time = 0.0

        # Rolling helpers
        self._last_looking_away = False
        self._last_yawn_count = 0
        self._last_movement_score = 0.0
        self._last_update_time = None

    # ------------------------------------------------------------------
    # Lifecycle
    # ------------------------------------------------------------------

    def start_session(self):
        """Begin a new tracking session."""
        now = datetime.datetime.now()
        self.session_id = f"SESSION_{now.strftime('%Y%m%d_%H%M%S')}"
        self.start_time = time.time()
        self._last_update_time = self.start_time
        self.is_active = True
        logger.info(f"Session started: {self.session_id}")
        return self.session_id

    def end_session(self):
        """Finalise and close the current session."""
        if not self.is_active:
            return None
        self.end_time = time.time()
        self.is_active = False
        logger.info(f"Session ended: {self.session_id}  Duration: {self.get_duration():.1f}s")
        return self.generate_session_summary()

    # ------------------------------------------------------------------
    # Per-frame update (called every frame from the main loop)
    # ------------------------------------------------------------------

    def update(self, features, current_time):
        """
        Accumulate per-frame metrics into session-level counters.
        This is lightweight and designed to be called every frame.
        """
        if not self.is_active or not features:
            return

        dt = current_time - self._last_update_time if self._last_update_time else 0.0
        self._last_update_time = current_time

        # Accumulate state durations
        state = features.get("engagement_state", "NORMAL")
        if state in ("FOCUSED", "NORMAL"):
            self.focus_time += dt
        elif state == "DISTRACTED":
            self.distraction_time += dt
        elif state in ("TIRED", "DROWSY"):
            self.fatigue_time += dt
        elif state == "AWAY":
            self.away_time += dt

        # Track peak / min engagement
        score = features.get("engagement_score", 0)
        if score > self.peak_engagement:
            self.peak_engagement = score
        if score < self.min_engagement and score > 0:
            self.min_engagement = score

        # Track look-away events (rising edge)
        looking_away = features.get("looking_away", False)
        if looking_away and not self._last_looking_away:
            self.look_away_count += 1
        self._last_looking_away = looking_away

        # Track yawn count (cumulative from mouth detector – take the max)
        current_yawn = features.get("yawn_count", 0)
        if current_yawn > self._last_yawn_count:
            self.yawn_count = current_yawn
            self._last_yawn_count = current_yawn

        # Track movement events (score spikes above 30 → event)
        mv_score = features.get("movement_score", 0.0)
        if mv_score > 30 and self._last_movement_score <= 30:
            self.movement_events += 1
        self._last_movement_score = mv_score

    # ------------------------------------------------------------------
    # Periodic logging snapshot (called every ~1 second by SessionLogger)
    # ------------------------------------------------------------------

    def record_snapshot(self, features, timestamp):
        """Store a periodic snapshot of engagement metrics."""
        self.engagement_score_history.append({
            "timestamp": timestamp,
            "score": features.get("engagement_score", 0)
        })
        self.engagement_state_history.append({
            "timestamp": timestamp,
            "state": features.get("engagement_state", "NORMAL")
        })
        self.fatigue_history.append({
            "timestamp": timestamp,
            "level": features.get("fatigue_level", "NORMAL")
        })
        self.distraction_history.append({
            "timestamp": timestamp,
            "level": features.get("distraction_level", "LOW")
        })
        self.activity_history.append({
            "timestamp": timestamp,
            "level": features.get("activity_level", "NORMAL")
        })

    # ------------------------------------------------------------------
    # Helpers
    # ------------------------------------------------------------------

    def get_duration(self):
        """Return session duration in seconds."""
        if self.start_time is None:
            return 0.0
        end = self.end_time if self.end_time else time.time()
        return end - self.start_time

    def get_formatted_duration(self):
        """Return session duration as MM:SS string."""
        secs = int(self.get_duration())
        return f"{secs // 60:02d}:{secs % 60:02d}"

    def get_average_engagement(self):
        """Compute mean engagement from history."""
        if not self.engagement_score_history:
            return 0.0
        return sum(e["score"] for e in self.engagement_score_history) / len(self.engagement_score_history)

    # ------------------------------------------------------------------
    # Summary generation
    # ------------------------------------------------------------------

    def generate_session_summary(self):
        """
        Build a comprehensive session summary dictionary suitable for
        JSON export and future API response payloads.
        """
        duration = self.get_duration()
        avg_engagement = self.get_average_engagement()

        focus_pct = (self.focus_time / duration * 100) if duration > 0 else 0
        distraction_pct = (self.distraction_time / duration * 100) if duration > 0 else 0
        fatigue_pct = (self.fatigue_time / duration * 100) if duration > 0 else 0
        away_pct = (self.away_time / duration * 100) if duration > 0 else 0

        start_dt = datetime.datetime.fromtimestamp(self.start_time).isoformat() if self.start_time else None
        end_dt = datetime.datetime.fromtimestamp(self.end_time).isoformat() if self.end_time else None

        # State transition count
        state_transitions = 0
        for i in range(1, len(self.engagement_state_history)):
            if self.engagement_state_history[i]["state"] != self.engagement_state_history[i - 1]["state"]:
                state_transitions += 1

        return {
            "session_id": self.session_id,
            "start_time": start_dt,
            "end_time": end_dt,
            "duration": round(duration, 2),
            "duration_formatted": self.get_formatted_duration(),

            "engagement_scores": [e["score"] for e in self.engagement_score_history],
            "engagement_states": [e["state"] for e in self.engagement_state_history],

            "focus_time": round(self.focus_time, 2),
            "distraction_time": round(self.distraction_time, 2),
            "fatigue_time": round(self.fatigue_time, 2),
            "away_time": round(self.away_time, 2),

            "focus_percentage": round(focus_pct, 1),
            "distraction_percentage": round(distraction_pct, 1),
            "fatigue_percentage": round(fatigue_pct, 1),
            "away_percentage": round(away_pct, 1),

            "average_engagement": round(avg_engagement, 1),
            "peak_engagement": self.peak_engagement,
            "min_engagement": self.min_engagement,

            "yawn_count": self.yawn_count,
            "look_away_count": self.look_away_count,
            "movement_events": self.movement_events,
            "state_transitions": state_transitions,
        }
