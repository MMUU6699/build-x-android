package app.buildx.chat.ui.chat

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect

// Keep the overlay local to the conversation. The keyboard, focus menu and
// system sheets retain their usual ordering and pointer handling.
@OptIn(ExperimentalSharedTransitionApi::class)
private val LocalDmOverlay = staticCompositionLocalOf<SharedTransitionScope?> { null }

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun DmMotionHost(modifier: Modifier, content: @Composable BoxScope.() -> Unit) {
    SharedTransitionLayout(modifier) {
        CompositionLocalProvider(LocalDmOverlay provides this) {
            Box(Modifier.fillMaxSize(), content = content)
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun Modifier.dmFlightOverlay(enabled: Boolean): Modifier {
    if (!enabled) return this
    val scope = LocalDmOverlay.current ?: return this
    return with(scope) {
        this@dmFlightOverlay.renderInSharedTransitionScopeOverlay(renderInOverlay = { true })
    }
}

internal object DmSendMotion {
    const val DurationMs = 280

    // Window coordinates are physical pixels. Keep short text aligned with
    // the input and avoid pulling a large media card across the entire screen.
    fun displacement(field: Rect?, bubble: Rect, density: Float, fallback: Offset): Offset {
        if (field == null || field.isEmpty || bubble.isEmpty) return fallback
        val travel = field.center.y - bubble.center.y
        if (travel <= 0f || travel > 200f * density || bubble.height > 168f * density) {
            return Offset(0f, 24f * density)
        }
        val limit = 108f * density
        return Offset((field.center.x - bubble.center.x).coerceIn(-limit, limit), travel)
    }

    fun scale(progress: Float): Float {
        val t = 1f - progress.coerceIn(0f, 1f)
        return 1f + t * (0.045f - 0.105f * t)
    }
}
