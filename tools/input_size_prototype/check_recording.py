"""PROTOTYPE (SCRUM-57), never merged: is the primary angle still usable at a smaller input?

Splits the set's landmark recording into the phases run_phases.py ran, using the camera-clock
`at_ms` of each kept second, and compares the input sizes on:
- frames with a pose, and frames with valid framing;
- the mean visibility of the primary angle's three landmarks on the measured side;
- the frame-to-frame jitter, as the median of |p[i+1] - 2 p[i] + p[i-1]|: of the raw position
  of the angle's vertex landmark, in pixels of the recorded frame size (the noise the smaller
  input may add), and of the primary angle, in degrees (what is left after the 1€ filter).
  Motion adds to both, more so at lower fps, so compare phases of similar fps.

With --plot it also draws the primary angle over the set, each phase shaded by its size: the
visible check the ticket asks for. The plot needs matplotlib (the video tool's venv has it).

Usage:
    python tools/input_size_prototype/check_recording.py RECORDING.csv.gz lite-1.csv --plot lite-1.png
"""

from __future__ import annotations

import argparse
import csv
import gzip
import statistics
from collections import defaultdict

# Exercise.kt's primary angles: start, vertex, end.
ANGLE_JOINTS = {
    "LAT_PULLDOWN": ("shoulder", "elbow", "wrist"),
    "LEG_PRESS_45": ("hip", "knee", "ankle"),
    "LEG_EXTENSION": ("hip", "knee", "ankle"),
}
COLORS = {640: "#dddddd", 480: "#b7d4ea", 320: "#f3c9a8"}


def read_recording(path: str) -> tuple[dict[str, str], list[dict[str, str]]]:
    opener = gzip.open if path.endswith(".gz") else open
    with opener(path, "rt", encoding="utf-8") as file:
        lines = file.read().splitlines()
    header = dict(line[2:].split("=", 1) for line in lines if line.startswith("# "))
    rows = list(csv.DictReader(line for line in lines if not line.startswith("#")))
    return header, rows


def read_phases(path: str) -> list[tuple[int, int, int]]:
    """(start_ms, end_ms, size) of each phase's kept seconds, on the camera clock."""
    spans: dict[int, list[int]] = defaultdict(list)
    sizes: dict[int, int] = {}
    with open(path, encoding="utf-8") as file:
        for second in csv.DictReader(file):
            if second["kept"] == "True":
                spans[int(second["phase"])].append(int(second["at_ms"]))
                sizes[int(second["phase"])] = int(second["size"])
    # Each log line covers the second before its at_ms.
    return [(min(times) - 1000, max(times), sizes[phase]) for phase, times in sorted(spans.items())]


def cell_number(text: str | None) -> float | None:
    return float(text) if text else None


def second_differences(values: list[float | None]) -> list[float]:
    return [abs(c - 2 * b + a) for a, b, c in zip(values, values[1:], values[2:]) if None not in (a, b, c)]


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("recording")
    parser.add_argument("series", help="the CSV run_phases.py wrote for the same set")
    parser.add_argument("--plot", help="PNG of the primary angle, phases shaded by size")
    args = parser.parse_args()

    header, rows = read_recording(args.recording)
    phases = read_phases(args.series)
    side = header.get("measured_side") or "left"
    landmarks = [f"{side}_{joint}" for joint in ANGLE_JOINTS[header["exercise"]]]
    vertex = landmarks[1]
    width, height = int(header["image_width"]), int(header["image_height"])
    print(f"{header['exercise']}, {header['model_variant']}, measured side {header.get('measured_side') or '? (assuming left)'}, {len(rows)} frames")

    by_size: dict[int, list[list[dict[str, str]]]] = defaultdict(list)
    for start, end, size in phases:
        by_size[size].append([row for row in rows if start < int(row["timestamp_ms"]) <= end])

    print(f"\n{'size':>4} {'frames':>6} {'pose %':>6} {'framing %':>9} {'visibility':>10} {'vertex jitter px':>16} {'angle jitter deg':>16}")
    for size in sorted(by_size, reverse=True):
        runs = by_size[size]
        frames = [row for run in runs for row in run]
        if not frames:
            continue
        with_pose = [row for row in frames if row[f"{vertex}_x"]]
        framing = [row for row in frames if row.get("framing_valid") == "true"]
        visibility = [float(row[f"{landmark}_visibility"]) for row in with_pose for landmark in landmarks]
        vertex_jitter, angle_jitter = [], []
        for run in runs:
            xs = second_differences([cell_number(row[f"{vertex}_x"]) for row in run])
            ys = second_differences([cell_number(row[f"{vertex}_y"]) for row in run])
            vertex_jitter += [((x * width) ** 2 + (y * height) ** 2) ** 0.5 for x, y in zip(xs, ys)]
            angle_jitter += second_differences([cell_number(row.get("primary_angle")) for row in run])
        print(
            f"{size:>4} {len(frames):>6} {100 * len(with_pose) / len(frames):>6.1f} {100 * len(framing) / len(frames):>9.1f}"
            f" {statistics.mean(visibility) if visibility else float('nan'):>10.3f}"
            f" {statistics.median(vertex_jitter) if vertex_jitter else float('nan'):>16.2f}"
            f" {statistics.median(angle_jitter) if angle_jitter else float('nan'):>16.2f}"
        )

    if args.plot:
        plot(rows, phases, args.plot, header)


def plot(rows: list[dict[str, str]], phases: list[tuple[int, int, int]], path: str, header: dict[str, str]) -> None:
    import matplotlib.pyplot as plt

    start = int(rows[0]["timestamp_ms"])
    times = [(int(row["timestamp_ms"]) - start) / 1000 for row in rows]
    angles = [cell_number(row.get("primary_angle")) for row in rows]
    figure, axes = plt.subplots(figsize=(14, 4))
    for phase_start, phase_end, size in phases:
        axes.axvspan((phase_start - start) / 1000, (phase_end - start) / 1000, color=COLORS.get(size, "#eeeeee"), label=str(size))
    axes.plot(times, [float("nan") if a is None else a for a in angles], ".-", color="black", linewidth=0.6, markersize=2)
    handles, labels = axes.get_legend_handles_labels()
    unique = dict(zip(labels, handles))
    axes.legend(unique.values(), unique.keys(), title="input long side", loc="upper right")
    axes.set_xlabel("s since the set started")
    axes.set_ylabel("primary angle (°)")
    axes.set_title(f"{header['exercise']} · {header['model_variant']} · SCRUM-57 prototype")
    figure.tight_layout()
    figure.savefig(path, dpi=150)
    print(f"\nWrote {path}")


if __name__ == "__main__":
    main()
