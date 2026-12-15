package io.github.danyelalgo.gymassistant.analysis.tools

import java.io.File
import java.util.Locale
import kotlin.system.exitProcess

/**
 * Prints, as a Markdown table, the latency (RNF-01) of each research-build recording given,
 * from a logcat saved while the sets ran: the median of the performance seconds logged during
 * each set, its largest second, and the model variant and analysis size the log reports. The
 * frame rate stays with `setFrameRates`, which measures it from the recordings themselves.
 *
 * Arguments: `<logcat file> <recording or directory>...`. See docs/phone-measurement.md.
 */
fun main(args: Array<String>) {
    if (args.size < 2) {
        System.err.println("Usage: setLatencies <logcat file> <recording or directory>...")
        exitProcess(2)
    }
    val logcat = File(args[0])
    require(logcat.isFile) { "No such file: ${logcat.absolutePath}" }
    val files = recordingFiles(args.drop(1))
    val bytes = logcat.readBytes()
    val logs = files.map { recordingStart(recordingName(it)).year }.distinct().associateWith { PerformanceLog.parse(bytes, it) }
    if (logs.values.all { it.isEmpty() }) {
        System.err.println("No performance lines in ${logcat.absolutePath}; was it saved from `adb logcat` while the sets ran?")
        exitProcess(1)
    }

    utf8Out.println("| Recording | Seconds logged | Median latency (ms) | Largest second (ms) | Model | Analysis size |")
    utf8Out.println("| --- | --- | --- | --- | --- | --- |")
    for (file in files) {
        val name = recordingName(file)
        val recording = readRecordingFile(file)
        val start = recordingStart(name)
        val timestamps = recording.frames.map { it.timestampMs }
        val spanMs = if (timestamps.size < 2) 0 else timestamps.last() - timestamps.first()
        val latency = SetLatency.of(logs.getValue(start.year), start, spanMs)
        utf8Out.println(
            "| $name | ${latency.seconds} | ${latency.medianMs?.let(::format) ?: "none"} | ${latency.largestMs ?: "none"} | " +
                "${latency.variants.joinToString().ifEmpty { "none" }} | ${latency.analysisSizes.joinToString().ifEmpty { "not logged" }} |",
        )
    }
}

private fun format(value: Double) = String.format(Locale.ROOT, "%.0f", value)
