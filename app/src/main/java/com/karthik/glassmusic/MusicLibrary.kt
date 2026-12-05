
package com.karthik.glassmusic

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore

data class LocalSong(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val duration: Long,
    val albumId: Long,
    val uri: Uri
)

fun scanDeviceMusic(context: Context): List<LocalSong> {

    val songs = mutableListOf<LocalSong>()

    val collection =
        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI

    val projection = arrayOf(
        MediaStore.Audio.Media._ID,
        MediaStore.Audio.Media.TITLE,
        MediaStore.Audio.Media.ARTIST,
        MediaStore.Audio.Media.ALBUM,
        MediaStore.Audio.Media.DURATION,
        MediaStore.Audio.Media.ALBUM_ID
    )

    val selection =
        "${MediaStore.Audio.Media.IS_MUSIC} != 0"

    val sortOrder =
        "${MediaStore.Audio.Media.TITLE} ASC"

    context.contentResolver.query(
        collection,
        projection,
        selection,
        null,
        sortOrder
    )?.use { cursor ->

        val idColumn =
            cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)

        val titleColumn =
            cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)

        val artistColumn =
            cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)

        val albumColumn =
            cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)

        val durationColumn =
            cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)

        val albumIdColumn =
            cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)

        while (cursor.moveToNext()) {

            val id = cursor.getLong(idColumn)

            val title = cursor.getString(titleColumn)
                ?: "Unknown title"

            val artist = cursor.getString(artistColumn)
                ?: "Unknown artist"

            val album = cursor.getString(albumColumn)
                ?: "Unknown album"

            val duration = cursor.getLong(durationColumn)

            val albumId = cursor.getLong(albumIdColumn)

            val songUri = ContentUris.withAppendedId(
                collection,
                id
            )

            songs.add(
                LocalSong(
                    id = id,
                    title = title,
                    artist = artist,
                    album = album,
                    duration = duration,
                    albumId = albumId,
                    uri = songUri
                )
            )
        }
    }

    return songs
}
