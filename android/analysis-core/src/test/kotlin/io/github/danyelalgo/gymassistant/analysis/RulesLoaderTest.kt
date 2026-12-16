package io.github.danyelalgo.gymassistant.analysis

import org.junit.jupiter.api.Assertions.assertDoesNotThrow
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.io.File

class RulesLoaderTest {

    private val rulesDir = File(System.getProperty("rulesDir"))

    @Test
    fun `every rules file the app ships is valid and declares the version in its name`() {
        val shipped = rulesDir.listFiles { file -> file.name.endsWith(".json") }.orEmpty()
        assertTrue(shipped.isNotEmpty(), "No rules files in $rulesDir")

        for (file in shipped) {
            val version = Regex("""rules_v(.+)\.json""").matchEntire(file.name)?.groupValues?.get(1)
            assertNotNull(version, "${file.name} is not named rules_v<version>.json")
            assertDoesNotThrow({ RulesLoader.parse(file.readText(), expectedVersion = version!!) }, file.name)
        }
    }

    @Test
    fun `the shipped provisional rules file loads the lat pulldown's phase thresholds as joint angles`() {
        val json = File(rulesDir, "rules_v0.2.0.json").readText()

        val rules = RulesLoader.parse(json, expectedVersion = "0.2.0")

        assertEquals("0.2.0", rules.version)
        assertEquals(
            ExerciseConfig(
                version = "0.2.0",
                exercise = Exercise.LAT_PULLDOWN,
                requiredPoints = listOf(BodyPoint.SHOULDER, BodyPoint.ELBOW, BodyPoint.WRIST),
                minVisibility = 0.5f,
                minValidFramingMs = 2_000,
                // The starting values Casiez et al. (2012) suggest, until F4 calibrates them.
                filter = OneEuroParameters(minCutoffHz = 1.0, beta = 0.0, dCutoffHz = 1.0),
                // Read off the filtered elbow angle of the Lite lat pulldown fixtures with repetitions, past
                // their opening pull (SCRUM-64): between pulls it comes back to 133° or more, and every full
                // pull goes below 99°.
                startBand = AngleBand(min = 125.0, max = 180.0),
                limit = 110.0,
                hysteresis = 10.0,
                maxLostFramingMs = 1_000,
            ),
            rules.forExercise(Exercise.LAT_PULLDOWN),
        )
        assertEquals(listOf(BodyPoint.HIP, BodyPoint.KNEE, BodyPoint.ANKLE), rules.forExercise(Exercise.LEG_PRESS_45).requiredPoints)
        assertEquals(listOf(BodyPoint.HIP, BodyPoint.KNEE, BodyPoint.ANKLE), rules.forExercise(Exercise.LEG_EXTENSION).requiredPoints)
    }

    @Test
    fun `the movement's direction follows the limit, so the leg extension's knee opens, the leg press's closes`() {
        val rules = RulesLoader.parse(File(rulesDir, "rules_v0.2.0.json").readText(), expectedVersion = "0.2.0")

        assertEquals(MovementDirection.INCREASING, rules.forExercise(Exercise.LEG_EXTENSION).direction)
        assertEquals(MovementDirection.DECREASING, rules.forExercise(Exercise.LEG_PRESS_45).direction)
        assertEquals(MovementDirection.DECREASING, rules.forExercise(Exercise.LAT_PULLDOWN).direction)
    }

    @Test
    fun `the example the rejection tests alter is itself valid`() {
        RulesLoader.parse(validRules, expectedVersion = "0.2.0")
    }

    @Test
    fun `a file that declares another version than the one asked for is rejected`() {
        assertThrows<InvalidRulesException> { RulesLoader.parse(validRules, expectedVersion = "0.1.0") }
    }

    @Test
    fun `a value left null is rejected, since every version has concrete values`() {
        assertRejected(validRules.replace("\"min_visibility\": 0.5", "\"min_visibility\": null"))
    }

    @Test
    fun `an unknown exercise is rejected`() {
        assertRejected(validRules.replace("\"LEG_EXTENSION\"", "\"BENCH_PRESS\""))
    }

    @Test
    fun `a missing field is rejected`() {
        assertRejected(validRules.replace("\"min_valid_framing_ms\": 2000,", ""))
    }

    @Test
    fun `the ear, the nose, the heel and the foot index can be required`() {
        val json = validRules.replace("[\"shoulder\", \"elbow\", \"wrist\"]", "[\"ear\", \"nose\", \"heel\", \"foot_index\"]")

        val rules = RulesLoader.parse(json, expectedVersion = "0.2.0")

        assertEquals(
            listOf(BodyPoint.EAR, BodyPoint.NOSE, BodyPoint.HEEL, BodyPoint.FOOT_INDEX),
            rules.forExercise(Exercise.LAT_PULLDOWN).requiredPoints,
        )
    }

    @Test
    fun `a body point named with its side, or unknown, is rejected`() {
        assertRejected(validRules.replace("\"wrist\"", "\"left_wrist\""))
    }

    @Test
    fun `a file without one of the three exercises is rejected`() {
        val withoutLegExtension = validRules.substringBefore(",\n    {\n      \"code\": \"LEG_EXTENSION\"") + "\n  ]\n}"

        assertRejected(withoutLegExtension)
    }

