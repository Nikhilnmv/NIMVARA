import time
import datetime

class EngagementClassifier:
    def __init__(self):
        # State tracking
        self.current_state = "NORMAL"
        self.last_state = "NORMAL"
        self.state_start_time = None
        self.last_update_time = None
        
        self.transition_count = 0
        self.state_changed_now = False
        self.transition_history = []
        
        # Duration tracking (seconds)
        self.durations = {
            "FOCUSED": 0.0,
            "NORMAL": 0.0,
            "TIRED": 0.0,
            "DISTRACTED": 0.0,
            "AWAY": 0.0,
            "DROWSY": 0.0
        }
        
    def classify_engagement_state(self, features, current_time):
        if not features:
            return None
            
        if self.state_start_time is None:
            self.state_start_time = current_time
            self.last_update_time = current_time
            
        dt = current_time - self.last_update_time
        self.last_update_time = current_time
        
        # Classification Rules
        engagement_score = features.get("engagement_score", 0)
        face_present = features.get("face_present", False)
        fatigue_level = features.get("fatigue_level", "NORMAL")
        distraction_level = features.get("distraction_level", "LOW")
        
        state = "DISTRACTED"
        
        if not face_present:
            state = "AWAY"
        elif fatigue_level == "DROWSY":
            state = "DROWSY"
        elif fatigue_level == "HIGH":
            state = "TIRED"
        elif distraction_level == "HIGH":
            state = "DISTRACTED"
        elif engagement_score >= 80:
            state = "FOCUSED"
        elif engagement_score >= 50:
            state = "NORMAL"
        else:
            state = "DISTRACTED"
            
        # Handle State Transition
        self.state_changed_now = False
        if state != self.current_state:
            self.last_state = self.current_state
            self.current_state = state
            self.state_changed_now = True
            self.transition_count += 1
            
            self.transition_history.append({
                "time": current_time,
                "from": self.last_state,
                "to": self.current_state
            })
            
            self.state_start_time = current_time

        # Update Durations
        self.durations[self.current_state] += dt
        
        return {
            "engagement_state": self.current_state,
            "state_changed_now": self.state_changed_now,
            "last_state": self.last_state
        }
        
    def format_time(self, seconds):
        """Format seconds into HH:MM:SS string."""
        return str(datetime.timedelta(seconds=int(seconds)))
        
    def get_session_summary(self, features):
        """
        Calculates total session summary statistics
        """
        # Metrics already maintained by other modules embedded in features
        session_time = features.get("session_time", 0.0)
        average_eng = features.get("average_engagement", 0.0)
        min_eng = features.get("min_engagement", 0)
        max_eng = features.get("max_engagement", 0)
        
        yawn_events = features.get("yawn_count", 0)
        look_away_events = 1 if features.get("looking_away") else 0 # Simplification of events
        
        focus_time = self.durations["FOCUSED"] + self.durations["NORMAL"]
        distraction_time = self.durations["DISTRACTED"]
        fatigue_time = self.durations["TIRED"] + self.durations["DROWSY"]
        away_time = self.durations["AWAY"]
        
        focus_pct = (focus_time / session_time * 100) if session_time > 0 else 0
        distract_pct = (distraction_time / session_time * 100) if session_time > 0 else 0
        fatigue_pct = (fatigue_time / session_time * 100) if session_time > 0 else 0
        
        return {
            "session_time": session_time,
            "focus_time": focus_time,
            "distraction_time": distraction_time,
            "fatigue_time": fatigue_time,
            "away_time": away_time,
            "focus_percentage": focus_pct,
            "distraction_percentage": distract_pct,
            "fatigue_percentage": fatigue_pct,
            "average_engagement": average_eng,
            "engagement_peak": max_eng,
            "engagement_min": min_eng,
            "state_transitions": self.transition_count,
            "yawn_events": yawn_events,
            "look_away_events": look_away_events,
            
            "focus_time_formatted": self.format_time(focus_time),
            "distraction_time_formatted": self.format_time(distraction_time)
        }
