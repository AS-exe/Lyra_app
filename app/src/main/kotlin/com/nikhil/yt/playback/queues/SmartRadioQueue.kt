/*
 * Velune - by Nikhil
 * Nikhil
 * Licensed Under GPL-3.0
 */

package com.nikhil.yt.playback.queues

import androidx.media3.common.MediaItem
import com.nikhil.yt.db.MusicDatabase
import com.nikhil.yt.extensions.toMediaItem
import com.nikhil.yt.innertube.YouTube
import com.nikhil.yt.innertube.models.WatchEndpoint
import com.nikhil.yt.innertube.models.SongItem
import com.nikhil.yt.models.MediaMetadata
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.firstOrNull
import timber.log.Timber

class SmartRadioQueue(
    val seed: MediaMetadata,
    val radioEndpoint: WatchEndpoint? = null,
    private val restoredItems: List<MediaItem>? = null,
    private val restoredIndex: Int = 0,
    private val restoredPosition: Long = 0L,
) : Queue {
    var database: MusicDatabase? = null
    
    override val preloadItem: MediaMetadata = seed
    private val seenIds = mutableSetOf<String>()
    private val seenKeys = mutableSetOf<String>()
    private var lastArtistName: String? = null
    
    // Use the latest track ID to pivot the radio
    private var currentPivotId: String = seed.id

    private fun extractKey(title: String?, artist: String?): String {
        val t = title?.lowercase() ?: ""
        val isRemix = t.contains("remix") || t.contains("mix")
        val isLive = t.contains("live")
        val isAcoustic = t.contains("acoustic")
        val isCover = t.contains("cover")
        val isVersion = t.contains("version") || t.contains("edit") || t.contains("alternate")

        val cleanedTitle = t.replace(Regex("\\(.*?\\)|\\[.*?\\]"), "").replace(Regex("[^a-z0-9]"), "")
        val cleanedArtist = artist?.lowercase()?.replace(Regex("[^a-z0-9]"), "") ?: ""
        
        return "$cleanedTitle:$cleanedArtist:$isRemix:$isLive:$isAcoustic:$isCover:$isVersion"
    }

    override suspend fun getInitialStatus(): Queue.Status = withContext(IO) {
        if (restoredItems != null && restoredItems.isNotEmpty()) {
            restoredItems.forEach { item ->
                item.mediaId.let { seenIds.add(it) }
                val key = extractKey(item.mediaMetadata.title?.toString(), item.mediaMetadata.artist?.toString())
                seenKeys.add(key)
            }
            currentPivotId = restoredItems.last().mediaId
            val lastArtist = restoredItems.last().mediaMetadata.artist?.toString()
            if (!lastArtist.isNullOrBlank()) lastArtistName = lastArtist

            return@withContext Queue.Status(
                title = "Radio: ${seed.title}",
                items = restoredItems,
                mediaItemIndex = restoredIndex,
                position = restoredPosition
            )
        }

        seenIds.add(seed.id)
        val seedKey = extractKey(seed.title, seed.artists.firstOrNull()?.name)
        seenKeys.add(seedKey)
        seed.artists.firstOrNull()?.name?.let { lastArtistName = it }

        // Start with the actual radio endpoint for the seed
        val initialEndpoint = WatchEndpoint(videoId = seed.id, playlistId = "RDAMVM${seed.id}", params = radioEndpoint?.params)
        val items = fetchAndFilter(initialEndpoint)
        
        if (items.isNotEmpty()) {
            currentPivotId = items.last().id
            
            val seedMediaItem = seed.toMediaItem()
            val filteredItems = items.map { it.toMediaItem() }.filter { it.mediaId != seed.id }
            val finalItems = listOf(seedMediaItem) + filteredItems
            
            Queue.Status(
                title = "Radio: ${seed.title}",
                items = finalItems,
                mediaItemIndex = 0
            )
        } else {
            // fallback
            Queue.Status(title = "Radio: ${seed.title}", items = listOf(seed.toMediaItem()), mediaItemIndex = 0)
        }
    }

    override fun hasNextPage(): Boolean = true

    override suspend fun nextPage(): List<MediaItem> = withContext(IO) {
        // Pivot to the next track's radio endpoint to keep the mix evolving and endless
        val pivotEndpoint = WatchEndpoint(videoId = currentPivotId, playlistId = "RDAMVM${currentPivotId}", params = radioEndpoint?.params)
        val items = fetchAndFilter(pivotEndpoint)
        if (items.isNotEmpty()) {
            currentPivotId = items.last().id
        }
        items.map { it.toMediaItem() }
    }

    private suspend fun fetchAndFilter(endpoint: WatchEndpoint): List<SongItem> {
        val strictPool = mutableListOf<SongItem>()
        val genericPool = mutableListOf<SongItem>()
        
        runCatching {
            val nextResult = YouTube.next(endpoint).getOrNull()
            if (nextResult != null) {
                // Radio returns an initial list of items
                val radioItems = nextResult.items.filter { it.id !in seenIds }
                strictPool.addAll(radioItems)
            }

            // We also fetch related items for the seed/pivot for more diversity
            val relatedResult = YouTube.next(WatchEndpoint(videoId = endpoint.videoId)).getOrNull()
            relatedResult?.relatedEndpoint?.let { relEndpoint ->
                val relatedPage = YouTube.related(relEndpoint).getOrNull()
                if (relatedPage != null) {
                    val relatedSongs = relatedPage.songs.filter { it.id !in seenIds }
                    genericPool.addAll(relatedSongs)
                }
            }
        }.onFailure {
            Timber.e(it, "Failed to fetch smart radio candidates")
        }

        // If local database is available, penalize recently played tracks (last 50 played)
        val recentIds = runCatching {
            database?.events()?.firstOrNull()?.take(50)?.mapNotNull { it.song?.id }?.toSet()
        }.getOrNull() ?: emptySet()

        // Apply diversity filters
        val filtered = mutableListOf<SongItem>()
        
        val tempSeenIds = mutableSetOf<String>()
        val tempSeenKeys = mutableSetOf<String>()
        tempSeenIds.addAll(seenIds)
        tempSeenKeys.addAll(seenKeys)
        
        // Prioritize Strict Radio Mix candidates over generic ones
        val combinedShuffled = strictPool.shuffled() + genericPool.shuffled()
        
        // Prioritize fresh tracks over recently played ones
        val (recent, fresh) = combinedShuffled.partition { it.id in recentIds }
        val prioritizedPool = fresh + recent

        for (item in prioritizedPool) {
            if (item.id in tempSeenIds) continue
            val itemArtist = item.artists.firstOrNull()?.name
            val key = extractKey(item.title, itemArtist)
            if (key in tempSeenKeys) continue
            
            // Avoid consecutive artists if we have a choice
            if (filtered.isNotEmpty() && itemArtist != null && itemArtist == lastArtistName) {
                continue
            }
            
            filtered.add(item)
            tempSeenIds.add(item.id)
            tempSeenKeys.add(key)
            lastArtistName = itemArtist ?: lastArtistName
            
            // Return chunks of 15-20 items
            if (filtered.size >= 15) break
        }
        
        // If we filtered out too many due to the consecutive artist rule, add them back
        if (filtered.size < 12) {
            for (item in prioritizedPool) {
                if (item.id in seenIds) continue
                val itemArtist = item.artists.firstOrNull()?.name
                val key = extractKey(item.title, itemArtist)
                if (key in seenKeys) continue

                filtered.add(item)
                seenIds.add(item.id)
                seenKeys.add(key)
                lastArtistName = itemArtist ?: lastArtistName
                if (filtered.size >= 15) break
            }
        } else {
            seenIds.addAll(tempSeenIds)
            seenKeys.addAll(tempSeenKeys)
        }

        return filtered
    }
}
