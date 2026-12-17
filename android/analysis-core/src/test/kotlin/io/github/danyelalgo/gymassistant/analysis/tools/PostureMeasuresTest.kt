package io.github.danyelalgo.gymassistant.analysis.tools

import io.github.danyelalgo.gymassistant.analysis.BarBehindNeckRule
import io.github.danyelalgo.gymassistant.analysis.BodyPoint
import io.github.danyelalgo.gymassistant.analysis.CameraPosition
import io.github.danyelalgo.gymassistant.analysis.ErrorCode
import io.github.danyelalgo.gymassistant.analysis.Exercise
import io.github.danyelalgo.gymassistant.analysis.FRAME_HEIGHT
import io.github.danyelalgo.gymassistant.analysis.FRAME_WIDTH
import io.github.danyelalgo.gymassistant.analysis.LandmarkRecording
import io.github.danyelalgo.gymassistant.analysis.ModelVariant
import io.github.danyelalgo.gymassistant.analysis.OneEuroParameters
import io.github.danyelalgo.gymassistant.analysis.Phase
import io.github.danyelalgo.gymassistant.analysis.RecordedFrame
import io.github.danyelalgo.gymassistant.analysis.RecordingHeader
import io.github.danyelalgo.gymassistant.analysis.RecordingSource
import io.github.danyelalgo.gymassistant.analysis.TorsoSwingRule
import io.github.danyelalgo.gymassistant.analysis.config
import io.github.danyelalgo.gymassistant.analysis.latPulldownPose
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * What the posture measures report for a synthetic recording of two pulls whose wrist and lean
 * are drawn at known values (SCRUM-68). Smoothing is off, so the measures are those values.
 */
class PostureMeasuresTest {

    @Test
    fun `each pull reports how far and how long the wrist goes behind the ear at the turnaround, its lean range, and its errors`() {
        val frames = Frames()
        frames.hold(171.0, 200)
        // First pull: leaning back a steady 20°, the wrist 0.1 trunk lengths behind the ear for 8 frames at the turnaround.
        frames.lean = -20.0
        frames.moveTo(171.0, 61.0)
        frames.wristBehindEar = 0.1
        frames.hold(61.0, 400)
        frames.wristBehindEar = -0.3
        frames.moveTo(61.0, 171.0)
        // Second pull: the wrist 0.3 in front of the ear, the trunk leaning 8° forward at the turnaround only.
        frames.lean = 0.0
        frames.moveTo(171.0, 61.0)
        frames.lean = 8.0
        frames.hold(61.0, 400)
        frames.lean = 0.0
        frames.moveTo(61.0, 171.0)

        val measures = PostureMeasures.of(frames.recording(), latPulldown)

        assertEquals(2, measures.size)
        val (first, second) = measures
        assertEquals(1, first.number)
        assertEquals(0.1, first.mostWristBehindEar!!, TOLERANCE)
        assertEquals(350L, first.longestBehindEarMs)
        assertEquals(-20.0, first.leastLean, TOLERANCE)
        assertEquals(-20.0, first.mostLean, TOLERANCE)
        assertEquals(listOf(ErrorCode.LPD_BEHIND_NECK), first.errors)
        assertEquals(2, second.number)
        assertEquals(-0.3, second.mostWristBehindEar!!, TOLERANCE)
        assertEquals(0L, second.longestBehindEarMs)
        assertEquals(0.0, second.leastLean, TOLERANCE)
        assertEquals(8.0, second.mostLean, TOLERANCE)
        assertEquals(8.0, second.leanChange, TOLERANCE)
        assertEquals(listOf(ErrorCode.LPD_TORSO_SWING), second.errors)
    }

    private val latPulldown = config(Exercise.LAT_PULLDOWN).copy(
        requiredPoints = listOf(BodyPoint.SHOULDER, BodyPoint.ELBOW, BodyPoint.WRIST, BodyPoint.EAR, BodyPoint.NOSE, BodyPoint.HIP),
        minValidFramingMs = 0,
        filter = OneEuroParameters(minCutoffHz = 1e9, beta = 0.0, dCutoffHz = 1.0),
        rules = listOf(
            BarBehindNeckRule(priority = 1, phases = setOf(Phase.TURNAROUND), persistenceMs = 200, wristBehindEar = 0.0),
            TorsoSwingRule(priority = 2, phases = setOf(Phase.OUTWARD, Phase.TURNAROUND, Phase.RETURN), maxLean = 30.0, maxLeanChange = 5.5),
        ),
    )

    /** Lat pulldown frames 50 ms apart, drawn with the current [wristBehindEar] and [lean]. */
    private class Frames {
        var wristBehindEar = -0.3
        var lean = 0.0
        private val frames = mutableListOf<RecordedFrame>()

        fun frame(elbow: Double) {
            val t = frames.size * 50L
            frames += RecordedFrame(t, latPulldownPose(t, elbow, wristBehindEar, lean).landmarks, framingValid = null, primaryAngle = null)
        }

        fun hold(elbow: Double, ms: Long) = repeat((ms / 50).toInt()) { frame(elbow) }

        /** Frames 5° apart after [from] up to [to], which the last one is. */
        fun moveTo(from: Double, to: Double) {
            val step = if (to > from) 5.0 else -5.0
            var elbow = from + step
            while (if (step > 0) elbow < to else elbow > to) {
                frame(elbow)
                elbow += step
            }
            frame(to)
        }

        fun recording() = LandmarkRecording(
            RecordingHeader(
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
                fps = 20.0,
                beepTimestampMs = null,
                silentMode = null,
            ),
            frames,
        )
    }

    private companion object {
        const val TOLERANCE = 1e-3
    }
}
