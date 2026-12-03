package io.github.bomzheg.nqc

import io.github.bomzheg.nqc.net.PingParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PingParserTest {

    @Test
    fun parsesSuccessfulPing() {
        val out = """
            PING 1.1.1.1 (1.1.1.1) 56(84) bytes of data.
            64 bytes from 1.1.1.1: icmp_seq=1 ttl=57 time=12.3 ms
            64 bytes from 1.1.1.1: icmp_seq=2 ttl=57 time=11.9 ms
            64 bytes from 1.1.1.1: icmp_seq=3 ttl=57 time=13.0 ms

            --- 1.1.1.1 ping statistics ---
            3 packets transmitted, 3 received, 0% packet loss, time 2003ms
            rtt min/avg/max/mdev = 11.900/12.400/13.000/0.455 ms
        """.trimIndent()
        val s = PingParser.parse(out)
        assertEquals(3, s.transmitted)
        assertEquals(3, s.received)
        assertEquals(0.0, s.lossPercent!!, 0.0)
        assertEquals(12.4, s.avgMs!!, 1e-9)
        assertEquals(0.455, s.mdevMs!!, 1e-9)
        assertEquals(57, s.ttl)
        assertEquals(3, s.replyTimesMs.size)
        assertTrue(s.errorLines.isEmpty())
    }

    @Test
    fun parsesPartialLoss() {
        val out = """
            64 bytes from 8.8.8.8: icmp_seq=1 ttl=117 time=20 ms
            --- 8.8.8.8 ping statistics ---
            3 packets transmitted, 1 received, 66.6667% packet loss, time 2010ms
            rtt min/avg/max/mdev = 20.000/20.000/20.000/0.000 ms
        """.trimIndent()
        val s = PingParser.parse(out)
        assertEquals(1, s.received)
        assertEquals(66.6667, s.lossPercent!!, 1e-6)
    }

    @Test
    fun parsesUnreachable() {
        val out = """
            PING 10.0.0.99 (10.0.0.99) 56(84) bytes of data.
            From 10.0.0.1 icmp_seq=1 Destination Host Unreachable
            From 10.0.0.1 icmp_seq=2 Destination Host Unreachable

            --- 10.0.0.99 ping statistics ---
            2 packets transmitted, 0 received, +2 errors, 100% packet loss, time 1001ms
        """.trimIndent()
        val s = PingParser.parse(out)
        assertEquals(2, s.transmitted)
        assertEquals(0, s.received)
        assertEquals(100.0, s.lossPercent!!, 0.0)
        assertEquals(null, s.avgMs)
        assertEquals(2, s.errorLines.size)
    }
}
