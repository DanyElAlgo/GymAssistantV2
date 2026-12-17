package io.github.danyelalgo.gymassistant.analysis

import io.flutter.plugin.common.EventChannel

/**
 * Sends analysis events over EventChannel `gymassistant/analysis/events` (Diseño §11.4).
 * Every event is a map with a `type` and its emission time `t`, in wall-clock milliseconds so
 * Dart can add the delivery latency on the same clock. Events carry data, never images
 * (ADR-0005). Call from the main thread; events are dropped while Flutter isn't listening.
 */
class EventEmitter : EventChannel.StreamHandler {
    private var sink: EventChannel.EventSink? = null

    override fun onListen(arguments: Any?, events: EventChannel.EventSink) {
        sink = events
    }

    override fun onCancel(arguments: Any?) {
        sink = null
    }

    /** `performance`, once per second: fps and the median capture-to-analysis latency. */
    fun emitPerformance(sample: PerformanceSample) {
        emit("performance", mapOf("fps" to sample.fps, "latency_ms" to sample.latencyMs))
    }

    /**
     * `framing`, when the result changes: whether a person is seen, whether framing is valid,
     * the missing body points by name, without side (ADR-0012), the measured side once valid, and
     * whether the user is in the start position, before a set too (HU-34).
     */
    fun emitFraming(result: FrameAnalysis) {
        emit(
            "framing",
            mapOf(
                "person_detected" to result.personDetected,
                "is_valid" to result.framingValid,
                "missing_points" to result.missingPoints.map { it.code },
                "measured_side" to result.measuredSide?.code,
                "in_start_position" to result.inStartPosition,
            ),
        )
    }

    /**
     * `framing` in ROM mode (ADR-0016), when the result changes: the same keys as in training. The
     * measured side is the one the professional chose, and there is no start position in a ROM
     * trial, so `in_start_position` is false.
     */
    fun emitRomFraming(result: RomFrameAnalysis, side: Side) {
        emit(
            "framing",
            mapOf(
                "person_detected" to result.personDetected,
                "is_valid" to result.framingValid,
                "missing_points" to result.missingPoints.map { it.code },
                "measured_side" to side.code,
                "in_start_position" to false,
            ),
        )
    }

    /** `phase`, for each phase the repetition enters during a set (DE-01), in order. */
    fun emitPhase(phase: Phase) {
        emit("phase", mapOf("phase" to phase.code))
    }

    /**
     * `repetition`, as each one closes: its number from 1, duration, errors and angle range in
     * degrees. `errors` are its distinct error codes in the order they were first confirmed, and
     * `error_offsets_ms`, one per error, when each was confirmed after the repetition began.
     */
    fun emitRepetition(repetition: Repetition) {
        emit(
            "repetition",
            mapOf(
                "number" to repetition.number,
                "duration_ms" to repetition.durationMs,
                "is_correct" to repetition.isCorrect,
                "errors" to repetition.errors.map { it.errorCode.code },
                "error_offsets_ms" to repetition.errors.map { it.offsetMs },
                "min_angle" to repetition.minAngle,
                "max_angle" to repetition.maxAngle,
            ),
        )
    }

    /**
     * `error`, as each posture error is confirmed during a set, in silent mode too: its code, its
     * priority (1 the highest), and [capturedAtMs], when the frame that confirmed it was captured,
     * in wall-clock milliseconds like `t`, so Dart can time the alert latency from it.
     */
    fun emitError(error: ConfirmedError, capturedAtMs: Long) {
        emit("error", mapOf("error_code" to error.errorCode.code, "priority" to error.priority, "captured_at_ms" to capturedAtMs))
    }

    private fun emit(type: String, fields: Map<String, Any?>) {
        sink?.success(mapOf("type" to type, "t" to System.currentTimeMillis()) + fields)
    }
}
