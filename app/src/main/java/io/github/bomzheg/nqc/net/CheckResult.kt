package io.github.bomzheg.nqc.net

enum class Status { UNKNOWN, RUNNING, OK, WARNING, ERROR, DISABLED }

data class CheckResult(
    val status: Status,
    /** Short one-line text shown in the list, e.g. "23 ms" or "DNS failed". */
    val summary: String,
    val checkedAt: Long = System.currentTimeMillis(),
    /** Key/value details shown in the details dialog (shown for OK results too). */
    val details: List<Pair<String, String>> = emptyList(),
    /** Raw output of the ping command, if any. */
    val rawOutput: String? = null,
) {
    companion object {
        val Unknown = CheckResult(Status.UNKNOWN, "Not checked yet", checkedAt = 0)
        val Running = CheckResult(Status.RUNNING, "Checking…", checkedAt = 0)
    }
}

/** Combines target statuses into one status for a group. */
fun aggregate(statuses: Collection<Status>): Status = when {
    statuses.isEmpty() -> Status.UNKNOWN
    Status.RUNNING in statuses -> Status.RUNNING
    Status.ERROR in statuses -> Status.ERROR
    Status.WARNING in statuses -> Status.WARNING
    Status.UNKNOWN in statuses -> Status.UNKNOWN
    statuses.all { it == Status.DISABLED } -> Status.DISABLED
    else -> Status.OK
}
