package io.github.danyelalgo.gymassistant.analysis

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource

/**
 * The repetition state machine (DE-01) through the core's entry point, over synthetic poses
 * (RNF-18). The lat pulldown's thresholds are those of [config]: the start band is 125–180°, the
 * elbow leaves it below 115°, reaches the turnaround at 110° and backs off from it by 10°.
 */
class RepetitionCountTest {

    @Test
    fun `a full pull and return counts one repetition, closed as the elbow re-enters the start band`() {
        val set = SyntheticSet().start(at = 171.0, holdMs = 500)

        set.moveTo(112.0) // leaves the band past the hysteresis at 112°, at 1 050 ms
        set.moveTo(61.0) // past the limit at 107°, at 1 100 ms; the deepest is 61°
        set.moveTo(171.0) // backs off past 71° at 76°, at 1 750 ms; back in the band at 126°, at 2 250 ms

        assertEquals(listOf(Phase.START, Phase.OUTWARD, Phase.TURNAROUND, Phase.RETURN, Phase.START), set.phases)
        assertRepetitions(listOf(Repetition(number = 1, durationMs = 1_200, errors = emptyList(), minAngle = 61.0, maxAngle = 126.0)), set.repetitions)
        assertEquals(true, set.repetitions.single().isCorrect)
        assertEquals(SetTotals(totalRepetitions = 1, correctRepetitions = 1), set.stop())
    }

    @Test
    fun `outside a set there is no phase, and a set starts in IDLE until framing is valid`() {
        assertNull(PoseAnalyzer(config(Exercise.LAT_PULLDOWN)).analyze(poseWithAngle(0, Exercise.LAT_PULLDOWN, 171.0)).phase)
        val analyzer = PoseAnalyzer(config(Exercise.LAT_PULLDOWN))

        analyzer.startSet()
        // Framing becomes valid once the body points have been seen for 2 s, from the first frame.
        val results = analyzer.analyzeAll(everyTenthOfASecond(100L..2_500L) { t -> poseWithAngle(t, Exercise.LAT_PULLDOWN, 171.0) })

        assertEquals(List(20) { Phase.IDLE } + List(5) { Phase.START }, results.map { it.phase })
    }

    @Test
    fun `with valid framing the set waits in IDLE until the elbow is in the start band`() {
        val set = SyntheticSet().start(at = 91.0, holdMs = 500)
        assertEquals(listOf(Phase.IDLE), set.phases)

        set.moveTo(121.0)
        assertEquals(listOf(Phase.IDLE), set.phases)
        set.moveTo(171.0)

        assertEquals(listOf(Phase.IDLE, Phase.START), set.phases)
        assertTrue(set.repetitions.isEmpty())
    }

    @Test
    fun `dipping below the start band by less than the hysteresis stays in START`() {
        val set = SyntheticSet().start(at = 171.0)

        set.moveTo(116.0)
        set.moveTo(171.0)

        assertEquals(listOf(Phase.START), set.phases)
    }

    @Test
    fun `a pull that returns to the start band without reaching the limit is a partial repetition, not counted`() {
        val set = SyntheticSet().start(at = 171.0)

        set.moveTo(112.0)
        set.moveTo(171.0)

        assertEquals(listOf(Phase.START, Phase.OUTWARD, Phase.START), set.phases)
        assertTrue(set.repetitions.isEmpty())
        assertEquals(SetTotals(totalRepetitions = 0, correctRepetitions = 0), set.stop())
    }

    @Test
    fun `a repetition back in the start band sooner than the minimum duration is not counted, nor judged`() {
        val swing = TorsoSwingRule(priority = 2, phases = setOf(Phase.OUTWARD, Phase.TURNAROUND, Phase.RETURN), maxLean = 30.0, maxLeanChange = 5.5)
        val set = SyntheticSet(rules = listOf(swing), minRepetitionMs = 400).start(at = 171.0, holdMs = 100)

        // Standing up from the seat: the elbow dips just past the limit and is back within 350 ms, leaning forward.
        set.lean = 20.0
        set.frame(112.0) // leaves the band: the repetition would begin here
        set.frame(109.0)
        set.frame(109.0)
        set.frame(112.0)
        set.frame(116.0)
        set.frame(120.0)
        set.frame(124.0)
        set.frame(130.0) // back in the band 350 ms later

        assertEquals(listOf(Phase.START, Phase.OUTWARD, Phase.TURNAROUND, Phase.RETURN, Phase.START), set.phases)
        assertTrue(set.repetitions.isEmpty())
        assertTrue(set.frames.all { it.confirmedErrors.isEmpty() })
        assertEquals(SetTotals(totalRepetitions = 0, correctRepetitions = 0), set.stop())
    }

    @Test
    fun `a repetition exactly as long as the minimum duration counts`() {
        val set = SyntheticSet(minRepetitionMs = 400).start(at = 171.0, holdMs = 100)

        set.frame(112.0) // the repetition begins
        set.frame(105.0)
        repeat(5) { set.frame(100.0) }
        set.frame(118.0)
        set.frame(130.0) // back in the band 400 ms later

        assertRepetitions(listOf(Repetition(number = 1, durationMs = 400, errors = emptyList(), minAngle = 100.0, maxAngle = 130.0)), set.repetitions)
    }

