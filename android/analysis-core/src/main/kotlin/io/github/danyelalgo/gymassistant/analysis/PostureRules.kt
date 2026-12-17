package io.github.danyelalgo.gymassistant.analysis

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.sign

/**
 * The two kinds of posture rule (GLOSSARY), as the rules file declares them in `kind`. A frame
 * rule is checked on every frame of its phases and confirmed once its condition has held for its
 * persistence; a repetition rule is judged once per repetition, over what the repetition did.
 */
enum class RuleKind(val code: String) {
    FRAME("frame"),
    REPETITION("repetition");

    companion object {
        fun fromCode(code: String): RuleKind? = entries.firstOrNull { it.code == code }
    }
}

/**
 * A posture rule of one exercise (GLOSSARY), with its thresholds from the rules file (ADR-0006).
 * What it measures is fixed by its [errorCode]; how much is too much comes from the file.
 *
 * [priority] ranks its alerts, 1 the highest (Marco Teórico §3.3: 1 = alta, 2 = media). [phases]
 * are the repetition phases it applies to (DE-01). [points] are the body points it measures,
 * which framing must require, so that no rule lets a repetition pass for not seeing them.
 */
sealed class PostureRule {
    abstract val errorCode: ErrorCode
    abstract val kind: RuleKind
    abstract val priority: Int
    abstract val phases: Set<Phase>
    abstract val points: Set<BodyPoint>
}

/**
 * A rule checked on every frame whose phase, after the frame's transitions, is one of its
 * [phases]. It is confirmed on the frame at which its condition has held without a break for
 * [persistenceMs], timed on the frames' timestamps so it means the same at any frame rate
 * (ADR-0006). A frame outside its phases, or without valid framing, breaks the run; after
 * confirming, it confirms again only after a break.
 */
sealed class FrameRule : PostureRule() {
    abstract val persistenceMs: Long
    override val kind: RuleKind get() = RuleKind.FRAME

    /** Whether the rule's condition holds on [body]. */
    internal abstract fun holds(body: BodyFrame): Boolean
}

/**
 * A rule judged once per repetition over the frames of the repetition in its [phases]: from the
 * frame that enters them to the one that leaves them, both included. It is judged on the frame
 * that leaves them, if that frame closes the repetition or leaves it in progress; a repetition
 * discarded before that is not judged.
 */
sealed class RepetitionRule : PostureRule() {
    override val kind: RuleKind get() = RuleKind.REPETITION

    /** A judgement of one repetition, fed its frames in order. */
    internal abstract fun judgement(): RepetitionJudgement
}

/** One repetition rule's judgement of one repetition. */
internal interface RepetitionJudgement {
    fun observe(body: BodyFrame)

    /** Whether what was observed breaks the rule. */
    val broken: Boolean
}

/**
 * `LPD_BEHIND_NECK`, the bar behind the neck (Marco Teórico §2.5): the wrist passes behind the
 * vertical line through the ear. Behind is away from the face, the side of the ear opposite the
 * nose. The wrist's distance behind that line is measured as a fraction of the trunk's length,
 * hip to shoulder, so it does not depend on how far the user is from the camera; the rule holds
 * when it is more than [wristBehindEar]. A frame where the nose is level with the ear cannot
 * tell behind from in front, and the rule does not hold.
 */
data class BarBehindNeckRule(
    override val priority: Int,
    override val phases: Set<Phase>,
    override val persistenceMs: Long,
    val wristBehindEar: Double,
) : FrameRule() {
    override val errorCode: ErrorCode get() = ErrorCode.LPD_BEHIND_NECK
    override val points: Set<BodyPoint> get() = POINTS

    override fun holds(body: BodyFrame): Boolean = wristBehindEarOf(body)?.let { it > wristBehindEar } ?: false

    internal companion object {
        private val POINTS = setOf(BodyPoint.WRIST, BodyPoint.EAR, BodyPoint.NOSE, BodyPoint.HIP, BodyPoint.SHOULDER)

        /**
         * How far the wrist is behind the line of the ear on [body], in trunk lengths (negative:
         * in front of it); null when the nose is level with the ear or the trunk has no length.
         */
        fun wristBehindEarOf(body: BodyFrame): Double? {
            val ear = body[BodyPoint.EAR]
            val forward = sign(body[BodyPoint.NOSE].x - ear.x)
            val trunk = body.distance(BodyPoint.HIP, BodyPoint.SHOULDER)
            if (forward == 0.0 || trunk == 0.0) return null
            return (ear.x - body[BodyPoint.WRIST].x) * forward / trunk
        }
    }

}

/**
 * `LPD_TORSO_SWING`, leaning the trunk or swinging it (Marco Teórico §2.5): the trunk's lean is
 * the angle of the hip→shoulder line from the vertical, in degrees. The rule is broken when, over
 * the repetition, the lean goes past [maxLean] either way, or changes by more than
 * [maxLeanChange] between its extremes.
 */
data class TorsoSwingRule(
    override val priority: Int,
    override val phases: Set<Phase>,
    val maxLean: Double,
    val maxLeanChange: Double,
) : RepetitionRule() {
    override val errorCode: ErrorCode get() = ErrorCode.LPD_TORSO_SWING
    override val points: Set<BodyPoint> get() = POINTS

    override fun judgement(): RepetitionJudgement = object : RepetitionJudgement {
        private var least = Double.POSITIVE_INFINITY
        private var most = Double.NEGATIVE_INFINITY

        override fun observe(body: BodyFrame) {
            val lean = leanOf(body)
            least = minOf(least, lean)
            most = maxOf(most, lean)
        }

        override val broken: Boolean
            get() = most >= least && (maxOf(abs(least), abs(most)) > maxLean || most - least > maxLeanChange)
    }

    internal companion object {
        private val POINTS = setOf(BodyPoint.HIP, BodyPoint.SHOULDER)

        /** The trunk's lean on [body], hip to shoulder, in degrees from the vertical; signed as [BodyFrame.leanFromVertical]. */
        fun leanOf(body: BodyFrame): Double = body.leanFromVertical(BodyPoint.HIP, BodyPoint.SHOULDER)
    }
}

/** The measured side's body points in one frame, smoothed, in pixels of the analysed frame. */
internal class BodyFrame(private val points: Map<BodyPoint, FramePoint>) {
    operator fun get(point: BodyPoint): FramePoint = points.getValue(point)

    fun distance(from: BodyPoint, to: BodyPoint): Double = hypot(this[to].x - this[from].x, this[to].y - this[from].y)

    /**
     * The angle of the line from [from] to [to] away from straight up in the image, in degrees:
     * positive when [to] is to the right of [from], negative when to its left (Marco Teórico §1.4,
     * with a sign so a lean one way and the other differ).
     */
    fun leanFromVertical(from: BodyPoint, to: BodyPoint): Double =
        Math.toDegrees(atan2(this[to].x - this[from].x, this[from].y - this[to].y))
}
