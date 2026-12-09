---
status: accepted
---

# Analysis uses the front camera

The phone stands on a tripod with its screen toward the user so live alerts can be read from 2 m (RNF-13), which makes the front camera the analysis camera. The rear camera gives a better image, but the user couldn't see feedback while training. The thesis documents don't state this choice; it belongs in Diseño.

**Consequences:** F1 must confirm that the front camera reaches a mean of 15 or more fps on the reference phone (RNF-02). The preview is mirrored for the user, but analysis runs on the unmirrored frames, so the skeleton overlay has to be mirrored to line up with the preview. Left and right come from the landmarks, never from the preview's orientation (ADR-0012).

**Analysis size (SCRUM-55, pending the comparison sets):** CameraX is asked for 480×360 analysis frames instead of 640×480, 360×480 upright. SCRUM-57 measured it the fastest with Lite: a set frame rate of 18.9 against 15.6 at 640×480, and 25 ms less latency, with the primary angle as usable. MediaPipe's model works at 256×256 regardless, so the smaller frame saves only the upload and preprocessing. If the front camera does not offer 480×360, CameraX takes the closest 4:3 size, and `capabilities` reports it. This paragraph is confirmed or withdrawn once the comparison sets of ADR-0015 have measured 480×360 without the prototype's scaling.
