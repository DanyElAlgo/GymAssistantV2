package io.github.danyelalgo.gymassistant.research

import io.github.danyelalgo.gymassistant.analysis.LandmarkRecordingFormat
import io.github.danyelalgo.gymassistant.analysis.RecordedFrame
import io.github.danyelalgo.gymassistant.analysis.RecordingHeader
import io.github.danyelalgo.gymassistant.analysis.Side
import java.io.File
import java.io.IOException
import java.io.Writer
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicBoolean
import java.util.zip.GZIPOutputStream

/** A finished landmark recording in a [RecordingStore]: its file name and size in bytes. */
data class StoredRecording(val name: String, val sizeBytes: Long)

/**
 * The research build's landmark recordings (ADR-0013), one gzipped file per set in [directory],
 * the app's private storage. Recordings never hold images (ADR-0005).
 *
 * Files are written on [writes], never on the thread that records the frames, so recording adds
 * no latency to the analysis; [writes] must run its tasks one at a time, in order. A recording
 * that cannot be written is abandoned, its partial file deleted, and [onFailure] runs once on
 * [writes] with the cause.
 */
class RecordingStore(
    private val directory: File,
    private val writes: Executor,
    private val onFailure: (Exception) -> Unit = {},
) {

    /**
     * Starts the recording of a set that began at [startedAt], local time, which names its file:
     * `20261203-101722_DEV_LAT_PULLDOWN.csv.gz`. Until [SetRecording.finish] completes, the file
     * is not among [recordings].
     */
    fun start(header: RecordingHeader, startedAt: LocalDateTime): SetRecording {
        require(ParticipantCode.isValid(header.participantCode)) { "Invalid participant code ${header.participantCode}" }
        val name = "${startedAt.format(FILE_TIME)}_${header.participantCode}_${header.setExercise().code}$EXTENSION"
        return SetRecording(File(directory, name), header, writes, onFailure)
    }

    /** The finished recordings, newest first. */
    fun recordings(): List<StoredRecording> =
        directory.listFiles { file -> file.isFile && file.name.endsWith(EXTENSION) }.orEmpty()
            .sortedByDescending { it.name }
            .map { StoredRecording(it.name, it.length()) }

    /** The file of the recording named [name]. */
    fun file(name: String): File = File(directory, name)

    /** Deletes the finished recordings named [names]; any other name is ignored. */
    fun delete(names: Collection<String>) {
        val stored = recordings().mapTo(mutableSetOf()) { it.name }
        names.filter { it in stored }.forEach { file(it).delete() }
    }

    companion object {
        const val EXTENSION = ".csv.gz"
        private val FILE_TIME = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")
    }
}

/**
 * One set's recording in progress. [record] and [finish] may be called from any thread; the
 * writing happens on the store's executor. Frames recorded after [finish] are dropped.
 *
 * The header goes first in the file, so it is written once the measured side is known: at once
 * when the header has one, otherwise when a frame first reports it (a set started before
 * framing chose a side, ADR-0012). Frames before that wait in memory. A set that never had a
 * side is written with none when it finishes.
 */
class SetRecording internal constructor(
    private val file: File,
    private val header: RecordingHeader,
    private val writes: Executor,
    private val onFailure: (Exception) -> Unit,
) {
    private val partFile = File(file.path + PART)
    private val finished = AtomicBoolean(false)

    // Only touched on the executor. Null before the file opens and after it closes or fails.
    private var output: Writer? = null
    private var writer: LandmarkRecordingFormat.Writer? = null
    private var failed = false
    private val waiting = mutableListOf<RecordedFrame>()

    init {
        header.measuredSide?.let { side -> writes.execute { open(side) } }
    }

    /** Adds [frame], whose analysis had [measuredSide] (null while none is chosen). */
    fun record(frame: RecordedFrame, measuredSide: Side?) {
        if (finished.get()) return
        writes.execute {
            if (failed) return@execute
            if (writer == null && measuredSide != null) open(measuredSide)
            val writer = writer
            if (writer == null) waiting += frame else writing { writer.write(frame) }
        }
    }

    /** Closes the file, which then appears among the store's recordings. */
    fun finish() {
        if (!finished.compareAndSet(false, true)) return
        writes.execute {
            if (failed) return@execute
            if (writer == null) open(header.measuredSide)
            val output = output ?: return@execute
            writing {
                output.close()
                this.output = null
                writer = null
                if (!partFile.renameTo(file)) throw IOException("Could not rename $partFile to $file")
            }
        }
    }

    /** Opens the file with the header and [measuredSide], and writes the frames waiting for it. */
    private fun open(measuredSide: Side?) {
        writing {
            partFile.parentFile?.mkdirs()
            val output = GZIPOutputStream(partFile.outputStream()).writer().buffered()
            this.output = output
            val writer = LandmarkRecordingFormat.Writer(output, header.copy(measuredSide = measuredSide))
            this.writer = writer
            waiting.forEach(writer::write)
            waiting.clear()
        }
    }

    /** Runs [write] on the executor's thread; a failure abandons the recording. */
    private inline fun writing(write: () -> Unit) {
        try {
            write()
        } catch (exception: IOException) {
            abandon(exception)
        }
    }

    private fun abandon(cause: Exception) {
        failed = true
        runCatching { output?.close() }
        output = null
        writer = null
        waiting.clear()
        partFile.delete()
        onFailure(cause)
    }

    private companion object {
        /** A recording still being written, so it is never listed or exported half-written. */
        const val PART = ".part"
    }
}
