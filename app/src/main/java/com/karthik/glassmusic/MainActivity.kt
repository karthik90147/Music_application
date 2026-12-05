package com.karthik.glassmusic

import android.Manifest
import android.content.ComponentName
import android.content.ContentUris
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.viewmodel.compose.viewModel
import com.karthik.glassmusic.ui.auth.AuthScreen
import com.karthik.glassmusic.ui.auth.AuthViewModel
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import android.app.Activity
import com.karthik.glassmusic.data.spotify.SpotifyRemoteManager
import com.karthik.glassmusic.ui.spotify.SpotifyConnectScreen

private val Background = Color(0xFF090A10)
private val White = Color.White
private val Muted = Color(0xFFAAA9B8)
private val Purple = Color(0xFFC2ACFF)

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            MaterialTheme {
                val authViewModel: AuthViewModel = viewModel()
                val isAuthenticated by authViewModel.isAuthenticated.collectAsState()
                val isLoading by authViewModel.isLoading.collectAsState()
                val authError by authViewModel.errorMessage.collectAsState()

                if (isAuthenticated) {
                    GlassMusicBackgroundPlayer(

                        onLogout = { authViewModel.logout() }

                    )
                } else {
                    AuthScreen(
                        onLogin = { email, password ->
                            authViewModel.login(email, password)
                        },
                        onRegister = { name, email, password ->
                            authViewModel.register(name, email, password)
                        },
                        isLoading = isLoading,
                        errorMessage = authError
                    )
                }
            }
        }
    }
}

fun formatPlaybackTime(milliseconds: Long): String {
    val seconds = (milliseconds / 1000).coerceAtLeast(0)
    return "%d:%02d".format(seconds / 60, seconds % 60)
}

