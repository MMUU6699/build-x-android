package app.buildx.chat.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
internal fun DmComposerGlass(dark: Boolean, modifier: Modifier, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    val ink = if (dark) Color(0xFF202C39) else Color.White
    val rim = if (dark) Color.White.copy(alpha = .13f) else Color.Black.copy(alpha = .09f)
    // Tint only the input surface. Scrolling history no longer needs a second render pass.
    val tint = remember(ink) {
        Brush.verticalGradient(listOf(ink.copy(alpha = .96f), ink.copy(alpha = .99f)))
    }
    Box(modifier.clip(shape).background(tint).border(.7.dp, rim, shape)) {
        content()
    }
}
