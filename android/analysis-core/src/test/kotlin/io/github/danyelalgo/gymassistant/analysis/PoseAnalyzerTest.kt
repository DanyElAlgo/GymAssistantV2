package io.github.danyelalgo.gymassistant.analysis

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** The core's entry point over synthetic poses, for the lat pulldown (shoulder, elbow, wrist). */
class PoseAnalyzerTest {

    private val config = config(Exercise.LAT_PULLDOWN)

    @Test
    fun `a frame without a person reports no person and every required body point as missing`() {
        val result = PoseAnalyzer(config).analyze(null)

        assertEquals(
            FrameAnalysis(
                personDetected = false,
                framingValid = false,
                missingPoints = listOf(BodyPoint.SHOULDER, BodyPoint.ELBOW, BodyPoint.WRIST),
                measuredSide = null,
                primaryAngle = null,
            ),
            result,
        )
    }

    @Test
    fun `a required body point seen on neither side is named as missing, and framing is not valid`() {
        val result = PoseAnalyzer(config).analyze(pose(t = 0, hidden = setOf(BodyPoint.WRIST to Side.LEFT, BodyPoint.WRIST to Side.RIGHT)))

        assertEquals(
            FrameAnalysis(personDetected = true, framingValid = false, missingPoints = listOf(BodyPoint.WRIST), measuredSide = null, primaryAngle = null),
            result,
        )
    }

    @Test
    fun `a landmark outside the image is not seen, however visible the model thinks it is`() {
        val elbowsOut = pose(t = 0, outside = setOf(BodyPoint.ELBOW to Side.LEFT, BodyPoint.ELBOW to Side.RIGHT))

        assertEquals(listOf(BodyPoint.ELBOW), PoseAnalyzer(config).analyze(elbowsOut).missingPoints)
    }

    @Test
    fun `missing body points are those of the side that sees more of them`() {
        // The left side lacks only the wrist; the right side lacks the elbow and the wrist.
        val pose = pose(
            t = 0,
            hidden = setOf(BodyPoint.WRIST to Side.LEFT, BodyPoint.ELBOW to Side.RIGHT, BodyPoint.WRIST to Side.RIGHT),
        )

        assertEquals(listOf(BodyPoint.WRIST), PoseAnalyzer(config).analyze(pose).missingPoints)
    }

    @Test
    fun `the nose's single landmark is seen with either measured side`() {
        val headAndArm = config.copy(requiredPoints = listOf(BodyPoint.NOSE, BodyPoint.EAR, BodyPoint.SHOULDER, BodyPoint.ELBOW, BodyPoint.WRIST))

        val leftOnly = PoseAnalyzer(headAndArm).analyzeAll(
            everyTenthOfASecond(0L..2_000L) { t -> pose(t, hidden = setOf(BodyPoint.EAR to Side.RIGHT)) },
        ).last()
        val rightOnly = PoseAnalyzer(headAndArm).analyzeAll(
            everyTenthOfASecond(0L..2_000L) { t -> pose(t, hidden = setOf(BodyPoint.EAR to Side.LEFT)) },
        ).last()

        assertEquals(true to Side.LEFT, leftOnly.framingValid to leftOnly.measuredSide)
        assertEquals(true to Side.RIGHT, rightOnly.framingValid to rightOnly.measuredSide)
    }

    @Test
    fun `a nose out of sight is missing whichever side is looked at`() {
        val headAndArm = config.copy(requiredPoints = listOf(BodyPoint.NOSE, BodyPoint.EAR, BodyPoint.SHOULDER, BodyPoint.ELBOW, BodyPoint.WRIST))

        val result = PoseAnalyzer(headAndArm).analyze(pose(t = 0, hidden = setOf(BodyPoint.NOSE to Side.LEFT)))

        assertEquals(
            FrameAnalysis(personDetected = true, framingValid = false, missingPoints = listOf(BodyPoint.NOSE), measuredSide = null, primaryAngle = null),
            result,
        )
    }

    @Test
    fun `framing becomes valid once every required body point has been seen for 2 s in a row`() {
        val results = PoseAnalyzer(config).analyzeAll(everyTenthOfASecond(0L..2_000L) { t -> pose(t) })

        assertEquals(List(20) { false } + true, results.map { it.framingValid })
        assertEquals(emptyList<BodyPoint>(), results.first().missingPoints)
    }

