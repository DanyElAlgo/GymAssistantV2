package io.github.danyelalgo.gymassistant.analysis.tools

import io.github.danyelalgo.gymassistant.analysis.RecordingHeader
import java.util.Locale
import kotlin.system.exitProcess

/**
 * Prints the set frame rate (GLOSSARY) of each research-build recording given, as a Markdown
 * table, then, per model variant, whether every set reached [SetFrameRate.TARGET_FPS]: the
 * figures SCRUM-55 chooses the variant with and RNF-03 is judged on. Latency is not in the
 * recordings; it comes from the app's performance log.
 *
 * Arguments: `<recording or directory>...`. A directory stands for its `.csv` and `.csv.gz`
 * recordings.
 */
fun main(args: Array<String>) {
    val files = recordingFiles(args.toList())
    if (files.isEmpty()) {
        System.err.println("Usage: setFrameRates <recording or directory>...")
        exitProcess(2)
    }
    val sets = files.map { file ->
        val recording = readRecordingFile(file)
        MeasuredSet(recordingName(file), recording.header, SetFrameRate.of(recording))
    }

    utf8Out.println("| Recording | Exercise | Model | Frames | Span (s) | Set frame rate | Seconds below ${SetFrameRate.TARGET_FPS} |")
    utf8Out.println("| --- | --- | --- | --- | --- | --- | --- |")
    for ((name, header, rate) in sets) {
        val share = if (rate.wholeSeconds == 0) 0.0 else rate.secondsBelowTarget * 100.0 / rate.wholeSeconds
        utf8Out.println(
            "| $name | ${header.setExercise().code} | ${header.modelVariant} | ${rate.frames} | ${format(rate.spanMs / 1000.0)} | " +
                "${format(rate.framesPerSecond)} | ${rate.secondsBelowTarget} of ${rate.wholeSeconds} (${format(share)} %) |",
        )
    }
    utf8Out.println()
    for ((variant, ofVariant) in sets.groupBy { it.header.modelVariant }) {
        val missed = ofVariant.filterNot { it.rate.meetsTarget }.map { it.name }
        val verdict = if (missed.isEmpty()) "every set reached ${SetFrameRate.TARGET_FPS}" else "below ${SetFrameRate.TARGET_FPS} in ${missed.joinToString()}"
        utf8Out.println("$variant: ${ofVariant.size} sets, $verdict")
    }
}

/** One recording's set frame rate, under the recording's [name]. */
private data class MeasuredSet(val name: String, val header: RecordingHeader, val rate: SetFrameRate)

private fun format(value: Double) = String.format(Locale.ROOT, "%.1f", value)
