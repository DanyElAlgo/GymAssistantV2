# Video tool: landmark recordings from videos

Turns the author's lat-pulldown videos into landmark recordings (ADR-0014). The recordings use the format in [docs/landmark-recording.md](../../docs/landmark-recording.md) and have source `video`. The committed test fixtures in `android/analysis-core/src/test/resources/recordings/` come from here.

**Privacy:** the videos never enter the repository, and `.gitignore` ignores `*.mp4` and `*.mov`. Frames are analysed in memory and dropped, so the tool writes no images (ADR-0005). The fixtures do publish the author's body landmarks, with the author's consent (ADR-0014). Never convert a recording of anyone else into the repository. The front videos are not converted.

## Two steps

1. **`video_to_recording.py`** (Python) extracts landmarks:
   - MediaPipe Pose Landmarker runs in video mode, with the same Full model file as the app (`models/pose_landmarker_full.task`).
   - The rotation stored in the video is applied, so portrait phone videos come out upright.
   - Each frame is scaled down to fit the app's 480×640 analysis frame, keeping its aspect ratio (1080×1920 becomes 360×640).
   - Timestamps are `round(frame index × 1000 / fps)`.
   - It writes a recording with the raw landmarks and no analysis.
2. **`:analysis-core:analyzeRecordings`** (Kotlin, Gradle) completes each recording with the app's own analysis core and the active rules file, as described under "Analysis" in the format doc, then writes it gzipped. The analysis therefore has one implementation, the app's.

`make_fixtures.py` runs both steps for every video in the fixtures' `manifest.json`. It also keeps the gzipped Python output of `side_idle` and `no-person` in `recordings/python/`, so the core's reader is tested on what this tool writes.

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

To re-run only the analysis, after changing the core or the rules version, the videos aren't needed. The analysis step accepts analysed recordings and replaces their analysis:

```sh
cd android
./gradlew :analysis-core:analyzeRecordings --args="0.1.0 analysis-core/src/test/resources/recordings analysis-core/src/test/resources/recordings/side_correct.csv.gz"
```

## Converting one video

```sh
tools/video_recordings/.venv/Scripts/python tools/video_recordings/video_to_recording.py VIDEO.mp4 \
    --exercise LAT_PULLDOWN --camera-position side --output build/side_correct.csv
cd android && ./gradlew :analysis-core:analyzeRecordings --args="0.1.0 ../build ../build/side_correct.csv"
```

## Manifest

`manifest.json` is the hand-written ground truth for each video:
- the exercise and camera position;
- whether a person is present;
- the expected repetitions;
- `errors_by_repetition`, one list of error codes (Diseño §12.1) per expected repetition, in order.

The tool reads each video's exercise and camera position from it.
