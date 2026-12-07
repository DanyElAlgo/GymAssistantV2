# PROTOTYPE (SCRUM-57): analysis input size

Throwaway. This folder and `InputSizePrototype.kt` live only on the branch `prototype/analysis-input-size` and are never merged.

**Question:** on the reference phone, does feeding MediaPipe a smaller image than the 640×480 of ADR-0011 raise the set frame rate (mean fps over the set)? The model runs at 256×256 regardless, so only the upload and preprocessing get cheaper.

**Method:** the one in `docs/fps-diagnosis-redmi-13.md`. A system property changes the size MediaPipe gets during one set, and `run_phases.py` alternates 640, 480 and 320 in phases and compares them within that set.

## What the app does on this branch

- `adb shell setprop debug.gymassistant.input_size 480` makes MediaPipe get frames whose long side is 480 (360×480 upright). `640` or empty means the camera frame unchanged. It is reread once a second.
- `adb shell setprop debug.gymassistant.model lite` (or `full`) pins the model and turns off the automatic switch to Lite. It is read when the camera starts, so `run_phases.py` force-stops the app first. At the end, the script sets the size to `0` and the model to `auto`, which the app treats as unset, because `adb shell` drops empty arguments.
- The camera still captures 640×480. Each frame is scaled down before MediaPipe with `Bitmap.createScaledBitmap`. Production would ask CameraX for the smaller size instead, so this scaling cost is extra. Its mean appears as `scale_ms` and should be subtracted from the latency.
- The `performance` log line gains `input=WxH`, `at_ms` (the camera clock, which the recording also uses), `scale_ms`, `camera_fps` (frames the camera delivered that second) and `delegate` (`GPU`, or `CPU` if the GPU delegate failed to load).
- Landmarks are normalised and the aspect ratio is kept, so the analysis, the overlay and the recording format are unchanged. The recording header still says 480×640, the camera size.

## Running a series

The research profile build, on the Redmi 13 over USB:

```sh
flutter build apk --profile --flavor research
adb install -r build/app/outputs/flutter-apk/app-research-profile.apk
python tools/input_size_prototype/run_phases.py --model lite --out lite-1.csv
```

The script force-stops the app, pins the model and waits. Open the app, choose the exercise, start the set and press Enter. It runs 6 phases of 40 s (640, 480, 320, 640, 480, 320), then prints:

- The model and delegate that were used. Both series must say `on GPU`.
- **By phase:** fps, minimum fps, median latency and camera fps for each phase. The first 3 s of each phase are dropped, and so is any second still logged at the previous size.
- **By size:** each size's set frame rate (frames analysed per second over its kept seconds), its median latency (the per-second medians weighted by their frames), its camera fps and its mean scaling cost. If the camera fps is barely above the analysed fps at the smallest size, the camera is the next limit.

Stop the set when it says so. Repeat with `--model full`. `--phases`, `--phase-seconds` and `--sizes` change the series.

## Checking the primary angle at the smaller size

Before these series, set the participant code in the research settings to `PROTO57`. Their recordings mix input sizes under one header that says 480×640, so they must never reach the calibration data. Export the set's recording, then:

```sh
tools/video_recordings/.venv/Scripts/python tools/input_size_prototype/check_recording.py 20261208-101722_PROTO57_LAT_PULLDOWN.csv.gz lite-1.csv --plot lite-1.png
```

The script prints, per size:

- frames with a pose;
- frames with valid framing;
- the mean visibility of the primary angle's landmarks;
- frame-to-frame jitter, both of the raw vertex landmark in pixels and of the filtered primary angle in degrees.

The plot shows the primary angle over the set, with each phase shaded by its size. Without `--plot`, plain Python 3.11 is enough. Afterwards, delete the `PROTO57` recordings from the research settings and set the participant code back.

## Where the answer goes

A new section in `docs/fps-diagnosis-redmi-13.md`, and a comment on SCRUM-55. The comment gives the recommended size, or says there is no gain. If a smaller size helps, the section says what would change in ADR-0011, and whether the camera's 16–20 fps with the preview shown becomes the next limit. SCRUM-55 changes the ADR and the production code.
