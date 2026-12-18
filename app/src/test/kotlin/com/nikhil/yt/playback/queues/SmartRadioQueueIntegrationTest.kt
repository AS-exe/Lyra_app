package com.nikhil.yt.playback.queues

import com.nikhil.yt.models.MediaMetadata
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class SmartRadioQueueIntegrationTest {

    @Test
    fun testSmartRadioGeneratesValidQueue() = runBlocking {
        // We use a known popular song (e.g., "Shape of You" or similar)
        // using an arbitrary typical VideoID. We will just use "dQw4w9WgXcQ".
        val seed = MediaMetadata(
            id = "dQw4w9WgXcQ",
            title = "Never Gonna Give You Up",
            artists = listOf(MediaMetadata.Artist("id", "Rick Astley")),
            album = null,
            duration = 212,
            thumbnailUrl = null,
            explicit = false
        )

        val queue = SmartRadioQueue(seed = seed)

        val status = queue.getInitialStatus()
        
        // Ensure status contains items and title is correct
        assertNotNull(status.title)
        assertTrue(status.title!!.contains("Never Gonna Give You Up"))
        assertTrue(status.items.isNotEmpty())
        
        // Ensure the seed is the very first track in the queue
        assertEquals("dQw4w9WgXcQ", status.items.first().mediaId)

        // Ensure no consecutive identical artists after the first track
        // (the first track is the seed, the rest is the generated queue)
        val artists = status.items.map { it.mediaMetadata.artist?.toString() }
        for (i in 1 until artists.size) {
            if (artists[i] != null && artists[i] == artists[i - 1]) {
                fail("Found consecutive tracks by the same artist: ${artists[i]}")
            }
        }
    }
}
