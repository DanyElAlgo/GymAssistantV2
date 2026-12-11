package io.github.danyelalgo.gymassistant.analysis.tools

import java.io.File
import java.util.Locale
import kotlin.system.exitProcess

/**
 * Prints, as a Markdown table, how far the primary angle moves when each of the author's videos
 * is analysed with Lite instead of Full, then the same over all videos measured on the same side with both, pooled: a figure of
 * SCRUM-55's model-variant ADR. `tools/video_recordings/compare_variants.py` makes the
 * recordings and runs it.
 *
 * Arguments: `<Full directory> <Lite directory>`, holding the analysed recordings of the same
 * videos under the same names.
 */
fun main(args: Array<String>) {
    if (args.size != 2) {
        System.err.println("Usage: compareVariants <Full directory> <Lite directory>")
        exitProcess(2)
    }
    val fullFiles = recordingFiles(listOf(args[0]))
    val liteDir = File(args[1])

    utf8Out.println("| Video | Frames | Side (Full / Lite) | Angle frames | Median | P95 | Largest | Angle only with Full / Lite |")
    utf8Out.println("| --- | --- | --- | --- | --- | --- | --- | --- |")
    val comparisons = fullFiles.associate { fullFile ->
        val liteFile = File(liteDir, fullFile.name)
        require(liteFile.isFile) { "No Lite recording ${liteFile.absolutePath} for ${fullFile.name}" }
        val comparison = VariantComparison.compare(readRecordingFile(fullFile), readRecordingFile(liteFile))
        val differences = comparison.differences
        utf8Out.println(
            "| ${recordingName(fullFile)} | ${comparison.frames} | ${comparison.fullSide?.code ?: "none"} / ${comparison.liteSide?.code ?: "none"} | " +
                "${differences.valuesDeg.size} | ${degrees(differences.medianDeg)} | ${degrees(differences.p95Deg)} | " +
                "${degrees(differences.maxDeg)} | ${comparison.angleOnlyWithFull} / ${comparison.angleOnlyWithLite} |",
        )
        recordingName(fullFile) to comparison
    }
    // Angles of different elbows don't compare, so a video measured on another side stays out of the pooled figures.
    val (sameSide, otherSide) = comparisons.entries.partition { (_, comparison) -> comparison.fullSide == comparison.liteSide }
    val pooled = AngleDifferences(sameSide.flatMap { (_, comparison) -> comparison.differences.valuesDeg })
    utf8Out.println()
    utf8Out.println(
        "All ${sameSide.size} videos measured on the same side, ${pooled.valuesDeg.size} frames with both angles: " +
            "median ${degrees(pooled.medianDeg)}, P95 ${degrees(pooled.p95Deg)}, largest ${degrees(pooled.maxDeg)}",
    )
    if (otherSide.isNotEmpty()) {
        utf8Out.println("Measured another side with Lite, left out above: ${otherSide.joinToString { it.key }}")
    }
}

private fun degrees(value: Double?) = value?.let { String.format(Locale.ROOT, "%.2f°", it) } ?: "none"
