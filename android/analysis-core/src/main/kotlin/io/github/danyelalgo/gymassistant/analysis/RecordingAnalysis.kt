package io.github.danyelalgo.gymassistant.analysis

/**
 * This recording's landmarks replayed through the analysis core with [config], as one set from
 * its first frame to its last: framing, the primary angle, the measured side (the first one
 * chosen, kept for the whole set) and the rules version are those the core finds. Timestamps
 * and landmarks stay as they are.
 *
 * The desktop video tool uses it to complete the recordings it extracts (ADR-0014), so they
 * hold what the app would have found.
 */
fun LandmarkRecording.analyzedWith(config: ExerciseConfig): LandmarkRecording {
    require(config.exercise == header.exercise) { "The recording is of ${header.exercise}, not ${config.exercise}" }
    val analyzer = PoseAnalyzer(config).apply { startSet() }
    val results = frames.map { frame -> analyzer.analyze(frame.pose(header), frame.timestampMs) }
    return LandmarkRecording(
        header = header.copy(measuredSide = results.firstNotNullOfOrNull { it.measuredSide }, rulesVersion = config.version),
        frames = frames.zip(results) { frame, result ->
            frame.copy(framingValid = result.framingValid, primaryAngle = result.primaryAngle)
        },
    )
}
