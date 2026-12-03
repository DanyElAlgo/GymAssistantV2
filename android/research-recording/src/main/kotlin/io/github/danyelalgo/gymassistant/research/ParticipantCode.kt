package io.github.danyelalgo.gymassistant.research

/**
 * The code that identifies a participant in their landmark recordings (HU-33), `DEV` by default.
 * It is letters, digits, hyphens or underscores, so it can never be an email, and it fits in a
 * file name. It must never be a person's name either, which the researcher ensures.
 */
object ParticipantCode {
    const val DEFAULT = "DEV"
    /** As long as the account's `research_code` (Diseño §8, `varchar(12)`), which it can become. */
    const val MAX_LENGTH = 12

    private val pattern = Regex("[A-Za-z0-9_-]{1,$MAX_LENGTH}")

    fun isValid(code: String): Boolean = pattern.matches(code)
}
