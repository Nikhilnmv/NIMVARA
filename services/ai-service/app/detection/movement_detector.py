import cv2
import numpy as np
import math
import time

class MovementDetector:
    def __init__(self):
        self.prev_gray = None
        self.prev_face_center = None
        self.prev_head_angles = None
        
        self.score_history = []
        self.activity_level = "STILL"

    def track(self, frame, is_face_present, face_bbox, head_results):
        # 1. Frame difference movement detection
        gray = cv2.cvtColor(frame, cv2.COLOR_BGR2GRAY)
        gray = cv2.GaussianBlur(gray, (21, 21), 0)
        
        frame_motion_level = "LOW"
        motion_value = 0.0
        frame_motion_score = 0.0
        
        if self.prev_gray is not None:
            diff = cv2.absdiff(self.prev_gray, gray)
            thresh = cv2.threshold(diff, 25, 255, cv2.THRESH_BINARY)[1]
            changed_pixels = cv2.countNonZero(thresh)
            total_pixels = frame.shape[0] * frame.shape[1]
            motion_value = (changed_pixels / total_pixels) * 100.0  # percentage
            
            # Normalize to 0-50 for frame motion (e.g., 5% pixel change = 50 score)
            frame_motion_score = min(50.0, motion_value * 10.0)
            
            if motion_value > 2.0:
                frame_motion_level = "HIGH"
            elif motion_value > 0.5:
                frame_motion_level = "MEDIUM"
                
        self.prev_gray = gray
        
        # 2. Face Movement tracking
        face_movement_dist = 0.0
        face_score = 0.0
        if is_face_present and face_bbox:
            # bbox is [xmin, ymin, width, height]
            cx = face_bbox[0] + face_bbox[2] / 2.0
            cy = face_bbox[1] + face_bbox[3] / 2.0
            
            if self.prev_face_center is not None:
                dx = cx - self.prev_face_center[0]
                dy = cy - self.prev_face_center[1]
                face_movement_dist = math.sqrt(dx*dx + dy*dy)
                # Normalize 0-40 (moving 50 pixels gives roughly 40 score)
                face_score = min(40.0, face_movement_dist * 0.8)
                
            self.prev_face_center = (cx, cy)
        else:
            self.prev_face_center = None
            
        # 3. Head Pose Change tracking
        head_score = 0.0
        if is_face_present and head_results:
            yaw = head_results.get('yaw', 0.0)
            pitch = head_results.get('pitch', 0.0)
            if self.prev_head_angles is not None:
                dyaw = abs(yaw - self.prev_head_angles[0])
                dpitch = abs(pitch - self.prev_head_angles[1])
                # Normalize 0-30
                head_score = min(30.0, (dyaw + dpitch) * 1.5)
                
            self.prev_head_angles = (yaw, pitch)
        else:
            self.prev_head_angles = None
            
        # Total movement intensity score (0-100)
        raw_score = min(100.0, frame_motion_score + face_score + head_score)
        
        # Smooth score over history (10 frames)
        self.score_history.append(raw_score)
        if len(self.score_history) > 10:
            self.score_history.pop(0)
            
        movement_score = sum(self.score_history) / len(self.score_history)
        
        # 4. Activity Level Classification
        new_activity = "STILL"
        if not is_face_present:
            new_activity = "AWAY"
        elif movement_score < 5.0:
            new_activity = "STILL"
        elif movement_score < 15.0:
            new_activity = "NORMAL"
        elif movement_score < 30.0:
            new_activity = "MOVING"
        else:
            new_activity = "RESTLESS"
            
        activity_state_changed = (new_activity != self.activity_level)
        self.activity_level = new_activity
        
        movement_spike = raw_score > 60.0 # Define a spike for logging
        
        return {
            "movement_score": movement_score,
            "activity_level": self.activity_level,
            "activity_state_changed": activity_state_changed,
            "face_movement": face_movement_dist,
            "frame_motion": motion_value,
            "frame_motion_level": frame_motion_level,
            "movement_spike": movement_spike
        }
