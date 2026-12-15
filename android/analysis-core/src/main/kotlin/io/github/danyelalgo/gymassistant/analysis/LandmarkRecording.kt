package io.github.danyelalgo.gymassistant.analysis

import java.io.BufferedReader
import java.io.Reader

/** Where a landmark recording came from: a set in the research build, or the desktop video tool (ADR-0014). */
enum class RecordingSource(val code: String) {
    APP("app"),
    VIDEO("video");

    companion object {
        fun fromCode(code: String): RecordingSource? = entries.firstOrNull { it.code == code }
    }
}

/** Where the phone stood relative to the user and the machine (GLOSSARY). */
enum class CameraPosition(val code: String) {
    SIDE("side"),
    OBLIQUE("oblique"),
    FRONT("front");

    companion object {
        fun fromCode(code: String): CameraPosition? = entries.firstOrNull { it.code == code }
    }
}

/**
 * The context a landmark recording needs to be interpreted months later (HU-33).
 *
 * [measuredSide] and [rulesVersion] come from the analysis: null in a recording that has not
 * been analysed, such as the video tool's first step, and [measuredSide] also when framing
 * never became valid. [beepTimestampMs] is the synchronisation beep, on the frames' clock;
 * null when no beep was played. [imageWidth] and [imageHeight] are the analysed frame's
 * upright size, and [fps] the capture's frame rate.
 */
data class RecordingHeader(
    val source: RecordingSource,
    val cameraPosition: CameraPosition,
    val participantCode: String,
    val exercise: Exercise,
    val measuredSide: Side?,
    val rulesVersion: String?,
    val modelVariant: ModelVariant,
    val appVersion: String,
    val imageWidth: Int,
    val imageHeight: Int,
    val fps: Double,
    val beepTimestampMs: Long?,
)

/**
 * One frame of a landmark recording: the 33 raw landmarks (null when no person was detected)
 * and what the analysis found. [framingValid] is null in a recording that has not been
 * analysed; [primaryAngle], in degrees from filtered coordinates, is null without valid framing.
 */
data class RecordedFrame(
    val timestampMs: Long,
    val landmarks: List<BodyLandmark>?,
    val framingValid: Boolean?,
    val primaryAngle: Double?,
) {
    /** The pose the analysis receives for this frame, in an image of [header]'s size. */
    fun pose(header: RecordingHeader): Pose? =
        landmarks?.let { Pose(it, timestampMs, header.imageWidth, header.imageHeight) }
}

/** One set's landmark recording (GLOSSARY): a header, then one frame per analysed camera frame. It never holds images. */
data class LandmarkRecording(val header: RecordingHeader, val frames: List<RecordedFrame>)

/** A file that is not a landmark recording this version of the format can read. */
class InvalidRecordingException(message: String) : Exception(message)

/**
 * The landmark recording file format, version [FORMAT_VERSION], described in
 * `docs/landmark-recording.md`. This is its only definition in the app's code.
 *
 * A UTF-8 CSV file: first `# key=value` header lines, then a row of column names, then one row
 * per frame. Columns are read by name, so later versions can add columns and header keys,
 * which older readers ignore. An empty cell is a missing value.
 */
object LandmarkRecordingFormat {

    const val FORMAT_VERSION = 1

    /** MediaPipe Pose Landmarker's 33 landmarks, in its index order, as named in the column names. */
    val LANDMARK_NAMES: List<String> = listOf(
        "nose", "left_eye_inner", "left_eye", "left_eye_outer", "right_eye_inner", "right_eye", "right_eye_outer",
        "left_ear", "right_ear", "mouth_left", "mouth_right", "left_shoulder", "right_shoulder", "left_elbow",
        "right_elbow", "left_wrist", "right_wrist", "left_pinky", "right_pinky", "left_index", "right_index",
        "left_thumb", "right_thumb", "left_hip", "right_hip", "left_knee", "right_knee", "left_ankle", "right_ankle",
        "left_heel", "right_heel", "left_foot_index", "right_foot_index",
    )

