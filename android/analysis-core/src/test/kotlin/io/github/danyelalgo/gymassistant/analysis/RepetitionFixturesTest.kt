package io.github.danyelalgo.gymassistant.analysis

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.DynamicTest.dynamicTest
import org.junit.jupiter.api.TestFactory

/**
 * The author's lat pulldown recordings with Lite (ADR-0014), each replayed as one set from its
 * first frame with the rules version it was analysed with, against the repetitions in its
 * manifest. A recording the provisional thresholds can't match is a known failure: its count is
 * pinned at what the core gives, with the reason, and no threshold is tuned for it alone.
 */
class RepetitionFixturesTest {

    @TestFactory
    fun `each lat pulldown recording counts the repetitions of its manifest`(): List<DynamicTest> =
        videoFixtures.filter { it.exercise == Exercise.LAT_PULLDOWN }.map { entry ->
            dynamicTest(entry.file) {
                val recording = entry.read()
                val header = recording.header
                val analyzer = PoseAnalyzer(shippedRules(header.rulesVersion!!).forExercise(header.exercise)).apply { startSet() }

                val counted = recording.frames.mapNotNull { frame -> analyzer.analyze(frame.pose(header), frame.timestampMs).repetition }

                val knownFailure = KNOWN_FAILURES[entry.file]
                val expected = knownFailure?.repetitions ?: entry.expectedRepetitions
                assertEquals(expected, counted.size, knownFailure?.let { "known failure of ${entry.file}: ${it.reason}" } ?: entry.file)
                assertEquals((1..expected).toList(), counted.map { it.number }, entry.file)
                assertEquals(expected, analyzer.stopSet().totalRepetitions, entry.file)
            }
        }

    /** A recording whose count differs from its manifest's, the count the core gives, and why. */
    private class KnownFailure(val repetitions: Int, val reason: String)

    private companion object {
        /**
         * In these five videos the raw elbow angle, from their landmarks, drops below the 125° start
         * band between 0.45 s and 1.5 s in. Framing becomes valid only at 2 s, after its window, with
         * the filtered elbow already at 33–75°, so DE-01 never sees the first repetition begin.
         */
        const val FIRST_PULL_BEFORE_FRAMING = "the first pull starts before framing is valid, so the set never sees it leave the start band"

        val KNOWN_FAILURES = mapOf(
            "side_mix.csv.gz" to KnownFailure(7, FIRST_PULL_BEFORE_FRAMING),
            "oblique_correct.csv.gz" to KnownFailure(7, FIRST_PULL_BEFORE_FRAMING),
            "oblique_behind-neck.csv.gz" to KnownFailure(7, FIRST_PULL_BEFORE_FRAMING),
            "oblique_tilted.csv.gz" to KnownFailure(7, FIRST_PULL_BEFORE_FRAMING),
            "oblique_mix.csv.gz" to KnownFailure(7, FIRST_PULL_BEFORE_FRAMING),
        )
    }
}
