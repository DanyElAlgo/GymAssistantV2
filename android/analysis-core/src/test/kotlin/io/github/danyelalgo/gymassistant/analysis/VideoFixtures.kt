package io.github.danyelalgo.gymassistant.analysis

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.io.InputStream
import java.util.zip.GZIPInputStream

// The landmark recordings made by the desktop video tool from the author's videos (ADR-0014),
// in test resources under recordings/, and the ground truth of their manifest.

/**
 * One video's manifest entry. [errorsByRepetition] has the error codes of each expected
 * repetition, in order; [errorListCount] is how many lists it has.
 */
internal class VideoFixture(json: JsonObject) {
    val file = json.getValue("file").jsonPrimitive.content
    val exercise = Exercise.fromCode(json.getValue("exercise").jsonPrimitive.content)!!
    val cameraPosition = CameraPosition.fromCode(json.getValue("camera_position").jsonPrimitive.content)!!
    val personPresent = json.getValue("person_present").jsonPrimitive.boolean
    val expectedRepetitions = json.getValue("expected_repetitions").jsonPrimitive.int
    val errorsByRepetition: List<List<ErrorCode>> = json.getValue("errors_by_repetition").jsonArray.map { errors ->
        errors.jsonArray.map { code -> ErrorCode.valueOf(code.jsonPrimitive.content) }
    }
    val errorListCount = errorsByRepetition.size

    /** The recording, as committed. */
    fun read(): LandmarkRecording = readRecording(file)

    override fun toString() = file
}

/** Every video in the manifest, in its order. */
internal val videoFixtures: List<VideoFixture> by lazy {
    fixtureResource("manifest.json").reader().use { it.readText() }
        .let { Json.parseToJsonElement(it).jsonObject.getValue("recordings").jsonArray }
        .map { VideoFixture(it.jsonObject) }
}

/** The gzipped recording at recordings/[path]. */
internal fun readRecording(path: String): LandmarkRecording =
    GZIPInputStream(fixtureResource(path)).reader(Charsets.UTF_8).use(LandmarkRecordingFormat::read)

/** The text of the gzipped recording at recordings/[path], as committed. */
internal fun fixtureText(path: String): String =
    GZIPInputStream(fixtureResource(path)).reader(Charsets.UTF_8).use { it.readText() }

/** The shipped rules file of [version], from the repository's assets/rules. */
internal fun shippedRules(version: String): Rules =
    RulesLoader.parse(File(System.getProperty("rulesDir"), "rules_v$version.json").readText(), expectedVersion = version)

private fun fixtureResource(name: String): InputStream =
    requireNotNull(VideoFixture::class.java.getResourceAsStream("/recordings/$name")) {
        "No fixture recordings/$name: regenerate them with tools/video_recordings/make_fixtures.py"
    }
