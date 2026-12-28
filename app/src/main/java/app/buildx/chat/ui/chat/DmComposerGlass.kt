package app.buildx.chat.ui.chat

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp

// Keep the recorded layer scoped to one conversation. It must never include the
// composer, the menu or the shared transition overlay (that would cause recursion).
internal class DmBackdrop(val layer: GraphicsLayer) {
    var origin by mutableStateOf(Offset.Zero)
}

internal val LocalDmBackdrop = staticCompositionLocalOf<DmBackdrop?> { null }

@Composable
internal fun WithDmBackdrop(content: @Composable () -> Unit) {
    val layer = if (Build.VERSION.SDK_INT >= 31) rememberGraphicsLayer() else null
    val backdrop = remember(layer) { layer?.let { DmBackdrop(it) } }
    CompositionLocalProvider(LocalDmBackdrop provides backdrop, content = content)
}

@Composable
internal fun DmBackdropSource(content: @Composable BoxScope.() -> Unit) {
    val source = LocalDmBackdrop.current
    val capture = if (source == null) Modifier else Modifier
        .onGloballyPositioned { source.origin = it.positionInRoot() }
        .drawWithContent {
            // Software snapshots and some remote displays cannot draw RenderNodes.
            if (drawContext.canvas.nativeCanvas.isHardwareAccelerated) {
                source.layer.record { this@drawWithContent.drawContent() }
                drawLayer(source.layer)
            } else {
                drawContent()
            }
        }
    Box(Modifier.fillMaxSize().then(capture), content = content)
}

@Composable
internal fun DmComposerGlass(dark: Boolean, modifier: Modifier, content: @Composable () -> Unit) {
    val source = LocalDmBackdrop.current
    var position by remember { mutableStateOf(Offset.Zero) }
    val shape = RoundedCornerShape(22.dp)
    val ink = if (dark) Color(0xFF202C39) else Color.White
    val rim = if (dark) Color.White.copy(alpha = .13f) else Color.Black.copy(alpha = .09f)
    Box(modifier.clip(shape).border(.7.dp, rim, shape)) {
        if (source != null && Build.VERSION.SDK_INT >= 31) {
            // RenderEffect is applied to the window under the pill only.
            val radius = with(androidx.compose.ui.platform.LocalDensity.current) { 12.dp.toPx() }
            val blur = remember(radius) { BlurEffect(radius, radius, TileMode.Clamp) }
            Box(Modifier.matchParentSize().onGloballyPositioned { position = it.positionInRoot() }
                .graphicsLayer { renderEffect = blur }
                .drawBehind {
                    if (drawContext.canvas.nativeCanvas.isHardwareAccelerated) {
                        val offset = source.origin - position
                        translate(offset.x, offset.y) { drawLayer(source.layer) }
                    } else {
                        drawRect(ink)
                    }
                })
        }
        Box(Modifier.matchParentSize().background(
            ink.copy(alpha = if (source == null) .98f else if (dark) .79f else .87f)
        ))
        content()
    }
}
