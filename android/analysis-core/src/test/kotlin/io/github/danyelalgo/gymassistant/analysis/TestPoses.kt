package io.github.danyelalgo.gymassistant.analysis

// Synthetic poses and configurations shared by the core's tests.

/** A configuration for [exercise] with the provisional values of rules 0.1.0. */
internal fun config(exercise: Exercise) = ExerciseConfig(
    version = "0.1.0",
    exercise = exercise,
    requiredPoints = when (exercise) {
        Exercise.LAT_PULLDOWN -> listOf(BodyPoint.SHOULDER, BodyPoint.ELBOW, BodyPoint.WRIST)
        Exercise.LEG_PRESS_45, Exercise.LEG_EXTENSION -> listOf(BodyPoint.HIP, BodyPoint.KNEE, BodyPoint.ANKLE)
    },
    minVisibility = 0.5f,
    minValidFramingMs = 2_000,
    filter = OneEuroParameters(minCutoffHz = 1.0, beta = 0.0, dCutoffHz = 1.0),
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
