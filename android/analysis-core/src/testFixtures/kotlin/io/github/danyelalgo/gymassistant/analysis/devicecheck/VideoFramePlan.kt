package io.github.danyelalgo.gymassistant.analysis.devicecheck

import io.github.danyelalgo.gymassistant.analysis.LandmarkRecording
import kotlin.math.min
import kotlin.math.round

/**
 * A video's track as the phone's decoder describes it: the frames' stored size, the rotation
 * the video asks for (phones store portrait videos as landscape frames plus a rotation), and
 * how many frames it has.
 */
data class VideoTrack(val storedWidth: Int, val storedHeight: Int, val rotationDegrees: Int, val frameCount: Int)

/**
 * How the phone feeds a video to MediaPipe so that its frames pair one to one with the desktop
 * tool's recording of the same video (SCRUM-59): each frame upright, scaled to the recording's
 * analysed size, and stamped with the timestamp of the recording's frame at the same index.
 *
 * The size follows `video_to_recording.py`: the largest size within the desktop tool's 480×640
 * frame that keeps the video's aspect ratio, rounded as Python rounds, never enlarged.
 */
class VideoFramePlan private constructor(
    private val track: VideoTrack,
    val uprightWidth: Int,
    val uprightHeight: Int,
    val analysisWidth: Int,
    val analysisHeight: Int,
    /** One per frame, in frame order. */
    val timestampsMs: List<Long>,
) {
    /**
     * The clockwise rotation to apply to a frame the decoder returned at [decodedWidth]×[decodedHeight]:
     * none when the decoder already applied the stored rotation, the stored rotation otherwise.
     */
    fun rotationFor(decodedWidth: Int, decodedHeight: Int): Int = when {
        decodedWidth == uprightWidth && decodedHeight == uprightHeight -> 0
        decodedWidth == track.storedWidth && decodedHeight == track.storedHeight -> track.rotationDegrees
        else -> error(
            "A decoded frame is ${decodedWidth}×$decodedHeight, neither stored (${track.storedWidth}×${track.storedHeight}) " +
                "nor upright (${uprightWidth}×$uprightHeight)",
        )
    }

    companion object {
        private const val ANALYSIS_FRAME_WIDTH = 480
        private const val ANALYSIS_FRAME_HEIGHT = 640

        /**
         * The plan for [track] against the desktop [reference] of the same video. Fails when the
         * two can't pair one to one: other frame counts, or another analysed size.
         */
        fun against(reference: LandmarkRecording, track: VideoTrack): VideoFramePlan {
            val quarterTurn = track.rotationDegrees % 180 != 0
            val width = if (quarterTurn) track.storedHeight else track.storedWidth
            val height = if (quarterTurn) track.storedWidth else track.storedHeight
            val scale = min(min(ANALYSIS_FRAME_WIDTH.toDouble() / width, ANALYSIS_FRAME_HEIGHT.toDouble() / height), 1.0)
            // Half to even, as Python's round().
            val analysisWidth = round(width * scale).toInt()
            val analysisHeight = round(height * scale).toInt()
            val header = reference.header
            require(track.frameCount == reference.frames.size) {
                "The video has ${track.frameCount} frames, the desktop recording ${reference.frames.size}"
            }
            require(analysisWidth == header.imageWidth && analysisHeight == header.imageHeight) {
                "The video is analysed at ${analysisWidth}×$analysisHeight, the desktop recording at ${header.imageWidth}×${header.imageHeight}"
            }
            return VideoFramePlan(track, width, height, analysisWidth, analysisHeight, reference.frames.map { it.timestampMs })
        }
    }
}
