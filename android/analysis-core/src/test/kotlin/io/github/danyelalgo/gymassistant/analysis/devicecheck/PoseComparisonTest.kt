package io.github.danyelalgo.gymassistant.analysis.devicecheck

import io.github.danyelalgo.gymassistant.analysis.RecordingSource
import io.github.danyelalgo.gymassistant.analysis.Side
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import kotlin.math.hypot

class PoseComparisonTest {

    @Test
    fun `the same landmarks on the phone and the desktop differ by nothing and pass the gate`() {
        val poses = List(10) { frame -> arms(elbowDeg = 90.0 + frame * 5) }

        val report = PoseComparison.compare(recording(poses), recording(poses, source = RecordingSource.APP), passThrough)

        assertEquals(10, report.angleFrames)
        assertEquals(0.0, report.angleDifferenceP95Deg!!, ANGLE_TOLERANCE_DEG)
        assertTrue(report.passes)
    }

    @Test
    fun `the gate is the nearest-rank 95th percentile, so one outlier in twenty frames does not decide it but two do`() {
        val desktop = recording(List(20) { arms(elbowDeg = 100.0) })
        val oneOutlier = recording(List(20) { frame -> arms(elbowDeg = if (frame == 7) 130.0 else 101.0) })
        val twoOutliers = recording(List(20) { frame -> arms(elbowDeg = if (frame == 7 || frame == 12) 130.0 else 101.0) })

        val passing = PoseComparison.compare(desktop, oneOutlier, passThrough)
        val failing = PoseComparison.compare(desktop, twoOutliers, passThrough)

        assertEquals(1.0, passing.angleDifferenceP95Deg!!, ANGLE_TOLERANCE_DEG)
        assertEquals(30.0, passing.angleDifferenceMaxDeg!!, ANGLE_TOLERANCE_DEG)
        assertTrue(passing.passes)
        assertEquals(30.0, failing.angleDifferenceP95Deg!!, ANGLE_TOLERANCE_DEG)
        assertFalse(failing.passes)
    }

    @Test
    fun `a phone that measures the other elbow fails the gate, even with equal angles`() {
        val desktop = recording(List(5) { arms(elbowDeg = 100.0, left = 0.6f, right = 0.95f) })
        val phone = recording(List(5) { arms(elbowDeg = 100.0, left = 0.95f, right = 0.6f) })

        val report = PoseComparison.compare(desktop, phone, passThrough)

        assertEquals(Side.RIGHT, report.desktopSide)
        assertEquals(Side.LEFT, report.phoneSide)
        assertEquals(0.0, report.angleDifferenceP95Deg!!, ANGLE_TOLERANCE_DEG)
        assertFalse(report.passes)
    }

    @Test
    fun `each landmark's difference is reported in pixels of the analysed frame`() {
        val desktop = recording(List(5) { arms(elbowDeg = 100.0) })
        // The nose moves 0.01 of the 360 px width to the right, and 0.01 of the 640 px height down: 3.6 by 6.4 px.
        val phone = recording(
            List(5) { arms(elbowDeg = 100.0).toMutableList().also { it[0] = it[0].copy(x = it[0].x + 0.01f, y = it[0].y + 0.01f) } },
        )

        val report = PoseComparison.compare(desktop, phone, passThrough)

        val nose = report.landmarks.single { it.name == "nose" }
        assertEquals(5, nose.pairedFrames)
        assertEquals(hypot(3.6, 6.4), nose.medianPx!!, PIXEL_TOLERANCE)
        assertEquals(hypot(3.6, 6.4), nose.p95Px!!, PIXEL_TOLERANCE)
        assertEquals(0.0, report.landmarks.single { it.name == "left_elbow" }.p95Px!!, PIXEL_TOLERANCE)
        assertEquals(33, report.landmarks.size)
    }

    @Test
    fun `recordings that do not pair frame by frame are refused`() {
        val desktop = recording(List(5) { arms(elbowDeg = 100.0) })

        val fewerFrames = assertThrows<IllegalArgumentException> {
            PoseComparison.compare(desktop, recording(List(4) { arms(elbowDeg = 100.0) }), passThrough)
        }
        val otherSize = assertThrows<IllegalArgumentException> {
            PoseComparison.compare(desktop, recording(List(5) { arms(elbowDeg = 100.0) }, width = 480), passThrough)
        }

        assertTrue("4" in fewerFrames.message!! && "5" in fewerFrames.message!!, fewerFrames.message)
        assertTrue("480×640" in otherSize.message!!, otherSize.message)
    }

    private companion object {
        /** Landmarks are floats, so an angle built from them is exact only to a few thousandths of a degree. */
        const val ANGLE_TOLERANCE_DEG = 1e-3

        /** A float coordinate times the frame's size. */
        const val PIXEL_TOLERANCE = 1e-3
    }
}
