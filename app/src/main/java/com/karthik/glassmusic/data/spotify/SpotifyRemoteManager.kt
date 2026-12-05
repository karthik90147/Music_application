
package com.karthik.glassmusic.data.spotify

import android.app.Activity
import com.spotify.android.appremote.api.ConnectionParams
import com.spotify.android.appremote.api.Connector
import com.spotify.android.appremote.api.SpotifyAppRemote

class SpotifyRemoteManager(
    private val activity: Activity
) {
    private var spotifyAppRemote: SpotifyAppRemote? = null

    var connected: Boolean = false
        private set

    fun connect(
        onConnected: () -> Unit,
        onError: (Throwable) -> Unit
    ) {
        if (connected && spotifyAppRemote != null) {
            onConnected()
            return
        }

        val params = ConnectionParams.Builder(
            SpotifyConfig.CLIENT_ID
        )
            .setRedirectUri(SpotifyConfig.REDIRECT_URI)
            .showAuthView(true)
            .build()

        SpotifyAppRemote.connect(
            activity,
            params,
            object : Connector.ConnectionListener {

                override fun onConnected(
                    remote: SpotifyAppRemote
                ) {
                    spotifyAppRemote = remote
                    connected = true
                    onConnected()
                }

                override fun onFailure(error: Throwable) {
                    spotifyAppRemote = null
                    connected = false
                    onError(error)
                }
            }
        )
    }

    fun disconnect() {
        spotifyAppRemote?.let {
            SpotifyAppRemote.disconnect(it)
        }

        spotifyAppRemote = null
        connected = false
    }
}
