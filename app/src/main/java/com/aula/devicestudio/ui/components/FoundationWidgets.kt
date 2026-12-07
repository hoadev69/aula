package com.aula.devicestudio.ui.components

import android.graphics.BitmapFactory
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.UsbOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aula.devicestudio.protocol.DeviceKind
import com.aula.devicestudio.protocol.LinkRole
import com.aula.devicestudio.protocol.LiveApplyStatus
import com.aula.devicestudio.ui.i18n.I18n
import com.aula.devicestudio.ui.theme.StudioColors
import com.aula.devicestudio.ui.theme.StudioMotion

/**
 * Desktop top AppHeader (44dp height, matching AULA Toolkit TitleBar).
 */
@Composable
fun AppHeader(
    onRescanUsb: () -> Unit,
    onOpenHexConsole: () -> Unit,
    onOpenSettings: () -> Unit,
    isSettingsActive: Boolean,
    logCount: Int,
    isBusy: Boolean,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .background(StudioColors.SidebarBg)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Brand Logo + App Title
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(StudioColors.Primary, StudioColors.PrimaryLight)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "A",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Black
                    )
                }
                Text(
                    text = "AULA",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.4.sp,
                    color = StudioColors.TextPrimary
                )
                Text(
                    text = I18n.S.appTitle,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Normal,
                    color = StudioColors.TextSecondary
                )
            }

            Spacer(Modifier.weight(1f))

            if (isBusy) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(end = 12.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = StudioColors.Primary
                    )
                    Text(I18n.S.headerWorking, fontSize = 11.sp, color = StudioColors.TextSecondary)
                }
            }

            // Real actions only: Rescan USB, Packet Log Inspector, App Settings
            HeaderIconButton(
                icon = Icons.Default.Refresh,
                label = I18n.S.headerRescan,
                onClick = onRescanUsb
            )
            Spacer(Modifier.width(4.dp))
            HeaderIconButton(
                icon = Icons.Default.Code,
                label = if (logCount > 0) I18n.S.headerLogsCount(logCount) else I18n.S.headerLogs,
                onClick = onOpenHexConsole
            )
            Spacer(Modifier.width(4.dp))
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = I18n.S.headerSettingsTooltip,
                    tint = if (isSettingsActive) StudioColors.Primary else StudioColors.TextSecondary,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
        HorizontalDivider(color = StudioColors.Border, thickness = 1.dp)
    }
}

@Composable
private fun HeaderIconButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(if (hovered) StudioColors.PanelVariant else Color.Transparent)
            .hoverable(interaction)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (hovered) StudioColors.TextPrimary else StudioColors.TextSecondary,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = label,
            fontSize = 12.sp,
            color = if (hovered) StudioColors.TextPrimary else StudioColors.TextSecondary
        )
    }
}

/**
 * PageHeader for top of a workspace page.
 */
@Composable
fun PageHeader(
    title: String,
    subtitle: String? = null,
    category: String? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (!category.isNullOrBlank()) {
                Text(
                    text = category.uppercase(),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp,
                    color = StudioColors.TextMuted
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = StudioColors.TextPrimary
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    fontSize = 13.sp,
                    color = StudioColors.TextSecondary
                )
            }
        }
        if (trailing != null) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = trailing
            )
        }
    }
}

data class NavTabItem<T>(
    val id: T,
    val title: String,
    val icon: ImageVector
)

/**
 * Horizontal desktop TabNavigation with AULA Orange active bottom border and hover state.
 */
@Composable
fun <T> TabNavigation(
    tabs: List<NavTabItem<T>>,
    selectedTab: T,
    onSelectTab: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEach { tab ->
                val active = tab.id == selectedTab
                val interaction = remember { MutableInteractionSource() }
                val hovered by interaction.collectIsHoveredAsState()
                val textColor by animateColorAsState(
                    targetValue = when {
                        active || hovered -> StudioColors.TextPrimary
                        else -> StudioColors.TextSecondary
                    },
                    animationSpec = tween(StudioMotion.MicroMs),
                    label = "tabTextColor"
                )
                val indicatorColor by animateColorAsState(
                    targetValue = when {
                        active -> StudioColors.Primary
                        hovered -> StudioColors.BorderLight
                        else -> Color.Transparent
                    },
                    animationSpec = tween(StudioMotion.StandardMs, easing = StudioMotion.EaseOutExpo),
                    label = "tabIndicatorColor"
                )
                val indicatorScale by animateFloatAsState(
                    targetValue = if (active || hovered) 1f else 0.25f,
                    animationSpec = tween(StudioMotion.StandardMs, easing = StudioMotion.EaseOutExpo),
                    label = "tabIndicatorScale"
                )

                Column(
                    modifier = Modifier
                        .hoverable(interaction)
                        .clickable { onSelectTab(tab.id) }
                        .padding(horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.title,
                            tint = if (active) StudioColors.Primary else textColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = tab.title,
                            fontSize = 13.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            color = textColor
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .graphicsLayer { scaleX = indicatorScale }
                            .background(indicatorColor)
                    )
                }
            }
        }
        HorizontalDivider(color = StudioColors.Border, thickness = 1.dp)
    }
}

