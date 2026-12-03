package kt.sanatani.wapower.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.DonutLarge
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import kt.sanatani.wapower.ui.theme.WaColors
import kt.sanatani.wapower.ui.theme.WaDimens
import kt.sanatani.wapower.ui.theme.WaShapes
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class MainTab(val label: String, val icon: ImageVector) {
    CHATS("Chats", Icons.Rounded.ChatBubbleOutline),
    UPDATES("Updates", Icons.Rounded.DonutLarge),
    CONTACTS("Contacts", Icons.Rounded.Contacts),
    CALLS("Calls", Icons.Rounded.Call),
    TOOLS("Tools", Icons.Rounded.Build),
}

@Composable
fun WaProfileHeaderAction(
    displayName: String,
    avatarPath: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(WaDimens.MinTouchTarget)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (avatarPath.isNotBlank() || displayName.isNotBlank()) {
            WaAvatar(
                name = displayName.ifBlank { "Me" },
                avatarPath = avatarPath,
                size = 34.dp,
            )
            Surface(
                color = WaColors.Background,
                shape = CircleShape,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(4.dp)
                    .size(16.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Profile & Settings",
                        tint = WaColors.Primary,
                        modifier = Modifier.size(11.dp),
                    )
                }
            }
        } else {
            Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = "Profile & Settings",
                tint = WaColors.Primary,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
fun WaTabHeader(
    title: String,
    subtitle: String,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(WaColors.GlassChromeTop, WaColors.GlassChromeBottom.copy(alpha = 0.86f))
                )
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = WaDimens.HeaderHeight)
                .padding(horizontal = WaDimens.ScreenHorizontal, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f).padding(end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = WaColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = WaColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(WaDimens.CompactGap),
                content = trailing,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.6.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, WaColors.GlassHighlightEdge, Color.Transparent)
                    )
                ),
        )
    }
}

@Composable
fun WaSectionCard(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    elevated: Boolean = false,
    accentBorder: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    WaGlassCard(
        modifier = modifier.fillMaxWidth(),
        style = if (elevated) WaGlassStyle.ELEVATED else WaGlassStyle.CARD,
        accentGlow = accentBorder,
        contentPadding = PaddingValues(WaDimens.CardPadding),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (icon != null) {
                    Icon(icon, contentDescription = null, tint = WaColors.Primary, modifier = Modifier.size(18.dp))
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = WaColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            content()
        }
    }
}

