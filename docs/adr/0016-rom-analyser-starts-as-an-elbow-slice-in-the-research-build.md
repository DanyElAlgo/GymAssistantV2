---
status: accepted
---

# The ROM analyser starts as an elbow slice in the research build

The ROM analyser (module M11, epic E8) exists only in two drafts, `4.1 Análisis épica de análisis de ROM.md` and `4.2 Diseño analizador de ROM.md`, and the F2 design review of 2026-12-15 kept E8 in F3. An elbow-only proof of concept is built early anyway, in `develop`, as the first thin slice of the real M11 rather than a throwaway prototype. It measures elbow flexion and extension live on the phone and shows one result, which stays on screen only until the next measurement. Most of it is pure Kotlin that F3 would otherwise write again in the same form: the plateau detection, the goniometer convention and the tilt maths. Those parts live in `analysis-core` with JUnit tests over recorded poses (RNF-18), and the showcase APK builds from `develop`.

It ships only in the research build (ADR-0013), reached from the research panel. RF-66 limits the analyser to approved professionals, and that gate is out of the slice's scope. Without it, the Play build would offer any anonymous user a clinical measurement whose accuracy targets (RNF-19, RNF-20 in the draft) are still only proposed.

**How the slice measures** (where it departs from the drafts, it says so):
- **Two ROM movements**, `ELBOW_FLEXION` and `ELBOW_EXTENSION`, chosen before the trial. A flexion trial records the highest clinical angle held, an extension trial the lowest. The professional also picks the measured side; framing then requires that side's points, which aren't chosen automatically as in training (ADR-0012).
- **Signed clinical angle.** The drafts' SUPPLEMENT convention (180° − θ) has no sign, so an elbow hyperextended 10° would read 10°, exactly like a 10° extension deficit, which means the opposite clinically. The slice gives the angle a sign: flexion bends the forearm toward the front of the upper arm. In a side view, that is the sign of the cross product of shoulder→elbow and elbow→wrist, taken with the direction the patient faces, which the nose and the ear of the measured side give. Those two become required points, and hyperextension reads negative.
- **Plateau.** It counts only after the angle has moved at least a minimum excursion from where the trial began, in the movement's direction, so a patient resting at the start doesn't register at once. The first plateau completed ends the trial, as in DE-06. A pause on the way to the limit therefore records the pause's angle; the instructions tell the patient to go to the limit and hold it there. A trial with no plateau before the timeout fails.
- **Plateau frame.** While a plateau is a candidate, its analysis frames (360×480) are buffered in memory and dropped as soon as the angle leaves the margin. When the plateau completes, the frame whose angle is closest to the median stays on screen with its skeleton and angle, and the rest are released. The sharper preview image was not used, because its pose and angle would not be the ones shown. The frame stays in Kotlin (ADR-0005).
- **Level.** A trial may start only after framing has been valid and the phone level, in pitch and roll, for the ready hold. Roll doesn't change an angle measured between two segments, but pitch adds perspective error. The accelerometer can't measure yaw, whether the camera faces the movement squarely, so that is a stated limitation. The tilt maths is pure and lives in `analysis-core`, while reading the sensor stays in the app module.
- **Values.** The values come from `rom_vX.Y.Z.json` (ADR-0006, amended), starting at a provisional 0.1.0.

**Considered options:** a throwaway prototype on a `prototype/` branch would leave the 2026-12-15 decision untouched and need no spec edits. It was rejected because the branch would fall behind `develop` and F3 would rebuild what could have stayed. A hidden entry in the Play build was rejected for the reason above.

**Consequences:**
- The 2026-12-15 decision becomes: E8 stays in F3, except this elbow slice, delivered early. `docs/thesis-pending.md` records it.
- The app keeps no result for its user, but the research build records every trial as a landmark recording (ADR-0013, amended), as it does sets.
- The slice leaves out the patient file, saving results, the photo, three attempts per side, comparisons, compensations, sync and the role gate. Each joins M11 as its own story in F3.
- Every rule of the codebase applies to the slice as to any other code: English names, ARB strings in `es`, `en` and `pt`, frames kept in memory (ADR-0005, amended for the plateau frame) and the rear camera (ADR-0011, amended).
- E8 keeps the drafts' numbers, except the two that collide with landmark recording and the start hold: the drafts' HU-33 and HU-34 become HU-47 and HU-48, and RF-49 and RF-50 become RF-69 and RF-70 (`docs/thesis-pending.md`). The slice covers the core of RF-52, RF-54, RF-55, RF-56 and RF-57 and delivers part of HU-35 to HU-38. Epic E8 is SCRUM-78, and HU-37 and HU-38 are SCRUM-79 and SCRUM-80; the author creates HU-35 and HU-36. The slice's spec is a Tarea labelled `spec` and `F2`, related to those four stories, and its sub-tasks sit under them.
- The design draft's table of angles per movement gives the elbow SUPPLEMENT without a sign. It needs the sign, the two elbow ROM movements, the separate rules file and the named body points when the drafts merge into Diseño.

Source: `4.1 Análisis épica de análisis de ROM.md` §4.1.1, §4.1.4, §4.1.7; `4.2 Diseño analizador de ROM.md` §4.2.4, §4.2.7.
