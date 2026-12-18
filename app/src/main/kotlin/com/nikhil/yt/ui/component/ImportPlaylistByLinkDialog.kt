/*
 * Velune - by Nikhil
 * Nikhil
 * Licensed Under GPL-3.0
 */

package com.nikhil.yt.ui.component

import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nikhil.yt.LocalDatabase
import com.nikhil.yt.R
import com.nikhil.yt.db.entities.PlaylistEntity
import com.nikhil.yt.innertube.YouTube
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDateTime

@Composable
fun ImportPlaylistByLinkDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val database = LocalDatabase.current
    val coroutineScope = rememberCoroutineScope()
    
    var url by remember { mutableStateOf("") }
    var isImporting by remember { mutableStateOf(false) }

    val youtubeRegex = Regex("""(?:https?://)?(?:music\.)?youtube\.com/playlist\?list=([a-zA-Z0-9_-]+)""")
    val spotifyRegex = Regex("""(?:https?://)?(?:open\.)?spotify\.com/playlist/([a-zA-Z0-9]+)""")

    AlertDialog(
        onDismissRequest = if (isImporting) ({}) else onDismiss,
        title = { Text(text = "Import Playlist from Link") },
        text = {
            Box(contentAlignment = Alignment.Center) {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Paste Spotify or YouTube Music link") },
                    placeholder = { Text("https://music.youtube.com/playlist?list=...") },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isImporting,
                    singleLine = true
                )
                
                if (isImporting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.dp
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = url.isNotBlank() && !isImporting,
                onClick = {
                    val ytMatch = youtubeRegex.find(url)
                    val spMatch = spotifyRegex.find(url)

                    when {
                        ytMatch != null -> {
                            val playlistId = ytMatch.groupValues[1]
                            isImporting = true
                            coroutineScope.launch(Dispatchers.IO) {
                                val result = YouTube.playlist(playlistId)
                                withContext(Dispatchers.Main) {
                                    result.onSuccess { page ->
                                        coroutineScope.launch(Dispatchers.IO) {
                                            database.insert(
                                                PlaylistEntity(
                                                    name = page.playlist.title,
                                                    browseId = playlistId,
                                                    thumbnailUrl = page.playlist.thumbnail,
                                                    bookmarkedAt = LocalDateTime.now(),
                                                    isEditable = page.playlist.isEditable,
                                                    remoteSongCount = page.playlist.songCountText?.let { 
                                                        Regex("""\d+""").find(it)?.value?.toIntOrNull() 
                                                    }
                                                )
                                            )
                                            withContext(Dispatchers.Main) {
                                                isImporting = false
                                                Toast.makeText(context, "Playlist imported successfully", Toast.LENGTH_SHORT).show()
                                                onDismiss()
                                            }
                                        }
                                    }.onFailure {
                                        isImporting = false
                                        Toast.makeText(context, "Failed to fetch playlist. Is it private?", Toast.LENGTH_LONG).show()
                                    }
                                }
                            }
                        }
                        spMatch != null -> {
                            Toast.makeText(context, "Spotify import coming soon", Toast.LENGTH_SHORT).show()
                        }
                        else -> {
                            Toast.makeText(context, "Invalid link format", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            ) {
                Text("Import")
            }
        },
        dismissButton = {
            TextButton(
                enabled = !isImporting,
                onClick = onDismiss
            ) {
                Text(stringResource(android.R.string.cancel))
            }
        }
    )
}
