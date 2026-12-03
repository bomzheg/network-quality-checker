package io.github.bomzheg.nqc.net

import io.github.bomzheg.nqc.data.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.Inet6Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.UnknownHostException
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Checks reachability of a host:
 *  1. resolves the name (DNS) — reported separately so a DNS problem is distinguishable;
 *  2. runs the system `ping` binary (ICMP, no root needed on Android);
 *  3. if `ping` cannot be executed at all, falls back to a TCP connect on ports 443/80.
 */
class Pinger {

    suspend fun check(host: String, settings: Settings): CheckResult = withContext(Dispatchers.IO) {
        val details = mutableListOf<Pair<String, String>>()
        details += "Host" to host

        // 1. DNS
        val dnsStart = System.nanoTime()
        val addresses = try {
            runInterruptible { InetAddress.getAllByName(host).toList() }
        } catch (e: UnknownHostException) {
            details += "DNS" to "failed: ${e.message ?: "unknown host"}"
            return@withContext CheckResult(Status.ERROR, "DNS resolution failed", details = details)
        } catch (e: SecurityException) {
            details += "Error" to "No INTERNET permission: ${e.message}"
            return@withContext CheckResult(Status.ERROR, "No permission", details = details)
        }
        val dnsMs = (System.nanoTime() - dnsStart) / 1_000_000.0
        val isLiteral = addresses.size == 1 && addresses[0].hostAddress == host
        if (!isLiteral) {
            details += "DNS time" to fmtMs(dnsMs)
            details += "Resolved" to addresses.joinToString("\n") { it.hostAddress ?: "?" }
        }
        val address = addresses.firstOrNull { it !is Inet6Address } ?: addresses.first()
        val ip = address.hostAddress ?: host
        if (!isLiteral) details += "Pinged address" to ip

        // 2. ICMP ping via system binary
        val output = try {
            runPing(ip, address is Inet6Address, settings)
        } catch (e: IOException) {
            details += "ping" to "unavailable (${e.message}); used TCP fallback"
            return@withContext tcpFallback(address, settings, details)
        }

        val stats = PingParser.parse(output.text)
        details += "Command" to output.command
        details += "Exit code" to output.exitCode.toString()
        if (stats.transmitted != null) {
            details += "Packets" to "${stats.received ?: 0}/${stats.transmitted} received"
            details += "Packet loss" to "${fmtNum(stats.lossPercent ?: 0.0)}%"
        }
        if (stats.avgMs != null) {
            details += "RTT min/avg/max" to "${fmtNum(stats.minMs)}/${fmtNum(stats.avgMs)}/${fmtNum(stats.maxMs)} ms"
        }
        stats.mdevMs?.let { details += "Jitter (mdev)" to fmtMs(it) }
        stats.ttl?.let { details += "TTL" to it.toString() }
        if (stats.errorLines.isNotEmpty()) details += "Errors" to stats.errorLines.distinct().joinToString("\n")
        if (output.timedOut) details += "Timeout" to "ping did not finish in time and was killed"

        val received = stats.received ?: stats.replyTimesMs.size
        val loss = stats.lossPercent ?: if (received > 0) 0.0 else 100.0
        val result = when {
            received == 0 -> {
                val reason = stats.errorLines.firstOrNull()?.let { shorten(it) }
                    ?: if (output.timedOut) "Timed out" else "No replies (100% loss)"
                CheckResult(Status.ERROR, reason, details = details, rawOutput = output.text)
            }
            loss > 0.0 -> CheckResult(
                Status.WARNING,
                "${fmtMs(stats.avgMs)} · ${fmtNum(loss)}% loss",
                details = details,
                rawOutput = output.text,
            )
            (stats.avgMs ?: 0.0) > settings.warnLatencyMs -> CheckResult(
                Status.WARNING,
                "${fmtMs(stats.avgMs)} (slow)",
                details = details,
                rawOutput = output.text,
            )
            else -> CheckResult(Status.OK, fmtMs(stats.avgMs), details = details, rawOutput = output.text)
        }
        result
    }

    private class PingOutput(val command: String, val text: String, val exitCode: Int, val timedOut: Boolean)

    private suspend fun runPing(ip: String, v6: Boolean, settings: Settings): PingOutput {
        val count = settings.pingCount.coerceIn(1, 20)
        val timeout = settings.timeoutSec.coerceIn(1, 30)
        val args = listOf("-c", count.toString(), "-W", timeout.toString(), ip)
        // Old Android versions ship a separate ping6 binary; newer toybox ping handles both.
        val candidates = if (v6) listOf(listOf("ping6") + args, listOf("ping", "-6") + args) else listOf(listOf("ping") + args)
        var lastError: IOException? = null
        for (cmd in candidates) {
            try {
                return execute(cmd, totalTimeoutSec = count.toLong() + timeout + 3)
            } catch (e: IOException) {
                lastError = e
            }
        }
        throw lastError ?: IOException("ping not found")
    }

    private suspend fun execute(cmd: List<String>, totalTimeoutSec: Long): PingOutput {
        val process = ProcessBuilder(cmd).redirectErrorStream(true).start()
        try {
            // ping output is tiny (a few lines per packet), well below the pipe buffer, so it is
            // safe to wait for exit first and read the output afterwards.
            val finished = runInterruptible { process.waitFor(totalTimeoutSec, TimeUnit.SECONDS) }
            if (!finished) process.destroy()
            val text = process.inputStream.bufferedReader().readText()
            return PingOutput(
                command = cmd.joinToString(" "),
                text = text,
                exitCode = if (finished) process.exitValue() else -1,
                timedOut = !finished,
            )
        } finally {
            process.destroy()
        }
    }

    private fun tcpFallback(address: InetAddress, settings: Settings, details: MutableList<Pair<String, String>>): CheckResult {
        val timeoutMs = settings.timeoutSec.coerceIn(1, 30) * 1000
        for (port in listOf(443, 80)) {
            val start = System.nanoTime()
            try {
                Socket().use { it.connect(InetSocketAddress(address, port), timeoutMs) }
                val ms = (System.nanoTime() - start) / 1_000_000.0
                details += "TCP :$port" to "connected in ${fmtMs(ms)}"
                val status = if (ms > settings.warnLatencyMs) Status.WARNING else Status.OK
                return CheckResult(status, "${fmtMs(ms)} (TCP :$port)", details = details)
            } catch (e: IOException) {
                details += "TCP :$port" to (e.message ?: e.javaClass.simpleName)
            }
        }
        return CheckResult(Status.ERROR, "TCP connect failed", details = details)
    }

    private fun shorten(s: String) = if (s.length > 60) s.take(57) + "…" else s

    companion object {
        fun fmtNum(v: Double?): String = when {
            v == null -> "?"
            v >= 100 -> String.format(Locale.US, "%.0f", v)
            v >= 10 -> String.format(Locale.US, "%.1f", v).removeSuffix(".0")
            else -> String.format(Locale.US, "%.2f", v).trimEnd('0').removeSuffix(".")
        }

        fun fmtMs(v: Double?): String = "${fmtNum(v)} ms"
    }
}
