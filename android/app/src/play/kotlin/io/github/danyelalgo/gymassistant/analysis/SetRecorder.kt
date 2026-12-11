package io.github.danyelalgo.gymassistant.analysis

import android.app.Activity
import io.flutter.plugin.common.BinaryMessenger

/**
 * The Play build records nothing: landmark recording, the synchronisation beep and the research
 * settings exist only in the research build (ADR-0013), so this version does nothing and
 * registers no channel.
 */
@Suppress("UNUSED_PARAMETER")
class SetRecorder(activity: Activity, messenger: BinaryMessenger) {
    fun startSet(start: SetStart) = Unit

    fun record(capturedAtMs: Long, pose: Pose?, result: FrameAnalysis) = Unit

    fun stopSet() = Unit

    fun dispose() = Unit
}
