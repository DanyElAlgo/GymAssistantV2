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
 * framing loss of up to [maxLostFramingMs] keeps the repetition in progress. A repetition back in
 * the start band less than [minRepetitionMs] after it began is not counted, so standing up from the
 * machine, a quick dip past the limit, adds no repetition (SCRUM-77); 0 counts every one.
 *
 * [rules] are the exercise's posture rules, in the rules file's order, which breaks ties between
 * equally frequent errors in the set summary.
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
    val rules: List<PostureRule> = emptyList(),
    val minRepetitionMs: Long = 0,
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
 * band, which gives the movement its direction. Fields the format does not define are ignored,
 * among them the `feedback` block, which ADR-0006 leaves to Dart. An invalid file is refused,
 * never replaced by other values.
 *
 * Each exercise lists its posture rules, each with its `error_code`, its `kind` (`frame` or
 * `repetition`), its `priority` (1 the highest), the `phases` it applies to, its `thresholds`
 * by name and, a frame rule only, its `persistence_ms`. The error code fixes what a rule
 * measures, so its kind and threshold names must be the ones the code measures, and only rules
 * this version can apply are accepted: a rule would otherwise be read and silently not measured.
 * An exercise requires every body point of its primary angle and of its rules, so framing never
 * lets a repetition pass for not seeing what a rule measures.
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
            val minRepetitionMs = entry.integer("min_repetition_ms")
            if (minRepetitionMs < 0) throw InvalidRulesException("min_repetition_ms of $code must not be negative")
            val rules = entry.array("rules").map { rule -> parseRule(rule.asObject("a posture rule of $code"), exercise) }
            rules.groupBy { it.errorCode }.filterValues { it.size > 1 }.keys.firstOrNull()?.let { error ->
                throw InvalidRulesException("${error.code} appears twice in $code")
            }
            val measured = exercise.primaryAngle.let { setOf(it.start, it.vertex, it.end) } + rules.flatMap { it.points }
            val unseen = measured - points.toSet()
            if (unseen.isNotEmpty()) throw InvalidRulesException("$code measures body points it does not require: ${unseen.joinToString { it.code }}")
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
                rules = rules,
                minRepetitionMs = minRepetitionMs,
            )
        }
        val absent = Exercise.entries - exercises.keys
        if (absent.isNotEmpty()) throw InvalidRulesException("Missing exercises: ${absent.joinToString { it.code }}")
        return Rules(version, exercises)
    }

    /** One posture rule of [exercise]; see [parse] for its fields. */
    private fun parseRule(entry: JsonObject, exercise: Exercise): PostureRule {
        val code = entry.string("error_code")
        val errorCode = ErrorCode.entries.firstOrNull { it.code == code } ?: throw InvalidRulesException("Unknown error code $code")
        if (errorCode.exercise != exercise) throw InvalidRulesException("$code is not a rule of ${exercise.code}")
        val kindCode = entry.string("kind")
        val kind = RuleKind.fromCode(kindCode) ?: throw InvalidRulesException("Unknown kind $kindCode of $code")
        val priority = entry.integer("priority")
        if (priority < 1) throw InvalidRulesException("The priority of $code must be 1 or more")
        val phases = entry.array("phases").map { phase ->
            val name = phase.asString("a phase of $code")
            Phase.entries.firstOrNull { it.code == name }?.takeIf { it != Phase.IDLE }
                ?: throw InvalidRulesException("$name is not a phase of the repetition, in $code")
        }.toSet()
        if (phases.isEmpty()) throw InvalidRulesException("$code applies to no phase")
        val thresholds = Thresholds(entry.obj("thresholds"), code)
        val persistenceMs = when (kind) {
            RuleKind.FRAME -> entry.integer("persistence_ms").also {
                if (it < 0) throw InvalidRulesException("The persistence of $code must not be negative")
            }
            RuleKind.REPETITION -> {
                if ("persistence_ms" in entry) throw InvalidRulesException("$code is a repetition rule, without persistence")
                null
            }
        }

        val rule = when (errorCode) {
            ErrorCode.LPD_BEHIND_NECK -> BarBehindNeckRule(
                priority = priority.toInt(),
                phases = phases,
                persistenceMs = persistenceMs ?: throw InvalidRulesException("$code is a frame rule"),
                wristBehindEar = thresholds.number("wrist_behind_ear"),
            )
            ErrorCode.LPD_TORSO_SWING -> TorsoSwingRule(
                priority = priority.toInt(),
                phases = phases,
                maxLean = thresholds.number("max_lean").also {
                    if (it !in 0.0..90.0) throw InvalidRulesException("max_lean of $code must be a lean from the vertical, from 0 to 90 degrees")
                },
                maxLeanChange = thresholds.number("max_lean_change").also {
                    if (it < 0) throw InvalidRulesException("max_lean_change of $code must not be negative")
                },
            )
            else -> throw InvalidRulesException("$code is a posture rule this version cannot apply")
        }
        if (rule.kind != kind) throw InvalidRulesException("$code is a ${rule.kind.code} rule, not a $kindCode rule")
        thresholds.requireAllRead()
        return rule
    }

    /** A rule's `thresholds` object, every one of which the rule must read. */
    private class Thresholds(private val entry: JsonObject, private val code: String) {
        private val read = mutableSetOf<String>()

        fun number(name: String): Double = entry.number(name).also { read += name }

        fun requireAllRead() {
            val unused = entry.keys - read
            if (unused.isNotEmpty()) throw InvalidRulesException("$code has thresholds it does not use: ${unused.joinToString()}")
        }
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
