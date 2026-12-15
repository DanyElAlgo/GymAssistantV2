package io.github.danyelalgo.gymassistant.analysis

/** The MediaPipe Pose Landmarker models the app ships; Heavy is not included (SCRUM-45). */
enum class ModelVariant {
    LITE,
    FULL;

    companion object {
        /**
         * The variant the app analyses with, chosen by measuring on the reference phone (RNF-02)
         * rather than from the frame rate while the app runs, so that every set of a workout
         * session, and a participant's pretest and posttest (ADR-0007), are measured with one
         * model. Lite, because Full fell below a set frame rate of 15 on the reference phone (ADR-0015).
         */
        val FIXED = LITE

        /**
         * The variant a workout session uses: [FIXED], unless [override] names another, as the
         * research build's `debug.gymassistant.model` property may (`full` or `lite`, in any
         * case). A blank override counts as none; any other value is passed to [onInvalid] and
         * ignored.
         */
        fun forSession(override: String?, onInvalid: (String) -> Unit): ModelVariant {
            if (override.isNullOrBlank()) return FIXED
            return entries.firstOrNull { it.name.equals(override.trim(), ignoreCase = true) }
                ?: FIXED.also { onInvalid(override) }
        }
    }
}
