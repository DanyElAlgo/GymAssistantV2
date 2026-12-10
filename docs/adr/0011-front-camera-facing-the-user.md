---
status: accepted
---

# Analysis uses the front camera

The phone stands on a tripod with its screen toward the user so live alerts can be read from 2 m (RNF-13), which makes the front camera the analysis camera. The rear camera gives a better image, but the user couldn't see feedback while training. The thesis documents don't state this choice; it belongs in Diseño.

**Consequences:** F1 must confirm that the front camera reaches a mean of 15 or more fps on the reference phone (RNF-02). The preview is mirrored for the user, but analysis runs on the unmirrored frames, so the skeleton overlay has to be mirrored to line up with the preview. Left and right come from the landmarks, never from the preview's orientation (ADR-0012).

**Analysis size (SCRUM-55, pending the comparison sets):** analysis frames are scaled down to 480 on their long side, 360×480 upright, before MediaPipe. SCRUM-57 measured that size the fastest with Lite: a set frame rate of 18.9 against 15.6 at 640×480, and 25 ms less latency, with the primary angle as usable. MediaPipe's model works at 256×256 regardless, so the smaller frame saves only the upload and preprocessing. The reference phone's front camera can't deliver it: its 4:3 YUV sizes are 640×480 and 320×240, so asked for 480×360, CameraX gave 640×480 (SCRUM-55's first comparison sets). CameraX is therefore asked for 640×480, and each frame is scaled on the analysis thread, which cost 3–5 ms per frame in SCRUM-57. This paragraph is confirmed or withdrawn once ADR-0015's Lite sets have been measured with this scaling.