@Composable
fun GlassMusicBackgroundPlayer(onLogout: () -> Unit = {}) {


    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // Spotify connection
    val activity = context as? Activity

    val spotifyManager = remember(activity) {
        activity?.let { SpotifyRemoteManager(it) }
    }

    var spotifyConnected by remember {
        mutableStateOf(false)
    }

    var spotifyError by remember {
        mutableStateOf<String?>(null)
    }

    DisposableEffect(spotifyManager) {
        onDispose {
            spotifyManager?.disconnect()
        }
    }

    var controller by remember {
        mutableStateOf<MediaController?>(null)
    }

    var isPlaying by remember { mutableStateOf(false) }
    var currentTitle by remember { mutableStateOf("Choose your music") }
    var currentArtist by remember { mutableStateOf("Your music collection") }

    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var currentIndex by remember { mutableIntStateOf(-1) }
    var currentSongId by remember { mutableStateOf<Long?>(null) }

    var songs by remember {
        mutableStateOf<List<LocalSong>>(emptyList())
    }

    var isScanning by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Favourites
    var favoriteIds by remember {
        mutableStateOf<Set<Long>>(emptySet())
    }

    // Library tabs
    var selectedTab by remember { mutableStateOf("All Songs") }
    var searchQuery by remember { mutableStateOf("") }

    // Playlist storage
    val playlistStorage = remember {
        PlaylistStorage(context)
    }

    var playlists by remember {
        mutableStateOf<List<MusicPlaylist>>(emptyList())
    }

    var selectedPlaylistId by remember {
        mutableStateOf<String?>(null)
    }

    // Dialog states
    var showCreatePlaylistDialog by remember {
        mutableStateOf(false)
    }

    var showAddSongsDialog by remember {
        mutableStateOf(false)
    }

    var newPlaylistName by remember {
        mutableStateOf("")
    }

    var selectedSongIds by remember {
        mutableStateOf<Set<Long>>(emptySet())
    }

    // Preferences for favourites
    val preferences = remember {
        context.getSharedPreferences(
            "glassmusic_preferences",
            android.content.Context.MODE_PRIVATE
        )
    }

    // Load saved data
    LaunchedEffect(Unit) {

        favoriteIds = preferences
            .getStringSet("favorite_songs", emptySet())
            ?.mapNotNull { it.toLongOrNull() }
            ?.toSet()
            ?: emptySet()

        playlists = playlistStorage.loadPlaylists()
    }

    fun savePlaylists(updated: List<MusicPlaylist>) {
        playlists = updated
        playlistStorage.savePlaylists(updated)
    }

    fun toggleFavorite(song: LocalSong) {

        val updated = favoriteIds.toMutableSet()

        if (song.id in updated) {
            updated.remove(song.id)
        } else {
            updated.add(song.id)
        }

        favoriteIds = updated

        preferences.edit()
            .putStringSet(
                "favorite_songs",
                updated.map { it.toString() }.toSet()
            )
            .apply()
    }

    // Create playlist
    fun createPlaylist() {

        val name = newPlaylistName.trim()

        if (name.isEmpty()) return

        val playlist = MusicPlaylist(
            id = UUID.randomUUID().toString(),
            name = name,
            songIds = emptyList()
        )

        savePlaylists(playlists + playlist)

        selectedPlaylistId = playlist.id
        selectedTab = "Playlists"
        newPlaylistName = ""
        showCreatePlaylistDialog = false
    }

    // Add selected songs to playlist
    fun addSongsToPlaylist(playlistId: String) {

        val updated = playlists.map { playlist ->

            if (playlist.id == playlistId) {
                playlist.copy(
                    songIds = (playlist.songIds + selectedSongIds.toList())
                        .distinct()
                )
            } else {
                playlist
            }
        }

        savePlaylists(updated)
        selectedSongIds = emptySet()
        showAddSongsDialog = false
    }

    // Remove song from playlist
    fun removeSongFromPlaylist(
        playlistId: String,
        songId: Long
    ) {

        val updated = playlists.map { playlist ->

            if (playlist.id == playlistId) {
                playlist.copy(
                    songIds = playlist.songIds.filter { it != songId }
                )
            } else {
                playlist
            }
        }

        savePlaylists(updated)
    }

    // Delete playlist
    fun deletePlaylist(playlistId: String) {

        savePlaylists(
            playlists.filter { it.id != playlistId }
        )

        if (selectedPlaylistId == playlistId) {
            selectedPlaylistId = null
        }
    }

    // Connect to background player
    DisposableEffect(context) {

        val token = SessionToken(
            context,
            ComponentName(context, GlassMusicService::class.java)
        )

        val future: ListenableFuture<MediaController> =
            MediaController.Builder(context, token).buildAsync()

        future.addListener(
            {
                try {
                    controller = future.get()
                } catch (error: Exception) {
                    errorMessage =
                        error.message ?: "Unable to connect to player service"
                }
            },
            ContextCompat.getMainExecutor(context)
        )

        onDispose {
            controller = null
            MediaController.releaseFuture(future)
        }
    }

    // Player events

// Player events
    DisposableEffect(controller) {

        val player = controller

        if (player == null) {
            onDispose { }
        } else {

            // Read the song that is already playing
            fun updateCurrentSong(mediaItem: MediaItem?) {

                currentTitle =
                    mediaItem?.mediaMetadata?.title?.toString()
                        ?: "Choose your music"

                currentArtist =
                    mediaItem?.mediaMetadata?.artist?.toString()
                        ?: "Your music collection"

                currentIndex = player.currentMediaItemIndex
                currentSongId = mediaItem?.mediaId?.toLongOrNull()

                position = player.currentPosition.coerceAtLeast(0L)
                duration = player.duration.coerceAtLeast(0L)
                isPlaying = player.isPlaying
            }

            val listener = object : Player.Listener {

                override fun onIsPlayingChanged(playing: Boolean) {
                    isPlaying = playing
                }

                override fun onMediaItemTransition(
                    mediaItem: MediaItem?,
                    reason: Int
                ) {
                    updateCurrentSong(mediaItem)
                }

                override fun onPlaybackStateChanged(state: Int) {
                    duration = player.duration.coerceAtLeast(0L)
                }

                override fun onPlayerError(
                    error: androidx.media3.common.PlaybackException
                ) {
                    errorMessage = error.message ?: "Playback error"
                }
            }

            player.addListener(listener)

            // IMPORTANT: Sync immediately when the app reconnects
            updateCurrentSong(player.currentMediaItem)

            onDispose {
                player.removeListener(listener)
            }
        }
    }


    // Playback progress
    LaunchedEffect(controller, isPlaying) {
        while (true) {
            controller?.let {
                position = it.currentPosition.coerceAtLeast(0L)
                duration = it.duration.coerceAtLeast(0L)
            }
            delay(500)
        }
    }

    // Permissions
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                if (Build.VERSION.SDK_INT >= 33) {
                    Manifest.permission.READ_MEDIA_AUDIO
                } else {
                    Manifest.permission.READ_EXTERNAL_STORAGE
                }
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->

            hasPermission = granted

            if (!granted) {
                errorMessage = "Music permission is required."
            }
        }

    LaunchedEffect(Unit) {
        if (!hasPermission) {
            permissionLauncher.launch(
                if (Build.VERSION.SDK_INT >= 33) {
                    Manifest.permission.READ_MEDIA_AUDIO
                } else {
                    Manifest.permission.READ_EXTERNAL_STORAGE
                }
            )
        }
    }

    // Scan device music
    LaunchedEffect(hasPermission) {

        if (hasPermission) {

            isScanning = true

            try {
                songs = withContext(Dispatchers.IO) {
                    scanDeviceMusic(context)
                }

                if (songs.isEmpty()) {
                    errorMessage = "No music found on your phone."
                } else {
                    errorMessage = null
                }

            } catch (error: Exception) {
                errorMessage = error.message ?: "Music scan failed."
            } finally {
                isScanning = false
            }
        }
    }

    suspend fun refreshLibrary() {

        if (!hasPermission) return

        isScanning = true

        try {
            songs = withContext(Dispatchers.IO) {
                scanDeviceMusic(context)
            }

            errorMessage = if (songs.isEmpty()) {
                "No music found on your phone."
            } else {
                null
            }

        } catch (error: Exception) {
            errorMessage = error.message ?: "Music scan failed."
        } finally {
            isScanning = false
        }
    }

    // Play a list of songs

    fun playSongs(
        songList: List<LocalSong>,
        startIndex: Int = 0
    ) {
        val player = controller ?: run {
            errorMessage = "Player is connecting. Try again."
            return
        }

        if (songList.isEmpty()) {
            errorMessage = "No songs available."
            return
        }

        val mediaItems = songList.map { song ->
            MediaItem.Builder()
                .setMediaId(song.id.toString())
                .setUri(song.uri)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(song.title)
                        .setArtist(song.artist)
                        .setAlbumTitle(song.album)
                        .build()
                )
                .build()
        }

        errorMessage = null

        player.setMediaItems(
            mediaItems,
            startIndex.coerceIn(0, mediaItems.lastIndex),
            0L
        )
        player.prepare()
        player.play()
    }

    fun playSong(
        song: LocalSong,
        queue: List<LocalSong>
    ) {
        val index = queue.indexOfFirst { it.id == song.id }

        if (index >= 0) {
            playSongs(queue, index)
        }
    }

    val selectedPlaylist = playlists.find {
        it.id == selectedPlaylistId
    }

    val playlistSongs = selectedPlaylist?.songIds
        ?.mapNotNull { id -> songs.find { it.id == id } }
        ?: emptyList()

    // Search filters for the current library tab.
    val searchFilteredSongs = songs.filter { song ->
        searchQuery.isBlank() ||
                song.title.contains(searchQuery, ignoreCase = true) ||
                song.artist.contains(searchQuery, ignoreCase = true) ||
                song.album.contains(searchQuery, ignoreCase = true)
    }

    val filteredFavoriteSongs = searchFilteredSongs.filter {
        it.id in favoriteIds
    }

    val filteredPlaylists = playlists.filter {
        it.name.contains(searchQuery, ignoreCase = true)
    }

    val filteredPlaylistSongs = playlistSongs.filter { song ->
        searchQuery.isBlank() ||
                song.title.contains(searchQuery, ignoreCase = true) ||
                song.artist.contains(searchQuery, ignoreCase = true) ||
                song.album.contains(searchQuery, ignoreCase = true)
    }

    // CREATE PLAYLIST DIALOG
    if (showCreatePlaylistDialog) {

        AlertDialog(
            onDismissRequest = {
                showCreatePlaylistDialog = false
            },
            title = {
                Text("Create Playlist")
            },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    label = { Text("Playlist name") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { createPlaylist() },
                    enabled = newPlaylistName.isNotBlank()
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showCreatePlaylistDialog = false
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    // ADD SONGS DIALOG
    if (showAddSongsDialog && selectedPlaylist != null) {

        AlertDialog(
            onDismissRequest = {
                showAddSongsDialog = false
            },
            title = {
                Text("Add songs")
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 400.dp)
                ) {

                    LazyColumn {

                        itemsIndexed(songs) { _, song ->

                            val alreadyAdded =
                                song.id in selectedPlaylist.songIds

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {

                                Checkbox(
                                    checked = alreadyAdded ||
                                            song.id in selectedSongIds,
                                    enabled = !alreadyAdded,
                                    onCheckedChange = { checked ->

                                        selectedSongIds =
                                            if (checked) {
                                                selectedSongIds + song.id
                                            } else {
                                                selectedSongIds - song.id
                                            }
                                    }
                                )

                                Column {
                                    Text(
                                        song.title,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    Text(
                                        song.artist,
                                        color = Muted,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        addSongsToPlaylist(selectedPlaylist.id)
                    }
                ) {
                    Text("Add selected")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        selectedSongIds = emptySet()
                        showAddSongsDialog = false
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    // MAIN UI
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
            .background(
                Brush.radialGradient(
                    listOf(
                        Color(0xFF443065),
                        Color.Transparent
                    ),
                    radius = 950f
                )
            )
            .padding(20.dp)
    ) {

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "GLASSMUSIC",
                color = Purple,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 3.sp
            )

            TextButton(onClick = onLogout) {
                Text("Logout", color = Purple)
            }
        }

        Text(
            "Your Music",
            color = White,
            fontSize = 29.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(12.dp))

        // NOW PLAYING ARTWORK
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.75f)
                .clip(RoundedCornerShape(25.dp))
                .background(Color(0xFF292442))
                .border(
                    1.dp,
                    Color.White.copy(alpha = 0.18f),
                    RoundedCornerShape(25.dp)
                ),
            contentAlignment = Alignment.Center
        ) {

            val currentSong = songs.find { it.id == currentSongId }

            if (currentSong != null) {
                AlbumArtwork(
                    albumId = currentSong.albumId,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    "♫",
                    color = White,
                    fontSize = 105.sp
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Text(
            "NOW PLAYING",
            color = Purple,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp
        )

        Text(
            currentTitle,
            color = White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Text(
            currentArtist,
            color = Muted,
            fontSize = 12.sp
        )

        Slider(
            value = position.coerceIn(
                0L,
                duration.coerceAtLeast(1L)
            ).toFloat(),
            onValueChange = {
                position = it.toLong()
            },
            onValueChangeFinished = {
                controller?.seekTo(position)
            },
            valueRange = 0f..duration.coerceAtLeast(1L).toFloat(),
            enabled = controller != null && duration > 0,
            colors = SliderDefaults.colors(
                thumbColor = Purple,
                activeTrackColor = Purple,
                inactiveTrackColor = Color(0xFF393347)
            )
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(formatPlaybackTime(position), color = Muted, fontSize = 11.sp)
            Text(formatPlaybackTime(duration), color = Muted, fontSize = 11.sp)
        }

        // PLAYER CONTROLS
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {

            Text(
                "⏮",
                color = White,
                fontSize = 28.sp,
                modifier = Modifier
                    .clickable {
                        controller?.let {
                            if (it.hasPreviousMediaItem()) {
                                it.seekToPreviousMediaItem()
                            }
                        }
                    }
                    .padding(14.dp)
            )

            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(Purple, Color(0xFF7854B5))
                        )
                    )
                    .clickable {
                        controller?.let {
                            if (it.isPlaying) it.pause()
                            else if (it.mediaItemCount > 0) it.play()
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (isPlaying) "Ⅱ" else "▶",
                    color = White,
                    fontSize = 25.sp
                )
            }

            Text(
                "⏭",
                color = White,
                fontSize = 28.sp,
                modifier = Modifier
                    .clickable {
                        controller?.let {
                            if (it.hasNextMediaItem()) {
                                it.seekToNextMediaItem()
                            }
                        }
                    }
                    .padding(14.dp)
            )
        }

        Spacer(Modifier.height(12.dp))

        // THREE TABS
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(15.dp))
                .background(Color.White.copy(alpha = 0.06f))
                .padding(4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {

            listOf("All Songs", "Favourites", "Playlists", "Spotify").forEach { tab ->

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (selectedTab == tab) {
                                Color(0xFF7655AC)
                            } else {
                                Color.Transparent
                            }
                        )
                        .clickable {
                            selectedTab = tab
                            selectedPlaylistId = null
                        }
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        tab,
                        color = White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // SEARCH BAR
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = {
                Text(
                    "Search songs, artists, albums...",
                    color = Muted,
                    fontSize = 13.sp
                )
            },
            leadingIcon = {
                Text("⌕", color = Purple, fontSize = 25.sp)
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    Text(
                        "✕",
                        color = Muted,
                        modifier = Modifier
                            .clickable { searchQuery = "" }
                            .padding(10.dp)
                    )
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Purple,
                unfocusedBorderColor = Color.White.copy(alpha = 0.15f),
                focusedTextColor = White,
                unfocusedTextColor = White,
                cursorColor = Purple
            )
        )

        Spacer(Modifier.height(12.dp))

        if (errorMessage != null) {
            Text(
                errorMessage!!,
                color = Color(0xFFFF8B8B),
                fontSize = 11.sp
            )
        }

        // ALL SONGS TAB
        // SPOTIFY TAB
        if (selectedTab == "Spotify") {

            SpotifyConnectScreen(
                connected = spotifyConnected,
                errorMessage = spotifyError,

                onConnect = {
                    spotifyError = null

                    val manager = spotifyManager

                    if (manager == null) {
                        spotifyError = "Unable to access Android Activity"
                    } else {
                        manager.connect(
                            onConnected = {
                                spotifyConnected = true
                                spotifyError = null
                            },
                            onError = { error ->
                                spotifyConnected = false
                                spotifyError = error.message
                                    ?: "Spotify connection failed"
                            }
                        )
                    }
                },

                onDisconnect = {
                    spotifyManager?.disconnect()
                    spotifyConnected = false
                    spotifyError = null
                }
            )

        } else if (selectedTab == "All Songs") {

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "${searchFilteredSongs.size} songs",
                    color = Muted,
                    fontSize = 12.sp
                )

                Text(
                    "↻ Refresh",
                    color = Purple,
                    fontSize = 12.sp,
                    modifier = Modifier.clickable {
                        scope.launch { refreshLibrary() }
                    }
                )
            }

            if (isScanning) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = Purple
                )
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                itemsIndexed(
                    searchFilteredSongs,
                    key = { _, song -> song.id }
                ) { _, song ->

                    SongRow(
                        song = song,
                        isFavorite = song.id in favoriteIds,
                        isCurrent = currentSongId == song.id,
                        isPlaying = isPlaying,
                        onClick = { playSong(song, songs) },
                        onFavoriteClick = { toggleFavorite(song) },
                        showRemove = false
                    )
                }
            }
        }

        // FAVOURITES TAB
        else if (selectedTab == "Favourites") {

            Text(
                "${filteredFavoriteSongs.size} favourite songs",
                color = Muted,
                fontSize = 12.sp
            )

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                itemsIndexed(
                    filteredFavoriteSongs,
                    key = { _, song -> song.id }
                ) { _, song ->

                    SongRow(
                        song = song,
                        isFavorite = true,
                        isCurrent = currentSongId == song.id,
                        isPlaying = isPlaying,
                        onClick = { playSong(song, filteredFavoriteSongs) },
                        onFavoriteClick = { toggleFavorite(song) },
                        showRemove = false
                    )
                }
            }
        }

        // PLAYLISTS TAB
        else if (selectedTab == "Playlists") {

            if (selectedPlaylist == null) {

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {

                    Text(
                        "My Playlists",
                        color = White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )

                    TextButton(
                        onClick = {
                            newPlaylistName = ""
                            showCreatePlaylistDialog = true
                        }
                    ) {
                        Text(
                            "+ Create",
                            color = Purple
                        )
                    }
                }

                if (playlists.isEmpty()) {

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                "♫",
                                color = Purple,
                                fontSize = 55.sp
                            )

                            Text(
                                "No playlists yet",
                                color = White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )

                            Text(
                                "Create your first playlist",
                                color = Muted,
                                fontSize = 12.sp
                            )
                        }
                    }

                } else {

                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {

                        itemsIndexed(
                            filteredPlaylists,
                            key = { _, playlist -> playlist.id }
                        ) { _, playlist ->

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedPlaylistId = playlist.id
                                    }
                                    .padding(vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {

                                Box(
                                    modifier = Modifier
                                        .size(55.dp)
                                        .clip(RoundedCornerShape(13.dp))
                                        .background(
                                            Brush.linearGradient(
                                                listOf(
                                                    Color(0xFF7655AC),
                                                    Color(0xFF292442)
                                                )
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        "♫",
                                        color = White,
                                        fontSize = 27.sp
                                    )
                                }

                                Spacer(Modifier.width(13.dp))

                                Column(
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        playlist.name,
                                        color = White,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )

                                    Text(
                                        "${playlist.songIds.size} songs",
                                        color = Muted,
                                        fontSize = 11.sp
                                    )
                                }

                                Text(
                                    "›",
                                    color = Purple,
                                    fontSize = 27.sp
                                )
                            }

                            HorizontalDivider(
                                color = Color.White.copy(alpha = 0.07f)
                            )
                        }
                    }
                }

            } else {

                // INDIVIDUAL PLAYLIST VIEW
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {

                    Text(
                        "‹ Back",
                        color = Purple,
                        modifier = Modifier.clickable {
                            selectedPlaylistId = null
                        }
                    )

                    Spacer(Modifier.width(15.dp))

                    Text(
                        selectedPlaylist.name,
                        color = White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {

                    Text(
                        "${filteredPlaylistSongs.size} songs",
                        color = Muted,
                        fontSize = 12.sp
                    )

                    Row {
                        TextButton(
                            onClick = {
                                selectedSongIds = emptySet()
                                showAddSongsDialog = true
                            }
                        ) {
                            Text("+ Add Songs", color = Purple)
                        }

                        TextButton(
                            onClick = {
                                deletePlaylist(selectedPlaylist.id)
                            }
                        ) {
                            Text("Delete", color = Color(0xFFFF8B8B))
                        }
                    }
                }

                Button(
                    onClick = {
                        playSongs(playlistSongs)
                    },
                    enabled = playlistSongs.isNotEmpty(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF7655AC)
                    )
                ) {
                    Text("▶  Play Playlist")
                }

                if (playlistSongs.isEmpty()) {

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "This playlist is empty.\nAdd some songs to get started.",
                            color = Muted
                        )
                    }

                } else {

                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {

                        itemsIndexed(
                            filteredPlaylistSongs,
                            key = { _, song -> song.id }
                        ) { _, song ->

                            SongRow(
                                song = song,
                                isFavorite = song.id in favoriteIds,
                                isCurrent = currentSongId == song.id,
                                isPlaying = isPlaying,
                                onClick = { playSong(song, playlistSongs) },
                                onFavoriteClick = { toggleFavorite(song) },
                                showRemove = true,
                                onRemove = {
                                    removeSongFromPlaylist(
                                        selectedPlaylist.id,
                                        song.id
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

// REUSABLE SONG ROW
@Composable
fun SongRow(
    song: LocalSong,
    isFavorite: Boolean,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onFavoriteClick: () -> Unit,
    showRemove: Boolean,
    onRemove: () -> Unit = {}
) {

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {

        AlbumArtwork(
            albumId = song.albumId,
            modifier = Modifier
                .size(43.dp)
                .clip(RoundedCornerShape(11.dp))
        )

        Spacer(Modifier.width(11.dp))

        Column(
            modifier = Modifier.weight(1f)
        ) {

            Text(
                song.title,
                color = if (isCurrent) Purple else White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                "${song.artist} • ${song.album}",
                color = Muted,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Text(
            if (isFavorite) "♥" else "♡",
            color = if (isFavorite) Purple else Muted,
            fontSize = 21.sp,
            modifier = Modifier
                .clickable(onClick = onFavoriteClick)
                .padding(horizontal = 9.dp)
        )

        if (showRemove) {
            Text(
                "×",
                color = Color(0xFFFF8B8B),
                fontSize = 22.sp,
                modifier = Modifier
                    .clickable(onClick = onRemove)
                    .padding(horizontal = 5.dp)
            )
        } else if (isCurrent && isPlaying) {
            Text(
                "♫",
                color = Purple,
                fontSize = 16.sp
            )
        }
    }

    HorizontalDivider(
        color = Color.White.copy(alpha = 0.07f)
    )
}

// ALBUM ARTWORK
@Composable
fun AlbumArtwork(
    albumId: Long,
    modifier: Modifier = Modifier
) {

    val context = LocalContext.current

    val artworkUri = remember(albumId) {
        if (albumId > 0) {
            ContentUris.withAppendedId(
                Uri.parse("content://media/external/audio/albumart"),
                albumId
            )
        } else {
            null
        }
    }

    val bitmap = produceState<Bitmap?>(
        initialValue = null,
        artworkUri
    ) {

        value = withContext(Dispatchers.IO) {
            try {
                artworkUri?.let { uri ->
                    context.contentResolver
                        .openInputStream(uri)
                        ?.use {
                            BitmapFactory.decodeStream(it)
                        }
                }
            } catch (_: Exception) {
                null
            }
        }
    }

    if (bitmap.value != null) {

        Image(
            bitmap = bitmap.value!!.asImageBitmap(),
            contentDescription = "Album artwork",
            modifier = modifier,
            contentScale = ContentScale.Crop
        )

    } else {

        Box(
            modifier = modifier.background(
                Brush.linearGradient(
                    listOf(
                        Color(0xFF7854A7),
                        Color(0xFF292442)
                    )
                )
            ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "♫",
                color = White,
                fontSize = 35.sp
            )
        }
    }
}
