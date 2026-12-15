package io.github.danyelalgo.gymassistant.analysis.tools

import io.github.danyelalgo.gymassistant.analysis.LandmarkRecording
import io.github.danyelalgo.gymassistant.analysis.RecordingSource
import io.github.danyelalgo.gymassistant.analysis.devicecheck.recording
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class SetFrameRateTest {

    @Test
    fun `a set analysed every 50 ms for 10 s has a set frame rate of 20 and no second below 15`() {
        val rate = SetFrameRate.of(set((0..10_000L step 50).toList()))

        assertEquals(201, rate.frames)
        assertEquals(10_000L, rate.spanMs)
        assertEquals(20.0, rate.framesPerSecond, TOLERANCE)
        assertEquals(10, rate.wholeSeconds)
        assertEquals(0, rate.secondsBelowTarget)
        assertTrue(rate.meetsTarget)
    }

    @Test
    fun `a set that drops to 10 frames a second after 4 s misses the target, with its six slow seconds reported`() {
        // 20 fps for seconds 0–3, then 10 fps for seconds 4–9: 80 + 61 frames over 10 s.
        val fast = (0 until 4_000L step 50).toList()
        val slow = (4_000..10_000L step 100).toList()

        val rate = SetFrameRate.of(set(fast + slow))

        assertEquals(141, rate.frames)
        assertEquals(14.0, rate.framesPerSecond, TOLERANCE)
        assertEquals(10, rate.wholeSeconds)
        assertEquals(6, rate.secondsBelowTarget)
        assertFalse(rate.meetsTarget)
    }

    @Test
    fun `the last, partial second is not judged, so a set ending 500 ms into one has no slow second`() {
        val rate = SetFrameRate.of(set((0..2_500L step 50).toList()))

        assertEquals(2, rate.wholeSeconds)
        assertEquals(0, rate.secondsBelowTarget)
        assertEquals(20.0, rate.framesPerSecond, TOLERANCE)
    }

    @Test
    fun `the mean decides alone, so a set at exactly 15 frames a second meets the target even with a slow second`() {
        // 16 frames in second 0, 14 in second 1, 15 in second 2, then the frame closing the span.
        val timestamps = (0 until 16).map { it * 62L } + (0 until 14).map { 1_000 + it * 71L } +
            (0 until 15).map { 2_000 + it * 66L } + 3_000L

        val rate = SetFrameRate.of(set(timestamps))

        assertEquals(15.0, rate.framesPerSecond, TOLERANCE)
        assertEquals(1, rate.secondsBelowTarget)
        assertTrue(rate.meetsTarget)
    }

    @Test
    fun `a set with fewer than two frames has no duration and is refused`() {
        val error = assertThrows<IllegalArgumentException> { SetFrameRate.of(set(listOf(1_000L))) }

        assertTrue("1 frame" in error.message!!, error.message)
    }

    /** A research-build recording with one frame, without a person, at each of [timestampsMs]. */
    private fun set(timestampsMs: List<Long>): LandmarkRecording {
        val base = recording(List(timestampsMs.size) { null }, source = RecordingSource.APP)
        return base.copy(frames = base.frames.zip(timestampsMs) { frame, at -> frame.copy(timestampMs = at) })
    }

    private companion object {
        const val TOLERANCE = 1e-9
    }
}
