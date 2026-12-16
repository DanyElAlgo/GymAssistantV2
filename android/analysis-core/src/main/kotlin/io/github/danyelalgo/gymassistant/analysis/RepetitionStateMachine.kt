package io.github.danyelalgo.gymassistant.analysis

/** A phase of the repetition state machine (DE-01). [code] is its name on the channel. */
enum class Phase {
    IDLE,
    START,
    OUTWARD,
    TURNAROUND,
    RETURN;

    val code: String get() = name
}

/** A posture error (Diseño §12.1, `error_code`). [code] is its name on the channel. */
enum class ErrorCode {
    LP_KNEE_LOCKOUT,
    LP_KNEE_VALGUS,
    LP_FOOT_ROTATION,
    LPD_BEHIND_NECK,
    LPD_TORSO_SWING,
    LE_END_RANGE_MOMENTUM,
    LE_HIP_LIFT;

    val code: String get() = name
}

/**
 * A repetition closed during a set, numbered from 1. It spans from the frame its primary angle
 * left the start band past the hysteresis to the frame it entered the band again: [durationMs]
 * between those frames' timestamps, and [minAngle] and [maxAngle] over the frames in between,
 * both included. [errors] are the distinct posture errors confirmed during it.
 */
data class Repetition(
    val number: Int,
    val durationMs: Long,
    val errors: List<ErrorCode>,
    val minAngle: Double,
    val maxAngle: Double,
) {
    /** A repetition without errors is correct. */
    val isCorrect: Boolean get() = errors.isEmpty()
}

/** What one frame did to the state machine: the phases it entered, in order, and the repetition it closed. */
internal data class Advance(val phasesEntered: List<Phase>, val repetition: Repetition?)

/** The repetitions a set counted: all of them, and those without errors. */
data class SetTotals(val totalRepetitions: Int, val correctRepetitions: Int)

/**
 * The repetition state machine (DE-01), one per set, the same for every exercise: its thresholds
 * and the direction of the movement come from the [ExerciseConfig].
 *
 * - `IDLE`→`START` when framing is valid and the primary angle is in the start band.
 * - `START`→`OUTWARD` when the angle leaves the band, towards the limit, by more than the
 *   hysteresis; the repetition begins.
 * - `OUTWARD`→`TURNAROUND` when the angle reaches the limit.
 * - `OUTWARD`→`START` when it enters the band again without reaching the limit: a partial
 *   repetition, not counted.
 * - `TURNAROUND`→`RETURN` when it backs off by more than the hysteresis from the extreme reached.
 * - `RETURN`→`START` when it enters the band: the repetition closes and counts.
 * - Framing lost for longer than [ExerciseConfig.maxLostFramingMs] discards the repetition in
 *   progress and sends the machine to `IDLE`; a shorter loss keeps the phase.
 *
 * One frame may go through several transitions, as when a slow frame rate jumps from the band
 * past the limit; the frame reports every phase it entered, in order.
 */
internal class RepetitionStateMachine(private val config: ExerciseConfig) {

    var phase = Phase.IDLE
        private set

    private var total = 0
    private var correct = 0
    private var lostSinceMs: Long? = null
    private var current: RepetitionInProgress? = null

    /** The furthest [away] the angle got in `TURNAROUND`. */
    private var extreme = 0.0

    val totals: SetTotals get() = SetTotals(total, correct)

    /**
     * Advances on the frame at [timestampMs] whose primary angle is [angle], null while framing
     * is not valid. The loss is timed from the first frame without valid framing.
     */
    fun advance(timestampMs: Long, angle: Double?): Advance {
        val entered = mutableListOf<Phase>()
        if (angle == null) {
            val since = lostSinceMs ?: timestampMs.also { lostSinceMs = it }
            if (timestampMs - since > config.maxLostFramingMs) pause(entered)
            return Advance(entered, repetition = null)
        }
        lostSinceMs?.let { since ->
            lostSinceMs = null
            if (timestampMs - since > config.maxLostFramingMs) pause(entered)
        }
        current?.include(angle)
        var closed: Repetition? = null
        while (true) {
            val (next, repetition) = transition(timestampMs, angle) ?: break
            phase = next
            entered += next
            closed = repetition ?: closed
        }
        return Advance(entered, closed)
    }

    /** The next phase from the current one on [angle], and the repetition it closes; null to stay. */
    private fun transition(timestampMs: Long, angle: Double): Pair<Phase, Repetition?>? = when (phase) {
        Phase.IDLE -> if (angle in config.startBand) Phase.START to null else null
        Phase.START -> if (away(angle) > away(nearEdge) + config.hysteresis) {
            current = RepetitionInProgress(timestampMs, angle)
            Phase.OUTWARD to null
        } else {
            null
        }
        Phase.OUTWARD -> when {
            away(angle) >= away(config.limit) -> {
                extreme = away(angle)
                Phase.TURNAROUND to null
            }
            angle in config.startBand -> {
                current = null
                Phase.START to null
            }
            else -> null
        }
        Phase.TURNAROUND -> {
            extreme = maxOf(extreme, away(angle))
            if (away(angle) < extreme - config.hysteresis) Phase.RETURN to null else null
        }
        Phase.RETURN -> if (angle in config.startBand) Phase.START to close(timestampMs) else null
    }

    private fun close(timestampMs: Long): Repetition {
        val repetition = checkNotNull(current) { "A repetition returned without beginning" }
        current = null
        total++
        correct++
        return Repetition(
            number = total,
            durationMs = timestampMs - repetition.startMs,
            errors = emptyList(),
            minAngle = repetition.minAngle,
            maxAngle = repetition.maxAngle,
        )
    }

    /** A long framing loss: the repetition in progress is discarded, and the machine enters `IDLE`. */
    private fun pause(entered: MutableList<Phase>) {
        if (phase != Phase.IDLE) entered += Phase.IDLE
        phase = Phase.IDLE
        current = null
    }

    /** The edge of the start band that faces the limit. */
    private val nearEdge = when (config.direction) {
        MovementDirection.INCREASING -> config.startBand.max
        MovementDirection.DECREASING -> config.startBand.min
    }

    /** [angle] measured so that it grows as the movement goes from the start towards the limit. */
    private fun away(angle: Double): Double = when (config.direction) {
        MovementDirection.INCREASING -> angle
        MovementDirection.DECREASING -> -angle
    }

    private class RepetitionInProgress(val startMs: Long, angle: Double) {
        var minAngle = angle
            private set
        var maxAngle = angle
            private set

        fun include(angle: Double) {
            minAngle = minOf(minAngle, angle)
            maxAngle = maxOf(maxAngle, angle)
        }
    }
}
