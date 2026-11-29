package kt.sanatani.wapower.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kt.sanatani.wapower.ui.theme.WaColors
import kt.sanatani.wapower.ui.theme.WaDimens
import kt.sanatani.wapower.ui.theme.WaShapes
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class MainTab(val label: String, val icon: ImageVector) {
    CHATS("Chats", Icons.Rounded.ChatBubbleOutline),
    CONTACTS("Contacts", Icons.Rounded.Contacts),
    CALLS("Calls", Icons.Rounded.Call),
    TOOLS("Tools", Icons.Rounded.Build),
    SETTINGS("Settings", Icons.Rounded.Settings),
}

@Composable
fun WaTabHeader(
    title: String,
    subtitle: String,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 64.dp)
                .padding(horizontal = WaDimens.ScreenHorizontal, vertical = 12.dp),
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
        HorizontalDivider(color = WaColors.Divider, thickness = 1.dp)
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
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (elevated) WaColors.SurfaceElevated else WaColors.CardBackground,
        ),
        border = BorderStroke(
            WaShapes.BorderWidth,
            if (accentBorder) WaColors.Primary.copy(alpha = 0.55f) else WaColors.CardBorder,
        ),
        shape = RoundedCornerShape(WaShapes.CardRadius),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(WaDimens.CardPadding),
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
            HorizontalDivider(color = WaColors.Divider)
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
    val h = if (compact) WaDimens.CompactButtonHeight else WaDimens.ButtonHeight
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        modifier = modifier.height(h),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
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
                fontWeight = FontWeight.Medium,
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
    val h = if (compact) WaDimens.CompactButtonHeight else WaDimens.ButtonHeight
    OutlinedButton(
        onClick = onClick,
        enabled = enabled && !loading,
        modifier = modifier.height(h),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
        border = BorderStroke(WaShapes.BorderWidth, borderColor),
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
                color = textColor,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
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
    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(color = WaColors.Divider, thickness = 1.dp)
        NavigationBar(
            containerColor = WaColors.NavbarBackground,
            tonalElevation = 0.dp,
        ) {
            MainTab.entries.forEach { tab ->
                val selected = tab == currentTab
                NavigationBarItem(
                    selected = selected,
                    alwaysShowLabel = true,
                    onClick = { onSelectTab(tab) },
                    icon = {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            modifier = Modifier.size(20.dp),
                        )
                    },
                    label = {
                        Text(
                            text = tab.label,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                            maxLines = 1,
                            softWrap = false,
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = WaColors.NavbarSelected,
                        selectedTextColor = WaColors.NavbarSelected,
                        unselectedIconColor = WaColors.NavbarUnselected,
                        unselectedTextColor = WaColors.NavbarUnselected,
                        indicatorColor = WaColors.SurfaceElevated,
                    ),
                )
            }
        }
    }
}

@Composable
fun WaAvatar(
    name: String,
    avatarPath: String,
    isOnline: Boolean = false,
    size: Dp = 44.dp,
) {
    val initials = name
        .trim()
        .split(Regex("\\s+"))
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercaseChar().toString() }
        .ifBlank { "?" }

    Box(modifier = Modifier.size(size)) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = CircleShape,
            color = WaColors.SurfaceElevated,
            border = BorderStroke(1.dp, WaColors.CardBorder),
        ) {
            if (avatarPath.isNotBlank()) {
                val model: Any = if (avatarPath.startsWith("http", ignoreCase = true)) {
                    avatarPath
                } else {
                    File(avatarPath)
                }
                AsyncImage(
                    model = model,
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

fun formatShortTime(epochSec: Long): String {
    if (epochSec <= 0L) return ""
    val millis = epochSec * 1000L
    val now = System.currentTimeMillis()
    val diffDays = (now - millis) / 86_400_000L
    val fmt = when {
        diffDays < 1L -> SimpleDateFormat("HH:mm", Locale.US)
        diffDays < 7L -> SimpleDateFormat("EEE", Locale.US)
        else -> SimpleDateFormat("dd/MM", Locale.US)
    }
    return fmt.format(Date(millis))
}

fun formatMessageTime(epochSec: Long): String {
    if (epochSec <= 0L) return ""
    return SimpleDateFormat("HH:mm", Locale.US).format(Date(epochSec * 1000L))
}
