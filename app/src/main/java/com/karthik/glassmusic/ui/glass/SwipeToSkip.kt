package com.karthik.glassmusic.ui.glass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import com.karthik.glassmusic.player.PlayerState
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Swipe left for the next song, right for the previous one. */
@Composable
fun Modifier.swipeToSkip(player: PlayerState): Modifier {
    val offset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    return this
        .pointerInput(player) {
            var dragged = 0f
            detectHorizontalDragGestures(
                onDragStart = { dragged = offset.value },
                onDragCancel = { scope.launch { offset.animateTo(0f) } },
                onDragEnd = {
                    val width = size.width.toFloat()
                    val toNext = dragged < -width * 0.25f && player.hasNext()
                    val toPrevious = dragged > width * 0.25f && player.hasPrevious()
                    scope.launch {
                        if (toNext || toPrevious) {
                            val exit = if (toNext) -width else width
                            offset.animateTo(exit, tween(160))
                            if (toNext) player.skipForward() else player.skipBack()
                            offset.snapTo(-exit) // the new song slides in from the other side
                        }
                        offset.animateTo(0f, spring(dampingRatio = 0.8f))
                    }
                }
            ) { change, amount ->
                change.consume()
                dragged += amount
                val target = dragged
                scope.launch { offset.snapTo(target) }
            }
        }
        .graphicsLayer {
            translationX = offset.value
            alpha = 1f - (abs(offset.value) / size.width.coerceAtLeast(1f)).coerceIn(0f, 1f) * 0.6f
        }
}
