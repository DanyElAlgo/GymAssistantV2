package io.github.danyelalgo.gymassistant.analysis.tools

import io.github.danyelalgo.gymassistant.analysis.BarBehindNeckRule
import io.github.danyelalgo.gymassistant.analysis.BodyFrame
import io.github.danyelalgo.gymassistant.analysis.BodySmoother
import io.github.danyelalgo.gymassistant.analysis.ErrorCode
import io.github.danyelalgo.gymassistant.analysis.Exercise
import io.github.danyelalgo.gymassistant.analysis.ExerciseConfig
import io.github.danyelalgo.gymassistant.analysis.LandmarkRecording
import io.github.danyelalgo.gymassistant.analysis.Phase
import io.github.danyelalgo.gymassistant.analysis.PoseAnalyzer
import io.github.danyelalgo.gymassistant.analysis.TorsoSwingRule

/**
 * What the lat pulldown's posture rules measure in one repetition the core counts (SCRUM-68):
 * the farthest the wrist gets behind the line of the ear at the turnaround, in trunk lengths
 * (negative: it stays in front), and the longest it stays behind it there without a break; the
 * trunk's least and most lean over the repetition, in degrees from the vertical; and the errors
 * the core gives it. These are the figures the provisional thresholds of rules 0.3.0 are read off.
 */
data class RepetitionPostureMeasures(
    val number: Int,
    val mostWristBehindEar: Double?,
    val longestBehindEarMs: Long,
    val leastLean: Double,
    val mostLean: Double,
    val errors: List<ErrorCode>,
) {
    val leanChange: Double get() = mostLean - leastLean
}

object PostureMeasures {

    /**
     * [recording] replayed through the core with [config] as one set from its first frame, as
     * the fixture tests do, measuring each counted repetition on the same smoothed body points
     * the rules see. A repetition spans from the frame that leaves the start band to the one
     * that closes it, both included.
     */
    fun of(recording: LandmarkRecording, config: ExerciseConfig): List<RepetitionPostureMeasures> {
        require(config.exercise == Exercise.LAT_PULLDOWN) { "The posture measures are the lat pulldown's" }
        val analyzer = PoseAnalyzer(config).apply { startSet() }
        var smoother: BodySmoother? = null
        var span: Span? = null
        val measures = mutableListOf<RepetitionPostureMeasures>()
        for (frame in recording.frames) {
            val pose = frame.pose(recording.header)
            val result = analyzer.analyze(pose, frame.timestampMs)
            // The analyzer's own smoother starts afresh each time framing becomes valid; so does this one.
            val side = result.measuredSide
            val body = if (pose != null && result.framingValid && side != null) {
                (smoother ?: BodySmoother(config, side).also { smoother = it }).body(pose)
            } else {
                smoother = null
                null
            }
            if (Phase.OUTWARD in result.phasesEntered) span = Span()
            span?.add(frame.timestampMs, body, result.phase)
            result.repetition?.let { repetition ->
                measures += span!!.measures(repetition.number, repetition.errors.map { it.errorCode })
                span = null
            }
            // A partial pull or a long framing loss ends the span without a repetition.
            if (result.repetition == null && (Phase.START in result.phasesEntered || Phase.IDLE in result.phasesEntered)) span = null
        }
        return measures
    }

    private class Span {
        private var mostBehind: Double? = null
        private var behindSinceMs: Long? = null
        private var longestBehindMs = 0L
        private var leastLean = Double.POSITIVE_INFINITY
        private var mostLean = Double.NEGATIVE_INFINITY

        fun add(timestampMs: Long, body: BodyFrame?, phase: Phase?) {
            if (body == null) {
                behindSinceMs = null
                return
            }
            val lean = TorsoSwingRule.leanOf(body)
            leastLean = minOf(leastLean, lean)
            mostLean = maxOf(mostLean, lean)
            val behind = if (phase == Phase.TURNAROUND) BarBehindNeckRule.wristBehindEarOf(body) else null
            if (behind != null) mostBehind = maxOf(mostBehind ?: behind, behind)
            if (behind != null && behind > 0) {
                val since = behindSinceMs ?: timestampMs.also { behindSinceMs = it }
                longestBehindMs = maxOf(longestBehindMs, timestampMs - since)
            } else {
                behindSinceMs = null
            }
        }

        fun measures(number: Int, errors: List<ErrorCode>) =
            RepetitionPostureMeasures(number, mostBehind, longestBehindMs, leastLean, mostLean, errors)
    }
}
