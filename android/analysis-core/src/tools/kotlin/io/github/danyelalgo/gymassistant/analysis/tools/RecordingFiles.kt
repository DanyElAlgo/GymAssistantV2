package io.github.danyelalgo.gymassistant.analysis.tools

import io.github.danyelalgo.gymassistant.analysis.LandmarkRecording
import io.github.danyelalgo.gymassistant.analysis.LandmarkRecordingFormat
import java.io.File
import java.util.zip.GZIPInputStream

/** The landmark recording in [file], plain CSV or gzipped (`.gz`). */
internal fun readRecordingFile(file: File): LandmarkRecording =
    file.inputStream().let { if (file.name.endsWith(".gz")) GZIPInputStream(it) else it }
        .reader(Charsets.UTF_8).use(LandmarkRecordingFormat::read)

/**
 * The recordings among [paths]: each file as given, and each directory's `.csv` and `.csv.gz`
 * files, by name. A set still being written (`.part`) is not a recording yet.
 */
internal fun recordingFiles(paths: List<String>): List<File> = paths.map(::File).flatMap { path ->
    require(path.exists()) { "No such file or directory: ${path.absolutePath}" }
    if (path.isDirectory) {
        path.listFiles { file -> file.isFile && (file.name.endsWith(".csv") || file.name.endsWith(".csv.gz")) }!!
            .sortedBy { it.name }
    } else {
        listOf(path)
    }
}

/** [file]'s name without `.csv` or `.csv.gz`. */
internal fun recordingName(file: File): String = file.name.removeSuffix(".gz").removeSuffix(".csv")
