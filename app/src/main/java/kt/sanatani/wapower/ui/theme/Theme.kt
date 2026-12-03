package kt.sanatani.wapower.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * AMOLED Obsidian & Warm Gold tonal design tokens.
 * Uses clean tonal surface hierarchy (#000000 -> #111214 -> #1A1C1F) instead of nested borders.
 */
object WaColors {
    val Background = Color(0xFF000000)
    val BackgroundSecondary = Color(0xFF0A0B0D)
    val Surface = Color(0xFF111214)
    val SurfaceVariant = Color(0xFF16181C)
    val SurfaceElevated = Color(0xFF1A1C1F)

    val CardBackground = Color(0xFF111214)
    val CardBorder = Color(0xFF1F2227)

    val Primary = Color(0xFFE5C17B)
    val PrimaryLight = Color(0xFFF3DAA2)
    val PrimaryDark = Color(0xFFB89655)
    val Secondary = Color(0xFFC9A45E)
    val Accent = Color(0xFFE5C17B)

    val ButtonBackground = Color(0xFFE5C17B)
    val ButtonText = Color(0xFF14110B)

    val InputBackground = Color(0xFF1A1C1F)
    val InputBorder = Color(0xFF2B2E35)

    // Message bubble surface tokens (richer WhatsApp-grade contrast on AMOLED #000000)
    val OutgoingBubble = Color(0xFF2B2214)
    val IncomingBubble = Color(0xFF1A1D21)

    val NavbarBackground = Color(0xFF07080A)
    val NavbarSelected = Color(0xFFE5C17B)
    val NavbarUnselected = Color(0xFF7B808A)

    val Border = Color(0xFF23262C)
    val Divider = Color(0xFF17191D)

    val TextPrimary = Color(0xFFF4F1EA)
    val TextSecondary = Color(0xFFA8AEBA)
    val TextMuted = Color(0xFF7D8390)

    // Obsidian Crystal Glassmorphism tokens (translucent layers + specular bevel edges)
    val GlassTop = Color(0xCC191C24)
    val GlassBottom = Color(0xE00D0F14)
    val GlassElevatedTop = Color(0xD9212530)
    val GlassElevatedBottom = Color(0xED111319)
    val GlassChromeTop = Color(0xDF13151B)
    val GlassChromeBottom = Color(0xF008090C)
    val GlassGoldTop = Color(0xD42A2112)
    val GlassGoldBottom = Color(0xEB151008)
    val GlassInput = Color(0xB8181B22)
    val GlassHighlightEdge = Color(0x38FFFFFF)
    val GlassGoldEdge = Color(0x4DE5C17B)
    val GlassLowEdge = Color(0x0DFFFFFF)
    val GlassSheet = Color(0xF0111318)

    val Success = Color(0xFF7EC89B)
    val Warning = Color(0xFFE5C17B)
    val Danger = Color(0xFFE0645E)
    val Info = Color(0xFF8AB4D8)

    // Semantic aliases
    val Stroke = Border
    val Emerald = Primary
    val EmeraldDark = PrimaryDark
    val SkyInfo = Info
    val AmberWarn = Warning
}

object WaShapes {
    val ButtonRadius = 14.dp
    val CardRadius = 16.dp
    val InputRadius = 12.dp
    val PillRadius = 24.dp
    val BorderWidth = 1.dp
}

object WaDimens {
    val HeaderHeight = 64.dp
    val ScreenHorizontal = 16.dp
    val SectionGap = 16.dp
    val CardPadding = 16.dp
    val RowGap = 12.dp
    val CompactGap = 8.dp
    val ButtonHeight = 48.dp
    val CompactButtonHeight = 40.dp
    val ChipHeight = 36.dp
    val ListAvatarSize = 48.dp
    val ListRowVerticalPadding = 12.dp
    val ListDividerIndent = 76.dp
    val MinTouchTarget = 48.dp
}

private val ObsidianImperialColorScheme = darkColorScheme(
    primary = WaColors.Primary,
    onPrimary = WaColors.ButtonText,
    primaryContainer = WaColors.SurfaceElevated,
    onPrimaryContainer = WaColors.PrimaryLight,
    secondary = WaColors.Secondary,
    onSecondary = WaColors.ButtonText,
    secondaryContainer = WaColors.SurfaceVariant,
    onSecondaryContainer = WaColors.TextPrimary,
    tertiary = WaColors.Accent,
    onTertiary = WaColors.ButtonText,
    background = WaColors.Background,
    onBackground = WaColors.TextPrimary,
    surface = WaColors.Surface,
    onSurface = WaColors.TextPrimary,
    surfaceVariant = WaColors.SurfaceElevated,
    onSurfaceVariant = WaColors.TextSecondary,
    outline = WaColors.Border,
    outlineVariant = WaColors.Divider,
    error = WaColors.Danger,
    onError = WaColors.TextPrimary,
)

private val ImperialShapes = Shapes(
    small = RoundedCornerShape(WaShapes.InputRadius),
    medium = RoundedCornerShape(WaShapes.CardRadius),
    large = RoundedCornerShape(20.dp),
)

private val WaTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 18.sp,
        lineHeight = 24.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 21.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontFeatureSettings = "tnum",
    ),
)

@Composable
fun WaPowerTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = ObsidianImperialColorScheme,
        shapes = ImperialShapes,
        typography = WaTypography,
        content = content,
    )
}
