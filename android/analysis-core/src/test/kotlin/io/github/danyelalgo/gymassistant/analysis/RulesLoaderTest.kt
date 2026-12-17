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
        // The ROM rules files share the folder; RomRulesLoaderTest loads them.
        val shipped = rulesDir.listFiles { file -> file.name.endsWith(".json") && !file.name.startsWith("rom_") }.orEmpty()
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
    fun `the shipped rules 0_3_0 add the lat pulldown's posture rules, and framing requires the body points they use`() {
        val rules = RulesLoader.parse(File(rulesDir, "rules_v0.3.0.json").readText(), expectedVersion = "0.3.0")
        val latPulldown = rules.forExercise(Exercise.LAT_PULLDOWN)

        assertEquals(
            listOf(BodyPoint.SHOULDER, BodyPoint.ELBOW, BodyPoint.WRIST, BodyPoint.EAR, BodyPoint.NOSE, BodyPoint.HIP),
            latPulldown.requiredPoints,
        )
        assertEquals(
            listOf(
                // Marco Teórico §2.5: the wrists must not pass behind the line of the ears. In the
                // side_* recordings, as the postureMeasures tool reads them (SCRUM-68), the wrist
                // stays 0.22–0.34 trunk lengths in front of it at the turnaround of every correct
                // pull, and goes 0.13–0.23 behind it, for 700 ms or more, in every behind-the-neck
                // pull; 200 ms of persistence is 3 frames at 15 fps.
                BarBehindNeckRule(priority = 1, phases = setOf(Phase.TURNAROUND), persistenceMs = 200, wristBehindEar = 0.0),
                // Marco Teórico §2.5: a steady lean of up to about 30° is acceptable. In the same
                // recordings and tool, the trunk's lean changes by 5.0° at most in the repetitions
                // labelled correct, and by 5.8° or more in the swinging ones that stay under 30°.
                TorsoSwingRule(priority = 2, phases = setOf(Phase.OUTWARD, Phase.TURNAROUND, Phase.RETURN), maxLean = 30.0, maxLeanChange = 5.5),
            ),
            latPulldown.rules,
        )
        // The phase thresholds are those of 0.2.0.
        val previous = RulesLoader.parse(File(rulesDir, "rules_v0.2.0.json").readText(), expectedVersion = "0.2.0").forExercise(Exercise.LAT_PULLDOWN)
        assertEquals(previous.copy(version = "0.3.0", requiredPoints = latPulldown.requiredPoints, rules = latPulldown.rules), latPulldown)
        assertEquals(emptyList<PostureRule>(), rules.forExercise(Exercise.LEG_PRESS_45).rules)
        assertEquals(emptyList<PostureRule>(), rules.forExercise(Exercise.LEG_EXTENSION).rules)
    }

    @Test
    fun `the shipped rules 0_4_0 add a minimum repetition duration to the lat pulldown only, and change nothing else`() {
        val rules = RulesLoader.parse(File(rulesDir, "rules_v0.4.0.json").readText(), expectedVersion = "0.4.0")
        val previous = RulesLoader.parse(File(rulesDir, "rules_v0.3.0.json").readText(), expectedVersion = "0.3.0")

        // SCRUM-77: in the research-build set 20261217-101344_ERRORTEST-01_LAT_PULLDOWN, standing up
        // to end the set dipped the elbow to 109.5° and back into the start band in 0.27 s, and
        // counted. The quickest real pulls of the Lite fixtures, as the repetitionErrors tool reads
        // them, take 0.6 s (side_correct) and 0.9 s (side_behind-neck and side_mix).
        assertEquals(previous.forExercise(Exercise.LAT_PULLDOWN).copy(version = "0.4.0", minRepetitionMs = 400), rules.forExercise(Exercise.LAT_PULLDOWN))
        // No recordings of these yet: F2-12 and F2-13 set theirs.
        for (exercise in listOf(Exercise.LEG_PRESS_45, Exercise.LEG_EXTENSION)) {
            assertEquals(previous.forExercise(exercise).copy(version = "0.4.0"), rules.forExercise(exercise))
            assertEquals(0L, rules.forExercise(exercise).minRepetitionMs)
        }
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
        val json = validRules.replace("[\"hip\", \"knee\", \"ankle\"]", "[\"hip\", \"knee\", \"ankle\", \"ear\", \"nose\", \"heel\", \"foot_index\"]")

        val rules = RulesLoader.parse(json, expectedVersion = "0.2.0")

        assertEquals(
            listOf(BodyPoint.HIP, BodyPoint.KNEE, BodyPoint.ANKLE, BodyPoint.EAR, BodyPoint.NOSE, BodyPoint.HEEL, BodyPoint.FOOT_INDEX),
            rules.forExercise(Exercise.LEG_PRESS_45).requiredPoints,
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
        assertRejected(validRules.replace("[\"hip\", \"knee\", \"ankle\"]", "[]"))
    }

    @Test
    fun `an exercise that does not require the body points of its primary angle is rejected`() {
        assertRejected(validRules.replace("[\"shoulder\", \"elbow\", \"wrist\", \"ear\", \"nose\", \"hip\"]", "[\"shoulder\", \"wrist\", \"ear\", \"nose\", \"hip\"]"))
    }

    @Test
    fun `an exercise that does not require every body point its posture rules use is rejected, so no rule lets a repetition pass unseen`() {
        assertRejected(validRules.replace("\"wrist\", \"ear\", \"nose\", \"hip\"]", "\"wrist\", \"ear\", \"nose\"]"))
        assertRejected(validRules.replace("\"wrist\", \"ear\", \"nose\", \"hip\"]", "\"wrist\", \"ear\", \"hip\"]"))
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
        assertRejected(validRules.replace("\"min_repetition_ms\": 0,", ""))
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
    fun `a negative minimum repetition duration is rejected`() {
        assertRejected(validRules.replace("\"min_repetition_ms\": 0,", "\"min_repetition_ms\": -1,"))
    }

    @Test
    fun `a negative lost-framing limit is rejected`() {
        assertRejected(validRules.replace("\"max_lost_framing_ms\": 1000,", "\"max_lost_framing_ms\": -1,"))
    }

    @Test
    fun `an exercise without its list of posture rules is rejected`() {
        assertRejected(validRules.replace(",\n      \"rules\": []\n    },\n    {\n      \"code\": \"LAT_PULLDOWN\"", "\n    },\n    {\n      \"code\": \"LAT_PULLDOWN\""))
    }

    @Test
    fun `a posture rule this version cannot apply is rejected, rather than measured without`() {
        val legPressValgus = """{ "error_code": "LP_KNEE_VALGUS", "kind": "frame", "priority": 1, "phases": ["OUTWARD"], "persistence_ms": 200, "thresholds": {} }"""
        assertRejected(validRules.replaceFirst("\"rules\": []", "\"rules\": [$legPressValgus]"))
    }

    @Test
    fun `a posture rule of another exercise is rejected`() {
        assertRejected(validRules.replace("\"LPD_BEHIND_NECK\"", "\"LE_HIP_LIFT\""))
    }

    @Test
    fun `an unknown error code is rejected`() {
        assertRejected(validRules.replace("\"LPD_BEHIND_NECK\"", "\"LPD_GRIP_WIDTH\""))
    }

    @Test
    fun `a posture rule that appears twice is rejected`() {
        assertRejected(validRules.replace("\"LPD_TORSO_SWING\"", "\"LPD_BEHIND_NECK\""))
    }

    @Test
    fun `a posture rule declared of the other kind than the one it measures is rejected`() {
        assertRejected(validRules.replace("\"kind\": \"frame\"", "\"kind\": \"repetition\""))
        assertRejected(validRules.replace("\"kind\": \"repetition\"", "\"kind\": \"frame\""))
        assertRejected(validRules.replace("\"kind\": \"frame\"", "\"kind\": \"sometimes\""))
    }

    @Test
    fun `a frame rule needs its persistence, a time that is not negative, and a repetition rule has none`() {
        assertRejected(validRules.replace("\"persistence_ms\": 200,", ""))
        assertRejected(validRules.replace("\"persistence_ms\": 200,", "\"persistence_ms\": -1,"))
        assertRejected(validRules.replace("\"phases\": [\"OUTWARD\", \"TURNAROUND\", \"RETURN\"],", "\"phases\": [\"OUTWARD\", \"TURNAROUND\", \"RETURN\"], \"persistence_ms\": 200,"))
    }

    @Test
    fun `a priority below 1 is rejected, since 1 is the highest`() {
        assertRejected(validRules.replace("\"priority\": 2,", "\"priority\": 0,"))
    }

    @Test
    fun `a posture rule without phases, or with a phase outside the repetition's cycle, is rejected`() {
        assertRejected(validRules.replace("[\"TURNAROUND\"]", "[]"))
        assertRejected(validRules.replace("[\"TURNAROUND\"]", "[\"PULL\"]"))
        assertRejected(validRules.replace("[\"TURNAROUND\"]", "[\"IDLE\"]"))
    }

    @Test
    fun `a posture rule without one of its thresholds, or with one it does not use, is rejected`() {
        assertRejected(validRules.replace("{ \"max_lean\": 30, \"max_lean_change\": 5.5 }", "{ \"max_lean\": 30 }"))
        assertRejected(validRules.replace("{ \"wrist_behind_ear\": 0.0 }", "{ \"wrist_behind_ear\": 0.0, \"wrist_above_ear\": 0.1 }"))
        assertRejected(validRules.replace("\"max_lean\": 30", "\"max_lean\": null"))
    }

    @Test
    fun `a lean that is not from 0 to 90 degrees from the vertical, or a negative lean change, is rejected`() {
        assertRejected(validRules.replace("\"max_lean\": 30", "\"max_lean\": 95"))
        assertRejected(validRules.replace("\"max_lean\": 30", "\"max_lean\": -5"))
        assertRejected(validRules.replace("\"max_lean_change\": 5.5", "\"max_lean_change\": -1"))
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
              "min_repetition_ms": 0,
              "rules": []
            },
            {
              "code": "LAT_PULLDOWN",
              "required_points": ["shoulder", "elbow", "wrist", "ear", "nose", "hip"],
              "start_band": { "min": 125, "max": 180 },
              "limit": 110,
              "hysteresis": 10,
              "max_lost_framing_ms": 1000,
              "min_repetition_ms": 0,
              "rules": [
                {
                  "error_code": "LPD_BEHIND_NECK",
                  "kind": "frame",
                  "priority": 1,
                  "phases": ["TURNAROUND"],
                  "persistence_ms": 200,
                  "thresholds": { "wrist_behind_ear": 0.0 }
                },
                {
                  "error_code": "LPD_TORSO_SWING",
                  "kind": "repetition",
                  "priority": 2,
                  "phases": ["OUTWARD", "TURNAROUND", "RETURN"],
                  "thresholds": { "max_lean": 30, "max_lean_change": 5.5 }
                }
              ]
            },
            {
              "code": "LEG_EXTENSION",
              "required_points": ["hip", "knee", "ankle"],
              "start_band": { "min": 60, "max": 115 },
              "limit": 135,
              "hysteresis": 10,
              "max_lost_framing_ms": 1000,
              "min_repetition_ms": 0,
              "rules": []
            }
          ]
        }
    """.trimIndent()
}
