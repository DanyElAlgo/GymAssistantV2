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

/** What a landmark recording holds: one set, or from format 2 one ROM trial (ADR-0016). */
enum class RecordingKind(val code: String) {
    SET("set"),
    ROM_TRIAL("rom_trial");

    companion object {
        fun fromCode(code: String): RecordingKind? = entries.firstOrNull { it.code == code }
    }
}

/** The phone camera a recording's frames came from: sets use the front one, trials the rear one (ADR-0011). */
enum class CameraLens(val code: String) {
    FRONT("front"),
    REAR("rear");

    companion object {
        fun fromCode(code: String): CameraLens? = entries.firstOrNull { it.code == code }
    }
}

/**
 * The context a landmark recording needs to be interpreted months later (HU-33).
 *
 * [kind] says whether it holds a set or a ROM trial. A set has an [exercise] and no [romMovement]
 * or trial keys; a trial has a [romMovement] and a [measuredSide], and no [exercise],
 * [beepTimestampMs] or [silentMode].
 *
 * [measuredSide] and [rulesVersion] come from the analysis: null in a recording that has not
 * been analysed, such as the video tool's first step, and [measuredSide] also when framing
 * never became valid. [beepTimestampMs] is the synchronisation beep, on the frames' clock;
 * null when no beep was played. [imageWidth] and [imageHeight] are the analysed frame's
 * upright size, and [fps] the capture's frame rate. [silentMode] says whether the set belonged to
 * a workout session in silent mode (ADR-0007); null outside a workout session, as in the video
 * tool's recordings, and in recordings made before SCRUM-70.
 *
 * In a trial, [trialResult] is how it ended, null until analysed; [trialAngle] its plateau's
 * median clinical angle, and [goniometerAngle] the goniometer reading, both signed in degrees and
 * only when the trial was [TrialResult.RECORDED].
 */
data class RecordingHeader(
    val source: RecordingSource,
    val cameraPosition: CameraPosition,
    val participantCode: String,
    val exercise: Exercise?,
    val measuredSide: Side?,
    val rulesVersion: String?,
    val modelVariant: ModelVariant,
    val appVersion: String,
    val imageWidth: Int,
    val imageHeight: Int,
    val fps: Double,
    val beepTimestampMs: Long?,
    val silentMode: Boolean?,
    val kind: RecordingKind = RecordingKind.SET,
    val cameraLens: CameraLens = CameraLens.FRONT,
    val romMovement: RomMovement? = null,
    val trialResult: TrialResult? = null,
    val trialAngle: Double? = null,
    val goniometerAngle: Double? = null,
) {
    init {
        when (kind) {
            RecordingKind.SET -> {
                require(exercise != null) { "A set has an exercise" }
                require(romMovement == null && trialResult == null && trialAngle == null && goniometerAngle == null) {
                    "A set has no ROM movement or trial result"
                }
            }
            RecordingKind.ROM_TRIAL -> {
                require(exercise == null) { "A ROM trial has no exercise" }
                require(romMovement != null) { "A ROM trial has a ROM movement" }
                require(measuredSide != null) { "A ROM trial has a measured side" }
                require(beepTimestampMs == null && silentMode == null) { "A ROM trial has no beep or silent mode" }
                require(trialResult == TrialResult.RECORDED || (trialAngle == null && goniometerAngle == null)) {
                    "Only a recorded trial has an angle or a goniometer reading"
                }
            }
        }
    }

    /** The set's exercise; fails on a ROM trial, which has none. */
    fun setExercise(): Exercise = checkNotNull(exercise) { "A ROM trial of $romMovement has no exercise" }
}

