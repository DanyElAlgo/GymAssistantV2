package io.github.danyelalgo.gymassistant.analysis

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull

/**
 * What one exercise is analysed with, taken from one rules file (Diseño §8.5, ADR-0006).
 *
 * [requiredPoints] are named without a side (ADR-0012). A landmark counts as seen when its
 * visibility is at least [minVisibility], and framing is valid once every required body point has
 * been seen for [minValidFramingMs] without interruption. Landmark coordinates are smoothed
 * with the 1€ filter's [filter] parameters.
 *
 * The repetition's phases (DE-01) are set by joint angles of the primary angle, in degrees, 180°
 * with the limb straight: the start position is [startBand], the turnaround is at or past [limit],
 * and an angle must cross a threshold by [hysteresis] to leave the band or the turnaround. A
 * framing loss of up to [maxLostFramingMs] keeps the repetition in progress.
 */
data class ExerciseConfig(
    val version: String,
    val exercise: Exercise,
    val requiredPoints: List<BodyPoint>,
    val minVisibility: Float,
    val minValidFramingMs: Long,
    val filter: OneEuroParameters,
    val startBand: AngleBand,
    val limit: Double,
    val hysteresis: Double,
    val maxLostFramingMs: Long,
) {
    /** Which way the primary angle moves away from the start: towards the limit. */
    val direction: MovementDirection
        get() = if (limit > startBand.max) MovementDirection.INCREASING else MovementDirection.DECREASING
}

/** A range of joint angles, in degrees, both ends included. */
data class AngleBand(val min: Double, val max: Double) {
    operator fun contains(angle: Double): Boolean = angle in min..max
}

/**
 * Which way an exercise's primary angle moves from the start position to the turnaround: the
 * leg extension's knee opens, the leg press's knee and the lat pulldown's elbow close.
 */
enum class MovementDirection { INCREASING, DECREASING }

/** One rules file: its version and the configuration of every exercise. */
class Rules(val version: String, private val exercises: Map<Exercise, ExerciseConfig>) {
    fun forExercise(exercise: Exercise): ExerciseConfig = exercises.getValue(exercise)
}

/** A rules file the analysis must not use; the channel reports it as `INVALID_CONFIG`. */
class InvalidRulesException(message: String) : Exception(message)

/**
 * Reads and validates a rules file (Diseño §8.5, format of version 0.2.0; ADR-0006 keeps a single
 * format).
 *
 * Every field is required and none may be `null`, since every version has concrete values
 * (ADR-0006). Each exercise must appear exactly once, and unknown exercises or body points are
 * rejected. Every angle is a joint angle from 0° to 180°; the limit must lie outside the start
 * band, which gives the movement its direction. Each exercise lists its posture rules, and until
 * this version can apply one the list must be empty: a rule would otherwise be read and silently
 * not measured. Fields the format does not define are ignored, among them the `feedback` block,
 * which ADR-0006 leaves to Dart. An invalid file is refused, never replaced by other values.
 */
object RulesLoader {

