package io.github.danyelalgo.gymassistant.analysis

import android.graphics.Bitmap
import android.os.SystemClock
import android.util.Log
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * PROTOTYPE (SCRUM-57), never merged: lives on `prototype/analysis-input-size` only.
 *
 * Answers one question: does feeding MediaPipe a smaller image than the camera's 640×480
 * raise the set frame rate on the reference phone? Two system properties, settable from the
 * computer with `adb shell setprop`, switch it during a set:
 *
 * - `debug.gymassistant.input_size`: the long side of the image MediaPipe gets, `640` (or
 *   unset), `480` or `320`. Read once a second, so a change applies within a second.
 * - `debug.gymassistant.model`: `full` or `lite` pins the model and turns the automatic switch
 *   to Lite off. Read when the camera starts, so set it before opening P08.
 *
 * The camera keeps capturing 640×480; the frame is scaled down on the analysis thread before
 * MediaPipe. That scaling costs time production would not spend (it would ask CameraX for the
 * smaller size), so its mean is logged as `scale_ms` to be subtracted. The `performance` line
 * also gains the camera clock (`at_ms`, the recording's clock), the frames the camera delivered
 * that second (`camera_fps`) and the delegate MediaPipe runs on.
 */
internal object InputSizePrototype {
    private const val TAG = "InputSizePrototype"
    private const val SIZE_PROPERTY = "debug.gymassistant.input_size"
    private const val MODEL_PROPERTY = "debug.gymassistant.model"

    /** The long side MediaPipe gets now; 0 means the camera frame as it is. */
    @Volatile var longSide: Int = 0
        private set

    private val scaleNanos = AtomicLong()
    private val scaledCount = AtomicLong()
    private val cameraFrames = AtomicInteger()

    /** Rereads the size property; called once a second. */
    fun refresh() {
        longSide = property(SIZE_PROPERTY)?.toIntOrNull()?.takeIf { it in 64..4096 } ?: 0
    }

    /** The pinned model, or null to let [ModelVariantSelector] choose. */
    fun pinnedModel(): ModelVariant? = when (property(MODEL_PROPERTY)?.lowercase()) {
        "full" -> ModelVariant.FULL
        "lite" -> ModelVariant.LITE
        else -> null
    }

    /**
     * [frame] scaled so its long side is [longSide], keeping its aspect ratio. Also counts the
     * frames the camera delivers, so the camera's own rate shows next to the analysed one.
     */
    fun scale(frame: Bitmap): Bitmap {
        cameraFrames.incrementAndGet()
        val (width, height) = inputSize(frame.width, frame.height)
        if (width == frame.width) return frame
        val start = SystemClock.elapsedRealtimeNanos()
        val result = Bitmap.createScaledBitmap(frame, width, height, true)
        scaleNanos.addAndGet(SystemClock.elapsedRealtimeNanos() - start)
        scaledCount.incrementAndGet()
        return result
    }

    /** The mean scaling time since the last call, in milliseconds; null if nothing was scaled. */
    fun takeMeanScaleMs(): Double? {
        val count = scaledCount.getAndSet(0)
        val nanos = scaleNanos.getAndSet(0)
        return if (count == 0L) null else nanos / count / 1e6
    }

    /** The frames the camera delivered since the last call; called once a second. */
    fun takeCameraFrames(): Int = cameraFrames.getAndSet(0)

    /** The size MediaPipe gets from a [frameWidth]×[frameHeight] frame now, as `WxH`. */
    fun describe(frameWidth: Int, frameHeight: Int): String =
        inputSize(frameWidth, frameHeight).let { (width, height) -> "${width}x$height" }

    private fun inputSize(frameWidth: Int, frameHeight: Int): Pair<Int, Int> {
        val frameLong = maxOf(frameWidth, frameHeight)
        val target = longSide
        if (target == 0 || target >= frameLong) return frameWidth to frameHeight
        return frameWidth * target / frameLong to frameHeight * target / frameLong
    }

    @Suppress("PrivateApi")
    private fun property(name: String): String? = try {
        val get = Class.forName("android.os.SystemProperties").getMethod("get", String::class.java)
        (get.invoke(null, name) as String).ifEmpty { null }
    } catch (exception: ReflectiveOperationException) {
        Log.w(TAG, "Cannot read $name", exception)
        null
    }
}
