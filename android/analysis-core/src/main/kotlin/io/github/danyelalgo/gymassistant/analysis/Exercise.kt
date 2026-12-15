package io.github.danyelalgo.gymassistant.analysis

/**
 * One of the three supported machines (Diseño §12.1, `exercise`), with the joint angle that
 * governs its movement (Diseño §4.1).
 */
enum class Exercise(val code: String, val primaryAngle: JointAngle) {
    LEG_PRESS_45("LEG_PRESS_45", JointAngle(BodyPoint.HIP, BodyPoint.KNEE, BodyPoint.ANKLE)),
    LAT_PULLDOWN("LAT_PULLDOWN", JointAngle(BodyPoint.SHOULDER, BodyPoint.ELBOW, BodyPoint.WRIST)),
    LEG_EXTENSION("LEG_EXTENSION", JointAngle(BodyPoint.HIP, BodyPoint.KNEE, BodyPoint.ANKLE));

    companion object {
        fun fromCode(code: String): Exercise? = entries.firstOrNull { it.code == code }
    }
}

/** The angle at [vertex] between the segments to [start] and to [end], on the measured side. */
data class JointAngle(val start: BodyPoint, val vertex: BodyPoint, val end: BodyPoint)