    @Test
    fun `a frame with a body point missing interrupts the window, which starts again`() {
        val poses = everyTenthOfASecond(0L..4_000L) { t ->
            if (t == 1_500L) pose(t, hidden = setOf(BodyPoint.ELBOW to Side.LEFT, BodyPoint.ELBOW to Side.RIGHT)) else pose(t)
        }

        val validFrom = PoseAnalyzer(config).analyzeAll(poses).zip(poses).first { (result, _) -> result.framingValid }.second

        assertEquals(3_600L, validFrom!!.timestampMs)
    }

    @Test
    fun `losing the person interrupts the window too`() {
        val poses = everyTenthOfASecond(0L..4_000L) { t -> if (t == 1_000L) null else pose(t) }

        val results = PoseAnalyzer(config).analyzeAll(poses)

        // The window starts again at 1 100 ms, so it completes at 3 100 ms.
        assertEquals(false, results[20].framingValid)
        assertEquals(31, results.indexOfFirst { it.framingValid })
    }

    @Test
    fun `framing stops being valid as soon as a body point goes missing`() {
        val poses = everyTenthOfASecond(0L..2_000L) { t -> pose(t) } +
            pose(2_100, hidden = setOf(BodyPoint.WRIST to Side.LEFT, BodyPoint.WRIST to Side.RIGHT))

        val last = PoseAnalyzer(config).analyzeAll(poses).last()

        assertEquals(FrameAnalysis(personDetected = true, framingValid = false, missingPoints = listOf(BodyPoint.WRIST), measuredSide = null, primaryAngle = null), last)
    }

    @Test
    fun `when framing becomes valid, the side seen with the higher mean visibility over the window is measured`() {
        // The right side starts clearer and the left one ends clearer; over the window, the right wins.
        val poses = everyTenthOfASecond(0L..2_000L) { t ->
            if (t <= 1_000L) pose(t, left = 0.6f, right = 0.95f) else pose(t, left = 0.8f, right = 0.7f)
        }

        val results = PoseAnalyzer(config).analyzeAll(poses)

        assertEquals(List(20) { null } + Side.RIGHT, results.map { it.measuredSide })
    }

    @Test
    fun `a side that sees every required body point is enough, and becomes the measured side`() {
        val rightArmHidden = setOf(BodyPoint.SHOULDER to Side.RIGHT, BodyPoint.ELBOW to Side.RIGHT, BodyPoint.WRIST to Side.RIGHT)

        val last = PoseAnalyzer(config).analyzeAll(everyTenthOfASecond(0L..2_000L) { t -> pose(t, hidden = rightArmHidden) }).last()

        assertEquals(true, last.framingValid)
        assertEquals(Side.LEFT, last.measuredSide)
    }

    @Test
    fun `the measured side stays while framing is valid, even if the other side becomes clearer`() {
        val poses = everyTenthOfASecond(0L..2_000L) { t -> pose(t, left = 0.6f, right = 0.9f) } +
            everyTenthOfASecond(2_100L..4_000L) { t -> pose(t, left = 0.95f, right = 0.7f) }

        val results = PoseAnalyzer(config).analyzeAll(poses)

        assertEquals(setOf(Side.RIGHT), results.drop(20).map { it.measuredSide }.toSet())
    }

    @Test
    fun `once measured, framing is judged on the measured side alone`() {
        val poses = everyTenthOfASecond(0L..2_000L) { t -> pose(t, left = 0.6f, right = 0.9f) } +
            pose(2_100, hidden = setOf(BodyPoint.WRIST to Side.RIGHT))

        val last = PoseAnalyzer(config).analyzeAll(poses).last()

        assertEquals(FrameAnalysis(personDetected = true, framingValid = false, missingPoints = listOf(BodyPoint.WRIST), measuredSide = null, primaryAngle = null), last)
    }

    @Test
    fun `after framing is lost, the side is chosen again when the next window completes`() {
        val poses = everyTenthOfASecond(0L..2_000L) { t -> pose(t, left = 0.6f, right = 0.9f) } +
            pose(2_100, hidden = setOf(BodyPoint.WRIST to Side.RIGHT)) +
            everyTenthOfASecond(2_200L..4_200L) { t -> pose(t, left = 0.9f, right = 0.6f) }

        val last = PoseAnalyzer(config).analyzeAll(poses).last()

        assertEquals(Side.LEFT, last.measuredSide)
    }

