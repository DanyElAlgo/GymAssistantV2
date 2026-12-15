---
status: accepted
---

# The pose model variant is chosen by the set frame rate on the reference phone

The app ships the MediaPipe Pose Landmarker Lite and Full models and analyses with one fixed variant, `ModelVariant.FIXED`, so every set of a workout session and a participant's pretest and posttest use one model (SCRUM-58). The variant is chosen by a rule written before measuring, so the measurements can't bend it: **Full if its set frame rate is 15 or more in every comparison set; otherwise Lite. If Lite doesn't reach 15 either, Lite is chosen anyway, as the faster one, and RNF-02 is reported as not met.** RNF-01 (median latency ≤ 300 ms) has to hold with the variant chosen; if it doesn't, that is a finding. Accuracy does not enter the rule. What the chosen variant costs in accuracy is recorded below as a limitation.

**Chosen: Lite.** Full fell below 15 in all six of its comparison sets.

## Measurements

Every measurement is on the reference phone, a Redmi 13 on Android 15, with the research build as a profile build and the GPU delegate. The set frame rate (GLOSSARY) is a set's frames analysed divided by its duration, from its landmark recording (`:analysis-core:setFrameRates`). Latency is the median of the performance log's per-second medians.

**Comparison sets**, about two per exercise with each variant, chosen with `debug.gymassistant.model`. The lat pulldown and leg extension sets were recorded on 2026-12-09, the leg press sets on 2026-12-10.

The first sets were meant to run at 480×360, but every recording reports 640×480. The front camera's 4:3 YUV sizes are 640×480 and 320×240, so CameraX fell back to 640×480. The app now asks for 640×480 and scales each frame down to 360×480 (ADR-0011), and Lite is measured again at that size. Full is not, because its result can't change the choice: it stayed below 15 at 640×480 in every set, and at 360×480 it reached 13.9 in SCRUM-57.

At 640×480:

| Exercise | Variant | Set | Set frame rate | Seconds below 15 | Median latency |
| --- | --- | --- | --- | --- | --- |
| Lat pulldown | Lite | `20261209-184635` | 17.2 | 51 of 209 (24.4 %) | 186 ms |
| Lat pulldown | Lite | `20261209-185437` | 18.0 | 36 of 213 (16.9 %) | 180 ms |
| Lat pulldown | Full | `20261209-185100` | 12.7 | 131 of 186 (70.4 %) | 205 ms |
| Lat pulldown | Full | `20261209-185843` | 12.7 | 291 of 335 (86.9 %) | 210 ms |
| Leg extension | Lite | `20261209-191107` | 17.0 | 45 of 214 (21.0 %) | 186 ms |
| Leg extension | Lite | `20261209-192038` | 15.1 | 175 of 417 (42.0 %) | 201 ms |
| Leg extension | Full | `20261209-191519` | 12.9 | 242 of 292 (82.9 %) | 208 ms |
| Leg extension | Full | `20261209-192810` | 12.1 | 236 of 276 (85.5 %) | 213 ms |
| Leg press | Lite | `20261210-111437` | 13.9 | 87 of 147 (59.2 %) | 225 ms |
| Leg press | Lite | `20261210-112333` | 11.7 | 49 of 55 (89.1 %) | 245 ms |
| Leg press | Lite | `20261210-113259` | 13.6 | 79 of 123 (64.2 %) | 223 ms |
| Leg press | Full | `20261210-112921` | 11.8 | 103 of 120 (85.8 %) | 221 ms |
| Leg press | Full | `20261210-113542` | 11.7 | 109 of 117 (93.2 %) | 222 ms |

Lite on the leg press was slow for a reason other than detection: its frame rate stayed as low in the seconds with framing 90 % valid or more, and the camera still delivered 30 fps (gaps of 33 ms between analysed frames in every set). Lite simply took about 40 ms more per frame than the day before. RNF-01 held in every set, at 180–245 ms. With one day per exercise, it can't be told whether the cause is the exercise or the phone's state that day.

Lite at 360×480, scaled, all recorded on 2026-12-10 in sets of about 3 minutes:

| Exercise | Variant | Set | Set frame rate | Seconds below 15 | Median latency |
| --- | --- | --- | --- | --- | --- |
| Lat pulldown | Lite | `20261210-171750` | 15.9 | 56 of 179 (31.3 %) | 196 ms |
| Lat pulldown | Lite | `20261210-172139` | 17.1 | 31 of 179 (17.3 %) | 188 ms |
| Leg extension | Lite | `20261210-172728` | 16.6 | 46 of 179 (25.7 %) | 191 ms |
| Leg extension | Lite | `20261210-173110` | 16.6 | 40 of 179 (22.3 %) | 195 ms |
| Leg press | Lite | `20261210-174015` | 15.8 | 67 of 179 (37.4 %) | 199 ms |
| Leg press | Lite | `20261210-174419` | 14.2 | 100 of 179 (55.9 %) | 228 ms |

Five of the six sets reach 15; the second leg press set doesn't. RNF-01 holds in all of them. Against the sets at 640×480, Lite's lowest set rose from 11.7 to 14.2 and its sets reaching 15 from four of seven to five of six, but the lat pulldown sets came out lower (16.5 against 17.6 on average). The sets at the two sizes were recorded on different days, so they don't isolate the size; SCRUM-57's phases within one set remain the measurement of it.

**RNF-03:** planned as one continuous session of at least 15 minutes with the candidate variant, the camera on throughout, and sets and rests of all three exercises as in a real workout. It passes if the app never closes and every set reaches a set frame rate of 15.