/**
 * Responsive 2-column desktop ContentGrid (2 columns when >= breakpoint, 1 column when narrow).
 */
@Composable
fun ContentGrid(
    breakpoint: Dp = 820.dp,
    leftWeight: Float = 1f,
    rightWeight: Float = 1f,
    leftContent: @Composable ColumnScope.() -> Unit,
    rightContent: @Composable ColumnScope.() -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        if (maxWidth >= breakpoint) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(leftWeight),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    content = leftContent
                )
                Column(
                    modifier = Modifier.weight(rightWeight),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    content = rightContent
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                leftContent()
                rightContent()
            }
        }
    }
}

/**
 * Standard desktop SettingsCard (#151922 surface, 1dp #282F3B border, 10dp radius).
 */
@Composable
fun SettingsCard(
    title: String? = null,
    subtitle: String? = null,
    headerRight: (@Composable RowScope.() -> Unit)? = null,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = StudioColors.Panel,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            1.dp,
            Brush.verticalGradient(
                listOf(StudioColors.BorderLight.copy(alpha = 0.72f), StudioColors.Border)
            )
        )
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (title != null || headerRight != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f, fill = false)) {
                        if (title != null) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium,
                                color = StudioColors.TextPrimary
                            )
                        }
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                fontSize = 12.sp,
                                color = StudioColors.TextMuted
                            )
                        }
                    }
                    if (headerRight != null) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            content = headerRight
                        )
                    }
                }
            }
            content()
        }
    }
}

@Composable
fun SettingRow(
    label: String,
    description: String? = null,
    control: @Composable () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = label, fontSize = 13.sp, color = StudioColors.TextPrimary, fontWeight = FontWeight.Medium)
            if (!description.isNullOrBlank()) {
                Text(text = description, fontSize = 11.sp, color = StudioColors.TextMuted)
            }
        }
        control()
    }
}

@Composable
fun <T> SegmentedControl(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(StudioColors.InputBg)
            .border(1.dp, StudioColors.Border, RoundedCornerShape(8.dp))
            .padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        options.forEach { (value, label) ->
            val isSelected = value == selected
            val interaction = remember { MutableInteractionSource() }
            val hovered by interaction.collectIsHoveredAsState()
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(
                        when {
                            isSelected -> StudioColors.Primary
                            hovered && enabled -> StudioColors.PanelHover
                            else -> Color.Transparent
                        }
                    )
                    .hoverable(interaction)
                    .clickable(enabled = enabled) { onSelect(value) }
                    .padding(horizontal = 11.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    fontSize = 12.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    color = when {
                        !enabled -> StudioColors.TextMuted
                        isSelected -> Color.White
                        else -> StudioColors.TextSecondary
                    }
                )
            }
        }
    }
}

@Composable
fun StudioToggle(
    label: String,
    description: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true
) {
    SettingRow(label = label, description = description) {
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = StudioColors.Primary,
                uncheckedThumbColor = StudioColors.TextSecondary,
                uncheckedTrackColor = StudioColors.PanelVariant,
                uncheckedBorderColor = StudioColors.BorderLight
            )
        )
    }
}

@Composable
fun StudioSlider(
    label: String? = null,
    valueText: String? = null,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        if (label != null || valueText != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (label != null) {
                    Text(text = label, fontSize = 12.sp, color = StudioColors.TextSecondary)
                }
                if (valueText != null) {
                    Text(
                        text = valueText,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        color = StudioColors.TextPrimary
                    )
                }
            }
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = StudioColors.Primary,
                inactiveTrackColor = StudioColors.BorderLight
            )
        )
    }
}

