import cv2
import numpy as np
import time

from config.landmark_config import HEAD_POSE_LANDMARKS


class HeadPoseEstimator:
    def __init__(self):
        # 3D generic facial model points (standard anthropometric model)
        # Nose tip, Chin, Left eye left corner, Right eye right corner,
        # Left Mouth corner, Right mouth corner
        self.model_points = np.array([
            (0.0, 0.0, 0.0),             # Nose tip
            (0.0, -330.0, -65.0),        # Chin
            (-225.0, 170.0, -135.0),     # Left eye left corner
            (225.0, 170.0, -135.0),      # Right eye right corner
            (-150.0, -150.0, -125.0),    # Left mouth corner
            (150.0, -150.0, -125.0)      # Right mouth corner
        ], dtype=np.float64)

        # Smoothing buffers (5-frame moving average)
        self.yaw_history = []
        self.pitch_history = []
        self.SMOOTH_FRAMES = 5

        # Auto-calibration: capture neutral baseline from first N frames
        self.calibration_frames = 0
        self.CALIBRATION_FRAME_COUNT = 30  # ~1-2 seconds at 18 FPS
        self.calibration_yaw_samples = []
        self.calibration_pitch_samples = []
        self.baseline_yaw = 0.0
        self.baseline_pitch = 0.0
        self.is_calibrated = False

        # Look-away state tracking
        self.look_away_start_time = None
        self.looking_away = False
        self.look_away_count = 0

    def get_head_direction(self, yaw, pitch):
        """Classify head direction using calibrated, smoothed angles."""
        # Wide forward zone to tolerate natural movement
        if -20 < yaw < 20 and -15 < pitch < 15:
            return "FORWARD"
        elif 20 <= yaw < 35:
            return "SLIGHT_RIGHT"
        elif -35 < yaw <= -20:
            return "SLIGHT_LEFT"
        elif yaw >= 35:
            return "RIGHT"
        elif yaw <= -35:
            return "LEFT"
        elif pitch >= 15:
            return "DOWN"
        elif pitch <= -15:
            return "UP"
        else:
            return "FORWARD"

    def estimate(self, landmarks, frame_w, frame_h):
        if not landmarks:
            return None

        # 1. Extract 2D image points from landmarks
        image_points = np.array([
            (landmarks[idx].x * frame_w, landmarks[idx].y * frame_h)
            for idx in HEAD_POSE_LANDMARKS
        ], dtype=np.float64)

        # 2. Camera intrinsic matrix approximation
        focal_length = frame_w
        center = (frame_w / 2.0, frame_h / 2.0)
        camera_matrix = np.array([
            [focal_length, 0, center[0]],
            [0, focal_length, center[1]],
            [0, 0, 1]
        ], dtype=np.float64)
        dist_coeffs = np.zeros((4, 1))

        # 3. Solve PnP
        success, rvec, tvec = cv2.solvePnP(
            self.model_points, image_points,
            camera_matrix, dist_coeffs,
            flags=cv2.SOLVEPNP_ITERATIVE
        )
        if not success:
            return None

        # 4. Get rotation matrix and extract Euler angles using RQDecomp3x3
        #    This gives CORRECT angles in degrees directly, unlike manual atan2.
        rmat, _ = cv2.Rodrigues(rvec)
        angles, _, _, _, _, _ = cv2.RQDecomp3x3(rmat)

        raw_pitch = angles[0]   # rotation around X-axis (up/down)
        raw_yaw = angles[1]     # rotation around Y-axis (left/right)
        roll = angles[2]        # rotation around Z-axis (head tilt)

        # 5. Auto-calibration: learn the neutral baseline from first N frames
        if not self.is_calibrated:
            self.calibration_yaw_samples.append(raw_yaw)
            self.calibration_pitch_samples.append(raw_pitch)
            self.calibration_frames += 1

            if self.calibration_frames >= self.CALIBRATION_FRAME_COUNT:
                self.baseline_yaw = sum(self.calibration_yaw_samples) / len(self.calibration_yaw_samples)
                self.baseline_pitch = sum(self.calibration_pitch_samples) / len(self.calibration_pitch_samples)
                self.is_calibrated = True

        # 6. Subtract baseline to get relative angles
        relative_yaw = raw_yaw - self.baseline_yaw
        relative_pitch = raw_pitch - self.baseline_pitch

        # 7. Smooth the relative angles with a moving average
        self.yaw_history.append(relative_yaw)
        self.pitch_history.append(relative_pitch)
        if len(self.yaw_history) > self.SMOOTH_FRAMES:
            self.yaw_history.pop(0)
            self.pitch_history.pop(0)

        smooth_yaw = sum(self.yaw_history) / len(self.yaw_history)
        smooth_pitch = sum(self.pitch_history) / len(self.pitch_history)

        # 8. Classify direction
        direction = self.get_head_direction(smooth_yaw, smooth_pitch)

        # 9. Time-based look-away detection (only after calibration)
        current_time = time.time()

        if self.is_calibrated and direction != "FORWARD":
            if self.look_away_start_time is None:
                self.look_away_start_time = current_time
        else:
            if self.look_away_start_time is not None:
                self.look_away_start_time = None
                if self.looking_away:
                    self.looking_away = False

        look_away_duration = 0.0
        looking_away_state_changed = False
        if self.look_away_start_time is not None:
            look_away_duration = current_time - self.look_away_start_time
            if look_away_duration > 2.0 and not self.looking_away:
                self.looking_away = True
                self.look_away_count += 1
                looking_away_state_changed = True

        # During calibration, always report FORWARD / not looking away
        if not self.is_calibrated:
            direction = "CALIBRATING..."
            self.looking_away = False
            look_away_duration = 0.0

        # 10. Projection points for axis drawing
        p_nose, _ = cv2.projectPoints(
            np.array([(0.0, 0.0, 0.0)]), rvec, tvec, camera_matrix, dist_coeffs
        )
        p_z, _ = cv2.projectPoints(
            np.array([(0.0, 0.0, 500.0)]), rvec, tvec, camera_matrix, dist_coeffs
        )
        nose_draw = (int(p_nose[0][0][0]), int(p_nose[0][0][1]))
        z_draw = (int(p_z[0][0][0]), int(p_z[0][0][1]))

        return {
            "yaw": smooth_yaw,
            "pitch": smooth_pitch,
            "roll": roll,
            "direction": direction,
            "looking_away": self.looking_away,
            "look_away_duration": look_away_duration,
            "look_away_count": self.look_away_count,
            "looking_away_state_changed": looking_away_state_changed,
            "nose_draw_pt": nose_draw,
            "z_draw_pt": z_draw,
            "is_calibrated": self.is_calibrated
        }

    def draw_head_pose(self, frame, nose_pt, z_pt):
        """Draws a 3D Z-axis line from the nose indicating head direction."""
        cv2.line(frame, nose_pt, z_pt, (255, 0, 0), 3)
        cv2.circle(frame, nose_pt, 4, (0, 0, 255), -1)
        return frame
