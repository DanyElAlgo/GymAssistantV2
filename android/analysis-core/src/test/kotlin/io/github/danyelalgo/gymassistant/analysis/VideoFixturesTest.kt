package io.github.danyelalgo.gymassistant.analysis

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.DynamicTest.dynamicTest
import org.junit.jupiter.api.TestFactory
import java.util.Locale

/**
 * The landmark recordings made by the desktop video tool from the author's videos (ADR-0014),
 * read with the core's reader, against the ground truth in their manifest.
 */
class VideoFixturesTest {

    @TestFactory
    fun `every recording the video tool made reads, and matches its manifest entry`(): List<DynamicTest> = videoFixtures.map { entry ->
        dynamicTest(entry.file) {
            val recording = entry.read()
            val header = recording.header
            assertEquals(RecordingSource.VIDEO, header.source, entry.file)
            assertEquals(entry.exercise, header.exercise, entry.file)
            assertEquals(entry.cameraPosition, header.cameraPosition, entry.file)
            assertEquals(ModelVariant.LITE, header.modelVariant, entry.file)
            assertNotNull(header.rulesVersion, "${entry.file} has not been analysed")
            assertTrue(recording.frames.size > 30, "${entry.file} has only ${recording.frames.size} frames")
            assertTrue(recording.frames.all { it.framingValid != null && it.phase != null }, "${entry.file} has frames without analysis")
            assertTrue(recording.frames.all { (it.landmarks == null) == (it.worldLandmarks == null) }, "${entry.file}: a pose without its world landmarks")
            assertEquals(null, header.silentMode, "${entry.file} belongs to no workout session")
            assertTrue(recording.frames.zipWithNext().all { (a, b) -> b.timestampMs > a.timestampMs }, "${entry.file}: timestamps do not increase")
            assertTrue(header.imageHeight > header.imageWidth, "${entry.file} is not upright: ${header.imageWidth}×${header.imageHeight}")
            assertEquals(entry.expectedRepetitions, entry.errorListCount, "manifest entry of ${entry.file}: one error list per expected repetition")
            if (entry.personPresent) {
                val withPerson = recording.frames.count { it.landmarks != null }.toDouble() / recording.frames.size
                assertTrue(withPerson >= MIN_VALID_SHARE, "${entry.file} has a person in only ${"%.1f".format(Locale.ROOT, withPerson * 100)}% of frames")
            }
        }
    }

    @TestFactory
    fun `the core reads what the Python tool writes, and the analysis step keeps its landmarks`(): List<DynamicTest> =
        listOf("side_idle.csv.gz", "no-person.csv.gz").map { file ->
            dynamicTest(file) {
                val python = readRecording("python/$file")
                val analyzed = videoFixtures.single { it.file == file }.read()
                assertEquals(RecordingSource.VIDEO, python.header.source, file)
                assertEquals(null, python.header.rulesVersion, "python/$file should not be analysed")
                assertTrue(python.frames.all { it.framingValid == null }, "python/$file should not be analysed")
                assertEquals(python.header.copy(measuredSide = analyzed.header.measuredSide, rulesVersion = analyzed.header.rulesVersion), analyzed.header, file)
                assertTrue(python.frames.all { it.phase == null && it.confirmedErrors.isEmpty() }, "python/$file should not be analysed")
                assertTrue(python.frames.all { (it.landmarks == null) == (it.worldLandmarks == null) }, "python/$file: a pose without its world landmarks")
                assertEquals(
                    python.frames.map { Triple(it.timestampMs, it.landmarks, it.worldLandmarks) },
                    analyzed.frames.map { Triple(it.timestampMs, it.landmarks, it.worldLandmarks) },
                    file,
                )
            }
        }

    @TestFactory
    fun `every committed recording is format 1 and reads as a set from the front camera`(): List<DynamicTest> =
        (videoFixtures.map { it.file } + listOf("python/side_idle.csv.gz", "python/no-person.csv.gz", "before-scrum-70/side_idle.csv.gz")).map { file ->
            dynamicTest(file) {
                assertEquals("# format_version=1", fixtureText(file).lineSequence().first(), file)
                val header = readRecording(file).header
                assertEquals(RecordingKind.SET, header.kind, file)
                assertEquals(CameraLens.FRONT, header.cameraLens, file)
                assertNotNull(header.exercise, file)
            }
        }

    @TestFactory
    fun `every recording the video tool made re-analyses the same with its rules version, and reads back the same from format 2`(): List<DynamicTest> =
        videoFixtures.map { entry ->
            dynamicTest(entry.file) {
                val recording = entry.read()

                val reanalyzed = recording.analyzedWith(shippedRules(recording.header.rulesVersion!!).forExercise(recording.header.setExercise()))

                assertEquals(recording, reanalyzed, entry.file)
                val format2 = StringBuilder().also { LandmarkRecordingFormat.write(recording, it) }.toString()
                assertTrue(format2.startsWith("# format_version=2\n"), entry.file)
                assertEquals(recording, LandmarkRecordingFormat.read(format2.reader()), entry.file)
            }
        }

    @TestFactory
    fun `the analysis step's output in format 1 is the committed recording, byte for byte`(): List<DynamicTest> =
        videoFixtures.map { entry ->
            dynamicTest(entry.file) {
                val format1 = StringBuilder().also { LandmarkRecordingFormat.write(entry.read(), it, LandmarkRecordingFormat.SET_ONLY_FORMAT_VERSION) }
                assertEquals(fixtureText(entry.file), format1.toString(), entry.file)
            }
        }

    @TestFactory
    fun `a video without a person never has one`(): List<DynamicTest> = videoFixtures.filter { !it.personPresent }.map { entry ->
        dynamicTest(entry.file) {
            val withPerson = entry.read().frames.filter { it.landmarks != null }
            assertTrue(withPerson.isEmpty(), "${entry.file} has a person at ${withPerson.take(5).map { it.timestampMs }} ms")
        }
    }

    @TestFactory
    fun `an idle video has valid framing, chosen early and kept`(): List<DynamicTest> =
        videoFixtures.filter { it.personPresent && it.expectedRepetitions == 0 }.map { entry ->
            dynamicTest(entry.file) {
                val recording = entry.read()
                val frames = recording.frames
                val first = frames.indexOfFirst { it.framingValid == true }
                assertTrue(first >= 0, "${entry.file}: framing never becomes valid")
                val startMs = frames[first].timestampMs - frames.first().timestampMs
                assertTrue(startMs <= MAX_FRAMING_START_MS, "${entry.file}: framing becomes valid only at $startMs ms")
                val valid = frames.drop(first).count { it.framingValid == true }.toDouble() / (frames.size - first)
                assertTrue(valid >= MIN_VALID_SHARE, "${entry.file}: framing is valid in only ${"%.1f".format(Locale.ROOT, valid * 100)}% of frames once valid")
                assertNotNull(recording.header.measuredSide, "${entry.file} has no measured side")
            }
        }

    private companion object {
        /** The author is in place within a few seconds of starting each video. */
        const val MAX_FRAMING_START_MS = 5_000L

        /** In front of the camera, the person and the body points the exercise needs are almost never lost. */
        const val MIN_VALID_SHARE = 0.95
    }
}
