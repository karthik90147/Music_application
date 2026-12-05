package com.karthik.glassmusic.ui.main

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import com.karthik.glassmusic.Track
import com.karthik.glassmusic.player.PlayerState
import com.karthik.glassmusic.ui.glass.*
import dev.chrisbanes.haze.HazeState

@Composable
fun MiniPlayer(
    player: PlayerState,
    track: Track,
    haze: HazeState,
    onOpen: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .frosted(haze, RoundedCornerShape(24.dp))
            .clickable(onClick = onOpen)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            Modifier.weight(1f).swipeToSkip(player),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Artwork(track.artUri, Modifier.size(46.dp), 12.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(track.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(track.artist, color = Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        IconButton(onClick = player::toggle) {
            Icon(
                if (player.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = "Play or pause",
                modifier = Modifier.size(30.dp)
            )
        }
        IconButton(onClick = player::next) {
            Icon(Icons.Filled.SkipNext, contentDescription = "Next", modifier = Modifier.size(30.dp))
        }
    }
}

@Composable
fun NowPlayingScreen(
    player: PlayerState,
    track: Track,
    isFavorite: Boolean,
    onFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onClose: () -> Unit
) {
    // Artwork grows while playing and shrinks when paused.
    val artScale by animateFloatAsState(
        targetValue = if (player.isPlaying) 1f else 0.82f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 200f),
        label = "artwork"
    )
    var dragged by remember { mutableFloatStateOf(0f) }
    var seeking by remember { mutableStateOf<Float?>(null) }
    val duration = player.duration.coerceAtLeast(1L)
    val shown = seeking ?: player.position.coerceIn(0L, duration).toFloat()

    Box(
        Modifier
            .fillMaxSize()
            // Stops taps reaching the screen underneath.
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { dragged = 0f },
                    onDragEnd = { if (dragged > 160f) onClose() }
                ) { _, amount -> dragged += amount }
            }
    ) {
        GlassBackdrop(track.artUri)
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 26.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.Filled.KeyboardArrowDown, "Close") }
                Text(
                    if (track.isOnline) "Streaming" else "On this phone",
                    color = Muted,
                    fontSize = 12.sp,
                    modifier = Modifier.weight(1f).wrapContentWidth()
                )
                IconButton(onClick = onAddToPlaylist) { Icon(Icons.Filled.Add, "Add to playlist") }
            }

            Box(
                Modifier.weight(1f).fillMaxWidth().swipeToSkip(player),
                contentAlignment = Alignment.Center
            ) {
                Artwork(
                    track.artUri,
                    Modifier
                        .aspectRatio(1f)
                        .scale(artScale)
                        .shadow(30.dp, RoundedCornerShape(22.dp)),
                    22.dp
                )
            }

            Column(
                Modifier.fillMaxWidth().glass(RoundedCornerShape(30.dp)).padding(18.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            track.title, fontSize = 21.sp, fontWeight = FontWeight.Bold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        Text(track.artist, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = onFavorite) {
                        Icon(
                            if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            "Favourite",
                            tint = if (isFavorite) Accent else Color.White
                        )
                    }
                }

                Slider(
                    value = shown.coerceIn(0f, duration.toFloat()),
                    onValueChange = { seeking = it },
                    onValueChangeFinished = {
                        seeking?.let { player.seekTo(it.toLong()) }
                        seeking = null
                    },
                    valueRange = 0f..duration.toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color.White,
                        inactiveTrackColor = Color.White.copy(alpha = 0.22f)
                    )
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(formatTime(shown.toLong()), color = Muted, fontSize = 11.sp)
                    Text(formatTime(player.duration), color = Muted, fontSize = 11.sp)
                }

                Row(
                    Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = player::toggleShuffle) {
                        Icon(Icons.Filled.Shuffle, "Shuffle", tint = if (player.shuffle) Accent else Muted)
                    }
                    IconButton(onClick = player::previous) {
                        Icon(Icons.Filled.SkipPrevious, "Previous", Modifier.size(38.dp))
                    }
                    IconButton(
                        onClick = player::toggle,
                        modifier = Modifier.size(72.dp).glass(CircleShape, 0.22f)
                    ) {
                        Icon(
                            if (player.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            "Play or pause",
                            Modifier.size(42.dp)
                        )
                    }
                    IconButton(onClick = player::next) {
                        Icon(Icons.Filled.SkipNext, "Next", Modifier.size(38.dp))
                    }
                    IconButton(onClick = player::cycleRepeat) {
                        Icon(
                            if (player.repeatMode == Player.REPEAT_MODE_ONE) Icons.Filled.RepeatOne
                            else Icons.Filled.Repeat,
                            "Repeat",
                            tint = if (player.repeatMode == Player.REPEAT_MODE_OFF) Muted else Accent
                        )
                    }
                }
            }
        }
    }
}

private fun formatTime(ms: Long): String {
    val seconds = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(seconds / 60, seconds % 60)
}