@Composable
fun WaPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    loading: Boolean = false,
    compact: Boolean = false,
    danger: Boolean = false,
) {
    val sizeMod = if (compact) {
        Modifier.defaultMinSize(minWidth = WaDimens.MinTouchTarget, minHeight = WaDimens.CompactButtonHeight)
    } else {
        Modifier.heightIn(min = WaDimens.ButtonHeight)
    }
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        modifier = modifier.then(sizeMod),
        contentPadding = PaddingValues(horizontal = if (compact) 12.dp else 16.dp, vertical = 0.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (danger) WaColors.Danger else WaColors.ButtonBackground,
            contentColor = if (danger) WaColors.TextPrimary else WaColors.ButtonText,
        ),
        shape = RoundedCornerShape(WaShapes.ButtonRadius),
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = if (danger) WaColors.TextPrimary else WaColors.ButtonText,
            )
        } else {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = text,
                style = (if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge)
                    .copy(fontWeight = FontWeight.Medium),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun WaSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconTint: Color = WaColors.Primary,
    textColor: Color = WaColors.TextPrimary,
    borderColor: Color = WaColors.CardBorder,
    enabled: Boolean = true,
    loading: Boolean = false,
    compact: Boolean = false,
) {
    val sizeMod = if (compact) {
        Modifier.defaultMinSize(minWidth = WaDimens.MinTouchTarget, minHeight = WaDimens.CompactButtonHeight)
    } else {
        Modifier.heightIn(min = WaDimens.ButtonHeight)
    }
    val isSemanticAccent = borderColor != WaColors.CardBorder && borderColor != Color.Transparent
    val container = when {
        textColor == WaColors.Danger -> WaColors.Danger.copy(alpha = 0.16f)
        isSemanticAccent -> borderColor.copy(alpha = 0.16f)
        else -> WaColors.GlassInput
    }
    val appliedBorder = when {
        textColor == WaColors.Danger -> BorderStroke(0.8.dp, WaColors.Danger.copy(alpha = 0.42f))
        isSemanticAccent -> BorderStroke(0.8.dp, borderColor.copy(alpha = 0.45f))
        else -> BorderStroke(0.75.dp, WaColors.GlassHighlightEdge.copy(alpha = 0.16f))
    }
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        modifier = modifier.then(sizeMod),
        contentPadding = PaddingValues(horizontal = if (compact) 12.dp else 16.dp, vertical = 0.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = container,
            contentColor = textColor,
            disabledContainerColor = WaColors.GlassInput.copy(alpha = 0.5f),
            disabledContentColor = WaColors.TextMuted,
        ),
        border = appliedBorder,
        shape = RoundedCornerShape(WaShapes.ButtonRadius),
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = WaColors.Primary,
            )
        } else {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = text,
                color = if (enabled) textColor else WaColors.TextMuted,
                style = (if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge)
                    .copy(fontWeight = FontWeight.Medium),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun WaSearchBar(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = Icons.Rounded.Search,
    height: Dp = WaDimens.ButtonHeight,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(WaShapes.InputRadius),
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    var focused by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier.heightIn(min = height),
        color = WaColors.GlassInput,
        shape = shape,
        border = BorderStroke(
            width = if (focused) WaShapes.BorderWidth else 0.75.dp,
            color = if (focused) WaColors.Primary.copy(alpha = 0.75f) else WaColors.GlassHighlightEdge.copy(alpha = 0.16f),
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = height)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = if (focused) WaColors.Primary else WaColors.TextSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyLarge,
                        color = WaColors.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = WaColors.TextPrimary),
                    cursorBrush = SolidColor(WaColors.Primary),
                    keyboardOptions = keyboardOptions,
                    keyboardActions = keyboardActions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { focused = it.isFocused },
                )
            }
            if (value.isNotEmpty()) {
                IconButton(
                    onClick = { onValueChange("") },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear",
                        tint = WaColors.TextSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun WaLabeledInput(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
    visualTransformation: androidx.compose.ui.text.input.VisualTransformation = androidx.compose.ui.text.input.VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
) {
    var focused by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (focused) WaColors.PrimaryLight else WaColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = WaDimens.ButtonHeight),
            color = WaColors.GlassInput,
            shape = RoundedCornerShape(WaShapes.InputRadius),
            border = BorderStroke(
                width = if (focused) WaShapes.BorderWidth else 0.75.dp,
                color = if (focused) WaColors.Primary.copy(alpha = 0.75f) else WaColors.GlassHighlightEdge.copy(alpha = 0.15f),
            ),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyLarge,
                            color = WaColors.TextMuted,
                            maxLines = if (singleLine) 1 else 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        singleLine = singleLine,
                        maxLines = if (singleLine) 1 else 4,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = WaColors.TextPrimary),
                        cursorBrush = SolidColor(WaColors.Primary),
                        visualTransformation = visualTransformation,
                        keyboardOptions = keyboardOptions,
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { focused = it.isFocused },
                    )
                }
                if (trailing != null) {
                    trailing()
                }
            }
        }
    }
}

@Composable
fun WaFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentDanger: Boolean = false,
) {
    val activeColor = if (accentDanger) WaColors.Danger else WaColors.Primary
    FilterChip(
        selected = selected,
        onClick = onClick,
        modifier = modifier,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        },
        shape = RoundedCornerShape(WaShapes.PillRadius),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = activeColor.copy(alpha = 0.20f),
            selectedLabelColor = if (accentDanger) WaColors.Danger else WaColors.PrimaryLight,
            containerColor = WaColors.GlassInput,
            labelColor = WaColors.TextSecondary,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = WaColors.GlassHighlightEdge.copy(alpha = 0.14f),
            selectedBorderColor = activeColor.copy(alpha = 0.45f),
            borderWidth = 0.7.dp,
            selectedBorderWidth = 0.85.dp,
        ),
    )
}

