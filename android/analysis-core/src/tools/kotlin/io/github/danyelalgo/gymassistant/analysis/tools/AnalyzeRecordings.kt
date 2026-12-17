package io.github.danyelalgo.gymassistant.analysis.tools

import io.github.danyelalgo.gymassistant.analysis.LandmarkRecordingFormat
import io.github.danyelalgo.gymassistant.analysis.RecordingSource
import io.github.danyelalgo.gymassistant.analysis.RulesLoader
import io.github.danyelalgo.gymassistant.analysis.analyzedWith
import java.io.File
import java.util.zip.GZIPOutputStream
import kotlin.system.exitProcess

/**
 * The video tool's analysis step (ADR-0014): reads each landmark recording given, replays it
 * through the analysis core with the shipped rules file of the version given, and writes it to
 * the output directory as `<name>.csv.gz`, with framing, primary angle, phase, confirmed errors,
 * measured side and rules version filled in.
 *
 * Arguments: `<rules version> <output dir> <recording>...`. A recording may be plain CSV or
 * gzipped (`.gz`), and may already be analysed, in which case its analysis is replaced.
 *
 * The video tool writes format 1 in both its steps, so a `video` recording stays in format 1;
 * any other is written in the current format.
 */
fun main(args: Array<String>) {
    if (args.size < 3) {
        System.err.println("Usage: analyzeRecordings <rules version> <output dir> <recording>...")
        exitProcess(2)
    }
    val rulesVersion = args[0]
    val outputDir = File(args[1]).apply { mkdirs() }
    val rulesDir = File(System.getProperty("rulesDir") ?: error("The rulesDir system property is not set"))
    val rules = RulesLoader.parse(File(rulesDir, "rules_v$rulesVersion.json").readText(), expectedVersion = rulesVersion)

    for (path in args.drop(2)) {
        val input = File(path)
        val recording = readRecordingFile(input)
        val analyzed = recording.analyzedWith(rules.forExercise(recording.header.setExercise()))
        val name = recordingName(input)
        val output = File(outputDir, "$name.csv.gz")
        val formatVersion = if (analyzed.header.source == RecordingSource.VIDEO) {
            LandmarkRecordingFormat.SET_ONLY_FORMAT_VERSION
        } else {
            LandmarkRecordingFormat.FORMAT_VERSION
        }
        GZIPOutputStream(output.outputStream()).writer(Charsets.UTF_8).buffered().use { LandmarkRecordingFormat.write(analyzed, it, formatVersion) }
        val valid = analyzed.frames.count { it.framingValid == true }
        println("$name: ${analyzed.frames.size} frames, $valid with valid framing, measured side ${analyzed.header.measuredSide?.code ?: "none"}")
    }
}
