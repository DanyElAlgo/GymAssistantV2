package io.github.danyelalgo.gymassistant.analysis

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class PoseModelChoiceTest {

    @Test
    fun `an override changed after the choice does not change the variant of later sets`() {
        var property = "full"
        val choice = PoseModelChoice(readOverride = { property }, onInvalidOverride = { error("No warning expected") })

        property = "lite"

        assertEquals(ModelVariant.FULL, choice.variant)
    }
}
