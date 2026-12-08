"""Compares the primary angle of the author's videos analysed with Full and with Lite (SCRUM-55).

Converts every video of the fixtures' manifest that has a person with each model the app ships,
runs the analysis step (`:analysis-core:analyzeRecordings`) over both sets with the active rules
version, and prints the per-frame difference of the primary angle (the elbow) as a Markdown table
(`:analysis-core:compareVariants`). The recordings stay in a temporary directory, and the videos
are read from VIDEOS_DIR and never copied into the repository.

Usage:
    python compare_variants.py VIDEOS_DIR
"""

from __future__ import annotations

import argparse
import json
import subprocess
import sys
import tempfile
from pathlib import Path

from make_fixtures import FIXTURES, active_rules_version
from video_to_recording import MODELS, REPO, convert


def gradle(task: str, *arguments: str, progress: bool = False) -> None:
    """Runs a Gradle task of the analysis core; a `progress` task prints to standard error, not to the table."""
    gradlew = REPO / "android" / ("gradlew.bat" if sys.platform == "win32" else "gradlew")
    joined = " ".join(f'"{value}"' for value in arguments)
    subprocess.run(
        [str(gradlew), "-q", task, f"--args={joined}"],
        cwd=REPO / "android",
        check=True,
        stdout=sys.stderr if progress else None,
    )


def main(argv: list[str]) -> None:
    parser = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    parser.add_argument("videos_dir", type=Path)
    args = parser.parse_args(argv)

    entries = [
        entry
        for entry in json.loads((FIXTURES / "manifest.json").read_text(encoding="utf-8"))["recordings"]
        if entry["person_present"]
    ]
    missing = [entry["video"] for entry in entries if not (args.videos_dir / entry["video"]).is_file()]
    if missing:
        raise SystemExit(f"Missing in {args.videos_dir}: {', '.join(missing)}")

    with tempfile.TemporaryDirectory() as work:
        analysed = {}
        for variant in MODELS:
            raw_dir = Path(work) / "raw" / variant.lower()
            raw_files = []
            for entry in entries:
                raw = raw_dir / entry["file"].removesuffix(".gz")
                frames = convert(
                    args.videos_dir / entry["video"], entry["exercise"], entry["camera_position"], raw, model_variant=variant
                )
                print(f"{entry['video']} with {variant}: {frames} frames", file=sys.stderr)
                raw_files.append(str(raw))
            analysed[variant] = Path(work) / "analysed" / variant.lower()
            gradle(
                ":analysis-core:analyzeRecordings", active_rules_version(), str(analysed[variant]), *raw_files, progress=True
            )

        gradle(":analysis-core:compareVariants", str(analysed["FULL"]), str(analysed["LITE"]))


if __name__ == "__main__":
    main(sys.argv[1:])