    private const val TIMESTAMP = "timestamp_ms"
    private const val FRAMING_VALID = "framing_valid"
    private const val PRIMARY_ANGLE = "primary_angle"
    private val LANDMARK_COLUMNS: List<String> =
        LANDMARK_NAMES.flatMap { name -> listOf("${name}_x", "${name}_y", "${name}_z", "${name}_visibility") }
    private val COLUMNS = listOf(TIMESTAMP, FRAMING_VALID, PRIMARY_ANGLE) + LANDMARK_COLUMNS

    /** Writes [recording] to [out]. */
    fun write(recording: LandmarkRecording, out: Appendable) {
        val writer = Writer(out, recording.header)
        recording.frames.forEach(writer::write)
    }

    /**
     * Writes a recording frame by frame, as the frames arrive: the header and the column names
     * go out on creation.
     */
    class Writer(private val out: Appendable, header: RecordingHeader) {
        init {
            headerEntries(header).forEach { (key, value) ->
                require('\n' !in value && '\r' !in value) { "The header value of $key spans lines" }
                out.append("# ").append(key).append('=').append(value).append('\n')
            }
            out.append(COLUMNS.joinToString(",")).append('\n')
        }

        fun write(frame: RecordedFrame) {
            frame.landmarks?.let { require(it.size == LANDMARK_NAMES.size) { "A pose has ${LANDMARK_NAMES.size} landmarks, not ${it.size}" } }
            out.append(frame.timestampMs.toString())
            out.append(',').append(frame.framingValid?.toString().orEmpty())
            out.append(',').append(frame.primaryAngle?.toString().orEmpty())
            if (frame.landmarks == null) {
                repeat(LANDMARK_COLUMNS.size) { out.append(',') }
            } else {
                for (landmark in frame.landmarks) {
                    out.append(',').append(landmark.x.toString())
                    out.append(',').append(landmark.y.toString())
                    out.append(',').append(landmark.z.toString())
                    out.append(',').append(landmark.visibility.toString())
                }
            }
            out.append('\n')
        }
    }

    private fun headerEntries(header: RecordingHeader): List<Pair<String, String>> = listOf(
        "format_version" to FORMAT_VERSION.toString(),
        "source" to header.source.code,
        "camera_position" to header.cameraPosition.code,
        "participant_code" to header.participantCode,
        "exercise" to header.exercise.code,
        "measured_side" to header.measuredSide?.code.orEmpty(),
        "rules_version" to header.rulesVersion.orEmpty(),
        "model_variant" to header.modelVariant.name,
        "app_version" to header.appVersion,
        "image_width" to header.imageWidth.toString(),
        "image_height" to header.imageHeight.toString(),
        "fps" to header.fps.toString(),
        "beep_timestamp_ms" to header.beepTimestampMs?.toString().orEmpty(),
    )

    /** Reads a whole recording from [input]. */
    fun read(input: Reader): LandmarkRecording {
        val lines = (input as? BufferedReader ?: input.buffered()).lineSequence().iterator()
        val entries = mutableMapOf<String, String>()
        var columnLine: String? = null
        var lineNumber = 0
        while (lines.hasNext()) {
            val line = lines.next()
            lineNumber++
            if (line.isBlank()) continue
            if (!line.startsWith("#")) {
                columnLine = line
                break
            }
            val entry = line.removePrefix("#").trimStart()
            val separator = entry.indexOf('=')
            if (separator < 0) throw InvalidRecordingException("Header line without '=': $line")
            entries[entry.substring(0, separator).trim()] = entry.substring(separator + 1).trim()
        }
        val header = parseHeader(entries)
        val columns = columnLine?.split(',')?.map(String::trim)
            ?: throw InvalidRecordingException("The recording has no column names")
        val index = columns.withIndex().associate { (i, name) -> name to i }
        val timestampColumn = index[TIMESTAMP] ?: throw InvalidRecordingException("Missing column $TIMESTAMP")
        val landmarkColumns = LANDMARK_COLUMNS.map { index[it] ?: throw InvalidRecordingException("Missing column $it") }
        val framingColumn = index[FRAMING_VALID]
        val angleColumn = index[PRIMARY_ANGLE]

        val frames = mutableListOf<RecordedFrame>()
        while (lines.hasNext()) {
            val line = lines.next()
            lineNumber++
            if (line.isBlank()) continue
            val cells = line.split(',')
            if (cells.size != columns.size) throw InvalidRecordingException("Line $lineNumber has ${cells.size} cells, not ${columns.size}")
            frames += parseFrame(cells, lineNumber, timestampColumn, landmarkColumns, framingColumn, angleColumn)
        }
        return LandmarkRecording(header, frames)
    }

