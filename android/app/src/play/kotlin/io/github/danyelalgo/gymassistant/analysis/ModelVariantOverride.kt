package io.github.danyelalgo.gymassistant.analysis

/**
 * The Play build always analyses with [ModelVariant.FIXED]: the override exists only in the
 * research build (ADR-0013), so this version has none.
 */
fun readModelVariantOverride(): String? = null
