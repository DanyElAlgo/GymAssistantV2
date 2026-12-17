package io.github.danyelalgo.gymassistant.analysis

/**
 * One tracked body point in a [Pose]: coordinates normalised to the analysed frame
 * (unmirrored, upright), and the model's confidence that the point is visible.
 */
data class BodyLandmark(val x: Float, val y: Float, val z: Float, val visibility: Float)

/**
 * One tracked body point in MediaPipe's world coordinates: metres, with the origin between the
 * hips. Its visibility is that of the [BodyLandmark] with the same index.
 */
data class WorldLandmark(val x: Float, val y: Float, val z: Float)

/**
 * The 33 landmarks MediaPipe estimates from one frame, in MediaPipe's index order, and the
 * frame's upright size in pixels. Coordinates are normalised to each axis separately, so the
 * size is needed to measure angles. [worldLandmarks] are the same 33 points in world
 * coordinates, recorded for the leg press's foot rotation rule (Marco Teórico §2.5), which is to
 * measure on them; null where they are not known, as in a recording made before SCRUM-70.
 */
data class Pose(
    val landmarks: List<BodyLandmark>,
    val timestampMs: Long,
    val imageWidth: Int,
    val imageHeight: Int,
    val worldLandmarks: List<WorldLandmark>? = null,
)
