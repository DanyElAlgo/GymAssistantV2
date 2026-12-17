package io.github.danyelalgo.gymassistant.analysis

/** A ROM movement the ROM analyser measures (GLOSSARY, ADR-0016): for now only the elbow's. */
enum class RomMovement {
    ELBOW_FLEXION,
    ELBOW_EXTENSION;

    val code: String get() = name

    companion object {
        fun fromCode(code: String): RomMovement? = entries.firstOrNull { it.code == code }
    }
}

/** How a ROM trial ended (GLOSSARY): with a plateau, or without one and why. */
enum class TrialResult(val code: String) {
    /** A plateau was held long enough: the trial has an angle. */
    RECORDED("recorded"),

    /** No plateau before the trial's timeout. */
    TIMEOUT("timeout"),

    /** Framing stayed lost for too long. */
    FRAMING_LOST("framing_lost"),

    /** The professional cancelled the trial. */
    CANCELLED("cancelled");

    companion object {
        fun fromCode(code: String): TrialResult? = entries.firstOrNull { it.code == code }
    }
}

/**
 * A ROM trial's state after a frame (DE-06), as a landmark recording holds it. A trial is recorded
 * from the tap that starts it, so the state before it, waiting, never appears.
 */
enum class TrialState {
    TRACKING,
    CANDIDATE,
    RECORDED,
    FAILED;

    val code: String get() = name

    companion object {
        fun fromCode(code: String): TrialState? = entries.firstOrNull { it.code == code }
    }
}
