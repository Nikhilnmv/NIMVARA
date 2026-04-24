import time
import datetime

class FeatureAggregator:
    def __init__(self):
        # Time management
        self.session_start_time = None
        self.last_update_time = None
        self.total_session_time = 0.0
        
        # Cumulative tracking metrics
        self.time_face_present = 0.0
        self.time_looking_away = 0.0
        self.time_eyes_closed = 0.0
        self.time_mouth_open = 0.0
        self.time_restless = 0.0
        
        # Current derived states
        self.fatigue_level = "NORMAL"
        self.distraction_level = "LOW"
        
        # Latest payload
        self.features = {}

    def format_time(self, seconds):
        """Format seconds into HH:MM:SS string."""
        return str(datetime.timedelta(seconds=int(seconds)))

    def update(self, current_time, is_face_present, eye_results, mouth_results, head_results, movement_results):
        # 1. Update session time and deltas
        if self.session_start_time is None:
            self.session_start_time = current_time
            self.last_update_time = current_time
            
        dt = current_time - self.last_update_time
        self.last_update_time = current_time
        
        self.total_session_time = current_time - self.session_start_time
        
        # 2. Update time-based metrics
        if is_face_present:
            self.time_face_present += dt
            
        # Extract inputs safely
        eye_state = eye_results["eye_state"] if eye_results else "UNKNOWN"
        ear = eye_results["avg_ear"] if eye_results else 0.0
        
        mar = mouth_results["mar"] if mouth_results else 0.0
        yawn_count = mouth_results["yawn_count"] if mouth_results else 0
        mouth_open = (mar > mouth_results.get("yawn_threshold", 0.6)) if mouth_results else False
        mouth_open_dur = mouth_results.get("mouth_open_duration", 0.0) if mouth_results else 0.0
        
        direction = head_results["direction"] if head_results else "FORWARD"
        looking_away = head_results["looking_away"] if head_results else False
        look_away_dur = head_results["look_away_duration"] if head_results else 0.0
        is_calibrated = head_results.get("is_calibrated", True) if head_results else True
        
        movement_score = movement_results["movement_score"] if movement_results else 0.0
        activity_level = movement_results["activity_level"] if movement_results else "AWAY"
        
        # Increment active durations
        if looking_away:
            self.time_looking_away += dt
        if eye_state == "CLOSED":
            self.time_eyes_closed += dt
        if mouth_open:
            self.time_mouth_open += dt
        if activity_level == "RESTLESS":
            self.time_restless += dt
            
        # 3. Compute Fatigue Level
        if yawn_count >= 3 or self.time_eyes_closed > 5.0:
            # We add a rudimentary eyes closed rolling duration logic check as well
            self.fatigue_level = "HIGH"
        elif eye_state == "CLOSED" or mouth_open_dur >= 2.0:
            self.fatigue_level = "DROWSY"
        elif yawn_count > 0:
            self.fatigue_level = "LOW"
        else:
            self.fatigue_level = "NORMAL"
            
        # 4. Compute Distraction Level (Skip during Head pose calibration)
        if not is_calibrated:
            pass # Keep previous state while calibrating
        elif not is_face_present:
            self.distraction_level = "AWAY"
        elif look_away_dur > 5.0:
            self.distraction_level = "HIGH"
        elif direction in ["RIGHT", "LEFT", "UP", "DOWN"] or activity_level == "RESTLESS":
            self.distraction_level = "MEDIUM"
        elif direction in ["SLIGHT_RIGHT", "SLIGHT_LEFT"]:
            self.distraction_level = "LOW"
        else:
            self.distraction_level = "LOW"
            
        # 5. Build Unified Engagement Feature Object
        self.features = {
            "timestamp": current_time,
            "session_time": self.total_session_time,
            "session_time_formatted": self.format_time(self.total_session_time),
            
            "face_present": is_face_present,
            "eye_state": eye_state,
            "ear": ear,
            "mouth_open": mouth_open,
            "mar": mar,
            "yawn_count": yawn_count,
            "is_yawning": mouth_results.get("is_yawning", False) if mouth_results else False,
            "mouth_open_duration": mouth_open_dur,
            
            "head_direction": direction,
            "looking_away": looking_away,
            "look_away_duration": look_away_dur,
            
            "movement_score": movement_score,
            "activity_level": activity_level,
            
            "fatigue_level": self.fatigue_level,
            "distraction_level": self.distraction_level,
            
            # For Future Scoring module
            "metrics": {
                "time_face_present": self.time_face_present,
                "time_looking_away": self.time_looking_away,
                "time_eyes_closed": self.time_eyes_closed,
                "time_mouth_open": self.time_mouth_open,
                "time_restless": self.time_restless
            }
        }
        
        return self.features
        
    def get_engagement_features(self):
        """Return the latest structured feature set"""
        return self.features
