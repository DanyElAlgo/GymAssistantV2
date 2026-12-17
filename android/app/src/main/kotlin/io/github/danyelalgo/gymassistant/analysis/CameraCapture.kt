package io.github.danyelalgo.gymassistant.analysis

import android.graphics.Bitmap
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCharacteristics
import android.os.SystemClock
import android.util.Log
import android.util.Range
import android.util.Size
import android.view.Surface
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.lifecycle.LifecycleOwner
import java.util.concurrent.Executor
import kotlin.math.roundToInt

/**
 * The camera a capture runs on (ADR-0011, amended): the front one for training, facing the user,
 * and the rear one for ROM measurement, facing the patient while the professional reads the
 * screen. [code] is its name on the channel.
 */
enum class CameraLens(val code: String) {
    FRONT("front"),
    REAR("rear");

    companion object {
        fun fromCode(code: String?): CameraLens? = entries.firstOrNull { it.code == code }
    }
}

/**
 * CameraX capture from [lens] (ADR-0011): a 1280×720 preview, mirrored by PreviewView for the
 * front camera only, and 640×480 frames at 30 fps for analysis, keeping only the latest frame.
 * Each analysis frame is scaled down to 480 on its long side, 360×480 upright, the size SCRUM-57
 * measured fastest with Lite. The reference phone's front camera does not offer 480×360 itself
 * (SCRUM-55). A camera without 640×480 gets the closest 4:3 size CameraX finds, scaled the same
 * way; [start] logs the lens's 4:3 sizes and the one chosen, so the rear camera's can be read off
 * the reference phone (SCRUM-87).
 *
 * Analysis frames arrive upright and unmirrored on [analysisExecutor], with their capture time
 * in milliseconds on [clockMs], and are never kept after `onFrame` returns (ADR-0005).
 * Call [start], [showIn] and [stop] on the main thread.
 */
class CameraCapture(
    private val cameraProvider: ProcessCameraProvider,
    private val analysisExecutor: Executor,
) {
    /** The camera running, or last run; front until [start] says otherwise. */
    @Volatile
    var lens: CameraLens = CameraLens.FRONT
        private set

    /** The clock the camera stamps frames with, in milliseconds; known once started. */
    @Volatile
    var clockMs: () -> Long = SystemClock::uptimeMillis
        private set

    /** The preview stream's size, upright; null until started. */
    var previewSize: Size? = null
        private set

    private var preview: Preview? = null

    /** Whether the camera is bound and delivering frames, from [start] until [stop]. */
    val isRunning: Boolean
        get() = preview != null

    @OptIn(ExperimentalCamera2Interop::class)
    fun start(owner: LifecycleOwner, previewView: PreviewView, lens: CameraLens, onFrame: (frame: Bitmap, capturedAtMs: Long) -> Unit) {
        // The view may not be on screen yet; P08 is fixed in portrait (SCRUM-45).
        val rotation = previewView.display?.rotation ?: Surface.ROTATION_0
        val preview = Preview.Builder()
            .setResolutionSelector(resolution(PREVIEW_SIZE, AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY))
            .setTargetFrameRate(TARGET_FPS)
            .setTargetRotation(rotation)
            .build()
            .also { it.surfaceProvider = previewView.surfaceProvider }
        val analysis = ImageAnalysis.Builder()
            .setResolutionSelector(resolution(CAPTURE_SIZE, AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY))
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
            .setOutputImageRotationEnabled(true)
            .setTargetRotation(rotation)
            .build()
        analysis.setAnalyzer(analysisExecutor) { image ->
            image.use { onFrame(it.toBitmap().scaledForAnalysis(), it.imageInfo.timestamp / 1_000_000) }
        }

        cameraProvider.unbindAll()
        val selector = when (lens) {
            CameraLens.FRONT -> CameraSelector.DEFAULT_FRONT_CAMERA
            CameraLens.REAR -> CameraSelector.DEFAULT_BACK_CAMERA
        }
        val camera = cameraProvider.bindToLifecycle(owner, selector, preview, analysis)
        this.lens = lens
        logAnalysisSizes(Camera2CameraInfo.from(camera.cameraInfo), analysis)

        // Frames are stamped with the sensor's clock; latency must be measured on the same one.
        val timestampSource = Camera2CameraInfo.from(camera.cameraInfo)
            .getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_TIMESTAMP_SOURCE)
        clockMs = if (timestampSource == CameraCharacteristics.SENSOR_INFO_TIMESTAMP_SOURCE_REALTIME) {
            SystemClock::elapsedRealtime
        } else {
            SystemClock::uptimeMillis
        }
        previewSize = preview.resolutionInfo?.let { info ->
            val size = info.resolution
            if (info.rotationDegrees % 180 == 0) size else Size(size.height, size.width)
        }
        this.preview = preview
    }

    /**
     * Moves the running preview into [previewView] without stopping the camera, so analysis
     * goes on uninterrupted while P08 hands over to P09.
     */
    fun showIn(previewView: PreviewView) {
        preview?.surfaceProvider = previewView.surfaceProvider
    }

    fun stop() {
        cameraProvider.unbindAll()
        previewSize = null
        preview = null
    }

    /** Logs the 4:3 sizes [info]'s camera offers for analysis, and the size CameraX chose. */
    @OptIn(ExperimentalCamera2Interop::class)
    private fun logAnalysisSizes(info: Camera2CameraInfo, analysis: ImageAnalysis) {
        val sizes = info.getCameraCharacteristic(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
            ?.getOutputSizes(ImageFormat.YUV_420_888)
            ?.filter { it.width * 3 == it.height * 4 }
            ?.sortedBy { it.width }
            ?.joinToString { "${it.width}x${it.height}" }
        Log.i(TAG, "camera lens=${lens.code} sizes_4_3=[${sizes.orEmpty()}] analysis=${analysis.resolutionInfo?.resolution}")
    }

    /** This frame fitted to [ANALYSIS_LONG_SIDE] on its long side, keeping its aspect ratio. */
    private fun Bitmap.scaledForAnalysis(): Bitmap {
        val scale = ANALYSIS_LONG_SIDE.toFloat() / maxOf(width, height)
        if (scale >= 1f) return this
        val scaled = Bitmap.createScaledBitmap(this, (width * scale).roundToInt(), (height * scale).roundToInt(), true)
        // Only the scaled copy reaches MediaPipe, so the camera's frame is freed at once.
        recycle()
        return scaled
    }

    private fun resolution(size: Size, aspectRatio: AspectRatioStrategy) = ResolutionSelector.Builder()
        .setAspectRatioStrategy(aspectRatio)
        .setResolutionStrategy(ResolutionStrategy(size, ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER))
        .build()

    companion object {
        private const val TAG = "CameraCapture"

        /** The frame rate the camera is asked for, in both streams. */
        const val FRAME_RATE = 30
        private val PREVIEW_SIZE = Size(1280, 720)
        private val CAPTURE_SIZE = Size(640, 480)
        private const val ANALYSIS_LONG_SIDE = 480
        private val TARGET_FPS = Range(FRAME_RATE, FRAME_RATE)
    }
}
