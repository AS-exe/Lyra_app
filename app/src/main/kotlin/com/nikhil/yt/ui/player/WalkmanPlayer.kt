package com.nikhil.yt.ui.player

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.C
import androidx.media3.common.Player.REPEAT_MODE_OFF
import androidx.media3.common.Player.REPEAT_MODE_ONE
import androidx.media3.common.Player.STATE_BUFFERING
import androidx.media3.common.Player.STATE_ENDED
import androidx.navigation.NavController
import androidx.palette.graphics.Palette
import coil3.compose.AsyncImage
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.nikhil.yt.R
import com.nikhil.yt.constants.PlayerHorizontalPadding
import com.nikhil.yt.constants.PlayerBackgroundStyle
import com.nikhil.yt.constants.SliderStyle
import com.nikhil.yt.extensions.togglePlayPause
import com.nikhil.yt.extensions.toggleRepeatMode
import com.nikhil.yt.innertube.toHighResThumbnail
import com.nikhil.yt.models.MediaMetadata
import com.nikhil.yt.playback.PlayerConnection
import com.nikhil.yt.ui.component.BottomSheetState
import com.nikhil.yt.ui.component.PlayerSliderTrack
import com.nikhil.yt.ui.component.VeluneLoader
import com.nikhil.yt.utils.makeTimeString
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun WalkmanPlayerContent(
    mediaMetadata: MediaMetadata,
    sliderPosition: Long?,
    positionMs: Long,
    durationMs: Long,
    textColor: Color,
    liked: Boolean,
    playerConnection: PlayerConnection,
    onToggleLike: () -> Unit,
    onExpandQueue: () -> Unit,
    onMenuClick: () -> Unit,
    onShowLyrics: () -> Unit,
    onSleepTimerClick: () -> Unit,
    navController: NavController,
    bottomPadding: Dp,
    playerBackground: PlayerBackgroundStyle,
    gradientColors: List<Color>,
    playerBottomSheetState: BottomSheetState
) {
    val isPlaying by playerConnection.isPlaying.collectAsState()
    val playbackState by playerConnection.playbackState.collectAsState()
    val isLoading = playbackState == STATE_BUFFERING
    val canSkipPrevious by playerConnection.canSkipPrevious.collectAsState()
    val canSkipNext by playerConnection.canSkipNext.collectAsState()
    val shuffleModeEnabled by playerConnection.shuffleModeEnabled.collectAsState()
    val repeatMode by playerConnection.repeatMode.collectAsState()
    val currentFormat by playerConnection.currentFormat.collectAsState(initial = null)
    
    val currentMediaItemIndex by playerConnection.currentMediaItemIndex.collectAsState()
    val queueWindows by playerConnection.queueWindows.collectAsState()

    val isDark = isSystemInDarkTheme()
    val targetDominantColor = remember(gradientColors, isDark) {
        gradientColors.firstOrNull() ?: if (isDark) Color(0xFF0A121E) else Color(0xFFF0F2F5)
    }
    
    val dominantColor by animateColorAsState(
        targetValue = targetDominantColor,
        animationSpec = tween(1200),
        label = "dominantColor"
    )

    // Dynamic Motion Engine - Slightly faster for visibility, still elegant
    val infiniteTransition = rememberInfiniteTransition(label = "WalkmanMotion")
    val time by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "time"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
    ) {
        // Sony Atmospheric Layer - Only if default style is selected
        if (playerBackground == PlayerBackgroundStyle.DEFAULT) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        val angle = 2.0 * Math.PI * time
                        
                        // 1. More pronounced wandering light (Figure-8 pattern)
                        val offsetX = (kotlin.math.cos(angle) * 220f).toFloat()
                        val offsetY = (kotlin.math.sin(angle * 0.5) * 150f).toFloat()
                        
                        // 2. Dynamic breathing radius and intensity
                        val pulse = kotlin.math.sin(angle * 0.7).toFloat()
                        val breathingRadius = size.width * (1.5f + (pulse * 0.2f))
                        val glowAlpha = 0.45f + (pulse * 0.1f)

                        // Soft radial glow behind artwork position (wandering)
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    dominantColor.copy(alpha = glowAlpha),
                                    Color.Transparent
                                ),
                                center = center.copy(
                                    x = center.x + offsetX,
                                    y = size.height * 0.35f + offsetY
                                ),
                                radius = breathingRadius
                            )
                        )
                        
                        // 3. Shifting vertical gradient horizon
                        val gradientShift = (kotlin.math.sin(angle * 0.4).toFloat() * 0.08f)
                        
                        val midColor = if (isDark) Color(0xFF0A121E) else Color(0xFFE2E8F0)
                        val bottomColor = if (isDark) Color.Black else Color.White
                        val vignetteColor = if (isDark) Color.Black else Color.White

                        // Atmospheric vertical gradient - Boosted alpha for visibility
                        drawRect(
                            brush = Brush.verticalGradient(
                                0.0f to dominantColor.copy(alpha = if (isDark) 0.35f else 0.25f),
                                (0.35f + gradientShift) to midColor.copy(alpha = if (isDark) 0.4f else 0.5f),
                                (0.85f + gradientShift) to bottomColor.copy(alpha = if (isDark) 0.95f else 0.85f),
                                1.0f to bottomColor
                            )
                        )
                        // Vignette for hardware feel
                        drawRect(
                            brush = Brush.radialGradient(
                                0.65f to Color.Transparent,
                                1.0f to vignetteColor.copy(alpha = if (isDark) 0.85f else 0.4f),
                                radius = size.maxDimension
                            )
                        )
                    }
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top))
                .padding(bottom = bottomPadding),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. FLEXIBLE TOP PART (Toolbar + Artwork)
            // This column will shrink in height-constrained scenarios
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Sony Top Toolbar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End
                ) {
                    IconButton(onClick = onExpandQueue) {
                        Icon(
                            painter = painterResource(R.drawable.queue_music),
                            contentDescription = "Queue",
                            tint = textColor.copy(alpha = 0.8f),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    IconButton(onClick = onMenuClick) {
                        Icon(
                            painter = painterResource(R.drawable.more_vert),
                            contentDescription = "Menu",
                            tint = textColor.copy(alpha = 0.8f),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Artwork Container - Primary flexible element
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    // Album Artwork - Standard Velune proportions (~82% width)
                    WalkmanArtworkSwipe(
                        playerConnection = playerConnection,
                        mediaMetadata = mediaMetadata,
                        modifier = Modifier
                            .fillMaxWidth(0.82f)
                            .aspectRatio(1f, matchHeightConstraintsFirst = true)
                    )
                }
            }

            // 2. FIXED BOTTOM PART (Metadata + Progress + Controls + Actions)
            // This column has a stable layout that stays at the bottom
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Metadata Section
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PlayerHorizontalPadding),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Gap: Artwork ↓ Codec
                    Spacer(modifier = Modifier.height(4.dp))

                    // Codec Badge
                    val isHiRes = (currentFormat?.sampleRate ?: 0) > 48000
                    val formatText = remember(currentFormat) {
                        if (currentFormat == null) return@remember null
                        
                        val codec = currentFormat?.codecs?.takeIf { it.isNotBlank() }
                            ?: currentFormat?.mimeType?.substringAfter("/", "")?.uppercase()
                            ?: ""
                            
                        val sampleRateText = currentFormat?.sampleRate?.takeIf { it > 0 }?.let {
                            val khz = (it / 100.0).roundToInt() / 10.0
                            "$khz kHz"
                        }
                        
                        listOfNotNull(codec.takeIf { it.isNotBlank() }, sampleRateText)
                            .joinToString(separator = " ")
                    }
                    
                    if (formatText != null) {
                        Surface(
                            color = Color.Transparent,
                            shape = RoundedCornerShape(2.dp),
                            border = BorderStroke(0.5.dp, Color(0xFFB0956E).copy(alpha = 0.8f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = formatText,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 9.sp,
                                    color = Color(0xFFB0956E),
                                    fontWeight = FontWeight.Medium,
                                    letterSpacing = 0.5.sp
                                )
                                if (isHiRes) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(1.dp))
                                            .background(Color(0xFFB0956E))
                                            .padding(horizontal = 2.dp)
                                    ) {
                                        Text(
                                            text = "HR",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 8.sp,
                                            color = Color.Black,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Gap: Codec ↓ Song title
                    Spacer(modifier = Modifier.height(8.dp))

                    // Title with Favorite Star
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = mediaMetadata.title,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Normal,
                            color = textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .padding(horizontal = 44.dp)
                                .basicMarquee(),
                            textAlign = TextAlign.Center
                        )
                        
                        IconButton(
                            onClick = onToggleLike,
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .size(36.dp)
                        ) {
                            Icon(
                                painter = painterResource(if (liked) R.drawable.star else R.drawable.star),
                                contentDescription = "Favorite",
                                tint = if (liked) Color(0xFFB0956E) else textColor.copy(alpha = 0.3f),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    // Gap: Song title ↓ Artist
                    Spacer(modifier = Modifier.height(6.dp))

                    // Artist
                    Text(
                        text = mediaMetadata.artists.joinToString { it.name },
                        style = MaterialTheme.typography.bodyMedium,
                        color = textColor.copy(alpha = 0.6f),
                        maxLines = 1,
                        modifier = Modifier
                            .basicMarquee()
                            .clickable {
                                mediaMetadata.artists.firstOrNull()?.id?.let { artistId ->
                                    playerBottomSheetState.collapseSoft()
                                    navController.navigate("artist/$artistId")
                                }
                            }
                    )
                    
                    // Gap: Artist ↓ Album
                    Spacer(modifier = Modifier.height(2.dp))

                    // Album
                    mediaMetadata.album?.let { album ->
                        Text(
                            text = album.title,
                            style = MaterialTheme.typography.bodySmall,
                            color = textColor.copy(alpha = 0.4f),
                            maxLines = 1,
                            modifier = Modifier.clickable {
                                playerBottomSheetState.collapseSoft()
                                navController.navigate("album/${album.id}")
                            }
                        )
                    }
                }

                // Gap: Album ↓ Progress bar (visibly connected but distinct)
                Spacer(modifier = Modifier.height(24.dp))

                // Progress Section
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PlayerHorizontalPadding)
                ) {
                    val displayPositionMs = sliderPosition ?: positionMs
                    Slider(
                        value = (displayPositionMs.toFloat() / durationMs.coerceAtLeast(1L)).coerceIn(0f, 1f),
                        onValueChange = { fraction -> playerConnection.player.seekTo((durationMs * fraction).toLong()) },
                        colors = SliderDefaults.colors(
                            activeTrackColor = textColor.copy(alpha = 0.8f),
                            inactiveTrackColor = textColor.copy(alpha = 0.1f),
                            thumbColor = textColor
                        ),
                        thumb = {
                            Box(
                                modifier = Modifier.fillMaxHeight(),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .background(textColor, CircleShape)
                                )
                            }
                        },
                        track = { sliderState ->
                            Box(
                                modifier = Modifier.fillMaxHeight(),
                                contentAlignment = Alignment.Center
                            ) {
                                PlayerSliderTrack(
                                    sliderState = sliderState,
                                    colors = SliderDefaults.colors(
                                        activeTrackColor = textColor.copy(alpha = 0.8f),
                                        inactiveTrackColor = textColor.copy(alpha = 0.1f)
                                    ),
                                    trackHeight = 3.dp
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(12.dp)
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = makeTimeString(displayPositionMs),
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 11.sp,
                            color = textColor.copy(alpha = 0.7f),
                            fontWeight = FontWeight.Light
                        )
                        
                        if (queueWindows.isNotEmpty()) {
                            Text(
                                text = "${currentMediaItemIndex + 1}/${queueWindows.size}",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 11.sp,
                                color = textColor.copy(alpha = 0.5f),
                            )
                        }

                        Text(
                            text = if (durationMs != C.TIME_UNSET) makeTimeString(durationMs) else "",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 11.sp,
                            color = textColor.copy(alpha = 0.7f),
                            fontWeight = FontWeight.Light
                        )
                    }
                }

                // Gap: Progress ↓ Controls
                Spacer(modifier = Modifier.height(20.dp))

                // Playback Controls Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PlayerHorizontalPadding),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Shuffle
                    IconButton(
                        onClick = { playerConnection.player.shuffleModeEnabled = !shuffleModeEnabled },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.shuffle),
                            contentDescription = "Shuffle",
                            tint = textColor.copy(alpha = if (shuffleModeEnabled) 1f else 0.35f),
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Previous
                        Surface(
                            onClick = playerConnection::seekToPrevious,
                            enabled = canSkipPrevious,
                            shape = CircleShape,
                            color = Color.Transparent,
                            border = BorderStroke(1.dp, textColor.copy(alpha = 0.15f)),
                            modifier = Modifier.size(58.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    painter = painterResource(R.drawable.skip_previous),
                                    contentDescription = "Previous",
                                    tint = textColor.copy(alpha = if (canSkipPrevious) 1f else 0.3f),
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }

                        // Play/Pause
                        Surface(
                            onClick = {
                                if (playbackState == STATE_ENDED) {
                                    playerConnection.player.seekTo(0, 0)
                                    playerConnection.player.playWhenReady = true
                                } else {
                                    playerConnection.player.togglePlayPause()
                                }
                            },
                            shape = CircleShape,
                            color = Color.Transparent,
                            border = BorderStroke(1.5.dp, textColor),
                            modifier = Modifier.size(80.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (isLoading) {
                                    VeluneLoader(size = 32.dp)
                                } else {
                                    Icon(
                                        painter = painterResource(if (isPlaying) R.drawable.pause else R.drawable.play),
                                        contentDescription = "Play/Pause",
                                        tint = textColor,
                                        modifier = Modifier.size(38.dp)
                                    )
                                }
                            }
                        }

                        // Next
                        Surface(
                            onClick = playerConnection::seekToNext,
                            enabled = canSkipNext,
                            shape = CircleShape,
                            color = Color.Transparent,
                            border = BorderStroke(1.dp, textColor.copy(alpha = 0.15f)),
                            modifier = Modifier.size(58.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    painter = painterResource(R.drawable.skip_next),
                                    contentDescription = "Next",
                                    tint = textColor.copy(alpha = if (canSkipNext) 1f else 0.3f),
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }
                    }

                    // Repeat
                    IconButton(
                        onClick = { playerConnection.player.toggleRepeatMode() },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            painter = painterResource(
                                when (repeatMode) {
                                    REPEAT_MODE_ONE -> R.drawable.repeat_one
                                    else -> R.drawable.repeat
                                }
                            ),
                            contentDescription = "Repeat",
                            tint = textColor.copy(alpha = if (repeatMode == REPEAT_MODE_OFF) 0.35f else 1f),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                // Balance Spacer - Restored fixed gap for full-screen appearance
                Spacer(modifier = Modifier.height(24.dp))

                // Bottom Action Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 48.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Sleep Timer
                    IconButton(onClick = onSleepTimerClick) {
                        Icon(
                            painter = painterResource(R.drawable.timer),
                            contentDescription = "Sleep Timer",
                            tint = textColor.copy(alpha = 0.6f),
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    // Lyrics
                    IconButton(onClick = onShowLyrics) {
                        Icon(
                            painter = painterResource(R.drawable.lyrics),
                            contentDescription = "Lyrics",
                            tint = textColor.copy(alpha = 0.6f),
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    // Listen Together
                    IconButton(onClick = { navController.navigate("settings/music_together") }) {
                        Icon(
                            painter = painterResource(R.drawable.fire),
                            contentDescription = "Listen Together",
                            tint = textColor.copy(alpha = 0.6f),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                // Final bottom padding for system navigation
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WalkmanArtworkSwipe(
    playerConnection: PlayerConnection,
    mediaMetadata: MediaMetadata,
    modifier: Modifier = Modifier
) {
    val player = playerConnection.player
    val timeline = player.currentTimeline
    val currentIndex = player.currentMediaItemIndex
    val shuffleModeEnabled = player.shuffleModeEnabled

    // Build standard list: [previous, current, next]
    val previousMediaItem = remember(timeline, currentIndex, shuffleModeEnabled) {
        val prevIndex = timeline.getPreviousWindowIndex(currentIndex, REPEAT_MODE_OFF, shuffleModeEnabled)
        if (prevIndex != C.INDEX_UNSET) {
            try { player.getMediaItemAt(prevIndex) } catch (_: Exception) { null }
        } else null
    }

    val currentMediaItem = try { player.currentMediaItem } catch (_: Exception) { null }

    val nextMediaItem = remember(timeline, currentIndex, shuffleModeEnabled) {
        val nextIndex = timeline.getNextWindowIndex(currentIndex, REPEAT_MODE_OFF, shuffleModeEnabled)
        if (nextIndex != C.INDEX_UNSET) {
            try { player.getMediaItemAt(nextIndex) } catch (_: Exception) { null }
        } else null
    }

    val mediaItems = remember(previousMediaItem, currentMediaItem, nextMediaItem) {
        listOfNotNull(previousMediaItem, currentMediaItem, nextMediaItem)
    }

    val initialPage = remember(mediaItems, currentMediaItem) {
        val index = mediaItems.indexOf(currentMediaItem)
        if (index != -1) index else 0
    }

    val pagerState = rememberPagerState(initialPage = initialPage) { mediaItems.size }

    // Sync pager with track changes from buttons/external
    LaunchedEffect(currentMediaItem) {
        val targetPage = mediaItems.indexOf(currentMediaItem)
        if (targetPage != -1 && targetPage != pagerState.currentPage) {
            pagerState.animateScrollToPage(targetPage)
        }
    }

    // Trigger track change on swipe completion
    LaunchedEffect(pagerState.settledPage) {
        val settledItem = mediaItems.getOrNull(pagerState.settledPage)
        if (settledItem != null && settledItem != currentMediaItem) {
            if (pagerState.settledPage > initialPage) {
                player.seekToNext()
            } else if (pagerState.settledPage < initialPage) {
                player.seekToPreviousMediaItem()
            }
        }
    }

    HorizontalPager(
        state = pagerState,
        modifier = modifier,
        beyondViewportPageCount = 1,
        pageSpacing = 16.dp
    ) { page ->
        val item = mediaItems.getOrNull(page)
        val artworkUri = item?.mediaMetadata?.artworkUri?.toString()
            ?: if (item == currentMediaItem) mediaMetadata.thumbnailUrl else null

        AsyncImage(
            model = artworkUri?.toHighResThumbnail(),
            contentDescription = "Artwork",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(8.dp))
        )
    }
}
