package com.aula.devicestudio.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aula.devicestudio.protocol.DeviceDriver
import com.aula.devicestudio.protocol.LinkRole
import com.aula.devicestudio.protocol.s75pro.S75ProDriver
import com.aula.devicestudio.protocol.s75pro.S75ProProfile
import com.aula.devicestudio.ui.model.PaintTool
import com.aula.devicestudio.ui.theme.StudioColors
import com.aula.devicestudio.usb.LogLevel
import com.aula.devicestudio.usb.UsbHostManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val PRESET_COLORS = listOf(
    Triple(0, 229, 255),   // Cyan #00E5FF
    Triple(167, 139, 250), // Purple #A78BFA
    Triple(74, 222, 128),  // Green #4ADE80
    Triple(248, 113, 113), // Red #F87171
    Triple(251, 191, 36),  // Amber #FBBF24
    Triple(255, 255, 255), // White #FFFFFF
    Triple(249, 115, 22),  // Orange #F97316
    Triple(236, 72, 153)   // Pink #EC4899
)

/**
 * Bảng điều khiển hiệu ứng ánh sáng RGB và LED từng phím cho Samsung DeX.
 */
@Composable
fun LightingPanel(
    driver: DeviceDriver,
    scope: CoroutineScope,
    usbHostManager: UsbHostManager? = null,
    linkRole: LinkRole = LinkRole.USB,
    perKeyColors: Map<Int, Triple<Int, Int, Int>> = emptyMap(),
    onUpdatePerKeyColors: ((Map<Int, Triple<Int, Int, Int>>) -> Unit)? = null,
    primaryColor: Triple<Int, Int, Int> = Triple(0, 229, 255),
    onSelectPrimaryColor: ((Triple<Int, Int, Int>) -> Unit)? = null,
    paintTool: PaintTool = PaintTool.SELECT,
    onSelectPaintTool: ((PaintTool) -> Unit)? = null,
    isBusy: Boolean = false,
    onSetBusy: ((Boolean) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var selectedMode by remember {
        mutableStateOf(
            S75ProProfile.LIGHT_MODES.firstOrNull() ?: S75ProProfile.LightModeDef(1, "Static", 0x31)
        )
    }
    var selectedBarMode by remember {
        mutableStateOf(
            S75ProProfile.BAR_MODES.firstOrNull() ?: S75ProProfile.BarModeDef(0x20, "Flowing")
        )
    }
    var brightness by remember { mutableStateOf(5) }
    var speed by remember { mutableStateOf(3) }
    var modeDropdownExpanded by remember { mutableStateOf(false) }
    var barDropdownExpanded by remember { mutableStateOf(false) }

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = StudioColors.Panel),
        border = BorderStroke(1.dp, StudioColors.Border),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.ColorLens, contentDescription = null, tint = StudioColors.Primary)
                    Text(
                        text = "Hiệu ứng Ánh sáng (RGB)",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = StudioColors.TextPrimary
                    )
                }
                Surface(
                    color = StudioColors.PanelVariant,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, StudioColors.Border)
                ) {
                    Text(
                        text = driver.profile.name,
                        fontSize = 11.sp,
                        color = StudioColors.TextSecondary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            HorizontalDivider(color = StudioColors.Border, thickness = 1.dp)

            // 1. CHỌN CHẾ ĐỘ LED BÀN PHÍM
            Text(text = "Chế độ LED nền (19 hiệu ứng)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = StudioColors.TextMuted)
            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { modeDropdownExpanded = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(text = "${selectedMode.mode}. ${selectedMode.name}", fontSize = 13.sp)
                }
                DropdownMenu(
                    expanded = modeDropdownExpanded,
                    onDismissRequest = { modeDropdownExpanded = false }
                ) {
                    S75ProProfile.LIGHT_MODES.forEach { m ->
                        DropdownMenuItem(
                            text = { Text("${m.mode}. ${m.name}") },
                            onClick = {
                                selectedMode = m
                                modeDropdownExpanded = false
                            }
                        )
                    }
                }
            }

            // 2. THANH TRƯỢT ĐỘ SÁNG & TỐC ĐỘ
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "Độ sáng: $brightness/10", fontSize = 12.sp, color = StudioColors.TextMuted)
                    Slider(
                        value = brightness.toFloat(),
                        onValueChange = { brightness = it.toInt() },
                        valueRange = 0f..10f,
                        steps = 9
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "Tốc độ: $speed/10", fontSize = 12.sp, color = StudioColors.TextMuted)
                    Slider(
                        value = speed.toFloat(),
                        onValueChange = { speed = it.toInt() },
                        valueRange = 0f..10f,
                        steps = 9
                    )
                }
            }

            // 3. BẢNG MÀU SẮC CHỦ ĐẠO (PRIMARY COLOR PALETTE)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(text = "Màu sắc chọn / Bút vẽ phím:", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = StudioColors.TextMuted)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PRESET_COLORS.forEach { c ->
                        val isCurrent = primaryColor == c
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(c.first, c.second, c.third))
                                .clickable { onSelectPrimaryColor?.invoke(c) },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isCurrent) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(if (c.first > 200 && c.second > 200 && c.third > 200) Color.Black else Color.White)
                                )
                            }
                        }
                    }
                }
            }

            // 4. CHẾ ĐỘ VIỀN CẠNH (SIDE BAR)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(text = "Đèn viền cạnh (Side Bar):", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = StudioColors.TextMuted)
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { barDropdownExpanded = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(text = "Viền: %s (0x%02X)".format(selectedBarMode.name, selectedBarMode.mode), fontSize = 13.sp)
                    }
                    DropdownMenu(
                        expanded = barDropdownExpanded,
                        onDismissRequest = { barDropdownExpanded = false }
                    ) {
                        S75ProProfile.BAR_MODES.forEach { b ->
                            DropdownMenuItem(
                                text = { Text("%s (0x%02X)".format(b.name, b.mode)) },
                                onClick = {
                                    selectedBarMode = b
                                    barDropdownExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            // 5. CÁC NÚT THAO TÁC ÁP DỤNG XUỐNG THIẾT BỊ
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        val transport = usbHostManager ?: return@Button
                        onSetBusy?.invoke(true)
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) {
                                    (driver as? S75ProDriver)?.applyLighting(
                                        transport = transport,
                                        linkRole = linkRole,
                                        mode = selectedMode.mode,
                                        r = primaryColor.first,
                                        g = primaryColor.second,
                                        b = primaryColor.third,
                                        colorful = selectedMode.mode in listOf(6, 8, 11, 12, 13),
                                        brightness = brightness,
                                        speed = speed
                                    )
                                    transport.log(LogLevel.INFO, "Đã áp dụng hiệu ứng LED: ${selectedMode.name} (độ sáng=$brightness, tốc độ=$speed)")
                                }
                            } catch (e: Exception) {
                                transport.log(LogLevel.ERROR, "Lỗi áp dụng LED: ${e.message}")
                            } finally {
                                onSetBusy?.invoke(false)
                            }
                        }
                    },
                    enabled = !isBusy && usbHostManager != null,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.FlashOn, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Áp dụng hiệu ứng LED nền")
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val transport = usbHostManager ?: return@OutlinedButton
                            onSetBusy?.invoke(true)
                            scope.launch {
                                try {
                                    withContext(Dispatchers.IO) {
                                        (driver as? S75ProDriver)?.applyBarLight(
                                            transport = transport,
                                            linkRole = linkRole,
                                            mode = selectedBarMode.mode
                                        )
                                        transport.log(LogLevel.INFO, "Đã đổi Side Bar mode sang: ${selectedBarMode.name}")
                                    }
                                } catch (e: Exception) {
                                    transport.log(LogLevel.ERROR, "Lỗi viền cạnh: ${e.message}")
                                } finally {
                                    onSetBusy?.invoke(false)
                                }
                            }
                        },
                        enabled = !isBusy && usbHostManager != null,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Áp dụng viền cạnh", fontSize = 12.sp)
                    }

                    OutlinedButton(
                        onClick = {
                            val transport = usbHostManager ?: return@OutlinedButton
                            onSetBusy?.invoke(true)
                            scope.launch {
                                try {
                                    withContext(Dispatchers.IO) {
                                        (driver as? S75ProDriver)?.applyPerKeyColors(
                                            transport = transport,
                                            linkRole = linkRole,
                                            colors = perKeyColors,
                                            brightness = brightness
                                        )
                                        transport.log(LogLevel.INFO, "Đã ghi Per-Key RGB (${perKeyColors.size} phím đã tô màu)")
                                    }
                                } catch (e: Exception) {
                                    transport.log(LogLevel.ERROR, "Lỗi Per-Key: ${e.message}")
                                } finally {
                                    onSetBusy?.invoke(false)
                                }
                            }
                        },
                        enabled = !isBusy && usbHostManager != null,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Ghi Per-Key RGB", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
