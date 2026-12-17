package io.github.danyelalgo.gymassistant.analysis

/**
 * What the ROM analysis found in one frame.
 *
 * [missingPoints] lists, in the ROM rules file's order (the joint angle's body points, then the
 * facing ones), the required body points not seen on the measured side; every one of them when
 * no person was detected. Framing is valid when none is missing.
 */
data class RomFrameAnalysis(
    val personDetected: Boolean,
    val framingValid: Boolean,
    val missingPoints: List<BodyPoint>,
)

/**
 * The ROM analyser's entry point (ADR-0016), the counterpart of [PoseAnalyzer] for one ROM
 * movement: built from that movement's configuration and the [side] the professional chose, it
 * analyses the poses in capture order, one frame at a time. The side is never chosen
 * automatically, unlike training's (ADR-0012).
 *
 * Framing: a required body point is seen on [side] with the same criterion as in training, its
 * landmark visible at least [RomMovementConfig.minVisibility] and inside the image. The nose has
 * a single landmark, which serves either side.
 *
 * Not thread-safe: call it from one thread at a time.
 */
class RomAnalyzer(private val config: RomMovementConfig, val side: Side) {

    /** Analyses the next frame, captured at [timestampMs]; [pose] is null when no person was detected in it. */
    @Suppress("UNUSED_PARAMETER") // The clinical angle, the level check and the plateau will time frames on it.
    fun analyze(pose: Pose?, timestampMs: Long): RomFrameAnalysis {
        if (pose == null) return RomFrameAnalysis(personDetected = false, framingValid = false, missingPoints = config.requiredPoints)
        val missing = pose.missingPoints(config.requiredPoints, side, config.minVisibility)
        return RomFrameAnalysis(personDetected = true, framingValid = missing.isEmpty(), missingPoints = missing)
    }
}
