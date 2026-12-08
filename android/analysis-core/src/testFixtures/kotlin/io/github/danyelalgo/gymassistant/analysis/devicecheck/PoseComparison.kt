package io.github.danyelalgo.gymassistant.analysis.devicecheck

import io.github.danyelalgo.gymassistant.analysis.ExerciseConfig
import io.github.danyelalgo.gymassistant.analysis.FrameAnalysis
import io.github.danyelalgo.gymassistant.analysis.LandmarkRecording
import io.github.danyelalgo.gymassistant.analysis.LandmarkRecordingFormat
import io.github.danyelalgo.gymassistant.analysis.PoseAnalyzer
import io.github.danyelalgo.gymassistant.analysis.Side
import io.github.danyelalgo.gymassistant.analysis.median
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.hypot

/**
 * How far one landmark lies between the two recordings, in pixels of the analysed frame, over
 * the [pairedFrames] frames where both found a person. Null without such frames.
 */
class LandmarkDifference(val name: String, val pairedFrames: Int, val medianPx: Double?, val p95Px: Double?)

/**
 * What [PoseComparison.compare] found. Only the primary angle decides ([passes]), and only when
 * both recordings measured the same side; the rest is reported for SCRUM-55.
 *
 * [desktopSide] and [phoneSide] are the side each recording's set measured, null if framing never
 * became valid.
 * [angleFrames] counts the frames where both recordings have a primary angle, and
 * [angleDifferenceP95Deg] and [angleDifferenceMaxDeg] are over those frames, null without any.
 * The `OnlyOn` counts are frames where one recording found a person, or an angle, and the other
 * did not.
 */
class PoseComparisonReport(
    val frames: Int,
    val desktopSide: Side?,
    val phoneSide: Side?,
    val personOnlyOnDesktop: Int,
    val personOnlyOnPhone: Int,
    val angleFrames: Int,
    val angleOnlyOnDesktop: Int,
    val angleOnlyOnPhone: Int,
    val angleDifferenceP95Deg: Double?,
    val angleDifferenceMaxDeg: Double?,
    val landmarks: List<LandmarkDifference>,
) {
    /**
     * The gate: both measured the same side, and the 95th percentile of the per-frame primary
     * angle difference is at most [PoseComparison.ANGLE_P95_GATE_DEG]. Angles of different
     * elbows don't compare.
     */
    val passes: Boolean
        get() = desktopSide != null && desktopSide == phoneSide &&
            angleDifferenceP95Deg != null && angleDifferenceP95Deg <= PoseComparison.ANGLE_P95_GATE_DEG

    /** The figures, one per line, for the test's failure message and the log. */
    fun describe(): String = buildString {
        appendLine("Measured side: ${desktopSide?.code ?: "none"} on the desktop, ${phoneSide?.code ?: "none"} on the phone")
        appendLine("Primary angle, phone vs desktop, over $angleFrames of $frames frames:")
        appendLine("  P95 difference ${degrees(angleDifferenceP95Deg)} (gate ≤ ${PoseComparison.ANGLE_P95_GATE_DEG}°), largest ${degrees(angleDifferenceMaxDeg)}")
        appendLine("  angle only on the desktop in $angleOnlyOnDesktop frames, only on the phone in $angleOnlyOnPhone")
        appendLine("  person only on the desktop in $personOnlyOnDesktop frames, only on the phone in $personOnlyOnPhone")
        appendLine("Landmark difference in pixels (median / P95):")
        for (landmark in landmarks) {
            appendLine("  ${landmark.name}: ${pixels(landmark.medianPx)} / ${pixels(landmark.p95Px)}")
        }
    }

    private fun degrees(value: Double?) = value?.let { String.format(Locale.ROOT, "%.2f°", it) } ?: "none"

    private fun pixels(value: Double?) = value?.let { String.format(Locale.ROOT, "%.1f", it) } ?: "none"
}

/**
 * Compares the phone's landmarks of a video with the desktop tool's (SCRUM-59): both recordings
 * go through the analysis core as one set each, and their primary angles are compared frame by
 * frame. Test-only: the app never compares recordings.
 */
object PoseComparison {
    /**
     * The narrowest margin of the SCRUM-53 checks: the arms come back above 135° with the test's
     * limit at 130°.
     */
    const val ANGLE_P95_GATE_DEG = 5.0

