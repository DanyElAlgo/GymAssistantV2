# Landmark recording format

A landmark recording (GLOSSARY) holds one set, or from format 2 one ROM trial (see "Format 2" below): a header with the context needed to interpret it, then one row per analysed camera frame. It never contains images (ADR-0005). The research build writes one per set (ADR-0013), and the desktop video tool writes them from the author's videos (ADR-0014, `tools/video_recordings`).

This page is the format's only description. In code, its only definition is `LandmarkRecordingFormat` in the analysis core (`android/analysis-core`), which both reads and writes it. The video tool's Python writer follows this page, in format 1. Its output is not analysed yet, so it has no `measured_side`, `rules_version`, `beep_timestamp_ms` or `silent_mode` keys and no `framing_valid`, `primary_angle`, `phase` or `confirmed_errors` columns. The core reads every file the tool writes, and a test reads the Python output of two short videos kept under `recordings/python/`; together these check that the two writers agree.

## File

A UTF-8 text file with `\n` line endings, in three parts:

1. **Header lines**, each `# key=value`. Keys are listed below. A key with no value (`# measured_side=`) or a missing optional key means the value is unknown.
2. **Column names**: one comma-separated line.
3. **Frame rows**: one comma-separated line per frame, in capture order. An empty cell is a missing value.

Values never contain commas or line breaks, so there is no quoting. Numbers use `.` as the decimal separator and may use exponent notation (`1.2E-5`). Files are named `.csv`, or `.csv.gz` when gzipped, as the test fixtures are.

pandas reads one with `pd.read_csv(path, comment="#")`.

## Header

| Key | Required | Value |
| --- | --- | --- |
| `format_version` | yes | `1` or `2` (see "Format 2" below). A reader refuses any other version. |
| `source` | yes | `app` (a set in the research build) or `video` (the desktop video tool). |
| `camera_position` | yes | `side`, `oblique` or `front`. |
| `participant_code` | yes | The participant's code (`DEV` by default), never a name or an email. |
| `exercise` | yes | `LEG_PRESS_45`, `LAT_PULLDOWN` or `LEG_EXTENSION` (Diseño §12.1). |
| `measured_side` | no | `left` or `right`: the side the analysis measured. Empty if framing never became valid, or if the recording has not been analysed. |
| `rules_version` | no | The rules version the analysis used, such as `0.2.0`. Empty if not analysed. |
| `model_variant` | yes | The pose model: `FULL` or `LITE`. |
| `app_version` | yes | The app's version (`pubspec.yaml`), such as `1.0.0+1`. For `video`, the version whose analysis core and model processed it. |
| `image_width`, `image_height` | yes | The analysed frame's upright size in pixels, as delivered: 360×480 in the app, scaled down from the camera's 480×640 (unscaled 480×640 before SCRUM-55), 270×480 for the author's 1080×1920 videos (360×640 before F2). |
| `fps` | yes | The capture's frame rate. |
| `beep_timestamp_ms` | no | When the synchronisation beep played, on the frames' clock. Empty when none played, as in `video` recordings. |
| `silent_mode` | no | `true` or `false`: whether the set's workout session was in silent mode (ADR-0007). Empty outside a workout session, as in `video` recordings, or when the app was not told, and missing in recordings made before SCRUM-70. |

## Columns