/**
 * One frame of a landmark recording: the 33 raw landmarks (null when no person was detected),
 * the same landmarks in world coordinates, and what the analysis found.
 *
 * [worldLandmarks] is null without a person, and in recordings made before SCRUM-70. [framingValid] is
 * null in a recording that has not been analysed; [primaryAngle], in degrees from filtered
 * coordinates, is null without valid framing. [phase] is the repetition's phase after this frame
 * (DE-01), null outside a set or in a recording that has not been analysed, and
 * [confirmedErrors] the posture errors this frame confirmed, in the rules file's order.
 *
 * In a ROM trial, [clinicalAngle] is the ROM movement's signed clinical angle in degrees, null
 * without valid framing, [trialState] the trial's state after this frame (DE-06), and [pitchDeg]
 * and [rollDeg] the phone's tilt from vertical; all four are null in a set, and [primaryAngle],
 * [phase] and [confirmedErrors] are empty in a trial.
 */
data class RecordedFrame(
    val timestampMs: Long,
    val landmarks: List<BodyLandmark>?,
    val framingValid: Boolean?,
    val primaryAngle: Double?,
    val worldLandmarks: List<WorldLandmark>? = null,
    val phase: Phase? = null,
    val confirmedErrors: List<ErrorCode> = emptyList(),
    val clinicalAngle: Double? = null,
    val trialState: TrialState? = null,
    val pitchDeg: Double? = null,
    val rollDeg: Double? = null,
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

    /** Whether this frame holds only what a recording of [kind] may hold. */
    internal fun fits(kind: RecordingKind): Boolean = when (kind) {
        RecordingKind.SET -> clinicalAngle == null && trialState == null && pitchDeg == null && rollDeg == null
        RecordingKind.ROM_TRIAL -> primaryAngle == null && phase == null && confirmedErrors.isEmpty()
    }
}

/**
 * A landmark recording (GLOSSARY) of one set or one ROM trial: a header, then one frame per
 * analysed camera frame. It never holds images.
 */
data class LandmarkRecording(val header: RecordingHeader, val frames: List<RecordedFrame>) {
    init {
        frames.forEach { require(it.fits(header.kind)) { "A frame at ${it.timestampMs} ms holds values a ${header.kind.code} has not" } }
    }
}

/** A file that is not a landmark recording this version of the format can read. */
class InvalidRecordingException(message: String) : Exception(message)

/**
 * The landmark recording file format, described in `docs/landmark-recording.md`. This is its only
 * definition in the app's code. It reads [READ_VERSIONS] and writes [FORMAT_VERSION] unless told
 * otherwise.
 *
 * A UTF-8 CSV file: first `# key=value` header lines, then a row of column names, then one row
 * per frame. Columns are read by name, so later versions can add columns and header keys,
 * which older readers ignore. An empty cell is a missing value.
 *
 * Format 2 adds ROM trials (ADR-0016): the `kind` and `camera_lens` keys, the trial's keys and
 * columns, and `exercise` only in a set. A format-1 file is a set from the front camera.
 */
object LandmarkRecordingFormat {

    /** The version written by default: the app's, for sets and trials alike. */
    const val FORMAT_VERSION = 2

    /** The first version, sets only, which the video tool still writes. */
    const val SET_ONLY_FORMAT_VERSION = 1

    /** The versions a reader accepts; it refuses any other. */
    val READ_VERSIONS: Set<Int> = setOf(SET_ONLY_FORMAT_VERSION, FORMAT_VERSION)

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
    private const val CLINICAL_ANGLE = "clinical_angle"
    private const val TRIAL_STATE = "trial_state"
    private const val PITCH = "pitch_deg"
    private const val ROLL = "roll_deg"

    private const val FORMAT_VERSION_KEY = "format_version"
    private const val KIND = "kind"
    private const val CAMERA_LENS = "camera_lens"
    private const val EXERCISE = "exercise"
    private const val ROM_MOVEMENT = "rom_movement"
    private const val TRIAL_RESULT = "trial_result"
    private const val TRIAL_ANGLE = "trial_angle"
    private const val GONIOMETER_ANGLE = "goniometer_angle"

