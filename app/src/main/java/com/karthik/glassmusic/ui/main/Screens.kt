package com.karthik.glassmusic.ui.main

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.karthik.glassmusic.MusicStore
import com.karthik.glassmusic.Track
import com.karthik.glassmusic.online.SaavnApi
import com.karthik.glassmusic.player.PlayerState
import com.karthik.glassmusic.ui.glass.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay

private val ScreenPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 180.dp)

private val HomeShelves = listOf(
    "Telugu hits" to "latest telugu songs",
    "Hindi hits" to "latest hindi songs",
    "English pop" to "english pop hits"
)

data class Shelf(val title: String, val tracks: List<Track>)

/** Kept above the tabs so switching tabs does not reload everything. */
class OnlineState {
    var shelves by mutableStateOf<List<Shelf>>(emptyList())
    var loadedFrom by mutableStateOf<String?>(null)
    var homeError by mutableStateOf<String?>(null)
    var reload by mutableIntStateOf(0)

    var query by mutableStateOf("")
    var results by mutableStateOf<List<Track>>(emptyList())
    var searching by mutableStateOf(false)
    var searchError by mutableStateOf<String?>(null)
}

@Composable
private fun ScreenTitle(text: String, action: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
        action()
    }
}

@Composable
private fun Section(text: String) {
    Text(text, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp, bottom = 10.dp))
}

