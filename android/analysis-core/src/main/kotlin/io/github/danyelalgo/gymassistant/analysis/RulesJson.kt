package io.github.danyelalgo.gymassistant.analysis

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull

// Reading the fields of a rules file, training's or ROM's (ADR-0006): every one is required and
// none may be null, and a field of the wrong type refuses the file with [InvalidRulesException].

internal fun JsonObject.field(name: String): JsonElement {
    val value = get(name) ?: throw InvalidRulesException("Missing field $name")
    if (value is JsonNull) throw InvalidRulesException("Field $name is null")
    return value
}

internal fun JsonObject.string(name: String) = field(name).asString(name)

internal fun JsonObject.number(name: String): Double =
    (field(name) as? JsonPrimitive)?.takeUnless { it.isString }?.doubleOrNull
        ?: throw InvalidRulesException("Field $name must be a number")

/** A joint angle, in degrees. */
internal fun JsonObject.angle(name: String): Double =
    number(name).also { if (it !in 0.0..180.0) throw InvalidRulesException("Field $name must be a joint angle from 0 to 180") }

internal fun JsonObject.integer(name: String): Long =
    (field(name) as? JsonPrimitive)?.takeUnless { it.isString }?.longOrNull
        ?: throw InvalidRulesException("Field $name must be an integer")

internal fun JsonObject.obj(name: String): JsonObject = field(name).asObject(name)

internal fun JsonObject.array(name: String): JsonArray =
    field(name) as? JsonArray ?: throw InvalidRulesException("Field $name must be a list")

internal fun JsonElement.asObject(what: String): JsonObject =
    this as? JsonObject ?: throw InvalidRulesException("Expected an object for $what")

internal fun JsonElement.asString(what: String): String =
    (this as? JsonPrimitive)?.takeIf { it.isString }?.content
        ?: throw InvalidRulesException("Expected text for $what")

/** The 1€ filter's parameters in the object [name]: positive cutoffs and a beta not below 0. */
internal fun JsonObject.oneEuroFilter(name: String): OneEuroParameters {
    val filter = obj(name).let { entry ->
        OneEuroParameters(
            minCutoffHz = entry.number("min_cutoff_hz"),
            beta = entry.number("beta"),
            dCutoffHz = entry.number("d_cutoff_hz"),
        )
    }
    if (filter.minCutoffHz <= 0 || filter.dCutoffHz <= 0) throw InvalidRulesException("The 1€ filter cutoffs must be positive")
    if (filter.beta < 0) throw InvalidRulesException("The 1€ filter beta must not be negative")
    return filter
}
