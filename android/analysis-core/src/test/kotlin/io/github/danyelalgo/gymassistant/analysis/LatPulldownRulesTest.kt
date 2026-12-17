package io.github.danyelalgo.gymassistant.analysis

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

/**
 * The lat pulldown's posture rules through the core's entry point, over synthetic poses
 * (RNF-18): a frame rule, the bar behind the neck, and a repetition rule, the torso swing, with
 * the values of rules 0.3.0. The elbow's thresholds are those of [RepetitionCountTest]: a pull
 * from 171° to 61° leaves the start band at 111° and reaches the turnaround at 106°.
 */
class LatPulldownRulesTest {

    private val behindNeck = BarBehindNeckRule(priority = 1, phases = setOf(Phase.TURNAROUND), persistenceMs = 200, wristBehindEar = 0.0)
    private val torsoSwing = TorsoSwingRule(
        priority = 2,
        phases = setOf(Phase.OUTWARD, Phase.TURNAROUND, Phase.RETURN),
        maxLean = 30.0,
        maxLeanChange = 5.5,
    )

    @Test
    fun `the wrist behind the ear through the turnaround for the persistence confirms the bar behind the neck, once, and marks the repetition`() {
        val set = SyntheticSet(rules = listOf(behindNeck)).start(at = 171.0)
        set.moveTo(61.0)

        set.wristBehindEar = 0.1
        val behindFromMs = set.nextFrameMs
        set.hold(500)
        set.wristBehindEar = -0.3
        set.moveTo(171.0)

        val confirmations = set.confirmations
        assertEquals(listOf(ConfirmedError(ErrorCode.LPD_BEHIND_NECK, priority = 1)), confirmations.map { it.second })
        assertEquals(behindFromMs + 200, confirmations.single().first)
        val repetition = set.repetitions.single()
        assertEquals(listOf(DetectedError(ErrorCode.LPD_BEHIND_NECK, offsetMs = behindFromMs + 200 - set.repetitionStartMs.single())), repetition.errors)
        assertFalse(repetition.isCorrect)
        assertEquals(SetTotals(totalRepetitions = 1, correctRepetitions = 0), set.stop())
    }

    @ParameterizedTest(name = "one frame every {0} ms")
    @ValueSource(longs = [33, 50, 100])
    fun `persistence is a time, so it means the same at any frame rate`(frameMs: Long) {
        val set = SyntheticSet(rules = listOf(behindNeck), frameMs = frameMs).start(at = 171.0)
        set.moveTo(61.0)

        set.wristBehindEar = 0.1
        set.hold(190) // the condition holds for less than 200 ms
        set.wristBehindEar = -0.3
        set.frame(61.0)
        assertTrue(set.confirmations.isEmpty())

        set.wristBehindEar = 0.1
        val behindFromMs = set.nextFrameMs
        set.hold(400)

        val confirmedAfterMs = set.confirmations.single().first - behindFromMs
        assertTrue(confirmedAfterMs in 200 until 200 + frameMs, "confirmed $confirmedAfterMs ms after the condition began")
    }

    @Test
    fun `the wrist behind the ear outside the turnaround is not the error, since the rule applies there only`() {
        val set = SyntheticSet(rules = listOf(behindNeck)).start(at = 171.0)
        set.wristBehindEar = 0.1

        set.hold(1_000) // in START
        set.moveTo(112.0) // a partial pull, OUTWARD only
        set.moveTo(171.0)

        assertTrue(set.confirmations.isEmpty())
    }

    @Test
    fun `a frame with the wrist in front again restarts the persistence, and a new stay behind confirms the error again`() {
        val set = SyntheticSet(rules = listOf(behindNeck)).start(at = 171.0)
        set.moveTo(61.0)

        set.wristBehindEar = 0.1
        set.hold(150)
        set.wristBehindEar = -0.3
        set.frame(61.0)
        set.wristBehindEar = 0.1
        set.hold(150)
        assertTrue(set.confirmations.isEmpty())
        set.hold(300)
        set.wristBehindEar = -0.3
        set.frame(61.0)
        set.wristBehindEar = 0.1
        set.hold(300)
        set.moveTo(171.0)

        assertEquals(2, set.confirmations.size)
        // A repetition lists each of its errors once, at its first confirmation.
        assertEquals(listOf(ErrorCode.LPD_BEHIND_NECK), set.repetitions.single().errors.map { it.errorCode })
    }