    @Test
    fun `a visibility outside 0 to 1 is rejected`() {
        assertRejected(validRules.replace("\"min_visibility\": 0.5", "\"min_visibility\": 1.5"))
    }

    @Test
    fun `a framing duration that is not positive is rejected`() {
        assertRejected(validRules.replace("\"min_valid_framing_ms\": 2000", "\"min_valid_framing_ms\": 0"))
    }

    @Test
    fun `an exercise that appears twice is rejected`() {
        assertRejected(validRules.replace("\"LEG_EXTENSION\"", "\"LEG_PRESS_45\""))
    }

    @Test
    fun `an exercise without required body points is rejected`() {
        assertRejected(validRules.replace("[\"shoulder\", \"elbow\", \"wrist\"]", "[]"))
    }

    @Test
    fun `a file without the 1€ filter parameters is rejected`() {
        assertRejected(validRules.replace(Regex(""""one_euro_filter": \{[^}]*},"""), ""))
    }

    @Test
    fun `a filter parameter left null is rejected`() {
        assertRejected(validRules.replace("\"beta\": 0.0", "\"beta\": null"))
    }

    @Test
    fun `a filter cutoff that is not positive is rejected`() {
        assertRejected(validRules.replace("\"min_cutoff_hz\": 1.0", "\"min_cutoff_hz\": 0"))
        assertRejected(validRules.replace("\"d_cutoff_hz\": 1.0", "\"d_cutoff_hz\": -1"))
    }

    @Test
    fun `a negative filter beta is rejected`() {
        assertRejected(validRules.replace("\"beta\": 0.0", "\"beta\": -0.1"))
    }

    @Test
    fun `a file without the phase thresholds is rejected`() {
        assertRejected(validRules.replace("\"limit\": 110,", ""))
        assertRejected(validRules.replace("\"hysteresis\": 10,", ""))
        assertRejected(validRules.replace(Regex(""""start_band": \{[^}]*},"""), ""))
        assertRejected(validRules.replace("\"max_lost_framing_ms\": 1000,", ""))
    }

    @Test
    fun `a start band whose minimum is above its maximum is rejected`() {
        assertRejected(validRules.replace("\"start_band\": { \"min\": 125, \"max\": 180 }", "\"start_band\": { \"min\": 180, \"max\": 125 }"))
    }

    @Test
    fun `a limit inside the start band is rejected, since the movement would have no direction`() {
        assertRejected(validRules.replace("\"limit\": 110,", "\"limit\": 150,"))
    }

    @Test
    fun `an angle outside 0 to 180 degrees is rejected, since every angle is a joint angle`() {
        assertRejected(validRules.replace("\"max\": 180", "\"max\": 200"))
        assertRejected(validRules.replace("\"limit\": 110,", "\"limit\": -10,"))
    }

    @Test
    fun `a hysteresis that is not positive is rejected`() {
        assertRejected(validRules.replace("\"hysteresis\": 10,", "\"hysteresis\": 0,"))
    }

    @Test
    fun `a negative lost-framing limit is rejected`() {
        assertRejected(validRules.replace("\"max_lost_framing_ms\": 1000,", "\"max_lost_framing_ms\": -1,"))
    }

    @Test
    fun `an exercise without its list of posture rules is rejected`() {
        assertRejected(validRules.replace(",\n      \"rules\": []", ""))
    }

    @Test
    fun `a posture rule this version cannot apply is rejected, rather than measured without`() {
        assertRejected(validRules.replace("\"rules\": []", "\"rules\": [{ \"error_code\": \"LPD_TORSO_SWING\" }]"))
    }

    @Test
    fun `text that is not JSON is rejected`() {
        assertRejected("{ \"version\": ")
    }

    private fun assertRejected(json: String) {
        assertThrows<InvalidRulesException> { RulesLoader.parse(json, expectedVersion = "0.2.0") }
    }

    private val validRules = """
        {
          "version": "0.2.0",
          "min_visibility": 0.5,
          "min_valid_framing_ms": 2000,
          "one_euro_filter": {
            "min_cutoff_hz": 1.0,
            "beta": 0.0,
            "d_cutoff_hz": 1.0
          },
          "feedback": {
            "cooldown_ms": 3000,
            "display_ms": 2000
          },
          "exercises": [
            {
              "code": "LEG_PRESS_45",
              "required_points": ["hip", "knee", "ankle"],
              "start_band": { "min": 145, "max": 180 },
              "limit": 115,
              "hysteresis": 10,
              "max_lost_framing_ms": 1000,
              "rules": []
            },
            {
              "code": "LAT_PULLDOWN",
              "required_points": ["shoulder", "elbow", "wrist"],
              "start_band": { "min": 125, "max": 180 },
              "limit": 110,
              "hysteresis": 10,
              "max_lost_framing_ms": 1000,
              "rules": []
            },
            {
              "code": "LEG_EXTENSION",
              "required_points": ["hip", "knee", "ankle"],
              "start_band": { "min": 60, "max": 115 },
              "limit": 135,
              "hysteresis": 10,
              "max_lost_framing_ms": 1000,
              "rules": []
            }
          ]
        }
    """.trimIndent()
}
