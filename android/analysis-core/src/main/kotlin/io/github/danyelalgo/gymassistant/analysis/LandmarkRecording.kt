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
 * upright size, and [fps] the capture's frame rate. [silentMode] says whether the set belonged to
 * a workout session in silent mode (ADR-0007); null outside a workout session, as in the video
 * tool's recordings, and in recordings made before SCRUM-70.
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
    val silentMode: Boolean?,
)

/**
 * One frame of a landmark recording: the 33 raw landmarks (null when no person was detected),
 * the same landmarks in world coordinates, and what the analysis found.
 *
 * [worldLandmarks] is null without a person, and in recordings made before SCRUM-70. [framingValid] is
 * null in a recording that has not been analysed; [primaryAngle], in degrees from filtered
 * coordinates, is null without valid framing. [phase] is the repetition's phase after this frame
 * (DE-01), null outside a set or in a recording that has not been analysed, and
 * [confirmedErrors] the posture errors this frame confirmed, in the rules file's order.
 */
data class RecordedFrame(
    val timestampMs: Long,
    val landmarks: List<BodyLandmark>?,
    val framingValid: Boolean?,
    val primaryAngle: Double?,
    val worldLandmarks: List<WorldLandmark>? = null,
    val phase: Phase? = null,
    val confirmedErrors: List<ErrorCode> = emptyList(),
) {
    /**
     * This frame with what the analysis found in it: framing, primary angle, phase and the errors
     * it confirmed. Its timestamp, landmarks and world landmarks stay as they are.
     */
    fun withAnalysis(result: FrameAnalysis): RecordedFrame = copy(
        framingValid = result.framingValid,
        primaryAngle = result.primaryAngle,
        phase = result.phase,
        confirmedErrors = result.confirmedErrors.map { it.errorCode },
    )

    /** The pose the analysis receives for this frame, in an image of [header]'s size. */
    fun pose(header: RecordingHeader): Pose? =
        landmarks?.let { Pose(it, timestampMs, header.imageWidth, header.imageHeight, worldLandmarks) }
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
    private const val PHASE = "phase"
    private const val CONFIRMED_ERRORS = "confirmed_errors"

    /** Separates the error codes of one frame's [CONFIRMED_ERRORS] cell; cells never hold commas. */
    private const val ERROR_SEPARATOR = ";"
    private val LANDMARK_COLUMNS: List<String> =
        LANDMARK_NAMES.flatMap { name -> listOf("${name}_x", "${name}_y", "${name}_z", "${name}_visibility") }
    private val WORLD_LANDMARK_COLUMNS: List<String> =
        LANDMARK_NAMES.flatMap { name -> listOf("${name}_world_x", "${name}_world_y", "${name}_world_z") }

    // SCRUM-70 added the phase, the confirmed errors and the world landmarks after the landmarks;
    // recordings made before it end with the landmarks.
    private val COLUMNS =
        listOf(TIMESTAMP, FRAMING_VALID, PRIMARY_ANGLE) + LANDMARK_COLUMNS + listOf(PHASE, CONFIRMED_ERRORS) + WORLD_LANDMARK_COLUMNS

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
            frame.worldLandmarks?.let { require(it.size == LANDMARK_NAMES.size) { "A pose has ${LANDMARK_NAMES.size} world landmarks, not ${it.size}" } }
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
            out.append(',').append(frame.phase?.code.orEmpty())
            out.append(',').append(frame.confirmedErrors.joinToString(ERROR_SEPARATOR) { it.code })
            if (frame.worldLandmarks == null) {
                repeat(WORLD_LANDMARK_COLUMNS.size) { out.append(',') }
            } else {
                for (landmark in frame.worldLandmarks) {
                    out.append(',').append(landmark.x.toString())
                    out.append(',').append(landmark.y.toString())
                    out.append(',').append(landmark.z.toString())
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
        "silent_mode" to header.silentMode?.toString().orEmpty(),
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
        val positions = ColumnPositions(
            timestamp = timestampColumn,
            landmarks = landmarkColumns,
            framingValid = index[FRAMING_VALID],
            primaryAngle = index[PRIMARY_ANGLE],
            phase = index[PHASE],
            confirmedErrors = index[CONFIRMED_ERRORS],
            worldLandmarks = worldLandmarkColumns(index),
        )

        val frames = mutableListOf<RecordedFrame>()
        while (lines.hasNext()) {
            val line = lines.next()
            lineNumber++
            if (line.isBlank()) continue
            val cells = line.split(',')
            if (cells.size != columns.size) throw InvalidRecordingException("Line $lineNumber has ${cells.size} cells, not ${columns.size}")
            frames += parseFrame(cells, lineNumber, positions)
        }
        return LandmarkRecording(header, frames)
    }

    /** Where each column is in a file's rows; null for a column the file does not have. */
    private class ColumnPositions(
        val timestamp: Int,
        val landmarks: List<Int>,
        val framingValid: Int?,
        val primaryAngle: Int?,
        val phase: Int?,
        val confirmedErrors: Int?,
        val worldLandmarks: List<Int>?,
    )

    /** The world landmark columns' positions: all of them, or null in a file without them, as one made before SCRUM-70. */
    private fun worldLandmarkColumns(index: Map<String, Int>): List<Int>? {
        val columns = WORLD_LANDMARK_COLUMNS.map(index::get)
        if (columns.all { it == null }) return null
        return columns.mapIndexed { i, column -> column ?: throw InvalidRecordingException("Missing column ${WORLD_LANDMARK_COLUMNS[i]}") }
    }

    private fun parseFrame(cells: List<String>, lineNumber: Int, columns: ColumnPositions): RecordedFrame {
        fun cell(column: Int?): String? = column?.let { cells[it].trim() }?.takeIf { it.isNotEmpty() }
        fun invalid(what: String): Nothing = throw InvalidRecordingException("Line $lineNumber: $what")

        /** The numbers in [columns], or null when every cell is empty: a frame without a person. */
        fun numbers(columns: List<Int>, what: String): List<Float>? {
            val values = columns.map(::cell)
            return when {
                values.all { it == null } -> null
                values.any { it == null } -> invalid("a pose with some $what values missing")
                else -> values.map { it!!.toFloatOrNull() ?: invalid("$what value $it is not a number") }
            }
        }

        return RecordedFrame(
            timestampMs = cell(columns.timestamp)?.toLongOrNull() ?: invalid("no valid $TIMESTAMP"),
            landmarks = numbers(columns.landmarks, "landmark")?.chunked(4) { (x, y, z, visibility) -> BodyLandmark(x, y, z, visibility) },
            framingValid = cell(columns.framingValid)?.let { it.toBooleanStrictOrNull() ?: invalid("$FRAMING_VALID $it is not true or false") },
            primaryAngle = cell(columns.primaryAngle)?.let { it.toDoubleOrNull() ?: invalid("$PRIMARY_ANGLE $it is not a number") },
            worldLandmarks = columns.worldLandmarks?.let { numbers(it, "world landmark") }?.chunked(3) { (x, y, z) -> WorldLandmark(x, y, z) },
            phase = cell(columns.phase)?.let { code -> Phase.entries.firstOrNull { it.code == code } ?: invalid("unknown $PHASE $code") },
            confirmedErrors = cell(columns.confirmedErrors)?.split(ERROR_SEPARATOR).orEmpty().map { code ->
                ErrorCode.entries.firstOrNull { it.code == code.trim() } ?: invalid("unknown error code $code")
            },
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
            silentMode = optional("silent_mode", String::toBooleanStrictOrNull),
        )
    }
}
