---
status: accepted
---

# Training uses the front camera; ROM measurement the rear one

The phone stands on a tripod with its screen toward the user so live alerts can be read from 2 m (RNF-13), which makes the front camera the analysis camera. The rear camera gives a better image, but the user couldn't see feedback while training. The thesis documents don't state this choice; it belongs in Diseño.

**Consequences:** F1 must confirm that the front camera reaches a mean of 15 or more fps on the reference phone (RNF-02). The preview is mirrored for the user, but analysis runs on the unmirrored frames, so the skeleton overlay has to be mirrored to line up with the preview. Left and right come from the landmarks, never from the preview's orientation (ADR-0012).

**Analysis size (SCRUM-55):** analysis frames are scaled down to 480 on their long side, 360×480 upright, before MediaPipe. SCRUM-57 measured that size the fastest with Lite: a set frame rate of 18.9 against 15.6 at 640×480, and 25 ms less latency, with the primary angle as usable. MediaPipe's model works at 256×256 regardless, so the smaller frame saves only the upload and preprocessing. The reference phone's front camera can't deliver it: its 4:3 YUV sizes are 640×480 and 320×240, so asked for 480×360, CameraX gave 640×480 (SCRUM-55's first comparison sets). CameraX is therefore asked for 640×480, and each frame is scaled on the analysis thread, which cost 3–5 ms per frame in SCRUM-57. Lite's comparison sets with this scaling reached 360×480 on the phone, with a set frame rate of 14.2–17.1 (ADR-0015).

**ROM analyser (2026-12-17, ADR-0016):** the front camera is for training. ROM measurement uses the rear camera (RF-57, RF-55 in the ROM draft's numbering), because there the person reading the screen is the professional behind the phone, not the person being measured. The camera therefore takes the lens it starts with. The rear preview isn't mirrored, so neither is its overlay. The reference phone's rear 4:3 sizes must be checked before reusing 640×480 scaled to 360×480, and RNF-02's set frame rate target holds for the rear camera too (RNF-23 in the ROM draft).
