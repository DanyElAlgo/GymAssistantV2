"""Extracts a landmark recording from a video (ADR-0014).

Runs MediaPipe Pose Landmarker in video mode, with one of the model files the app ships
(Lite by default, the app's fixed variant (ADR-0015); --model full for comparisons), over
every frame of the video, and writes a landmark recording with source "video" in the format
of docs/landmark-recording.md. The recording holds the raw landmarks and world landmarks only:
the analysis step (`./gradlew :analysis-core:analyzeRecordings`) fills in framing, primary
angle, phase, confirmed errors, measured side and rules version with the app's own analysis
core. make_fixtures.py runs both steps.

Usage:
    python video_to_recording.py VIDEO --exercise LAT_PULLDOWN --camera-position side --output OUT.csv [--model full]

No frame is ever written anywhere: frames are read, analysed in memory and dropped (ADR-0005).
"""

from __future__ import annotations

import argparse
import re
import sys
from pathlib import Path

import cv2
import mediapipe as mp

REPO = Path(__file__).resolve().parents[2]
# The model files the app ships, by the model_variant the recording's header names.
MODELS = {
    "FULL": REPO / "models" / "pose_landmarker_full.task",
    "LITE": REPO / "models" / "pose_landmarker_lite.task",
}
PUBSPEC = REPO / "pubspec.yaml"

FORMAT_VERSION = 1

# Videos are fitted into the app's 360x480 upright analysis frame (ADR-0011, ADR-0014).
ANALYSIS_FRAME_WIDTH = 360
ANALYSIS_FRAME_HEIGHT = 480

EXERCISES = ("LEG_PRESS_45", "LAT_PULLDOWN", "LEG_EXTENSION")
CAMERA_POSITIONS = ("side", "oblique", "front")

# MediaPipe Pose Landmarker's 33 landmarks, in index order, as the column names spell them.
LANDMARK_NAMES = (
    "nose", "left_eye_inner", "left_eye", "left_eye_outer", "right_eye_inner", "right_eye", "right_eye_outer",
    "left_ear", "right_ear", "mouth_left", "mouth_right", "left_shoulder", "right_shoulder", "left_elbow",
    "right_elbow", "left_wrist", "right_wrist", "left_pinky", "right_pinky", "left_index", "right_index",
    "left_thumb", "right_thumb", "left_hip", "right_hip", "left_knee", "right_knee", "left_ankle", "right_ankle",
    "left_heel", "right_heel", "left_foot_index", "right_foot_index",
)

# Four decimals of a normalised coordinate are a tenth of a pixel at 640 px; enough for the
# fixtures and it keeps them small.
DECIMALS = 4
# World coordinates are in metres: four decimals are a tenth of a millimetre.
WORLD_DECIMALS = 4


def analysis_size(width: int, height: int) -> tuple[int, int]:
    """The largest size within the 360x480 analysis frame that keeps the video's aspect ratio.

    A 1080x1920 portrait video becomes 270x480: the same height as the app's frame, and the
    whole field of view. Videos are never enlarged.
    """
    scale = min(ANALYSIS_FRAME_WIDTH / width, ANALYSIS_FRAME_HEIGHT / height, 1.0)
    return round(width * scale), round(height * scale)


def frame_timestamp_ms(index: int, fps: float) -> int:
    """The frame's timestamp, from its index and the video's frame rate."""
    return round(index * 1000 / fps)


def app_version() -> str:
    match = re.search(r"^version:\s*(\S+)", PUBSPEC.read_text(encoding="utf-8"), re.MULTILINE)
    if not match:
        raise SystemExit(f"No version in {PUBSPEC}")
    return match.group(1)


def landmark_columns() -> list[str]:
    return [f"{name}_{axis}" for name in LANDMARK_NAMES for axis in ("x", "y", "z", "visibility")]


def world_landmark_columns() -> list[str]:
    return [f"{name}_world_{axis}" for name in LANDMARK_NAMES for axis in ("x", "y", "z")]


