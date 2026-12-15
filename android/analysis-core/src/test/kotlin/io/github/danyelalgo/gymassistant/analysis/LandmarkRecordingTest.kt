package io.github.danyelalgo.gymassistant.analysis

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class LandmarkRecordingTest {

    @Test
    fun `a recording written and read back is the same recording`() {
        val recording = LandmarkRecording(
            header = appHeader,
            frames = listOf(
                RecordedFrame(timestampMs = 1_000, landmarks = null, framingValid = false, primaryAngle = null),
                RecordedFrame(timestampMs = 1_033, landmarks = pose(1_033).landmarks, framingValid = false, primaryAngle = null),
                RecordedFrame(
                    timestampMs = 1_067,
                    landmarks = pose(1_067, at = mapOf(BodyPoint.WRIST to (0.7123456f to 0.4000001f))).landmarks
                        .mapIndexed { i, it -> it.copy(z = -0.00001234f * i) },
                    framingValid = true,
                    primaryAngle = 91.23456789012345,
                ),
            ),
        )

        assertEquals(recording, readBack(recording))
    }

    @Test
    fun `columns and header keys added by later versions are ignored, wherever they appear`() {
        val text = """
            # format_version=1
            # source=app
            # camera_position=side
            # participant_code=P07
            # exercise=LAT_PULLDOWN
            # measured_side=right
            # rules_version=0.2.0
            # model_variant=LITE
            # app_version=1.1.0+3
            # session_id=42
            # image_width=480
            # image_height=640
            # fps=30.0
            # beep_timestamp_ms=
            phase,timestamp_ms,framing_valid,primary_angle,${landmarkColumns()},repetition
            START,5000,true,175.5,${List(132) { "0.5" }.joinToString(",")},0
            ,5033,false,,${List(132) { "" }.joinToString(",")},
        """.trimIndent()

        val recording = LandmarkRecordingFormat.read(text.reader())

        assertEquals(Side.RIGHT, recording.header.measuredSide)
        assertEquals(ModelVariant.LITE, recording.header.modelVariant)
        assertNull(recording.header.beepTimestampMs)
        assertEquals(
            listOf(
                RecordedFrame(5_000, List(33) { BodyLandmark(0.5f, 0.5f, 0.5f, 0.5f) }, framingValid = true, primaryAngle = 175.5),
                RecordedFrame(5_033, landmarks = null, framingValid = false, primaryAngle = null),
            ),
            recording.frames,
        )
    }

    @Test
    fun `a recording the analysis has not seen yet has no framing, side or rules version`() {
        val text = """
            # format_version=1
            # source=video
            # camera_position=oblique
            # participant_code=DEV
            # exercise=LAT_PULLDOWN
            # model_variant=FULL
            # app_version=1.0.0+1
            # image_width=360
            # image_height=640
            # fps=30.0
            timestamp_ms,${landmarkColumns()}
            0,${List(132) { "0.25" }.joinToString(",")}
        """.trimIndent()

        val recording = LandmarkRecordingFormat.read(text.reader())

        assertEquals(RecordingSource.VIDEO, recording.header.source)
        assertEquals(CameraPosition.OBLIQUE, recording.header.cameraPosition)
        assertNull(recording.header.measuredSide)
        assertNull(recording.header.rulesVersion)
        assertEquals(RecordedFrame(0, List(33) { BodyLandmark(0.25f, 0.25f, 0.25f, 0.25f) }, null, null), recording.frames.single())
    }

    @Test
    fun `each body point's landmark is named after its side and body point in the columns`() {
        for (point in BodyPoint.entries - BodyPoint.NOSE) {
            for (side in Side.entries) {
                assertEquals("${side.code}_${point.code}", LandmarkRecordingFormat.LANDMARK_NAMES[point.landmarkIndex(side)])
            }
        }
    }

    @Test
    fun `the nose's single landmark serves either side`() {
        for (side in Side.entries) {
            assertEquals("nose", LandmarkRecordingFormat.LANDMARK_NAMES[BodyPoint.NOSE.landmarkIndex(side)])
        }
    }

    @Test
    fun `a file of another format version is refused`() {
        val text = "# format_version=2\ntimestamp_ms\n"

        val error = assertThrows<InvalidRecordingException> { LandmarkRecordingFormat.read(text.reader()) }
        assertTrue("version 2" in error.message!!, error.message)
    }

    /** The landmark columns, spelled out from MediaPipe's landmark names. */
    private fun landmarkColumns(): String = listOf(
        "nose", "left_eye_inner", "left_eye", "left_eye_outer", "right_eye_inner", "right_eye", "right_eye_outer",
        "left_ear", "right_ear", "mouth_left", "mouth_right", "left_shoulder", "right_shoulder", "left_elbow",
        "right_elbow", "left_wrist", "right_wrist", "left_pinky", "right_pinky", "left_index", "right_index",
        "left_thumb", "right_thumb", "left_hip", "right_hip", "left_knee", "right_knee", "left_ankle", "right_ankle",
        "left_heel", "right_heel", "left_foot_index", "right_foot_index",
    ).joinToString(",") { "${it}_x,${it}_y,${it}_z,${it}_visibility" }

    private fun readBack(recording: LandmarkRecording): LandmarkRecording =
        LandmarkRecordingFormat.read(StringBuilder().also { LandmarkRecordingFormat.write(recording, it) }.toString().reader())

    private val appHeader = RecordingHeader(
        source = RecordingSource.APP,
        cameraPosition = CameraPosition.SIDE,
        participantCode = "P07",
        exercise = Exercise.LAT_PULLDOWN,
        measuredSide = Side.LEFT,
        rulesVersion = "0.1.0",
        modelVariant = ModelVariant.FULL,
        appVersion = "1.0.0+1",
        imageWidth = 480,
        imageHeight = 640,
        fps = 29.5,
        beepTimestampMs = 1_000,
    )
}
