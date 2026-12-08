package io.github.danyelalgo.gymassistant.analysis

import android.util.Log

private const val TAG = "ModelVariantOverride"

/** Set from the computer with `adb shell setprop debug.gymassistant.model full` (or `lite`). */
private const val MODEL_PROPERTY = "debug.gymassistant.model"

/**
 * Research build only (ADR-0013): the value of the `debug.gymassistant.model` system property,
 * which replaces [ModelVariant.FIXED] for measurements on the reference phone, or null when it
 * is unset or cannot be read. The Play build has a version of this function that returns null.
 */
@Suppress("PrivateApi")
fun readModelVariantOverride(): String? = try {
    val get = Class.forName("android.os.SystemProperties").getMethod("get", String::class.java)
    (get.invoke(null, MODEL_PROPERTY) as String).ifEmpty { null }
} catch (exception: ReflectiveOperationException) {
    Log.w(TAG, "Cannot read $MODEL_PROPERTY", exception)
    null
}
