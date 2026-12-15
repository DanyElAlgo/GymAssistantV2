package io.github.danyelalgo.gymassistant.analysis

import android.app.Activity
import android.content.ClipData
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.core.content.FileProvider
import io.flutter.plugin.common.BinaryMessenger
import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel
import io.github.danyelalgo.gymassistant.research.ParticipantCode
import io.github.danyelalgo.gymassistant.research.RecordingStore
import java.util.concurrent.Executor

/**
 * Research build only (ADR-0013): whether sets are recorded, and the participant code their
 * recordings carry, kept in the research build's own preferences.
 */
class ResearchSettings(private val preferences: SharedPreferences) {
    val recordingEnabled: Boolean
        get() = preferences.getBoolean(KEY_RECORDING_ENABLED, true)

    val participantCode: String
        get() = preferences.getString(KEY_PARTICIPANT_CODE, null)?.takeIf(ParticipantCode::isValid) ?: ParticipantCode.DEFAULT

    /** Saves both settings; [participantCode] must be valid. */
    fun save(recordingEnabled: Boolean, participantCode: String) {
        require(ParticipantCode.isValid(participantCode)) { "Invalid participant code $participantCode" }
        preferences.edit().putBoolean(KEY_RECORDING_ENABLED, recordingEnabled).putString(KEY_PARTICIPANT_CODE, participantCode).apply()
    }

    companion object {
        const val FILE = "research"
        private const val KEY_RECORDING_ENABLED = "recording_enabled"
        private const val KEY_PARTICIPANT_CODE = "participant_code"
    }
}

/**
 * Research build only (ADR-0013): MethodChannel `gymassistant/research`, which the research
 * settings screen uses to read and save the [settings], and to list, share and delete the
 * recordings in [store]. Files are listed and deleted on [writeExecutor], after any write still
 * pending.
 */
class ResearchChannel(
    private val activity: Activity,
    messenger: BinaryMessenger,
    private val settings: ResearchSettings,
    private val store: RecordingStore,
    private val writeExecutor: Executor,
) : MethodChannel.MethodCallHandler {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val channel = MethodChannel(messenger, CHANNEL).also { it.setMethodCallHandler(this) }

    fun dispose() {
        channel.setMethodCallHandler(null)
    }

    override fun onMethodCall(call: MethodCall, result: MethodChannel.Result) {
        when (call.method) {
            "settings" -> result.success(
                mapOf("recording_enabled" to settings.recordingEnabled, "participant_code" to settings.participantCode),
            )
            "setSettings" -> {
                val enabled = call.argument<Boolean>("recording_enabled")
                val code = call.argument<String>("participant_code")
                if (enabled == null || code == null || !ParticipantCode.isValid(code)) {
                    return result.error(INVALID_SETTINGS, "Invalid research settings: $enabled, $code", null)
                }
                settings.save(enabled, code)
                result.success(null)
            }
            "recordings" -> onWriteExecutor(result) {
                store.recordings().map { mapOf("name" to it.name, "size_bytes" to it.sizeBytes) }
            }
            "deleteRecordings" -> {
                val names = call.argument<List<String>>("names").orEmpty()
                onWriteExecutor(result) { store.delete(names) }
            }
            "shareRecordings" -> {
                val names = call.argument<List<String>>("names").orEmpty()
                onWriteExecutor(result, then = ::share) { store.recordings().map { it.name }.filter { it in names } }
            }
            else -> result.notImplemented()
        }
    }

    /** Opens the Android share sheet with the recordings [names]; on the main thread. */
    private fun share(names: List<String>) {
        if (names.isEmpty()) return
        val uris = names.map { name ->
            FileProvider.getUriForFile(activity, "${activity.packageName}$PROVIDER_SUFFIX", store.file(name))
        }
        val send = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "application/gzip"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList<Uri>(uris))
            // Grants the chosen app read access to these files only.
            clipData = ClipData.newRawUri(null, uris.first()).apply { uris.drop(1).forEach { addItem(ClipData.Item(it)) } }
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        activity.startActivity(Intent.createChooser(send, null))
    }

    /**
     * Runs [work] on [writeExecutor], then [then] with its value on the main thread, and answers
     * [result] with what [then] returns (null for Unit), or with `STORAGE_ERROR`.
     */
    private fun <T> onWriteExecutor(result: MethodChannel.Result, then: (T) -> Any? = { it }, work: () -> T) {
        writeExecutor.execute {
            val outcome = runCatching(work)
            mainHandler.post {
                outcome.mapCatching(then).fold(
                    onSuccess = { value -> result.success(if (value is Unit) null else value) },
                    onFailure = { result.error(STORAGE_ERROR, it.message, null) },
                )
            }
        }
    }

    private companion object {
        const val CHANNEL = "gymassistant/research"
        /** As declared in the research AndroidManifest.xml. */
        const val PROVIDER_SUFFIX = ".recordings"
        const val INVALID_SETTINGS = "INVALID_SETTINGS"
        const val STORAGE_ERROR = "STORAGE_ERROR"
    }
}
