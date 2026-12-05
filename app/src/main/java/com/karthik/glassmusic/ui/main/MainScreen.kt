package com.karthik.glassmusic.ui.main

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.karthik.glassmusic.MusicStore
import com.karthik.glassmusic.Track
import com.karthik.glassmusic.player.rememberPlayerState
import com.karthik.glassmusic.scanDeviceMusic
import com.karthik.glassmusic.toTrack
import com.karthik.glassmusic.ui.glass.*
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun MainScreen(onLogout: () -> Unit) {
    val context = LocalContext.current
    val store = remember { MusicStore(context.applicationContext) }
    val online = remember { OnlineState() }
    val player = rememberPlayerState(onTrackStarted = store::addRecent)

    var tab by remember { mutableIntStateOf(0) }
    var showPlayer by remember { mutableStateOf(false) }
    var addTarget by remember { mutableStateOf<Track?>(null) }
    var localTracks by remember { mutableStateOf<List<Track>>(emptyList()) }
    var rescan by remember { mutableIntStateOf(0) }

    val permission = if (Build.VERSION.SDK_INT >= 33) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
        )
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        hasPermission = it
    }
    LaunchedEffect(Unit) { if (!hasPermission) launcher.launch(permission) }

    LaunchedEffect(hasPermission, rescan) {
        if (hasPermission) {
            localTracks = try {
                withContext(Dispatchers.IO) { scanDeviceMusic(context).map { it.toTrack() } }
            } catch (e: SecurityException) {
                emptyList()
            }
        }
    }

    val current = player.current
    val haze = rememberHazeState()

    Box(Modifier.fillMaxSize()) {
        // Everything in here is what the glass panels blur.
        Box(Modifier.fillMaxSize().hazeSource(haze)) {
            GlassBackdrop(current?.artUri)

            Box(Modifier.fillMaxSize().statusBarsPadding()) {
                when (tab) {
                    0 -> HomeScreen(online, store, player, onLogout)
                    1 -> SearchScreen(online, store, player, localTracks) { addTarget = it }
                    else -> LibraryScreen(
                        store = store,
                        player = player,
                        localTracks = localTracks,
                        hasPermission = hasPermission,
                        onRequestPermission = { launcher.launch(permission) },
                        onRefresh = { rescan++ },
                        onAddToPlaylist = { addTarget = it }
                    )
                }
            }
        }

        // Floating mini player and tab bar
        Column(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 8.dp)) {
            player.error?.let {
                Text(
                    "$it (tap to dismiss)",
                    color = Color.White,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .padding(12.dp)
                        .glass(RoundedCornerShape(14.dp))
                        .clickable { player.error = null }
                        .padding(10.dp)
                )
            }
            if (current != null) {
                MiniPlayer(player, current, haze) { showPlayer = true }
                Spacer(Modifier.height(8.dp))
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .frosted(haze, RoundedCornerShape(34.dp))
                    .padding(6.dp)
            ) {
                listOf(
                    "Home" to Icons.Filled.Home,
                    "Search" to Icons.Filled.Search,
                    "Library" to Icons.Filled.LibraryMusic
                ).forEachIndexed { index, (label, icon) ->
                    val tint = if (tab == index) Accent else Muted
                    Column(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(28.dp))
                            .background(
                                if (tab == index) Color.White.copy(alpha = 0.14f) else Color.Transparent
                            )
                            .clickable { tab = index }
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(icon, null, tint = tint)
                        Text(label, color = tint, fontSize = 11.sp)
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showPlayer && current != null,
            enter = slideInVertically { it },
            exit = slideOutVertically { it }
        ) {
            current?.let { track ->
                NowPlayingScreen(
                    player = player,
                    track = track,
                    isFavorite = track.id in store.favoriteIds,
                    onFavorite = { store.toggleFavorite(track) },
                    onAddToPlaylist = { addTarget = track },
                    onClose = { showPlayer = false }
                )
            }
        }

        BackHandler(enabled = showPlayer) { showPlayer = false }
    }

    addTarget?.let { track -> AddToPlaylistDialog(store, track) { addTarget = null } }
}
