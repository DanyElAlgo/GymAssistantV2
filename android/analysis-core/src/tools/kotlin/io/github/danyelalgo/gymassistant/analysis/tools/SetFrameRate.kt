package io.github.danyelalgo.gymassistant.analysis.tools

import io.github.danyelalgo.gymassistant.analysis.LandmarkRecording

/**
 * One set's set frame rate (GLOSSARY), measured from its landmark recording, for RNF-02
 * (SCRUM-55). A research-build recording has one row per frame analysed during the set, so
 * its timestamps are the measurement.
 *
 * [framesPerSecond] is the set's mean: the [frames] analysed divided by the set's duration. A
 * recording holds no start or stop time, so the duration is estimated as [spanMs], the span
 * from the first frame to the last, plus one mean frame interval, each frame standing for one
 * interval; the rate is therefore (frames − 1) ÷ span.
 * [secondsBelowTarget] counts, among the [wholeSeconds] from the first frame, those with fewer
 * than [TARGET_FPS] frames analysed; the last, partial second is not counted. They are reported
 * alongside the mean, which alone decides [meetsTarget].
 */
class SetFrameRate(
    val frames: Int,
    val spanMs: Long,
    val framesPerSecond: Double,
    val wholeSeconds: Int,
    val secondsBelowTarget: Int,
) {
    val meetsTarget: Boolean
        get() = framesPerSecond >= TARGET_FPS

    companion object {
        /** RNF-02's target, in frames analysed per second during a set. */
        const val TARGET_FPS = 15

        /** The set frame rate of the set [recording] holds, which needs at least two frames. */
        fun of(recording: LandmarkRecording): SetFrameRate {
            val timestamps = recording.frames.map { it.timestampMs }
            require(timestamps.size >= 2) { "A set with ${timestamps.size} frame(s) has no duration to measure" }
            val firstMs = timestamps.first()
            val spanMs = timestamps.last() - firstMs
            val wholeSeconds = (spanMs / 1000).toInt()
            val framesBySecond = timestamps.groupingBy { ((it - firstMs) / 1000).toInt() }.eachCount()
            return SetFrameRate(
                frames = timestamps.size,
                spanMs = spanMs,
                framesPerSecond = (timestamps.size - 1) * 1000.0 / spanMs,
                wholeSeconds = wholeSeconds,
                secondsBelowTarget = (0 until wholeSeconds).count { (framesBySecond[it] ?: 0) < TARGET_FPS },
            )
        }
    }
}