@Composable
fun WaSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = WaDimens.MinTouchTarget),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            modifier = Modifier.weight(1f).padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = WaColors.TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = WaColors.TextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = WaColors.ButtonText,
                checkedTrackColor = WaColors.Primary,
                uncheckedThumbColor = WaColors.TextSecondary,
                uncheckedTrackColor = WaColors.SurfaceElevated,
                uncheckedBorderColor = WaColors.Border,
            ),
        )
    }
}

@Composable
fun waTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = WaColors.InputBackground,
    unfocusedContainerColor = WaColors.InputBackground,
    focusedBorderColor = WaColors.Primary,
    unfocusedBorderColor = WaColors.InputBorder,
    focusedTextColor = WaColors.TextPrimary,
    unfocusedTextColor = WaColors.TextPrimary,
)

@Composable
fun WaBottomBar(
    currentTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
) {
    val dockShape = RoundedCornerShape(28.dp)
    val topSpecular = Brush.horizontalGradient(
        listOf(
            Color.Transparent,
            Color.White.copy(alpha = 0.16f),
            WaColors.Primary.copy(alpha = 0.42f),
            Color.White.copy(alpha = 0.16f),
            Color.Transparent,
        )
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color.Transparent, Color(0xCC000000))
                )
            )
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .waGlass(
                    shape = dockShape,
                    style = WaGlassStyle.CHROME,
                    accentGlow = true,
                    borderWidth = 0.85.dp,
                ),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.8.dp)
                    .background(topSpecular),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(66.dp)
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MainTab.entries.forEach { tab ->
                    val selected = tab == currentTab
                    val tint = if (selected) WaColors.NavbarSelected else WaColors.NavbarUnselected
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(22.dp))
                            .clickable { onSelectTab(tab) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .then(
                                    if (selected) {
                                        Modifier
                                            .background(
                                                Brush.verticalGradient(
                                                    listOf(
                                                        WaColors.Primary.copy(alpha = 0.26f),
                                                        WaColors.Primary.copy(alpha = 0.10f),
                                                    )
                                                )
                                            )
                                            .border(
                                                width = 0.7.dp,
                                                color = WaColors.Primary.copy(alpha = 0.48f),
                                                shape = RoundedCornerShape(16.dp),
                                            )
                                    } else {
                                        Modifier
                                    }
                                )
                                .padding(horizontal = 14.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                tint = tint,
                                modifier = Modifier.size(if (selected) 21.dp else 19.dp),
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = tab.label,
                            color = tint,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}

private fun extractAvatarInitials(name: String): String {
    var first: Char? = null
    var second: Char? = null
    var inWord = false
    for (ch in name) {
        if (ch.isWhitespace()) {
            inWord = false
        } else if (!inWord) {
            inWord = true
            if (first == null) first = ch.uppercaseChar()
            else if (second == null) {
                second = ch.uppercaseChar()
                break
            }
        }
    }
    return buildString(2) {
        first?.let(::append)
        second?.let(::append)
    }.ifBlank { "?" }
}

@Composable
fun WaAvatar(
    name: String,
    avatarPath: String,
    isOnline: Boolean = false,
    size: Dp = WaDimens.ListAvatarSize,
) {
    val initials = remember(name) { extractAvatarInitials(name) }
    val context = LocalContext.current
    val sizePx = with(LocalDensity.current) { size.roundToPx().coerceAtLeast(32) }

    Box(modifier = Modifier.size(size)) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = CircleShape,
            color = WaColors.InputBackground,
        ) {
            if (avatarPath.isNotBlank()) {
                val request = remember(avatarPath, sizePx) {
                    val data: Any = if (avatarPath.startsWith("http", ignoreCase = true)) {
                        avatarPath
                    } else {
                        File(avatarPath)
                    }
                    ImageRequest.Builder(context)
                        .data(data)
                        .size(sizePx, sizePx)
                        .precision(Precision.INEXACT)
                        .crossfade(false)
                        .build()
                }
                AsyncImage(
                    model = request,
                    contentDescription = name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape),
                )
            } else {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Text(
                        text = initials,
                        style = TextStyle(
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.Medium,
                            fontSize = (size.value * 0.36f).sp,
                        ),
                        color = WaColors.PrimaryLight,
                    )
                }
            }
        }

        if (isOnline) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(WaColors.Primary)
                    .border(2.dp, WaColors.Background, CircleShape),
            )
        }
    }
}

