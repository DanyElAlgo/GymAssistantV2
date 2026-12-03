package io.github.danyelalgo.gymassistant.analysis

import android.util.Size

/**
 * What a set's landmark recording needs when the set starts: the analysis it runs with and the
 * camera's state. Only the research build records (ADR-0013); the Play build ignores it.
 *
 * [measuredSide] is the side fixed for the set, if framing chose one already; [analysisSize]
 * the analysed frames' upright size, null before the first frame; [clockMs] the clock the
 * frames are stamped with.
 */
data class SetStart(
    val config: ExerciseConfig,
    val measuredSide: Side?,
    val modelVariant: ModelVariant,
    val analysisSize: Size?,
    val fps: Double,
    val clockMs: () -> Long,
)
