---
status: accepted
---

# A silent mode that records technique without giving feedback

The app can run a set that detects and records every error but shows no alerts and no error breakdown in the set summary. The research uses a pretest/posttest design: technique must be measured before and after four weeks of feedback, and those measurements are only valid if the app does not coach the user during them. A professional can switch it on for a linked user's measurement sessions.

**Consequences:** silent mode is a core research feature, not a mute toggle (that is a separate setting that only turns off the sound). Detection, counting and storage must behave identically with or without it; only the presentation changes.

**Per workout session (F2 design review, 2026-12-15):**
- Silent mode is chosen on P06 before the first set and stays fixed for the whole workout session, which stores it, so a pretest or posttest is never half coached.
- Kotlin receives it with each `startSet` only to write it in the landmark recording's header. Flutter applies it:
  - P09 shows only the repetition counter.
  - P10 shows only the total repetitions.
  - P11 shows no correct percentage.
- The tone that marks the start of a set still plays, because it says nothing about technique.

Source: Análisis "Decisiones de alcance", RF-23, RF-46; Marco Metodológico §1.3.
