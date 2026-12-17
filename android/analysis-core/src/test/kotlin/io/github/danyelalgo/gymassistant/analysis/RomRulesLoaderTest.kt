package io.github.danyelalgo.gymassistant.analysis

import org.junit.jupiter.api.Assertions.assertDoesNotThrow
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.io.File

class RomRulesLoaderTest {

    private val rulesDir = File(System.getProperty("rulesDir"))

    @Test
    fun `every ROM rules file the app ships is valid and declares the version in its name`() {
        val shipped = rulesDir.listFiles { file -> file.name.startsWith("rom_") }.orEmpty()
        assertTrue(shipped.isNotEmpty(), "No ROM rules files in $rulesDir")

        for (file in shipped) {
            val version = Regex("""rom_v(.+)\.json""").matchEntire(file.name)?.groupValues?.get(1)
            assertNotNull(version, "${file.name} is not named rom_v<version>.json")
            assertDoesNotThrow({ RomRulesLoader.parse(file.readText(), expectedVersion = version!!) }, file.name)
        }
    }

    @Test
    fun `the shipped provisional ROM rules 0_1_0 measure both elbow movements on the arm, facing by the nose and the ear`() {
        val rules = RomRulesLoader.parse(File(rulesDir, "rom_v0.1.0.json").readText(), expectedVersion = "0.1.0")

        // ADR-0016 and SCRUM-85: the draft's values where it gives them (2.0° margin, 1000 ms, 10 000 ms
        // timeout, 0.6 visibility, 3.0° tilt, 2000 ms ready hold), plus a 30° excursion and 1000 ms of lost
        // framing; the 1€ filter starts at training's values (Casiez et al., 2012).
        val flexion = RomMovementConfig(
            version = "0.1.0",
            movement = RomMovement.ELBOW_FLEXION,
            angle = JointAngle(BodyPoint.SHOULDER, BodyPoint.ELBOW, BodyPoint.WRIST),
            facingPoints = listOf(BodyPoint.NOSE, BodyPoint.EAR),
            convention = AngleConvention.SIGNED_SUPPLEMENT,
            direction = MovementDirection.INCREASING,
            minVisibility = 0.6f,
            filter = OneEuroParameters(minCutoffHz = 1.0, beta = 0.0, dCutoffHz = 1.0),
            readyHoldMs = 2_000,
            maxTiltDeg = 3.0,
            plateau = PlateauParameters(toleranceDeg = 2.0, minDurationMs = 1_000, minExcursionDeg = 30.0),
            trialTimeoutMs = 10_000,
            maxLostFramingMs = 1_000,
        )
        assertEquals("0.1.0", rules.version)
        assertEquals(flexion, rules.forMovement(RomMovement.ELBOW_FLEXION))
        // An extension trial records the lowest angle held.
        assertEquals(
            flexion.copy(movement = RomMovement.ELBOW_EXTENSION, direction = MovementDirection.DECREASING),
            rules.forMovement(RomMovement.ELBOW_EXTENSION),
        )
        assertEquals(
            listOf(BodyPoint.SHOULDER, BodyPoint.ELBOW, BodyPoint.WRIST, BodyPoint.NOSE, BodyPoint.EAR),
            flexion.requiredPoints,
        )
    }

    @Test
    fun `the example the rejection tests alter is itself valid`() {
        RomRulesLoader.parse(validRomRules, expectedVersion = "0.1.0")
    }

    @Test
    fun `a file that declares another version than the one asked for is rejected`() {
        assertThrows<InvalidRulesException> { RomRulesLoader.parse(validRomRules, expectedVersion = "0.2.0") }
    }

    @Test
    fun `a file that is not JSON is rejected`() {
        assertRejected("{ \"version\": ")
    }

    @Test
    fun `an unknown convention is rejected, among them the drafts' unsigned SUPPLEMENT`() {
        assertRejected(validRomRules.replaceFirst("\"SIGNED_SUPPLEMENT\"", "\"SUPPLEMENT\""))
        assertRejected(validRomRules.replaceFirst("\"SIGNED_SUPPLEMENT\"", "\"DIRECT\""))
    }

    @Test
    fun `an unknown direction is rejected`() {
        assertRejected(validRomRules.replaceFirst("\"INCREASING\"", "\"UP\""))
    }

    @Test
    fun `an unknown ROM movement is rejected`() {
        assertRejected(validRomRules.replace("\"ELBOW_EXTENSION\"", "\"KNEE_FLEXION\""))
    }

