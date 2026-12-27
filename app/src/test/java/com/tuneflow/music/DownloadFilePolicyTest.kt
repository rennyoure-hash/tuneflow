package com.tuneflow.music

import com.tuneflow.music.data.repository.DownloadFilePolicy
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadFilePolicyTest {

    @Test
    fun `different track IDs get collision resistant file keys`() {
        val first = DownloadFilePolicy.trackKey("track/one")
        val second = DownloadFilePolicy.trackKey("track_one")
        assertNotEquals(first, second)
        assertTrue(first.matches(Regex("[a-f0-9]{32}")))
        assertTrue(second.matches(Regex("[a-f0-9]{32}")))
    }
}
