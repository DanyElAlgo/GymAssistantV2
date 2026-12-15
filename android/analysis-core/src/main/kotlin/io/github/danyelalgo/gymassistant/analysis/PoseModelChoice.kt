package io.github.danyelalgo.gymassistant.analysis

/**
 * The pose model the analysis uses, chosen once, when it is created, and never changed after,
 * so every set of a workout session is analysed with one model (SCRUM-58). F1 has no workout
 * sessions yet, so the app creates it once per launch.
 *
 * [readOverride] gives the research build's override, or null; it is read only here. An invalid
 * value goes to [onInvalidOverride] and is ignored (see [ModelVariant.forSession]).
 */
class PoseModelChoice(readOverride: () -> String?, onInvalidOverride: (String) -> Unit) {
    val variant: ModelVariant = ModelVariant.forSession(readOverride(), onInvalidOverride)
}
