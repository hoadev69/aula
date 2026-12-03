package io.github.hoadev69.aulaandroid.ui.components

import android.hardware.usb.UsbDevice
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.hoadev69.aulaandroid.protocol.DeviceDriver
import io.github.hoadev69.aulaandroid.protocol.DeviceInfoResult
import io.github.hoadev69.aulaandroid.protocol.DeviceKind
import io.github.hoadev69.aulaandroid.protocol.LinkRole
import io.github.hoadev69.aulaandroid.ui.i18n.I18n
import io.github.hoadev69.aulaandroid.ui.theme.StudioColors
import io.github.hoadev69.aulaandroid.usb.UsbConnectionState
import io.github.hoadev69.aulaandroid.usb.UsbDeviceSummary
import java.util.Calendar

/**
 * Desktop peripheral manager HomeScreen modeled after AULA Toolkit Home.tsx (Section 6),
 * fully localized via I18n.S.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    drivers: List<DeviceDriver>,
    connectionState: UsbConnectionState,
    discoveredDevices: List<UsbDeviceSummary>,
    deviceInfoMap: Map<String, DeviceInfoResult>,
    activeProfileIndex: Int,
    profiles: List<Pair<Int, String>>,
    onSelectProfile: (Int) -> Unit,
    onConfigureDevice: (DeviceDriver) -> Unit,
    onRescanUsb: () -> Unit,
    onConnectSpecificUsb: (UsbDevice) -> Unit,
    onDisconnectUsb: () -> Unit,
    onInspectCandidateUsb: (DeviceDriver) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val s = I18n.S
    val connectedSummary = (connectionState as? UsbConnectionState.Connected)?.device
    // Home lists only physically connected devices that have an implemented driver.
    val connectedDrivers = remember(drivers, connectedSummary) {
        drivers.filter { d -> connectedSummary?.matchedDriver?.profile?.id == d.profile.id }
    }
    val onlineCount = connectedDrivers.size
    val supportedDiscovered = remember(discoveredDevices) { discoveredDevices.filter { it.matchedDriver != null } }
    val candidateDiscovered = remember(discoveredDevices) {
        discoveredDevices.filter { it.matchedDriver == null && it.candidateDriver != null }
    }
    val hour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val greeting = when {
        hour < 6 -> s.greetNight
        hour < 12 -> s.greetMorning
        hour < 18 -> s.greetAfternoon
        else -> s.greetEvening
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        // 1. Welcome & Connected Summary Banner
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(StudioColors.PrimaryGlow),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(StudioColors.Primary),
                    contentAlignment = Alignment.Center
                ) {
                    Text("A", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Black)
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = s.homeSuiteSubtitle,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.1.sp,
                    color = StudioColors.PrimaryLight
                )
                Text(
                    text = greeting,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = StudioColors.TextPrimary
                )
                Text(
                    text = if (connectedSummary != null && connectedSummary.matchedDriver != null) {
                        val linkText = if (connectedSummary.linkRole == LinkRole.USB) s.statusUsbWired else s.statusWireless24G
                        "${connectedSummary.matchedDriver.profile.name} · $linkText (${connectedSummary.vidHex}:${connectedSummary.pidHex})"
                    } else if (supportedDiscovered.isNotEmpty()) {
                        s.homeUsbDetectedHint(supportedDiscovered.size)
                    } else {
                        s.homeNoDeviceHint
                    },
                    fontSize = 13.sp,
                    color = StudioColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = onlineCount.toString(),
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = if (onlineCount > 0) StudioColors.AccentGreen else StudioColors.TextMuted
                )
                Text(
                    text = s.homeConnectedLabel,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp,
                    color = StudioColors.TextMuted
                )
            }
        }

        HorizontalDivider(color = StudioColors.Border, thickness = 1.dp)

        // 2. Supported Devices Grid Header + Rescan Action
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    text = s.homeDevicesTitle,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = StudioColors.TextPrimary
                )
                Text(
                    text = s.homeDevicesSubtitle,
                    fontSize = 12.sp,
                    color = StudioColors.TextMuted
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (connectionState is UsbConnectionState.Connected) {
                    SecondaryActionButton(
                        text = s.homeDisconnect,
                        onClick = onDisconnectUsb
                    )
                }
                SecondaryActionButton(
                    text = s.homeRescanUsb,
                    icon = Icons.Default.Refresh,
                    onClick = onRescanUsb
                )
            }
        }

        // 3. Professional 2-Column Device Cards Grid
        if (connectedDrivers.isEmpty()) {
            SettingsCard(title = s.homeDevicesTitle) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Default.Usb, contentDescription = null, tint = StudioColors.TextMuted, modifier = Modifier.size(22.dp))
                    Text(text = s.homeNoDeviceHint, fontSize = 12.sp, color = StudioColors.TextSecondary)
                }
            }
        } else BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val twoColumn = maxWidth >= 780.dp
            if (twoColumn) {
                val rows = connectedDrivers.chunked(2)
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    rows.forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            pair.forEach { drv ->
                                HomeDeviceCard(
                                    driver = drv,
                                    connectionState = connectionState,
                                    info = deviceInfoMap[drv.profile.id],
                                    activeProfileIndex = activeProfileIndex,
                                    profiles = profiles,
                                    onSelectProfile = onSelectProfile,
                                    onConfigure = { onConfigureDevice(drv) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    connectedDrivers.forEach { drv ->
                        HomeDeviceCard(
                            driver = drv,
                            connectionState = connectionState,
                            info = deviceInfoMap[drv.profile.id],
                            activeProfileIndex = activeProfileIndex,
                            profiles = profiles,
                            onSelectProfile = onSelectProfile,
                            onConfigure = { onConfigureDevice(drv) }
                        )
                    }
                }
            }
        }

        // 4. Live USB OTG Bus Summary
        SettingsCard(
            title = s.homeOtgBusTitle(supportedDiscovered.size + candidateDiscovered.size),
            subtitle = s.homeOtgBusSubtitle
        ) {
            if (supportedDiscovered.isEmpty() && candidateDiscovered.isEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Default.Usb, contentDescription = null, tint = StudioColors.TextMuted, modifier = Modifier.size(22.dp))
                    Text(
                        text = s.homeOtgEmptyHint,
                        fontSize = 12.sp,
                        color = StudioColors.TextSecondary
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    supportedDiscovered.forEach { dev ->
                        val isClaimed = connectedSummary?.device?.deviceId == dev.device.deviceId
                        val interaction = remember { MutableInteractionSource() }
                        val hovered by interaction.collectIsHoveredAsState()
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .hoverable(interaction)
                                .clickable { onConnectSpecificUsb(dev.device) },
                            color = when {
                                isClaimed -> StudioColors.PrimaryGlow
                                hovered -> StudioColors.PanelHover
                                else -> StudioColors.InputBg
                            },
                            border = BorderStroke(
                                1.dp,
                                if (isClaimed) StudioColors.Primary.copy(alpha = 0.6f) else StudioColors.Border
                            ),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f).padding(end = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "${dev.productName} (${dev.manufacturerName})",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = StudioColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = s.homeOtgInterfacesFmt(dev.vidHex, dev.pidHex, dev.interfaces.size),
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = StudioColors.TextSecondary
                                    )
                                }
                                StatusBadge(
                                    text = if (isClaimed) s.statusClaimed else s.statusClickToConnect,
                                    color = if (isClaimed) StudioColors.AccentGreen else StudioColors.PrimaryLight
                                )
                            }
                        }
                    }
                    candidateDiscovered.forEach { dev ->
                        val cand = dev.candidateDriver ?: return@forEach
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onInspectCandidateUsb(cand) },
                            color = StudioColors.InputBg,
                            border = BorderStroke(1.dp, StudioColors.AccentAmber.copy(alpha = 0.45f)),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f).padding(end = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "${cand.profile.brand} ${cand.profile.name} · ${dev.productName}",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = StudioColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${s.homeOtgInterfacesFmt(dev.vidHex, dev.pidHex, dev.interfaces.size)} · ${dev.candidateUsbRule?.role?.label ?: "USB"}",
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = StudioColors.TextSecondary
                                    )
                                }
                                StatusBadge(
                                    text = "UNVERIFIED CANDIDATE",
                                    color = StudioColors.AccentAmber
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeDeviceCard(
    driver: DeviceDriver,
    connectionState: UsbConnectionState,
    info: DeviceInfoResult?,
    activeProfileIndex: Int,
    profiles: List<Pair<Int, String>>,
    onSelectProfile: (Int) -> Unit,
    onConfigure: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = I18n.S
    val p = driver.profile
    val connectedSummary = (connectionState as? UsbConnectionState.Connected)?.device
    val isOnline = connectedSummary?.matchedDriver?.profile?.id == p.id
    val isAwaiting = (connectionState as? UsbConnectionState.AwaitingPermission)?.device?.matchedDriver?.profile?.id == p.id
    val kindLabel = if (p.kind == DeviceKind.MOUSE) s.deviceKindMouse else s.deviceKindKeyboard

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = StudioColors.Panel,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (isOnline) StudioColors.Primary.copy(alpha = 0.5f) else StudioColors.Border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = StudioColors.InputBg,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, StudioColors.Border),
                modifier = Modifier.size(96.dp)
            ) {
                DeviceAssetImage(
                    modelId = p.id,
                    kind = p.kind,
                    modifier = Modifier
                        .padding(8.dp)
                        .fillMaxSize()
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "${p.brand} · $kindLabel",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.sp,
                        color = StudioColors.TextMuted
                    )
                    Text(
                        text = p.name,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = StudioColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ConnectionBadge(
                        isOnline = isOnline,
                        linkRole = connectedSummary?.linkRole,
                        isAwaitingPermission = isAwaiting
                    )
                    BatteryIndicator(
                        percent = info?.batteryPercent,
                        charging = info?.charging ?: false
                    )
                    StatusBadge(
                        text = if (p.verified) s.homeProtocolBadge(p.protocolName) else s.homeStubBadge(p.protocolName),
                        color = if (p.verified) StudioColors.TextSecondary else StudioColors.AccentAmber,
                        icon = if (p.kind == DeviceKind.MOUSE) Icons.Default.Mouse else Icons.Default.Keyboard
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (p.verified) {
                        StudioSelect(
                            options = profiles,
                            selected = activeProfileIndex,
                            onSelect = onSelectProfile,
                            minWidth = 128.dp
                        )
                    } else {
                        Spacer(Modifier.width(4.dp))
                    }

                    PrimaryActionButton(
                        text = s.homeConfigure,
                        icon = Icons.AutoMirrored.Filled.ArrowForward,
                        onClick = onConfigure
                    )
                }
            }
        }
    }
}