    private fun parseFrame(
        cells: List<String>,
        lineNumber: Int,
        timestampColumn: Int,
        landmarkColumns: List<Int>,
        framingColumn: Int?,
        angleColumn: Int?,
    ): RecordedFrame {
        fun cell(column: Int?): String? = column?.let { cells[it].trim() }?.takeIf { it.isNotEmpty() }
        fun invalid(what: String): Nothing = throw InvalidRecordingException("Line $lineNumber: $what")

        val values = landmarkColumns.map(::cell)
        val landmarks = when {
            values.all { it == null } -> null
            values.any { it == null } -> invalid("a pose with some landmark values missing")
            else -> values.map { it!!.toFloatOrNull() ?: invalid("landmark value $it is not a number") }
                .chunked(4) { (x, y, z, visibility) -> BodyLandmark(x, y, z, visibility) }
        }
        return RecordedFrame(
            timestampMs = cell(timestampColumn)?.toLongOrNull() ?: invalid("no valid $TIMESTAMP"),
            landmarks = landmarks,
            framingValid = cell(framingColumn)?.let { it.toBooleanStrictOrNull() ?: invalid("$FRAMING_VALID $it is not true or false") },
            primaryAngle = cell(angleColumn)?.let { it.toDoubleOrNull() ?: invalid("$PRIMARY_ANGLE $it is not a number") },
        )
    }

    private fun parseHeader(entries: Map<String, String>): RecordingHeader {
        fun value(key: String): String? = entries[key]?.takeIf { it.isNotEmpty() }
        fun required(key: String): String = value(key) ?: throw InvalidRecordingException("Missing header $key")
        fun <T> parsed(key: String, parse: (String) -> T?): T =
            required(key).let { parse(it) ?: throw InvalidRecordingException("Invalid header $key=$it") }
        fun <T> optional(key: String, parse: (String) -> T?): T? =
            value(key)?.let { parse(it) ?: throw InvalidRecordingException("Invalid header $key=$it") }

        val version = parsed("format_version", String::toIntOrNull)
        if (version != FORMAT_VERSION) throw InvalidRecordingException("Format version $version is not $FORMAT_VERSION")
        return RecordingHeader(
            source = parsed("source", RecordingSource::fromCode),
            cameraPosition = parsed("camera_position", CameraPosition::fromCode),
            participantCode = required("participant_code"),
            exercise = parsed("exercise", Exercise::fromCode),
            measuredSide = optional("measured_side", Side::fromCode),
            rulesVersion = value("rules_version"),
            modelVariant = parsed("model_variant") { name -> ModelVariant.entries.firstOrNull { it.name == name } },
            appVersion = required("app_version"),
            imageWidth = parsed("image_width", String::toIntOrNull),
            imageHeight = parsed("image_height", String::toIntOrNull),
            fps = parsed("fps", String::toDoubleOrNull),
            beepTimestampMs = optional("beep_timestamp_ms", String::toLongOrNull),
        )
    }
}
