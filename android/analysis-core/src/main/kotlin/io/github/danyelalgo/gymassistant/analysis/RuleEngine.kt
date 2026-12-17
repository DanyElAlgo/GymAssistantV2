package io.github.danyelalgo.gymassistant.analysis

/** A posture error confirmed on one frame, with its rule's priority, 1 the highest. */
data class ConfirmedError(val errorCode: ErrorCode, val priority: Int)

/**
 * A posture error confirmed during a repetition (GLOSSARY, detected error): [offsetMs] after the
 * frame that began the repetition, at the frame that confirmed it.
 */
data class DetectedError(val errorCode: ErrorCode, val offsetMs: Long)

/**
 * Applies one exercise's posture rules during a set (see [FrameRule] and [RepetitionRule] for
 * when each kind fires), and gathers each repetition's errors. The [RepetitionStateMachine]
 * drives it: it tells it when a repetition begins, closes or is discarded, and hands it every
 * frame with the phases the frame went through.
 */
internal class RuleEngine(private val rules: List<PostureRule>) {

    /** Per frame rule, in [rules]' order: when its condition began holding, and whether that run confirmed it. */
    private val runSinceMs = arrayOfNulls<Long>(rules.size)
    private val runConfirmed = BooleanArray(rules.size)

    /** Per repetition rule, in [rules]' order: its judgement of the stay in its phases under way. */
    private val judgements = arrayOfNulls<RepetitionJudgement>(rules.size)

    /** The repetition in progress: when it began, and its distinct errors with their offsets, in order. */
    private var repetitionStartMs: Long? = null
    private val detected = LinkedHashMap<ErrorCode, Long>()

    /** A frame without valid framing: no frame rule's condition can hold through it. */
    fun loseFraming() {
        runSinceMs.fill(null)
        runConfirmed.fill(false)
    }

    /** A repetition begins on the frame at [timestampMs]. */
    fun beginRepetition(timestampMs: Long) {
        repetitionStartMs = timestampMs
        detected.clear()
    }

    /** The repetition in progress will not count: what it did is forgotten, and it is not judged. */
    fun discardRepetition() {
        repetitionStartMs = null
        detected.clear()
        judgements.fill(null)
    }

    /**
     * Applies the rules to the frame at [timestampMs] with valid framing. [phases] are the phase
     * the frame started in followed by those it entered, in order; [repetitionGoesOn] is whether
     * a repetition is in progress after the frame or the frame closed one. Returns the errors the
     * frame confirmed, in [rules]' order.
     */
    fun frame(timestampMs: Long, body: BodyFrame, phases: List<Phase>, repetitionGoesOn: Boolean): List<ConfirmedError> {
        val phase = phases.last()
        val confirmed = mutableListOf<PostureRule>()
        for ((index, rule) in rules.withIndex()) {
            when (rule) {
                is FrameRule -> if (phase in rule.phases && rule.holds(body)) {
                    val since = runSinceMs[index] ?: timestampMs.also { runSinceMs[index] = it }
                    if (!runConfirmed[index] && timestampMs - since >= rule.persistenceMs) {
                        runConfirmed[index] = true
                        confirmed += rule
                    }
                } else {
                    runSinceMs[index] = null
                    runConfirmed[index] = false
                }
                is RepetitionRule -> if (phases.any { it in rule.phases }) {
                    val judgement = judgements[index] ?: rule.judgement().also { judgements[index] = it }
                    judgement.observe(body)
                    if (phase !in rule.phases) {
                        judgements[index] = null
                        if (repetitionGoesOn && judgement.broken) confirmed += rule
                    }
                }
            }
        }
        repetitionStartMs?.let { startMs ->
            for (rule in confirmed) detected.putIfAbsent(rule.errorCode, timestampMs - startMs)
        }
        return confirmed.map { ConfirmedError(it.errorCode, it.priority) }
    }

    /** The repetition in progress closes: its distinct errors, in the order they were first confirmed. */
    fun closeRepetition(): List<DetectedError> {
        val errors = detected.map { (code, offsetMs) -> DetectedError(code, offsetMs) }
        repetitionStartMs = null
        detected.clear()
        return errors
    }
}
