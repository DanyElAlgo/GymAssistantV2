package io.github.danyelalgo.gymassistant.analysis.tools

import io.github.danyelalgo.gymassistant.analysis.LandmarkRecording
import io.github.danyelalgo.gymassistant.analysis.ModelVariant
import io.github.danyelalgo.gymassistant.analysis.Side
import io.github.danyelalgo.gymassistant.analysis.devicecheck.recording
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class VariantComparisonTest {

    @Test
    fun `the elbow angles of one video with each model differ frame by frame, and only frames with both angles count`() {
        val full = analysed(ModelVariant.FULL, listOf(100.0, 100.0, 100.0, 100.0, null))
        val lite = analysed(ModelVariant.LITE, listOf(101.0, 97.0, 100.0, null, 120.0))

        val comparison = VariantComparison.compare(full, lite)

        assertEquals(5, comparison.frames)
        assertEquals(listOf(1.0, 3.0, 0.0), comparison.differences.valuesDeg)
        assertEquals(1, comparison.angleOnlyWithFull)
        assertEquals(1, comparison.angleOnlyWithLite)
        assertEquals(1.0, comparison.differences.medianDeg!!, TOLERANCE)
        assertEquals(3.0, comparison.differences.p95Deg!!, TOLERANCE)
        assertEquals(3.0, comparison.differences.maxDeg!!, TOLERANCE)
    }

    @Test
    fun `each model's measured side is reported, so a comparison of different elbows shows`() {
        val comparison = VariantComparison.compare(
            analysed(ModelVariant.FULL, listOf(100.0), side = Side.RIGHT),
            analysed(ModelVariant.LITE, listOf(100.0), side = Side.LEFT),
        )

        assertEquals(Side.RIGHT, comparison.fullSide)
        assertEquals(Side.LEFT, comparison.liteSide)
    }

    @Test
    fun `recordings that are not one video analysed with Full and with Lite are refused`() {
        val full = analysed(ModelVariant.FULL, listOf(100.0, 100.0))
        val lite = analysed(ModelVariant.LITE, listOf(100.0, 100.0))

        val fewerFrames = assertThrows<IllegalArgumentException> {
            VariantComparison.compare(full, analysed(ModelVariant.LITE, listOf(100.0)))
        }
        val otherTimestamps = assertThrows<IllegalArgumentException> {
            VariantComparison.compare(full, lite.copy(frames = lite.frames.map { it.copy(timestampMs = it.timestampMs + 1) }))
        }
        val swapped = assertThrows<IllegalArgumentException> { VariantComparison.compare(lite, full) }
        val notAnalysed = assertThrows<IllegalArgumentException> {
            VariantComparison.compare(full, lite.copy(header = lite.header.copy(rulesVersion = null)))
        }

        assertTrue("1" in fewerFrames.message!! && "2" in fewerFrames.message!!, fewerFrames.message)
        assertTrue("1 ms" in otherTimestamps.message!!, otherTimestamps.message)
        assertTrue("LITE" in swapped.message!!, swapped.message)
        assertTrue("analysed" in notAnalysed.message!!, notAnalysed.message)
    }

    /**
     * A recording of a 30 fps video made with [variant] and analysed, measuring [side], with
     * one frame per entry of [angles] (null: no primary angle in that frame).
     */
    private fun analysed(variant: ModelVariant, angles: List<Double?>, side: Side = Side.RIGHT): LandmarkRecording {
        val base = recording(List(angles.size) { null })
        return LandmarkRecording(
            header = base.header.copy(modelVariant = variant, measuredSide = side, rulesVersion = "0.1.0"),
            frames = base.frames.zip(angles) { frame, angle -> frame.copy(framingValid = angle != null, primaryAngle = angle) },
        )
    }

    private companion object {
        const val TOLERANCE = 1e-9
    }
}
