package io.github.danyelalgo.gymassistant.analysis

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.media.MediaMetadataRetriever
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker
import io.github.danyelalgo.gymassistant.analysis.devicecheck.PoseComparison
import io.github.danyelalgo.gymassistant.analysis.devicecheck.VideoFramePlan
import io.github.danyelalgo.gymassistant.analysis.devicecheck.VideoTrack
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * SCRUM-59: the phone and the desktop video tool find the same landmarks in the same video, so
 * F2 can rely on the desktop recordings (ADR-0014). A test only, never a feature of the app.
 *
 * MediaPipe runs in video mode over every frame of the author's `side_correct` video, with the
 * app's model file and delegate, and the analysis core's primary angle (the elbow) is compared
 * frame by frame with the desktop tool's recording of the same video, made with the same model.
 * The gate is [PoseComparison.ANGLE_P95_GATE_DEG] on the 95th percentile.
 *
 * Instrumentation arguments: `model` (`FULL` or `LITE`; the app's [ModelVariant.FIXED] by
 * default). The video never enters the repository: it is pushed into the app's own storage
 * first, and the test is skipped without it. See tools/video_recordings/README.md.
 */
@RunWith(AndroidJUnit4::class)
class PhoneVsDesktopRecordingTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    /** The test APK, which holds the desktop references. */
    private val testContext: Context = instrumentation.context

    /**
     * The app under test, which holds the model files and the rules files. The test runs in its
     * process, so the pushed video goes in its storage: the test APK's own can't be created.
     */
    private val appContext: Context = instrumentation.targetContext

    @Test
    fun `the elbow angle on the phone matches the desktop recording of the same video`() {
        val variant = InstrumentationRegistry.getArguments().getString("model")
            ?.let { name -> ModelVariant.entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: error("Unknown model $name") }
            ?: ModelVariant.FIXED
        val video = File(requireNotNull(appContext.getExternalFilesDir(null)) { "No external storage" }, VIDEO)
        assumeTrue(
            "No $VIDEO on the phone. Copy it first, from the repository root: adb push ../video_examples/$VIDEO ${video.absolutePath}",
            video.isFile,
        )

        val desktop = reference(variant)
        check(desktop.header.modelVariant == variant) { "The reference for $variant was made with ${desktop.header.modelVariant}" }
        val rulesVersion = requireNotNull(desktop.header.rulesVersion) { "The reference for $variant was not analysed" }
        val config = shippedRules(rulesVersion).forExercise(desktop.header.setExercise())
        val (phone, delegate) = phoneRecording(video, desktop, variant)

        val report = PoseComparison.compare(desktop, phone, config)
        val summary = "$VIDEO, $variant on the $delegate, rules $rulesVersion\n${report.describe()}"
        summary.lines().forEach { Log.i(TAG, it) }
        assertTrue(summary, report.passes)
    }

    /**
     * The desktop tool's recording of the video with [variant], from the test APK's assets. They
     * are committed gzipped; the build unpacks them, and drops the `.gz`.
     */
    private fun reference(variant: ModelVariant): LandmarkRecording =
        testContext.assets.open("recordings/${VIDEO.removeSuffix(".mp4")}_${variant.name.lowercase()}.csv")
            .reader(Charsets.UTF_8)
            .use(LandmarkRecordingFormat::read)

    /** The rules file of [version] the app ships, from its Flutter assets (ADR-0006). */
    private fun shippedRules(version: String): Rules {
        val json = appContext.assets.open("flutter_assets/assets/rules/rules_v$version.json").bufferedReader().use { it.readText() }
        return RulesLoader.parse(json, expectedVersion = version)
    }

    /**
     * The phone's landmarks of [video]: every frame, upright and scaled to the desktop
     * recording's size, through MediaPipe in video mode with [variant], stamped with the
     * desktop frame's timestamp. Returns them with the delegate that ran.
     */
    private fun phoneRecording(video: File, desktop: LandmarkRecording, variant: ModelVariant): Pair<LandmarkRecording, Delegate> {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(video.absolutePath)
            val track = VideoTrack(
                storedWidth = retriever.metadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH),
                storedHeight = retriever.metadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT),
                rotationDegrees = retriever.metadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION),
                frameCount = retriever.metadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT),
            )
            val plan = VideoFramePlan.against(desktop, track)
            val (landmarker, delegate) = openLandmarker(variant)
            val frames = landmarker.use {
                (0 until track.frameCount step BATCH).flatMap { start ->
                    val count = minOf(BATCH, track.frameCount - start)
                    retriever.getFramesAtIndex(start, count).mapIndexed { offset, decoded ->
                        val timestampMs = plan.timestampsMs[start + offset]
                        val input = prepare(decoded, plan)
                        val landmarks = landmarker.detectForVideo(BitmapImageBuilder(input).build(), timestampMs).bodyLandmarks()
                        input.recycle()
                        RecordedFrame(timestampMs, landmarks, framingValid = null, primaryAngle = null)
                    }
                }
            }
            val header = desktop.header.copy(
                source = RecordingSource.APP,
                measuredSide = null,
                rulesVersion = null,
                modelVariant = variant,
                imageWidth = plan.analysisWidth,
                imageHeight = plan.analysisHeight,
            )
            return LandmarkRecording(header, frames) to delegate
        } finally {
            retriever.release()
        }
    }

    /** [decoded] upright and scaled to the analysed size; [decoded] is recycled. */
    private fun prepare(decoded: Bitmap, plan: VideoFramePlan): Bitmap {
        val rotation = plan.rotationFor(decoded.width, decoded.height)
        val upright = if (rotation == 0) {
            decoded
        } else {
            Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, Matrix().apply { postRotate(rotation.toFloat()) }, true)
                .also { decoded.recycle() }
        }
        val scaled = Bitmap.createScaledBitmap(upright, plan.analysisWidth, plan.analysisHeight, true)
        if (scaled !== upright) upright.recycle()
        return scaled
    }

    /** MediaPipe in video mode with [variant], on the GPU as in the app, or on the CPU if this phone has none. */
    private fun openLandmarker(variant: ModelVariant): Pair<PoseLandmarker, Delegate> = try {
        createLandmarker(variant, Delegate.GPU) to Delegate.GPU
    } catch (exception: RuntimeException) {
        Log.w(TAG, "GPU delegate unavailable, using the CPU", exception)
        createLandmarker(variant, Delegate.CPU) to Delegate.CPU
    }

    private fun createLandmarker(variant: ModelVariant, delegate: Delegate): PoseLandmarker =
        PoseLandmarker.createFromOptions(
            appContext,
            PoseLandmarker.PoseLandmarkerOptions.builder()
                .setBaseOptions(BaseOptions.builder().setModelAssetPath(variant.assetName).setDelegate(delegate).build())
                .setRunningMode(RunningMode.VIDEO)
                .setNumPoses(1)
                .build(),
        )

    private fun MediaMetadataRetriever.metadata(key: Int): Int =
        requireNotNull(extractMetadata(key)?.toIntOrNull()) { "$VIDEO does not declare metadata $key" }

    private companion object {
        const val TAG = "PhoneVsDesktop"
        const val VIDEO = "side_correct.mp4"

        /** Frames decoded at once: a few full-size frames in memory, with one seek per batch. */
        const val BATCH = 8
    }
}
