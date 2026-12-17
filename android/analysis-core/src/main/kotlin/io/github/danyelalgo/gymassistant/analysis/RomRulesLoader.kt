package io.github.danyelalgo.gymassistant.analysis

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

/** A ROM movement (GLOSSARY): one joint motion in one direction that the ROM analyser measures (ADR-0016). */
enum class RomMovement(val code: String) {
    ELBOW_FLEXION("ELBOW_FLEXION"),
    ELBOW_EXTENSION("ELBOW_EXTENSION");

    companion object {
        fun fromCode(code: String): RomMovement? = entries.firstOrNull { it.code == code }
    }
}

/**
 * How a ROM movement's clinical angle is derived from its joint angle θ. The elbow slice builds
 * one (ADR-0016): [SIGNED_SUPPLEMENT], 180° − θ, positive in flexion and negative in
 * hyperextension.
 */
enum class AngleConvention(val code: String) {
    SIGNED_SUPPLEMENT("SIGNED_SUPPLEMENT");

    companion object {
        fun fromCode(code: String): AngleConvention? = entries.firstOrNull { it.code == code }
    }
}

/**
 * When a trial's clinical angle counts as a plateau (DE-06 as ADR-0016 adapts it): it has moved at
 * least [minExcursionDeg] from where the trial began, in the movement's direction, then stays
 * within [toleranceDeg] from its lowest to its highest for [minDurationMs].
 */
data class PlateauParameters(val toleranceDeg: Double, val minDurationMs: Long, val minExcursionDeg: Double)

/**
 * What one ROM movement is measured with, taken from one ROM rules file (ADR-0006, amended).
 *
 * [angle] names the joint angle's body points without a side (ADR-0012), and [facingPoints] the
 * two that give the direction the patient faces: the first lies ahead of the second. Framing
 * requires all of them on the measured side, each with visibility at least [minVisibility].
 * Coordinates are smoothed with the 1€ filter's [filter] parameters.
 *
 * [direction] is where the movement takes the clinical angle, not the joint angle θ that
 * training's [MovementDirection] describes for exercises: the clinical angle is 180° − θ, so the
 * two move in opposite directions. Elbow flexion is [MovementDirection.INCREASING], since its
 * trial records the highest clinical angle held; elbow extension is
 * [MovementDirection.DECREASING], since its trial records the lowest.
 *
 * A trial may start once framing is valid and the phone level, within [maxTiltDeg] in pitch and
 * roll, for [readyHoldMs]. It fails without a plateau within [trialTimeoutMs], or with framing
 * lost for longer than [maxLostFramingMs].
 */
data class RomMovementConfig(
    val version: String,
    val movement: RomMovement,
    val angle: JointAngle,
    val facingPoints: List<BodyPoint>,
    val convention: AngleConvention,
    val direction: MovementDirection,
    val minVisibility: Float,
    val filter: OneEuroParameters,
    val readyHoldMs: Long,
    val maxTiltDeg: Double,
    val plateau: PlateauParameters,
    val trialTimeoutMs: Long,
    val maxLostFramingMs: Long,
) {
    /** Every body point the movement is measured with: the joint angle's, then the facing ones. */
    val requiredPoints: List<BodyPoint>
        get() = (listOf(angle.start, angle.vertex, angle.end) + facingPoints).distinct()
}

/** One ROM rules file: its version and the configuration of every ROM movement. */
class RomRules(val version: String, private val movements: Map<RomMovement, RomMovementConfig>) {
    fun forMovement(movement: RomMovement): RomMovementConfig = movements.getValue(movement)
}

/**
 * Reads and validates a ROM rules file, `rom_vX.Y.Z.json` (ADR-0006, amended): a file of its own,
 * apart from the training rules, with its own version.
 *
 * As in [RulesLoader], every field is required and none may be `null`; fields the format does not
 * define are ignored. Each ROM movement must appear exactly once. A movement names three distinct
 * body points for its joint angle (`angle_points`: start, vertex, end) and two for the direction
 * the patient faces (`facing_points`: ahead, behind), its `convention`, of which only those built
 * are accepted, and its `direction`, `INCREASING` or `DECREASING`, which is that of the clinical
 * angle, opposite to the joint angle's (see [RomMovementConfig.direction]). An invalid file, or one that
 * declares another version than the one asked for, is refused with [InvalidRulesException], which
 * the channel reports as `INVALID_CONFIG`; it is never replaced by other values.
 */
