package kt.sanatani.wapower.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kt.sanatani.wapower.ui.theme.WaColors
import kt.sanatani.wapower.ui.theme.WaShapes

/**
 * Tracks floating bottom-bar inset clearance so scrolling LazyColumns pass cleanly
 * underneath the translucent glass dock without leaving final items/FABs obscured.
 */
val LocalBottomOverlayPadding = compositionLocalOf { 0.dp }

enum class WaGlassStyle {
    CARD,
    ELEVATED,
    CHROME,
    GOLD,
}

/**
 * Draws a frosted obsidian glass background + diagonal specular bevel rim with zero
 * per-frame allocation (uses Compose drawWithCache / Brush gradients).
 */
fun Modifier.waGlass(
    shape: Shape = RoundedCornerShape(WaShapes.CardRadius),
    style: WaGlassStyle = WaGlassStyle.CARD,
    accentGlow: Boolean = false,
    borderWidth: Dp = 0.8.dp,
): Modifier {
    val topFill: Color
    val bottomFill: Color
    val rimTopColor: Color
    when (style) {
        WaGlassStyle.CARD -> {
            topFill = WaColors.GlassTop
            bottomFill = WaColors.GlassBottom
            rimTopColor = if (accentGlow) WaColors.GlassGoldEdge else WaColors.GlassHighlightEdge
        }
        WaGlassStyle.ELEVATED -> {
            topFill = WaColors.GlassElevatedTop
            bottomFill = WaColors.GlassElevatedBottom
            rimTopColor = if (accentGlow) WaColors.GlassGoldEdge else WaColors.GlassHighlightEdge
        }
        WaGlassStyle.CHROME -> {
            topFill = WaColors.GlassChromeTop
            bottomFill = WaColors.GlassChromeBottom
            rimTopColor = if (accentGlow) WaColors.GlassGoldEdge else WaColors.GlassHighlightEdge
        }
        WaGlassStyle.GOLD -> {
            topFill = WaColors.GlassGoldTop
            bottomFill = WaColors.GlassGoldBottom
            rimTopColor = WaColors.GlassGoldEdge
        }
    }

    val fillBrush = Brush.verticalGradient(listOf(topFill, bottomFill))
    val rimBrush = Brush.linearGradient(
        colors = listOf(
            rimTopColor,
            if (accentGlow || style == WaGlassStyle.GOLD) {
                WaColors.Primary.copy(alpha = 0.14f)
            } else {
                Color.White.copy(alpha = 0.08f)
            },
            WaColors.GlassLowEdge,
        ),
    )

    return this
        .clip(shape)
        .background(fillBrush, shape)
        .border(BorderStroke(borderWidth, rimBrush), shape)
}

/**
 * Ambient atmospheric OLED radial depth behind frosted glass surfaces.
 * Uses GPU-cached drawWithCache gradients so 120fps scrolling never recomputes RenderEffects.
 */
@Composable
fun WaAmbientBackdrop(
    modifier: Modifier = Modifier,
    warmAlpha: Float = 0.11f,
    coolAlpha: Float = 0.06f,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(WaColors.Background)
            .drawWithCache {
                val topRightGold = Brush.radialGradient(
                    colors = listOf(
                        WaColors.Primary.copy(alpha = warmAlpha),
                        WaColors.PrimaryDark.copy(alpha = warmAlpha * 0.35f),
                        Color.Transparent,
                    ),
                    center = Offset(size.width * 0.88f, size.height * 0.08f),
                    radius = size.maxDimension * 0.62f,
                )
                val midLeftMist = Brush.radialGradient(
                    colors = listOf(
                        WaColors.Info.copy(alpha = coolAlpha),
                        Color.Transparent,
                    ),
                    center = Offset(size.width * 0.10f, size.height * 0.44f),
                    radius = size.maxDimension * 0.55f,
                )
                val bottomWarmGlow = Brush.radialGradient(
                    colors = listOf(
                        WaColors.Primary.copy(alpha = warmAlpha * 0.72f),
                        Color.Transparent,
                    ),
                    center = Offset(size.width * 0.76f, size.height * 0.90f),
                    radius = size.maxDimension * 0.52f,
                )
                onDrawBehind {
                    drawRect(brush = topRightGold)
                    drawRect(brush = midLeftMist)
                    drawRect(brush = bottomWarmGlow)
                }
            },
        content = content,
    )
}

/**
 * Frosted glass card container with optional top specular highlight sheen.
 */
@Composable
fun WaGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(WaShapes.CardRadius),
    style: WaGlassStyle = WaGlassStyle.CARD,
    accentGlow: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val sheenBrush = Brush.horizontalGradient(
        listOf(
            Color.Transparent,
            if (accentGlow || style == WaGlassStyle.GOLD) {
                WaColors.Primary.copy(alpha = 0.34f)
            } else {
                Color.White.copy(alpha = 0.20f)
            },
            Color.Transparent,
        ),
    )

    CompositionLocalProvider(LocalContentColor provides WaColors.TextPrimary) {
        Column(
            modifier = modifier
                .waGlass(shape = shape, style = style, accentGlow = accentGlow)
                .fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.75.dp)
                    .background(sheenBrush),
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(contentPadding),
                content = content,
            )
        }
    }
}
