package io.github.danyelalgo.gymassistant.analysis.tools

import io.github.danyelalgo.gymassistant.analysis.LandmarkRecording
import io.github.danyelalgo.gymassistant.analysis.ModelVariant
import io.github.danyelalgo.gymassistant.analysis.Side
import io.github.danyelalgo.gymassistant.analysis.median
import io.github.danyelalgo.gymassistant.analysis.percentile95
import kotlin.math.abs

/**
 * Per-frame primary angle differences in degrees, as [valuesDeg], with their median, nearest-rank
 * 95th percentile and largest value, each null without any difference.
 */
class AngleDifferences(val valuesDeg: List<Double>) {
    val medianDeg: Double? = median(valuesDeg)
    val p95Deg: Double? = percentile95(valuesDeg)
    val maxDeg: Double? = valuesDeg.maxOrNull()
}

/**
 * How far the primary angle (the elbow, for the lat pulldown) moves when one video is analysed
 * with Lite instead of Full, frame by frame, for SCRUM-55's model-variant ADR. Both recordings
 * are the video tool's, already analysed, so the angles compared are the ones their
 * `primary_angle` columns hold.
 *
 * [differences] are over the frames where both have an angle; [angleOnlyWithFull] and
 * [angleOnlyWithLite] count the frames where only one has. [fullSide] and [liteSide] are the
 * sides each analysis measured.
 */
class VariantComparison(
    val frames: Int,
    val fullSide: Side?,
    val liteSide: Side?,
    val angleOnlyWithFull: Int,
    val angleOnlyWithLite: Int,
    val differences: AngleDifferences,
) {
    companion object {
        /**
         * Compares [full] and [lite], the analysed recordings of one video made with each
         * model. Fails unless they are, and pair frame by frame.
         */
        fun compare(full: LandmarkRecording, lite: LandmarkRecording): VariantComparison {
            for ((recording, variant) in listOf(full to ModelVariant.FULL, lite to ModelVariant.LITE)) {
                require(recording.header.modelVariant == variant) {
                    "Expected a recording made with $variant, got one made with ${recording.header.modelVariant}"
                }
                require(recording.header.rulesVersion != null) { "The $variant recording has not been analysed" }
            }
            require(full.frames.size == lite.frames.size) {
                "The Full recording has ${full.frames.size} frames, the Lite recording ${lite.frames.size}"
            }
            val pairs = full.frames.zip(lite.frames)
            pairs.firstOrNull { (withFull, withLite) -> withFull.timestampMs != withLite.timestampMs }?.let { (withFull, withLite) ->
                throw IllegalArgumentException(
                    "Frames at ${withFull.timestampMs} ms with Full and ${withLite.timestampMs} ms with Lite do not pair",
                )
            }
            return VariantComparison(
                frames = pairs.size,
                fullSide = full.header.measuredSide,
                liteSide = lite.header.measuredSide,
                angleOnlyWithFull = pairs.count { (withFull, withLite) -> withFull.primaryAngle != null && withLite.primaryAngle == null },
                angleOnlyWithLite = pairs.count { (withFull, withLite) -> withFull.primaryAngle == null && withLite.primaryAngle != null },
                differences = AngleDifferences(
                    pairs.mapNotNull { (withFull, withLite) ->
                        val fullAngle = withFull.primaryAngle
                        val liteAngle = withLite.primaryAngle
                        if (fullAngle != null && liteAngle != null) abs(fullAngle - liteAngle) else null
                    },
                ),
            )
        }
    }
}
