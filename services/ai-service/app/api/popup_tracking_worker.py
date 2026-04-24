import argparse
import cv2
import datetime
import json
import logging
import os
import sys
import time

_APP_DIR = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
_PROJECT_ROOT = os.path.dirname(_APP_DIR)
if _APP_DIR not in sys.path:
    sys.path.insert(0, _APP_DIR)

from detection.face_detector import FaceDetector
from detection.eye_tracker import EyeTracker
from detection.mouth_detector import MouthDetector
from detection.head_pose import HeadPoseEstimator
from detection.movement_detector import MovementDetector
from tracking.feature_aggregator import FeatureAggregator
from scoring.engagement_scorer import EngagementScorer
from scoring.engagement_classifier import EngagementClassifier
from session.session_manager import SessionManager
from session.session_logger import SessionLogger
from session.session_exporter import SessionExporter

logger = logging.getLogger(__name__)

SCREENSHOT_DIR = os.path.join(_PROJECT_ROOT, "data", "screenshots")
SESSIONS_DIR = os.path.join(_PROJECT_ROOT, "sessions")
LOG_DIR = os.path.join(_PROJECT_ROOT, "logs")
os.makedirs(SCREENSHOT_DIR, exist_ok=True)
os.makedirs(SESSIONS_DIR, exist_ok=True)
os.makedirs(LOG_DIR, exist_ok=True)


