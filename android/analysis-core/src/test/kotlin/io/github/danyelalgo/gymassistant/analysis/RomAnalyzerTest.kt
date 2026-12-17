package io.github.danyelalgo.gymassistant.analysis

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** The ROM analyser's framing over synthetic poses, for elbow flexion (shoulder, elbow, wrist, nose, ear). */
class RomAnalyzerTest {

    private val flexion = romConfig(RomMovement.ELBOW_FLEXION)

    private val allPoints = listOf(BodyPoint.SHOULDER, BodyPoint.ELBOW, BodyPoint.WRIST, BodyPoint.NOSE, BodyPoint.EAR)

    @Test
    fun `a frame without a person reports no person and every required body point as missing`() {
        val result = RomAnalyzer(flexion, Side.LEFT).analyze(null, timestampMs = 0)

        assertEquals(RomFrameAnalysis(personDetected = false, framingValid = false, missingPoints = allPoints), result)
    }

    @Test
    fun `framing is valid at once when the chosen side sees the arm, the nose and the ear`() {
        for (side in Side.entries) {
            val result = RomAnalyzer(flexion, side).analyze(pose(t = 0), timestampMs = 0)

            assertEquals(RomFrameAnalysis(personDetected = true, framingValid = true, missingPoints = emptyList()), result, "$side")
        }
    }

    @Test
    fun `only the chosen side counts, even when the other side sees everything`() {
        val rightArmHidden = pose(t = 0, hidden = setOf(BodyPoint.ELBOW to Side.RIGHT, BodyPoint.WRIST to Side.RIGHT))

        assertEquals(
            RomFrameAnalysis(personDetected = true, framingValid = false, missingPoints = listOf(BodyPoint.ELBOW, BodyPoint.WRIST)),
            RomAnalyzer(flexion, Side.RIGHT).analyze(rightArmHidden, timestampMs = 0),
        )
        assertEquals(true, RomAnalyzer(flexion, Side.LEFT).analyze(rightArmHidden, timestampMs = 0).framingValid)
    }

    @Test
    fun `missing body points come in the rules file's order, the arm's before the facing ones`() {
        val missingEarAndShoulder = pose(t = 0, hidden = setOf(BodyPoint.EAR to Side.LEFT, BodyPoint.SHOULDER to Side.LEFT))

        assertEquals(
            listOf(BodyPoint.SHOULDER, BodyPoint.EAR),
            RomAnalyzer(flexion, Side.LEFT).analyze(missingEarAndShoulder, timestampMs = 0).missingPoints,
        )
    }

    @Test
    fun `the nose's single landmark serves either side`() {
        val noNose = pose(t = 0, hidden = setOf(BodyPoint.NOSE to Side.LEFT))

        for (side in Side.entries) {
            assertEquals(listOf(BodyPoint.NOSE), RomAnalyzer(flexion, side).analyze(noNose, timestampMs = 0).missingPoints, "$side")
        }
    }

    @Test
    fun `a landmark outside the image is not seen, however visible the model thinks it is`() {
        val wristOut = pose(t = 0, outside = setOf(BodyPoint.WRIST to Side.LEFT))

        assertEquals(listOf(BodyPoint.WRIST), RomAnalyzer(flexion, Side.LEFT).analyze(wristOut, timestampMs = 0).missingPoints)
    }

    @Test
    fun `a landmark is seen from the ROM rules file's minimum visibility on`() {
        val analyzer = RomAnalyzer(flexion, Side.LEFT)

        assertEquals(true, analyzer.analyze(pose(t = 0, left = 0.6f), timestampMs = 0).framingValid)
        assertEquals(allPoints, analyzer.analyze(pose(t = 100, left = 0.59f, right = 0.59f), timestampMs = 100).missingPoints)
    }

    @Test
    fun `framing follows each frame, lost and regained`() {
        val analyzer = RomAnalyzer(flexion, Side.LEFT)

        val results = listOf(
            pose(t = 0),
            pose(t = 100, hidden = setOf(BodyPoint.WRIST to Side.LEFT)),
            null,
            pose(t = 300),
        ).mapIndexed { index, pose -> analyzer.analyze(pose, timestampMs = index * 100L).framingValid }

        assertEquals(listOf(true, false, false, true), results)
    }
}

/** A ROM configuration for [movement] with the provisional values of ROM rules 0.1.0. */
internal fun romConfig(movement: RomMovement) = RomMovementConfig(
    version = "0.1.0",
    movement = movement,
    angle = JointAngle(BodyPoint.SHOULDER, BodyPoint.ELBOW, BodyPoint.WRIST),
    facingPoints = listOf(BodyPoint.NOSE, BodyPoint.EAR),
    convention = AngleConvention.SIGNED_SUPPLEMENT,
    direction = when (movement) {
        RomMovement.ELBOW_FLEXION -> MovementDirection.INCREASING
        RomMovement.ELBOW_EXTENSION -> MovementDirection.DECREASING
    },
    minVisibility = 0.6f,
    filter = OneEuroParameters(minCutoffHz = 1.0, beta = 0.0, dCutoffHz = 1.0),
    readyHoldMs = 2_000,
    maxTiltDeg = 3.0,
    plateau = PlateauParameters(toleranceDeg = 2.0, minDurationMs = 1_000, minExcursionDeg = 30.0),
    trialTimeoutMs = 10_000,
    maxLostFramingMs = 1_000,
)
