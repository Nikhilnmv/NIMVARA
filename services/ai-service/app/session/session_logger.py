import time
import logging

logger = logging.getLogger(__name__)


class SessionLogger:
    """
    Periodically samples engagement features and forwards them to the
    SessionManager for storage.

    The logger decides *when* to record (every ~1 second / 30 frames)
    while the SessionManager decides *what* to record.
    """

    def __init__(self, session_manager, interval_seconds=1.0, interval_frames=30):
        """
        Args:
            session_manager: SessionManager instance to delegate storage to.
            interval_seconds: Minimum time between log snapshots.
            interval_frames: Alternative frame-count interval.
        """
        self.session_manager = session_manager
        self.interval_seconds = interval_seconds
        self.interval_frames = interval_frames

        self._last_log_time = 0.0
        self._frames_since_last_log = 0
        self._total_snapshots = 0

    def log(self, features, current_time):
        """
        Called every frame. Decides whether enough time / frames have
        elapsed to record a snapshot.

        Args:
            features: The unified feature dictionary for this frame.
            current_time: Current epoch timestamp.
        """
        if not features or not self.session_manager.is_active:
            return

        self._frames_since_last_log += 1

        time_elapsed = current_time - self._last_log_time
        should_log = (
            time_elapsed >= self.interval_seconds
            or self._frames_since_last_log >= self.interval_frames
        )

        if should_log:
            self._last_log_time = current_time
            self._frames_since_last_log = 0
            self._total_snapshots += 1

            # Delegate actual recording to the session manager
            self.session_manager.record_snapshot(features, current_time)

            # Periodic terminal log (every 10 snapshots ≈ every 10 seconds)
            if self._total_snapshots % 10 == 0:
                logger.info(
                    f"[SessionLogger] Snapshot #{self._total_snapshots}  "
                    f"Score={features.get('engagement_score', 0):.0f}  "
                    f"State={features.get('engagement_state', 'NORMAL')}  "
                    f"Session={self.session_manager.get_formatted_duration()}"
                )

    def get_stats(self):
        """Return logger statistics."""
        return {
            "total_snapshots": self._total_snapshots,
            "interval_seconds": self.interval_seconds,
            "interval_frames": self.interval_frames,
        }
