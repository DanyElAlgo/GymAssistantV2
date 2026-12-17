package io.github.danyelalgo.gymassistant.analysis

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.Size
import android.view.View
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker

/** The filtered primary angle in degrees, and the landmark of the joint it is measured at. */
data class PrimaryAngleReading(val degrees: Double, val landmarkIndex: Int)

/**
 * Draws the latest pose over the camera preview: mirrored over the front camera's mirrored
 * preview, so it lines up with the user's image, and unmirrored over the rear camera's (ADR-0011,
 * amended). In ROM measurement only the measured side's body points are drawn. Each segment fades with its landmarks' visibility; no visibility
 * threshold is applied here, since thresholds belong in the rules file (ADR-0006). The primary
 * angle goes beside its joint through [PrimaryAngleLabel], which draws only in the research
 * build (ADR-0013).
 */
class SkeletonOverlayView(context: Context) : View(context) {
    private var pose: Pose? = null
    private var analysisSize: Size? = null
    private var previewSize: Size? = null
    private var angle: PrimaryAngleReading? = null
    private var mirrored = true
    private var shownLandmarks: Set<Int>? = null
    private val angleLabel = PrimaryAngleLabel(context)

    private val density = resources.displayMetrics.density
    private val bonePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        strokeWidth = 4 * density
        strokeCap = Paint.Cap.ROUND
    }
    private val landmarkPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    /**
     * Call on the main thread; a null [pose] clears the skeleton, and a null [angle] its label.
     * [mirrored] follows the preview; [shownLandmarks], when given, are the only landmarks drawn,
     * with the segments between them.
     */
    fun show(
        pose: Pose?,
        analysisSize: Size?,
        previewSize: Size?,
        angle: PrimaryAngleReading?,
        mirrored: Boolean = true,
        shownLandmarks: Set<Int>? = null,
    ) {
        this.pose = pose
        this.analysisSize = analysisSize
        this.previewSize = previewSize
        this.angle = angle
        this.mirrored = mirrored
        this.shownLandmarks = shownLandmarks
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val landmarks = pose?.landmarks ?: return
        val analysis = analysisSize ?: return
        val preview = previewSize ?: return
        val projection = PreviewProjection(
            analysisWidth = analysis.width,
            analysisHeight = analysis.height,
            previewWidth = preview.width,
            previewHeight = preview.height,
            viewWidth = width.toFloat(),
            viewHeight = height.toFloat(),
            mirrored = mirrored,
        )
        val shown = shownLandmarks
        val points = landmarks.map { projection.project(it.x, it.y) }

        for (connection in PoseLandmarker.POSE_LANDMARKS) {
            val start = connection.start()
            val end = connection.end()
            if (shown != null && (start !in shown || end !in shown)) continue
            bonePaint.alpha = alphaOf(minOf(landmarks[start].visibility, landmarks[end].visibility))
            canvas.drawLine(points[start].x, points[start].y, points[end].x, points[end].y, bonePaint)
        }
        for ((index, landmark) in landmarks.withIndex()) {
            if (shown != null && index !in shown) continue
            val point = points[index]
            landmarkPaint.color = LANDMARK_COLOR
            landmarkPaint.alpha = alphaOf(landmark.visibility)
            canvas.drawCircle(point.x, point.y, 5 * density, landmarkPaint)
        }
        angle?.let { angleLabel.draw(canvas, points[it.landmarkIndex], it.degrees) }
    }

    private fun alphaOf(visibility: Float) = (visibility.coerceIn(0f, 1f) * 255).toInt()

    private companion object {
        val LANDMARK_COLOR = Color.rgb(0x26, 0xA6, 0x9A)
    }
}
