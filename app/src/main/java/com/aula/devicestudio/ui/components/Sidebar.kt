package com.aula.devicestudio.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuOpen
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aula.devicestudio.protocol.DeviceDriver
import com.aula.devicestudio.protocol.DeviceInfoResult
import com.aula.devicestudio.protocol.LinkRole
import com.aula.devicestudio.ui.i18n.I18n
import com.aula.devicestudio.ui.model.AppDestination
import com.aula.devicestudio.ui.theme.StudioColors
import com.aula.devicestudio.ui.theme.StudioMotion
import com.aula.devicestudio.usb.UsbConnectionState
import com.aula.devicestudio.usb.UsbDeviceSummary

/**
 * Fixed left desktop Sidebar modeled after AULA Toolkit Sidebar.tsx:
 * - Home destination
 * - DEVICES section with online/offline peripheral list, thumbnails, link indicator, real battery, hover & selected states
 * - Independent vertical scroll and collapse toggle
 */
@Composable
fun Sidebar(
    destination: AppDestination,
    selectedDriverId: String,
    drivers: List<DeviceDriver>,
    connectionState: UsbConnectionState,
    discoveredDevices: List<UsbDeviceSummary>,
    deviceInfoMap: Map<String, DeviceInfoResult>,
    collapsed: Boolean,
    onToggleCollapse: () -> Unit,
    onSelectHome: () -> Unit,
    onSelectDevice: (DeviceDriver) -> Unit,
    onRescanUsb: () -> Unit,
    modifier: Modifier = Modifier
) {
    val width by animateDpAsState(
        targetValue = if (collapsed) 68.dp else 248.dp,
        animationSpec = tween(StudioMotion.LayoutMs, easing = StudioMotion.EaseOutExpo),
        label = "sidebarWidth"
    )
    val connectedSummary = (connectionState as? UsbConnectionState.Connected)?.device

    Row(modifier = modifier.fillMaxHeight()) {
        Column(
            modifier = Modifier
                .width(width)
                .fillMaxHeight()
                .background(StudioColors.SidebarBg)
                .padding(horizontal = 10.dp, vertical = 10.dp)
        ) {
            // Home navigation button
            SidebarHomeRow(
                selected = destination == AppDestination.HOME,
                collapsed = collapsed,
                onClick = onSelectHome
            )

            Spacer(Modifier.height(14.dp))

            // DEVICES section header + Rescan icon
            if (!collapsed) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = I18n.S.navDevicesSection,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.sp,
                        color = StudioColors.TextMuted
                    )
                    IconButton(
                        onClick = onRescanUsb,
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = I18n.S.sidebarRescanTooltip,
                            tint = StudioColors.TextMuted,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            } else {
                HorizontalDivider(color = StudioColors.Border, modifier = Modifier.padding(vertical = 4.dp))
            }

            // Independently scrollable device list (online devices sorted first)
            val sortedDrivers = remember(drivers, connectedSummary, discoveredDevices) {
                drivers.sortedByDescending { d ->
                    val isOnline = connectedSummary?.matchedDriver?.profile?.id == d.profile.id ||
                        discoveredDevices.any { it.matchedDriver?.profile?.id == d.profile.id }
                    if (isOnline) 1 else 0
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                sortedDrivers.forEach { driver ->
                    val profile = driver.profile
                    val matchedConn = connectedSummary?.takeIf { it.matchedDriver?.profile?.id == profile.id }
                    val matchedDiscovered = discoveredDevices.firstOrNull { it.matchedDriver?.profile?.id == profile.id }
                    val isOnline = matchedConn != null
                    val isPluggedUnclaimed = !isOnline && matchedDiscovered != null
                    val role = matchedConn?.linkRole ?: matchedDiscovered?.linkRole
                    val info = deviceInfoMap[profile.id]
                    val active = destination == AppDestination.DEVICE && selectedDriverId == profile.id

                    SidebarDeviceItem(
                        driver = driver,
                        active = active,
                        isOnline = isOnline,
                        isPluggedUnclaimed = isPluggedUnclaimed,
                        linkRole = role,
                        batteryPercent = info?.batteryPercent,
                        charging = info?.charging ?: false,
                        collapsed = collapsed,
                        onClick = { onSelectDevice(driver) }
                    )
                }
            }

            HorizontalDivider(color = StudioColors.Border, modifier = Modifier.padding(vertical = 8.dp))

            // Footer: OTG count + Collapse toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = if (collapsed) Arrangement.Center else Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!collapsed) {
                    Text(
                        text = if (discoveredDevices.isEmpty()) I18n.S.sidebarNoUsbOtg
                        else I18n.S.sidebarUsbOtgCount(discoveredDevices.size),
                        fontSize = 11.sp,
                        color = StudioColors.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 6.dp, end = 4.dp)
                    )
                }
                IconButton(
                    onClick = onToggleCollapse,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = if (collapsed) Icons.Default.Menu else Icons.AutoMirrored.Filled.MenuOpen,
                        contentDescription = I18n.S.sidebarToggleTooltip,
                        tint = StudioColors.TextSecondary,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .width(1.dp)
                .fillMaxHeight()
                .background(StudioColors.Border)
        )
    }
}

