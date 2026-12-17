package io.github.danyelalgo.gymassistant.analysis.tools

import io.github.danyelalgo.gymassistant.analysis.RulesLoader
import java.io.File
import java.util.Locale
import kotlin.system.exitProcess

/**
 * Prints, as a Markdown table, what the lat pulldown's posture rules measure in each repetition
 * of each recording given ([PostureMeasures]), analysed with the shipped rules file of the
 * version given: the figures its provisional thresholds are read off (SCRUM-68).
 *
 * Arguments: `<rules version> <recording or directory>...`. A directory stands for its `.csv`
 * and `.csv.gz` recordings.
 */
fun main(args: Array<String>) {
    if (args.size < 2) {
        System.err.println("Usage: postureMeasures <rules version> <recording or directory>...")
        exitProcess(2)
    }
    val rulesVersion = args[0]
    val rulesDir = File(System.getProperty("rulesDir") ?: error("The rulesDir system property is not set"))
    val rules = RulesLoader.parse(File(rulesDir, "rules_v$rulesVersion.json").readText(), expectedVersion = rulesVersion)

    utf8Out.println("| Recording | Repetition | Wrist behind ear at turnaround (trunk lengths) | Longest behind (ms) | Lean (°) | Lean change (°) | Errors |")
    utf8Out.println("| --- | --- | --- | --- | --- | --- | --- |")
    for (file in recordingFiles(args.drop(1))) {
        val recording = readRecordingFile(file)
        for (measures in PostureMeasures.of(recording, rules.forExercise(recording.header.setExercise()))) {
            utf8Out.println(
                "| ${recordingName(file)} | ${measures.number} | ${measures.mostWristBehindEar?.let { format(it, 3) } ?: "none"} | " +
                    "${measures.longestBehindEarMs} | ${format(measures.leastLean, 1)} to ${format(measures.mostLean, 1)} | " +
                    "${format(measures.leanChange, 1)} | ${measures.errors.joinToString { it.code }} |",
            )
        }
    }
}

private fun format(value: Double, decimals: Int) = String.format(Locale.ROOT, "%.${decimals}f", value)
