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
import io.github.danyelalgo.gymassistant.analysis.Phase.IDLE
import io.github.danyelalgo.gymassistant.analysis.Phase.OUTWARD
import io.github.danyelalgo.gymassistant.analysis.Phase.RETURN
import io.github.danyelalgo.gymassistant.analysis.Phase.START
import io.github.danyelalgo.gymassistant.analysis.Phase.TURNAROUND
import io.github.danyelalgo.gymassistant.analysis.PoseAnalyzer
import io.github.danyelalgo.gymassistant.analysis.RecordedFrame
import io.github.danyelalgo.gymassistant.analysis.RecordingHeader
import io.github.danyelalgo.gymassistant.analysis.RecordingSource
import io.github.danyelalgo.gymassistant.analysis.TorsoSwingRule
import io.github.danyelalgo.gymassistant.analysis.analyzedWith
import io.github.danyelalgo.gymassistant.analysis.config
import io.github.danyelalgo.gymassistant.analysis.latPulldownPose
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

/** A set's repetitions and their errors, read back from the phases and errors a recording holds. */
class SetRepetitionsTest {

    @Test
    fun `each error belongs to the repetition in progress, the frame that closes it included`() {
        val set = SetRepetitions.of(
            recording(
                frame(1_000, IDLE),
                frame(1_100, START),
                frame(1_200, OUTWARD), // repetition 1 begins
                frame(1_300, TURNAROUND, ErrorCode.LPD_BEHIND_NECK),
                frame(1_400, RETURN),
                frame(1_500, START, ErrorCode.LPD_TORSO_SWING), // closes it, and the torso swing is judged on it
                frame(1_600, START),
                frame(1_700, TURNAROUND), // repetition 2 begins: one frame from the band past the limit
                frame(1_800, RETURN, ErrorCode.LPD_TORSO_SWING),
                frame(1_900, RETURN, ErrorCode.LPD_BEHIND_NECK),
                frame(2_000, START),
            ),
            minRepetitionMs = 0,
        )

        assertEquals(
            listOf(
                RecordedRepetition(number = 1, startMs = 200, durationMs = 300, errors = listOf(ErrorCode.LPD_BEHIND_NECK, ErrorCode.LPD_TORSO_SWING)),
                RecordedRepetition(number = 2, startMs = 700, durationMs = 300, errors = listOf(ErrorCode.LPD_TORSO_SWING, ErrorCode.LPD_BEHIND_NECK)),
            ),
            set.repetitions,
        )
        assertEquals(0, set.partialRanges)
        assertEquals(0, set.discarded)
        assertEquals(emptyList<ErrorCode>(), set.uncountedErrors)
    }

    @Test
    fun `an error confirmed twice in one repetition counts once`() {
        val set = SetRepetitions.of(
            recording(
                frame(0, START),
                frame(100, OUTWARD),
                frame(200, TURNAROUND, ErrorCode.LPD_BEHIND_NECK),
                frame(300, TURNAROUND),
                frame(400, TURNAROUND, ErrorCode.LPD_BEHIND_NECK),
                frame(500, RETURN),
                frame(600, START),
            ),
            minRepetitionMs = 0,
        )

        assertEquals(listOf(ErrorCode.LPD_BEHIND_NECK), set.repetitions.single().errors)
    }

    @Test
    fun `partial ranges and repetitions cut by a long framing loss are not counted, and neither are their errors`() {
        val set = SetRepetitions.of(
            recording(
                frame(0, START, ErrorCode.LPD_BEHIND_NECK), // between repetitions
                frame(100, OUTWARD, ErrorCode.LPD_TORSO_SWING),
                frame(200, START), // back in the band without reaching the limit
                frame(300, OUTWARD),
                frame(400, TURNAROUND, ErrorCode.LPD_BEHIND_NECK),
                frame(500, IDLE), // framing lost for too long
                frame(600, START),
                frame(700, OUTWARD),
                frame(800, TURNAROUND),
                frame(900, RETURN),
                frame(1_000, START),
            ),
            minRepetitionMs = 0,
        )

        assertEquals(listOf(RecordedRepetition(number = 1, startMs = 700, durationMs = 300, errors = emptyList())), set.repetitions)
        assertEquals(1, set.partialRanges)
        assertEquals(1, set.discarded)
        assertEquals(listOf(ErrorCode.LPD_BEHIND_NECK, ErrorCode.LPD_TORSO_SWING, ErrorCode.LPD_BEHIND_NECK), set.uncountedErrors)
    }

    @Test
    fun `a repetition back in the start band sooner than the minimum duration is not counted, and neither are its errors`() {
        val set = SetRepetitions.of(
            recording(
                frame(0, START),
                frame(100, OUTWARD), // repetition 1 begins
                frame(300, TURNAROUND),
                frame(600, RETURN),
                frame(800, START), // 700 ms: counts
                frame(900, OUTWARD), // standing up
                frame(1_000, TURNAROUND, ErrorCode.LPD_BEHIND_NECK),
                frame(1_100, RETURN),
                frame(1_200, START), // 300 ms: too short
                frame(1_300, OUTWARD), // repetition 2 begins
                frame(1_400, TURNAROUND),
                frame(1_600, RETURN),
                frame(1_700, START), // 400 ms, exactly the minimum: counts
            ),
            minRepetitionMs = 400,
        )

        assertEquals(
            listOf(
                RecordedRepetition(number = 1, startMs = 100, durationMs = 700, errors = emptyList()),
                RecordedRepetition(number = 2, startMs = 1_300, durationMs = 400, errors = emptyList()),
            ),
            set.repetitions,
        )
        assertEquals(1, set.tooShort)
        assertEquals(0, set.partialRanges)
        assertEquals(listOf(ErrorCode.LPD_BEHIND_NECK), set.uncountedErrors)
    }

