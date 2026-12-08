package io.github.danyelalgo.gymassistant.analysis.devicecheck

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class VideoFramePlanTest {

    @Test
    fun `a portrait phone video, stored landscape with a rotation, is analysed upright at the desktop tool's size`() {
        val track = VideoTrack(storedWidth = 1920, storedHeight = 1080, rotationDegrees = 90, frameCount = 3)

        val plan = VideoFramePlan.against(reference(frames = 3, width = 360, height = 640), track)

        assertEquals(1080 to 1920, plan.uprightWidth to plan.uprightHeight)
        assertEquals(360 to 640, plan.analysisWidth to plan.analysisHeight)
    }

    @Test
    fun `each video frame takes the timestamp of the desktop frame with the same index`() {
        val plan = VideoFramePlan.against(reference(frames = 4), VideoTrack(360, 640, rotationDegrees = 0, frameCount = 4))

        assertEquals(listOf(0L, 33L, 67L, 100L), plan.timestampsMs)
    }

    @Test
    fun `a decoded frame is turned by the stored rotation unless the decoder already turned it`() {
        val plan = VideoFramePlan.against(reference(frames = 1), VideoTrack(1920, 1080, rotationDegrees = 90, frameCount = 1))

        assertEquals(90, plan.rotationFor(decodedWidth = 1920, decodedHeight = 1080))
        assertEquals(0, plan.rotationFor(decodedWidth = 1080, decodedHeight = 1920))
        assertThrows<IllegalStateException> { plan.rotationFor(decodedWidth = 640, decodedHeight = 480) }
    }

    @Test
    fun `a video with other frames than the desktop recording is refused`() {
        val error = assertThrows<IllegalArgumentException> {
            VideoFramePlan.against(reference(frames = 4), VideoTrack(360, 640, rotationDegrees = 0, frameCount = 5))
        }

        assertTrue("5 frames" in error.message!! && "4" in error.message!!, error.message)
    }

    @Test
    fun `a video that is not analysed at the desktop recording's size is refused`() {
        val error = assertThrows<IllegalArgumentException> {
            VideoFramePlan.against(reference(frames = 2, width = 480, height = 640), VideoTrack(1920, 1080, rotationDegrees = 90, frameCount = 2))
        }

        assertTrue("360×640" in error.message!! && "480×640" in error.message!!, error.message)
    }
}
