import cv2
import math
from config.landmark_config import LEFT_EYE_LANDMARKS, RIGHT_EYE_LANDMARKS, EAR_THRESHOLD_OPEN, EAR_THRESHOLD_CLOSED

class EyeTracker:
    def __init__(self):
        pass

    def euclidean_distance(self, p1, p2):
        return math.sqrt((p2[0] - p1[0])**2 + (p2[1] - p1[1])**2)

    def calculate_ear(self, eye_coords):
        """
        Calculates Eye Aspect Ratio (EAR) given 6 (x,y) coordinates of the eye.
        Order expected: [p1, p2, p3, p4, p5, p6]
        """
        if len(eye_coords) != 6:
            return 0.0
            
        # p2 - p6
        dist_2_6 = self.euclidean_distance(eye_coords[1], eye_coords[5])
        # p3 - p5
        dist_3_5 = self.euclidean_distance(eye_coords[2], eye_coords[4])
        # p1 - p4
        dist_1_4 = self.euclidean_distance(eye_coords[0], eye_coords[3])
        
        if dist_1_4 == 0:
            return 0.0
            
        ear = (dist_2_6 + dist_3_5) / (2.0 * dist_1_4)
        return ear

    def extract_eye_coords(self, landmarks, frame_w, frame_h, indices):
        """Extracts (x, y) pixel coordinates for given landmark indices."""
        coords = []
        for idx in indices:
            lm = landmarks[idx]
            x, y = int(lm.x * frame_w), int(lm.y * frame_h)
            coords.append((x, y))
        return coords

    def get_eye_state(self, ear):
        if ear > EAR_THRESHOLD_OPEN:
            return "OPEN"
        elif ear > EAR_THRESHOLD_CLOSED:
            return "DROWSY"
        else:
            return "CLOSED"

    def track(self, landmarks, frame_w, frame_h):
        """
        Main function to track eyes and compute state.
        Returns a dictionary with EAR data and coordinates.
        """
        if not landmarks:
            return None
            
        left_coords = self.extract_eye_coords(landmarks, frame_w, frame_h, LEFT_EYE_LANDMARKS)
        right_coords = self.extract_eye_coords(landmarks, frame_w, frame_h, RIGHT_EYE_LANDMARKS)
        
        left_ear = self.calculate_ear(left_coords)
        right_ear = self.calculate_ear(right_coords)
        avg_ear = (left_ear + right_ear) / 2.0
        
        eye_state = self.get_eye_state(avg_ear)
        
        return {
            "left_ear": left_ear,
            "right_ear": right_ear,
            "avg_ear": avg_ear,
            "eyes_open": eye_state == "OPEN",
            "eye_state": eye_state,
            "left_coords": left_coords,
            "right_coords": right_coords
        }

    def draw_landmarks(self, frame, left_coords, right_coords):
        """Draws small circles and connection lines on the eyes."""
        def draw_eye(coords):
            pts = [coords[0], coords[1], coords[2], coords[3], coords[4], coords[5]]
            # Draw contour lines
            for i in range(len(pts)):
                p1 = pts[i]
                p2 = pts[(i+1) % len(pts)]
                cv2.line(frame, p1, p2, (0, 255, 255), 1)
            # Draw points
            for pt in pts:
                cv2.circle(frame, pt, 2, (0, 0, 255), -1)

        if left_coords:
            draw_eye(left_coords)
        if right_coords:
            draw_eye(right_coords)
            
        return frame
