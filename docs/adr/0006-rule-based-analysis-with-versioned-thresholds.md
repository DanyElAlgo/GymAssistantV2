---
status: accepted
---

# Errors are detected by angle rules with calibrated thresholds, not a trained model

Each posture error is a hand-written rule over joint angles with a threshold, persistence and priority, and repetitions are counted by a state machine with hysteresis. No classifier is trained. The thresholds live in a versioned JSON rules file shipped as an app asset (`assets/rules/rules_vX.Y.Z.json`), not in code, and every workout session stores the rules version it was measured with. A trained model would need a much larger labelled dataset than the pilot can produce, and rules are explainable to instructors and to the thesis committee. The "model" in CRISP-DM is therefore the set of thresholds, and calibration means fitting them to labelled gym recordings.

**Versioning:** 0.x versions are provisional: concrete but uncalibrated values used during development (F1 ships `rules_v0.1.0.json`). 1.0.0 is the first calibrated version, and pilot data is only measured with 1.x or later. Every version, provisional or not, has concrete values; `null` only appears in the design template.

**Consequences:** changing a threshold means a new rules-file version, never a code change (RF-19, RNF-17). The active version is a single constant in the Flutter app, which sends it to the native analysis and stores it with each workout session; pointing it at another shipped file is the only code change a new version needs. An invalid rules file, or one whose declared version differs from the one asked for, is refused with `INVALID_CONFIG` and the error is logged. It is never replaced by other values, because a set measured with thresholds nobody chose would corrupt pilot data. The files ship inside the app, so a JUnit test loads every one of them and CI stops an invalid file before release. Pilot results must always be reported together with the rules version used.

**F2 (design review, 2026-12-15):**
- **Feedback timing.** The rules file also carries a `feedback` block with the alert cooldown and display time. They aren't thresholds, but they change what the pilot measures, so they are versioned and reported with everything else. Dart reads that block; Kotlin reads the rest.
- **Times, not frame counts.** Persistence and the lost-framing limit (set per exercise) are times in milliseconds. Lite's frame rate swings between about 10 and 25 fps within a set, so a number of frames would mean a different time from one second to the next.
- **Joint angles.** Phase bands and angle thresholds are joint angles, 180° with the limb straight. Marco Teórico's flexion values are converted when they enter the file.
- **One schema.** The loader knows only the current schema. `rules_v0.2.0.json` replaces `rules_v0.1.0.json`, which had no rules to replay, and the tools re-analyse older landmark recordings with the current version.
- **Not in the file.** The start hold's duration and its one-minute window are app constants, because they change nothing that is measured.

**ROM analyser (2026-12-17, ADR-0016):**
- **Its own file.** ROM values live in a separate versioned asset, `assets/rules/rom_vX.Y.Z.json`, with its own version and its own active-version constant in Dart. Goniometer validation recalibrates ROM on its own schedule (RNF-19, RNF-20 in the ROM draft), and a ROM change must not bump the training rules version that pilot results are reported with. The draft's `rom` section inside the training rules file is not used. Everything else above applies to it: 0.x is provisional and 1.0.0 is the first version validated against the goniometer; an invalid file, or one whose version differs from the one asked for, is refused with `INVALID_CONFIG`; and the JUnit test loads every shipped file.
- **What it holds.** The plateau's margin, minimum time and minimum excursion, the trial timeout, the minimum visibility, the maximum tilt, the ready hold (framing valid and the phone level for this long before a trial may start, the ROM counterpart of `min_valid_framing_ms`) and the ROM movements. Each movement names its body points without a side (`shoulder`, `elbow`, `wrist`…, ADR-0012) instead of the draft's MediaPipe indices, and declares its clinical-angle convention. The loader accepts only the conventions that are built; the elbow slice builds one.

Source: Marco Teórico §3.2; Marco Metodológico §2.2; Diseño §1.1, §8.5.
