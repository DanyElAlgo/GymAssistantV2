# fps on the Redmi 13: diagnosis of 2026-12-07

During a set, the research build on the reference phone (Redmi 13, Android 15) analyses fewer than the 15 fps RNF-02 asks for. This page records what was measured, what was ruled out, and what is still open, so that SCRUM-55 (closing F1 on the reference phone) and the model-variant ADR start from it. No code changed as a result; the instrumentation used is described below so it can be rebuilt.

## Setup

- Build: `develop` at `dcfb053` (after SCRUM-54), research flavor. Every measurement after the first used a profile build (`flutter build apk --profile --flavor research`).
- Each run started from a force-stopped app, with the phone USB-connected and the author doing lat pulldown sets (the exercise chosen on P06). Battery temperature stayed at 36–41 °C and thermal status at 0 throughout.
- The controller's once-a-second `AnalysisController: performance fps=… latency_ms=… variant=…` log line gave fps and latency.
- Temporary instrumentation, tagged `[DEBUG-fps]` and since removed, logged per second:
  - camera frames delivered;
  - the times of `toBitmap()`, the `detectAsync` call, submission to result inside MediaPipe, and `onPose`;
  - frames analysed.
- System properties switched variables during a set: delegate and model (`gpu|cpu` × `full|lite`), preview shown or hidden, recording on or off, hint session on or off. A shell script on the computer ran 30–50 s phases in a fixed order and read the logcat lines of each phase. Comparisons were always made between phases of the same set, because conditions vary from set to set.

## Results

### Where each frame's time goes

During a set on GPU + Full, per-second medians:

| Stage | Time |
| --- | --- |
| Frames from the camera | ~23/s (30 requested) |
| `toBitmap()` | 1.7 ms |
| `detectAsync` call | 3.9 ms |
| Frame submitted → pose received | 130 ms (p90 168 ms) |
| `onPose` (posture analysis) | 0.5 ms |
| **Frames analysed** | **14/s** |

MediaPipe is the bottleneck. It accepts only part of the camera's frames and drops the rest (LIVE_STREAM mode).

### Delegate and model, standing still in frame on P08

| Setup | Frames analysed per second | Time in MediaPipe (p90) |
| --- | --- | --- |
| GPU + Full | 14.0 | 117 ms (137) |
| GPU + Lite | **18.0** | 93 ms (107) |
| CPU + Full | 6.0 | 193 ms (219) |
| CPU + Lite | 9.5 | 134 ms (156) |
| GPU + Full, repeated last | 14.0 | 126 ms (147) |

Full never reaches 15 fps on this phone. GPU + Lite is the only setup that does, and only standing still.

### During a set

In every set, GPU + Lite sits at one of two levels, about 20–25 fps or about 10–12 fps, and jumps between them. Each set starts fast for its first 10–20 s. Medians of 30–50 s phases ranged from 11 to 20 fps depending on the set. Over the last three sets (14 phases), 5 phases had a median below 15, and every phase had seconds at 8–13 fps. In one 97 s stretch, every second with 18 fps or more had the CPU at 1.8 GHz, and 80 seconds with 13 fps or fewer had it at 0.8–1.0 GHz.

## Ruled out

Each was tested by changing one thing, within one set where possible.

| Hypothesis | Test | Result |
| --- | --- | --- |
| The debug build | Profile build, same set | Same drop (median over the last 60 s: 13.7 fps) |
| A new image allocated per frame (≈ 60 GCs/min) | Stage timings | `toBitmap()` ≈ 2 ms; GC pauses of a few ms |
| Heat | Thermal HAL | CPU/GPU/SoC at 47–52 °C, first throttling threshold 85 °C |
| The CPU delegate would be faster | Delegate × model matrix | CPU is 2–3× slower |
| The camera preview competing for the GPU | Preview hidden in alternate phases | No gain (11 hidden vs 11–14.5 shown) |
| Writing the landmark recording | Recording off in alternate phases | No gain (12–12.5 off vs 12–16 on) |
| MediaPipe losing track and re-detecting | Recording of the set | A pose on every frame, visibility 0.75–0.85 through every drop |
| Low CPU clocks | Performance hint session (`PerformanceHintManager`) over the analysis threads, in alternate phases | Clocks rose to 1.6–1.8 GHz, but fps did not: 15/14/12 with the session, 14/13/15 without; MediaPipe's time per frame rose from ~125 to 150–190 ms |

The last row overturns the correlation above. Slow frames left the CPU idle, which is why its clocks fell; low clocks did not cause the slow frames.

## Open

The remaining explanation is that the GPU is the limit. MediaPipe runs the model on the GPU (Mali), whose clock the chipset manages and may lower after a few seconds of sustained load. That would explain:
- the fast first seconds of each set;
- the jumps between two levels;
- why raising the CPU clocks made frames slower, if CPU and GPU share one power budget.

It could not be confirmed, because the GPU clock is unreadable without root (`/sys/class/devfreq/*mali*`, `/proc/gpufreqv2` and `/sys/kernel/ged` all return permission denied).

Untested lever: feeding MediaPipe a smaller image than the 640×480 of ADR-0011. It would cut the upload and preprocessing, but not the model, which works at 256×256 regardless.

## Also found

- **The switch to Lite can miss a whole set.** Since SCRUM-54, the switch from Full to Lite waits for the set to end, so that a set and its recording use one model. If a set starts before the selector's first five-second window, it runs entirely on Full at about 14 fps. One diagnosis set did.
- **The camera slows during a set while the preview is shown.** It delivered 16–20 frames per second with the preview against 30 with it hidden. MediaPipe takes fewer frames than either for now, but this becomes the next limit once MediaPipe is faster.
- **Latency stays within RNF-01** (≤ 300 ms): the per-second medians in the performance log stayed at about 190–230 ms.

## For the spec author

On the reference phone, RNF-02 as worded (≥ 15 fps processed during a set) is not met reliably by any setup tested. Choosing the default model variant and deciding whether RNF-02's target or its measurement method changes are spec decisions for SCRUM-55 and its ADR.
