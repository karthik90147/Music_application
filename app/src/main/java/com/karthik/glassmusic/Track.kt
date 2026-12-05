package com.karthik.glassmusic

import org.json.JSONObject

/** One song, either from the phone or from the online API. */
data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val artUri: String?,
    val uri: String,
    val durationMs: Long = 0L
) {
    val isOnline: Boolean get() = id.startsWith("saavn:")

    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("title", title)
        .put("artist", artist)
        .put("album", album)
        .put("artUri", artUri ?: "")
        .put("uri", uri)
        .put("durationMs", durationMs)

    companion object {
        fun fromJson(json: JSONObject) = Track(
            id = json.getString("id"),
            title = json.optString("title"),
            artist = json.optString("artist"),
            album = json.optString("album"),
            artUri = json.optString("artUri").ifBlank { null },
            uri = json.getString("uri"),
            durationMs = json.optLong("durationMs")
        )
    }
}

fun LocalSong.toTrack() = Track(
    id = id.toString(),
    title = title,
    artist = artist,
    album = album,
    artUri = if (albumId > 0) "content://media/external/audio/albumart/$albumId" else null,
    uri = uri.toString(),
    durationMs = duration
)