class PopupTrackingWorker:
    def __init__(self,
                 session_id: str,
                 user_id: int,
                 target_type: str,
                 target_id: int | None,
                 target_label: str | None,
                 mode: str,
                 window_mode: str,
                 camera_id: int = 0):
        self.session_id = session_id
        self.user_id = user_id
        self.target_type = target_type
        self.target_id = target_id
        self.target_label = target_label
        self.mode = mode
        self.window_mode = window_mode
        self.camera_id = camera_id
        self.window_name = "Nimvara Focus Monitor"
        self.window_visible = False

        self.session_dir = os.path.join(SESSIONS_DIR, session_id)
        os.makedirs(self.session_dir, exist_ok=True)
        self.live_summary_path = os.path.join(self.session_dir, "live_summary.json")
        self.monitor_status_path = os.path.join(self.session_dir, "monitor_status.json")
        self.startup_status_path = os.path.join(self.session_dir, "startup_status.json")
        self.control_path = os.path.join(self.session_dir, "control.json")
        self.stop_flag_path = os.path.join(self.session_dir, "stop.flag")

        self.face_detector = FaceDetector()
        self.eye_tracker = EyeTracker()
        self.mouth_detector = MouthDetector()
        self.head_pose = HeadPoseEstimator()
        self.movement_detector = MovementDetector()
        self.feature_aggregator = FeatureAggregator()
        self.engagement_scorer = EngagementScorer()
        self.engagement_classifier = EngagementClassifier()
        self.session_manager = SessionManager()
        self.session_logger = SessionLogger(self.session_manager)
        self.session_exporter = SessionExporter()

        self.deduction_events: list[dict] = []
        self.screenshot_events: list[dict] = []

        self._last_screenshot_time = 0.0
        self._screenshot_cooldown = 5.0
        self._last_engagement_state = "NORMAL"
        self._last_engagement_score = 80
        self._last_eyes_closed_flag = False
        self._last_looking_away_flag = False
        self._last_face_present = True

        self.is_face_present = False
        self.last_face_time = 0.0
        self.frames_processed = 0
        self.start_time = 0.0
        self.last_agg_log_time = 0.0
        self.last_live_write_time = 0.0
        self.last_activity_level = "STILL"
        self.last_fatigue_level = "NORMAL"
        self.last_distraction_level = "LOW"

        self.show_mesh = True
        self.show_bbox = True
        self.show_eye_landmarks = True
        self.show_mouth_landmarks = True
        self.show_head_pose = True
        self.show_fatigue_status = True
        self.show_eye_stats = True
        self.show_yawn_stats = True
        self.show_distraction_overlay = True
        self.show_movement_overlay = True
        self.show_activity_level = True

    def run(self):
        cap = None
        try:
            cap = cv2.VideoCapture(self.camera_id)
            if not cap.isOpened():
                self._write_startup(False, "Failed to open camera 0 for AI tracking. Check camera permissions and availability.")
                return 1

            width = int(cap.get(cv2.CAP_PROP_FRAME_WIDTH))
            height = int(cap.get(cv2.CAP_PROP_FRAME_HEIGHT))
            logger.info("Camera opened: %sx%s mode=%s", width, height, self.mode)

            self.start_time = time.time()
            self.last_agg_log_time = self.start_time
            self.last_live_write_time = self.start_time
            self.session_manager.session_id = self.session_id
            self.session_manager.start_time = self.start_time
            self.session_manager._last_update_time = self.start_time
            self.session_manager.is_active = True

            if self.window_mode != "hidden":
                cv2.namedWindow(self.window_name, cv2.WINDOW_NORMAL)
                self._apply_window_mode()
                self.window_visible = True

            self._write_monitor_status(running=True)
            self._write_startup(True, "Popup tracker started.")

            while not self._should_stop():
                ret, frame = cap.read()
                if not ret:
                    logger.warning("Camera frame read failed, retrying...")
                    time.sleep(0.05)
                    continue

                self.frames_processed += 1
                current_time = time.time()
                self._apply_control_updates()

                try:
                    self._process_frame(frame, width, height, current_time)
                except Exception as frame_error:
                    logger.error("Tracking frame processing error: %s", frame_error, exc_info=True)
                    time.sleep(0.1)
                    continue

                if current_time - self.last_live_write_time >= 1.0:
                    self._write_live_summary()
                    self._write_monitor_status(running=True)
                    self.last_live_write_time = current_time

            self._finalize_session()
            return 0
        except Exception as exception:
            logger.error("Popup worker failed: %s", exception, exc_info=True)
            if not os.path.exists(self.startup_status_path):
                self._write_startup(False, f"Popup tracker failed: {exception}")
            self._finalize_session(error_message=str(exception))
            return 1
        finally:
            if cap is not None:
                cap.release()
            try:
                cv2.destroyAllWindows()
            except Exception:
                pass
            self.window_visible = False
            self._write_monitor_status(running=False)
            logger.info("Tracking loop ended for session %s", self.session_id)

    def _process_frame(self, frame, width: int, height: int, current_time: float):
        detection_results = self.face_detector.detect_faces(frame)
        eye_results = None
        mouth_results = None
        head_results = None
        movement_results = None

        if detection_results["face_detected"]:
            self.last_face_time = current_time
            if not self.is_face_present:
                self.is_face_present = True
                logger.info("User entered frame.")
            eye_results = self.eye_tracker.track(detection_results["landmarks"], width, height)
            mouth_results = self.mouth_detector.track(detection_results["landmarks"], width, height)
            head_results = self.head_pose.estimate(detection_results["landmarks"], width, height)
            movement_results = self.movement_detector.track(frame, True, detection_results["bbox"], head_results)
        else:
            if self.is_face_present and (current_time - self.last_face_time > 2.0):
                self.is_face_present = False
                logger.info("Face lost. User left frame.")
            movement_results = self.movement_detector.track(frame, False, None, None)

        features = self.feature_aggregator.update(
            current_time, self.is_face_present, eye_results, mouth_results, head_results, movement_results
        )
        engagement_metrics = self.engagement_scorer.calculate_engagement_score(features)
        if engagement_metrics:
            features.update(engagement_metrics)
        state_metrics = self.engagement_classifier.classify_engagement_state(features, current_time)
        if state_metrics:
            features.update(state_metrics)
        session_summary = self.engagement_classifier.get_session_summary(features)
        if session_summary:
            features.update(session_summary)

        self.session_manager.update(features, current_time)
        self.session_logger.log(features, current_time)
        self._check_auto_screenshot(frame, features, current_time)

        if self.window_mode != "hidden":
            display_frame = frame.copy()
            self._decorate_gui_frame(
                display_frame,
                features,
                detection_results,
                eye_results,
                mouth_results,
                head_results,
                movement_results,
                width,
                height,
                current_time
            )
            cv2.imshow(self.window_name, display_frame)
            self.window_visible = True
            key = cv2.waitKey(1) & 0xFF
            self._handle_gui_key(key, frame)
        else:
            self.window_visible = False
            time.sleep(0.01)

    def _decorate_gui_frame(self,
                            frame,
                            features: dict,
                            detection_results: dict,
                            eye_results: dict | None,
                            mouth_results: dict | None,
                            head_results: dict | None,
                            movement_results: dict | None,
                            width: int,
                            height: int,
                            current_time: float):
        if self.show_mesh and detection_results["landmarks"]:
            frame = self.face_detector.draw_landmarks(frame, detection_results["landmarks"])
        if self.show_bbox:
            frame = self.face_detector.draw_bounding_box(
                frame,
                detection_results["bbox"],
                is_detected=self.is_face_present,
                confidence=detection_results.get("confidence", 0.0)
            )
        if head_results and self.show_head_pose:
            frame = self.head_pose.draw_head_pose(frame, head_results["nose_draw_pt"], head_results["z_draw_pt"])
        if eye_results and self.show_eye_landmarks:
            frame = self.eye_tracker.draw_landmarks(frame, eye_results["left_coords"], eye_results["right_coords"])
        if mouth_results and self.show_mouth_landmarks:
            frame = self.mouth_detector.draw_landmarks(frame, detection_results["landmarks"])

        time_elapsed = current_time - self.start_time if self.start_time else 0.0
        fps = self.frames_processed / time_elapsed if time_elapsed > 0 else 0.0
        resolution_text = f"{width}x{height}"

        left_overlay = [f"FPS: {fps:.0f}", f"Resolution: {resolution_text}"]
        if eye_results and self.show_eye_stats:
            left_overlay.append(f"Eye Status: {features.get('eye_state', 'OPEN')}")
            left_overlay.append(f"EAR: {features.get('ear', 0.0):.2f}")
        if mouth_results and self.show_yawn_stats:
            yawn_status = "YAWNING" if features.get("is_yawning", False) else "NORMAL"
            left_overlay.append(f"Mouth Status: {yawn_status}")
            left_overlay.append(f"MAR: {features.get('mar', 0.0):.2f}")
            left_overlay.append(f"Yawn Count: {features.get('yawn_count', 0)}")
            if features.get("mouth_open_duration", 0.0) > 0.5:
                left_overlay.append(f"Mouth Open Dur: {features.get('mouth_open_duration', 0.0):.1f}s")
        if head_results and self.show_head_pose:
            left_overlay.append(f"Yaw: {head_results['yaw']:.0f}")
            left_overlay.append(f"Pitch: {head_results['pitch']:.0f}")
            left_overlay.append(f"Head: {head_results.get('direction', 'FORWARD')}")
            left_overlay.append(f"Look Away Duration: {features.get('look_away_duration', 0.0):.1f}s")
        if movement_results and self.show_movement_overlay:
            left_overlay.append(f"Movement Score: {features.get('movement_score', 0.0):.0f}")
        if movement_results and self.show_activity_level:
            left_overlay.append(f"Activity Level: {features.get('activity_level', 'NORMAL')}")

        right_overlay = [
            f"Session: {self.session_manager.session_id or 'N/A'}",
            f"Session Time: {self.session_manager.get_formatted_duration()}",
            f"Engagement Score: {features.get('engagement_score', 0):.0f}",
            f"State: {features.get('engagement_state', 'NORMAL')}",
            f"Average: {self.session_manager.get_average_engagement():.0f}",
            f"Trend: {features.get('engagement_trend', 'Stable')}",
        ]
        if self.show_fatigue_status:
            right_overlay.extend(["---", f"Fatigue: {features.get('fatigue_level', 'NORMAL')}", f"Fatigue Time: {self._fmt_secs(self.session_manager.fatigue_time)}"])
        if self.show_distraction_overlay:
            right_overlay.extend(["---", f"Distraction: {features.get('distraction_level', 'LOW')}", f"Distraction Time: {self._fmt_secs(self.session_manager.distraction_time)}"])
        right_overlay.extend(["---", f"Focus Time: {self._fmt_secs(self.session_manager.focus_time)}", f"Activity State: {features.get('activity_level', 'NORMAL')}"])

        y0, dy = 30, 30
        for i, text in enumerate(left_overlay):
            y = y0 + i * dy
            cv2.putText(frame, text, (10, y), cv2.FONT_HERSHEY_SIMPLEX, 0.6, (0, 0, 0), 3, cv2.LINE_AA)
            cv2.putText(frame, text, (10, y), cv2.FONT_HERSHEY_SIMPLEX, 0.6, (0, 255, 0), 2, cv2.LINE_AA)

        frame_w = frame.shape[1]
        right_margin = frame_w - 380
        for i, text in enumerate(right_overlay):
            if text == "---":
                continue
            y = y0 + i * dy
            color = (0, 255, 0)
            if "CALIBRATING" in text:
                color = (255, 255, 0)
            elif "AWAY" in text or "CLOSED" in text or "Declining" in text or "RESTLESS" in text or "State: AWAY" in text or "State: DROWSY" in text:
                color = (0, 0, 255)
            elif "HIGH" in text or "State: TIRED" in text or "State: DISTRACTED" in text:
                color = (0, 165, 255)
            elif "MEDIUM" in text or "DROWSY" in text or "LOW" in text or "SLIGHT" in text or "MOVING" in text or "State: NORMAL" in text:
                color = (0, 255, 255)
            elif "State: FOCUSED" in text:
                color = (0, 255, 0)
            elif "Session:" in text or "Session Time:" in text:
                color = (255, 200, 100)
            elif "Engagement Score:" in text or "Average:" in text:
                try:
                    score_val = float(text.split(":")[1].strip())
                    if score_val >= 80:
                        color = (0, 255, 0)
                    elif score_val >= 60:
                        color = (144, 238, 144)
                    elif score_val >= 40:
                        color = (0, 255, 255)
                    elif score_val >= 20:
                        color = (0, 165, 255)
                    else:
                        color = (0, 0, 255)
                except Exception:
                    pass
            cv2.putText(frame, text, (right_margin, y), cv2.FONT_HERSHEY_SIMPLEX, 0.7, (0, 0, 0), 3, cv2.LINE_AA)
            cv2.putText(frame, text, (right_margin, y), cv2.FONT_HERSHEY_SIMPLEX, 0.7, color, 2, cv2.LINE_AA)

        if features.get("distraction_level") != self.last_distraction_level:
            logger.info("Distraction level changed to %s", features.get("distraction_level"))
            self.last_distraction_level = features.get("distraction_level")
        if features.get("fatigue_level") != self.last_fatigue_level:
            logger.info("Fatigue level changed to %s", features.get("fatigue_level"))
            self.last_fatigue_level = features.get("fatigue_level")
        if features.get("activity_level") != self.last_activity_level:
            logger.info("Activity level changed to %s", features.get("activity_level"))
            self.last_activity_level = features.get("activity_level")

        if current_time - self.last_agg_log_time >= 5.0:
            self.last_agg_log_time = current_time
            logger.info("Engagement State: %s", features.get("engagement_state", "NORMAL"))
            logger.info("Engagement Score: %.0f", features.get("engagement_score", 0))
            logger.info("Focus Time: %s", self._fmt_secs(self.session_manager.focus_time))
            logger.info("Distraction Time: %s", self._fmt_secs(self.session_manager.distraction_time))
            logger.info("Average Engagement: %.0f", self.session_manager.get_average_engagement())

    def _handle_gui_key(self, key: int, frame):
        if key == ord("q") or key == 27:
            open(self.stop_flag_path, "w").close()
        elif key == ord("s"):
            self._capture_manual_screenshot(frame)
        elif key == ord("m"):
            self.show_mesh = not self.show_mesh
        elif key == ord("b"):
            self.show_bbox = not self.show_bbox
        elif key == ord("e"):
            self.show_eye_landmarks = not self.show_eye_landmarks
        elif key == ord("o"):
            self.show_mouth_landmarks = not self.show_mouth_landmarks
        elif key == ord("h"):
            self.show_head_pose = not self.show_head_pose
        elif key == ord("f"):
            self.show_fatigue_status = not self.show_fatigue_status
        elif key == ord("l"):
            self.show_eye_stats = not self.show_eye_stats
        elif key == ord("y"):
            self.show_yawn_stats = not self.show_yawn_stats
        elif key == ord("d"):
            self.show_distraction_overlay = not self.show_distraction_overlay
        elif key == ord("v"):
            self.show_movement_overlay = not self.show_movement_overlay
        elif key == ord("a"):
            self.show_activity_level = not self.show_activity_level

    def _apply_control_updates(self):
        if not os.path.exists(self.control_path):
            return
        try:
            with open(self.control_path, "r") as handle:
                control = json.load(handle)
            desired_mode = control.get("window_mode")
            if desired_mode in {"hidden", "small", "fullscreen"} and desired_mode != self.window_mode:
                self.window_mode = desired_mode
                self._apply_window_mode()
            os.remove(self.control_path)
        except Exception as exception:
            logger.warning("Failed to apply popup control update: %s", exception)

    def _apply_window_mode(self):
        if self.window_mode == "hidden":
            try:
                cv2.destroyWindow(self.window_name)
            except Exception:
                pass
            self.window_visible = False
            return
        try:
            cv2.namedWindow(self.window_name, cv2.WINDOW_NORMAL)
        except Exception:
            pass
        if self.window_mode == "fullscreen":
            cv2.setWindowProperty(self.window_name, cv2.WND_PROP_FULLSCREEN, cv2.WINDOW_FULLSCREEN)
            self.window_visible = True
            return
        cv2.setWindowProperty(self.window_name, cv2.WND_PROP_FULLSCREEN, cv2.WINDOW_NORMAL)
        cv2.resizeWindow(self.window_name, 1280, 720)
        self.window_visible = True

    def _capture_manual_screenshot(self, frame):
        timestamp = datetime.datetime.now().strftime("%Y%m%d_%H%M%S")
        filename = f"capture_{timestamp}.jpg"
        filepath = os.path.join(SCREENSHOT_DIR, filename)
        try:
            cv2.imwrite(filepath, frame)
            logger.info("Manual screenshot saved to %s", filepath)
        except Exception as exception:
            logger.error("Manual screenshot write failed: %s", exception)

    def _check_auto_screenshot(self, frame, features: dict, current_time: float):
        if current_time - self._last_screenshot_time < self._screenshot_cooldown:
            return

        reason = None
        state = features.get("engagement_state", "NORMAL")
        score = features.get("engagement_score", 80)
        looking_away = features.get("looking_away", False)
        face_present = features.get("face_present", True)
        eye_state = features.get("eye_state", "OPEN")
        is_yawning = features.get("is_yawning", False)

        if state in ("DISTRACTED", "AWAY") and state != self._last_engagement_state:
            reason = f"STATE_{state}"
        elif looking_away and not self._last_looking_away_flag:
            reason = "LOOKING_AWAY"
        elif not face_present and self._last_face_present:
            reason = "FACE_LOST"
        elif eye_state == "CLOSED" and not self._last_eyes_closed_flag:
            reason = "EYES_CLOSED"
        elif is_yawning:
            reason = "YAWN"
        elif self._last_engagement_score - score > 20:
            reason = "SCORE_DROP"

        self._last_engagement_state = state
        self._last_engagement_score = score
        self._last_looking_away_flag = looking_away
        self._last_face_present = face_present
        self._last_eyes_closed_flag = eye_state == "CLOSED"

        if reason:
            self._capture_screenshot(frame, reason, current_time)

    def _capture_screenshot(self, frame, reason: str, current_time: float):
        ts = datetime.datetime.fromtimestamp(current_time)
        time_str = ts.strftime("%H:%M:%S")
        filename = f"{ts.strftime('%H_%M_%S')}_{reason}.png"
        filepath = os.path.join(SCREENSHOT_DIR, filename)
        try:
            cv2.imwrite(filepath, frame)
            logger.info("Auto-screenshot: %s  reason=%s", filename, reason)
        except Exception as exception:
            logger.error("Screenshot write failed: %s", exception)
            return

        rel_path = f"data/screenshots/{filename}"
        self.deduction_events.append({"time": time_str, "reason": reason, "screenshot": rel_path})
        self.screenshot_events.append({"time": time_str, "reason": reason, "image_path": rel_path})
        self._last_screenshot_time = current_time

    def _write_live_summary(self):
        summary = self._build_summary()
        with open(self.live_summary_path, "w") as handle:
            json.dump(summary, handle, indent=2)

    def _build_summary(self):
        summary = self.session_manager.generate_session_summary()
        summary["deduction_events"] = list(self.deduction_events)
        summary["screenshots"] = list(self.screenshot_events)
        summary["engagement_scores"] = [entry["score"] for entry in self.session_manager.engagement_score_history]
        summary["engagement_states"] = [entry["state"] for entry in self.session_manager.engagement_state_history]
        summary["timestamps"] = [
            datetime.datetime.fromtimestamp(entry["timestamp"]).strftime("%H:%M:%S")
            for entry in self.session_manager.engagement_score_history
        ]
        return summary

    def _write_monitor_status(self, running: bool):
        payload = {
            "session_id": self.session_id,
            "mode": "gui",
            "window_mode": self.window_mode,
            "window_visible": self.window_visible,
            "running": running,
        }
        with open(self.monitor_status_path, "w") as handle:
            json.dump(payload, handle, indent=2)

    def _write_startup(self, ready: bool, message: str):
        with open(self.startup_status_path, "w") as handle:
            json.dump({"ready": ready, "message": message}, handle, indent=2)

    def _should_stop(self):
        return os.path.exists(self.stop_flag_path)

    def _finalize_session(self, error_message: str | None = None):
        if self.session_manager.is_active:
            self.session_manager.end_session()
        export_path = self.session_exporter.export(self.session_manager)
        final_summary = self._build_summary()
        if error_message:
            final_summary["worker_error"] = error_message
        if export_path:
            summary_path = os.path.join(export_path, "session_summary.json")
            with open(summary_path, "w") as handle:
                json.dump(final_summary, handle, indent=2)
        with open(self.live_summary_path, "w") as handle:
            json.dump(final_summary, handle, indent=2)

    def _fmt_secs(self, seconds: float):
        total = int(seconds)
        return f"{total // 3600}:{(total % 3600) // 60:02d}:{total % 60:02d}"


def parse_args():
    parser = argparse.ArgumentParser()
    parser.add_argument("--session-id", required=True)
    parser.add_argument("--user-id", type=int, required=True)
    parser.add_argument("--target-type", required=True)
    parser.add_argument("--target-id", type=int)
    parser.add_argument("--target-label")
    parser.add_argument("--mode", default="gui")
    parser.add_argument("--window-mode", default="small")
    parser.add_argument("--camera-id", type=int, default=0)
    return parser.parse_args()


if __name__ == "__main__":
    args = parse_args()
    logging.basicConfig(
        level=logging.INFO,
        format="%(asctime)s - %(levelname)s - %(name)s - %(message)s",
        handlers=[
            logging.FileHandler(os.path.join(LOG_DIR, "api.log")),
            logging.StreamHandler(sys.stdout),
        ],
    )
    worker = PopupTrackingWorker(
        session_id=args.session_id,
        user_id=args.user_id,
        target_type=args.target_type,
        target_id=args.target_id,
        target_label=args.target_label,
        mode=args.mode,
        window_mode=args.window_mode,
        camera_id=args.camera_id,
    )
    raise SystemExit(worker.run())