| Column | Value |
| --- | --- |
| `timestamp_ms` | The frame's capture time in milliseconds. In the app, the camera's timestamp. In `video` recordings, `round(frame index × 1000 / fps)`, so the first frame is at 0. |
| `framing_valid` | `true` or `false`: whether framing was valid in this frame. Empty if not analysed. |
| `primary_angle` | The exercise's primary angle in degrees, on the measured side and from filtered coordinates. Empty without valid framing. |
| `<landmark>_x`, `<landmark>_y`, `<landmark>_z`, `<landmark>_visibility` | The raw, unfiltered landmark from MediaPipe Pose Landmarker: x and y normalised to the frame's width and height (unmirrored, upright), z MediaPipe's relative depth, and the model's visibility from 0 to 1. All 132 cells are empty when no person was detected. The app writes them at full precision. The video tool rounds them to 4 decimals, a tenth of a pixel at 640 px, to keep the fixtures small. |
| `phase` | The repetition's phase after this frame (DE-01): `IDLE`, `START`, `OUTWARD`, `TURNAROUND` or `RETURN`. One frame may cross several thresholds; this is the last phase it entered. Empty outside a set, or if not analysed. |
| `confirmed_errors` | The posture errors this frame confirmed, as error codes (Diseño §12.1) separated by `;`, in the rules file's order: `LPD_BEHIND_NECK;LPD_TORSO_SWING`. Each error appears on the one frame that confirmed it, not on the frames after. Empty when the frame confirmed none, or if not analysed. |
| `<landmark>_world_x`, `<landmark>_world_y`, `<landmark>_world_z` | The same landmark in MediaPipe's world coordinates: metres, with the origin between the hips. Its visibility is the one above. All 99 cells are empty when no person was detected. The app writes them at full precision; the video tool rounds them to 4 decimals, a tenth of a millimetre. |

The landmarks, in MediaPipe's index order (0 to 32): `nose`, `left_eye_inner`, `left_eye`, `left_eye_outer`, `right_eye_inner`, `right_eye`, `right_eye_outer`, `left_ear`, `right_ear`, `mouth_left`, `mouth_right`, `left_shoulder`, `right_shoulder`, `left_elbow`, `right_elbow`, `left_wrist`, `right_wrist`, `left_pinky`, `right_pinky`, `left_index`, `right_index`, `left_thumb`, `right_thumb`, `left_hip`, `right_hip`, `left_knee`, `right_knee`, `left_ankle`, `right_ankle`, `left_heel`, `right_heel`, `left_foot_index`, `right_foot_index`. Left and right are the person's own sides.

The core writes the columns in the order above; `phase`, `confirmed_errors` and the world landmarks were added in F2 (SCRUM-70), after the landmarks. Readers find columns by name, though, so the order may change. A recording made before SCRUM-70 has none of them: it reads with no phase, no confirmed errors, no world landmarks and no silent mode, and its analysis can be replaced as described below, though its world landmarks can only come from the video again.

## Changing the format

- **Adding** a header key or a column (F2 added the phase, for instance) keeps `format_version` at 1. Older readers ignore the new key or column, and newer readers must accept recordings without it.
- **Removing, renaming or redefining** a key or column breaks older recordings. That needs a new `format_version` and a reader that still accepts the old one.

## Format 2: ROM trials

Format 2 lets a recording hold one ROM trial (ADR-0016) instead of a set. It is a new version because `exercise`, which format 1 requires, has no value in a trial. The core reads and writes it since SCRUM-86, and the research build writes its sets in it; trials are recorded from SCRUM-92 on. When the ROM slice is finished, this section is folded into the tables above.

- **Readers** accept formats 1 and 2. A format-1 file reads as a set (`kind=set`, `camera_lens=front`).
- **Writers**: the app writes format 2 for sets and trials alike. The video tool keeps writing format 1, sets only, which stays readable, in both its steps: the Python writer, and the core's analysis step (`analyzeRecordings`), which writes a `video` recording in format 1. Format 1 cannot hold a trial or a rear lens, so the core refuses to write one in it.
- **Absent keys**: a format-2 writer writes every key, empty when it has no value, except `exercise` in a trial and `rom_movement` in a set, which are absent. A reader refuses a set with a trial key, and a trial with `exercise`, `beep_timestamp_ms` or `silent_mode`.
- **New columns** go after the world landmarks, in the order of the table below. A frame of a set holds none of them, and a frame of a trial none of `primary_angle`, `phase` and `confirmed_errors`; a reader refuses one that does.

### Header keys that change or are new

