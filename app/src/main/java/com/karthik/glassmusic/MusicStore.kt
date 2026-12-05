package com.karthik.glassmusic

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.karthik.glassmusic.online.SaavnApi
import org.json.JSONArray
import java.util.UUID

/** Favourites, playlists, recently played and settings, saved on the phone. */
class MusicStore(context: Context) {

    private val prefs = context.getSharedPreferences("glassmusic_preferences", Context.MODE_PRIVATE)
    private val playlistStorage = PlaylistStorage(context)

    var favoriteIds by mutableStateOf(
        prefs.getStringSet("favorite_songs", emptySet()).orEmpty().toSet()
    )
        private set

    var playlists by mutableStateOf(playlistStorage.loadPlaylists())
        private set

    /** Details of online songs, so they can be shown again later. */
    var onlineTracks by mutableStateOf(loadTracks("online_tracks").associateBy { it.id })
        private set

    var recent by mutableStateOf(loadTracks("recent_tracks"))
        private set

    var serverUrl by mutableStateOf(
        prefs.getString("server_url", null) ?: SaavnApi.DEFAULT_BASE_URL
    )
        private set

    fun updateServerUrl(url: String) {
        serverUrl = url.trim().ifBlank { SaavnApi.DEFAULT_BASE_URL }
        prefs.edit().putString("server_url", serverUrl).apply()
    }

    fun toggleFavorite(track: Track) {
        remember(track)
        favoriteIds = if (track.id in favoriteIds) favoriteIds - track.id else favoriteIds + track.id
        prefs.edit().putStringSet("favorite_songs", favoriteIds).apply()
    }

    fun addRecent(track: Track) {
        recent = (listOf(track) + recent.filter { it.id != track.id }).take(15)
        saveTracks("recent_tracks", recent)
    }

    fun createPlaylist(name: String, first: Track? = null) {
        first?.let { remember(it) }
        save(playlists + MusicPlaylist(UUID.randomUUID().toString(), name.trim(), listOfNotNull(first?.id)))
    }

    fun addToPlaylist(playlistId: String, track: Track) {
        remember(track)
        save(playlists.map {
            if (it.id == playlistId) it.copy(songIds = (it.songIds + track.id).distinct()) else it
        })
    }

    fun removeFromPlaylist(playlistId: String, trackId: String) {
        save(playlists.map {
            if (it.id == playlistId) it.copy(songIds = it.songIds - trackId) else it
        })
    }

    fun deletePlaylist(playlistId: String) = save(playlists.filter { it.id != playlistId })

    private fun save(updated: List<MusicPlaylist>) {
        playlists = updated
        playlistStorage.savePlaylists(updated)
    }

    private fun remember(track: Track) {
        if (!track.isOnline) return
        onlineTracks = onlineTracks + (track.id to track)
        saveTracks("online_tracks", onlineTracks.values.toList())
    }

    private fun loadTracks(key: String): List<Track> = try {
        val array = JSONArray(prefs.getString(key, "[]"))
        (0 until array.length()).map { Track.fromJson(array.getJSONObject(it)) }
    } catch (_: Exception) {
        emptyList()
    }

    private fun saveTracks(key: String, tracks: List<Track>) {
        val array = JSONArray()
        tracks.forEach { array.put(it.toJson()) }
        prefs.edit().putString(key, array.toString()).apply()
    }
}
