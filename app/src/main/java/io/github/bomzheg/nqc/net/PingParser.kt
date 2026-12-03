package io.github.bomzheg.nqc.net

/** Statistics parsed from the output of a Linux/Android (iputils or toybox) `ping`. */
data class PingStats(
    val transmitted: Int?,
    val received: Int?,
    val lossPercent: Double?,
    val minMs: Double?,
    val avgMs: Double?,
    val maxMs: Double?,
    val mdevMs: Double?,
    val replyTimesMs: List<Double>,
    val ttl: Int?,
    /** Lines like "From 10.0.0.1 icmp_seq=1 Destination Host Unreachable". */
    val errorLines: List<String>,
)

object PingParser {
    private val summary = Regex("""(\d+)\s+packets transmitted,\s+(\d+)\s+(?:packets\s+)?received.*?([\d.]+)%\s+packet loss""")
    private val rtt = Regex("""(?:rtt|round-trip)\s+min/avg/max(?:/(?:mdev|stddev))?\s*=\s*([\d.]+)/([\d.]+)/([\d.]+)(?:/([\d.]+))?""")
    private val time = Regex("""time[=<]\s*([\d.]+)\s*ms""")
    private val ttlRe = Regex("""ttl=(\d+)""", RegexOption.IGNORE_CASE)
    private val errorRe = Regex("""unreachable|exceeded|prohibited|redirect|unknown host|bad address""", RegexOption.IGNORE_CASE)

    fun parse(output: String): PingStats {
        val lines = output.lines()
        val s = summary.find(output)
        val r = rtt.find(output)
        val times = lines.mapNotNull { line -> time.find(line)?.groupValues?.get(1)?.toDoubleOrNull() }
        val ttl = lines.firstNotNullOfOrNull { ttlRe.find(it)?.groupValues?.get(1)?.toIntOrNull() }
        return PingStats(
            transmitted = s?.groupValues?.get(1)?.toIntOrNull(),
            received = s?.groupValues?.get(2)?.toIntOrNull(),
            lossPercent = s?.groupValues?.get(3)?.toDoubleOrNull(),
            minMs = r?.groupValues?.get(1)?.toDoubleOrNull() ?: times.minOrNull(),
            avgMs = r?.groupValues?.get(2)?.toDoubleOrNull() ?: times.takeIf { it.isNotEmpty() }?.average(),
            maxMs = r?.groupValues?.get(3)?.toDoubleOrNull() ?: times.maxOrNull(),
            mdevMs = r?.groupValues?.get(4)?.takeIf { it.isNotEmpty() }?.toDoubleOrNull(),
            replyTimesMs = times,
            ttl = ttl,
            errorLines = lines.map { it.trim() }.filter { it.isNotEmpty() && errorRe.containsMatchIn(it) },
        )
    }
}
