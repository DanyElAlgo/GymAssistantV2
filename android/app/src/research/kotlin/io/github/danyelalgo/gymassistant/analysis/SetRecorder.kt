package io.github.danyelalgo.gymassistant.analysis

import android.app.Activity
import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.util.Log
import io.flutter.plugin.common.BinaryMessenger
import io.github.danyelalgo.gymassistant.BuildConfig
import io.github.danyelalgo.gymassistant.research.RecordingStore
import io.github.danyelalgo.gymassistant.research.SetRecording
import java.io.File
import java.time.LocalDateTime
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Research build only (ADR-0013): records every set as a landmark recording (HU-33), with a
 * synchronisation beep at its start, unless the research settings turn recording off. The beep is
 * also the set's start tone in this build, so it sounds at every set start, recorded or not, and
 * the Flutter side plays no start tone of its own (HU-34). The
 * research settings screen reaches the settings and the recordings through [ResearchChannel].
 * The Play build has a version of this class that does nothing.
 *
 * Recordings go to the app's private storage and never hold images (ADR-0005). They are written
 * on their own thread, so recording never slows the analysis. Call [startSet], [stopSet] and
 * [dispose] on the main thread, and [record] from the analysis thread.
 */
class SetRecorder(activity: Activity, messenger: BinaryMessenger) {
    private val settings = ResearchSettings(activity.getSharedPreferences(ResearchSettings.FILE, Context.MODE_PRIVATE))
    private val writeExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private val store = RecordingStore(File(activity.filesDir, RECORDINGS_DIRECTORY), writeExecutor) { cause ->
        Log.e(TAG, "Could not write a landmark recording", cause)
    }
    private val channel = ResearchChannel(activity, messenger, settings, store, writeExecutor)
    private var tone: ToneGenerator? = null

    // Replaced on the main thread, used on the analysis thread.
    @Volatile private var recording: SetRecording? = null

    /** Plays the beep, and starts recording the set unless recording is off. */
    fun startSet(start: SetStart) {
        stopSet()
        val beepAtMs = beep(start.clockMs)
        if (!settings.recordingEnabled) return
        val size = start.analysisSize
        if (size == null) {
            Log.w(TAG, "No frame analysed yet: this set is not recorded")
            return
        }
        val header = RecordingHeader(
            source = RecordingSource.APP,
            cameraPosition = start.config.exercise.recommendedCameraPosition,
            participantCode = settings.participantCode,
            exercise = start.config.exercise,
            measuredSide = start.measuredSide,
            rulesVersion = start.config.version,
            modelVariant = start.modelVariant,
            appVersion = BuildConfig.APP_VERSION,
            imageWidth = size.width,
            imageHeight = size.height,
            fps = start.fps,
            beepTimestampMs = beepAtMs,
            silentMode = start.silentMode,
            kind = RecordingKind.SET,
            cameraLens = CameraLens.FRONT,
        )
        recording = store.start(header, startedAt = LocalDateTime.now())
    }

    /**
     * Adds one analysed frame of the running set, if it is being recorded: [pose] as MediaPipe
     * gave it, with its world landmarks, and from [result] the framing, primary angle, phase and
     * the errors this frame confirmed.
     */
    fun record(capturedAtMs: Long, pose: Pose?, result: FrameAnalysis) {
        recording?.record(
            RecordedFrame(capturedAtMs, pose?.landmarks, framingValid = null, primaryAngle = null, worldLandmarks = pose?.worldLandmarks)
                .withAnalysis(result),
            measuredSide = result.measuredSide,
        )
    }

    /** Ends the set's recording, which then appears in the research settings. */
    fun stopSet() {
        recording?.finish()
        recording = null
    }

    /** Ends any recording, lets it finish writing, and frees the beep and the channel. */
    fun dispose() {
        stopSet()
        channel.dispose()
        tone?.release()
        tone = null
        writeExecutor.shutdown()
    }

    /**
     * Plays the synchronisation beep and returns when it started, on the frames' clock, or null
     * if the phone could not play it. The tone starts a few milliseconds after the call.
     */
    private fun beep(clockMs: () -> Long): Long? {
        val tone = tone ?: runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, ToneGenerator.MAX_VOLUME) }
            .onFailure { Log.e(TAG, "Could not create the beep", it) }
            .getOrNull()
            ?.also { tone = it }
            ?: return null
        val atMs = clockMs()
        return if (tone.startTone(ToneGenerator.TONE_PROP_BEEP, BEEP_MS)) atMs else null
    }

    companion object {
        /** The recordings' folder in the app's private storage; shared through res/xml/recording_paths.xml. */
        const val RECORDINGS_DIRECTORY = "recordings"
        private const val TAG = "SetRecorder"
        private const val BEEP_MS = 200
    }
}

/** The camera position P07 recommends for this exercise, which the recording's header names. */
private val Exercise.recommendedCameraPosition: CameraPosition
    get() = when (this) {
        Exercise.LEG_PRESS_45 -> CameraPosition.OBLIQUE
        Exercise.LAT_PULLDOWN, Exercise.LEG_EXTENSION -> CameraPosition.SIDE
    }
