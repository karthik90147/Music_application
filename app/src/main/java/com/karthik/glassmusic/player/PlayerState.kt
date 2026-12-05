package com.karthik.glassmusic.player

import android.content.ComponentName
import android.net.Uri
import android.os.Bundle
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.karthik.glassmusic.GlassMusicService
import com.karthik.glassmusic.Track
import kotlinx.coroutines.delay

/** What the UI needs to know about the background player. */
class PlayerState {
    var controller by mutableStateOf<MediaController?>(null)
    var current by mutableStateOf<Track?>(null)
    var isPlaying by mutableStateOf(false)
    var position by mutableLongStateOf(0L)
    var duration by mutableLongStateOf(0L)
    var shuffle by mutableStateOf(false)
    var repeatMode by mutableIntStateOf(Player.REPEAT_MODE_OFF)
    var error by mutableStateOf<String?>(null)

    fun play(queue: List<Track>, index: Int = 0) {
        val player = controller ?: run {
            error = "Player is connecting. Try again."
            return
        }
        if (queue.isEmpty()) return
        error = null
        player.setMediaItems(queue.map { it.toMediaItem() }, index.coerceIn(0, queue.lastIndex), 0L)
        player.prepare()
        player.play()
    }

    fun toggle() {
        val player = controller ?: return
        if (player.isPlaying) {
            player.pause()
        } else if (player.mediaItemCount > 0) {
            player.prepare()
            player.play()
        }
    }

    fun next() { controller?.seekToNext() }

    // Used by swiping: always changes song, unlike previous(), which may restart it.
    fun hasNext(): Boolean = controller?.hasNextMediaItem() == true
    fun hasPrevious(): Boolean = controller?.hasPreviousMediaItem() == true
    fun skipForward() { controller?.let { it.seekToNextMediaItem(); it.play() } }
    fun skipBack() { controller?.let { it.seekToPreviousMediaItem(); it.play() } }
    fun previous() { controller?.seekToPrevious() }
    fun seekTo(ms: Long) { controller?.seekTo(ms); position = ms }
    fun toggleShuffle() { controller?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled } }

    fun cycleRepeat() {
        controller?.let {
            it.repeatMode = when (it.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
        }
    }

    fun sync(player: Player) {
        current = player.currentMediaItem?.toTrack()
        isPlaying = player.isPlaying
        shuffle = player.shuffleModeEnabled
        repeatMode = player.repeatMode
        position = player.currentPosition.coerceAtLeast(0L)
        duration = player.duration.coerceAtLeast(0L)
    }
}

private fun Track.toMediaItem(): MediaItem = MediaItem.Builder()
    .setMediaId(id)
    .setUri(uri)
    .setMediaMetadata(
        MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setArtworkUri(artUri?.let { Uri.parse(it) })
            // The controller cannot read the stream address back, so keep a copy.
            .setExtras(Bundle().apply { putString("uri", uri) })
            .build()
    )
    .build()

private fun MediaItem.toTrack() = Track(
    id = mediaId,
    title = mediaMetadata.title?.toString().orEmpty(),
    artist = mediaMetadata.artist?.toString().orEmpty(),
    album = mediaMetadata.albumTitle?.toString().orEmpty(),
    artUri = mediaMetadata.artworkUri?.toString(),
    uri = mediaMetadata.extras?.getString("uri").orEmpty()
)

@Composable
fun rememberPlayerState(onTrackStarted: (Track) -> Unit): PlayerState {
    val context = LocalContext.current
    val state = remember { PlayerState() }
    val onStarted by rememberUpdatedState(onTrackStarted)

    DisposableEffect(context) {
        val token = SessionToken(context, ComponentName(context, GlassMusicService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        var released = false

        val listener = object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                state.sync(player)
                if (events.contains(Player.EVENT_MEDIA_ITEM_TRANSITION)) {
                    // Keep the original stream address for "Recently played".
                    state.current?.takeIf { it.uri.isNotBlank() }?.let(onStarted)
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                state.error = error.message ?: "Playback error"
            }
        }

        future.addListener(
            {
                if (!released) {
                    try {
                        val player = future.get()
                        player.addListener(listener)
                        state.controller = player
                        state.sync(player)
                    } catch (e: Exception) {
                        state.error = e.message ?: "Unable to connect to the player"
                    }
                }
            },
            ContextCompat.getMainExecutor(context)
        )

        onDispose {
            released = true
            state.controller?.removeListener(listener)
            state.controller = null
            MediaController.releaseFuture(future)
        }
    }

    LaunchedEffect(state.controller, state.isPlaying) {
        while (state.isPlaying) {
            state.controller?.let {
                state.position = it.currentPosition.coerceAtLeast(0L)
                state.duration = it.duration.coerceAtLeast(0L)
            }
            delay(500)
        }
    }

    return state
}
