package com.tuneflow.music

import com.tuneflow.music.data.security.ExternalUrlValidator
import java.net.InetAddress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExternalUrlValidatorTest {

    @Test
    fun `accepts public HTTPS URLs without credentials or unusual ports`() {
        val url = "https://www.youtube.com/watch?v=dQw4w9WgXcQ"
        assertEquals(url, ExternalUrlValidator.validateHttpsUrlSyntax(url).getOrThrow())
    }

    @Test
    fun `rejects cleartext credentials local hosts ip literals and unusual ports`() {
        val invalid = listOf(
            "http://example.com/song",
            "https://user:password@example.com/song",
            "https://localhost/song",
            "https://printer.local/song",
            "https://192.168.1.10/song",
            "https://127.0.0.1/song",
            "https://example.com:8080/song"
        )
        invalid.forEach { url ->
            assertTrue("Expected rejection for $url",
                ExternalUrlValidator.validateHttpsUrlSyntax(url).isFailure)
        }
    }

    @Test
    fun `rejects malformed oversized and control character URLs`() {
        assertTrue(ExternalUrlValidator.validateHttpsUrlSyntax("not a url").isFailure)
        assertTrue(
            ExternalUrlValidator.validateHttpsUrlSyntax(
                "https://example.com/" + "a".repeat(ExternalUrlValidator.MAX_URL_LENGTH)
            ).isFailure
        )
        assertTrue(ExternalUrlValidator.validateHttpsUrlSyntax("https://example.com/\n").isFailure)
    }

    @Test
    fun `share sanitizer extracts safe links and allows bounded plain queries`() {
        assertEquals(
            "https://youtu.be/dQw4w9WgXcQ",
            ExternalUrlValidator.sanitizeSharedInput(
                "Listen to this: https://youtu.be/dQw4w9WgXcQ)."
            )
        )
        assertEquals("lofi hip hop", ExternalUrlValidator.sanitizeSharedInput("  lofi hip hop  "))
        assertNull(ExternalUrlValidator.sanitizeSharedInput("http://127.0.0.1/private"))
        assertNull(ExternalUrlValidator.sanitizeSharedInput("https://youtube.com/\n"))
        assertNull(ExternalUrlValidator.sanitizeSharedInput("x".repeat(300)))
    }

    @Test
    fun `public endpoint check blocks private ranges`() {
        val privateAddresses = listOf(
            "127.0.0.1",
            "10.0.0.1",
            "172.16.0.1",
            "192.168.1.1",
            "169.254.1.1",
            "100.64.0.1",
            "224.0.0.1",
            "fc00::1",
            "fe80::1"
        )
        privateAddresses.forEach {
            assertFalse(
                "Expected private address rejection for $it",
                ExternalUrlValidator.isPublicAddress(InetAddress.getByName(it))
            )
        }
        assertTrue(ExternalUrlValidator.isPublicAddress(InetAddress.getByName("8.8.8.8")))
    }
}