| Key | Required | Value |
| --- | --- | --- |
| `format_version` | yes | `2`. |
| `kind` | yes | `set` or `rom_trial`. |
| `exercise` | in a set | As in format 1. Absent in a trial. |
| `rom_movement` | in a trial | `ELBOW_FLEXION` or `ELBOW_EXTENSION`. Absent in a set. |
| `camera_lens` | yes | `front` or `rear`: sets use the front camera, trials the rear one (ADR-0011). |
| `measured_side` | in a trial | In a trial, the side the professional picked before it started, so it is always known. In a set, as in format 1. |
| `rules_version` | no | In a set, the training rules version; in a trial, the ROM rules version (`rom_vX.Y.Z.json`, ADR-0006). Empty if not analysed. |
| `trial_result` | in a trial, once analysed | `recorded`, `timeout` (no plateau before the trial's timeout), `framing_lost` or `cancelled`. |
| `trial_angle` | no | The trial's result: the median clinical angle of its plateau, in degrees, signed (negative in hyperextension). Only when `trial_result` is `recorded`. |
| `goniometer_angle` | no | The goniometer reading for the trial, in degrees, in the same signed convention. Empty when the researcher skipped it, and always empty unless `trial_result` is `recorded`. |

`beep_timestamp_ms` and `silent_mode` belong to sets and are empty in a trial. `camera_position` is `side` in an elbow trial, which is measured from the side.

### Columns that are new

| Column | Value |
| --- | --- |
| `clinical_angle` | The ROM movement's clinical angle in degrees, signed, on the measured side and from filtered coordinates. Empty without valid framing, and in sets. |
| `trial_state` | The trial's state after this frame (DE-06): `TRACKING`, `CANDIDATE`, `RECORDED` or `FAILED`. Empty in sets. |
| `pitch_deg`, `roll_deg` | The phone's tilt from vertical at this frame, from the accelerometer, so a later analysis can relate the error to the tilt. Empty in sets. |

In a trial, `primary_angle`, `phase` and `confirmed_errors` are empty.

### Trials in the research build

- **What**: every trial, from the tap that starts it to its end, whether recorded, failed or cancelled, one row per frame analysed. The same switch, participant code, storage and share sheet as sets (ADR-0013). There is no beep.
- **File**: named after the trial's local start time, participant code, ROM movement and side: `20270112-093015_DEV_ELBOW_FLEXION_left.csv.gz`.
- **Goniometer reading**: after a recorded trial, the result offers a field for the goniometer reading, signed and with one decimal at most, with «Guardar» and «Omitir». Starting the next trial or leaving the screen counts as skipping it. The trial's rows stay in memory until then (a trial is at most its timeout long, about 300 rows), and the file is written once, with the reading in its header.
- **Analysis**: `analyzedWith` replays a trial through the ROM analysis with a given ROM rules version, filling `clinical_angle`, `trial_state`, `trial_result`, `trial_angle` and `rules_version`, and keeps `goniometer_angle`. This is how a new ROM rules version is checked against the readings already taken.

## Analysis

`LandmarkRecording.analyzedWith(config)` replays a recording's landmarks, with their world landmarks, through the analysis core as one set, from its first frame to its last. It fills `framing_valid`, `primary_angle`, `phase`, `confirmed_errors`, `measured_side` and `rules_version` with what the core finds, and leaves timestamps, landmarks, world landmarks and the other header keys as they are. The video tool uses it as its second step, so video recordings hold what the app would have found.

## Recordings from the research build

The research build records every set from `startSet` to `stopSet`, one row per frame analysed during the set, unless recording is off in its research settings (ADR-0013). `SetRecorder` in the research flavor fills the header, and `RecordingStore` (`android/research-recording`, a JVM module only the research build contains) writes the file on its own thread, so recording adds no latency to the analysis.

- **File**: gzipped, in the app's private storage under `files/recordings/`, named after the set's local start time, participant code and exercise: `20261203-101722_DEV_LAT_PULLDOWN.csv.gz`. While the set runs the file ends in `.part`, and it is never listed or exported that way. The research settings list the recordings and export them all through the Android share sheet, then offer to delete them.
- **Header**: format 2, with `kind=set` and `camera_lens=front`. `source` is `app`. `silent_mode` is the workout session's, which Dart passes with `startSet`; Kotlin writes it here and changes nothing else for it (ADR-0007). `camera_position` is the one P07 recommends for the exercise (`oblique` for the leg press, `side` for the other two); the app cannot tell where the phone actually stands. `participant_code` comes from the research settings: letters, digits, `-` and `_`, up to 12 characters, as long as the account's `research_code` (Diseño §8). `measured_side` is the side fixed for the set: the one P08 chose, or, for a set started before framing was valid, the one chosen during the set; the header is written once it is known. `model_variant` is the model actually loaded, and it holds for the whole set: the app analyses with one fixed variant, which the research build's `debug.gymassistant.model` system property (`full` or `lite`, set with `adb shell setprop`) replaces when the app starts; an invalid value is ignored with a warning in the log. `fps` is the frame rate the camera is asked for (30): with the latest-frame strategy, fewer frames may be analysed, so the timestamps are the reference. `app_version` is the `pubspec.yaml` version, without the research build's `-research` suffix.
- **Beep**: when recording starts, a 200 ms tone plays (`ToneGenerator`, `TONE_PROP_BEEP`), and `beep_timestamp_ms` holds the moment it was asked to play, on the frames' clock; the sound starts a few milliseconds later. It is empty if the phone could not play it. No beep plays when recording is off.

## Repetitions and errors

A row holds an error only on the frame that confirmed it, so a set's repetitions and their errors have to be read back from the `phase` and `confirmed_errors` columns. From `android/`:

```sh
./gradlew :analysis-core:repetitionErrors --args="C:/path/to/exported/recordings"
```

It takes analysed recordings or directories of them, with absolute paths: the research build's from SCRUM-70 on, or the video tool's after its analysis step. For each one it prints a Markdown table with every counted repetition, its start and duration in seconds from the first frame, and its errors. Below the table come the set's correct share, how many repetitions carry each error, and what was not counted. The app keeps the same repetitions and errors in its local database (`repetition` and `detected_error`), which its set summary is computed from.

It follows the core's rules on each frame's phase:

- A repetition begins on the frame that leaves `START` for a moving phase.
- It closes on the frame that enters `START` again from `TURNAROUND` or `RETURN`. It counts if it lasted at least the `min_repetition_ms` of the rules version in the recording's header (SCRUM-77). A shorter one, such as standing up from the machine, records the same phases but doesn't count.
- It doesn't count when it enters `START` from `OUTWARD` (a partial range) or enters `IDLE` (framing lost for too long).
- An error belongs to the repetition under way on the frame that confirmed it, including the frame that closes it. A repetition rule such as the torso swing is judged on that closing frame, whose phase already reads `START`.
- Errors confirmed between repetitions, in a partial range, in a repetition cut short or in one too short were alerted but counted in no repetition. The tool lists them apart.

A recording is read with the rules version it was analysed with, so one made with rules 0.3.0 still counts a quick get-up as a repetition, as the app did then. Re-analyse it with `analyzeRecordings` to see it under a later version.

A frame keeps only the last phase it entered. A frame that went from `OUTWARD` past the limit and back into the band would therefore read as a partial range.

## Set frame rate

A research-build recording has one row per frame analysed during the set, so its timestamps measure the set frame rate (GLOSSARY) that RNF-02 and RNF-03 are judged on (SCRUM-55). From `android/`:

```sh
./gradlew :analysis-core:setFrameRates --args="C:/path/to/exported/recordings"
```

It takes recordings or directories of them, with absolute paths, and prints a Markdown table: per set, its exercise, model, frames, span from first to last frame, set frame rate, and how many whole seconds had fewer than 15 frames analysed. Then, per model, whether every set reached 15.

- The set frame rate is the set's mean: frames analysed divided by the set's duration. A recording holds no start or stop time, so the duration is estimated as the span from the first frame to the last plus one mean frame interval, which makes the rate (frames − 1) ÷ span. It alone decides whether a set reaches 15.
- Seconds are counted from the first frame, and the last, partial second is left out. Slow seconds are reported alongside the mean, not judged one by one.
- Latency is not in the recordings. It comes from the app's once-a-second performance log.
