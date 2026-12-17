package io.github.danyelalgo.gymassistant.analysis.tools

import io.github.danyelalgo.gymassistant.analysis.ErrorCode
import io.github.danyelalgo.gymassistant.analysis.LandmarkRecording
import io.github.danyelalgo.gymassistant.analysis.Phase

/**
 * One repetition a set counted, read back from its landmark recording: numbered from 1, it began
 * [startMs] after the recording's first frame and lasted [durationMs], from the frame that began
 * it to the frame that closed it, as the core measures a repetition. [errors] are its distinct
 * posture errors, in the order they were first confirmed.
 */
data class RecordedRepetition(val number: Int, val startMs: Long, val durationMs: Long, val errors: List<ErrorCode>) {
    val isCorrect: Boolean get() = errors.isEmpty()
}

/**
 * The repetitions of a set and their errors, as the app decided them, read back from the `phase`
 * and `confirmed_errors` of its landmark recording (SCRUM-70). The app saves the same repetitions
 * and errors in its local database (`repetition`, `detected_error`); the recording is the way to
 * see them on the desktop.
 *
 * [partialRanges] counts movements that left the start band and came back without reaching the
 * limit, [discarded] the repetitions a long framing loss cut short, and [tooShort] those back in
 * the start band sooner than the rules' minimum repetition duration (SCRUM-77); none of them counts.
 * [uncountedErrors] are the errors confirmed outside a counted repetition, in order: between
 * repetitions, or in a partial range, a discarded repetition or one too short. The app alerted them, but no
 * repetition carries them.
 */
data class SetRepetitions(
    val repetitions: List<RecordedRepetition>,
    val partialRanges: Int,
    val discarded: Int,
    val tooShort: Int,
    val uncountedErrors: List<ErrorCode>,
) {
    /** The repetitions without errors. */
    val correct: Int get() = repetitions.count { it.isCorrect }

    /** For each error, how many repetitions carry it; most repetitions first, then in [ErrorCode]'s order. */
    val repetitionsWith: Map<ErrorCode, Int>
        get() = repetitions.flatMap { it.errors }.groupingBy { it }.eachCount()
            .entries.sortedWith(compareByDescending<Map.Entry<ErrorCode, Int>> { it.value }.thenBy { it.key })
            .associate { it.key to it.value }

    companion object {
        /**
         * Reads the repetitions of [recording], which must be analysed: the app's recordings from
         * SCRUM-70 on, or a video recording after the analysis step. [minRepetitionMs] is the
         * `min_repetition_ms` of the rules version it was analysed with: the recorded phases of a
         * repetition too short to count are those of one that counts.
         *
         * The core's rules, replayed on each frame's phase (the last one the frame entered):
         * - a repetition begins on the frame that leaves `START` (or `IDLE`) for a moving phase;
         * - it closes on the frame that enters `START` from `TURNAROUND` or `RETURN`, and counts if
         *   it lasted at least [minRepetitionMs];
         * - it is a partial range when it enters `START` from `OUTWARD`, and discarded when it
         *   enters `IDLE`;
         * - an error confirmed on a frame belongs to the repetition in progress during that frame,
         *   the frame that begins it and the frame that closes it included, but not the frame that
         *   ends a partial range or discards it. The errors of one too short count in none.
         *
         * One frame could in principle go from `OUTWARD` past the limit and back into the band;
         * its last phase alone cannot tell that from a partial range, so it reads as one.
         */
        fun of(recording: LandmarkRecording, minRepetitionMs: Long): SetRepetitions {
            require(recording.frames.any { it.phase != null }) {
                "The recording has no phases: it was made before SCRUM-70, or not analysed"
            }
            val firstMs = recording.frames.first().timestampMs
            val repetitions = mutableListOf<RecordedRepetition>()
            val uncounted = mutableListOf<ErrorCode>()
            var partialRanges = 0
            var discarded = 0
            var tooShort = 0
            var current: InProgress? = null
            var previous: Phase? = null

            for (frame in recording.frames) {
                val phase = frame.phase
                if (current == null && phase in MOVING && previous in RESTING) current = InProgress(frame.timestampMs)
                val repetition = current
                when {
                    repetition == null -> uncounted += frame.confirmedErrors
                    phase == Phase.START && previous in REACHED_LIMIT -> {
                        repetition.errors += frame.confirmedErrors
                        val durationMs = frame.timestampMs - repetition.startMs
                        if (durationMs < minRepetitionMs) {
                            tooShort++
                            uncounted += repetition.errors
                        } else {
                            repetitions += RecordedRepetition(
                                number = repetitions.size + 1,
                                startMs = repetition.startMs - firstMs,
                                durationMs = durationMs,
                                errors = repetition.errors.distinct(),
                            )
                        }
                        current = null
                    }
                    phase == Phase.START || phase == Phase.IDLE -> {
                        if (phase == Phase.START) partialRanges++ else discarded++
                        uncounted += repetition.errors + frame.confirmedErrors
                        current = null
                    }
                    else -> repetition.errors += frame.confirmedErrors
                }
                previous = phase
            }
            return SetRepetitions(repetitions, partialRanges, discarded, tooShort, uncounted)
        }

        private val MOVING = setOf(Phase.OUTWARD, Phase.TURNAROUND, Phase.RETURN)
        private val RESTING = setOf(Phase.START, Phase.IDLE)
        private val REACHED_LIMIT = setOf(Phase.TURNAROUND, Phase.RETURN)
    }

    /** A repetition under way: when it began, and every error confirmed during it so far. */
    private class InProgress(val startMs: Long) {
        val errors = mutableListOf<ErrorCode>()
    }
}
