package io.github.danyelalgo.gymassistant.analysis

/**
 * What the analysis found in one frame.
 *
 * [missingPoints] lists, in the rules file's order, the required body points that are not seen;
 * every required body point when no person was detected. [measuredSide] is known while
 * [framingValid], and throughout a set once chosen. [primaryAngle], in degrees, is the
 * exercise's primary angle on the measured side from filtered coordinates; null while framing
 * is not valid. [inStartPosition] says whether the user holds the start position: framing is
 * valid and the primary angle is in the exercise's start band; it is reported before a set as
 * well as during one, so the app can wait for the start position to start the set (HU-34). During
 * a set, [phase] is the repetition's phase after this frame (DE-01),
 * [phasesEntered] the phases the frame went into, in order (one frame may cross several
 * thresholds, and [phase] is then the last), [confirmedErrors] the posture errors it confirmed,
 * in the rules file's order, and [repetition] the repetition it closed, if any. Outside a set,
 * [phase] and [repetition] are null and [phasesEntered] and [confirmedErrors] are empty.
 */
data class FrameAnalysis(
    val personDetected: Boolean,
    val framingValid: Boolean,
    val missingPoints: List<BodyPoint>,
    val measuredSide: Side?,
    val primaryAngle: Double?,
    val inStartPosition: Boolean = false,
    val phase: Phase? = null,
    val phasesEntered: List<Phase> = emptyList(),
    val confirmedErrors: List<ConfirmedError> = emptyList(),
    val repetition: Repetition? = null,
)

/**
 * The analysis core's entry point: takes one exercise's configuration and its poses in
 * capture order, and analyses each frame.
 *
 * Framing (HU-10, ADR-0012): a required body point is seen on a side when its landmark there is
 * visible enough and inside the image. Framing becomes valid once one side has seen every
 * required body point for [ExerciseConfig.minValidFramingMs] without interruption; at that moment,
 * among the sides that did, the one with the higher mean visibility of its required landmarks
 * over that window becomes the measured side (the left one on a tie). From then on only the
 * measured side counts; a frame in which it misses a body point, or without a person, ends the
 * framing and the side, and the next window starts from scratch.
 *
 * During a set, from [startSet] to [stopSet], the measured side stays fixed (ADR-0012): losing
 * framing keeps it, and framing is valid again in the first frame where that side sees every
 * required body point. A set started before framing is valid fixes the side its window chooses.
 *
 * The primary angle and the posture rules are measured in pixels on the measured side's required
 * body points ([BodySmoother]); the filters start afresh each time framing becomes valid.
 *
 * During a set, the primary angle of each frame drives the repetition state machine
 * ([RepetitionStateMachine], DE-01), which also applies the exercise's posture rules; frames
 * without valid framing count towards its framing loss.
 *
 * Not thread-safe: call it from one thread at a time.
 */
class PoseAnalyzer(private val config: ExerciseConfig) {

    private var window: FramingWindow? = null
    private var measuredSide: Side? = null
    private var smoother: BodySmoother? = null

    /** The running set's state machine, between [startSet] and [stopSet]. */
    private var repetitions: RepetitionStateMachine? = null

    /** Fixes the measured side until [stopSet], and starts counting repetitions from `IDLE`. */
    fun startSet() {
        repetitions = RepetitionStateMachine(config)
    }

    /**
     * Ends the set and returns its counts; the repetition in progress, if any, is discarded. The
     * measured side is free again the next time framing is lost.
     */
    fun stopSet(): SetTotals {
        val totals = repetitions?.totals ?: SetTotals(totalRepetitions = 0, correctRepetitions = 0)
        repetitions = null
        return totals
    }

    /**
     * Analyses the next frame; [pose] is null when no person was detected in it. [timestampMs] is
     * the frame's capture time, the pose's own by default: give it for a frame without a person,
     * so a framing loss during a set is timed on it too.
     */
    fun analyze(pose: Pose?, timestampMs: Long? = pose?.timestampMs): FrameAnalysis {
        if (pose == null) {
            loseFraming()
            return withRepetitions(
                timestampMs,
                FrameAnalysis(
                    personDetected = false,
                    framingValid = false,
                    missingPoints = config.requiredPoints,
                    measuredSide = measuredSide,
                    primaryAngle = null,
                ),
            )
        }
        val candidates = measuredSide?.let(::listOf) ?: Side.entries
        val missingBySide = candidates.associateWith { side -> missingOn(pose, side) }
        val completeSides = missingBySide.filterValues { it.isEmpty() }.keys
        if (completeSides.isEmpty()) {
            loseFraming()
            val missing = missingBySide.values.minBy { it.size }
            return withRepetitions(
                pose.timestampMs,
                FrameAnalysis(personDetected = true, framingValid = false, missingPoints = missing, measuredSide = measuredSide, primaryAngle = null),
            )
        }

        if (measuredSide == null) {
            // A window only goes on while some side has seen everything in every one of its frames.
            val window = window?.takeIf { it.keepOnly(completeSides) }
                ?: FramingWindow(startMs = pose.timestampMs, sides = completeSides).also { window = it }
            window.add(pose)
            if (pose.timestampMs - window.startMs >= config.minValidFramingMs) {
                measuredSide = window.clearestSide()
                this.window = null
            }
        }
        val side = measuredSide
        val body = side?.let { (smoother ?: BodySmoother(config, it).also { smoother = it }).body(pose) }
        val angle = body?.let { config.exercise.primaryAngle.let { (start, vertex, end) -> jointAngle(it[start], it[vertex], it[end]) } }
        return withRepetitions(
            pose.timestampMs,
            FrameAnalysis(
                personDetected = true,
                framingValid = side != null,
                missingPoints = emptyList(),
                measuredSide = side,
                primaryAngle = angle,
                inStartPosition = angle != null && angle in config.startBand,
            ),
            body,
        )
    }

