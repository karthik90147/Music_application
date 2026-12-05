
package com.karthik.glassmusic.ui.spotify

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun SpotifyConnectScreen(
    connected: Boolean,
    errorMessage: String?,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            "Spotify",
            style = MaterialTheme.typography.headlineMedium
        )

        Spacer(Modifier.height(12.dp))

        Text(
            if (connected) "Spotify connected"
            else "Connect your Spotify account"
        )

        Spacer(Modifier.height(12.dp))

        Button(
            onClick = {
                if (connected) onDisconnect()
                else onConnect()
            }
        ) {
            Text(
                if (connected) "Disconnect Spotify"
                else "Connect Spotify"
            )
        }

        if (!errorMessage.isNullOrBlank()) {
            Spacer(Modifier.height(12.dp))

            Text(
                text = errorMessage,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}
