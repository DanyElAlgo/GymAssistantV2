package io.github.danyelalgo.gymassistant.research

import io.github.danyelalgo.gymassistant.analysis.BodyLandmark
import io.github.danyelalgo.gymassistant.analysis.CameraLens
import io.github.danyelalgo.gymassistant.analysis.CameraPosition
import io.github.danyelalgo.gymassistant.analysis.ErrorCode
import io.github.danyelalgo.gymassistant.analysis.Exercise
import io.github.danyelalgo.gymassistant.analysis.LandmarkRecording
import io.github.danyelalgo.gymassistant.analysis.LandmarkRecordingFormat
import io.github.danyelalgo.gymassistant.analysis.ModelVariant
import io.github.danyelalgo.gymassistant.analysis.Phase
import io.github.danyelalgo.gymassistant.analysis.RecordedFrame
import io.github.danyelalgo.gymassistant.analysis.RecordingHeader
import io.github.danyelalgo.gymassistant.analysis.RecordingKind
import io.github.danyelalgo.gymassistant.analysis.RecordingSource
import io.github.danyelalgo.gymassistant.analysis.Side
import io.github.danyelalgo.gymassistant.analysis.WorldLandmark
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.time.LocalDateTime
import java.util.concurrent.Executor
import java.util.zip.GZIPInputStream

class RecordingStoreTest {

    @TempDir
    lateinit var directory: File

    @Test
    fun `a simulated set reads back with the core's reader as the frames recorded`() {
        val store = RecordingStore(directory, writes = Executor(Runnable::run))
        val frames = simulatedSet()

        val recording = store.start(header, startedAt = LocalDateTime.of(2026, 12, 3, 10, 17, 22))
        frames.forEach { recording.record(it, header.measuredSide) }
        recording.finish()

        val stored = store.recordings().single()
        assertEquals(LandmarkRecording(header, frames), read(store.file(stored.name)))
    }

    @Test
    fun `a set is stored in format 2, as a set from the front camera`() {
        val store = RecordingStore(directory, writes = Executor(Runnable::run))

        val recording = store.start(header, startedAt = LocalDateTime.of(2026, 12, 3, 10, 17, 22))
        simulatedSet().forEach { recording.record(it, header.measuredSide) }
        recording.finish()

        val file = store.file(store.recordings().single().name)
        val keys = GZIPInputStream(file.inputStream()).reader().use { it.readLines() }.takeWhile { it.startsWith("#") }
        assertEquals("# format_version=2", keys.first())
        assertTrue("# kind=set" in keys && "# camera_lens=front" in keys, keys.toString())
        val stored = read(file).header
        assertEquals(RecordingKind.SET, stored.kind)
        assertEquals(CameraLens.FRONT, stored.cameraLens)
    }

    @Test
    fun `frames are written on the store's executor, and a recording is listed only once finished`() {
        val queued = ArrayDeque<Runnable>()
        val store = RecordingStore(directory, writes = Executor(queued::addLast))
        val frames = simulatedSet()

        val recording = store.start(header, startedAt = LocalDateTime.of(2026, 12, 3, 10, 17, 22))
        frames.forEach { recording.record(it, header.measuredSide) }
        assertEquals(emptyList<String>(), directory.list().orEmpty().toList(), "Nothing is written on the recording thread")

        while (queued.size > 1) queued.removeFirst().run()
        assertEquals(emptyList<StoredRecording>(), store.recordings(), "A recording in progress is not listed")

        recording.finish()
        recording.record(RecordedFrame(9_999, landmarks = null, framingValid = false, primaryAngle = null), header.measuredSide)
        while (queued.isNotEmpty()) queued.removeFirst().run()
        val stored = store.recordings().single()
        assertEquals("20261203-101722_DEV_LAT_PULLDOWN.csv.gz", stored.name)
        assertEquals(LandmarkRecording(header, frames), read(store.file(stored.name)), "Frames after finish are dropped")
    }

    @Test
    fun `a side chosen during the set goes into the header, with every frame before it`() {
        val store = RecordingStore(directory, writes = Executor(Runnable::run))
        val frames = simulatedSet()

        val recording = store.start(header.copy(measuredSide = null), startedAt = LocalDateTime.of(2026, 12, 3, 10, 17, 22))
        recording.record(frames[0], measuredSide = null)
        recording.record(frames[1], measuredSide = Side.LEFT)
        frames.drop(2).forEach { recording.record(it, measuredSide = Side.LEFT) }
        recording.finish()

        assertEquals(LandmarkRecording(header.copy(measuredSide = Side.LEFT), frames), read(store.file(store.recordings().single().name)))
    }

