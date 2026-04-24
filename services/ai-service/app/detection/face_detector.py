import cv2
import mediapipe as mp
import numpy as np
import os
from mediapipe.tasks import python
from mediapipe.tasks.python import vision

class FaceDetector:
    def __init__(self, model_path=None):
        # Default model path relative to app root
        if model_path is None:
            base_dir = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
            model_path = os.path.join(base_dir, 'models', 'face_landmarker.task')
            
        # Initialize the face landmarker
        base_options = python.BaseOptions(model_asset_path=model_path)
        options = vision.FaceLandmarkerOptions(
            base_options=base_options,
            output_face_blendshapes=True,
            output_facial_transformation_matrixes=True,
            num_faces=1,
            min_face_detection_confidence=0.5,
            min_face_presence_confidence=0.5,
            min_tracking_confidence=0.5,
            running_mode=vision.RunningMode.IMAGE
        )
        self.detector = vision.FaceLandmarker.create_from_options(options)

    def detect_faces(self, frame):
        """
        Detects face landmarks using MediaPipe Tasks API.
        Returns a structured dictionary with detection results.
        """
        # MediaPipe Tasks expects an Image object
        rgb_frame = cv2.cvtColor(frame, cv2.COLOR_BGR2RGB)
        mp_image = mp.Image(image_format=mp.ImageFormat.SRGB, data=rgb_frame)
        
        # Process the frame
        detection_result = self.detector.detect(mp_image)
        
        h, w, _ = frame.shape
        face_detected = False
        primary_landmarks = None
        bbox = None
        confidence = 0.0
        face_center = None
        face_area = 0

        if detection_result.face_landmarks:
            face_detected = True
            # Get the first face detected
            primary_landmarks = detection_result.face_landmarks[0]
            
            # Calculate bounding box manually from landmarks
            x_min, y_min = w, h
            x_max, y_max = 0, 0
            
            for landmark in primary_landmarks:
                x, y = int(landmark.x * w), int(landmark.y * h)
                x_min = min(x_min, x)
                x_max = max(x_max, x)
                y_min = min(y_min, y)
                y_max = max(y_max, y)
                
            # Add margin
            mw, mh = int((x_max - x_min) * 0.1), int((y_max - y_min) * 0.1)
            x_min = max(0, x_min - mw)
            y_min = max(0, y_min - mh)
            x_max = min(w, x_max + mw)
            y_max = min(h, y_max + mh)
            
            bbox = (x_min, y_min, x_max - x_min, y_max - y_min)
            face_area = (x_max - x_min) * (y_max - y_min)
            face_center = (int((x_min + x_max) / 2), int((y_min + y_max) / 2))
            
            # The Tasks API doesn't return a single confidence score in the landmarker result
            # but we can assume a high confidence if landmarks are found.
            confidence = 0.95

        return {
            "face_detected": face_detected,
            "landmarks": primary_landmarks,
            "bbox": bbox,
            "confidence": confidence,
            "face_center": face_center,
            "face_area": face_area
        }

    def draw_landmarks(self, frame, landmarks):
        """
        Draws face landmarks on the frame using OpenCV.
        Since mp.solutions.drawing_utils is missing in 3.13, we draw points manually.
        """
        if not landmarks:
            return frame
            
        h, w, _ = frame.shape
        for landmark in landmarks:
            cx, cy = int(landmark.x * w), int(landmark.y * h)
            cv2.circle(frame, (cx, cy), 1, (0, 255, 0), -1)
            
        return frame

    def draw_bounding_box(self, frame, bbox, is_detected=True, confidence=0.0):
        """Draws a bounding box around the face. Green if detected, Red if not."""
        if bbox is None:
            return frame
            
        x, y, bw, bh = bbox
        
        if is_detected:
            color = (0, 255, 0) # Green
            text = f"Face: Detected ({confidence:.2f})"
        else:
            color = (0, 0, 255) # Red
            text = "Face: Lost"

        cv2.rectangle(frame, (x, y), (x + bw, y + bh), color, 2)
        cv2.putText(frame, text, (x, y - 10), cv2.FONT_HERSHEY_SIMPLEX, 0.5, color, 2)
        
        return frame

    def get_face_center(self, landmarks, frame_width, frame_height):
        """Calculates the center of the face based on a landmark index."""
        if not landmarks:
            return None
        # Landmark 1 is usually the nose tip in the landmarker model as well
        nose_tip = landmarks[1]
        return (int(nose_tip.x * frame_width), int(nose_tip.y * frame_height))

    def get_face_area(self, bbox):
        """Calculates the area of the face bounding box."""
        if not bbox:
            return 0
        _, _, w, h = bbox
        return w * h
