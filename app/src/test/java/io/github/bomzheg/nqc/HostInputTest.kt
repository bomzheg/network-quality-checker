package io.github.bomzheg.nqc

import io.github.bomzheg.nqc.data.HostInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HostInputTest {

    @Test
    fun normalizesUrls() {
        assertEquals("example.com", HostInput.normalize("https://user@Example.com:8443/path?q=1"))
        assertEquals("2001:db8::1", HostInput.normalize("http://[2001:db8::1]:80/"))
        assertEquals("1.2.3.4", HostInput.normalize(" 1.2.3.4 "))
        assertEquals("2001:db8::1", HostInput.normalize("2001:db8::1"))
    }

    @Test
    fun validates() {
        assertTrue(HostInput.isValid("example.com"))
        assertTrue(HostInput.isValid("8.8.8.8"))
        assertTrue(HostInput.isValid("::1"))
        assertTrue(HostInput.isValid("localhost"))
        assertFalse(HostInput.isValid(""))
        assertFalse(HostInput.isValid("bad host"))
        assertFalse(HostInput.isValid("-bad.com"))
    }

    @Test
    fun parsesMany() {
        val p = HostInput.parseMany("1.1.1.1, google.com\nhttps://github.com/x ;1.1.1.1 b@d!")
        assertEquals(listOf("1.1.1.1", "google.com", "github.com"), p.valid)
        assertEquals(listOf("b@d!"), p.invalid)
    }
}