object RomRulesLoader {

    /** Parses the file the app asked for as [expectedVersion]; it must declare that version. */
    fun parse(json: String, expectedVersion: String): RomRules {
        val root = try {
            Json.parseToJsonElement(json)
        } catch (exception: SerializationException) {
            throw InvalidRulesException("Not valid JSON: ${exception.message}")
        }.asObject("the ROM rules file")

        val version = root.string("version")
        if (version != expectedVersion) throw InvalidRulesException("The file declares version $version, not $expectedVersion")
        val minVisibility = root.number("min_visibility")
        if (minVisibility !in 0.0..1.0) throw InvalidRulesException("min_visibility must be between 0 and 1")
        val filter = root.oneEuroFilter("one_euro_filter")
        val readyHoldMs = root.integer("ready_hold_ms")
        if (readyHoldMs <= 0) throw InvalidRulesException("ready_hold_ms must be positive")
        val maxTiltDeg = root.number("max_tilt_deg")
        if (maxTiltDeg <= 0 || maxTiltDeg >= 90) throw InvalidRulesException("max_tilt_deg must be a tilt between 0 and 90 degrees")
        val plateau = root.obj("plateau").let { entry ->
            PlateauParameters(
                toleranceDeg = entry.number("tolerance_deg"),
                minDurationMs = entry.integer("min_duration_ms"),
                minExcursionDeg = entry.number("min_excursion_deg"),
            )
        }
        if (plateau.toleranceDeg <= 0) throw InvalidRulesException("The plateau's tolerance_deg must be positive")
        if (plateau.minDurationMs <= 0) throw InvalidRulesException("The plateau's min_duration_ms must be positive")
        if (plateau.minExcursionDeg !in 0.0..180.0) throw InvalidRulesException("The plateau's min_excursion_deg must be from 0 to 180 degrees")
        val trialTimeoutMs = root.integer("trial_timeout_ms")
        if (trialTimeoutMs <= 0) throw InvalidRulesException("trial_timeout_ms must be positive")
        val maxLostFramingMs = root.integer("max_lost_framing_ms")
        if (maxLostFramingMs < 0) throw InvalidRulesException("max_lost_framing_ms must not be negative")

        val movements = mutableMapOf<RomMovement, RomMovementConfig>()
        for (element in root.array("movements")) {
            val entry = element.asObject("a ROM movement")
            val code = entry.string("code")
            val movement = RomMovement.fromCode(code) ?: throw InvalidRulesException("Unknown ROM movement $code")
            if (movement in movements) throw InvalidRulesException("ROM movement $code appears twice")
            val anglePoints = entry.points("angle_points", code, count = 3)
            val facingPoints = entry.points("facing_points", code, count = 2)
            val conventionCode = entry.string("convention")
            val convention = AngleConvention.fromCode(conventionCode)
                ?: throw InvalidRulesException("Unknown convention $conventionCode in $code")
            val directionCode = entry.string("direction")
            val direction = MovementDirection.entries.firstOrNull { it.name == directionCode }
                ?: throw InvalidRulesException("Unknown direction $directionCode in $code")
            movements[movement] = RomMovementConfig(
                version = version,
                movement = movement,
                angle = JointAngle(start = anglePoints[0], vertex = anglePoints[1], end = anglePoints[2]),
                facingPoints = facingPoints,
                convention = convention,
                direction = direction,
                minVisibility = minVisibility.toFloat(),
                filter = filter,
                readyHoldMs = readyHoldMs,
                maxTiltDeg = maxTiltDeg,
                plateau = plateau,
                trialTimeoutMs = trialTimeoutMs,
                maxLostFramingMs = maxLostFramingMs,
            )
        }
        val absent = RomMovement.entries - movements.keys
        if (absent.isNotEmpty()) throw InvalidRulesException("Missing ROM movements: ${absent.joinToString { it.code }}")
        return RomRules(version, movements)
    }

    /** The list [name] of [movement]: exactly [count] distinct body points, named without a side. */
    private fun JsonObject.points(name: String, movement: String, count: Int): List<BodyPoint> {
        val points = array(name).map { point ->
            val pointName = point.asString("a body point of $movement")
            BodyPoint.fromCode(pointName) ?: throw InvalidRulesException("Unknown body point $pointName in $movement")
        }
        if (points.size != count || points.distinct().size != count) {
            throw InvalidRulesException("$name of $movement must list $count distinct body points")
        }
        return points
    }
}
