package io.github.danyelalgo.gymassistant.analysis

/**
 * What the analysis found in one frame.
 *
 * [missingPoints] lists, in the rules file's order, the required body points that are not seen;
 * every required body point when no person was detected. [measuredSide] is known while
 * [framingValid], and throughout a set once chosen. [primaryAngle], in degrees, is the
 * exercise's primary angle on the measured side from filtered coordinates; null while framing
 * is not valid. During a set, [phase] is the repetition's phase after this frame (DE-01),
 * [phasesEntered] the phases the frame went into, in order (one frame may cross several
 * thresholds, and [phase] is then the last), and [repetition] the repetition it closed, if any.
 * Outside a set, [phase] and [repetition] are null and [phasesEntered] is empty.
 */
data class FrameAnalysis(
    val personDetected: Boolean,
    val framingValid: Boolean,
    val missingPoints: List<BodyPoint>,
    val measuredSide: Side?,
    val primaryAngle: Double?,
    val phase: Phase? = null,
    val phasesEntered: List<Phase> = emptyList(),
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
 * The primary angle is measured on coordinates smoothed by one 1€ filter per coordinate
 * ([ExerciseConfig.filter]), in normalised image units; the filters start afresh each time
 * framing becomes valid.
 *
 * During a set, the primary angle of each frame drives the repetition state machine
 * ([RepetitionStateMachine], DE-01); frames without valid framing count towards its framing loss.
 *
 * Not thread-safe: call it from one thread at a time.
 */
class PoseAnalyzer(private val config: ExerciseConfig) {

    private var window: FramingWindow? = null
    private var measuredSide: Side? = null
    private var smoother: AngleSmoother? = null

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
        val angle = side?.let { (smoother ?: AngleSmoother(it).also { smoother = it }).angle(pose) }
        return withRepetitions(
            pose.timestampMs,
            FrameAnalysis(personDetected = true, framingValid = side != null, missingPoints = emptyList(), measuredSide = side, primaryAngle = angle),
        )
    }

    /**
     * [result] with the set's state machine advanced on it, during a set. A frame without a
     * timestamp (no person, and none given) leaves the machine as it is.
     */
    private fun withRepetitions(timestampMs: Long?, result: FrameAnalysis): FrameAnalysis {
        val machine = repetitions ?: return result
        val advance = timestampMs?.let { machine.advance(it, result.primaryAngle) }
        return result.copy(phase = machine.phase, phasesEntered = advance?.phasesEntered.orEmpty(), repetition = advance?.repetition)
    }

    /** Analyses [poses] in order, one result per frame. */
    fun analyzeAll(poses: List<Pose?>): List<FrameAnalysis> = poses.map(::analyze)

    private fun loseFraming() {
        window = null
        smoother = null
        if (repetitions == null) measuredSide = null
    }

    private fun missingOn(pose: Pose, side: Side): List<BodyPoint> =
        config.requiredPoints.filterNot { point -> isSeen(pose.landmarks[point.landmarkIndex(side)]) }

    /** Visible enough, and inside the image: the model also places landmarks it cannot see. */
    private fun isSeen(landmark: BodyLandmark): Boolean =
        landmark.visibility >= config.minVisibility && landmark.x in 0f..1f && landmark.y in 0f..1f

    /** The primary angle on [side], from its three landmarks with each coordinate filtered. */
    private inner class AngleSmoother(side: Side) {
        private val landmarks = config.exercise.primaryAngle.let { listOf(it.start, it.vertex, it.end) }
            .map { point -> SmoothedLandmark(point.landmarkIndex(side)) }

        fun angle(pose: Pose): Double {
            val (start, vertex, end) = landmarks.map { it.at(pose) }
            return jointAngle(start, vertex, end)
        }
    }

    /** One landmark with a 1€ filter on each normalised coordinate. */
    private inner class SmoothedLandmark(private val index: Int) {
        private val x = OneEuroFilter(config.filter)
        private val y = OneEuroFilter(config.filter)

        /** Its filtered position in [pose], in pixels. */
        fun at(pose: Pose): FramePoint {
            val landmark = pose.landmarks[index]
            return FramePoint(
                x = x.filter(landmark.x.toDouble(), pose.timestampMs) * pose.imageWidth,
                y = y.filter(landmark.y.toDouble(), pose.timestampMs) * pose.imageHeight,
            )
        }
    }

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
