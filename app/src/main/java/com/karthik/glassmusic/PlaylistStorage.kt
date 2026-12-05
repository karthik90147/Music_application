
package com.karthik.glassmusic

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class MusicPlaylist(
    val id: String,
    val name: String,
    val songIds: List<String>
)

class PlaylistStorage(context: Context) {

    private val preferences = context.getSharedPreferences(
        "glassmusic_playlists",
        Context.MODE_PRIVATE
    )

    fun loadPlaylists(): List<MusicPlaylist> {
        val json = preferences.getString("playlists", "[]")
            ?: "[]"

        return try {
            val array = JSONArray(json)

            (0 until array.length()).map { index ->
                val item = array.getJSONObject(index)
                val songArray = item.getJSONArray("songIds")

                MusicPlaylist(
                    id = item.getString("id"),
                    name = item.getString("name"),
                    songIds = (0 until songArray.length()).map {
                        songArray.getString(it)
                    }
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun savePlaylists(playlists: List<MusicPlaylist>) {
        val array = JSONArray()

        playlists.forEach { playlist ->
            val songArray = JSONArray()

            playlist.songIds.forEach { songArray.put(it) }

            val item = JSONObject().apply {
                put("id", playlist.id)
                put("name", playlist.name)
                put("songIds", songArray)
            }

            array.put(item)
        }

        preferences.edit()
            .putString("playlists", array.toString())
            .apply()
    }
}
