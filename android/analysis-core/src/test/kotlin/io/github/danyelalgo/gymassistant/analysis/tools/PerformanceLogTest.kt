package io.github.danyelalgo.gymassistant.analysis.tools

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.LocalDateTime

class PerformanceLogTest {

    @Test
    fun `a logcat saved by PowerShell as UTF-16 is read like one saved as UTF-8`() {
        val text = LINES.joinToString("\r\n")
        val utf16 = byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + text.toByteArray(Charsets.UTF_16LE)

        assertEquals(PerformanceLog.parse(text.toByteArray(Charsets.UTF_8), YEAR), PerformanceLog.parse(utf16, YEAR))
        assertEquals(4, PerformanceLog.parse(utf16, YEAR).size)
    }

    @Test
    fun `each performance line gives its time, frame rate, latency, variant and analysis size, and other lines are skipped`() {
        val seconds = PerformanceLog.parse(LINES.joinToString("\n").toByteArray(), YEAR)

        assertEquals(
            PerformanceSecond(LocalDateTime.of(YEAR, 12, 10, 17, 17, 51, 343_000_000), 16.2, 190, "LITE", "360x480"),
            seconds[0],
        )
        // A line from before the analysis size was logged, and a second with no frame analysed.
        assertNull(seconds[2].analysisSize)
        assertNull(seconds[3].latencyMs)
    }

    @Test
    fun `a set's latency is the median of the seconds logged from its start to its last frame`() {
        val seconds = PerformanceLog.parse(LINES.joinToString("\n").toByteArray(), YEAR)

        val latency = SetLatency.of(seconds, start = LocalDateTime.of(YEAR, 12, 10, 17, 17, 50), spanMs = 3_000)

        // The line at 17:17:56 falls after the set and is left out.
        assertEquals(3, latency.seconds)
        assertEquals(200.0, latency.medianMs)
        assertEquals(210, latency.largestMs)
        assertEquals(setOf("LITE"), latency.variants)
        assertEquals(setOf("360x480"), latency.analysisSizes)
    }

    @Test
    fun `a set with no line logged has no latency`() {
        val latency = SetLatency.of(emptyList(), start = LocalDateTime.of(YEAR, 12, 10, 17, 17, 50), spanMs = 3_000)

        assertEquals(0, latency.seconds)
        assertNull(latency.medianMs)
    }

    @Test
    fun `a recording's start time and year come from its name`() {
        assertEquals(
            LocalDateTime.of(2026, 12, 10, 17, 17, 50),
            recordingStart("20261210-171750_DEV01_LAT_PULLDOWN"),
        )
        assertThrows<IllegalArgumentException> { recordingStart("side_correct") }
    }

    private companion object {
        const val YEAR = 2026
        val LINES = listOf(
            "--------- beginning of main",
            "12-10 17:17:51.343  3746  3746 I AnalysisController: performance fps=16.2 latency_ms=190 variant=LITE size=360x480",
            "12-10 17:17:52.344  3746  3746 I AnalysisController: performance fps=15.8 latency_ms=210 variant=LITE size=360x480",
            "12-10 17:17:52.900  3746  3790 W PoseEstimator: GPU delegate unavailable, using the CPU",
            "12-10 17:17:53.345  3746  3746 I AnalysisController: performance fps=15.1 latency_ms=200 variant=LITE",
            "12-10 17:17:56.346  3746  3746 I AnalysisController: performance fps=0.0 latency_ms=null variant=LITE size=360x480",
        )
    }
}
