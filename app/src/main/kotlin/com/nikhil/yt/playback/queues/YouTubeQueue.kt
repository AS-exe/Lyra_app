/*
 * Velune - by Nikhil
 * Nikhil
 * Licensed Under GPL-3.0
 */



package com.nikhil.yt.playback.queues

import androidx.media3.common.MediaItem
import com.nikhil.yt.innertube.YouTube
import com.nikhil.yt.innertube.models.WatchEndpoint
import com.nikhil.yt.extensions.toMediaItem
import com.nikhil.yt.models.MediaMetadata
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.withContext
import timber.log.Timber

class YouTubeQueue(
    private var endpoint: WatchEndpoint,
    override val preloadItem: MediaMetadata? = null,
) : Queue {
    private var continuation: String? = null

    override suspend fun getInitialStatus(): Queue.Status {
        val nextResult =
            withContext(IO) {
                runCatching {
                    YouTube.next(endpoint, continuation).getOrThrow()
                }.getOrElse { e ->
                    Timber.e(e, "Failed to fetch YouTube next queue, returning fallback status")
                    null
                }
            }

        if (nextResult != null && nextResult.items.isNotEmpty()) {
            endpoint = nextResult.endpoint
            continuation = nextResult.continuation
            return Queue.Status(
                title = nextResult.title,
                items = nextResult.items.map { it.toMediaItem() },
                mediaItemIndex = nextResult.currentIndex ?: 0,
            )
        } else {
            val fallbackItem = preloadItem?.toMediaItem() ?: throw IllegalStateException("No queue items and no preload item")
            return Queue.Status(
                title = null,
                items = listOf(fallbackItem),
                mediaItemIndex = 0,
            )
        }
    }

    override fun hasNextPage(): Boolean = continuation != null

    override suspend fun nextPage(): List<MediaItem> {
        val nextResult =
            withContext(IO) {
                YouTube.next(endpoint, continuation).getOrThrow()
            }
        endpoint = nextResult.endpoint
        continuation = nextResult.continuation
        return nextResult.items.map { it.toMediaItem() }
    }

    companion object {
        fun radio(song: MediaMetadata, radioEndpoint: WatchEndpoint? = null): Queue {
            return SmartRadioQueue(seed = song, radioEndpoint = radioEndpoint)
        }
    }
}
