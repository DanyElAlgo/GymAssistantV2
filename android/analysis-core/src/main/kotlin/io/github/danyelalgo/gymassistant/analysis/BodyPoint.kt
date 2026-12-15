package io.github.danyelalgo.gymassistant.analysis

/** A side of the body, from the user's point of view, as MediaPipe names it. */
enum class Side(val code: String) {
    LEFT("left"),
    RIGHT("right");

    companion object {
        fun fromCode(code: String): Side? = entries.firstOrNull { it.code == code }
    }
}

/**
 * A tracked point of the body named without its side (ADR-0012): the rules file's
 * `required_points` and the `framing` event's `missing_points` name points this way, and the
 * measured side picks which of its landmarks is used. The nose has a single landmark, which
 * serves either side. Joints are the body points at which joint angles are measured.
 * [code] is the name in the rules file and the channel.
 */
enum class BodyPoint(val code: String, private val leftIndex: Int, private val rightIndex: Int) {
    NOSE("nose", 0, 0),
    EAR("ear", 7, 8),
    SHOULDER("shoulder", 11, 12),
    ELBOW("elbow", 13, 14),
    WRIST("wrist", 15, 16),
    HIP("hip", 23, 24),
    KNEE("knee", 25, 26),
    ANKLE("ankle", 27, 28),
    HEEL("heel", 29, 30),
    FOOT_INDEX("foot_index", 31, 32);

    /** This point's landmark on [side], as an index into [Pose.landmarks]. */
    fun landmarkIndex(side: Side): Int = when (side) {
        Side.LEFT -> leftIndex
        Side.RIGHT -> rightIndex
    }

    companion object {
        fun fromCode(code: String): BodyPoint? = entries.firstOrNull { it.code == code }
    }
}