    @Test
    fun `a trunk leaning past 30 degrees is the torso swing, judged as the repetition closes`() {
        val set = SyntheticSet(rules = listOf(torsoSwing)).start(at = 171.0)
        set.lean = -35.0

        set.moveTo(61.0)
        set.moveTo(171.0)

        val closing = set.frames.single { it.repetition != null }
        assertEquals(listOf(ConfirmedError(ErrorCode.LPD_TORSO_SWING, priority = 2)), closing.confirmedErrors)
        assertEquals(listOf(closing), set.frames.filter { it.confirmedErrors.isNotEmpty() })
        val repetition = closing.repetition!!
        assertEquals(listOf(DetectedError(ErrorCode.LPD_TORSO_SWING, offsetMs = repetition.durationMs)), repetition.errors)
        assertEquals(SetTotals(totalRepetitions = 1, correctRepetitions = 0), set.stop())
    }

    @Test
    fun `a steady lean within 30 degrees is correct`() {
        val set = SyntheticSet(rules = listOf(torsoSwing)).start(at = 171.0)
        set.lean = 25.0

        set.moveTo(61.0)
        set.moveTo(171.0)

        assertTrue(set.repetitions.single().isCorrect)
        assertTrue(set.confirmations.isEmpty())
    }

    @Test
    fun `a lean that changes during the repetition by more than its threshold is the torso swing, one that changes less is not`() {
        val set = SyntheticSet(rules = listOf(torsoSwing)).start(at = 171.0)

        set.moveTo(61.0)
        set.lean = -4.0
        set.moveTo(171.0)
        set.lean = -4.0
        set.moveTo(61.0)
        set.lean = 4.0 // 8° from -4°
        set.moveTo(171.0)

        assertEquals(listOf(emptyList(), listOf(ErrorCode.LPD_TORSO_SWING)), set.repetitions.map { r -> r.errors.map { it.errorCode } })
    }

    @Test
    fun `leaning while waiting in the start position is not part of the repetition`() {
        val set = SyntheticSet(rules = listOf(torsoSwing)).start(at = 171.0)
        set.lean = 40.0
        set.hold(1_000)

        set.lean = 0.0
        set.moveTo(61.0)
        set.moveTo(171.0)
        set.lean = 40.0
        set.hold(1_000)

        assertTrue(set.repetitions.single().isCorrect)
        assertTrue(set.confirmations.isEmpty())
    }

    @Test
    fun `a partial pull is not judged, even if it swings`() {
        val set = SyntheticSet(rules = listOf(torsoSwing)).start(at = 171.0)

        set.moveTo(112.0)
        set.lean = -40.0
        set.moveTo(171.0)

        assertTrue(set.repetitions.isEmpty())
        assertTrue(set.confirmations.isEmpty())
    }

    @Test
    fun `a long framing loss discards what the interrupted repetition did, so the next one is judged on its own`() {
        val set = SyntheticSet(rules = listOf(torsoSwing)).start(at = 171.0)
        set.moveTo(61.0)
        set.lean = -20.0
        set.moveTo(91.0)

        set.lose(1_500)
        set.lean = 0.0
        set.moveTo(171.0)
        set.moveTo(61.0)
        set.moveTo(171.0)

        assertTrue(set.repetitions.single().isCorrect)
    }

    @Test
    fun `a set counts as correct only its repetitions without errors, and each repetition lists its errors in the order they were confirmed`() {
        val set = SyntheticSet(rules = listOf(behindNeck, torsoSwing)).start(at = 171.0)
        set.moveTo(61.0)
        set.moveTo(171.0)

        set.moveTo(61.0)
        set.wristBehindEar = 0.1
        set.hold(300)
        set.wristBehindEar = -0.3
        set.lean = 10.0
        set.moveTo(171.0)

        assertEquals(
            listOf(emptyList(), listOf(ErrorCode.LPD_BEHIND_NECK, ErrorCode.LPD_TORSO_SWING)),
            set.repetitions.map { r -> r.errors.map { it.errorCode } },
        )
        assertEquals(SetTotals(totalRepetitions = 2, correctRepetitions = 1), set.stop())
    }
}