It was run on 2026-12-10 as a single lat pulldown set of 15.9 minutes (`20261210-182341`), with Lite at 360×480. The camera was on for about 18 minutes, from P08 to the end of the set, and the app ran as one process throughout. The set frame rate was 15.4, with 328 of 954 seconds (34.4 %) below 15. Over 3-minute blocks it stayed between 14.8 and 15.9 with no downward trend, so no sign of the phone slowing as it warmed. Median latency was 197 ms, above 300 ms in 2 seconds of 937. **RNF-03 is met for this session.** It covers one exercise without rests, though, not the planned workout: the leg press, where a Lite set reached 14.2, was not run for 15 minutes.

Before these sets:
- **Diagnosis (2026-12-07, `docs/fps-diagnosis-redmi-13.md`).** MediaPipe is the bottleneck, at 90–190 ms per frame. Standing still at 640×480: Full 14 fps, Lite 18 fps. During a set, Lite jumps between about 20–25 and 10–12 fps. The GPU's clock is the likely cause, but it can't be read without root.
- **Analysis size (SCRUM-57).** At 480×360, Lite reached a set frame rate of 18.9 and Full 13.9. Full stays below 15 at every size, so its limit is the model.

## Limitations

- **Simulated sets.** There are no machines yet. The sets are a lat pulldown with a band or a stick from the side, a leg extension on a chair from the side, and a simulated leg press seated in the oblique position. The confirmation on the real machines joins the F4 calibration.
- **One phone.** The Redmi 13 is the only reference phone.
- **Leg press detection.** In the simulated leg press sets, the author saw both variants lose the legs while bent, and Full follow extended legs better than Lite. This was observed on screen, not measured; the F2 counting tests and the F4 calibration should check it.
- **Lite's accuracy.** On the author's videos, analysed on the desktop, Lite moves the elbow angle away from Full by a P95 of 4–9° from the oblique position and 23–62° from the side (largest 159°), pooled P95 19.9° over 11 076 frames (`compare_variants.py`). With the fixtures made with Lite, one F1 check fails: in `side_correct`, two pulls bottom out at 91–95° with Lite against 55–85° with Full, so 6 elbow cycles of 8 are counted. With the fixtures regenerated with Lite at the app's 360×480 (SCRUM-62; the 1080×1920 videos become 270×480), it counts 7: the second pull bottoms out at 99°. The check marks `side_correct` as a known failure with that reason instead of moving its limit.
- **Phone against desktop (SCRUM-59).** On the phone, Lite misses the 5° gate: P95 6.92°, largest 31.39°. Full passes it with a P95 of 3.58°. Rerun on 2026-12-11 with the fixed variant, Lite, without overriding the model: the same P95 6.92° and largest 31.39°, over 1350 of 1410 frames, with the right side measured on both. The differences sit in the far arm and leg (left wrist P95 51.9 px, left ankle 24.5 px); the measured right arm stays within 6.2 px. This is an F2 risk: the desktop fixtures are Full, and the app's Lite reads the elbow differently. Rerun on 2026-12-15 (SCRUM-62) against the regenerated references, analysed at 270×480 on both sides: Lite still misses the gate with a P95 of 6.54° and a largest difference of 20.31°, over 1350 of 1410 frames, with the right side measured on both. Full passes at that size with a P95 of 3.69° and a largest difference of 9.25°, so the gap comes from Lite, not from the size. The differences still sit in the far arm (left wrist P95 39.4 px against 31.8 px with Full); the measured right arm stays within 4.3 px. With the fixtures now Lite, the risk is smaller but remains: a threshold read off the desktop fixtures can sit a few degrees away from what the phone reads, so F2's thresholds need margins of that order.

## Consequences

- `ModelVariant.FIXED` is set to the chosen variant. `debug.gymassistant.model` stays a measurement-only override (ADR-0013).
- **Fixtures stay Full and 360×640 through F1.** The desktop tool still fits videos into 480×640, the app's size before ADR-0011's amendment. F2's spec decides, with these figures, whether the fixtures move to the chosen variant and the app's 360×480. It also decides how the counting tests handle `side_correct`. Until then, F2's lat-pulldown tests run on a model and a size the app doesn't use. **Decided in F2's design review (2026-12-15):** the fixtures move to Lite at 360×480 (ADR-0014). Done in SCRUM-62. `side_correct` keeps its 8 repetitions: the lat-pulldown limit goes between the deepest partial pull and Lite's shallowest full pull, from the regenerated and the new recordings, and if they overlap that is reported as a finding.
- **Leg press in F2.** The lost-framing limit is set per exercise. If Lite still loses the legs at the bottom of the leg press for longer than any sensible limit, F2 reports it as a finding for the F4 calibration on the machine. The leg press doesn't switch to Full, which would break the single fixed variant and doesn't reach 15 either.
- **RNF-02**, with Lite at 360×480: met on the lat pulldown and the leg extension, not met on the leg press, where one of two sets reached 14.2 with 55.9 % of its seconds below 15. The sets were simulated without machines, so the real leg press may behave otherwise; F4 measures it on the machine. The RNF-03 set, a lat pulldown, agrees at 15.4. The target stays at 15.
- The thesis edits this needs are listed in SCRUM-55 and left to the author.

Source: Análisis RNF-01, RNF-02, RNF-03; SCRUM-55, SCRUM-57, SCRUM-58, SCRUM-59.
