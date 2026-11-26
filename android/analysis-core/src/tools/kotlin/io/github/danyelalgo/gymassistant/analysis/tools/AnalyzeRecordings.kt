package io.github.danyelalgo.gymassistant.analysis.tools

import io.github.danyelalgo.gymassistant.analysis.LandmarkRecordingFormat
import io.github.danyelalgo.gymassistant.analysis.RulesLoader
import io.github.danyelalgo.gymassistant.analysis.analyzedWith
import java.io.File
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import kotlin.system.exitProcess

/**
 * The video tool's analysis step (ADR-0014): reads each landmark recording given, replays it
 * through the analysis core with the shipped rules file of the version given, and writes it to
 * the output directory as `<name>.csv.gz`, with framing, primary angle, measured side and rules
 * version filled in.
 *
 * Arguments: `<rules version> <output dir> <recording>...`. A recording may be plain CSV or
 * gzipped (`.gz`), and may already be analysed, in which case its analysis is replaced.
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
        val recording = input.inputStream().let { if (input.name.endsWith(".gz")) GZIPInputStream(it) else it }
            .reader(Charsets.UTF_8).use(LandmarkRecordingFormat::read)
        val analyzed = recording.analyzedWith(rules.forExercise(recording.header.exercise))
        val name = input.name.removeSuffix(".gz").removeSuffix(".csv")
        val output = File(outputDir, "$name.csv.gz")
        GZIPOutputStream(output.outputStream()).writer(Charsets.UTF_8).buffered().use { LandmarkRecordingFormat.write(analyzed, it) }
        val valid = analyzed.frames.count { it.framingValid == true }
        println("$name: ${analyzed.frames.size} frames, $valid with valid framing, measured side ${analyzed.header.measuredSide?.code ?: "none"}")
    }
}
