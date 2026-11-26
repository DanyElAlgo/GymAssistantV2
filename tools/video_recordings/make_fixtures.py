"""Regenerates the landmark-recording test fixtures from the author's videos (ADR-0014).

For every entry of the fixtures' manifest.json, extracts the landmarks of its video with
video_to_recording.py, then runs the analysis step (`:analysis-core:analyzeRecordings`) over
all of them with the active rules version, which writes the gzipped fixtures next to the
manifest. The videos are read from VIDEOS_DIR and never copied into the repository.

Usage:
    python make_fixtures.py VIDEOS_DIR [--only side_correct.mp4 ...]
"""

from __future__ import annotations

import argparse
import gzip
import json
import re
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

from video_to_recording import REPO, convert

FIXTURES = REPO / "android" / "analysis-core" / "src" / "test" / "resources" / "recordings"

# The fixtures are written by the analysis step, so the Python output of a few short videos is
# also kept, gzipped, for the core's reader to be tested on what this tool writes.
PYTHON_OUTPUT = FIXTURES / "python"
PYTHON_OUTPUT_KEPT = ("side_idle.mp4", "no-person.mp4")

RULES_VERSION_DART = REPO / "lib" / "analysis" / "rules_version.dart"


def active_rules_version() -> str:
    match = re.search(r"activeRulesVersion\s*=\s*'([^']+)'", RULES_VERSION_DART.read_text(encoding="utf-8"))
    if not match:
        raise SystemExit(f"No activeRulesVersion in {RULES_VERSION_DART}")
    return match.group(1)


def main(argv: list[str]) -> None:
    parser = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    parser.add_argument("videos_dir", type=Path)
    parser.add_argument("--only", nargs="*", help="video file names to convert; all by default")
    args = parser.parse_args(argv)

    entries = json.loads((FIXTURES / "manifest.json").read_text(encoding="utf-8"))["recordings"]
    if args.only:
        entries = [entry for entry in entries if entry["video"] in args.only]
    missing = [entry["video"] for entry in entries if not (args.videos_dir / entry["video"]).is_file()]
    if missing:
        raise SystemExit(f"Missing in {args.videos_dir}: {', '.join(missing)}")

    with tempfile.TemporaryDirectory() as raw_dir:
        raw_files = []
        for entry in entries:
            raw = Path(raw_dir) / entry["file"].removesuffix(".gz")
            frames = convert(args.videos_dir / entry["video"], entry["exercise"], entry["camera_position"], raw)
            print(f"{entry['video']}: {frames} frames")
            raw_files.append(str(raw))

            if entry["video"] in PYTHON_OUTPUT_KEPT:
                PYTHON_OUTPUT.mkdir(exist_ok=True)
                with raw.open("rb") as source, gzip.open(PYTHON_OUTPUT / entry["file"], "wb") as kept:
                    shutil.copyfileobj(source, kept)

        gradlew = REPO / "android" / ("gradlew.bat" if sys.platform == "win32" else "gradlew")
        arguments = " ".join(f'"{value}"' for value in [active_rules_version(), str(FIXTURES), *raw_files])
        subprocess.run(
            [str(gradlew), "-q", ":analysis-core:analyzeRecordings", f"--args={arguments}"],
            cwd=REPO / "android",
            check=True,
        )


if __name__ == "__main__":
    main(sys.argv[1:])