    @Test
    fun `a set in which no side was ever chosen has no measured side, and keeps its frames`() {
        val store = RecordingStore(directory, writes = Executor(Runnable::run))
        val frames = simulatedSet()

        val recording = store.start(header.copy(measuredSide = null), startedAt = LocalDateTime.of(2026, 12, 3, 10, 17, 22))
        frames.forEach { recording.record(it, measuredSide = null) }
        recording.finish()

        assertEquals(LandmarkRecording(header.copy(measuredSide = null), frames), read(store.file(store.recordings().single().name)))
    }

    @Test
    fun `deleting removes only the recordings named, and never a file outside the store`() {
        val store = RecordingStore(directory, writes = Executor(Runnable::run))
        listOf(17, 18, 19).forEach { minute ->
            store.start(header, startedAt = LocalDateTime.of(2026, 12, 3, 10, minute, 0)).finish()
        }
        val outside = File(directory.parentFile, "outside.csv.gz").apply { writeText("keep") }

        store.delete(listOf("20261203-101700_DEV_LAT_PULLDOWN.csv.gz", "20261203-101900_DEV_LAT_PULLDOWN.csv.gz", "../outside.csv.gz"))

        assertEquals(listOf("20261203-101800_DEV_LAT_PULLDOWN.csv.gz"), store.recordings().map { it.name })
        assertTrue(outside.exists())
        outside.delete()
    }

    @Test
    fun `a participant code is letters, digits, hyphens or underscores, so never an email`() {
        assertTrue(ParticipantCode.isValid("DEV"))
        assertTrue(ParticipantCode.isValid("P-07_b"))
        assertFalse(ParticipantCode.isValid(""))
        assertFalse(ParticipantCode.isValid("ana@example.com"))
        assertFalse(ParticipantCode.isValid("Ana Pérez"))
        assertFalse(ParticipantCode.isValid("P".repeat(ParticipantCode.MAX_LENGTH + 1)))

        val store = RecordingStore(directory, writes = Executor(Runnable::run))
        assertThrows<IllegalArgumentException> {
            store.start(header.copy(participantCode = "ana@example.com"), startedAt = LocalDateTime.of(2026, 12, 3, 10, 17, 22))
        }
    }

    @Test
    fun `a recording that cannot be written reports one failure and leaves nothing behind`() {
        val notADirectory = File(directory, "file").apply { writeText("") }
        val failures = mutableListOf<Exception>()
        val store = RecordingStore(notADirectory, writes = Executor(Runnable::run), onFailure = failures::add)

        val recording = store.start(header, startedAt = LocalDateTime.of(2026, 12, 3, 10, 17, 22))
        simulatedSet().forEach { recording.record(it, header.measuredSide) }
        recording.finish()

        assertEquals(1, failures.size)
        assertEquals(listOf("file"), directory.list().orEmpty().toList())
    }

    private fun read(file: File): LandmarkRecording =
        GZIPInputStream(file.inputStream()).reader().use(LandmarkRecordingFormat::read)

    companion object {
        val header = RecordingHeader(
            source = RecordingSource.APP,
            cameraPosition = CameraPosition.SIDE,
            participantCode = "DEV",
            exercise = Exercise.LAT_PULLDOWN,
            measuredSide = Side.RIGHT,
            rulesVersion = "0.1.0",
            modelVariant = ModelVariant.FULL,
            appVersion = "1.0.0+1",
            imageWidth = 480,
            imageHeight = 640,
            fps = 30.0,
            beepTimestampMs = 5_000,
            silentMode = true,
        )

        /** A set's frames: with a person and valid framing, without one, and with the framing lost. */
        fun simulatedSet(): List<RecordedFrame> = listOf(
            RecordedFrame(5_000, landmarks(0.1f), framingValid = true, primaryAngle = 170.25),
            RecordedFrame(
                5_033,
                landmarks(0.2f),
                framingValid = true,
                primaryAngle = 120.5,
                worldLandmarks = List(33) { i -> WorldLandmark(x = i / 100f, y = -i / 50f, z = 0.25f) },
                phase = Phase.OUTWARD,
                confirmedErrors = listOf(ErrorCode.LPD_TORSO_SWING),
            ),
            RecordedFrame(5_067, landmarks = null, framingValid = false, primaryAngle = null),
            RecordedFrame(5_100, landmarks(0.3f), framingValid = false, primaryAngle = null),
        )

        private fun landmarks(offset: Float): List<BodyLandmark> =
            List(33) { i -> BodyLandmark(x = offset + i / 100f, y = 0.5f - i / 200f, z = -i / 1000f, visibility = 0.9f) }
    }
}