    @Test
    fun `a side that misses a body point cannot be measured, however visible its other body points are`() {
        // The right side's shoulder and elbow are clearer, but it never sees the wrist.
        val poses = everyTenthOfASecond(0L..2_100L) { t -> pose(t, left = 0.55f, right = 0.95f, hidden = setOf(BodyPoint.WRIST to Side.RIGHT)) }

        val results = PoseAnalyzer(config).analyzeAll(poses)

        assertEquals(listOf(Side.LEFT, Side.LEFT), results.takeLast(2).map { it.measuredSide })
    }

    @Test
    fun `when no side has seen every body point for the whole window, the window starts again`() {
        // Until 1 000 ms only the left side sees everything; from then on only the right side does.
        val poses = everyTenthOfASecond(0L..3_000L) { t ->
            if (t < 1_000L) pose(t, hidden = setOf(BodyPoint.WRIST to Side.RIGHT)) else pose(t, hidden = setOf(BodyPoint.WRIST to Side.LEFT))
        }

        val results = PoseAnalyzer(config).analyzeAll(poses)

        assertEquals(30, results.indexOfFirst { it.framingValid })
        assertEquals(Side.RIGHT, results.last().measuredSide)
    }

    @Test
    fun `during a set the measured side stays, though framing is lost and the other side is clearer for long`() {
        val analyzer = PoseAnalyzer(config)
        analyzer.analyzeAll(everyTenthOfASecond(0L..2_000L) { t -> pose(t, left = 0.6f, right = 0.9f) })
        analyzer.startSet()

        // The right wrist leaves the image for 2.5 s, and the person for one frame, while the left side sees everything.
        val lost = analyzer.analyzeAll(
            everyTenthOfASecond(2_100L..4_600L) { t ->
                if (t == 3_000L) null else pose(t, left = 0.95f, right = 0.9f, hidden = setOf(BodyPoint.WRIST to Side.RIGHT))
            },
        )

        assertEquals(setOf(false), lost.map { it.framingValid }.toSet())
        assertEquals(setOf(Side.RIGHT), lost.map { it.measuredSide }.toSet())
        assertEquals(listOf(BodyPoint.WRIST), lost.first().missingPoints)
        assertEquals(setOf(null), lost.map { it.primaryAngle }.toSet())
    }

    @Test
    fun `during a set, framing is valid again as soon as the measured side sees every body point`() {
        val analyzer = PoseAnalyzer(config)
        analyzer.analyzeAll(everyTenthOfASecond(0L..2_000L) { t -> pose(t, left = 0.6f, right = 0.9f) })
        analyzer.startSet()
        analyzer.analyze(pose(2_100, hidden = setOf(BodyPoint.WRIST to Side.RIGHT)))

        val back = analyzer.analyze(pose(2_200, left = 0.95f, right = 0.6f))

        assertEquals(true, back.framingValid)
        assertEquals(Side.RIGHT, back.measuredSide)
        assertEquals(180.0, back.primaryAngle!!, 1e-3)
    }

    @Test
    fun `a set started before framing is valid fixes the side the window chooses`() {
        val analyzer = PoseAnalyzer(config)
        analyzer.startSet()
        analyzer.analyzeAll(everyTenthOfASecond(0L..2_000L) { t -> pose(t, left = 0.9f, right = 0.6f) })

        val lost = analyzer.analyze(pose(2_100, hidden = setOf(BodyPoint.WRIST to Side.LEFT)))

        assertEquals(Side.LEFT, lost.measuredSide)
    }

    @Test
    fun `once the set ends, losing framing frees the side again`() {
        val analyzer = PoseAnalyzer(config)
        analyzer.analyzeAll(everyTenthOfASecond(0L..2_000L) { t -> pose(t, left = 0.6f, right = 0.9f) })
        analyzer.startSet()
        analyzer.stopSet()

        val lost = analyzer.analyze(pose(2_100, hidden = setOf(BodyPoint.WRIST to Side.RIGHT)))
        val reframed = analyzer.analyzeAll(everyTenthOfASecond(2_200L..4_200L) { t -> pose(t, left = 0.9f, right = 0.6f) }).last()

        assertEquals(null, lost.measuredSide)
        assertEquals(Side.LEFT, reframed.measuredSide)
    }
}
