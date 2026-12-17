package io.github.danyelalgo.gymassistant.analysis

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.util.Size
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import io.flutter.FlutterInjector
import java.io.IOException
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Coordinates the camera, the pose model and the measurements, and emits the channel events
 * (Diseño §4.1). Commands arrive on the main thread.
 *
 * Threads: CameraX hands frames to [analysisExecutor], which also owns the [PoseEstimator];
 * MediaPipe returns poses on its own thread, which also runs the [PoseAnalyzer]; the overlay
 * and the events go out on the main thread. No frame outlives its analysis (ADR-0005). In the
 * research build, [recorder] keeps each set's landmarks and writes them on its own thread.
 */
class AnalysisController(
    private val activity: Activity,
    private val emitter: EventEmitter,
    private val recorder: SetRecorder,
) : DefaultLifecycleObserver {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val analysisExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private val estimator = PoseEstimator(activity, ::onPose)
    // Chosen once, as the controller is created, so a set never changes model (SCRUM-58).
    private val modelChoice = PoseModelChoice(::readModelVariantOverride) { value ->
        Log.w(TAG, "Ignoring the invalid pose model override \"$value\"; using ${ModelVariant.FIXED}")
    }

    private var view: CameraPreviewView? = null
    @Volatile private var capture: CameraCapture? = null

    // Main thread only. Each start and release begins a new generation, so callbacks from a
    // start that was since released do nothing.
    private var cameraGeneration = 0
    private var measuring = false

    private val measurementLock = Any()
    private var monitor: PerformanceMonitor? = null

    // The last rules file read, on the main thread; thresholds come only from it (ADR-0006).
    private var rules: Rules? = null

    // Replaced on the main thread, used on MediaPipe's thread.
    @Volatile private var session: AnalysisSession? = null

    // The session whose set is running, between startSet and stopSet; set on the main thread.
    @Volatile private var activeSet: AnalysisSession? = null

    // The last ROM rules file read, on the main thread (ADR-0006, amended).
    private var romRules: RomRules? = null

    // ROM mode (ADR-0016), between startRomMode and stopRomMode; replaced on the main thread,
    // used on MediaPipe's thread. It excludes the training session.
    @Volatile private var romSession: RomSession? = null

    @Volatile private var analysisSize: Size? = null
    @Volatile private var lastFps: Double? = null

    init {
        (activity as LifecycleOwner).lifecycle.addObserver(this)
    }

    fun attach(view: CameraPreviewView) {
        this.view = view
    }

    /**
     * The camera view went away. Leaving P08 or P09 releases the camera, except while a set is
     * running: P08 starts the set before handing over to P09, whose own view may attach before
     * or after P08's leaves, and P09 releases the camera when it closes.
     */
    fun detach(view: CameraPreviewView) {
        if (this.view !== view) return
        if (activeSet == null) releaseCamera()
        this.view = null
    }

    /**
     * Starts capture from [lens] into the attached camera view; fails with a channel error code.
     * When the camera is already running on that lens, as when P09 takes over from P08, the
     * preview moves into the attached view, and the framing and its measured side carry on;
     * CameraX reconfigures its streams, so a few frames may be skipped. Running on the other lens,
     * the camera switches to [lens].
     */
    fun startCamera(lens: CameraLens, onDone: (errorCode: String?, message: String?) -> Unit) {
        if (ContextCompat.checkSelfPermission(activity, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            return onDone(CAMERA_PERMISSION, "Camera permission not granted")
        }
        val view = view ?: return onDone(CAMERA_IN_USE, "No camera view is attached")
        capture?.takeIf { it.isRunning }?.let { running ->
            if (running.lens == lens) {
                running.showIn(view.previewView)
            } else {
                running.start(activity as LifecycleOwner, view.previewView, lens, ::onFrame)
            }
            return onDone(null, null)
        }
        val generation = ++cameraGeneration
        val providerFuture = ProcessCameraProvider.getInstance(activity)
        providerFuture.addListener({
            // The user left P08, or the app closed, while CameraX was getting ready.
            if (generation != cameraGeneration || this.view !== view) return@addListener onDone(null, null)
            try {
                val capture = capture ?: CameraCapture(providerFuture.get(), analysisExecutor).also { capture = it }
                capture.start(activity as LifecycleOwner, view.previewView, lens, ::onFrame)
                openModel(modelChoice.variant) {
                    // Measure from the moment the model can analyse, so its loading time is not counted.
                    if (generation == cameraGeneration) startMeasuring()
                }
                onDone(null, null)
            } catch (exception: Exception) {
                Log.e(TAG, "Could not start the camera", exception)
                onDone(CAMERA_IN_USE, exception.message)
            }
        }, ContextCompat.getMainExecutor(activity))
    }

    /**
     * Diseño §11.4 `checkFraming`: from now on, analyses each pose for [exerciseCode] with the
     * thresholds of [rulesVersion], and emits `framing` whenever the result changes. Fails with
     * `UNKNOWN_EXERCISE`, or `INVALID_CONFIG` when that rules file is missing or invalid; it is
     * refused, never replaced by other values (ADR-0006).
     */
    fun checkFraming(exerciseCode: String, rulesVersion: String, onDone: (errorCode: String?, message: String?) -> Unit) {
        val config = configFor(exerciseCode, rulesVersion, onDone) ?: return
        activeSet = null
        recorder.stopSet()
        romSession = null
        session = AnalysisSession(config)
        onDone(null, null)
    }

    /**
     * SCRUM-87 `startRomMode`: from now on, analyses each pose for the ROM movement [movementCode]
     * on [sideCode], the side the professional chose (ADR-0016), with the ROM rules of
     * [romRulesVersion], and emits `framing` whenever the result changes. It ends the training
     * analysis, if any. Fails with `UNKNOWN_MOVEMENT` for a movement, or a side, the core does not
     * know, or `INVALID_CONFIG` when that ROM rules file is missing or invalid; it is refused, never
     * replaced by other values (ADR-0006, amended).
     */
    fun startRomMode(movementCode: String, sideCode: String, romRulesVersion: String, onDone: (errorCode: String?, message: String?) -> Unit) {
        val movement = RomMovement.fromCode(movementCode) ?: return onDone(UNKNOWN_MOVEMENT, "Unknown ROM movement $movementCode")
        val side = Side.fromCode(sideCode) ?: return onDone(UNKNOWN_MOVEMENT, "Unknown side $sideCode")
        val rules = try {
            romRules?.takeIf { it.version == romRulesVersion } ?: loadRomRules(romRulesVersion).also { romRules = it }
        } catch (exception: InvalidRulesException) {
            Log.e(TAG, "Invalid ROM rules file for version $romRulesVersion", exception)
            return onDone(INVALID_CONFIG, exception.message)
        } catch (exception: IOException) {
            Log.e(TAG, "Could not read the ROM rules file for version $romRulesVersion", exception)
            return onDone(INVALID_CONFIG, exception.message)
        }
        activeSet = null
        recorder.stopSet()
        session = null
        romSession = RomSession(rules.forMovement(movement), side)
        onDone(null, null)
    }

    /** SCRUM-87 `stopRomMode`: ends ROM mode, if on, and clears the skeleton; the camera keeps running. */
    fun stopRomMode() {
        romSession = null
        view?.skeleton?.show(null, null, null, null)
    }

    /**
     * Diseño §11.4 `startSet`: fixes the measured side until [stopSet] (ADR-0012), starts counting
     * repetitions and applying the exercise's posture rules, which emits `phase`, `error` and
     * `repetition` (DE-01), and keeps the camera running while P09 takes over from P08 (see
     * [detach]). The set goes on with the framing check P08 started when it is for the same
     * exercise and rules, so the side chosen there is the one measured; otherwise it starts its
     * own. Fails like [checkFraming]. Errors are detected and emitted the same in silent mode:
     * Dart decides what to show (ADR-0007), and [silentMode] only reaches the header of the
     * set's landmark recording, where null, if Dart did not send it, is written as unknown.
     *
     * In the research build, the set's landmark recording starts here, with its beep (ADR-0013).
     */
    fun startSet(exerciseCode: String, rulesVersion: String, silentMode: Boolean?, onDone: (errorCode: String?, message: String?) -> Unit) {
        val config = configFor(exerciseCode, rulesVersion, onDone) ?: return
        romSession = null
        val session = this.session?.takeIf { it.config == config } ?: AnalysisSession(config).also { this.session = it }
        synchronized(session) { session.analyzer.startSet() }
        capture?.let { capture ->
            recorder.startSet(
                SetStart(
                    config = config,
                    measuredSide = session.lastResult?.measuredSide,
                    modelVariant = estimator.variant ?: modelChoice.variant,
                    analysisSize = analysisSize,
                    fps = CameraCapture.FRAME_RATE.toDouble(),
                    clockMs = capture.clockMs,
                    silentMode = silentMode,
                ),
            )
        }
        activeSet = session
        onDone(null, null)
    }

    /**
     * Diseño §11.4 `stopSet`: ends the set, discarding the repetition in progress, and returns
     * its repetition counts as a cross-check of the `repetition` events. Fails with
     * `NO_ACTIVE_SET`.
     */
    fun stopSet(onDone: (summary: Map<String, Int>?, errorCode: String?, message: String?) -> Unit) {
        val session = activeSet ?: return onDone(null, NO_ACTIVE_SET, "No set is running")
        val totals = synchronized(session) { session.analyzer.stopSet() }
        activeSet = null
        recorder.stopSet()
        onDone(mapOf("total_repetitions" to totals.totalRepetitions, "correct_repetitions" to totals.correctRepetitions), null, null)
    }

    fun releaseCamera() {
        cameraGeneration++
        activeSet = null
        recorder.stopSet()
        session = null
        romSession = null
        stopMeasuring()
        measuring = false
        capture?.stop()
        analysisExecutor.execute { estimator.close() }
        view?.skeleton?.show(null, null, null, null)
        analysisSize = null
    }

    /** Diseño §11.4 `capabilities`: model variant in use, analysis resolution and measured fps. */
    fun capabilities(): Map<String, Any?> = mapOf(
        "model_variant" to estimator.variant?.name,
        "analysis_width" to analysisSize?.width,
        "analysis_height" to analysisSize?.height,
        "fps" to lastFps,
    )

    fun dispose() {
        releaseCamera()
        recorder.dispose()
        (activity as LifecycleOwner).lifecycle.removeObserver(this)
        analysisExecutor.shutdown()
    }

    // CameraX stops delivering frames while the activity is stopped; seconds without the camera
    // would read as 0 fps.
    override fun onStop(owner: LifecycleOwner) {
        stopMeasuring()
    }

    override fun onStart(owner: LifecycleOwner) {
        if (measuring) startMeasuring()
    }

    // On analysisExecutor.
    private fun onFrame(frame: Bitmap, capturedAtMs: Long) {
        analysisSize = Size(frame.width, frame.height)
        estimator.process(frame, capturedAtMs)
    }

    // On MediaPipe's thread.
    private fun onPose(capturedAtMs: Long, pose: Pose?) {
        val clock = capture?.clockMs ?: return
        synchronized(measurementLock) { monitor?.recordFrame(capturedAtMs, analyzedAtMs = clock()) }
        val size = analysisSize
        romSession?.let { return onRomPose(it, capturedAtMs, pose, size) }
        val session = this.session
        val result = session?.let { synchronized(it) { it.analyzer.analyze(pose, capturedAtMs) } }
        // The primary angle never crosses the channel (ADR-0004): during a set, the camera view
        // draws it beside its joint, in the research build only.
        val inSet = session != null && session === activeSet
        val angle = if (inSet) result?.let { primaryAngleOf(session, it) } else null
        if (inSet && result != null) recorder.record(capturedAtMs, pose, result)
        val mirrored = capture?.lens != CameraLens.REAR
        mainHandler.post { view?.skeleton?.show(pose, size, capture?.previewSize, angle, mirrored) }

        if (session == null || result == null) return
        // The angle changes every frame; framing is reported only when it changes.
        val framingResult = result.copy(primaryAngle = null, phase = null, phasesEntered = emptyList(), confirmedErrors = emptyList(), repetition = null)
        if (framingResult != session.lastResult) {
            session.lastResult = framingResult
            // A session replaced or released meanwhile no longer speaks for P08 or P09.
            mainHandler.post { if (this.session === session) emitter.emitFraming(framingResult) }
        }
        if (inSet) emitRepetitionEvents(session, result, capturedAtMs, clock)
    }

    // On MediaPipe's thread, in ROM mode: the skeleton of the measured side, then `framing` if it changed.
    private fun onRomPose(rom: RomSession, capturedAtMs: Long, pose: Pose?, size: Size?) {
        val result = synchronized(rom) { rom.analyzer.analyze(pose, capturedAtMs) }
        val mirrored = capture?.lens != CameraLens.REAR
        mainHandler.post {
            // A mode stopped meanwhile leaves the skeleton cleared.
            if (romSession === rom) view?.skeleton?.show(pose, size, capture?.previewSize, null, mirrored, rom.shownLandmarks)
        }
        if (result != rom.lastResult) {
            rom.lastResult = result
            mainHandler.post { if (romSession === rom) emitter.emitRomFraming(result, rom.analyzer.side) }
        }
    }

    // On MediaPipe's thread: `phase` for each phase the frame entered, `error` for each error it
    // confirmed, then `repetition` if it closed one, whose errors may include those just sent.
    private fun emitRepetitionEvents(session: AnalysisSession, result: FrameAnalysis, capturedAtMs: Long, clock: () -> Long) {
        val phases = result.phasesEntered
        val errors = result.confirmedErrors
        val repetition = result.repetition
        if (phases.isEmpty() && errors.isEmpty() && repetition == null) return
        // The capture time on the wall clock of the events' `t`, for the alert latency (RNF-01).
        val capturedAtWallMs = System.currentTimeMillis() - (clock() - capturedAtMs)
        // A set stopped meanwhile no longer speaks for P09.
        mainHandler.post {
            if (activeSet !== session) return@post
            phases.forEach(emitter::emitPhase)
            errors.forEach { emitter.emitError(it, capturedAtWallMs) }
            repetition?.let(emitter::emitRepetition)
        }
    }

    private fun primaryAngleOf(session: AnalysisSession, result: FrameAnalysis): PrimaryAngleReading? {
        val degrees = result.primaryAngle ?: return null
        val side = result.measuredSide ?: return null
        return PrimaryAngleReading(degrees, session.config.exercise.primaryAngle.vertex.landmarkIndex(side))
    }

    /**
     * The configuration of [exerciseCode] in the rules file of [rulesVersion], or null after
     * failing [onDone] with `UNKNOWN_EXERCISE` or `INVALID_CONFIG`. A missing or invalid file is
     * refused, never replaced by other values (ADR-0006).
     */
    private fun configFor(exerciseCode: String, rulesVersion: String, onDone: (errorCode: String?, message: String?) -> Unit): ExerciseConfig? {
        val exercise = Exercise.fromCode(exerciseCode)
        if (exercise == null) {
            onDone(UNKNOWN_EXERCISE, "Unknown exercise $exerciseCode")
            return null
        }
        val rules = try {
            rules?.takeIf { it.version == rulesVersion } ?: loadRules(rulesVersion).also { rules = it }
        } catch (exception: InvalidRulesException) {
            Log.e(TAG, "Invalid rules file for version $rulesVersion", exception)
            onDone(INVALID_CONFIG, exception.message)
            return null
        } catch (exception: IOException) {
            Log.e(TAG, "Could not read the rules file for version $rulesVersion", exception)
            onDone(INVALID_CONFIG, exception.message)
            return null
        }
        return rules.forExercise(exercise)
    }

    /** The shipped ROM rules file of [version], from the Flutter assets. */
    private fun loadRomRules(version: String): RomRules {
        val assetKey = FlutterInjector.instance().flutterLoader().getLookupKeyForAsset("assets/rules/rom_v$version.json")
        val json = activity.assets.open(assetKey).bufferedReader().use { it.readText() }
        return RomRulesLoader.parse(json, expectedVersion = version)
    }

    /** The shipped rules file of [version], from the Flutter assets. */
    private fun loadRules(version: String): Rules {
        val assetKey = FlutterInjector.instance().flutterLoader().getLookupKeyForAsset("assets/rules/rules_v$version.json")
        val json = activity.assets.open(assetKey).bufferedReader().use { it.readText() }
        return RulesLoader.parse(json, expectedVersion = version)
    }

    /** Loads [variant] on the analysis thread, then runs [onReady] on the main thread. */
    private fun openModel(variant: ModelVariant, onReady: () -> Unit) {
        analysisExecutor.execute {
            try {
                estimator.open(variant)
                mainHandler.post(onReady)
            } catch (exception: Exception) {
                Log.e(TAG, "Could not load the $variant pose model", exception)
            }
        }
    }

    private fun startMeasuring() {
        val capture = capture ?: return
        measuring = true
        synchronized(measurementLock) { monitor = PerformanceMonitor(startMs = capture.clockMs()) }
        mainHandler.removeCallbacks(performanceTick)
        mainHandler.postDelayed(performanceTick, SAMPLE_PERIOD_MS)
    }

    private fun stopMeasuring() {
        mainHandler.removeCallbacks(performanceTick)
        synchronized(measurementLock) { monitor = null }
    }

    private val performanceTick = object : Runnable {
        override fun run() {
            val clock = capture?.clockMs ?: return
            val sample = synchronized(measurementLock) { monitor?.sample(clock()) } ?: return
            lastFps = sample.fps
            // The performance log of HU-08: numbers only, never images. The analysis size shows
            // at once if the camera gives another size than asked (SCRUM-55); setLatencies reads it.
            val size = analysisSize?.let { "${it.width}x${it.height}" } ?: "none"
            Log.i(TAG, "performance fps=%.1f latency_ms=%s variant=%s size=%s".format(Locale.ROOT, sample.fps, sample.latencyMs, estimator.variant, size))
            emitter.emitPerformance(sample)
            mainHandler.postDelayed(this, SAMPLE_PERIOD_MS)
        }
    }

    /**
     * The analysis of one exercise, from the framing check through its sets. The analyzer is
     * locked on the session, since sets start and stop on the main thread; only MediaPipe's
     * thread writes [lastResult], which [startSet] reads for the measured side.
     */
    private class AnalysisSession(val config: ExerciseConfig) {
        val analyzer = PoseAnalyzer(config)
        @Volatile var lastResult: FrameAnalysis? = null
    }

    /**
     * ROM mode for one movement on one side. Only MediaPipe's thread analyses and writes
     * [lastResult]; [shownLandmarks] are the measured side's body points, the skeleton drawn.
     */
    private class RomSession(config: RomMovementConfig, side: Side) {
        val analyzer = RomAnalyzer(config, side)
        val shownLandmarks = config.requiredPoints.map { it.landmarkIndex(side) }.toSet()
        @Volatile var lastResult: RomFrameAnalysis? = null
    }

    companion object {
        const val CAMERA_PERMISSION = "CAMERA_PERMISSION"
        const val CAMERA_IN_USE = "CAMERA_IN_USE"
        const val UNKNOWN_EXERCISE = "UNKNOWN_EXERCISE"
        const val INVALID_CONFIG = "INVALID_CONFIG"
        const val NO_ACTIVE_SET = "NO_ACTIVE_SET"
        const val UNKNOWN_MOVEMENT = "UNKNOWN_MOVEMENT"
        private const val TAG = "AnalysisController"
        private const val SAMPLE_PERIOD_MS = 1_000L
    }
}