    /**
     * Compares [phone] with [desktop], analysed with [config]. Fails when the two do not pair
     * frame by frame: other frame counts, timestamps or analysed size.
     */
    fun compare(desktop: LandmarkRecording, phone: LandmarkRecording, config: ExerciseConfig): PoseComparisonReport {
        require(phone.frames.size == desktop.frames.size) {
            "The phone recording has ${phone.frames.size} frames, the desktop recording ${desktop.frames.size}"
        }
        val desktopSize = "${desktop.header.imageWidth}×${desktop.header.imageHeight}"
        val phoneSize = "${phone.header.imageWidth}×${phone.header.imageHeight}"
        require(phoneSize == desktopSize) { "The phone recording is $phoneSize, the desktop recording $desktopSize" }
        desktop.frames.zip(phone.frames).firstOrNull { (onDesktop, onPhone) -> onDesktop.timestampMs != onPhone.timestampMs }
            ?.let { (onDesktop, onPhone) ->
                throw IllegalArgumentException("Frames at ${onDesktop.timestampMs} ms on the desktop and ${onPhone.timestampMs} ms on the phone do not pair")
            }

        val desktopResults = analyze(desktop, config)
        val phoneResults = analyze(phone, config)
        val pairs = desktopResults.zip(phoneResults)
        val differences = pairs.mapNotNull { (onDesktop, onPhone) ->
            val desktopAngle = onDesktop.primaryAngle
            val phoneAngle = onPhone.primaryAngle
            if (desktopAngle != null && phoneAngle != null) abs(desktopAngle - phoneAngle) else null
        }
        return PoseComparisonReport(
            frames = pairs.size,
            // A set keeps the side it chose, so the last frame's is the set's.
            desktopSide = desktopResults.lastOrNull()?.measuredSide,
            phoneSide = phoneResults.lastOrNull()?.measuredSide,
            personOnlyOnDesktop = pairs.count { (onDesktop, onPhone) -> onDesktop.personDetected && !onPhone.personDetected },
            personOnlyOnPhone = pairs.count { (onDesktop, onPhone) -> !onDesktop.personDetected && onPhone.personDetected },
            angleFrames = differences.size,
            angleOnlyOnDesktop = pairs.count { (onDesktop, onPhone) -> onDesktop.primaryAngle != null && onPhone.primaryAngle == null },
            angleOnlyOnPhone = pairs.count { (onDesktop, onPhone) -> onDesktop.primaryAngle == null && onPhone.primaryAngle != null },
            angleDifferenceP95Deg = percentile95(differences),
            angleDifferenceMaxDeg = differences.maxOrNull(),
            landmarks = landmarkDifferences(desktop, phone),
        )
    }

    /** [recording]'s frames through the core's entry point, as one set, as the app analyses a set. */
    private fun analyze(recording: LandmarkRecording, config: ExerciseConfig): List<FrameAnalysis> {
        val analyzer = PoseAnalyzer(config)
        analyzer.startSet()
        return analyzer.analyzeAll(recording.frames.map { it.pose(recording.header) })
    }

    private fun landmarkDifferences(desktop: LandmarkRecording, phone: LandmarkRecording): List<LandmarkDifference> {
        val width = desktop.header.imageWidth.toDouble()
        val height = desktop.header.imageHeight.toDouble()
        val paired = desktop.frames.zip(phone.frames).mapNotNull { (onDesktop, onPhone) ->
            val desktopLandmarks = onDesktop.landmarks
            val phoneLandmarks = onPhone.landmarks
            if (desktopLandmarks != null && phoneLandmarks != null) desktopLandmarks to phoneLandmarks else null
        }
        return LandmarkRecordingFormat.LANDMARK_NAMES.mapIndexed { index, name ->
            val distances = paired.map { (onDesktop, onPhone) ->
                hypot((onDesktop[index].x - onPhone[index].x) * width, (onDesktop[index].y - onPhone[index].y) * height)
            }
            LandmarkDifference(name, distances.size, median(distances), percentile95(distances))
        }
    }

    /** The nearest-rank 95th percentile: the smallest value that at least 95 % of [values] do not exceed. */
    private fun percentile95(values: List<Double>): Double? {
        if (values.isEmpty()) return null
        val sorted = values.sorted()
        return sorted[ceil(0.95 * sorted.size).toInt() - 1]
    }
}
