---
status: proposed
---

# The pose model variant is chosen by the set frame rate on the reference phone

> **Draft (SCRUM-55).** Gaps marked **[TBD]** are filled after the comparison sets and the RNF-03 session. The status becomes `accepted` then.

The app ships the MediaPipe Pose Landmarker Lite and Full models and analyses with one fixed variant, `ModelVariant.FIXED`, so every set of a workout session and a participant's pretest and posttest use one model (SCRUM-58). The variant is chosen by a rule written before measuring, so the measurements can't bend it: **Full if its set frame rate is 15 or more in every comparison set; otherwise Lite. If Lite doesn't reach 15 either, Lite is chosen anyway, as the faster one, and RNF-02 is reported as not met.** RNF-01 (median latency ≤ 300 ms) has to hold with the variant chosen; if it doesn't, that is a finding. Accuracy does not enter the rule. What the chosen variant costs in accuracy is recorded below as a limitation.

**Chosen: [TBD].**

## Measurements

Every measurement is on the reference phone, a Redmi 13 on Android 15, with the research build as a profile build and the GPU delegate. The set frame rate (GLOSSARY) is a set's frames analysed divided by its duration, from its landmark recording (`:analysis-core:setFrameRates`). Latency is the median of the performance log's per-second medians.

**Comparison sets** at 480×360 (ADR-0011), about two per exercise with each variant, chosen with `debug.gymassistant.model`:

| Exercise | Variant | Set | Set frame rate | Seconds below 15 | Median latency |
| --- | --- | --- | --- | --- | --- |
| [TBD] | | | | | |

**RNF-03:** one continuous session of at least 15 minutes with the candidate variant, the camera on throughout, and sets and rests of all three exercises as in a real workout. It passes if the app never closes and every set reaches a set frame rate of 15. **[TBD: duration, sets, set frame rates, whether the app stayed up.]**

Before these sets:
- **Diagnosis (2026-12-07, `docs/fps-diagnosis-redmi-13.md`).** MediaPipe is the bottleneck, at 90–190 ms per frame. Standing still at 640×480: Full 14 fps, Lite 18 fps. During a set, Lite jumps between about 20–25 and 10–12 fps. The GPU's clock is the likely cause, but it can't be read without root.
- **Analysis size (SCRUM-57).** At 480×360, Lite reached a set frame rate of 18.9 and Full 13.9. Full stays below 15 at every size, so its limit is the model.

## Limitations

- **Simulated sets.** There are no machines yet. The sets are a lat pulldown with a band or a stick from the side, a leg extension on a chair from the side, and a simulated leg press seated in the oblique position. The confirmation on the real machines joins the F4 calibration.
- **One phone.** The Redmi 13 is the only reference phone.
- **Lite's accuracy.** On the author's videos, analysed on the desktop, Lite moves the elbow angle away from Full by a P95 of 4–9° from the oblique position and 23–62° from the side (largest 159°), pooled P95 19.9° over 11 076 frames (`compare_variants.py`). With the fixtures made with Lite, one F1 check fails: in `side_correct`, two pulls bottom out at 91–95° with Lite against 55–85° with Full, so 6 elbow cycles of 8 are counted.
- **Phone against desktop (SCRUM-59).** On the phone, Lite misses the 5° gate: P95 6.92°, largest 31.39°. Full passes it with a P95 of 3.58°. **[TBD: the rerun with the chosen variant.]**

## Consequences

- `ModelVariant.FIXED` is set to the chosen variant. `debug.gymassistant.model` stays a measurement-only override (ADR-0013).
- **Fixtures stay Full and 360×640 through F1.** The desktop tool still fits videos into 480×640, the app's size before ADR-0011's amendment. F2's spec decides, with these figures, whether the fixtures move to the chosen variant and the app's 360×480. It also decides how the counting tests handle `side_correct`. Until then, F2's lat-pulldown tests run on a model and a size the app doesn't use.
- **RNF-02** is reported as met or not met with the comparison sets and the share of seconds below 15. Its target stays at 15. **[TBD]**
- The thesis edits this needs are listed in SCRUM-55 and left to the author.

Source: Análisis RNF-01, RNF-02, RNF-03; SCRUM-55, SCRUM-57, SCRUM-58, SCRUM-59.
