package io.github.danyelalgo.gymassistant.analysis

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Whether the user is in the start position (HU-34): framing is valid and the primary angle is in
 * the start band, before a set as well as during one. The lat pulldown's start band in [config]
 * is 125–180°.
 */
class StartPositionTest {

    private val config = config(Exercise.LAT_PULLDOWN)

    @Test
    fun `before a set, the start position needs valid framing as well as the angle in the start band`() {
        val results = PoseAnalyzer(config).analyzeAll(everyTenthOfASecond(0L..2_000L) { t -> poseWithAngle(t, Exercise.LAT_PULLDOWN, 171.0) })

        // Framing becomes valid at 2 000 ms, after 2 s of every body point in view.
        assertEquals(List(20) { false } + true, results.map { it.inStartPosition })
    }

    @Test
    fun `with valid framing, an angle outside the start band is not the start position`() {
        val results = PoseAnalyzer(config).analyzeAll(everyTenthOfASecond(0L..2_000L) { t -> poseWithAngle(t, Exercise.LAT_PULLDOWN, 91.0) })

        assertTrue(results.last().framingValid)
        assertFalse(results.last().inStartPosition)
    }

    @Test
    fun `leaving the start band, or the framing, ends the start position`() {
        val analyzer = PoseAnalyzer(config)
        analyzer.analyzeAll(everyTenthOfASecond(0L..2_000L) { t -> poseWithAngle(t, Exercise.LAT_PULLDOWN, 171.0) })

        val pulled = analyzer.analyzeAll(everyTenthOfASecond(2_100L..3_000L) { t -> poseWithAngle(t, Exercise.LAT_PULLDOWN, 91.0) }).last()
        val back = analyzer.analyzeAll(everyTenthOfASecond(3_100L..4_000L) { t -> poseWithAngle(t, Exercise.LAT_PULLDOWN, 171.0) }).last()
        val gone = analyzer.analyze(null, timestampMs = 4_100)

        assertEquals(listOf(false, true, false), listOf(pulled, back, gone).map { it.inStartPosition })
    }

    @Test
    fun `during a set the start position is reported too`() {
        val analyzer = PoseAnalyzer(config)
        analyzer.startSet()

        val last = analyzer.analyzeAll(everyTenthOfASecond(0L..2_000L) { t -> poseWithAngle(t, Exercise.LAT_PULLDOWN, 171.0) }).last()

        assertTrue(last.inStartPosition)
    }
}
