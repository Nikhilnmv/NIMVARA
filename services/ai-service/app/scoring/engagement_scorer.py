class EngagementScorer:
    def __init__(self):
        self.score_history = []
        self.max_history_length = 300  # Maintain about 10-15 seconds of rolling history at 20fps
        
        self.current_score = 0
        self.average_score = 0
        self.min_score = 100
        self.max_score = 0
        self.trend = "Stable"
        
    def calculate_engagement_score(self, features):
        """
        Computes a numerical engagement score (0-100) based on unified features.
        """
        if not features:
            return None
            
        score = 0
        
        # 1. Face Presence (Weight: 25)
        if features.get("face_present", False):
            score += 25
        else:
            score -= 40
            
        # 2. Eye State (Weight: 20)
        eye_state = features.get("eye_state", "UNKNOWN")
        if eye_state == "OPEN":
            score += 20
        else:
            score -= 10
            
        # 3. Head Direction (Weight: 15)
        head_direction = features.get("head_direction", "FORWARD")
        if head_direction == "FORWARD":
            score += 15
        else:
            score -= 10
            
        # 4. Looking Away (Weight: 15)
        if features.get("looking_away", False):
            score -= 20
        else:
            score += 10
            
        # 5. Activity Level (Weight: 10 + 5)
        activity = features.get("activity_level", "NORMAL")
        if activity == "STILL":
            score += 10
        elif activity == "NORMAL":
            score += 5
        elif activity == "RESTLESS":
            score -= 10
            
        # 6. Fatigue (Weight: Yawning & Duration logic)
        fatigue = features.get("fatigue_level", "NORMAL")
        if fatigue == "HIGH":
            score -= 15
        elif fatigue == "DROWSY":
            score -= 20
            
        # 7. Distraction 
        distraction = features.get("distraction_level", "LOW")
        if distraction == "HIGH":
            score -= 20
        elif distraction == "MEDIUM":
            score -= 10
            
        # Clamp Score between [0, 100]
        self.current_score = max(0, min(100, score))
        
        # Maintain history
        self.score_history.append(self.current_score)
        if len(self.score_history) > self.max_history_length:
            self.score_history.pop(0)
            
        # Compute Stats
        self.average_score = sum(self.score_history) / len(self.score_history)
        self.min_score = min(self.min_score, self.current_score) if self.current_score > 0 else self.min_score
        self.max_score = max(self.max_score, self.current_score)
        
        # Compute Trend
        if len(self.score_history) >= 20: 
            # Compare current average of latest 10 frames against older average
            recent_avg = sum(self.score_history[-10:]) / 10
            older_avg = sum(self.score_history[-20:-10]) / 10
            
            if recent_avg > older_avg + 2:
                self.trend = "Improving"
            elif recent_avg < older_avg - 2:
                self.trend = "Declining"
            else:
                self.trend = "Stable"
        else:
            self.trend = "Stable"
            
        return {
            "engagement_score": self.current_score,
            "average_engagement": self.average_score,
            "engagement_trend": self.trend,
            "min_engagement": self.min_score,
            "max_engagement": self.max_score
        }
