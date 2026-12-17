package io.github.danyelalgo.gymassistant.analysis

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.abort
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.DynamicTest.dynamicTest
import org.junit.jupiter.api.TestFactory
import java.util.Locale

/**
 * The F1 angles against real movement (SCRUM-53): the author's lat-pulldown videos, replayed
 * through the core's entry point with the rules they were analysed with, show the movement
 * their manifest says happened.
 *
 * Repetitions are counted with this test's own helper, never with F2's state machine: an elbow
 * cycle is the angle crossing the band from [PULLED_DEG] down to back above [EXTENDED_DEG].
 * These are test limits, not analysis thresholds; once F2 puts the lat pulldown's phase limits
 * in the rules file, this helper still stands apart from them on purpose.
 */
class ElbowAngleVideoTest {

    private val withPerson = videoFixtures.filter { it.personPresent }

    @TestFactory
    fun `each video shows one clear elbow cycle per repetition`(): List<DynamicTest> = withPerson.map { video ->
        dynamicTest(video.file) {
            val angles = replay(video.read()).mapNotNull { it.primaryAngle }
            val cycles = elbowCycles(angles)
            val outcome = "${video.file}: ${cycles.size} elbow cycles, expected ${video.expectedRepetitions}. " +
                "Lowest angle of each: ${cycles.map { "%.0f°".format(Locale.ROOT, it) }}"
            val knownFailure = KNOWN_FAILURES[video.file]
            if (knownFailure != null) {
                assertTrue(cycles.size != video.expectedRepetitions, "${video.file} now passes: remove it from KNOWN_FAILURES")
                abort<Unit>("Known failure: $knownFailure $outcome")
            }
            assertEquals(video.expectedRepetitions, cycles.size, outcome)
        }
    }

    @TestFactory
    fun `an idle video has valid framing and an almost constant elbow angle`(): List<DynamicTest> =
        withPerson.filter { it.expectedRepetitions == 0 }.map { video ->
            dynamicTest(video.file) {
                val results = replay(video.read())
                val first = results.indexOfFirst { it.framingValid }
                assertTrue(first >= 0, "${video.file}: framing never becomes valid")
                val valid = results.drop(first).count { it.framingValid }.toDouble() / (results.size - first)
                assertTrue(
                    valid >= MIN_VALID_SHARE,
                    "${video.file}: framing is valid in only %.1f%% of frames once valid".format(Locale.ROOT, valid * 100),
                )
                val angles = results.mapNotNull { it.primaryAngle }
                val range = angles.max() - angles.min()
                assertTrue(
                    range <= IDLE_MAX_RANGE_DEG,
                    "${video.file}: the elbow angle spans %.1f° (%.1f° to %.1f°), more than $IDLE_MAX_RANGE_DEG°"
                        .format(Locale.ROOT, range, angles.min(), angles.max()),
                )
            }
        }

    @TestFactory
    fun `the measured side chosen in each video stays for the whole video`(): List<DynamicTest> = withPerson.map { video ->
        dynamicTest(video.file) {
            // Outside a set, as on P08, where losing framing frees the side and it is chosen again.
            val recording = video.read()
            val sides = replay(recording, inSet = false).map { it.measuredSide }
            val first = sides.indexOfFirst { it != null }
            assertTrue(first >= 0, "${video.file}: no side is ever measured")
            val side = sides[first]!!
            val others = sides.withIndex().drop(first).filter { it.value != side }
                .map { (i, other) -> "${other?.code ?: "none"} at ${recording.frames[i].timestampMs} ms" }
            assertTrue(others.isEmpty(), "${video.file}: measured ${side.code} first, then ${others.take(5)}")
            assertEquals(recording.header.measuredSide, side, "${video.file}: the side in its header")
        }
    }

    /** [recording]'s frames through the core's entry point, as one set unless [inSet] is false. */
    private fun replay(recording: LandmarkRecording, inSet: Boolean = true): List<FrameAnalysis> {
        val header = recording.header
        val analyzer = PoseAnalyzer(shippedRules(header.rulesVersion!!).forExercise(header.setExercise()))
        if (inSet) analyzer.startSet()
        return analyzer.analyzeAll(recording.frames.map { it.pose(header) })
    }

    /**
     * The elbow cycles in [angles], in frame order: each counts once the angle, having dropped
     * to [PULLED_DEG] or below, rises back to [EXTENDED_DEG] or above. Returns each cycle's lowest
     * angle; a pull the video ends in is not a cycle.
     */
    private fun elbowCycles(angles: List<Double>): List<Double> {
        val cycles = mutableListOf<Double>()
        var lowestInPull: Double? = null
        for (angle in angles) {
            if (angle <= PULLED_DEG) {
                lowestInPull = minOf(lowestInPull ?: angle, angle)
            } else if (angle >= EXTENDED_DEG && lowestInPull != null) {
                cycles += lowestInPull
                lowestInPull = null
            }
        }
        return cycles
    }

    private companion object {
        /** The bar pulled down: the elbow bent past a right angle. A full pull reaches 10–60°. */
        const val PULLED_DEG = 90.0

        /** The arms back up. The 40° gap keeps the filtered angle's jitter from counting a cycle twice. */
        const val EXTENDED_DEG = 130.0

        /** Sitting still, the elbow moves a few degrees; a repetition spans over 100°. */
        const val IDLE_MAX_RANGE_DEG = 20.0

        /** In front of the camera, the body points the exercise needs are almost never lost. */
        const val MIN_VALID_SHARE = 0.95

        /**
         * Videos whose elbow cycles don't match their manifest, with the reason (ADR-0014): the
         * test reports them as skipped with their figures, and fails once one matches again. The
         * limits above are not moved to fit a fixture.
         */
        val KNOWN_FAILURES = mapOf(
            "side_correct.csv.gz" to
                "Lite (SCRUM-62) reads the second pull's lowest elbow angle at 99°, above $PULLED_DEG°; Full read 55–85°.",
        )
    }
}