def convert(
    video: Path,
    exercise: str,
    camera_position: str,
    output: Path,
    participant_code: str = "DEV",
    model_variant: str = "LITE",
) -> int:
    """Writes the recording of `video`, made with the `model_variant` model, to `output` and returns the number of frames."""
    capture = cv2.VideoCapture(str(video))
    if not capture.isOpened():
        raise SystemExit(f"Cannot open {video}")
    # Phones store portrait videos as landscape frames plus a rotation; apply it.
    capture.set(cv2.CAP_PROP_ORIENTATION_AUTO, 1)
    fps = capture.get(cv2.CAP_PROP_FPS)
    if not fps or fps <= 0:
        raise SystemExit(f"{video} does not declare its frame rate")

    options = mp.tasks.vision.PoseLandmarkerOptions(
        base_options=mp.tasks.BaseOptions(model_asset_path=str(MODELS[model_variant])),
        running_mode=mp.tasks.vision.RunningMode.VIDEO,
        num_poses=1,
    )
    output.parent.mkdir(parents=True, exist_ok=True)
    frames = 0
    size: tuple[int, int] | None = None
    rows: list[str] = []
    with mp.tasks.vision.PoseLandmarker.create_from_options(options) as landmarker:
        while True:
            ok, frame = capture.read()
            if not ok:
                break
            height, width = frame.shape[:2]
            if size is None:
                size = analysis_size(width, height)
            frame = cv2.resize(frame, size, interpolation=cv2.INTER_AREA)
            image = mp.Image(image_format=mp.ImageFormat.SRGB, data=cv2.cvtColor(frame, cv2.COLOR_BGR2RGB))
            timestamp = frame_timestamp_ms(frames, fps)
            result = landmarker.detect_for_video(image, timestamp)
            rows.append(
                landmark_row(
                    timestamp,
                    result.pose_landmarks[0] if result.pose_landmarks else None,
                    result.pose_world_landmarks[0] if result.pose_world_landmarks else None,
                )
            )
            frames += 1
    capture.release()
    if size is None:
        raise SystemExit(f"{video} has no frames")

    header = {
        "format_version": FORMAT_VERSION,
        "source": "video",
        "camera_position": camera_position,
        "participant_code": participant_code,
        "exercise": exercise,
        "model_variant": model_variant,
        "app_version": app_version(),
        "image_width": size[0],
        "image_height": size[1],
        "fps": fps,
    }
    with output.open("w", encoding="utf-8", newline="\n") as out:
        for key, value in header.items():
            out.write(f"# {key}={value}\n")
        out.write(",".join(["timestamp_ms", *landmark_columns(), *world_landmark_columns()]) + "\n")
        out.writelines(rows)
    return frames


def landmark_row(timestamp: int, landmarks, world_landmarks) -> str:
    """One frame's row: its timestamp, 33 landmarks and 33 world landmarks, or empty cells without a person."""
    if landmarks is None:
        cells = [""] * (len(LANDMARK_NAMES) * 4)
    else:
        if len(landmarks) != len(LANDMARK_NAMES):
            raise SystemExit(f"Expected {len(LANDMARK_NAMES)} landmarks, got {len(landmarks)}")
        cells = [
            f"{value:.{DECIMALS}f}"
            for landmark in landmarks
            for value in (landmark.x, landmark.y, landmark.z, landmark.visibility or 0.0)
        ]
    if world_landmarks is None:
        world_cells = [""] * (len(LANDMARK_NAMES) * 3)
    else:
        if len(world_landmarks) != len(LANDMARK_NAMES):
            raise SystemExit(f"Expected {len(LANDMARK_NAMES)} world landmarks, got {len(world_landmarks)}")
        world_cells = [
            f"{value:.{WORLD_DECIMALS}f}" for landmark in world_landmarks for value in (landmark.x, landmark.y, landmark.z)
        ]
    return ",".join([str(timestamp), *cells, *world_cells]) + "\n"


def main(argv: list[str]) -> None:
    parser = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    parser.add_argument("video", type=Path)
    parser.add_argument("--exercise", required=True, choices=EXERCISES)
    parser.add_argument("--camera-position", required=True, choices=CAMERA_POSITIONS)
    parser.add_argument("--output", required=True, type=Path)
    parser.add_argument("--participant-code", default="DEV", help="never a name or an email (default DEV)")
    parser.add_argument("--model", default="lite", choices=[variant.lower() for variant in MODELS], help="the pose model (default lite, the app's)")
    args = parser.parse_args(argv)
    frames = convert(
        args.video, args.exercise, args.camera_position, args.output, args.participant_code, args.model.upper()
    )
    print(f"{args.video.name}: {frames} frames -> {args.output}")


if __name__ == "__main__":
    main(sys.argv[1:])
