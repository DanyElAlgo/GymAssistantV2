package io.github.danyelalgo.gymassistant.analysis

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ModelVariantTest {

    @Test
    fun `without an override a workout session uses Lite, the fixed variant`() {
        assertEquals(ModelVariant.LITE, ModelVariant.forSession(override = null, onInvalid = { error("No warning expected") }))
    }

    @Test
    fun `the research override names the variant, whatever its case or surrounding spaces`() {
        val noWarning: (String) -> Unit = { error("No warning expected") }

        assertEquals(ModelVariant.FULL, ModelVariant.forSession("full", noWarning))
        assertEquals(ModelVariant.FULL, ModelVariant.forSession(" FULL ", noWarning))
        assertEquals(ModelVariant.LITE, ModelVariant.forSession("Lite", noWarning))
    }

    @Test
    fun `a blank override, as a cleared property reads, counts as none`() {
        assertEquals(ModelVariant.LITE, ModelVariant.forSession("  ", onInvalid = { error("No warning expected") }))
    }

    @Test
    fun `an invalid override is ignored and reported, so the workout session uses the fixed variant`() {
        val reported = mutableListOf<String>()

        val variant = ModelVariant.forSession("heavy", onInvalid = reported::add)

        assertEquals(ModelVariant.LITE, variant)
        assertEquals(listOf("heavy"), reported)
    }
}
