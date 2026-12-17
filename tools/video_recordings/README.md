# Video tool: landmark recordings from videos

Turns the author's lat-pulldown videos into landmark recordings (ADR-0014). The recordings use the format in [docs/landmark-recording.md](../../docs/landmark-recording.md) and have source `video`. The committed test fixtures in `android/analysis-core/src/test/resources/recordings/` come from here.

**Privacy:** the videos never enter the repository, and `.gitignore` ignores `*.mp4` and `*.mov`. Frames are analysed in memory and dropped, so the tool writes no images (ADR-0005). The fixtures do publish the author's body landmarks, with the author's consent (ADR-0014). Never convert a recording of anyone else into the repository. The front videos are not converted.

## Two steps

1. **`video_to_recording.py`** (Python) extracts landmarks:
   - MediaPipe Pose Landmarker runs in video mode, with one of the model files the app ships: Lite by default, the app's fixed variant and the one the test fixtures use (`models/pose_landmarker_lite.task`), or `--model full` for comparisons.
   - The rotation stored in the video is applied, so portrait phone videos come out upright.
   - Each frame is scaled down to fit the app's 360×480 analysis frame, keeping its aspect ratio: 1080×1920 becomes 270×480, the app's height and the video's whole field of view. Until F2 the tool used Full and a 480×640 frame (ADR-0014, ADR-0015).
   - Timestamps are `round(frame index × 1000 / fps)`.
   - It writes a recording with the raw landmarks and MediaPipe's world landmarks, and no analysis.
2. **`:analysis-core:analyzeRecordings`** (Kotlin, Gradle) completes each recording with the app's own analysis core and the active rules file, as described under "Analysis" in the format doc, then writes it gzipped. It fills each frame's framing, primary angle, phase and confirmed errors, so a fixture shows what the app decided frame by frame. The analysis therefore has one implementation, the app's.

`make_fixtures.py` runs both steps for every video in the fixtures' `manifest.json`. It also keeps the gzipped Python output of `side_idle` and `no-person` in `recordings/python/`, so the core's reader is tested on what this tool writes. `recordings/before-scrum-70/side_idle.csv.gz`, the first 90 frames of `side_idle` as committed just before SCRUM-70 (Lite at 270×480, rules 0.3.0), is not regenerated: it checks that recordings without the columns SCRUM-70 added still read.

## Setup

Python 3.11 and JDK 17, from the repository root:

```sh
python -m venv tools/video_recordings/.venv
tools/video_recordings/.venv/Scripts/python -m pip install -r tools/video_recordings/requirements.txt   # Windows
tools/video_recordings/.venv/bin/python -m pip install -r tools/video_recordings/requirements.txt       # macOS, Linux
```

The Android build needs `android/local.properties` (`flutter build apk --config-only` creates it).

## Regenerating the test fixtures

With the videos in a folder outside the repository (for example `../video_examples`):

```sh
tools/video_recordings/.venv/Scripts/python tools/video_recordings/make_fixtures.py ../video_examples
```

This rewrites every `*.csv.gz` next to `manifest.json`. `--only side_correct.mp4 ...` converts only some of the videos. Then run `./gradlew :analysis-core:test` in `android/`.

To re-run only the analysis, after changing the core or the rules version, the videos aren't needed. The analysis step accepts analysed recordings and replaces their analysis; world landmarks come only from the video, so a recording made before SCRUM-70 stays without them:

```sh
cd android
./gradlew :analysis-core:analyzeRecordings --args="0.2.0 analysis-core/src/test/resources/recordings analysis-core/src/test/resources/recordings/side_correct.csv.gz"
```

## Converting one video

```sh
tools/video_recordings/.venv/Scripts/python tools/video_recordings/video_to_recording.py VIDEO.mp4 \
    --exercise LAT_PULLDOWN --camera-position side --output build/side_correct.csv
cd android && ./gradlew :analysis-core:analyzeRecordings --args="0.2.0 ../build ../build/side_correct.csv"
```

## Phone against desktop (SCRUM-59)

An instrumented test checks that the phone finds the same landmarks as this tool in the same video, before F2 relies on the desktop recordings. It runs MediaPipe in video mode on the phone over every frame of `side_correct.mp4`, with the app's model file and delegate (GPU, or CPU if the phone has none). Each frame is turned upright, scaled to the desktop recording's size and stamped with the desktop frame's timestamp, so the frames pair one to one. The analysis core then computes the primary angle (the elbow) on both sides.

- **Gate:** both sides measure the same elbow, and the 95th percentile of the per-frame elbow angle difference is at most 5°. That is the narrowest margin of the SCRUM-53 checks.
- **Reported, not deciding:** each landmark's median and P95 difference in pixels of the analysed frame, and the frames where only one side found a person or an angle. The figures go to the failure message and to logcat (tag `PhoneVsDesktop`).
- **If the gate fails,** report the figures as a finding in SCRUM-55 before F2.
- **Known differences** besides the platform: the desktop runs MediaPipe 0.10.21 on the CPU and scales with OpenCV's area filter; the phone runs 0.10.26 on the GPU and scales bilinearly.

The desktop references are committed in `android/app/src/androidTest/assets/recordings/`, one per model (`side_correct_full.csv.gz`, `side_correct_lite.csv.gz`). Regenerate them when this tool, the models or the active rules version change:

```sh
tools/video_recordings/.venv/Scripts/python tools/video_recordings/make_phone_references.py ../video_examples
```

To run the test, from `android/`, with the phone connected:

```sh
./gradlew :app:installPlayDebug :app:installPlayDebugAndroidTest
adb push ../../video_examples/side_correct.mp4 /sdcard/Android/data/io.github.danyelalgo.gymassistant/files/side_correct.mp4
adb shell am instrument -w -e model LITE io.github.danyelalgo.gymassistant.test/androidx.test.runner.AndroidJUnitRunner
adb logcat -d -s PhoneVsDesktop
```

- `model` is `LITE` or `FULL`; without it, the test uses the app's fixed variant. SCRUM-55 runs it again with the variant it chooses.
- The video goes in the app's own storage, because the test runs in the app's process. Without it the test is skipped, and its message gives the `adb push` command.
- Don't use `connectedPlayDebugAndroidTest`: it uninstalls the app after the run, which deletes the pushed video.
- In Git Bash, set `MSYS_NO_PATHCONV=1` first, or the phone paths are rewritten as Windows paths.
- On Xiaomi phones, turn on **Install via USB** in the developer options, and approve each install on the phone.

## Lite against Full (SCRUM-55)

The model-variant ADR reports how far the elbow angle moves between the two models on the same videos. `compare_variants.py` converts every video of the manifest that has a person with Full and with Lite, analyses both with the active rules version, and prints a Markdown table: per video, each model's measured side and the median, P95 and largest per-frame difference of the primary angle, then the same over all videos measured on the same side with both models, pooled. The recordings stay in a temporary directory.

```sh
tools/video_recordings/.venv/Scripts/python tools/video_recordings/compare_variants.py ../video_examples > lite-vs-full.md
```

Its progress goes to standard error. Running MediaPipe twice over every video takes about 15 minutes.

## Manifest

`manifest.json` is the hand-written ground truth for each video:
- the exercise and camera position;
- whether a person is present;
- the expected repetitions;
- `errors_by_repetition`, one list of error codes (Diseño §12.1) per expected repetition, in order.

The tool reads each video's exercise and camera position from it.