@Composable
private fun SidebarHomeRow(
    selected: Boolean,
    collapsed: Boolean,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .hoverable(interaction)
            .clickable(onClick = onClick),
        color = when {
            selected -> StudioColors.PanelVariant
            hovered -> StudioColors.PanelHover
            else -> Color.Transparent
        },
        border = if (selected) BorderStroke(1.dp, StudioColors.BorderLight) else null,
        shape = RoundedCornerShape(10.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (collapsed) 0.dp else 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (collapsed) Arrangement.Center else Arrangement.Start
        ) {
            if (!collapsed && selected) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(16.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(StudioColors.Primary)
                )
                Spacer(Modifier.width(8.dp))
            }
            Icon(
                imageVector = Icons.Default.Home,
                contentDescription = I18n.S.navHome,
                tint = if (selected) StudioColors.Primary else StudioColors.TextSecondary,
                modifier = Modifier.size(18.dp)
            )
            if (!collapsed) {
                Spacer(Modifier.width(10.dp))
                Text(
                    text = I18n.S.navHome,
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (selected) StudioColors.TextPrimary else StudioColors.TextSecondary
                )
            }
        }
    }
}

@Composable
private fun SidebarDeviceItem(
    driver: DeviceDriver,
    active: Boolean,
    isOnline: Boolean,
    isPluggedUnclaimed: Boolean,
    linkRole: LinkRole?,
    batteryPercent: Int?,
    charging: Boolean,
    collapsed: Boolean,
    onClick: () -> Unit
) {
    val p = driver.profile
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val bgColor by animateColorAsState(
        targetValue = when {
            active -> StudioColors.PanelVariant
            hovered -> StudioColors.PanelHover
            else -> Color.Transparent
        },
        animationSpec = tween(StudioMotion.MicroMs),
        label = "sidebarItemBg"
    )
    val onlinePulseAlpha = if (isOnline) {
        val inf = rememberInfiniteTransition(label = "sidebarOnlinePulse")
        inf.animateFloat(
            initialValue = 1f,
            targetValue = 0.4f,
            animationSpec = infiniteRepeatable(tween(1500), RepeatMode.Reverse),
            label = "sidebarDotAlpha"
        ).value
    } else {
        1f
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (isOnline || active || hovered) 1f else 0.72f)
            .clip(RoundedCornerShape(10.dp))
            .hoverable(interaction)
            .clickable(onClick = onClick),
        color = bgColor,
        border = when {
            active -> BorderStroke(1.dp, StudioColors.Primary.copy(alpha = 0.65f))
            hovered -> BorderStroke(1.dp, StudioColors.Border)
            else -> null
        },
        shape = RoundedCornerShape(10.dp)
    ) {
        if (collapsed) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                DeviceAssetImage(
                    modelId = p.id,
                    kind = p.kind,
                    modifier = Modifier.size(34.dp)
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(end = 6.dp)
                        .size(7.dp)
                        .graphicsLayer { alpha = onlinePulseAlpha }
                        .clip(CircleShape)
                        .background(
                            when {
                                isOnline -> StudioColors.AccentGreen
                                isPluggedUnclaimed -> StudioColors.AccentAmber
                                else -> StudioColors.TextMuted
                            }
                        )
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = StudioColors.InputBg,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, StudioColors.Border),
                    modifier = Modifier.size(44.dp)
                ) {
                    DeviceAssetImage(
                        modelId = p.id,
                        kind = p.kind,
                        modifier = Modifier
                            .padding(4.dp)
                            .fillMaxWidth()
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = p.brand,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = StudioColors.TextMuted
                    )
                    Text(
                        text = p.name,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = StudioColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val statusTint = when {
                            isOnline -> StudioColors.AccentGreen
                            isPluggedUnclaimed -> StudioColors.AccentAmber
                            else -> StudioColors.TextMuted
                        }
                        if (isOnline) {
                            Icon(
                                imageVector = if (linkRole == LinkRole.DONGLE) Icons.Default.Radio else Icons.Default.Cable,
                                contentDescription = null,
                                tint = statusTint,
                                modifier = Modifier.size(11.dp)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(statusTint)
                            )
                        }
                        Text(
                            text = when {
                                isOnline -> if (linkRole == LinkRole.DONGLE) "2.4G" else "USB"
                                isPluggedUnclaimed -> I18n.S.statusTapToClaim
                                else -> I18n.S.statusOffline
                            },
                            fontSize = 11.sp,
                            color = statusTint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (batteryPercent != null) {
                            Spacer(Modifier.weight(1f))
                            Icon(
                                imageVector = if (charging) Icons.Default.BatteryChargingFull else Icons.Default.BatteryStd,
                                contentDescription = null,
                                tint = StudioColors.TextSecondary,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = "$batteryPercent%",
                                fontSize = 11.sp,
                                color = StudioColors.TextSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}
