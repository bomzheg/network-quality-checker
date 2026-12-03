package io.github.bomzheg.nqc.data

/** Parses user input (one or many hosts, separated by newlines, spaces, commas or semicolons). */
object HostInput {
    private val hostname = Regex("""^(?=.{1,253}$)([A-Za-z0-9_](?:[A-Za-z0-9_-]{0,61}[A-Za-z0-9])?)(\.[A-Za-z0-9_](?:[A-Za-z0-9_-]{0,61}[A-Za-z0-9])?)*\.?$""")
    private val ipv6 = Regex("""^[0-9A-Fa-f:]+(%[\w.]+)?$""")

    /** Removes scheme, credentials, path and port so a pasted URL also works. */
    fun normalize(raw: String): String {
        var s = raw.trim()
        s = s.substringAfter("://")
        s = s.substringBefore('/').substringBefore('?').substringBefore('#')
        s = s.substringAfterLast('@')
        if (s.startsWith("[")) return s.substringAfter('[').substringBefore(']')
        // strip :port only for non-IPv6 values
        if (s.count { it == ':' } == 1) s = s.substringBefore(':')
        return s.trimEnd('.').lowercase()
    }

    fun isValid(host: String): Boolean =
        host.isNotEmpty() && (hostname.matches(host) || (host.contains(':') && ipv6.matches(host)))

    data class Parsed(val valid: List<String>, val invalid: List<String>)

    fun parseMany(text: String): Parsed {
        val tokens = text.split(Regex("""[\s,;]+""")).filter { it.isNotBlank() }
        val valid = mutableListOf<String>()
        val invalid = mutableListOf<String>()
        for (t in tokens) {
            val h = normalize(t)
            if (isValid(h)) valid += h else invalid += t
        }
        return Parsed(valid.distinct(), invalid)
    }
}
