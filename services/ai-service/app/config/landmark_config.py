# MediaPipe Face Mesh Landmark Indices for Eyes
# These follow the standard 6-point layout for calculating Eye Aspect Ratio (EAR)

# Left eye from the user's perspective (person's right eye in the image)
# Order: [p1(outer), p2(top-outer), p3(top-inner), p4(inner), p5(bottom-inner), p6(bottom-outer)]
LEFT_EYE_LANDMARKS = [33, 160, 158, 133, 153, 144]

# Right eye from the user's perspective (person's left eye in the image)
RIGHT_EYE_LANDMARKS = [362, 385, 387, 263, 373, 380]

# Thresholds for Eye State
EAR_THRESHOLD_OPEN = 0.25
EAR_THRESHOLD_CLOSED = 0.18

# MediaPipe Face Mesh Landmark Indices for Mouth
OUTER_MOUTH_LANDMARKS = [61, 146, 91, 181, 84, 17, 314, 405, 321, 375, 291, 409, 270, 269, 267, 0, 37, 39, 40]
INNER_MOUTH_LANDMARKS = [78, 95, 88, 178, 87, 14, 317, 402, 318, 324, 308, 415, 310, 311, 312, 13, 82, 81, 80, 191]

# Specific points used for Mouth Aspect Ratio (MAR) computation
MAR_LEFT_CORNER = 78
MAR_RIGHT_CORNER = 308
MAR_UPPER_LIP = [82, 13, 312]
MAR_LOWER_LIP = [87, 14, 317]

# Thresholds for Mouth State & Yawning
YAWN_MAR_THRESHOLD = 0.60
MOUTH_OPEN_MAR_THRESHOLD = 0.35
YAWN_MIN_FRAMES = 15
LONG_MOUTH_OPEN_FRAMES = 30

# MediaPipe Face Mesh Landmark Indices for Head Pose Estimation
# Order: Nose tip, Chin, Left eye left corner, Right eye right corner, Left mouth corner, Right mouth corner
HEAD_POSE_LANDMARKS = [1, 152, 33, 263, 61, 291]