    /** Parses the file the app asked for as [expectedVersion]; it must declare that version. */
    fun parse(json: String, expectedVersion: String): Rules {
        val root = try {
            Json.parseToJsonElement(json)
        } catch (exception: SerializationException) {
            throw InvalidRulesException("Not valid JSON: ${exception.message}")
        }.asObject("the rules file")

        val version = root.string("version")
        if (version != expectedVersion) throw InvalidRulesException("The file declares version $version, not $expectedVersion")
        val minVisibility = root.number("min_visibility")
        if (minVisibility !in 0.0..1.0) throw InvalidRulesException("min_visibility must be between 0 and 1")
        val minValidFramingMs = root.integer("min_valid_framing_ms")
        if (minValidFramingMs <= 0) throw InvalidRulesException("min_valid_framing_ms must be positive")
        val filter = root.obj("one_euro_filter").let { entry ->
            OneEuroParameters(
                minCutoffHz = entry.number("min_cutoff_hz"),
                beta = entry.number("beta"),
                dCutoffHz = entry.number("d_cutoff_hz"),
            )
        }
        if (filter.minCutoffHz <= 0 || filter.dCutoffHz <= 0) throw InvalidRulesException("The 1€ filter cutoffs must be positive")
        if (filter.beta < 0) throw InvalidRulesException("The 1€ filter beta must not be negative")

        val exercises = mutableMapOf<Exercise, ExerciseConfig>()
        for (element in root.array("exercises")) {
            val entry = element.asObject("an exercise")
            val code = entry.string("code")
            val exercise = Exercise.fromCode(code) ?: throw InvalidRulesException("Unknown exercise $code")
            if (exercise in exercises) throw InvalidRulesException("Exercise $code appears twice")
            val points = entry.array("required_points").map { point ->
                val name = point.asString("a required body point of $code")
                BodyPoint.fromCode(name) ?: throw InvalidRulesException("Unknown body point $name in $code")
            }
            if (points.isEmpty()) throw InvalidRulesException("$code requires no body points")
            val band = entry.obj("start_band").let { AngleBand(min = it.angle("min"), max = it.angle("max")) }
            if (band.min > band.max) throw InvalidRulesException("The start band of $code has its minimum above its maximum")
            val limit = entry.angle("limit")
            if (limit in band) throw InvalidRulesException("The limit of $code lies inside its start band")
            val hysteresis = entry.number("hysteresis")
            if (hysteresis <= 0) throw InvalidRulesException("The hysteresis of $code must be positive")
            val maxLostFramingMs = entry.integer("max_lost_framing_ms")
            if (maxLostFramingMs < 0) throw InvalidRulesException("max_lost_framing_ms of $code must not be negative")
            if (entry.array("rules").isNotEmpty()) throw InvalidRulesException("$code has posture rules this version cannot apply")
            exercises[exercise] = ExerciseConfig(
                version = version,
                exercise = exercise,
                requiredPoints = points,
                minVisibility = minVisibility.toFloat(),
                minValidFramingMs = minValidFramingMs,
                filter = filter,
                startBand = band,
                limit = limit,
                hysteresis = hysteresis,
                maxLostFramingMs = maxLostFramingMs,
            )
        }
        val absent = Exercise.entries - exercises.keys
        if (absent.isNotEmpty()) throw InvalidRulesException("Missing exercises: ${absent.joinToString { it.code }}")
        return Rules(version, exercises)
    }

    private fun JsonObject.field(name: String): JsonElement {
        val value = get(name) ?: throw InvalidRulesException("Missing field $name")
        if (value is JsonNull) throw InvalidRulesException("Field $name is null")
        return value
    }

    private fun JsonObject.string(name: String) = field(name).asString(name)

    private fun JsonObject.number(name: String): Double =
        (field(name) as? JsonPrimitive)?.takeUnless { it.isString }?.doubleOrNull
            ?: throw InvalidRulesException("Field $name must be a number")

    /** A joint angle, in degrees. */
    private fun JsonObject.angle(name: String): Double =
        number(name).also { if (it !in 0.0..180.0) throw InvalidRulesException("Field $name must be a joint angle from 0 to 180") }

    private fun JsonObject.integer(name: String): Long =
        (field(name) as? JsonPrimitive)?.takeUnless { it.isString }?.longOrNull
            ?: throw InvalidRulesException("Field $name must be an integer")

    private fun JsonObject.obj(name: String): JsonObject = field(name).asObject(name)

    private fun JsonObject.array(name: String): JsonArray =
        field(name) as? JsonArray ?: throw InvalidRulesException("Field $name must be a list")

    private fun JsonElement.asObject(what: String): JsonObject =
        this as? JsonObject ?: throw InvalidRulesException("Expected an object for $what")

    private fun JsonElement.asString(what: String): String =
        (this as? JsonPrimitive)?.takeIf { it.isString }?.content
            ?: throw InvalidRulesException("Expected text for $what")
}