@Composable
fun WaPulseDot(
    active: Boolean,
    activeColor: Color = WaColors.Primary,
    inactiveColor: Color = WaColors.TextMuted,
    size: Dp = 8.dp,
) {
    val pulseAlphaState = if (active) {
        val transition = rememberInfiniteTransition(label = "dotPulse")
        transition.animateFloat(
            initialValue = 1.0f,
            targetValue = 0.42f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "dotAlpha",
        )
    } else {
        null
    }
    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                alpha = pulseAlphaState?.value ?: 1.0f
            }
            .clip(CircleShape)
            .background(if (active) activeColor else inactiveColor),
    )
}

@Composable
fun WaAnimatedSection(
    visible: Boolean,
    content: @Composable () -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(animationSpec = tween(200)) + fadeIn(animationSpec = tween(200)),
        exit = shrinkVertically(animationSpec = tween(160)) + fadeOut(animationSpec = tween(140)),
    ) {
        content()
    }
}

private val FMT_HH_MM = ThreadLocal.withInitial { SimpleDateFormat("HH:mm", Locale.US) }
private val FMT_EEE = ThreadLocal.withInitial { SimpleDateFormat("EEE", Locale.US) }
private val FMT_DD_MM = ThreadLocal.withInitial { SimpleDateFormat("dd/MM", Locale.US) }
private val FMT_FULL = ThreadLocal.withInitial { SimpleDateFormat("dd MMM yyyy, HH:mm:ss", Locale.US) }
private val FMT_DATE_DIV = ThreadLocal.withInitial { SimpleDateFormat("dd MMM yyyy", Locale.US) }
private val THREAD_CALENDAR = ThreadLocal.withInitial { Calendar.getInstance() }

fun formatShortTime(epochSec: Long): String {
    if (epochSec <= 0L) return ""
    val millis = epochSec * 1000L
    val diffDays = (System.currentTimeMillis() - millis) / 86_400_000L
    val fmt = when {
        diffDays < 1L -> FMT_HH_MM.get()
        diffDays < 7L -> FMT_EEE.get()
        else -> FMT_DD_MM.get()
    } ?: return ""
    return fmt.format(Date(millis))
}

fun formatMessageTime(epochSec: Long): String {
    if (epochSec <= 0L) return ""
    return FMT_HH_MM.get()?.format(Date(epochSec * 1000L)).orEmpty()
}

fun formatFullDateTime(epochSec: Long): String {
    if (epochSec <= 0L) return "—"
    return FMT_FULL.get()?.format(Date(epochSec * 1000L)).orEmpty()
}

fun dayBucketKey(epochSec: Long): Long {
    if (epochSec <= 0L) return 0L
    val cal = THREAD_CALENDAR.get() ?: Calendar.getInstance()
    cal.timeInMillis = epochSec * 1000L
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    return cal.timeInMillis
}

fun formatDateDividerLabel(epochSec: Long): String {
    if (epochSec <= 0L) return ""
    val msgDay = dayBucketKey(epochSec)
    val today = dayBucketKey(System.currentTimeMillis() / 1000L)
    val yesterday = today - 86_400_000L
    return when {
        msgDay == today -> "Today"
        msgDay == yesterday -> "Yesterday"
        else -> FMT_DATE_DIV.get()?.format(Date(epochSec * 1000L)).orEmpty()
    }
}

@Composable
fun WaFlatMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    iconTint: Color = WaColors.Primary,
    iconBg: Color = WaColors.Surface,
    badgeText: String = "",
    onClick: () -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 66.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = WaDimens.ScreenHorizontal, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .waGlass(
                    shape = RoundedCornerShape(12.dp),
                    style = WaGlassStyle.ELEVATED,
                )
                .background(iconBg.copy(alpha = 0.35f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(21.dp),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = WaColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = WaColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (badgeText.isNotBlank()) {
            Surface(
                color = WaColors.Primary.copy(alpha = 0.16f),
                shape = RoundedCornerShape(WaShapes.PillRadius),
                border = BorderStroke(0.6.dp, WaColors.Primary.copy(alpha = 0.36f)),
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = WaColors.PrimaryLight,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = WaColors.TextMuted,
            modifier = Modifier.size(20.dp),
        )
    }
}