    /** Separates the error codes of one frame's [CONFIRMED_ERRORS] cell; cells never hold commas. */
    private const val ERROR_SEPARATOR = ";"
    private val LANDMARK_COLUMNS: List<String> =
        LANDMARK_NAMES.flatMap { name -> listOf("${name}_x", "${name}_y", "${name}_z", "${name}_visibility") }
    private val WORLD_LANDMARK_COLUMNS: List<String> =
        LANDMARK_NAMES.flatMap { name -> listOf("${name}_world_x", "${name}_world_y", "${name}_world_z") }

    // SCRUM-70 added the phase, the confirmed errors and the world landmarks after the landmarks;
    // recordings made before it end with the landmarks. Format 2 adds the trial's columns at the end.
    private val SET_ONLY_COLUMNS =
        listOf(TIMESTAMP, FRAMING_VALID, PRIMARY_ANGLE) + LANDMARK_COLUMNS + listOf(PHASE, CONFIRMED_ERRORS) + WORLD_LANDMARK_COLUMNS
    private val COLUMNS = SET_ONLY_COLUMNS + listOf(CLINICAL_ANGLE, TRIAL_STATE, PITCH, ROLL)

    /** Writes [recording] to [out], in format [formatVersion]. */
    fun write(recording: LandmarkRecording, out: Appendable, formatVersion: Int = FORMAT_VERSION) {
        val writer = Writer(out, recording.header, formatVersion)
        recording.frames.forEach(writer::write)
    }

    /**
     * Writes a recording frame by frame, as the frames arrive: the header and the column names
     * go out on creation. Format [formatVersion] 1 holds only sets from the front camera.
     */
    class Writer(private val out: Appendable, private val header: RecordingHeader, private val formatVersion: Int = FORMAT_VERSION) {
        init {
            require(formatVersion in READ_VERSIONS) { "No landmark recording format $formatVersion" }
            if (formatVersion == SET_ONLY_FORMAT_VERSION) {
                require(header.kind == RecordingKind.SET && header.cameraLens == CameraLens.FRONT) {
                    "Format $SET_ONLY_FORMAT_VERSION holds only sets from the front camera"
                }
            }
            headerEntries(header, formatVersion).forEach { (key, value) ->
                require('\n' !in value && '\r' !in value) { "The header value of $key spans lines" }
                out.append("# ").append(key).append('=').append(value).append('\n')
            }
            out.append((if (formatVersion == SET_ONLY_FORMAT_VERSION) SET_ONLY_COLUMNS else COLUMNS).joinToString(",")).append('\n')
        }

        fun write(frame: RecordedFrame) {
            frame.landmarks?.let { require(it.size == LANDMARK_NAMES.size) { "A pose has ${LANDMARK_NAMES.size} landmarks, not ${it.size}" } }
            frame.worldLandmarks?.let { require(it.size == LANDMARK_NAMES.size) { "A pose has ${LANDMARK_NAMES.size} world landmarks, not ${it.size}" } }
            require(frame.fits(header.kind)) { "The frame at ${frame.timestampMs} ms holds values a ${header.kind.code} has not" }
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
            if (formatVersion != SET_ONLY_FORMAT_VERSION) {
                out.append(',').append(frame.clinicalAngle?.toString().orEmpty())
                out.append(',').append(frame.trialState?.code.orEmpty())
                out.append(',').append(frame.pitchDeg?.toString().orEmpty())
                out.append(',').append(frame.rollDeg?.toString().orEmpty())
            }
            out.append('\n')
        }
    }

