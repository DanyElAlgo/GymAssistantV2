package io.github.danyelalgo.gymassistant.analysis.tools

import io.github.danyelalgo.gymassistant.analysis.RulesLoader
import java.io.File
import java.util.Locale
import kotlin.system.exitProcess

/**
 * Prints, for each analysed landmark recording given, its repetitions and their posture errors
 * as the app decided them ([SetRepetitions]), as a Markdown table, then the set's correct share,
 * how many repetitions carry each error, and what was not counted. Each recording is read with the
 * minimum repetition duration of the rules version it was analysed with.
 *
 * Arguments: `<recording or directory>...`. A directory stands for its `.csv` and `.csv.gz`
 * recordings.
 */
fun main(args: Array<String>) {
    val files = recordingFiles(args.toList())
    if (files.isEmpty()) {
        System.err.println("Usage: repetitionErrors <recording or directory>...")
        exitProcess(2)
    }
    val rulesDir = File(System.getProperty("rulesDir") ?: error("The rulesDir system property is not set"))
    for (file in files) {
        val recording = readRecordingFile(file)
        val header = recording.header
        val rulesVersion = requireNotNull(header.rulesVersion) { "${file.name} names no rules version: it was not analysed" }
        val rules = RulesLoader.parse(File(rulesDir, "rules_v$rulesVersion.json").readText(), expectedVersion = rulesVersion)
        val set = SetRepetitions.of(recording, rules.forExercise(header.setExercise()).minRepetitionMs)
        val silent = when (header.silentMode) {
            true -> "silent"
            false -> "not silent"
            null -> "silent mode unknown"
        }
        utf8Out.println("## ${recordingName(file)}")
        utf8Out.println()
        utf8Out.println("${header.setExercise().code}, rules $rulesVersion, ${header.modelVariant}, $silent.")
        utf8Out.println()
        utf8Out.println("| Repetition | Start (s) | Duration (s) | Errors |")
        utf8Out.println("| --- | --- | --- | --- |")
        for (repetition in set.repetitions) {
            val errors = repetition.errors.joinToString(", ") { it.code }.ifEmpty { "none" }
            utf8Out.println("| ${repetition.number} | ${seconds(repetition.startMs)} | ${seconds(repetition.durationMs)} | $errors |")
        }
        utf8Out.println()
        val total = set.repetitions.size
        utf8Out.println("$total repetitions, ${set.correct} correct (${percent(set.correct, total)}).")
        for ((error, count) in set.repetitionsWith) {
            utf8Out.println("- ${error.code}: in $count of $total repetitions (${percent(count, total)})")
        }
        val uncounted = set.uncountedErrors.joinToString(", ") { it.code }.ifEmpty { "none" }
        utf8Out.println(
            "Not counted: ${set.partialRanges} partial ranges, ${set.discarded} repetitions cut by a framing loss, " +
                "${set.tooShort} shorter than the minimum duration; " +
                "errors confirmed outside a counted repetition: $uncounted.",
        )
        utf8Out.println()
    }
}

/** Starts and durations are given from the recording's first frame, which is the set's start in the app. */
private fun seconds(ms: Long) = String.format(Locale.ROOT, "%.1f", ms / 1000.0)

private fun percent(part: Int, whole: Int) =
    if (whole == 0) "–" else String.format(Locale.ROOT, "%.1f %%", part * 100.0 / whole)
