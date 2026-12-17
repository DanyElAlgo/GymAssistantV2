package io.github.danyelalgo.gymassistant.analysis

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class LandmarkRecordingTest {

    @Test
    fun `a set written and read back in format 2 is the same set`() {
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
    fun `the phase, the errors confirmed on the frame and the world landmarks are written and read back`() {
        val world = List(33) { i -> WorldLandmark(x = 0.012345678f * i, y = -0.5f + 0.01f * i, z = -0.00001234f * i) }
        val recording = LandmarkRecording(
            header = appHeader.copy(silentMode = true),
            frames = listOf(
                RecordedFrame(1_000, landmarks = null, framingValid = false, primaryAngle = null, phase = Phase.IDLE),
                RecordedFrame(
                    1_033,
                    pose(1_033).landmarks,
                    framingValid = true,
                    primaryAngle = 95.5,
                    worldLandmarks = world,
                    phase = Phase.TURNAROUND,
                    confirmedErrors = listOf(ErrorCode.LPD_BEHIND_NECK, ErrorCode.LPD_TORSO_SWING),
                ),
                RecordedFrame(
                    1_067,
                    pose(1_067).landmarks,
                    framingValid = true,
                    primaryAngle = 120.0,
                    worldLandmarks = world,
                    phase = Phase.RETURN,
                    confirmedErrors = listOf(ErrorCode.LPD_TORSO_SWING),
                ),
            ),
        )

        assertEquals(recording, readBack(recording))
    }

    @Test
    fun `a recording outside a workout session, as the video tool's, has no silent mode`() {
        val recording = LandmarkRecording(appHeader.copy(source = RecordingSource.VIDEO, silentMode = null), emptyList())

        assertNull(readBack(recording).header.silentMode)
        assertEquals(false, readBack(LandmarkRecording(appHeader.copy(silentMode = false), emptyList())).header.silentMode)
    }

    /**
     * `recordings/before-scrum-70/side_idle.csv.gz` is the first 90 frames of the `side_idle`
     * fixture as it was committed just before SCRUM-70 (Lite at 270×480, analysed with rules
     * 0.3.0): the format F1 defined, without a phase, confirmed errors, world landmarks or silent
     * mode.
     */
    @Test
    fun `a recording made before SCRUM-70 still reads, without phase, confirmed errors, world landmarks or silent mode`() {
        val recording = readRecording("before-scrum-70/side_idle.csv.gz")

        assertEquals(RecordingKind.SET, recording.header.kind)
        assertEquals(CameraLens.FRONT, recording.header.cameraLens)
        assertEquals(Exercise.LAT_PULLDOWN, recording.header.exercise)
        assertEquals(Side.RIGHT, recording.header.measuredSide)
        assertEquals("0.3.0", recording.header.rulesVersion)
        assertNull(recording.header.silentMode)
        assertEquals(90, recording.frames.size)
        assertEquals(30, recording.frames.count { it.framingValid == true })
        assertTrue(recording.frames.all { it.landmarks != null && it.worldLandmarks == null })
        assertTrue(recording.frames.all { it.phase == null && it.confirmedErrors.isEmpty() })
        assertNull(recording.frames.first().pose(recording.header)!!.worldLandmarks)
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
            heart_rate,timestamp_ms,framing_valid,primary_angle,${landmarkColumns()},repetition
            92,5000,true,175.5,${List(132) { "0.5" }.joinToString(",")},0
            ,5033,false,,${List(132) { "" }.joinToString(",")},
        """.trimIndent()

        val recording = LandmarkRecordingFormat.read(text.reader())

        assertEquals(RecordingKind.SET, recording.header.kind)
        assertEquals(CameraLens.FRONT, recording.header.cameraLens)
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
    fun `a file of a format version other than 1 or 2 is refused`() {
        val text = "# format_version=3\ntimestamp_ms\n"

        val error = assertThrows<InvalidRecordingException> { LandmarkRecordingFormat.read(text.reader()) }
        assertTrue("version 3" in error.message!!, error.message)
    }

    @Test
    fun `a set is written in format 2, as a set from the front camera, with no trial keys and empty trial columns`() {
        val recording = LandmarkRecording(appHeader, listOf(RecordedFrame(1_000, pose(1_000).landmarks, framingValid = true, primaryAngle = 90.0)))

        val lines = written(recording).lines()

        val header = lines.takeWhile { it.startsWith("#") }
        assertEquals("# format_version=2", header.first())
        assertTrue("# kind=set" in header, header.toString())
        assertTrue("# camera_lens=front" in header, header.toString())
        assertTrue("# exercise=LAT_PULLDOWN" in header, header.toString())
        assertTrue(header.none { it.startsWith("# rom_movement") }, header.toString())
        listOf("trial_result", "trial_angle", "goniometer_angle").forEach { assertTrue("# $it=" in header, header.toString()) }
        val columns = lines[header.size].split(',')
        val row = lines[header.size + 1].split(',')
        assertEquals(columns.size, row.size)
        listOf("clinical_angle", "trial_state", "pitch_deg", "roll_deg").forEach { assertEquals("", row[columns.indexOf(it)], it) }
        assertEquals("90.0", row[columns.indexOf("primary_angle")])
    }

    @Test
    fun `a recording that is not a set from the front camera cannot be written in format 1`() {
        val rear = LandmarkRecording(appHeader.copy(cameraLens = CameraLens.REAR), emptyList())

        assertThrows<IllegalArgumentException> { written(rear, formatVersion = 1) }
        assertThrows<IllegalArgumentException> { written(LandmarkRecording(trialHeader, emptyList()), formatVersion = 1) }
        assertThrows<IllegalArgumentException> { written(LandmarkRecording(appHeader, emptyList()), formatVersion = 3) }
    }

    @Test
    fun `a set written in format 1 reads back the same, without the keys and columns format 2 added`() {
        val recording = LandmarkRecording(
            appHeader.copy(source = RecordingSource.VIDEO, beepTimestampMs = null, silentMode = null),
            listOf(RecordedFrame(0, pose(0).landmarks, framingValid = true, primaryAngle = 90.0, phase = Phase.START)),
        )

        val text = written(recording, formatVersion = 1)

        assertTrue(text.startsWith("# format_version=1\n"), text.take(40))
        listOf("kind", "camera_lens", "rom_movement", "trial_result", "trial_angle", "goniometer_angle", "clinical_angle", "trial_state", "pitch_deg", "roll_deg")
            .forEach { assertTrue(it !in text, "format 1 has no $it") }
        assertEquals(recording, LandmarkRecordingFormat.read(text.reader()))
    }

    @Test
    fun `in format 1, the keys and columns of format 2 are ones a reader ignores, so the file is a set from the front camera`() {
        val text = """
            # format_version=1
            # kind=rom_trial
            # source=app
            # camera_position=side
            # camera_lens=rear
            # participant_code=P07
            # exercise=LAT_PULLDOWN
            # rom_movement=ELBOW_FLEXION
            # trial_result=recorded
            # model_variant=LITE
            # app_version=1.1.0+3
            # image_width=360
            # image_height=480
            # fps=30.0
            timestamp_ms,framing_valid,primary_angle,${landmarkColumns()},clinical_angle,trial_state
            5000,true,175.5,${List(132) { "0.5" }.joinToString(",")},12.5,TRACKING
        """.trimIndent()

        val recording = LandmarkRecordingFormat.read(text.reader())

        assertEquals(RecordingKind.SET, recording.header.kind)
        assertEquals(CameraLens.FRONT, recording.header.cameraLens)
        assertEquals(Exercise.LAT_PULLDOWN, recording.header.exercise)
        assertNull(recording.header.romMovement)
        assertNull(recording.header.trialResult)
        assertEquals(RecordedFrame(5_000, List(33) { BodyLandmark(0.5f, 0.5f, 0.5f, 0.5f) }, framingValid = true, primaryAngle = 175.5), recording.frames.single())
    }

    @Test
    fun `a ROM trial written and read back is the same trial, with its goniometer reading`() {
        val recording = LandmarkRecording(
            header = trialHeader,
            frames = listOf(
                RecordedFrame(2_000, landmarks = null, framingValid = false, primaryAngle = null, trialState = TrialState.TRACKING, pitchDeg = 1.25, rollDeg = -0.5),
                RecordedFrame(
                    2_033,
                    pose(2_033).landmarks,
                    framingValid = true,
                    primaryAngle = null,
                    worldLandmarks = List(33) { i -> WorldLandmark(0.01f * i, -0.02f * i, 0.005f) },
                    clinicalAngle = -4.75,
                    trialState = TrialState.RECORDED,
                    pitchDeg = 0.0,
                    rollDeg = 2.9,
                ),
            ),
        )

        assertEquals(recording, readBack(recording))
        val header = written(recording).lines().takeWhile { it.startsWith("#") }
        assertTrue("# kind=rom_trial" in header && "# rom_movement=ELBOW_EXTENSION" in header, header.toString())
        assertTrue(header.none { it.startsWith("# exercise") }, header.toString())
    }

    @Test
    fun `a trial that was not recorded has no angle or goniometer reading`() {
        assertThrows<IllegalArgumentException> { trialHeader.copy(trialResult = TrialResult.TIMEOUT) }
        assertEquals(null, trialHeader.copy(trialResult = TrialResult.CANCELLED, trialAngle = null, goniometerAngle = null).trialAngle)
    }

    @Test
    fun `a set has an exercise and no trial keys, and a trial a ROM movement, a side and no exercise`() {
        assertThrows<IllegalArgumentException> { appHeader.copy(exercise = null) }
        assertThrows<IllegalArgumentException> { appHeader.copy(romMovement = RomMovement.ELBOW_FLEXION) }
        assertThrows<IllegalArgumentException> { appHeader.copy(goniometerAngle = 10.0) }
        assertThrows<IllegalArgumentException> { trialHeader.copy(exercise = Exercise.LAT_PULLDOWN) }
        assertThrows<IllegalArgumentException> { trialHeader.copy(romMovement = null) }
        assertThrows<IllegalArgumentException> { trialHeader.copy(measuredSide = null) }
        assertThrows<IllegalStateException> { trialHeader.setExercise() }
    }

    @Test
    fun `a set's frames hold no trial values, and a trial's no set values`() {
        val trialFrame = RecordedFrame(0, null, false, null, trialState = TrialState.TRACKING)
        val setFrame = RecordedFrame(0, null, false, null, phase = Phase.IDLE)

        assertThrows<IllegalArgumentException> { LandmarkRecording(appHeader, listOf(trialFrame)) }
        assertThrows<IllegalArgumentException> { LandmarkRecording(trialHeader, listOf(setFrame)) }
    }

    @Test
    fun `a format-2 file that breaks the rules of its kind is refused`() {
        fun file(vararg keys: String) = (
            listOf("# format_version=2", "# source=app", "# camera_position=side", "# participant_code=P07", "# model_variant=LITE",
                "# app_version=1.1.0+3", "# image_width=360", "# image_height=480", "# fps=30.0") + keys.map { "# $it" } +
                "timestamp_ms,${landmarkColumns()}"
            ).joinToString("\n")
        fun refused(vararg keys: String) = assertThrows<InvalidRecordingException>(keys.toList().toString()) { LandmarkRecordingFormat.read(file(*keys).reader()) }

        val set = arrayOf("kind=set", "camera_lens=front", "exercise=LAT_PULLDOWN")
        val trial = arrayOf("kind=rom_trial", "camera_lens=rear", "rom_movement=ELBOW_FLEXION", "measured_side=left")
        assertEquals(RecordingKind.SET, LandmarkRecordingFormat.read(file(*set).reader()).header.kind)
        assertEquals(RecordingKind.ROM_TRIAL, LandmarkRecordingFormat.read(file(*trial).reader()).header.kind)
        refused("camera_lens=front", "exercise=LAT_PULLDOWN")
        refused("kind=set", "exercise=LAT_PULLDOWN")
        refused("kind=set", "camera_lens=front")
        refused(*set, "rom_movement=ELBOW_FLEXION")
        refused(*set, "goniometer_angle=10.0")
        refused("kind=rom_trial", "camera_lens=rear", "measured_side=left")
        refused("kind=rom_trial", "camera_lens=rear", "rom_movement=ELBOW_FLEXION")
        refused(*trial, "exercise=LAT_PULLDOWN")
        refused(*trial, "beep_timestamp_ms=100")
        refused(*trial, "trial_result=timeout", "trial_angle=12.0")
        refused(*trial, "trial_result=lost")
    }

    /** The landmark columns, spelled out from MediaPipe's landmark names. */
    private fun landmarkColumns(): String = listOf(
        "nose", "left_eye_inner", "left_eye", "left_eye_outer", "right_eye_inner", "right_eye", "right_eye_outer",
        "left_ear", "right_ear", "mouth_left", "mouth_right", "left_shoulder", "right_shoulder", "left_elbow",
        "right_elbow", "left_wrist", "right_wrist", "left_pinky", "right_pinky", "left_index", "right_index",
        "left_thumb", "right_thumb", "left_hip", "right_hip", "left_knee", "right_knee", "left_ankle", "right_ankle",
        "left_heel", "right_heel", "left_foot_index", "right_foot_index",
    ).joinToString(",") { "${it}_x,${it}_y,${it}_z,${it}_visibility" }

    private fun written(recording: LandmarkRecording, formatVersion: Int = LandmarkRecordingFormat.FORMAT_VERSION): String =
        StringBuilder().also { LandmarkRecordingFormat.write(recording, it, formatVersion) }.toString()

    private fun readBack(recording: LandmarkRecording): LandmarkRecording = LandmarkRecordingFormat.read(written(recording).reader())

    private val trialHeader = RecordingHeader(
        source = RecordingSource.APP,
        cameraPosition = CameraPosition.SIDE,
        participantCode = "P07",
        exercise = null,
        measuredSide = Side.RIGHT,
        rulesVersion = "0.1.0",
        modelVariant = ModelVariant.LITE,
        appVersion = "1.2.0+4",
        imageWidth = 360,
        imageHeight = 480,
        fps = 30.0,
        beepTimestampMs = null,
        silentMode = null,
        kind = RecordingKind.ROM_TRIAL,
        cameraLens = CameraLens.REAR,
        romMovement = RomMovement.ELBOW_EXTENSION,
        trialResult = TrialResult.RECORDED,
        trialAngle = -4.75,
        goniometerAngle = -5.5,
    )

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
        silentMode = false,
    )
}