    /**
     * [header]'s keys in format [formatVersion]. Format 2 writes every key, empty when it has no
     * value, except the one a recording of the other kind has: `exercise` is absent in a trial
     * and `rom_movement` in a set.
     */
    private fun headerEntries(header: RecordingHeader, formatVersion: Int): List<Pair<String, String>> {
        val setOnly = formatVersion == SET_ONLY_FORMAT_VERSION
        return buildList {
            add(FORMAT_VERSION_KEY to formatVersion.toString())
            if (!setOnly) add(KIND to header.kind.code)
            add("source" to header.source.code)
            add("camera_position" to header.cameraPosition.code)
            if (!setOnly) add(CAMERA_LENS to header.cameraLens.code)
            add("participant_code" to header.participantCode)
            header.exercise?.let { add(EXERCISE to it.code) }
            header.romMovement?.let { add(ROM_MOVEMENT to it.code) }
            add("measured_side" to header.measuredSide?.code.orEmpty())
            add("rules_version" to header.rulesVersion.orEmpty())
            add("model_variant" to header.modelVariant.name)
            add("app_version" to header.appVersion)
            add("image_width" to header.imageWidth.toString())
            add("image_height" to header.imageHeight.toString())
            add("fps" to header.fps.toString())
            add("beep_timestamp_ms" to header.beepTimestampMs?.toString().orEmpty())
            add("silent_mode" to header.silentMode?.toString().orEmpty())
            if (!setOnly) {
                add(TRIAL_RESULT to header.trialResult?.code.orEmpty())
                add(TRIAL_ANGLE to header.trialAngle?.toString().orEmpty())
                add(GONIOMETER_ANGLE to header.goniometerAngle?.toString().orEmpty())
            }
        }
    }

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
        val (version, header) = parseHeader(entries)
        val columns = columnLine?.split(',')?.map(String::trim)
            ?: throw InvalidRecordingException("The recording has no column names")
        val index = columns.withIndex().associate { (i, name) -> name to i }
        val timestampColumn = index[TIMESTAMP] ?: throw InvalidRecordingException("Missing column $TIMESTAMP")
        val landmarkColumns = LANDMARK_COLUMNS.map { index[it] ?: throw InvalidRecordingException("Missing column $it") }
        // Format 1 has no trial columns: a column of that name is one its readers ignore.
        fun trialColumn(name: String): Int? = if (version == SET_ONLY_FORMAT_VERSION) null else index[name]
        val positions = ColumnPositions(
            timestamp = timestampColumn,
            landmarks = landmarkColumns,
            framingValid = index[FRAMING_VALID],
            primaryAngle = index[PRIMARY_ANGLE],
            phase = index[PHASE],
            confirmedErrors = index[CONFIRMED_ERRORS],
            worldLandmarks = worldLandmarkColumns(index),
            clinicalAngle = trialColumn(CLINICAL_ANGLE),
            trialState = trialColumn(TRIAL_STATE),
            pitch = trialColumn(PITCH),
            roll = trialColumn(ROLL),
        )

