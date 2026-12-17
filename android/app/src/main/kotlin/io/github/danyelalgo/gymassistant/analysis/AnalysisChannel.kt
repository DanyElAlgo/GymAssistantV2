package io.github.danyelalgo.gymassistant.analysis

import android.app.Activity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.EventChannel
import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel

/**
 * The native side of the Flutter ↔ Kotlin contract (Diseño §11.4): MethodChannel
 * `gymassistant/analysis`, EventChannel `gymassistant/analysis/events` and the
 * `gymassistant/camera-view` PlatformView, with ROM mode's methods (SCRUM-87, ADR-0016).
 */
class AnalysisChannel private constructor(private val controller: AnalysisController) : MethodChannel.MethodCallHandler {

    override fun onMethodCall(call: MethodCall, result: MethodChannel.Result) {
        when (call.method) {
            // Without a lens, or with one this version doesn't know, the front camera, as before ROM mode.
            "startCamera" -> controller.startCamera(CameraLens.fromCode(call.argument<String>("lens")) ?: CameraLens.FRONT, result::complete)
            "releaseCamera" -> {
                controller.releaseCamera()
                result.success(null)
            }
            "checkFraming" -> controller.checkFraming(
                exerciseCode = call.argument<String>("exercise").orEmpty(),
                rulesVersion = call.argument<String>("rulesVersion").orEmpty(),
                onDone = result::complete,
            )
            "startSet" -> controller.startSet(
                exerciseCode = call.argument<String>("exercise").orEmpty(),
                rulesVersion = call.argument<String>("rulesVersion").orEmpty(),
                silentMode = call.argument<Boolean>("silentMode"),
                onDone = result::complete,
            )
            "stopSet" -> controller.stopSet { summary, errorCode, message ->
                if (errorCode == null) result.success(summary) else result.error(errorCode, message, null)
            }
            "startRomMode" -> controller.startRomMode(
                movementCode = call.argument<String>("movement").orEmpty(),
                sideCode = call.argument<String>("side").orEmpty(),
                romRulesVersion = call.argument<String>("romRulesVersion").orEmpty(),
                onDone = result::complete,
            )
            "stopRomMode" -> {
                controller.stopRomMode()
                result.success(null)
            }
            "capabilities" -> result.success(controller.capabilities())
            else -> result.notImplemented()
        }
    }

    companion object {
        /** Wires the channels and the camera view into [engine]; returns the controller to dispose. */
        fun register(engine: FlutterEngine, activity: Activity): AnalysisController {
            val messenger = engine.dartExecutor.binaryMessenger
            val emitter = EventEmitter()
            val controller = AnalysisController(activity, emitter, SetRecorder(activity, messenger))
            MethodChannel(messenger, "gymassistant/analysis").setMethodCallHandler(AnalysisChannel(controller))
            EventChannel(messenger, "gymassistant/analysis/events").setStreamHandler(emitter)
            engine.platformViewsController.registry
                .registerViewFactory(CameraPreviewView.VIEW_TYPE, CameraPreviewView.Factory(controller))
            return controller
        }
    }
}

/** Answers a command that returns nothing: success, or the channel error [errorCode]. */
private fun MethodChannel.Result.complete(errorCode: String?, message: String?) {
    if (errorCode == null) success(null) else error(errorCode, message, null)
}