@Composable
fun <T> StudioSelect(
    label: String? = null,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    enabled: Boolean = true,
    minWidth: Dp = 160.dp,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedText = options.firstOrNull { it.first == selected }?.second ?: selected.toString()
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()

    val trigger: @Composable () -> Unit = {
        Box {
            Row(
                modifier = Modifier
                    .widthIn(min = minWidth)
                    .clip(RoundedCornerShape(8.dp))
                    .background(StudioColors.InputBg)
                    .border(
                        1.dp,
                        if (expanded) StudioColors.Primary else if (hovered && enabled) StudioColors.BorderLight else StudioColors.Border,
                        RoundedCornerShape(8.dp)
                    )
                    .hoverable(interaction)
                    .clickable(enabled = enabled) { expanded = true }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = selectedText,
                    fontSize = 13.sp,
                    color = if (enabled) StudioColors.TextPrimary else StudioColors.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = null,
                    tint = StudioColors.TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.background(StudioColors.PanelVariant)
            ) {
                options.forEach { (optValue, optLabel) ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = optLabel,
                                fontSize = 13.sp,
                                color = if (optValue == selected) StudioColors.PrimaryLight else StudioColors.TextPrimary,
                                fontWeight = if (optValue == selected) FontWeight.SemiBold else FontWeight.Normal
                            )
                        },
                        onClick = {
                            onSelect(optValue)
                            expanded = false
                        }
                    )
                }
            }
        }
    }

    if (label != null) {
        SettingRow(label = label) { trigger() }
    } else {
        Box(modifier = modifier) { trigger() }
    }
}

@Composable
fun NumericInput(
    value: Int,
    onValueChange: (Int) -> Unit,
    range: IntRange,
    suffix: String? = null,
    enabled: Boolean = true,
    width: Dp = 92.dp
) {
    var text by remember(value) { mutableStateOf(value.toString()) }
    Row(
        modifier = Modifier
            .width(width)
            .clip(RoundedCornerShape(8.dp))
            .background(StudioColors.InputBg)
            .border(1.dp, StudioColors.Border, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BasicTextField(
            value = text,
            onValueChange = { raw ->
                val filtered = raw.filter { it.isDigit() }.take(6)
                text = filtered
                filtered.toIntOrNull()?.let { parsed ->
                    onValueChange(parsed.coerceIn(range.first, range.last))
                }
            },
            enabled = enabled,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            textStyle = TextStyle(
                color = if (enabled) StudioColors.TextPrimary else StudioColors.TextMuted,
                fontSize = 13.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Medium
            ),
            cursorBrush = SolidColor(StudioColors.Primary),
            modifier = Modifier.weight(1f)
        )
        if (!suffix.isNullOrBlank()) {
            Text(text = suffix, fontSize = 11.sp, color = StudioColors.TextMuted)
        }
    }
}

@Composable
fun StatusBadge(
    text: String,
    color: Color = StudioColors.TextSecondary,
    icon: ImageVector? = null
) {
    Surface(
        color = color.copy(alpha = 0.12f),
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.38f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (icon != null) {
                Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(12.dp))
            }
            Text(text = text, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = color)
        }
    }
}

@Composable
fun ConnectionBadge(
    isOnline: Boolean,
    linkRole: LinkRole? = null,
    isAwaitingPermission: Boolean = false
) {
    val s = I18n.S
    when {
        isOnline -> {
            val isUsb = (linkRole ?: LinkRole.USB) == LinkRole.USB
            StatusBadge(
                text = if (isUsb) s.statusUsbWired else s.statusWireless24G,
                color = StudioColors.AccentGreen,
                icon = if (isUsb) Icons.Default.Cable else Icons.Default.Radio
            )
        }
        isAwaitingPermission -> {
            StatusBadge(
                text = s.statusAwaitingPermission,
                color = StudioColors.AccentAmber,
                icon = Icons.Default.Info
            )
        }
        else -> {
            StatusBadge(
                text = s.statusDisconnected,
                color = StudioColors.TextMuted
            )
        }
    }
}

@Composable
fun LiveApplyStatusBadge(status: LiveApplyStatus) {
    val s = I18n.S
    val targetColor = when (status) {
        LiveApplyStatus.APPLIED, LiveApplyStatus.READBACK -> StudioColors.AccentGreen
        LiveApplyStatus.PENDING, LiveApplyStatus.APPLYING, LiveApplyStatus.SENT_UNCONFIRMED -> StudioColors.PrimaryLight
        LiveApplyStatus.FAILED -> StudioColors.AccentRed
        LiveApplyStatus.UNSUPPORTED, LiveApplyStatus.UNKNOWN -> StudioColors.AccentAmber
        LiveApplyStatus.SELECTED -> StudioColors.TextSecondary
    }
    val color by animateColorAsState(
        targetValue = targetColor,
        animationSpec = tween(StudioMotion.StandardMs, easing = StudioMotion.EaseOutExpo),
        label = "liveBadgeColor"
    )
    val isInFlight = status == LiveApplyStatus.APPLYING || status == LiveApplyStatus.PENDING
    val pulseAlpha = if (isInFlight) {
        val infiniteTransition = rememberInfiniteTransition(label = "liveBadgePulse")
        infiniteTransition.animateFloat(
            initialValue = 1f,
            targetValue = 0.52f,
            animationSpec = infiniteRepeatable(
                animation = tween(550),
                repeatMode = RepeatMode.Reverse
            ),
            label = "liveBadgeAlpha"
        ).value
    } else {
        1f
    }
    Box(modifier = Modifier.graphicsLayer { alpha = pulseAlpha }) {
        StatusBadge(text = s.liveStatusLabel(status), color = color)
    }
}

