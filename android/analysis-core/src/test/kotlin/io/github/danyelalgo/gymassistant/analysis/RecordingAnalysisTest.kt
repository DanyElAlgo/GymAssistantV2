package io.github.danyelalgo.gymassistant.analysis

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Filling a recording the analysis has not seen (the video tool's first step) with what the core finds. */
class RecordingAnalysisTest {

    @Test
    fun `the analysis fills framing, primary angle, measured side and rules version, and keeps the landmarks`() {
        // Nobody for 300 ms, then the left side is clearer from 400 ms, so framing is valid from 2 400 ms.
        val frames = everyTenthOfASecond(0L..3_000L) { t -> if (t < 400) null else pose(t, left = 0.9f, right = 0.6f) }
            .mapIndexed { i, pose -> RecordedFrame(i * 100L, pose?.landmarks, framingValid = null, primaryAngle = null) }
        val raw = LandmarkRecording(videoHeader, frames)

        val analyzed = raw.analyzedWith(config(Exercise.LAT_PULLDOWN))

        assertEquals(videoHeader.copy(measuredSide = Side.LEFT, rulesVersion = "0.2.0"), analyzed.header)
        assertEquals(frames.map { it.landmarks }, analyzed.frames.map { it.landmarks })
        assertEquals(frames.map { it.timestampMs }, analyzed.frames.map { it.timestampMs })
        assertEquals(List(24) { false } + List(7) { true }, analyzed.frames.map { it.framingValid })
        analyzed.frames.take(24).forEach { assertNull(it.primaryAngle) }
        analyzed.frames.drop(24).forEach { assertEquals(180.0, it.primaryAngle!!, 1e-6) }
    }

    @Test
    fun `the whole recording is one set, so losing framing keeps the measured side`() {
        // Left is clearer until framing is lost at 2 500 ms; after that, only the right side is seen.
        val poses = everyTenthOfASecond(0L..2_400L) { t -> pose(t, left = 0.9f, right = 0.6f) } +
            everyTenthOfASecond(2_500L..6_000L) { t -> pose(t, left = 0.1f, right = 0.9f) }
        val raw = LandmarkRecording(videoHeader, poses.map { RecordedFrame(it!!.timestampMs, it.landmarks, null, null) })

        val analyzed = raw.analyzedWith(config(Exercise.LAT_PULLDOWN))

        assertEquals(Side.LEFT, analyzed.header.measuredSide)
        analyzed.frames.drop(25).forEach { assertEquals(false, it.framingValid) }
    }

    @Test
    fun `the analysis fills each frame's phase and the errors it confirmed, and keeps the world landmarks`() {
        val behindNeck = BarBehindNeckRule(priority = 1, phases = setOf(Phase.TURNAROUND), persistenceMs = 200, wristBehindEar = 0.0)
        val config = config(Exercise.LAT_PULLDOWN).copy(
            requiredPoints = listOf(BodyPoint.SHOULDER, BodyPoint.ELBOW, BodyPoint.WRIST, BodyPoint.EAR, BodyPoint.NOSE, BodyPoint.HIP),
            rules = listOf(behindNeck),
        )
        // One pull, 2° a frame so no frame crosses two thresholds: arms up until framing is valid,
        // down to 61° and held there with the wrist behind the ear, then up again.
        val poses = everyTenthOfASecond(0L..2_900L) { t -> latPulldownPose(t, elbow = 171.0) } +
            everyTenthOfASecond(3_000L..8_400L) { t -> latPulldownPose(t, elbow = maxOf(61.0, 171.0 - (t - 2_900) / 50.0), wristBehindEar = 0.1) } +
            everyTenthOfASecond(8_500L..14_000L) { t -> latPulldownPose(t, elbow = minOf(171.0, 61.0 + (t - 8_400) / 50.0)) }
        val world = List(33) { i -> WorldLandmark(0.01f * i, -0.02f * i, 0.005f) }
        val raw = LandmarkRecording(videoHeader, poses.map { RecordedFrame(it!!.timestampMs, it.landmarks, null, null, worldLandmarks = world) })

        val frames = raw.analyzedWith(config).frames

        assertEquals(
            listOf(Phase.IDLE, Phase.START, Phase.OUTWARD, Phase.TURNAROUND, Phase.RETURN, Phase.START),
            frames.map { it.phase }.fold(emptyList<Phase?>()) { phases, phase -> if (phases.lastOrNull() == phase) phases else phases + phase },
        )
        val confirming = frames.filter { it.confirmedErrors.isNotEmpty() }
        assertEquals(listOf(listOf(ErrorCode.LPD_BEHIND_NECK)), confirming.map { it.confirmedErrors })
        assertEquals(Phase.TURNAROUND, confirming.single().phase)
        assertTrue(frames.all { it.worldLandmarks == world })
    }

    @Test
    fun `a recording in which framing never becomes valid has no measured side`() {
        val raw = LandmarkRecording(videoHeader, List(50) { i -> RecordedFrame(i * 100L, null, null, null) })

        val analyzed = raw.analyzedWith(config(Exercise.LAT_PULLDOWN))

        assertNull(analyzed.header.measuredSide)
        analyzed.frames.forEach { assertEquals(false, it.framingValid) }
    }

    private val videoHeader = RecordingHeader(
        source = RecordingSource.VIDEO,
        cameraPosition = CameraPosition.SIDE,
        participantCode = "DEV",
        exercise = Exercise.LAT_PULLDOWN,
        measuredSide = null,
        rulesVersion = null,
        modelVariant = ModelVariant.FULL,
        appVersion = "1.0.0+1",
        imageWidth = FRAME_WIDTH,
        imageHeight = FRAME_HEIGHT,
        fps = 10.0,
        beepTimestampMs = null,
        silentMode = null,
    )
}
