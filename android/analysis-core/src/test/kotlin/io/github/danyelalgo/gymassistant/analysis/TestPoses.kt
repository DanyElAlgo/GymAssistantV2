package io.github.danyelalgo.gymassistant.analysis

// Synthetic poses and configurations shared by the core's tests.

import kotlin.math.cos
import kotlin.math.sin

/**
 * A configuration for [exercise] with the provisional framing and filter values of rules 0.2.0,
 * and phase thresholds chosen for the tests: the knee closes from 145–180° to 115° in the leg
 * press, the elbow from 125–180° to 110° in the lat pulldown, and the knee opens from 60–115° to
 * 135° in the leg extension, each with 10° of hysteresis and up to 1 s of lost framing.
 */
internal fun config(exercise: Exercise) = ExerciseConfig(
    version = "0.2.0",
    exercise = exercise,
    requiredPoints = when (exercise) {
        Exercise.LAT_PULLDOWN -> listOf(BodyPoint.SHOULDER, BodyPoint.ELBOW, BodyPoint.WRIST)
        Exercise.LEG_PRESS_45, Exercise.LEG_EXTENSION -> listOf(BodyPoint.HIP, BodyPoint.KNEE, BodyPoint.ANKLE)
    },
    minVisibility = 0.5f,
    minValidFramingMs = 2_000,
    filter = OneEuroParameters(minCutoffHz = 1.0, beta = 0.0, dCutoffHz = 1.0),
    startBand = when (exercise) {
        Exercise.LEG_PRESS_45 -> AngleBand(145.0, 180.0)
        Exercise.LAT_PULLDOWN -> AngleBand(125.0, 180.0)
        Exercise.LEG_EXTENSION -> AngleBand(60.0, 115.0)
    },
    limit = when (exercise) {
        Exercise.LEG_PRESS_45 -> 115.0
        Exercise.LAT_PULLDOWN -> 110.0
        Exercise.LEG_EXTENSION -> 135.0
    },
    hysteresis = 10.0,
    maxLostFramingMs = 1_000,
)

/** One pose every 100 ms over [range], made by [poseAt] from its timestamp. */
internal fun everyTenthOfASecond(range: LongRange, poseAt: (Long) -> Pose?): List<Pose?> =
    range.step(100).map(poseAt)

/** An upright 480×640 analysed frame, the app's size until SCRUM-55 and close to the desktop tool's. */
internal const val FRAME_WIDTH = 480
internal const val FRAME_HEIGHT = 640

/**
 * A pose at [t] ms in which every landmark is inside the image with visibility [left] on the
 * left side and [right] on the right side, except [hidden] ones (visibility 0) and [outside]
 * ones (visible, but beyond the image's right edge). The nose has one landmark for both
 * sides, so hiding it, or moving it outside, on either side does so on both.
 *
 * Both sides stand straight: shoulder over elbow over wrist, and hip over knee over ankle, so
 * every primary angle is 180°. [at] moves chosen landmarks to other normalised coordinates.
 */
internal fun pose(
    t: Long,
    left: Float = 0.9f,
    right: Float = 0.9f,
    hidden: Set<Pair<BodyPoint, Side>> = emptySet(),
    outside: Set<Pair<BodyPoint, Side>> = emptySet(),
    at: Map<BodyPoint, Pair<Float, Float>> = emptyMap(),
): Pose {
    val landmarks = MutableList(33) { BodyLandmark(x = 0.5f, y = 0.5f, z = 0f, visibility = 0.9f) }
    val hiddenIndices = hidden.map { (point, side) -> point.landmarkIndex(side) }.toSet()
    val outsideIndices = outside.map { (point, side) -> point.landmarkIndex(side) }.toSet()
    for (point in BodyPoint.entries) {
        for (side in Side.entries) {
            val visibility = when {
                point.landmarkIndex(side) in hiddenIndices -> 0f
                side == Side.LEFT -> left
                else -> right
            }
            val (x, y) = at[point] ?: (0.5f to STRAIGHT_Y.getValue(point))
            landmarks[point.landmarkIndex(side)] =
                BodyLandmark(x = if (point.landmarkIndex(side) in outsideIndices) 1.2f else x, y = y, z = 0f, visibility = visibility)
        }
    }
    return Pose(landmarks, timestampMs = t, imageWidth = FRAME_WIDTH, imageHeight = FRAME_HEIGHT)
}

