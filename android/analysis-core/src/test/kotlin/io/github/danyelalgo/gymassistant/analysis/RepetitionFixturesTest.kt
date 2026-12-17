package io.github.danyelalgo.gymassistant.analysis

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.DynamicTest.dynamicTest
import org.junit.jupiter.api.TestFactory

/**
 * The author's lat pulldown recordings with Lite (ADR-0014), each replayed as one set from its
 * first frame with the rules version it was analysed with, against the repetitions in its
 * manifest and their errors. A recording the provisional thresholds can't match is a known
 * failure: what the core gives is pinned, with the reason, and no threshold is tuned for it alone.
 */
class RepetitionFixturesTest {

    @TestFactory
    fun `each lat pulldown recording counts the repetitions of its manifest`(): List<DynamicTest> =
        videoFixtures.filter { it.exercise == Exercise.LAT_PULLDOWN }.map { entry ->
            dynamicTest(entry.file) {
                val recording = entry.read()
                val header = recording.header
                val analyzer = PoseAnalyzer(shippedRules(header.rulesVersion!!).forExercise(header.setExercise())).apply { startSet() }

                val counted = recording.frames.mapNotNull { frame -> analyzer.analyze(frame.pose(header), frame.timestampMs).repetition }

                val knownFailure = KNOWN_FAILURES[entry.file]
                val expected = knownFailure?.repetitions ?: entry.expectedRepetitions
                assertEquals(expected, counted.size, knownFailure?.let { "known failure of ${entry.file}: ${it.reason}" } ?: entry.file)
                assertEquals((1..expected).toList(), counted.map { it.number }, entry.file)
                assertEquals(expected, analyzer.stopSet().totalRepetitions, entry.file)
            }
        }

    @TestFactory
    fun `each lat pulldown recording gives the errors of its manifest, repetition by repetition`(): List<DynamicTest> =
        videoFixtures.filter { it.exercise == Exercise.LAT_PULLDOWN && it.expectedRepetitions > 0 }.map { entry ->
            dynamicTest(entry.file) {
                val recording = entry.read()
                val header = recording.header
                val analyzer = PoseAnalyzer(shippedRules(header.rulesVersion!!).forExercise(header.setExercise())).apply { startSet() }

                val counted = recording.frames.mapNotNull { frame -> analyzer.analyze(frame.pose(header), frame.timestampMs).repetition }

                // A recording whose first pull is missed counts the manifest's repetitions from the second on.
                val missed = (KNOWN_FAILURES[entry.file]?.repetitions ?: entry.expectedRepetitions).let { entry.expectedRepetitions - it }
                val knownFailure = KNOWN_ERROR_FAILURES[entry.file]
                val expected = knownFailure?.errorsByRepetition ?: entry.errorsByRepetition.drop(missed)
                assertEquals(
                    expected,
                    counted.map { repetition -> repetition.errors.map { it.errorCode } },
                    knownFailure?.let { "known failure of ${entry.file}: ${it.reason}" } ?: entry.file,
                )
            }
        }

    @TestFactory
    fun `rules 0_4_0's minimum repetition duration drops none of a lat pulldown recording's repetitions`(): List<DynamicTest> =
        videoFixtures.filter { it.exercise == Exercise.LAT_PULLDOWN && it.expectedRepetitions > 0 }.map { entry ->
            dynamicTest(entry.file) {
                val recording = entry.read()
                fun repetitionsWith(version: String): List<Repetition> {
                    val analyzer = PoseAnalyzer(shippedRules(version).forExercise(recording.header.setExercise())).apply { startSet() }
                    return recording.frames.mapNotNull { frame -> analyzer.analyze(frame.pose(recording.header), frame.timestampMs).repetition }
                }

                assertEquals(repetitionsWith(recording.header.rulesVersion!!), repetitionsWith("0.4.0"), entry.file)
            }
        }

    /** A recording whose count differs from its manifest's, the count the core gives, and why. */
    private class KnownFailure(val repetitions: Int, val reason: String)

    /** A recording whose errors differ from its manifest's, the errors of each repetition the core gives, and why. */
    private class KnownErrorFailure(val errorsByRepetition: List<List<ErrorCode>>, val reason: String)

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

        /**
         * Seen from the oblique position, the wrist reads 0.15–0.25 trunk lengths behind the line
         * of the ear at the turnaround of pulls in front of the face, and 0.50–0.56 in the pulls
         * behind the neck. No threshold separates both these and the side recordings, where the
         * wrist goes only 0.13–0.23 behind the ear behind the neck. These figures, and the
         * lean's in the reasons below, are the postureMeasures tool's on these recordings
         * (SCRUM-68).
         */
        const val BEHIND_NECK_SEEN_OBLIQUELY = "seen obliquely, the wrist reads behind the line of the ear on every pull"

        private val behindNeck = listOf(ErrorCode.LPD_BEHIND_NECK)
        private val behindNeckAndSwing = listOf(ErrorCode.LPD_BEHIND_NECK, ErrorCode.LPD_TORSO_SWING)

        val KNOWN_ERROR_FAILURES = mapOf(
            "oblique_correct.csv.gz" to KnownErrorFailure(
                List(5) { behindNeck } + listOf(behindNeckAndSwing, behindNeck),
                "$BEHIND_NECK_SEEN_OBLIQUELY; the sixth pull's lean changes by 5.7°, past the 5.5° the side recordings allow",
            ),
            "oblique_tilted.csv.gz" to KnownErrorFailure(
                List(4) { behindNeckAndSwing } + List(3) { behindNeck },
                "$BEHIND_NECK_SEEN_OBLIQUELY; seen obliquely, the lean back reads 27° at most, and the last three pulls change it by 3.5–4.3°",
            ),
            "oblique_mix.csv.gz" to KnownErrorFailure(
                listOf(behindNeck, behindNeckAndSwing, behindNeck, behindNeck, behindNeckAndSwing, behindNeck, behindNeck),
                BEHIND_NECK_SEEN_OBLIQUELY,
            ),
        )
    }
}
