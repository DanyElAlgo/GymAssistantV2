# Measuring on the phone

How to measure frame rate (RNF-02, RNF-03) and latency (RNF-01) on the reference phone, the Redmi 13 on Android 15. The F1 figures in ADR-0015 were measured this way. The author runs the phone steps; an agent gives these commands and reads what comes back.

## 1. Install a profile build of the research app

A debug build runs slower and makes the figures look worse. From the repo root:

```powershell
flutter build apk --profile --flavor research
```
```powershell
adb install -r build\app\outputs\flutter-apk\app-research-profile.apk
```

## 2. Choose the model variant (only to compare variants)

The app uses `ModelVariant.FIXED` (ADR-0015). To compare, set a system property, then force-stop the app, because it reads the property once, when it starts:

```powershell
adb shell setprop debug.gymassistant.model lite
```
```powershell
adb shell am force-stop io.github.danyelalgo.gymassistant.research
```

`full` is the other value. The phone forgets the property when it restarts, and the app ignores a misspelled value with a warning in the log.

## 3. Save the performance log during the sets

While it analyses, `AnalysisController` logs one line per second:

```
12-10 17:17:51.343  3746  3746 I AnalysisController: performance fps=16.2 latency_ms=190 variant=LITE size=360x480
```

- `latency_ms` is the median for that second, from capture to analysis. It is null when no frame was analysed.
- `size` is the analysis size. Check it on the first lines: a camera that can't give the size asked for falls back silently (SCRUM-55).

Keep this running in a terminal from before the first set until after the last:

```powershell
adb logcat -s AnalysisController:I PoseEstimator:W | Tee-Object -FilePath sets-logcat.txt
```

- The file is saved in the terminal's folder. Ctrl+C is safe: it keeps every line up to then. To continue later, add `-Append`, or `Tee-Object` overwrites the file.
- PowerShell 5.1 saves it as UTF-16. `setLatencies` reads both UTF-16 and UTF-8; other tools may need `iconv -f utf-16`.

## 4. Record the sets and export them

In the research settings, turn recording on and set a participant code (`DEV` for the author, never a name). Each set, from Iniciar to Terminar, leaves a recording named `yyyyMMdd-HHmmss_<participant>_<EXERCISE>.csv.gz`. Export them through the share sheet to a folder on the computer.

To compare variants, alternate them (Lite, Full, Lite, Full), so that the phone warming up doesn't count against only one. Record the sets you compare on the same day: in F1, Lite took about 40 ms more per frame on the leg press day than the day before, and with one day per exercise the cause couldn't be told apart (ADR-0015).

## 5. Measure

From `android/`, with absolute paths, because the tools run from their own module folder:

```powershell
./gradlew :analysis-core:setFrameRates --args="C:/path/to/recordings"
```
```powershell
./gradlew :analysis-core:setLatencies --args="C:/path/to/sets-logcat.txt C:/path/to/recordings"
```

- **`setFrameRates`** gives each set's set frame rate (GLOSSARY) and its seconds below 15, from the recording alone. Per model variant, it says whether every set reached 15.
- **`setLatencies`** gives each set's median latency, its slowest second, and the variant and analysis size the log reports. It uses the log lines from the set's start, taken from the recording's name, until one second after its last frame. A set with no lines in that window means the log wasn't running during it. "not logged" in the size column means the log is from before the size was logged.

For RNF-03, record one long set the same way and read its seconds below 15 along with the set frame rate.

## Phone against desktop

The instrumented test that checks the phone finds the same landmarks as the desktop tool is described in [tools/video_recordings/README.md](../tools/video_recordings/README.md#phone-against-desktop-scrum-59). `adb logcat -d` prints the saved log and exits, so it returning at once is normal. If it shows nothing, widen it to the test runner's lines: `adb logcat -d -t 3000 -s TestRunner PhoneVsDesktop`.
