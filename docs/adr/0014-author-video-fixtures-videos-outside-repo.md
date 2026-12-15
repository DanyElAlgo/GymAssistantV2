---
status: accepted
---

# Early test fixtures come from the author's own videos; the videos stay out of the repo

Before any gym recordings exist, the author recorded lat-pulldown sets of themself from the side, oblique and front camera positions, with known errors per repetition. A desktop tool in `tools/` extracts landmark recordings from these videos with the MediaPipe pose models the app ships (the fixtures use Full). The compressed recordings (side, oblique, idle and no-person clips) and a ground-truth manifest are committed as test fixtures. The videos never enter the repository (MM §6.1). This gives the F1 angle checks and the F2 counting and lat-pulldown rule tests real data months before calibration in the gym.

**Consequences:** the repository is public, so these fixtures publish the author's body measurements, with the author's consent as both subject and owner. Publishing is a one-way door: data pushed to a public repo can't be fully withdrawn. Recordings of anyone else never go into the repo. The desktop and Android MediaPipe runtimes may produce slightly different landmarks, so one clip is checked on the phone before tests depend on exact values (SCRUM-59): the video is copied by hand into the app's storage on a test phone, never into the repo. What its outcome means for F2 is decided in SCRUM-55. Leg-press and leg-extension rules still need gym data (F4).

**F2 (design review, 2026-12-15):**
- **Lite fixtures.** The lat-pulldown fixtures are regenerated from the same videos and manifest with Lite at the app's 360×480, replacing the Full recordings, so the tests see what the app sees (ADR-0015). No new body data is published. F2's first ticket reruns SCRUM-59's phone check against them.
- **New simulated sets.** Before F4, the author also records simulated leg-press sets (seated, oblique) and leg-extension sets (a chair, from the side), tagged by error, with correct as its own tag. Partial-repetition sets are added for all three exercises. Every new recording ends with the author getting up and walking to the phone, so the tests also check that leaving the machine adds no repetition. How a set mixing errors is tagged is decided in the ticket that needs it. The rules above still apply: the videos stay outside the repo, and only the author's landmarks are committed.
- **Exact results.** Fixture tests require each manifest's exact repetition count and errors per repetition. A fixture that sensible provisional thresholds can't match is reported as a finding and marked as a known failure with its reason, never hidden by tuning to it.
- **Still F4.** The real machines and the volunteers still wait for F4.