private val STRAIGHT_Y = mapOf(
    BodyPoint.NOSE to 0.1f,
    BodyPoint.EAR to 0.1f,
    BodyPoint.SHOULDER to 0.25f,
    BodyPoint.ELBOW to 0.4f,
    BodyPoint.WRIST to 0.55f,
    BodyPoint.HIP to 0.5f,
    BodyPoint.KNEE to 0.65f,
    BodyPoint.ANKLE to 0.8f,
    BodyPoint.HEEL to 0.85f,
    BodyPoint.FOOT_INDEX to 0.85f,
)

/**
 * A pose at [t] ms in which [exercise]'s primary angle measures [degrees] on both sides: the
 * segment to its start point goes 96 px straight up from the vertex, and the one to its end point
 * 96 px long, turned [degrees] away from it. Every other landmark is as in [pose].
 */
internal fun poseWithAngle(t: Long, exercise: Exercise, degrees: Double): Pose {
    val (start, vertex, end) = exercise.primaryAngle
    val radians = Math.toRadians(degrees)
    return pose(
        t,
        at = mapOf(
            start to (0.5f to 0.25f),
            vertex to (0.5f to 0.4f),
            end to ((0.5 + SEGMENT_PX * sin(radians) / FRAME_WIDTH).toFloat() to (0.4 - SEGMENT_PX * cos(radians) / FRAME_HEIGHT).toFloat()),
        ),
    )
}

private const val SEGMENT_PX = 96.0

/**
 * A lat pulldown pose at [t] ms facing right, whose elbow measures [elbow] degrees as in
 * [poseWithAngle], with the ear [wristBehindEar] trunk lengths in front of the wrist (negative:
 * the wrist is in front of the ear) and the nose ahead of the ear, and the trunk, hip to
 * shoulder, [TRUNK_PX] long and leaning [lean] degrees from the vertical (positive: the shoulder
 * right of the hip, towards the face).
 */
internal fun latPulldownPose(t: Long, elbow: Double, wristBehindEar: Double = -0.3, lean: Double = 0.0): Pose {
    val radians = Math.toRadians(elbow)
    val shoulderX = 0.5 * FRAME_WIDTH
    val shoulderY = 0.25 * FRAME_HEIGHT
    val wristX = shoulderX + SEGMENT_PX * sin(radians)
    val wristY = 0.4 * FRAME_HEIGHT - SEGMENT_PX * cos(radians)
    val earX = wristX + wristBehindEar * TRUNK_PX
    val leanRadians = Math.toRadians(lean)
    fun normalised(x: Double, y: Double) = (x / FRAME_WIDTH).toFloat() to (y / FRAME_HEIGHT).toFloat()
    return pose(
        t,
        at = mapOf(
            BodyPoint.SHOULDER to normalised(shoulderX, shoulderY),
            BodyPoint.ELBOW to normalised(shoulderX, 0.4 * FRAME_HEIGHT),
            BodyPoint.WRIST to normalised(wristX, wristY),
            BodyPoint.EAR to normalised(earX, 0.1 * FRAME_HEIGHT),
            BodyPoint.NOSE to normalised(earX + 20, 0.1 * FRAME_HEIGHT),
            BodyPoint.HIP to normalised(shoulderX - TRUNK_PX * sin(leanRadians), shoulderY + TRUNK_PX * cos(leanRadians)),
        ),
    )
}

internal const val TRUNK_PX = 160.0