    @Test
    fun `a set's correct share and each error's share are over its counted repetitions`() {
        val set = SetRepetitions(
            repetitions = listOf(
                RecordedRepetition(1, 0, 100, emptyList()),
                RecordedRepetition(2, 0, 100, listOf(ErrorCode.LPD_TORSO_SWING)),
                RecordedRepetition(3, 0, 100, listOf(ErrorCode.LPD_BEHIND_NECK, ErrorCode.LPD_TORSO_SWING)),
                RecordedRepetition(4, 0, 100, emptyList()),
            ),
            partialRanges = 0,
            discarded = 0,
            tooShort = 0,
            uncountedErrors = emptyList(),
        )

        assertEquals(2, set.correct)
        assertEquals(mapOf(ErrorCode.LPD_TORSO_SWING to 2, ErrorCode.LPD_BEHIND_NECK to 1), set.repetitionsWith)
    }

    @Test
    fun `the repetitions read back from an analysed recording are those the core counted`() {
        val config = config(Exercise.LAT_PULLDOWN).copy(
            minRepetitionMs = 400,
            requiredPoints = listOf(BodyPoint.SHOULDER, BodyPoint.ELBOW, BodyPoint.WRIST, BodyPoint.EAR, BodyPoint.NOSE, BodyPoint.HIP),
            minValidFramingMs = 0,
            filter = OneEuroParameters(minCutoffHz = 1e9, beta = 0.0, dCutoffHz = 1.0),
            rules = listOf(
                BarBehindNeckRule(priority = 1, phases = setOf(Phase.TURNAROUND), persistenceMs = 200, wristBehindEar = 0.0),
                TorsoSwingRule(priority = 2, phases = setOf(Phase.OUTWARD, Phase.TURNAROUND, Phase.RETURN), maxLean = 30.0, maxLeanChange = 5.5),
            ),
        )
        // Three pulls, 50 ms a frame: clean; the wrist behind the ear at the bottom; leaning 40°, past
        // the 30° allowed. Then standing up: a 300 ms dip past the limit, leaning 40°, too short to count.
        val poses = buildList {
            var t = 0L
            fun hold(elbow: Double, frames: Int, behind: Double = -0.3, lean: Double = 0.0) =
                repeat(frames) { add(latPulldownPose(t, elbow, behind, lean)); t += 50 }
            fun pull(behind: Double = -0.3, lean: Double = 0.0) {
                hold(171.0, 10)
                for (elbow in 166 downTo 66 step 5) hold(elbow.toDouble(), 1, lean = lean)
                hold(61.0, 10, behind, lean)
                for (elbow in 66..166 step 5) hold(elbow.toDouble(), 1, lean = lean)
            }
            pull()
            pull(behind = 0.1)
            pull(lean = 40.0)
            hold(171.0, 10)
            for (elbow in listOf(112.0, 105.0, 105.0, 112.0, 118.0, 124.0, 130.0)) hold(elbow, 1, lean = 40.0)
            hold(171.0, 10)
        }
        val analyzer = PoseAnalyzer(config).apply { startSet() }
        val counted = poses.mapNotNull { analyzer.analyze(it).repetition }
        val raw = LandmarkRecording(header, poses.map { RecordedFrame(it.timestampMs, it.landmarks, null, null) })

        val read = SetRepetitions.of(raw.analyzedWith(config), minRepetitionMs = 400)

        assertEquals(
            listOf(emptyList(), listOf(ErrorCode.LPD_BEHIND_NECK), listOf(ErrorCode.LPD_TORSO_SWING)),
            counted.map { repetition -> repetition.errors.map { it.errorCode } },
        )
        assertEquals(
            counted.map { Triple(it.number, it.durationMs, it.errors.map { error -> error.errorCode }) },
            read.repetitions.map { Triple(it.number, it.durationMs, it.errors) },
        )
        assertEquals(1, read.tooShort)
    }

    @Test
    fun `a recording without phases, not analysed or made before SCRUM-70, is refused`() {
        val notAnalysed = LandmarkRecording(header, listOf(RecordedFrame(0, null, null, null), RecordedFrame(100, null, null, null)))

        assertThrows<IllegalArgumentException> { SetRepetitions.of(notAnalysed, minRepetitionMs = 0) }
    }

    private fun frame(t: Long, phase: Phase, vararg errors: ErrorCode) =
        RecordedFrame(t, landmarks = null, framingValid = true, primaryAngle = null, phase = phase, confirmedErrors = errors.toList())

    private fun recording(vararg frames: RecordedFrame) = LandmarkRecording(header, frames.toList())

    private val header = RecordingHeader(
        source = RecordingSource.APP,
        cameraPosition = CameraPosition.SIDE,
        participantCode = "DEV",
        exercise = Exercise.LAT_PULLDOWN,
        measuredSide = null,
        rulesVersion = "0.3.0",
        modelVariant = ModelVariant.LITE,
        appVersion = "1.0.0+1",
        imageWidth = FRAME_WIDTH,
        imageHeight = FRAME_HEIGHT,
        fps = 30.0,
        beepTimestampMs = null,
        silentMode = false,
    )
}
