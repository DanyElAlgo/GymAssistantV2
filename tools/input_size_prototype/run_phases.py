"""PROTOTYPE (SCRUM-57), never merged: runs one series of input-size phases on the phone.

Alternates the image size MediaPipe gets (640, 480, 320 on its long side) in phases of fixed
length during one set, reads the app's once-a-second `performance` log line, and prints each
size's set frame rate, median latency and camera frame rate, from phases of this series only.

Usage, with the research profile build installed and the phone on USB:
    python tools/input_size_prototype/run_phases.py --model lite --out lite-1.csv

It force-stops the app and pins the model, then waits for Enter: open the app, choose the
exercise, start the set, and press Enter. The phases start then. Stop the set after the last.
"""

from __future__ import annotations

import argparse
import csv
import re
import statistics
import subprocess
import sys
import threading
import time
from dataclasses import dataclass, asdict

PACKAGE = "io.github.danyelalgo.gymassistant.research"
SIZE_PROPERTY = "debug.gymassistant.input_size"
MODEL_PROPERTY = "debug.gymassistant.model"
LINE = re.compile(
    r"performance fps=(?P<fps>[\d.]+) latency_ms=(?P<latency>\S+) variant=(?P<variant>\S+)"
    r" input=(?P<width>\d+)x(?P<height>\d+) at_ms=(?P<at_ms>\d+) scale_ms=(?P<scale>\S+)"
    r" camera_fps=(?P<camera_fps>\d+) delegate=(?P<delegate>\S+)"
)


@dataclass
class Second:
    phase: int
    size: int
    second_in_phase: float
    kept: bool
    fps: float
    latency_ms: float | None
    variant: str
    delegate: str
    input_long_side: int
    at_ms: int
    scale_ms: float | None
    camera_fps: int


def adb(*args: str, check: bool = True) -> None:
    subprocess.run(["adb", "shell", *args], check=check)


def logged_number(text: str) -> float | None:
    return None if text == "null" else float(text)


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--model", choices=["full", "lite"], required=True)
    parser.add_argument("--sizes", default="640,480,320", help="long sides, in phase order")
    parser.add_argument("--phases", type=int, default=6, help="phases in the series, cycling through --sizes")
    parser.add_argument("--phase-seconds", type=float, default=40)
    parser.add_argument("--settle-seconds", type=float, default=3, help="seconds dropped at each phase's start")
    parser.add_argument("--out", required=True, help="CSV of every second, for check_recording.py")
    args = parser.parse_args()
    sizes = [int(size) for size in args.sizes.split(",")]

    adb("am", "force-stop", PACKAGE)
    adb("setprop", MODEL_PROPERTY, args.model)
    adb("setprop", SIZE_PROPERTY, str(sizes[0]))
    input(f"Model pinned to {args.model}. Open the app, start the set, then press Enter... ")

    subprocess.run(["adb", "logcat", "-c"], check=True)
    logcat = subprocess.Popen(
        ["adb", "logcat", "-v", "raw", "-s", "AnalysisController:I"],
        stdout=subprocess.PIPE, text=True, encoding="utf-8", errors="replace",
    )
    seconds: list[Second] = []
    state = {"phase": 0, "size": sizes[0], "started": time.monotonic()}

    def read() -> None:
        for line in logcat.stdout:
            match = LINE.search(line)
            if not match:
                continue
            elapsed = time.monotonic() - state["started"]
            long_side = max(int(match["width"]), int(match["height"]))
            second = Second(
                phase=state["phase"],
                size=state["size"],
                second_in_phase=round(elapsed, 1),
                kept=elapsed >= args.settle_seconds and long_side == state["size"],
                fps=float(match["fps"]),
                latency_ms=logged_number(match["latency"]),
                variant=match["variant"],
                delegate=match["delegate"],
                input_long_side=long_side,
                at_ms=int(match["at_ms"]),
                scale_ms=logged_number(match["scale"]),
                camera_fps=int(match["camera_fps"]),
            )
            seconds.append(second)
            print(f"  phase {second.phase} size {second.size}: {line.strip()}{'' if second.kept else '  (dropped)'}")

    threading.Thread(target=read, daemon=True).start()
    try:
        for phase in range(args.phases):
            size = sizes[phase % len(sizes)]
            adb("setprop", SIZE_PROPERTY, str(size))
            state.update(phase=phase, size=size, started=time.monotonic())
            print(f"Phase {phase}: {size}")
            time.sleep(args.phase_seconds)
    finally:
        logcat.terminate()
        # Back to the camera frame and the automatic model switch. adb drops empty arguments,
        # so the properties get values the app ignores instead of "".
        adb("setprop", SIZE_PROPERTY, "0", check=False)
        adb("setprop", MODEL_PROPERTY, "auto", check=False)
        with open(args.out, "w", newline="", encoding="utf-8") as file:
            writer = csv.DictWriter(file, fieldnames=list(Second.__dataclass_fields__))
            writer.writeheader()
            writer.writerows(asdict(second) for second in seconds)
        print(f"\nWrote {len(seconds)} seconds to {args.out}. Stop the set now.\n")
    summarize(seconds, sizes)


def summarize(seconds: list[Second], sizes: list[int]) -> None:
    kept = [second for second in seconds if second.kept]
    setups = sorted({f"{second.variant} on {second.delegate}" for second in kept})
    print(f"Model during kept seconds: {', '.join(setups)}")
    columns = f"{'seconds':>7} {'fps':>5} {'min fps':>7} {'latency ms':>10} {'camera fps':>10}"
    print("\nBy phase")
    print(f"{'phase':>5} {'size':>5} {columns}")
    for phase in sorted({second.phase for second in kept}):
        rows = [second for second in kept if second.phase == phase]
        print(f"{phase:>5} {rows[0].size:>5} {stats(rows)}")
    print("\nBy size: the series' set frame rate and median latency at each")
    print(f"{'size':>11} {columns} {'scale ms':>8}")
    for size in sizes:
        rows = [second for second in kept if second.size == size]
        if rows:
            scale = [second.scale_ms for second in rows if second.scale_ms is not None]
            print(f"{size:>11} {stats(rows)} {statistics.mean(scale) if scale else 0:>8.2f}")
    print(
        "\nfps: frames analysed per second over the kept seconds (each log line covers one second)."
        "\nlatency ms: median of the per-second median latencies, each weighted by that second's"
        "\n  frames, so close to the median frame latency. Subtract scale ms to estimate production."
        "\ncamera fps: frames the camera delivered per second."
    )


def stats(rows: list[Second]) -> str:
    fps = sum(second.fps for second in rows) / len(rows)
    weighted = [
        second.latency_ms
        for second in rows if second.latency_ms is not None
        for _ in range(max(1, round(second.fps)))
    ]
    latency = f"{statistics.median(weighted):.0f}" if weighted else "-"
    camera = statistics.mean(second.camera_fps for second in rows)
    return f"{len(rows):>7} {fps:>5.1f} {min(second.fps for second in rows):>7.1f} {latency:>10} {camera:>10.1f}"


if __name__ == "__main__":
    sys.exit(main())
