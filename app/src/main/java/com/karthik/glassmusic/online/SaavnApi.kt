package com.karthik.glassmusic.online

import android.text.Html
import com.karthik.glassmusic.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Client for the unofficial JioSaavn API (github.com/sumitkolhe/jiosaavn-api).
 * For learning only. Do not publish an app that uses it.
 */
object SaavnApi {

    const val DEFAULT_BASE_URL = "https://saavn.dev"

    suspend fun searchSongs(
        baseUrl: String,
        query: String,
        limit: Int = 30
    ): List<Track> = withContext(Dispatchers.IO) {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = URL("${baseUrl.trimEnd('/')}/api/search/songs?query=$encoded&limit=$limit")
        val connection = url.openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 10_000
            connection.readTimeout = 15_000
            connection.setRequestProperty("Accept", "application/json")

            val code = connection.responseCode
            if (code !in 200..299) error("Music server returned $code")

            val body = connection.inputStream.bufferedReader().use { it.readText() }
            parse(JSONObject(body))
        } finally {
            connection.disconnect()
        }
    }

    private fun parse(root: JSONObject): List<Track> {
        val results = root.optJSONObject("data")?.optJSONArray("results")
            ?: return emptyList()

        return (0 until results.length()).mapNotNull { index ->
            val song = results.optJSONObject(index) ?: return@mapNotNull null
            val id = song.optString("id")
            // The last entry is the highest quality; 160kbps saves mobile data.
            val stream = pick(song.optJSONArray("downloadUrl"), "160kbps")
            if (id.isBlank() || stream == null) return@mapNotNull null

            val primary = song.optJSONObject("artists")?.optJSONArray("primary")
            val artists = (0 until (primary?.length() ?: 0))
                .mapNotNull { primary?.optJSONObject(it)?.optString("name") }
                .joinToString(", ")

            Track(
                id = "saavn:$id",
                title = clean(song.optString("name")),
                artist = clean(artists.ifBlank { "Unknown artist" }),
                album = clean(song.optJSONObject("album")?.optString("name").orEmpty()),
                artUri = pick(song.optJSONArray("image"), "500x500"),
                uri = stream,
                durationMs = song.optLong("duration") * 1000
            )
        }.distinctBy { it.id }
    }

    private fun pick(links: JSONArray?, quality: String): String? {
        if (links == null || links.length() == 0) return null
        val items = (0 until links.length()).mapNotNull { links.optJSONObject(it) }
        val match = items.firstOrNull { it.optString("quality") == quality } ?: items.lastOrNull()
        return match?.optString("url")?.ifBlank { null }
    }

    private fun clean(text: String): String =
        Html.fromHtml(text, Html.FROM_HTML_MODE_LEGACY).toString()
}
