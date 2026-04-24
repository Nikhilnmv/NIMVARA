import cv2
import time
import os
import logging
import datetime
import sys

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

BASE_DIR = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
LOG_DIR = os.path.join(BASE_DIR, 'logs')
os.makedirs(LOG_DIR, exist_ok=True)

LOG_FILE = os.path.join(LOG_DIR, 'app.log')
logging.basicConfig(level=logging.INFO, format='%(asctime)s - %(levelname)s - %(message)s', handlers=[logging.FileHandler(LOG_FILE), logging.StreamHandler(sys.stdout)])
logger = logging.getLogger(__name__)

SCREENSHOT_DIR = os.path.join(BASE_DIR, 'data', 'screenshots')
os.makedirs(SCREENSHOT_DIR, exist_ok=True)


class WebcamTracker:
    def __init__(self, camera_id=0):
        self.camera_id = camera_id
        self.cap = None
        self.running = False
        
        self.frames_processed = 0
        self.start_time = 0
        self.last_log_time = 0
        self.last_agg_log_time = 0
        
        self.face_detector = FaceDetector()
        self.last_face_time = 0
        self.is_face_present = False
        self.face_detections_session = 0
        
        self.eye_tracker = EyeTracker()
        self.ear_readings_count = 0
        self.total_ear_sum = 0.0

        self.mouth_detector = MouthDetector()

        self.movement_detector = MovementDetector()

        self.head_pose = HeadPoseEstimator()
        
        self.feature_aggregator = FeatureAggregator()
        self.engagement_scorer = EngagementScorer()
        self.engagement_classifier = EngagementClassifier()
        
        # Day 10: Session system
        self.session_manager = SessionManager()
        self.session_logger = SessionLogger(self.session_manager)
        self.session_exporter = SessionExporter()
        
        self.last_activity_level = "STILL"
        self.last_fatigue_level = "NORMAL"
        self.last_distraction_level = "LOW"
        
        # Toggles
        self.show_mesh = True
        self.show_bbox = True
        self.show_eye_landmarks = True
        self.show_mouth_landmarks = True
        self.show_head_pose = True
        self.show_fatigue_status = True  # F
        self.show_eye_stats = True       # L
        self.show_yawn_stats = True     # Y
        self.show_distraction_overlay = True # D
        self.show_movement_overlay = True # V
        self.show_activity_level = True   # A

    def start(self):
        logger.info("Initializing webcam capture system...")
        try:
            self.cap = cv2.VideoCapture(self.camera_id)
            if not self.cap.isOpened():
                return False
            self.running = True
            logger.info("Camera started successfully.")
            return True
        except Exception as e:
            return False

    def save_screenshot(self, frame):
        timestamp = datetime.datetime.now().strftime("%Y%m%d_%H%M%S")
        filename = f"capture_{timestamp}.jpg"
        filepath = os.path.join(SCREENSHOT_DIR, filename)
        cv2.imwrite(filepath, frame)
        logger.info(f"Screenshot saved to {filepath}")

    def run(self):
        if not self.running:
            return

        # Day 10: Start session
        self.session_manager.start_session()

        self.start_time = time.time()
        self.last_log_time = self.start_time
        self.last_agg_log_time = self.start_time
        
        width = int(self.cap.get(cv2.CAP_PROP_FRAME_WIDTH))
        height = int(self.cap.get(cv2.CAP_PROP_FRAME_HEIGHT))
        resolution_text = f"{width}x{height}"

        window_name = "Nimvara AI Tracking - Webcam Feed"
        cv2.namedWindow(window_name, cv2.WINDOW_NORMAL)

        try:
            while self.running:
                ret, frame = self.cap.read()
                if not ret: break
                
                self.frames_processed += 1
                current_time = time.time()
                time_elapsed = current_time - self.start_time
                
                detection_results = self.face_detector.detect_faces(frame)
                eye_results = None
                mouth_results = None
                head_results = None
                movement_results = None
                
                if detection_results["face_detected"]:
                    self.last_face_time = current_time
                    if not self.is_face_present:
                        self.is_face_present = True
                        self.face_detections_session += 1
                        logger.info("User entered frame.")
                        
                    eye_results = self.eye_tracker.track(detection_results["landmarks"], width, height)
                    mouth_results = self.mouth_detector.track(detection_results["landmarks"], width, height)
                    head_results = self.head_pose.estimate(detection_results["landmarks"], width, height)
                    movement_results = self.movement_detector.track(frame, True, detection_results["bbox"], head_results)

                    if head_results and self.show_head_pose:
                        frame = self.head_pose.draw_head_pose(frame, head_results["nose_draw_pt"], head_results["z_draw_pt"])

                    if eye_results:
                        self.ear_readings_count += 1
                        self.total_ear_sum += eye_results["avg_ear"]
                        if self.show_eye_landmarks:
                            frame = self.eye_tracker.draw_landmarks(frame, eye_results["left_coords"], eye_results["right_coords"])

                    if mouth_results:
                        if self.show_mouth_landmarks:
                            frame = self.mouth_detector.draw_landmarks(frame, detection_results["landmarks"])

                else:
                    if self.is_face_present and (current_time - self.last_face_time > 2.0):
                        self.is_face_present = False
                        logger.info("Face lost. User left frame.")
                    
                    movement_results = self.movement_detector.track(frame, False, None, None)

                # Day 7: Aggregate all features
                features = self.feature_aggregator.update(
                    current_time, 
                    self.is_face_present, 
                    eye_results, 
                    mouth_results, 
                    head_results, 
                    movement_results
                )

                # Day 8: Calculate Engagement Score
                engagement_metrics = self.engagement_scorer.calculate_engagement_score(features)
                if engagement_metrics:
                    features.update(engagement_metrics)

                # Day 9: Classify Engagement State & Extract Session Intel
                state_metrics = self.engagement_classifier.classify_engagement_state(features, current_time)
                if state_metrics:
                    features.update(state_metrics)
                    
                session_summary = self.engagement_classifier.get_session_summary(features)
                if session_summary:
                    features.update(session_summary)

                # Day 10: Update session manager & logger (every frame)
                self.session_manager.update(features, current_time)
                self.session_logger.log(features, current_time)

                # Overlays and Drawing Logic
                if self.show_mesh and detection_results["landmarks"]:
                    frame = self.face_detector.draw_landmarks(frame, detection_results["landmarks"])
                if self.show_bbox:
                    frame = self.face_detector.draw_bounding_box(
                        frame, detection_results["bbox"], 
                        is_detected=self.is_face_present, confidence=detection_results.get("confidence", 0.0)
                    )

                fps = self.frames_processed / time_elapsed if time_elapsed > 0 else 0.0
                
                # Setup Display Data Arrays
                # --- LEFT OVERLAY: Individual Metrics ---
                left_overlay = []
                left_overlay.append(f"FPS: {fps:.0f}")
                left_overlay.append(f"Resolution: {resolution_text}")
                
                if eye_results and self.show_eye_stats:
                    left_overlay.append(f"Eye Status: {features.get('eye_state', 'OPEN')}")
                    left_overlay.append(f"EAR: {features.get('ear', 0.0):.2f}")

                if mouth_results and self.show_yawn_stats:
                    yawn_status = "YAWNING" if features.get('is_yawning', False) else "NORMAL"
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

                # --- RIGHT OVERLAY: Aggregated Session Metrics ---
                right_overlay = []
                right_overlay.append(f"Session: {self.session_manager.session_id or 'N/A'}")
                right_overlay.append(f"Session Time: {self.session_manager.get_formatted_duration()}")
                right_overlay.append(f"Engagement Score: {features.get('engagement_score', 0):.0f}")
                right_overlay.append(f"State: {features.get('engagement_state', 'NORMAL')}")
                right_overlay.append(f"Average: {self.session_manager.get_average_engagement():.0f}")
                right_overlay.append(f"Trend: {features.get('engagement_trend', 'Stable')}")
                
                if self.show_fatigue_status:
                    right_overlay.append("---")
                    right_overlay.append(f"Fatigue: {features.get('fatigue_level', 'NORMAL')}")
                    right_overlay.append(f"Fatigue Time: {self._fmt_secs(self.session_manager.fatigue_time)}")
                
                if self.show_distraction_overlay:
                    right_overlay.append("---")
                    right_overlay.append(f"Distraction: {features.get('distraction_level', 'LOW')}")
                    right_overlay.append(f"Distraction Time: {self._fmt_secs(self.session_manager.distraction_time)}")
                
                right_overlay.append("---")
                right_overlay.append(f"Focus Time: {self._fmt_secs(self.session_manager.focus_time)}")
                right_overlay.append(f"Activity State: {features.get('activity_level', 'NORMAL')}")

                # Render Left Overlay
                y0, dy = 30, 30
                for i, text in enumerate(left_overlay):
                    y = y0 + i * dy
                    cv2.putText(frame, text, (10, y), cv2.FONT_HERSHEY_SIMPLEX, 0.6, (0, 0, 0), 3, cv2.LINE_AA)
                    cv2.putText(frame, text, (10, y), cv2.FONT_HERSHEY_SIMPLEX, 0.6, (0, 255, 0), 2, cv2.LINE_AA)

                # Render Right Overlay (Aggregated signals)
                frame_w = frame.shape[1]
                right_margin = frame_w - 380
                for i, text in enumerate(right_overlay):
                    if text == "---":
                        continue
                    y = y0 + i * dy
                    color = (0, 255, 0)
                    
                    if "CALIBRATING" in text:
                        color = (255, 255, 0)  # Cyan
                    elif "AWAY" in text or "CLOSED" in text or "Declining" in text or "RESTLESS" in text or "State: AWAY" in text or "State: DROWSY" in text:
                        color = (0, 0, 255)
                    elif "HIGH" in text or "State: TIRED" in text or "State: DISTRACTED" in text:
                        color = (0, 165, 255)  # Orange/Yellow
                    elif "MEDIUM" in text or "DROWSY" in text or "LOW" in text or "SLIGHT" in text or "MOVING" in text or "State: NORMAL" in text:
                        color = (0, 255, 255)
                    elif "State: FOCUSED" in text:
                        color = (0, 255, 0)
                    elif "Session:" in text or "Session Time:" in text:
                        color = (255, 200, 100)  # Light blue for session info
                    elif "Engagement Score:" in text or "Average:" in text:
                        # Extract score value
                        try:
                            score_val = float(text.split(":")[1].strip())
                            if score_val >= 80: color = (0, 255, 0)        # Green
                            elif score_val >= 60: color = (144, 238, 144)  # Light Green
                            elif score_val >= 40: color = (0, 255, 255)    # Yellow
                            elif score_val >= 20: color = (0, 165, 255)    # Orange
                            else: color = (0, 0, 255)                      # Red
                        except:
                            pass
                        
                    cv2.putText(frame, text, (right_margin, y), cv2.FONT_HERSHEY_SIMPLEX, 0.7, (0, 0, 0), 3, cv2.LINE_AA)
                    cv2.putText(frame, text, (right_margin, y), cv2.FONT_HERSHEY_SIMPLEX, 0.7, color, 2, cv2.LINE_AA)


                # Log State Changes
                if features.get('state_changed_now', False):
                    logger.info(f"State Transition: {features.get('last_state')} -> {features.get('engagement_state')}")
                    
                if features["distraction_level"] != self.last_distraction_level:
                    logger.info(f"Distraction level changed to {features['distraction_level']}")
                    self.last_distraction_level = features["distraction_level"]

                if features["fatigue_level"] != self.last_fatigue_level:
                    logger.info(f"Fatigue level changed to {features['fatigue_level']}")
                    self.last_fatigue_level = features["fatigue_level"]

                if features["activity_level"] != self.last_activity_level:
                    logger.info(f"Activity level changed to {features['activity_level']}")
                    self.last_activity_level = features["activity_level"]

                # Periodic Feature Logging
                if current_time - self.last_agg_log_time >= 5.0:
                    self.last_agg_log_time = current_time
                    logger.info(f"Engagement State: {features.get('engagement_state', 'NORMAL')}")
                    logger.info(f"Engagement Score: {features.get('engagement_score', 0):.0f}")
                    logger.info(f"Focus Time: {self._fmt_secs(self.session_manager.focus_time)}")
                    logger.info(f"Distraction Time: {self._fmt_secs(self.session_manager.distraction_time)}")
                    logger.info(f"Average Engagement: {self.session_manager.get_average_engagement():.0f}")

                cv2.imshow(window_name, frame)

                key = cv2.waitKey(1) & 0xFF
                if key == ord('q') or key == 27:
                    break
                elif key == ord('s'):
                    self.save_screenshot(frame)
                elif key == ord('m'): self.show_mesh = not self.show_mesh
                elif key == ord('b'): self.show_bbox = not self.show_bbox
                elif key == ord('e'): self.show_eye_landmarks = not self.show_eye_landmarks
                elif key == ord('o'): self.show_mouth_landmarks = not self.show_mouth_landmarks
                elif key == ord('h'): self.show_head_pose = not self.show_head_pose
                elif key == ord('f'): self.show_fatigue_status = not self.show_fatigue_status
                elif key == ord('l'): self.show_eye_stats = not self.show_eye_stats
                elif key == ord('y'): self.show_yawn_stats = not self.show_yawn_stats
                elif key == ord('d'): self.show_distraction_overlay = not self.show_distraction_overlay
                elif key == ord('v'): self.show_movement_overlay = not self.show_movement_overlay
                elif key == ord('a'): self.show_activity_level = not self.show_activity_level

        except KeyboardInterrupt:
            logger.info("Keyboard interrupt received.")
        except Exception as e:
            logger.error(f"Error during tracking loop: {e}")
        finally:
            self.stop()

    def _fmt_secs(self, seconds):
        """Format seconds as H:MM:SS."""
        s = int(seconds)
        return f"{s // 3600}:{(s % 3600) // 60:02d}:{s % 60:02d}"

    def stop(self):
        # Day 10: End session and export data
        if self.session_manager.is_active:
            summary = self.session_manager.end_session()
            if summary:
                export_path = self.session_exporter.export(self.session_manager)
                logger.info(f"Session exported to: {export_path}")

                # Print summary to console
                logger.info("=" * 50)
                logger.info("SESSION SUMMARY")
                logger.info("=" * 50)
                logger.info(f"  Session ID:        {summary['session_id']}")
                logger.info(f"  Duration:          {summary['duration_formatted']}")
                logger.info(f"  Focus Time:        {self._fmt_secs(summary['focus_time'])}")
                logger.info(f"  Distraction Time:  {self._fmt_secs(summary['distraction_time'])}")
                logger.info(f"  Fatigue Time:      {self._fmt_secs(summary['fatigue_time'])}")
                logger.info(f"  Away Time:         {self._fmt_secs(summary['away_time'])}")
                logger.info(f"  Avg Engagement:    {summary['average_engagement']}")
                logger.info(f"  Peak Engagement:   {summary['peak_engagement']}")
                logger.info(f"  Min Engagement:    {summary['min_engagement']}")
                logger.info(f"  Yawns:             {summary['yawn_count']}")
                logger.info(f"  Look Away Events:  {summary['look_away_count']}")
                logger.info(f"  Movement Events:   {summary['movement_events']}")
                logger.info(f"  State Transitions: {summary['state_transitions']}")
                logger.info("=" * 50)

        if self.cap is not None:
            self.cap.release()
        cv2.destroyAllWindows()

if __name__ == "__main__":
    tracker = WebcamTracker(camera_id=0)
    if tracker.start():
        tracker.run()
