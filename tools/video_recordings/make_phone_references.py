"""Writes the desktop references of the phone-vs-desktop test (SCRUM-59).

Converts the author's side_correct.mp4 with each model the app ships, runs the analysis step
(`:analysis-core:analyzeRecordings`) over them with the active rules version, and writes the
gzipped recordings to the app's instrumented test assets. The test compares the phone's
landmarks with them, analysing both sides with the rules version their header names. The video
is read from VIDEOS_DIR and never copied into the repository.

Usage:
    python make_phone_references.py VIDEOS_DIR
"""

from __future__ import annotations

import argparse
import json
import subprocess
import sys
import tempfile
from pathlib import Path

from make_fixtures import active_rules_version
from video_to_recording import MODELS, REPO, convert

VIDEO = "side_correct.mp4"
MANIFEST = REPO / "android" / "analysis-core" / "src" / "test" / "resources" / "recordings" / "manifest.json"
REFERENCES = REPO / "android" / "app" / "src" / "androidTest" / "assets" / "recordings"


def main(argv: list[str]) -> None:
    parser = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    parser.add_argument("videos_dir", type=Path)
    args = parser.parse_args(argv)

    video = args.videos_dir / VIDEO
    if not video.is_file():
        raise SystemExit(f"Missing {video}")
    entry = next(e for e in json.loads(MANIFEST.read_text(encoding="utf-8"))["recordings"] if e["video"] == VIDEO)

    REFERENCES.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory() as raw_dir:
        raw_files = []
        for variant in MODELS:
            raw = Path(raw_dir) / f"{VIDEO.removesuffix('.mp4')}_{variant.lower()}.csv"
            frames = convert(video, entry["exercise"], entry["camera_position"], raw, model_variant=variant)
            print(f"{VIDEO} with {variant}: {frames} frames")
            raw_files.append(str(raw))

        gradlew = REPO / "android" / ("gradlew.bat" if sys.platform == "win32" else "gradlew")
        arguments = " ".join(f'"{value}"' for value in [active_rules_version(), str(REFERENCES), *raw_files])
        subprocess.run(
            [str(gradlew), "-q", ":analysis-core:analyzeRecordings", f"--args={arguments}"],
            cwd=REPO / "android",
            check=True,
        )


if __name__ == "__main__":
    main(sys.argv[1:])