    @Test
    fun `the return is measured from the deepest elbow angle reached, not from the limit`() {
        val set = SyntheticSet().start(at = 171.0)
        set.moveTo(61.0)

        set.moveTo(70.0) // 9° back from the deepest
        assertEquals(Phase.TURNAROUND, set.frames.last().phase)
        set.frame(72.0) // 11° back, still far below the limit

        assertEquals(Phase.RETURN, set.frames.last().phase)
    }

    @Test
    fun `going deeper again on the way back keeps the turnaround until the elbow backs off from the new extreme`() {
        val set = SyntheticSet().start(at = 171.0)
        set.moveTo(81.0)

        set.moveTo(88.0)
        set.moveTo(61.0)
        set.moveTo(70.0)

        assertEquals(Phase.TURNAROUND, set.frames.last().phase)
    }

    @Test
    fun `a slow frame rate that jumps from the start band past the limit still counts the repetition, and reports each phase it went through`() {
        val set = SyntheticSet().start(at = 171.0, holdMs = 100)

        set.frame(101.0)
        assertEquals(Phase.TURNAROUND, set.frames.last().phase)
        assertEquals(listOf(Phase.OUTWARD, Phase.TURNAROUND), set.frames.last().phasesEntered)
        set.frame(171.0)
        assertEquals(listOf(Phase.RETURN, Phase.START), set.frames.last().phasesEntered)

        assertRepetitions(listOf(Repetition(number = 1, durationMs = 50, errors = emptyList(), minAngle = 101.0, maxAngle = 171.0)), set.repetitions)
    }

    @Test
    fun `repetitions are numbered in order and the set's totals count them all`() {
        val set = SyntheticSet().start(at = 171.0)

        repeat(3) {
            set.moveTo(61.0)
            set.moveTo(171.0)
        }

        assertEquals(listOf(1, 2, 3), set.repetitions.map { it.number })
        assertEquals(SetTotals(totalRepetitions = 3, correctRepetitions = 3), set.stop())
    }

    @ParameterizedTest
    @EnumSource(Phase::class)
    fun `stopping the set in any phase discards the repetition in progress`(phase: Phase) {
        val set = SyntheticSet().start(at = 171.0)
        set.moveTo(61.0)
        set.moveTo(171.0)

        when (phase) {
            Phase.IDLE -> set.moveTo(91.0).also { set.lose(1_500) }
            Phase.START -> Unit
            Phase.OUTWARD -> set.moveTo(112.0)
            Phase.TURNAROUND -> set.moveTo(61.0)
            Phase.RETURN -> set.moveTo(61.0).also { set.moveTo(91.0) }
        }
        assertEquals(phase, set.frames.last().phase)

        assertEquals(SetTotals(totalRepetitions = 1, correctRepetitions = 1), set.stop())
    }

    @Test
    fun `a framing loss shorter than the limit keeps the repetition in progress`() {
        val set = SyntheticSet().start(at = 171.0)
        set.moveTo(61.0)

        set.lose(900)
        assertEquals(listOf(Phase.TURNAROUND), set.frames.takeLast(18).map { it.phase }.distinct())
        set.moveTo(171.0)

        assertEquals(listOf(1), set.repetitions.map { it.number })
        assertEquals(listOf(Phase.START, Phase.OUTWARD, Phase.TURNAROUND, Phase.RETURN, Phase.START), set.phases)
    }

    @Test
    fun `a longer framing loss discards the repetition in progress and pauses in IDLE, and counting resumes once framing is back`() {
        val set = SyntheticSet().start(at = 171.0)
        set.moveTo(61.0)
        set.moveTo(171.0)
        set.moveTo(61.0)

        set.lose(1_500)
        assertEquals(Phase.IDLE, set.frames.last().phase)
        set.moveTo(171.0) // back mid-movement: the pull it was in is not counted
        set.moveTo(61.0)
        set.moveTo(171.0)

        assertEquals(listOf(1, 2), set.repetitions.map { it.number })
        assertEquals(SetTotals(totalRepetitions = 2, correctRepetitions = 2), set.stop())
    }

    @ParameterizedTest
    @EnumSource(Phase::class, names = ["START", "OUTWARD", "TURNAROUND", "RETURN"])
    fun `a framing loss longer than the limit enters IDLE from any phase, and the repetition it interrupted is not counted`(phase: Phase) {
        val set = SyntheticSet().start(at = 171.0, holdMs = 100)
        when (phase) {
            Phase.IDLE, Phase.START -> Unit
            Phase.OUTWARD -> set.moveTo(112.0)
            Phase.TURNAROUND -> set.moveTo(61.0)
            Phase.RETURN -> set.moveTo(61.0).also { set.moveTo(91.0) }
        }
        assertEquals(phase, set.frames.last().phase)

        set.lose(1_500)
        set.moveTo(171.0)

        assertEquals(listOf(Phase.IDLE), set.frames.flatMap { it.phasesEntered }.filter { it == Phase.IDLE })
        assertTrue(set.repetitions.isEmpty())
    }