@Composable
private fun CardRow(tracks: List<Track>, player: PlayerState) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        itemsIndexed(tracks, key = { _, t -> t.id }) { index, track ->
            Column(
                Modifier
                    .width(150.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { player.play(tracks, index) }
            ) {
                Artwork(track.artUri, Modifier.size(150.dp), 18.dp)
                Text(
                    track.title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 8.dp)
                )
                Text(track.artist, color = Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
fun HomeScreen(
    online: OnlineState,
    store: MusicStore,
    player: PlayerState,
    onLogout: () -> Unit
) {
    LaunchedEffect(store.serverUrl, online.reload) {
        val key = "${store.serverUrl}#${online.reload}"
        if (online.loadedFrom == key) return@LaunchedEffect
        online.homeError = null
        online.shelves = emptyList()
        try {
            online.shelves = coroutineScope {
                HomeShelves.map { (title, query) ->
                    async { Shelf(title, SaavnApi.searchSongs(store.serverUrl, query, 15)) }
                }.map { it.await() }
            }
            online.loadedFrom = key
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            online.homeError = e.message ?: "Could not reach the music server"
        }
    }

    LazyColumn(contentPadding = ScreenPadding, modifier = Modifier.fillMaxSize()) {
        item {
            ScreenTitle("Listen Now") {
                IconButton(onClick = onLogout) { Icon(Icons.AutoMirrored.Filled.Logout, "Log out") }
            }
        }
        if (store.recent.isNotEmpty()) {
            item {
                Section("Recently played")
                CardRow(store.recent, player)
            }
        }
        items(online.shelves, key = { it.title }) { shelf ->
            Section(shelf.title)
            CardRow(shelf.tracks, player)
        }
        if (online.shelves.isEmpty()) {
            item {
                val error = online.homeError
                if (error == null) {
                    LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 24.dp))
                } else {
                    Column(Modifier.padding(top = 20.dp).fillMaxWidth().glass().padding(18.dp)) {
                        Text("Online songs are unavailable", fontWeight = FontWeight.Bold)
                        Text(error, color = Muted, fontSize = 12.sp)
                        Text(
                            "Your phone's songs still work in Library. You can change the server there too.",
                            color = Muted, fontSize = 12.sp
                        )
                        TextButton(onClick = { online.reload++ }) { Text("Try again") }
                    }
                }
            }
        }
    }
}

@Composable
fun SearchScreen(
    online: OnlineState,
    store: MusicStore,
    player: PlayerState,
    localTracks: List<Track>,
    onAddToPlaylist: (Track) -> Unit
) {
    val query = online.query.trim()
    var searchedFor by remember { mutableStateOf("") }

    LaunchedEffect(query, store.serverUrl) {
        online.searchError = null
        if (query.length < 2) {
            online.results = emptyList()
            online.searching = false
            return@LaunchedEffect
        }
        online.searching = true
        delay(450) // wait for typing to pause
        try {
            online.results = SaavnApi.searchSongs(store.serverUrl, query)
            searchedFor = query
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            online.results = emptyList()
            online.searchError = e.message ?: "Search failed"
        }
        online.searching = false
    }

    val onPhone = if (query.isEmpty()) emptyList() else localTracks.filter {
        it.title.contains(query, true) || it.artist.contains(query, true) || it.album.contains(query, true)
    }

    LazyColumn(contentPadding = ScreenPadding, modifier = Modifier.fillMaxSize()) {
        item {
            ScreenTitle("Search")
            TextField(
                value = online.query,
                onValueChange = { online.query = it },
                modifier = Modifier.fillMaxWidth().glass(RoundedCornerShape(18.dp)),
                placeholder = { Text("Songs, artists, albums", color = Muted) },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                trailingIcon = {
                    if (online.query.isNotEmpty()) {
                        IconButton(onClick = { online.query = "" }) { Icon(Icons.Filled.Close, "Clear") }
                    }
                },
                singleLine = true,
                colors = glassFieldColors()
            )
            if (online.searching) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp))
            online.searchError?.let { Text(it, color = Accent, fontSize = 12.sp) }
        }
        if (onPhone.isNotEmpty()) {
            item { Section("On this phone") }
            trackList("phone", onPhone, store, player, onAddToPlaylist)
        }
        if (online.results.isNotEmpty()) {
            item { Section("Online") }
            trackList("online", online.results, store, player, onAddToPlaylist)
        } else if (query.length >= 2 && searchedFor == query && !online.searching && onPhone.isEmpty()) {
            item { Text("No songs found.", color = Muted, modifier = Modifier.padding(top = 20.dp)) }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.trackList(
    keyPrefix: String,
    tracks: List<Track>,
    store: MusicStore,
    player: PlayerState,
    onAddToPlaylist: (Track) -> Unit
) {
    itemsIndexed(tracks, key = { _, t -> "$keyPrefix-${t.id}" }) { index, track ->
        TrackRow(
            track = track,
            isCurrent = player.current?.id == track.id,
            isFavorite = track.id in store.favoriteIds,
            onClick = { player.play(tracks, index) },
            onFavorite = { store.toggleFavorite(track) }
        ) {
            IconButton(onClick = { onAddToPlaylist(track) }) { Icon(Icons.Filled.Add, "Add to playlist", tint = Muted) }
        }
    }
}

@Composable
fun LibraryScreen(
    store: MusicStore,
    player: PlayerState,
    localTracks: List<Track>,
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
    onRefresh: () -> Unit,
    onAddToPlaylist: (Track) -> Unit
) {
    var tab by remember { mutableStateOf("Songs") }
    var openId by remember { mutableStateOf<String?>(null) }
    var showCreate by remember { mutableStateOf(false) }
    var showServer by remember { mutableStateOf(false) }

    val byId = localTracks.associateBy { it.id } + store.onlineTracks
    val favorites = store.favoriteIds.mapNotNull { byId[it] }.sortedBy { it.title.lowercase() }
    val open = store.playlists.find { it.id == openId }

    BackHandler(enabled = open != null) { openId = null }

    if (showCreate) {
        TextDialog("New playlist", "Name", "", "Create", { showCreate = false }) {
            if (it.isNotBlank()) store.createPlaylist(it)
            showCreate = false
        }
    }
    if (showServer) {
        TextDialog("Music server", "Server address", store.serverUrl, "Save", { showServer = false }) {
            store.updateServerUrl(it)
            showServer = false
        }
    }

    LazyColumn(contentPadding = ScreenPadding, modifier = Modifier.fillMaxSize()) {
        if (open != null) {
            val tracks = open.songIds.mapNotNull { byId[it] }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { openId = null }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                    Text(open.name, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    IconButton(onClick = { store.deletePlaylist(open.id); openId = null }) {
                        Icon(Icons.Filled.Delete, "Delete playlist")
                    }
                }
                Button(onClick = { player.play(tracks) }, enabled = tracks.isNotEmpty(), modifier = Modifier.fillMaxWidth()) {
                    Text("Play all")
                }
                if (tracks.isEmpty()) Text("Add songs with the + button next to any song.", color = Muted)
            }
            itemsIndexed(tracks, key = { _, t -> t.id }) { index, track ->
                TrackRow(
                    track = track,
                    isCurrent = player.current?.id == track.id,
                    isFavorite = track.id in store.favoriteIds,
                    onClick = { player.play(tracks, index) },
                    onFavorite = { store.toggleFavorite(track) }
                ) {
                    IconButton(onClick = { store.removeFromPlaylist(open.id, track.id) }) {
                        Icon(Icons.Filled.Close, "Remove", tint = Muted)
                    }
                }
            }
        } else {
            item {
                ScreenTitle("Library") {
                    IconButton(onClick = onRefresh) { Icon(Icons.Filled.Refresh, "Rescan phone") }
                    IconButton(onClick = { showServer = true }) { Icon(Icons.Filled.Settings, "Music server") }
                }
                Row(Modifier.fillMaxWidth().glass(RoundedCornerShape(18.dp)).padding(4.dp)) {
                    listOf("Songs", "Favourites", "Playlists").forEach { name ->
                        Box(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .then(if (tab == name) Modifier.glass(RoundedCornerShape(14.dp), 0.22f) else Modifier)
                                .clickable { tab = name }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) { Text(name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            when (tab) {
                "Songs" -> {
                    if (!hasPermission) {
                        item { Button(onClick = onRequestPermission) { Text("Allow access to your music") } }
                    } else if (localTracks.isEmpty()) {
                        item { Text("No music found on your phone.", color = Muted) }
                    }
                    trackList("songs", localTracks, store, player, onAddToPlaylist)
                }
                "Favourites" -> {
                    if (favorites.isEmpty()) item { Text("Tap the heart on a song to save it here.", color = Muted) }
                    trackList("fav", favorites, store, player, onAddToPlaylist)
                }
                else -> {
                    item { TextButton(onClick = { showCreate = true }) { Text("+ New playlist") } }
                    items(store.playlists, key = { it.id }) { playlist ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 5.dp)
                                .glass(RoundedCornerShape(18.dp))
                                .clickable { openId = playlist.id }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Artwork(playlist.songIds.firstNotNullOfOrNull { byId[it]?.artUri }, Modifier.size(56.dp))
                            Spacer(Modifier.width(14.dp))
                            Column {
                                Text(playlist.name, fontWeight = FontWeight.SemiBold)
                                Text("${playlist.songIds.size} songs", color = Muted, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}