    /**
     * [result] with the set's state machine advanced on it and on [body], during a set. A frame
     * without a timestamp (no person, and none given) leaves the machine as it is.
     */
    private fun withRepetitions(timestampMs: Long?, result: FrameAnalysis, body: BodyFrame? = null): FrameAnalysis {
        val machine = repetitions ?: return result
        val advance = timestampMs?.let { machine.advance(it, result.primaryAngle, body) }
        return result.copy(
            phase = machine.phase,
            phasesEntered = advance?.phasesEntered.orEmpty(),
            confirmedErrors = advance?.confirmedErrors.orEmpty(),
            repetition = advance?.repetition,
        )
    }

    /** Analyses [poses] in order, one result per frame. */
    fun analyzeAll(poses: List<Pose?>): List<FrameAnalysis> = poses.map(::analyze)

    private fun loseFraming() {
        window = null
        smoother = null
        if (repetitions == null) measuredSide = null
    }

    private fun missingOn(pose: Pose, side: Side): List<BodyPoint> = pose.missingPoints(config.requiredPoints, side, config.minVisibility)

    /**
     * A framing window in progress: the sides that have seen every required body point in all its
     * frames so far, and their visibility sums.
     */
    private inner class FramingWindow(val startMs: Long, sides: Set<Side>) {
        private val sides = sides.toMutableSet()
        private val visibilitySums = DoubleArray(Side.entries.size)

        /** Drops the sides not in [complete]; false when none is left, which ends the window. */
        fun keepOnly(complete: Set<Side>): Boolean {
            sides.retainAll(complete)
            return sides.isNotEmpty()
        }

        fun add(pose: Pose) {
            for (side in sides) {
                visibilitySums[side.ordinal] += config.requiredPoints.sumOf { point ->
                    pose.landmarks[point.landmarkIndex(side)].visibility.toDouble()
                }
            }
        }

        // Every remaining side has the same number of frames and body points, so the higher sum is the higher mean.
        fun clearestSide(): Side = Side.entries.filter { it in sides }.maxBy { visibilitySums[it.ordinal] }
    }
}

/**
 * Those of [points] that [Pose] does not see on [side]. A landmark is seen when it is visible
 * enough, at least [minVisibility], and inside the image: the model also places landmarks it
 * cannot see.
 */
internal fun Pose.missingPoints(points: List<BodyPoint>, side: Side, minVisibility: Float): List<BodyPoint> =
    points.filterNot { point ->
        val landmark = landmarks[point.landmarkIndex(side)]
        landmark.visibility >= minVisibility && landmark.x in 0f..1f && landmark.y in 0f..1f
    }

/**
 * The required body points of [config] on [side], frame after frame: each normalised coordinate
 * goes through its own 1€ filter ([ExerciseConfig.filter]), then becomes pixels of the frame.
 * The analysis measures the primary angle and the posture rules on them.
 */
internal class BodySmoother(config: ExerciseConfig, side: Side) {
    private val landmarks = config.requiredPoints.associateWith { point -> SmoothedLandmark(point.landmarkIndex(side), config.filter) }

    fun body(pose: Pose): BodyFrame = BodyFrame(landmarks.mapValues { (_, landmark) -> landmark.at(pose) })

    /** One landmark with a 1€ filter on each normalised coordinate. */
    private class SmoothedLandmark(private val index: Int, filter: OneEuroParameters) {
        private val x = OneEuroFilter(filter)
        private val y = OneEuroFilter(filter)

        /** Its filtered position in [pose], in pixels. */
        fun at(pose: Pose): FramePoint {
            val landmark = pose.landmarks[index]
            return FramePoint(
                x = x.filter(landmark.x.toDouble(), pose.timestampMs) * pose.imageWidth,
                y = y.filter(landmark.y.toDouble(), pose.timestampMs) * pose.imageHeight,
            )
        }
    }
}
