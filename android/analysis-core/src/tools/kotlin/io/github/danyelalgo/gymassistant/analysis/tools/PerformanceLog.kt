package io.github.danyelalgo.gymassistant.analysis.tools

import io.github.danyelalgo.gymassistant.analysis.median
import java.nio.charset.Charset
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

/**
 * One second of the app's performance log (HU-08): the `performance` line `AnalysisController`
 * logs while it analyses. [latencyMs] is that second's median, null when no frame was analysed;
 * [analysisSize] is `<width>x<height>`, null in logs from before the size was logged.
 */
data class PerformanceSecond(
    val time: LocalDateTime,
    val fps: Double,
    val latencyMs: Int?,
    val variant: String,
    val analysisSize: String?,
)

/** Reads the performance lines of a logcat saved in `threadtime` format, the default. */
object PerformanceLog {

    /**
     * The performance seconds in [bytes], a saved logcat. Logcat lines carry no year, so the
     * caller gives [year]. The file may be UTF-8 or UTF-16 with a byte order mark, which is what
     * PowerShell 5.1's `Tee-Object` and `>` write.
     */
    fun parse(bytes: ByteArray, year: Int): List<PerformanceSecond> =
        String(bytes, charsetOf(bytes)).removePrefix("\uFEFF").lineSequence().mapNotNull { line ->
            val match = LINE.find(line) ?: return@mapNotNull null
            val (month, day, time, fps, latency, variant) = match.destructured
            PerformanceSecond(
                time = LocalDateTime.parse("$year-$month-${day}T$time"),
                fps = fps.toDouble(),
                latencyMs = latency.toIntOrNull(),
                variant = variant,
                analysisSize = match.groups[SIZE_GROUP]?.value,
            )
        }.toList()

    private fun charsetOf(bytes: ByteArray): Charset = when {
        bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte() -> Charsets.UTF_16LE
        bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte() -> Charsets.UTF_16BE
        else -> Charsets.UTF_8
    }

    private val LINE = Regex(
        """^(\d\d)-(\d\d) (\d\d:\d\d:\d\d\.\d{3}) .*AnalysisController: performance """ +
            """fps=([\d.]+) latency_ms=(\S+) variant=(\S+)(?: size=(\d+x\d+))?""",
    )
    private const val SIZE_GROUP = 7
}

/**
 * The latency of one set (RNF-01), from the performance seconds logged while it ran: from
 * [start] until one second after its last frame, when the last second's line is logged.
 * [medianMs] is the median of the per-second medians, null when no second analysed a frame.
 */
class SetLatency(
    val seconds: Int,
    val medianMs: Double?,
    val largestMs: Int?,
    val variants: Set<String>,
    val analysisSizes: Set<String>,
) {
    companion object {
        fun of(log: List<PerformanceSecond>, start: LocalDateTime, spanMs: Long): SetLatency {
            val end = start.plusNanos((spanMs + 1_000) * 1_000_000)
            val during = log.filter { !it.time.isBefore(start) && !it.time.isAfter(end) }
            val latencies = during.mapNotNull { it.latencyMs }
            return SetLatency(
                seconds = during.size,
                medianMs = median(latencies.map(Int::toDouble)),
                largestMs = latencies.maxOrNull(),
                variants = during.mapTo(sortedSetOf()) { it.variant },
                analysisSizes = during.mapNotNullTo(sortedSetOf()) { it.analysisSize },
            )
        }
    }
}

/**
 * When the set of the research-build recording named [name] started, from the date and time
 * the app puts at the start of the name (`yyyyMMdd-HHmmss_…`), on the phone's clock, the one
 * logcat uses.
 */
fun recordingStart(name: String): LocalDateTime {
    val stamp = name.substringBefore('_')
    return try {
        LocalDateTime.parse(stamp, RECORDING_TIME)
    } catch (exception: DateTimeParseException) {
        throw IllegalArgumentException("$name does not start with the yyyyMMdd-HHmmss of a research-build recording", exception)
    }
}

private val RECORDING_TIME = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")
