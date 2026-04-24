import cv2
import math
import time
from config.landmark_config import (
    OUTER_MOUTH_LANDMARKS, INNER_MOUTH_LANDMARKS,
    MAR_LEFT_CORNER, MAR_RIGHT_CORNER, MAR_UPPER_LIP, MAR_LOWER_LIP,
    MOUTH_OPEN_MAR_THRESHOLD, YAWN_MAR_THRESHOLD, YAWN_MIN_FRAMES, LONG_MOUTH_OPEN_FRAMES
)

class MouthDetector:
    def __init__(self):
        self.mouth_open_frames = 0
        self.yawn_count = 0
        self.mouth_open_start_time = None
        self.last_yawn_time = None
        self.total_yawn_duration = 0.0

    def euclidean_distance(self, p1, p2):
        return math.sqrt((p2[0] - p1[0])**2 + (p2[1] - p1[1])**2)

    def get_coord(self, landmarks, idx, frame_w, frame_h):
        lm = landmarks[idx]
        return (int(lm.x * frame_w), int(lm.y * frame_h))

    def calculate_mar(self, landmarks, frame_w, frame_h):
        left_corner = self.get_coord(landmarks, MAR_LEFT_CORNER, frame_w, frame_h)
        right_corner = self.get_coord(landmarks, MAR_RIGHT_CORNER, frame_w, frame_h)
        
        # Horizontal width
        mouth_width = self.euclidean_distance(left_corner, right_corner)
        
        if mouth_width == 0:
            return 0.0
            
        # Vertical distances
        vertical_dists = []
        for top_idx, bottom_idx in zip(MAR_UPPER_LIP, MAR_LOWER_LIP):
            top_pt = self.get_coord(landmarks, top_idx, frame_w, frame_h)
            bottom_pt = self.get_coord(landmarks, bottom_idx, frame_w, frame_h)
            vertical_dists.append(self.euclidean_distance(top_pt, bottom_pt))
            
        avg_vertical_dist = sum(vertical_dists) / len(vertical_dists)
        
        mar = avg_vertical_dist / mouth_width
        return mar

    def track(self, landmarks, frame_w, frame_h):
        if not landmarks:
            return None
            
        mar = self.calculate_mar(landmarks, frame_w, frame_h)
        
        mouth_open = mar > MOUTH_OPEN_MAR_THRESHOLD
        is_yawning = mar > YAWN_MAR_THRESHOLD
        
        current_time = time.time()
        yawn_detected_now = False
        
        if is_yawning:
            self.mouth_open_frames += 1
            if self.mouth_open_start_time is None:
                self.mouth_open_start_time = current_time
        else:
            if self.mouth_open_frames > YAWN_MIN_FRAMES:
                self.yawn_count += 1
                yawn_detected_now = True
                self.last_yawn_time = current_time
                if self.mouth_open_start_time is not None:
                    self.total_yawn_duration += (current_time - self.mouth_open_start_time)
            
            # Reset
            self.mouth_open_frames = 0
            if not mouth_open: # Only reset duration if mouth fully closed. If still taking but not yawning, that's fine.
                self.mouth_open_start_time = None
        
        mouth_open_duration = 0.0
        if mouth_open and self.mouth_open_start_time is not None:
            mouth_open_duration = current_time - self.mouth_open_start_time

        return {
            "mar": mar,
            "mouth_open": mouth_open,
            "is_yawning": is_yawning,
            "yawn_detected_now": yawn_detected_now,
            "yawn_count": self.yawn_count,
            "mouth_open_duration": mouth_open_duration,
            "mouth_open_frames": self.mouth_open_frames
        }

    def draw_landmarks(self, frame, landmarks):
        if not landmarks:
            return frame
            
        h, w, _ = frame.shape
        
        # Draw outer lips using polygons
        outer_pts = [self.get_coord(landmarks, idx, w, h) for idx in OUTER_MOUTH_LANDMARKS]
        inner_pts = [self.get_coord(landmarks, idx, w, h) for idx in INNER_MOUTH_LANDMARKS]
        
        for i in range(len(outer_pts)):
            cv2.line(frame, outer_pts[i], outer_pts[(i+1)%len(outer_pts)], (255, 100, 100), 1)
        for i in range(len(inner_pts)):
            cv2.line(frame, inner_pts[i], inner_pts[(i+1)%len(inner_pts)], (100, 255, 100), 1)
            
        return frame