    @Test
    fun `a ROM movement that appears twice, or is missing, is rejected`() {
        assertRejected(validRomRules.replace("\"ELBOW_EXTENSION\"", "\"ELBOW_FLEXION\""))
        assertRejected(validRomRules.substringBefore(",\n    {\n      \"code\": \"ELBOW_EXTENSION\"") + "\n  ]\n}")
    }

    @Test
    fun `a missing or null field is rejected, since every version has concrete values`() {
        assertRejected(validRomRules.replace("\"ready_hold_ms\": 2000,", ""))
        assertRejected(validRomRules.replace("\"max_tilt_deg\": 3.0", "\"max_tilt_deg\": null"))
        assertRejected(validRomRules.replace("\"min_excursion_deg\": 30.0", "\"min_excursion_deg\": null"))
        assertRejected(validRomRules.replace(Regex(""""one_euro_filter": \{[^}]*},"""), ""))
    }

    @Test
    fun `a body point named with its side, or unknown, is rejected`() {
        assertRejected(validRomRules.replaceFirst("\"wrist\"", "\"left_wrist\""))
        assertRejected(validRomRules.replaceFirst("\"ear\"", "\"chin\""))
    }

    @Test
    fun `a joint angle without exactly three distinct body points, or facing points other than two, is rejected`() {
        assertRejected(validRomRules.replaceFirst("[\"shoulder\", \"elbow\", \"wrist\"]", "[\"shoulder\", \"elbow\"]"))
        assertRejected(validRomRules.replaceFirst("[\"shoulder\", \"elbow\", \"wrist\"]", "[\"shoulder\", \"elbow\", \"elbow\"]"))
        assertRejected(validRomRules.replaceFirst("[\"nose\", \"ear\"]", "[\"nose\"]"))
    }

    @Test
    fun `values out of their range are rejected`() {
        assertRejected(validRomRules.replace("\"min_visibility\": 0.6", "\"min_visibility\": 1.5"))
        assertRejected(validRomRules.replace("\"ready_hold_ms\": 2000", "\"ready_hold_ms\": 0"))
        assertRejected(validRomRules.replace("\"max_tilt_deg\": 3.0", "\"max_tilt_deg\": 0"))
        assertRejected(validRomRules.replace("\"tolerance_deg\": 2.0", "\"tolerance_deg\": -2.0"))
        assertRejected(validRomRules.replace("\"min_duration_ms\": 1000", "\"min_duration_ms\": 0"))
        assertRejected(validRomRules.replace("\"min_excursion_deg\": 30.0", "\"min_excursion_deg\": 200.0"))
        assertRejected(validRomRules.replace("\"trial_timeout_ms\": 10000", "\"trial_timeout_ms\": 0"))
        assertRejected(validRomRules.replace("\"max_lost_framing_ms\": 1000", "\"max_lost_framing_ms\": -1"))
    }

    @Test
    fun `a number written as text is rejected`() {
        assertRejected(validRomRules.replace("\"trial_timeout_ms\": 10000", "\"trial_timeout_ms\": \"10000\""))
    }

    private fun assertRejected(json: String) {
        assertThrows<InvalidRulesException> { RomRulesLoader.parse(json, expectedVersion = "0.1.0") }
    }

    private val validRomRules = """
        {
          "version": "0.1.0",
          "min_visibility": 0.6,
          "one_euro_filter": { "min_cutoff_hz": 1.0, "beta": 0.0, "d_cutoff_hz": 1.0 },
          "ready_hold_ms": 2000,
          "max_tilt_deg": 3.0,
          "plateau": { "tolerance_deg": 2.0, "min_duration_ms": 1000, "min_excursion_deg": 30.0 },
          "trial_timeout_ms": 10000,
          "max_lost_framing_ms": 1000,
          "movements": [
            {
              "code": "ELBOW_FLEXION",
              "angle_points": ["shoulder", "elbow", "wrist"],
              "facing_points": ["nose", "ear"],
              "convention": "SIGNED_SUPPLEMENT",
              "direction": "INCREASING"
            },
            {
              "code": "ELBOW_EXTENSION",
              "angle_points": ["shoulder", "elbow", "wrist"],
              "facing_points": ["nose", "ear"],
              "convention": "SIGNED_SUPPLEMENT",
              "direction": "DECREASING"
            }
          ]
        }
    """.trimIndent()
}
