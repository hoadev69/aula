package com.aula.devicestudio.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuOpen
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aula.devicestudio.protocol.DeviceDriver
import com.aula.devicestudio.protocol.LinkRole
import com.aula.devicestudio.ui.model.StudioTab
import com.aula.devicestudio.ui.theme.StudioColors
import com.aula.devicestudio.usb.UsbConnectionState
import com.aula.devicestudio.usb.UsbDeviceSummary

@Composable
fun Sidebar(
    currentTab: StudioTab,
    onTabSelected: (StudioTab) -> Unit,
    collapsed: Boolean,
    onToggleCollapse: () -> Unit,
    activeDriver: DeviceDriver,
    connectionState: UsbConnectionState,
    discoveredDevices: List<UsbDeviceSummary>,
    onScanAndConnect: () -> Unit,
    onDisconnect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sidebarWidth = if (collapsed) 72.dp else 230.dp

    Surface(
        modifier = modifier
            .width(sidebarWidth)
            .fillMaxHeight(),
        color = StudioColors.Panel,
        border = BorderStroke(1.dp, StudioColors.Border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(8.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Header Brand & Collapse Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (collapsed) Arrangement.Center else Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!collapsed) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(start = 6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(StudioColors.Primary.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Usb,
                                    contentDescription = null,
                                    tint = StudioColors.Primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "AULA STUDIO",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Black,
                                    color = StudioColors.TextPrimary,
                                    letterSpacing = 1.sp
                                )
                                Text(
                                    text = "Samsung DeX Edition",
                                    fontSize = 9.sp,
                                    color = StudioColors.Primary,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = onToggleCollapse,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = if (collapsed) Icons.Default.Menu else Icons.AutoMirrored.Filled.MenuOpen,
                            contentDescription = "Thu gọn/Mở rộng",
                            tint = StudioColors.TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Device Connection Card
                DeviceConnectionStatusCard(
                    connectionState = connectionState,
                    activeDriver = activeDriver,
                    discoveredCount = discoveredDevices.size,
                    collapsed = collapsed,
                    onScan = onScanAndConnect,
                    onDisconnect = onDisconnect
                )

                Spacer(Modifier.height(4.dp))

                // Navigation Items
                StudioTab.entries.forEach { tab ->
                    SidebarNavItem(
                        tab = tab,
                        isSelected = tab == currentTab,
                        collapsed = collapsed,
                        onClick = { onTabSelected(tab) }
                    )
                }
            }

            // Bottom Footer
            if (!collapsed) {
                Surface(
                    color = StudioColors.PanelVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, StudioColors.Border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "DeX Mouse Ready",
                            fontSize = 10.sp,
                            color = StudioColors.AccentGreen,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "v1.0",
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            color = StudioColors.TextMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceConnectionStatusCard(
    connectionState: UsbConnectionState,
    activeDriver: DeviceDriver,
    discoveredCount: Int,
    collapsed: Boolean,
    onScan: () -> Unit,
    onDisconnect: () -> Unit
) {
    val isConnected = connectionState is UsbConnectionState.Connected
    val isAwaiting = connectionState is UsbConnectionState.AwaitingPermission

    val (statusLabel, statusColor) = when {
        isConnected -> "Online" to StudioColors.AccentGreen
        isAwaiting -> "Xin quyền" to StudioColors.AccentAmber
        else -> "Chưa cắm" to StudioColors.TextMuted
    }

    val linkRole = (connectionState as? UsbConnectionState.Connected)?.device?.linkRole ?: LinkRole.USB

    Surface(
        color = if (isConnected) StudioColors.PanelVariant else StudioColors.PanelVariant.copy(alpha = 0.6f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            1.dp,
            if (isConnected) StudioColors.Primary.copy(alpha = 0.5f) else StudioColors.Border
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        if (collapsed) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(contentAlignment = Alignment.TopEnd) {
                    Icon(
                        imageVector = if (linkRole == LinkRole.USB) Icons.Default.Cable else Icons.Default.Radio,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(24.dp)
                    )
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(statusColor)
                    )
                }
                IconButton(onClick = onScan, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.Refresh, contentDescription = "Scan", tint = StudioColors.Primary, modifier = Modifier.size(16.dp))
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = activeDriver.profile.brand,
                        fontSize = 10.sp,
                        color = StudioColors.TextMuted,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(statusColor)
                        )
                        Text(
                            text = statusLabel,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = statusColor
                        )
                    }
                }

                Text(
                    text = activeDriver.profile.name,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = StudioColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (linkRole == LinkRole.USB) Icons.Default.Cable else Icons.Default.Radio,
                            contentDescription = null,
                            tint = StudioColors.Primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = linkRole.label,
                            fontSize = 11.sp,
                            color = StudioColors.TextSecondary
                        )
                    }

                    if (isConnected) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = if (linkRole == LinkRole.USB) Icons.Default.BatteryChargingFull else Icons.Default.BatteryFull,
                                contentDescription = null,
                                tint = StudioColors.AccentGreen,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (linkRole == LinkRole.USB) "Sạc" else "100%",
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                color = StudioColors.TextSecondary
                            )
                        }
                    }
                }

                if (isConnected) {
                    val dev = (connectionState as UsbConnectionState.Connected).device
                    Text(
                        text = "${dev.vidHex}:${dev.pidHex} (if#${connectionState.activeInterfaceIndex})",
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        color = StudioColors.TextMuted
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Button(
                        onClick = onScan,
                        modifier = Modifier
                            .weight(1f)
                            .height(28.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StudioColors.Primary.copy(alpha = 0.2f),
                            contentColor = StudioColors.Primary
                        ),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(12.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isConnected) "Quét lại" else "Kết nối OTG", fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                    }

                    if (isConnected) {
                        Button(
                            onClick = onDisconnect,
                            modifier = Modifier.height(28.dp),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StudioColors.AccentRed.copy(alpha = 0.2f),
                                contentColor = StudioColors.AccentRed
                            ),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text("Ngắt", fontSize = 10.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SidebarNavItem(
    tab: StudioTab,
    isSelected: Boolean,
    collapsed: Boolean,
    onClick: () -> Unit
) {
    val bg = if (isSelected) StudioColors.PanelHover else Color.Transparent
    val border = if (isSelected) BorderStroke(1.dp, StudioColors.Primary.copy(alpha = 0.6f)) else null
    val contentColor = if (isSelected) StudioColors.Primary else StudioColors.TextSecondary

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        color = bg,
        border = border,
        shape = RoundedCornerShape(10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (collapsed) 8.dp else 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (collapsed) Arrangement.Center else Arrangement.Start
        ) {
            Icon(
                imageVector = tab.icon,
                contentDescription = tab.title,
                tint = contentColor,
                modifier = Modifier.size(20.dp)
            )

            if (!collapsed) {
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tab.title,
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) StudioColors.TextPrimary else StudioColors.TextSecondary
                    )
                    Text(
                        text = tab.subtitle,
                        fontSize = 9.sp,
                        color = StudioColors.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
