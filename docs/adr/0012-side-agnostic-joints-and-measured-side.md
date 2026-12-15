---
status: accepted
---

# Exercises name joints without a side; the measured side is chosen at framing

The rules file names an exercise's required joints and measurements by joint (hip, knee, ankle…), not by MediaPipe landmark index. When framing becomes valid, the side whose required landmarks have the higher mean visibility becomes the measured side, and it stays fixed for the set. A side view shows only one side clearly, and which one depends on where the tripod stands relative to the machine. Hardcoding the left side, as the Diseño §8.5 example does with landmarks 23/25/27, would fail whenever the phone is on the other side.

**Consequences:** this changes the rules-file format in Diseño §8.5. Every landmark recording stores the measured side so it can be interpreted later.

**Body points (F2 design review, 2026-12-15):**
- **Names.** Posture rules need points that aren't joints: the ear and nose for the bar behind the neck, the heel and foot index for foot rotation. The side-agnostic names therefore name body points (`BodyPoint` in code, `required_points` in the rules file, `missing_points` in the `framing` event) instead of joints. Joints remain the vertices of joint angles. The nose has a single landmark, which serves either side.
- **Framing.** Framing requires every body point that the exercise's primary angle and posture rules use, so no rule passes a repetition only because it couldn't see its points.
- **World coordinates.** Foot rotation is measured in MediaPipe's world coordinates (Marco Teórico §2.5), so poses and landmark recordings also carry the world landmarks.