    @Test
    fun `the movement's direction comes from the configuration, so the leg extension counts as the knee opens and closes`() {
        // The knee's start band is 60–115°, leaving it above 125°; the limit is 135°.
        val set = SyntheticSet(Exercise.LEG_EXTENSION).start(at = 91.0)

        set.moveTo(161.0)
        set.moveTo(91.0)

        assertEquals(listOf(Phase.START, Phase.OUTWARD, Phase.TURNAROUND, Phase.RETURN, Phase.START), set.phases)
        assertRepetitions(listOf(Repetition(number = 1, durationMs = 850, errors = emptyList(), minAngle = 111.0, maxAngle = 161.0)), set.repetitions)
    }
}

/** [actual] matches [expected], angles within 0.001°: landmarks are floats. */
internal fun assertRepetitions(expected: List<Repetition>, actual: List<Repetition>) {
    assertEquals(expected.size, actual.size, "repetitions: $actual")
    for ((e, a) in expected.zip(actual)) {
        assertEquals(e.copy(minAngle = 0.0, maxAngle = 0.0), a.copy(minAngle = 0.0, maxAngle = 0.0))
        assertEquals(e.minAngle, a.minAngle, 1e-3, "minimum angle of repetition ${e.number}")
        assertEquals(e.maxAngle, a.maxAngle, 1e-3, "maximum angle of repetition ${e.number}")
    }
}

/**
 * A set of [exercise] analysed with [rules], fed one frame every [frameMs]. Framing is valid from
 * the first frame and the filter passes every point through, so each frame's primary angle is
 * the one asked for. A lat pulldown's frames are [latPulldownPose]s with the current
 * [wristBehindEar] and [lean].
 */
internal class SyntheticSet(
    private val exercise: Exercise = Exercise.LAT_PULLDOWN,
    rules: List<PostureRule> = emptyList(),
    private val frameMs: Long = 50,
    minRepetitionMs: Long = 0,
) {
    private val analyzer = PoseAnalyzer(
        config(exercise).copy(
            requiredPoints = config(exercise).requiredPoints + rules.flatMap { it.points }.filterNot { it in config(exercise).requiredPoints }.distinct(),
            minValidFramingMs = 0,
            filter = OneEuroParameters(minCutoffHz = 1e9, beta = 0.0, dCutoffHz = 1.0),
            rules = rules,
            minRepetitionMs = minRepetitionMs,
        ),
    )
    var wristBehindEar = -0.3
    var lean = 0.0
    private var t = 0L
    private var angle = 0.0
    val frames = mutableListOf<FrameAnalysis>()

    /** Each frame's timestamp, in the order of [frames]. */
    private val frameTimes = mutableListOf<Long>()

    /** Starts the set, then holds [at] degrees for [holdMs]. */
    fun start(at: Double, holdMs: Long = 0): SyntheticSet {
        analyzer.startSet()
        angle = at
        hold(holdMs)
        return this
    }

    /** Ends the set. */
    fun stop(): SetTotals = analyzer.stopSet()

    /** One frame at [degrees]. */
    fun frame(degrees: Double): FrameAnalysis {
        angle = degrees
        val pose = when (exercise) {
            Exercise.LAT_PULLDOWN -> latPulldownPose(t, degrees, wristBehindEar, lean)
            else -> poseWithAngle(t, exercise, degrees)
        }
        return analyzer.analyze(pose).also { record(it) }
    }

    /** Frames 5° apart from the current angle to [degrees], which the last one is exactly. */
    fun moveTo(degrees: Double) {
        val step = if (degrees > angle) 5.0 else -5.0
        var next = angle + step
        while ((step > 0 && next < degrees) || (step < 0 && next > degrees)) {
            frame(next)
            next += step
        }
        frame(degrees)
    }

    /** Frames at the current angle for [ms]. */
    fun hold(ms: Long) = repeat((ms / frameMs).toInt()) { frame(angle) }

    /** Frames without a person for [ms]. */
    fun lose(ms: Long) = repeat((ms / frameMs).toInt()) { record(analyzer.analyze(null, timestampMs = t)) }

    /** The phases the set went through, each once per stay. */
    val phases: List<Phase>
        get() = frames.mapNotNull { it.phase }.fold(emptyList()) { phases, phase -> if (phases.lastOrNull() == phase) phases else phases + phase }

    val repetitions: List<Repetition>
        get() = frames.mapNotNull { it.repetition }

    /** The time of the next frame. */
    val nextFrameMs: Long get() = t

    /** Every posture error confirmed, with the timestamp of the frame that confirmed it. */
    val confirmations: List<Pair<Long, ConfirmedError>>
        get() = frames.zip(frameTimes).flatMap { (frame, time) -> frame.confirmedErrors.map { time to it } }

    /** The timestamps of the frames that began a repetition, leaving the start band. */
    val repetitionStartMs: List<Long>
        get() = frames.zip(frameTimes).filter { (frame, _) -> Phase.OUTWARD in frame.phasesEntered }.map { it.second }

    private fun record(result: FrameAnalysis) {
        frames += result
        frameTimes += t
        t += frameMs
    }
}
