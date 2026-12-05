package com.karthik.glassmusic.ui.glass

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.karthik.glassmusic.Track
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

val Accent = Color(0xFFFF5C8A)
val Muted = Color(0xB3FFFFFF)
private val Night = Color(0xFF0B0B12)

@Composable
fun GlassTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Accent,
            onPrimary = Color.White,
            background = Night,
            surface = Color(0xFF1B1B26),
            onBackground = Color.White,
            onSurface = Color.White
        )
    ) {
        Surface(color = Night, contentColor = Color.White, content = content)
    }
}

/** Frosted panel: translucent fill with a light edge. */
fun Modifier.glass(shape: Shape = RoundedCornerShape(24.dp), strength: Float = 0.10f): Modifier =
    this
        .clip(shape)
        .background(
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = strength + 0.05f),
                    Color.White.copy(alpha = strength * 0.5f)
                )
            )
        )
        .border(
            1.dp,
            Brush.linearGradient(
                listOf(Color.White.copy(alpha = 0.40f), Color.White.copy(alpha = 0.06f))
            ),
            shape
        )

/** Full screen blurred artwork that cross-fades when the song changes. */
@Composable
fun GlassBackdrop(artUri: String?, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Box(modifier.fillMaxSize().background(Night)) {
        Crossfade(targetState = artUri, animationSpec = tween(700), label = "backdrop") { art ->
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Brush.linearGradient(listOf(Color(0xFF4A1F4F), Night, Color(0xFF102A4C))))
            ) {
                if (art != null) {
                    // Small decode plus blur. Older Android skips blur() but stays soft.
                    val request = remember(art) {
                        ImageRequest.Builder(context)
                            .data(art)
                            .size(64)
                            .precision(Precision.EXACT)
                            .build()
                    }
                    AsyncImage(
                        model = request,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().scale(1.3f).blur(60.dp)
                    )
                }
            }
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.28f), Color.Black.copy(alpha = 0.58f))
                    )
                )
        )
    }
}

/** Real frosted glass: blurs whatever is drawn behind this panel. */
fun Modifier.frosted(haze: HazeState, shape: Shape): Modifier =
    this
        .clip(shape)
        .hazeEffect(
            state = haze,
            style = HazeStyle(
                backgroundColor = Night,
                tints = listOf(HazeTint(Color.White.copy(alpha = 0.10f))),
                blurRadius = 32.dp,
                // Used where blur is not supported, so text never shows through.
                fallbackTint = HazeTint(Color(0xF0222230))
            )
        )
        .border(
            1.dp,
            Brush.linearGradient(
                listOf(Color.White.copy(alpha = 0.45f), Color.White.copy(alpha = 0.08f))
            ),
            shape
        )

@Composable
fun Artwork(artUri: String?, modifier: Modifier = Modifier, corner: Dp = 12.dp) {
    Box(
        modifier
            .clip(RoundedCornerShape(corner))
            .background(Brush.linearGradient(listOf(Color(0xFF8E3B73), Color(0xFF2B2D5C)))),
        contentAlignment = Alignment.Center
    ) {
        // The note shows through while loading or when there is no artwork.
        Icon(Icons.Filled.MusicNote, null, tint = Muted, modifier = Modifier.fillMaxSize(0.45f))
        AsyncImage(
            model = artUri,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
fun TrackRow(
    track: Track,
    isCurrent: Boolean,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onFavorite: () -> Unit,
    trailing: @Composable () -> Unit = {}
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Artwork(track.artUri, Modifier.size(52.dp), 10.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                track.title,
                color = if (isCurrent) Accent else Color.White,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                track.artist,
                color = Muted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(onClick = onFavorite) {
            Icon(
                if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                contentDescription = "Favourite",
                tint = if (isFavorite) Accent else Muted
            )
        }
        trailing()
    }
}
