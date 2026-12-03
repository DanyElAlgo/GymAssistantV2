package io.github.danyelalgo.gymassistant.analysis

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.DynamicTest.dynamicTest
import org.junit.jupiter.api.TestFactory
import java.util.zip.GZIPInputStream

/**
 * The landmark recordings made by the desktop video tool from the author's videos (ADR-0014),
 * read with the core's reader, against the ground truth in their manifest.
 */
class VideoFixturesTest {

    private val entries: List<Entry> = resource("manifest.json").reader().use { it.readText() }
        .let { Json.parseToJsonElement(it).jsonObject.getValue("recordings").jsonArray }
        .map { Entry(it.jsonObject) }

    @TestFactory
    fun `every recording the video tool made reads, and matches its manifest entry`(): List<DynamicTest> = entries.map { entry ->
        dynamicTest(entry.file) {
            val recording = entry.read()
            val header = recording.header
            assertEquals(RecordingSource.VIDEO, header.source, entry.file)
            assertEquals(entry.exercise, header.exercise, entry.file)
            assertEquals(entry.cameraPosition, header.cameraPosition, entry.file)
            assertEquals(ModelVariant.FULL, header.modelVariant, entry.file)
            assertNotNull(header.rulesVersion, "${entry.file} has not been analysed")
            assertTrue(recording.frames.size > 30, "${entry.file} has only ${recording.frames.size} frames")
            assertTrue(recording.frames.all { it.framingValid != null }, "${entry.file} has frames without analysis")
            assertTrue(recording.frames.zipWithNext().all { (a, b) -> b.timestampMs > a.timestampMs }, "${entry.file}: timestamps do not increase")
            assertTrue(header.imageHeight > header.imageWidth, "${entry.file} is not upright: ${header.imageWidth}×${header.imageHeight}")
            assertEquals(entry.expectedRepetitions, entry.errorsByRepetition, "manifest entry of ${entry.file}: one error list per expected repetition")
            if (entry.personPresent) {
                val withPerson = recording.frames.count { it.landmarks != null }.toDouble() / recording.frames.size
                assertTrue(withPerson >= MIN_VALID_SHARE, "${entry.file} has a person in only ${"%.1f".format(withPerson * 100)}% of frames")
            }
        }
    }

    @TestFactory
    fun `the core reads what the Python tool writes, and the analysis step keeps its landmarks`(): List<DynamicTest> =
        listOf("side_idle.csv.gz", "no-person.csv.gz").map { file ->
            dynamicTest(file) {
                val python = GZIPInputStream(resource("python/$file")).reader(Charsets.UTF_8).use(LandmarkRecordingFormat::read)
                val analyzed = entries.single { it.file == file }.read()
                assertEquals(RecordingSource.VIDEO, python.header.source, file)
                assertEquals(null, python.header.rulesVersion, "python/$file should not be analysed")
                assertTrue(python.frames.all { it.framingValid == null }, "python/$file should not be analysed")
                assertEquals(python.header.copy(measuredSide = analyzed.header.measuredSide, rulesVersion = analyzed.header.rulesVersion), analyzed.header, file)
                assertEquals(python.frames.map { it.timestampMs to it.landmarks }, analyzed.frames.map { it.timestampMs to it.landmarks }, file)
            }
        }

    @TestFactory
    fun `a video without a person never has one`(): List<DynamicTest> = entries.filter { !it.personPresent }.map { entry ->
        dynamicTest(entry.file) {
            val withPerson = entry.read().frames.filter { it.landmarks != null }
            assertTrue(withPerson.isEmpty(), "${entry.file} has a person at ${withPerson.take(5).map { it.timestampMs }} ms")
        }
    }

    @TestFactory
    fun `an idle video has valid framing, chosen early and kept`(): List<DynamicTest> =
        entries.filter { it.personPresent && it.expectedRepetitions == 0 }.map { entry ->
            dynamicTest(entry.file) {
                val recording = entry.read()
                val frames = recording.frames
                val first = frames.indexOfFirst { it.framingValid == true }
                assertTrue(first >= 0, "${entry.file}: framing never becomes valid")
                val startMs = frames[first].timestampMs - frames.first().timestampMs
                assertTrue(startMs <= MAX_FRAMING_START_MS, "${entry.file}: framing becomes valid only at $startMs ms")
                val valid = frames.drop(first).count { it.framingValid == true }.toDouble() / (frames.size - first)
                assertTrue(valid >= MIN_VALID_SHARE, "${entry.file}: framing is valid in only ${"%.1f".format(valid * 100)}% of frames once valid")
                assertNotNull(recording.header.measuredSide, "${entry.file} has no measured side")
            }
        }

    private class Entry(json: JsonObject) {
        val file = json.getValue("file").jsonPrimitive.content
        val exercise = Exercise.fromCode(json.getValue("exercise").jsonPrimitive.content)!!
        val cameraPosition = CameraPosition.entries.single { it.code == json.getValue("camera_position").jsonPrimitive.content }
        val personPresent = json.getValue("person_present").jsonPrimitive.boolean
        val expectedRepetitions = json.getValue("expected_repetitions").jsonPrimitive.int
        val errorsByRepetition = json.getValue("errors_by_repetition").jsonArray.size

        fun read(): LandmarkRecording =
            GZIPInputStream(resource(file)).reader(Charsets.UTF_8).use(LandmarkRecordingFormat::read)
    }

    private companion object {
        /** The author is in place within a few seconds of starting each video. */
        const val MAX_FRAMING_START_MS = 5_000L

        /** In front of the camera, the person and the joints the exercise needs are almost never lost. */
        const val MIN_VALID_SHARE = 0.95

        fun resource(name: String) = requireNotNull(VideoFixturesTest::class.java.getResourceAsStream("/recordings/$name")) {
            "No fixture recordings/$name: regenerate them with tools/video_recordings/make_fixtures.py"
        }
    }
}
