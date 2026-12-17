package io.github.danyelalgo.gymassistant.analysis.devicecheck

import io.github.danyelalgo.gymassistant.analysis.AngleBand
import io.github.danyelalgo.gymassistant.analysis.BodyLandmark
import io.github.danyelalgo.gymassistant.analysis.CameraPosition
import io.github.danyelalgo.gymassistant.analysis.Exercise
import io.github.danyelalgo.gymassistant.analysis.ExerciseConfig
import io.github.danyelalgo.gymassistant.analysis.BodyPoint
import io.github.danyelalgo.gymassistant.analysis.LandmarkRecording
import io.github.danyelalgo.gymassistant.analysis.ModelVariant
import io.github.danyelalgo.gymassistant.analysis.OneEuroParameters
import io.github.danyelalgo.gymassistant.analysis.RecordedFrame
import io.github.danyelalgo.gymassistant.analysis.RecordingHeader
import io.github.danyelalgo.gymassistant.analysis.RecordingSource
import io.github.danyelalgo.gymassistant.analysis.Side
import kotlin.math.cos
import kotlin.math.sin

// Synthetic recordings for the device check's tests.

/**
 * A desktop recording of a lat pulldown at 30 fps, [width]×[height], with one frame per entry
 * of [poses] (null: no person), stamped as the desktop tool stamps them.
 */
internal fun recording(
    poses: List<List<BodyLandmark>?>,
    width: Int = 360,
    height: Int = 640,
    source: RecordingSource = RecordingSource.VIDEO,
): LandmarkRecording = LandmarkRecording(
    header = RecordingHeader(
        source = source,
        cameraPosition = CameraPosition.SIDE,
        participantCode = "DEV",
        exercise = Exercise.LAT_PULLDOWN,
        measuredSide = null,
        rulesVersion = null,
        modelVariant = ModelVariant.LITE,
        appVersion = "0.1.0+1",
        imageWidth = width,
        imageHeight = height,
        fps = 30.0,
        beepTimestampMs = null,
        silentMode = null,
    ),
    frames = poses.mapIndexed { index, landmarks -> RecordedFrame(Math.round(index * 1000 / 30.0), landmarks, null, null) },
)

/** A desktop recording of [frames] frames without a person. */
internal fun reference(frames: Int, width: Int = 270, height: Int = 480): LandmarkRecording =
    recording(List(frames) { null }, width, height)

/**
 * A lat pulldown configuration whose filter passes the angle through and whose framing is valid
 * from the first frame, so each frame's primary angle is the raw one.
 */
internal val passThrough = ExerciseConfig(
    version = "0.2.0",
    exercise = Exercise.LAT_PULLDOWN,
    requiredPoints = listOf(BodyPoint.SHOULDER, BodyPoint.ELBOW, BodyPoint.WRIST),
    minVisibility = 0.5f,
    minValidFramingMs = 0,
    filter = OneEuroParameters(minCutoffHz = 1e9, beta = 0.0, dCutoffHz = 1.0),
    startBand = AngleBand(125.0, 180.0),
    limit = 110.0,
    hysteresis = 10.0,
    maxLostFramingMs = 1_000,
)

/**
 * The 33 landmarks of a person in a 360×640 frame with both elbows at [elbowDeg]: the upper arm
 * hangs 96 px up to the shoulder, and the forearm 96 px long turns [elbowDeg] away from it. The
 * arms' visibility is [left] and [right].
 */
internal fun arms(elbowDeg: Double, left: Float = 0.9f, right: Float = 0.9f): List<BodyLandmark> {
    val landmarks = MutableList(33) { BodyLandmark(x = 0.5f, y = 0.5f, z = 0f, visibility = 0.9f) }
    val elbowX = 180.0
    val elbowY = 256.0
    val radians = Math.toRadians(elbowDeg)
    val points = mapOf(
        BodyPoint.SHOULDER to (elbowX to elbowY - 96),
        BodyPoint.ELBOW to (elbowX to elbowY),
        BodyPoint.WRIST to (elbowX + 96 * sin(radians) to elbowY - 96 * cos(radians)),
    )
    for ((bodyPoint, xy) in points) {
        for (side in Side.entries) {
            landmarks[bodyPoint.landmarkIndex(side)] =
                BodyLandmark(
                    x = (xy.first / 360).toFloat(),
                    y = (xy.second / 640).toFloat(),
                    z = 0f,
                    visibility = if (side == Side.LEFT) left else right,
                )
        }
    }
    return landmarks
}