@Composable
fun BatteryIndicator(
    percent: Int?,
    charging: Boolean = false
) {
    if (percent == null) return
    val s = I18n.S
    val clamped = percent.coerceIn(0, 100)
    val tint = when {
        charging -> StudioColors.AccentGreen
        clamped <= 20 -> StudioColors.AccentRed
        clamped <= 40 -> StudioColors.AccentAmber
        else -> StudioColors.TextSecondary
    }
    StatusBadge(
        text = if (charging) s.statusChargingFmt(clamped) else "$clamped%",
        color = tint,
        icon = if (charging) Icons.Default.BatteryChargingFull else Icons.Default.BatteryStd
    )
}

/**
 * Honest marker for UI controls whose hardware driver integration is scheduled for later phases.
 */
@Composable
fun UnintegratedBadge(text: String? = null) {
    StatusBadge(
        text = text ?: I18n.S.commonUnintegratedBadge,
        color = StudioColors.AccentAmber,
        icon = Icons.Default.Info
    )
}

@Composable
fun PrimaryActionButton(
    text: String,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(8.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = StudioColors.Primary,
            contentColor = Color.White,
            disabledContainerColor = StudioColors.PanelVariant,
            disabledContentColor = StudioColors.TextMuted
        ),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
        modifier = modifier
    ) {
        if (icon != null) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SecondaryActionButton(
    text: String,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    danger: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(
            1.dp,
            if (danger && enabled) StudioColors.AccentRed.copy(alpha = 0.45f) else StudioColors.BorderLight
        ),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = StudioColors.PanelVariant,
            contentColor = if (danger && enabled) StudioColors.AccentRed else StudioColors.TextPrimary,
            disabledContainerColor = StudioColors.Panel,
            disabledContentColor = StudioColors.TextMuted
        ),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        modifier = modifier
    ) {
        if (icon != null) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Loads reference device PNG from Android assets/devices/ safely, falling back to an icon.
 */
@Composable
fun DeviceAssetImage(
    modelId: String,
    kind: DeviceKind,
    topDown: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val assetPath = remember(modelId, kind, topDown) {
        when {
            modelId.equals("s75pro", ignoreCase = true) && topDown -> "devices/s75pro-top.png"
            modelId.equals("s75pro", ignoreCase = true) -> "devices/s75pro.png"
            kind == DeviceKind.MOUSE -> "devices/sc900.png"
            else -> "devices/s75pro.png"
        }
    }
    val bitmap = remember(assetPath) {
        runCatching {
            context.assets.open(assetPath).use { stream ->
                BitmapFactory.decodeStream(stream)?.asImageBitmap()
            }
        }.getOrNull()
    }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = modelId,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = if (kind == DeviceKind.MOUSE) Icons.Default.Mouse else Icons.Default.Keyboard,
                contentDescription = modelId,
                tint = StudioColors.TextSecondary,
                modifier = Modifier.fillMaxSize(0.55f)
            )
        }
    }
}

@Composable
fun EmptyState(
    title: String,
    description: String,
    icon: ImageVector = Icons.Default.UsbOff,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    SettingsCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = StudioColors.TextMuted,
                modifier = Modifier.size(34.dp)
            )
            Text(text = title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = StudioColors.TextPrimary)
            Text(text = description, fontSize = 13.sp, color = StudioColors.TextSecondary)
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(4.dp))
                SecondaryActionButton(text = actionLabel, icon = Icons.Default.Refresh, onClick = onAction)
            }
        }
    }
}

@Composable
fun LoadingState(message: String? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = StudioColors.Primary)
        Spacer(Modifier.width(10.dp))
        Text(text = message ?: I18n.S.commonLoading, fontSize = 13.sp, color = StudioColors.TextSecondary)
    }
}

@Composable
fun ErrorState(message: String, onRetry: (() -> Unit)? = null) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = StudioColors.AccentRed.copy(alpha = 0.08f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, StudioColors.AccentRed.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = StudioColors.AccentRed, modifier = Modifier.size(18.dp))
            Text(text = message, fontSize = 13.sp, color = StudioColors.TextPrimary, modifier = Modifier.weight(1f))
            if (onRetry != null) {
                SecondaryActionButton(text = I18n.S.commonRetry, onClick = onRetry)
            }
        }
    }
}
