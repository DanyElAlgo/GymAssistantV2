---
status: accepted
---

# Camera frames never leave memory

Frames are processed and discarded inside the Kotlin module. No frame or video is ever written to disk, sent over a channel, or sent over the network. Other gym members appear in the camera image, the pilot needs approval from the university's ethics committee, and the privacy argument in the thesis rests on this guarantee (RNF-07).

**Consequences:** landmarks and angles are data, not images, so they may be stored, for example as calibration recordings. Anything that saves or uploads imagery, including a debug screenshot feature, breaks this guarantee and must be raised with the user first. RNF-07 is verified by reviewing the code and the network traffic. The guarantee covers what the app captures. The author's own videos (ADR-0014), which show only the author and are copied by hand onto a test phone for the phone-vs-desktop check (SCRUM-59), are test input the app never writes, and the frames decoded from them also stay in memory.

**ROM analyser (2026-12-17, ADR-0016):** one frame may stay in the Kotlin module's memory to be shown on screen: the ROM analyser's plateau frame, drawn in the native camera view with its skeleton and angle until the next trial starts or the screen closes, then released. It is never written to disk, never crosses the Flutter channel and is never sent; Flutter receives only the angle. Showing a frame isn't saving or sending one, so RNF-07 doesn't change. Saving the plateau frame as a photo (RF-59, RF-57 in the ROM draft's numbering) would break this ADR and needs its own decision, together with the RNF-07 change the draft proposes.

Source: Análisis RNF-07, §7.2, §7.4; Marco Metodológico §6.1.
