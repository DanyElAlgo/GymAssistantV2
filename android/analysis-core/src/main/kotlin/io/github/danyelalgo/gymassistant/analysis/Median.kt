package io.github.danyelalgo.gymassistant.analysis

/** The median of [values], or null if there are none; an even count gives the mean of the middle two. */
internal fun median(values: Collection<Double>): Double? {
    if (values.isEmpty()) return null
    val sorted = values.sorted()
    val middle = sorted.size / 2
    return if (sorted.size % 2 == 1) sorted[middle] else (sorted[middle - 1] + sorted[middle]) / 2
}

/** The nearest-rank 95th percentile of [values]: the smallest value that at least 95 % of them do not exceed; null if there are none. */
internal fun percentile95(values: Collection<Double>): Double? {
    if (values.isEmpty()) return null
    val sorted = values.sorted()
    return sorted[kotlin.math.ceil(0.95 * sorted.size).toInt() - 1]
}