        val frames = mutableListOf<RecordedFrame>()
        while (lines.hasNext()) {
            val line = lines.next()
            lineNumber++
            if (line.isBlank()) continue
            val cells = line.split(',')
            if (cells.size != columns.size) throw InvalidRecordingException("Line $lineNumber has ${cells.size} cells, not ${columns.size}")
            val frame = parseFrame(cells, lineNumber, positions)
            if (!frame.fits(header.kind)) throw InvalidRecordingException("Line $lineNumber holds values a ${header.kind.code} has not")
            frames += frame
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
        val clinicalAngle: Int?,
        val trialState: Int?,
        val pitch: Int?,
        val roll: Int?,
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
        fun number(column: Int?, name: String): Double? = cell(column)?.let { it.toDoubleOrNull() ?: invalid("$name $it is not a number") }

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
            primaryAngle = number(columns.primaryAngle, PRIMARY_ANGLE),
            worldLandmarks = columns.worldLandmarks?.let { numbers(it, "world landmark") }?.chunked(3) { (x, y, z) -> WorldLandmark(x, y, z) },
            phase = cell(columns.phase)?.let { code -> Phase.entries.firstOrNull { it.code == code } ?: invalid("unknown $PHASE $code") },
            confirmedErrors = cell(columns.confirmedErrors)?.split(ERROR_SEPARATOR).orEmpty().map { code ->
                ErrorCode.entries.firstOrNull { it.code == code.trim() } ?: invalid("unknown error code $code")
            },
            clinicalAngle = number(columns.clinicalAngle, CLINICAL_ANGLE),
            trialState = cell(columns.trialState)?.let { TrialState.fromCode(it) ?: invalid("unknown $TRIAL_STATE $it") },
            pitchDeg = number(columns.pitch, PITCH),
            rollDeg = number(columns.roll, ROLL),
        )
    }

    /** The file's format version and its header, as a format-1 file's reads: a set from the front camera. */
    private fun parseHeader(entries: Map<String, String>): Pair<Int, RecordingHeader> {
        fun value(key: String): String? = entries[key]?.takeIf { it.isNotEmpty() }
        fun required(key: String): String = value(key) ?: throw InvalidRecordingException("Missing header $key")
        fun <T> parsed(key: String, parse: (String) -> T?): T =
            required(key).let { parse(it) ?: throw InvalidRecordingException("Invalid header $key=$it") }
        fun <T> optional(key: String, parse: (String) -> T?): T? =
            value(key)?.let { parse(it) ?: throw InvalidRecordingException("Invalid header $key=$it") }

        val version = parsed(FORMAT_VERSION_KEY, String::toIntOrNull)
        if (version !in READ_VERSIONS) {
            throw InvalidRecordingException("Format version $version is not one of ${READ_VERSIONS.sorted().joinToString(" or ")}")
        }
        val setOnly = version == SET_ONLY_FORMAT_VERSION
        val kind = if (setOnly) RecordingKind.SET else parsed(KIND, RecordingKind::fromCode)
        // Format 1 has only sets, so only its exercise is read; format 2 names the trial's keys a set must leave out.
        val trialKeys = if (setOnly) emptyList() else listOf(ROM_MOVEMENT, TRIAL_RESULT, TRIAL_ANGLE, GONIOMETER_ANGLE)
        when (kind) {
            RecordingKind.SET -> trialKeys.firstOrNull { value(it) != null }
                ?.let { throw InvalidRecordingException("A set has no header $it") }
            RecordingKind.ROM_TRIAL -> listOf(EXERCISE, "beep_timestamp_ms", "silent_mode").firstOrNull { value(it) != null }
                ?.let { throw InvalidRecordingException("A ROM trial has no header $it") }
        }
        val trial = kind == RecordingKind.ROM_TRIAL
        val trialResult = if (trial) optional(TRIAL_RESULT, TrialResult::fromCode) else null
        val trialAngle = if (trial) optional(TRIAL_ANGLE, String::toDoubleOrNull) else null
        val goniometerAngle = if (trial) optional(GONIOMETER_ANGLE, String::toDoubleOrNull) else null
        if (trialResult != TrialResult.RECORDED && (trialAngle != null || goniometerAngle != null)) {
            throw InvalidRecordingException("Only a recorded trial has a $TRIAL_ANGLE or a $GONIOMETER_ANGLE")
        }
        val header = RecordingHeader(
            source = parsed("source", RecordingSource::fromCode),
            cameraPosition = parsed("camera_position", CameraPosition::fromCode),
            participantCode = required("participant_code"),
            exercise = if (trial) null else parsed(EXERCISE, Exercise::fromCode),
            measuredSide = if (trial) parsed("measured_side", Side::fromCode) else optional("measured_side", Side::fromCode),
            rulesVersion = value("rules_version"),
            modelVariant = parsed("model_variant") { name -> ModelVariant.entries.firstOrNull { it.name == name } },
            appVersion = required("app_version"),
            imageWidth = parsed("image_width", String::toIntOrNull),
            imageHeight = parsed("image_height", String::toIntOrNull),
            fps = parsed("fps", String::toDoubleOrNull),
            beepTimestampMs = optional("beep_timestamp_ms", String::toLongOrNull),
            silentMode = optional("silent_mode", String::toBooleanStrictOrNull),
            kind = kind,
            cameraLens = if (setOnly) CameraLens.FRONT else parsed(CAMERA_LENS, CameraLens::fromCode),
            romMovement = if (trial) parsed(ROM_MOVEMENT, RomMovement::fromCode) else null,
            trialResult = trialResult,
            trialAngle = trialAngle,
            goniometerAngle = goniometerAngle,
        )
        return version to header
    }
}
