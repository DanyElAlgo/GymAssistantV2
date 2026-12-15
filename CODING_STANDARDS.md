# Coding standards

Judgement calls for review. Rules a tool can check belong in CI instead. Conventions every agent needs while writing (English names, ARB files, the ADR-backed constraints) are in `CLAUDE.md`.

## Measured claims

This project's ADRs, docs and PR bodies report measurements that the thesis repeats, so a wrong figure spreads into a graded document. These rules apply to every figure or finding in an ADR, a doc under `docs/` or `tools/`, a KDoc or comment, and a PR body.

- **Traceable.** Each figure names what produced it: the recordings by name or date, the tool (`setFrameRates`, `setLatencies`, `compareVariants`), or the test. The reviewer checks the figure against that source when it is in the diff or the repo.
- **Scoped.** A claim covers exactly what was measured: the side and joints, the exercise, the model variant, the analysis size, the number of sets, and whether the sets were simulated or on a machine. Example: "the measured right arm stays within 6.2 px", rather than "the right side", when the right heel exceeds it.
- **Causes stay open.** A claim about a cause states what the data shows and names what it can't tell apart, such as the exercise against the day it was recorded.
- **Docs match the code.** A formula, threshold or unit stated in a doc or KDoc is the one the code computes. A rename or formula change in one is made in the other in the same change.
- **Counts match the diff.** A count or list in a PR body (tests added, files changed, sets recorded) matches the diff or the data it describes.
- **Committed sources only.** Docs and comments link to files committed in the repo. The author's local notes and the recordings outside the repo are described by name and place, never linked as if a reader could open them.
