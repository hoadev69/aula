package com.aula.devicestudio.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.DisplaySettings
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aula.devicestudio.protocol.DeviceDriver
import com.aula.devicestudio.protocol.LinkRole
import com.aula.devicestudio.protocol.s75pro.S75ProDriver
import com.aula.devicestudio.protocol.s75pro.S75ProProfile
import com.aula.devicestudio.ui.theme.StudioColors
import com.aula.devicestudio.usb.LogLevel
import com.aula.devicestudio.usb.UsbHostManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Bảng điều khiển màn hình LCD màu TFT 1.14" 135x240 và đồng bộ thời gian.
 */
@Composable
fun ScreenPanel(
    driver: DeviceDriver,
    scope: CoroutineScope,
    usbHostManager: UsbHostManager? = null,
    linkRole: LinkRole = LinkRole.USB,
    isBusy: Boolean = false,
    onSetBusy: ((Boolean) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var screenBrightness by remember { mutableStateOf(5) }
    var uploadProgress by remember { mutableFloatStateOf(0f) }
    var isUploading by remember { mutableStateOf(false) }
    var uploadStatusText by remember { mutableStateOf<String?>(null) }

    val isConnected = usbHostManager != null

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
                    Icon(Icons.Default.DisplaySettings, contentDescription = null, tint = StudioColors.Primary)
                    Text(
                        text = "Màn hình TFT LCD",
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
                        text = "135 × 240 px • RGB565",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = StudioColors.Primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            HorizontalDivider(color = StudioColors.Border, thickness = 1.dp)

            // Mô phỏng màn hình LCD S75 Pro
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = Color(0xFF070B14),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, StudioColors.Border)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 135.dp, height = 180.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF0F172A))
                            .border(BorderStroke(2.dp, StudioColors.Primary.copy(alpha = 0.5f)), RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.DisplaySettings, contentDescription = null, tint = StudioColors.Primary, modifier = Modifier.size(32.dp))
                            Text(text = "AULA S75 Pro", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = StudioColors.TextPrimary)
                            Text(text = "1.14\" 135×240", fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = StudioColors.Primary)
                            Text(text = "Slot: 1 (RTC Active)", fontSize = 9.sp, color = StudioColors.TextMuted)
                        }
                    }
                }
            }

            // 1. ĐỒNG BỘ NGÀY GIỜ ĐỒNG HỒ MÀN HÌNH (THỰC TẾ QUA S75ProDriver.syncTime)
            Text(text = "Đồng bộ ngày giờ đồng hồ LCD:", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = StudioColors.TextMuted)
            Button(
                onClick = {
                    val transport = usbHostManager ?: return@Button
                    val s75 = driver as? S75ProDriver ?: return@Button
                    onSetBusy?.invoke(true)
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) {
                                s75.syncTime(transport, linkRole, slot = 1)
                                transport.log(LogLevel.INFO, "Đã gửi lệnh đồng bộ ngày giờ (RTC Sync) thành công sang bàn phím.")
                            }
                        } catch (e: Exception) {
                            transport.log(LogLevel.ERROR, "Lỗi đồng bộ giờ: ${e.message}")
                        } finally {
                            onSetBusy?.invoke(false)
                        }
                    }
                },
                enabled = !isBusy && isConnected,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.AccessTime, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Đồng bộ ngày giờ đồng hồ TFT (RTC Sync)")
            }

            // 2. NẠP HÌNH ẢNH MẪU TEST LÊN MÀN HÌNH LCD (THỰC TẾ QUA S75ProDriver.uploadScreen)
            Text(text = "Nạp frame hình ảnh lên màn hình LCD (Slot 1):", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = StudioColors.TextMuted)

            if (isUploading) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    LinearProgressIndicator(progress = { uploadProgress }, modifier = Modifier.fillMaxWidth())
                    uploadStatusText?.let {
                        Text(text = it, fontSize = 11.sp, color = StudioColors.Primary)
                    }
                }
            }

            OutlinedButton(
                onClick = {
                    val transport = usbHostManager ?: return@OutlinedButton
                    val s75 = driver as? S75ProDriver ?: return@OutlinedButton
                    isUploading = true
                    uploadProgress = 0f
                    uploadStatusText = "Đang tạo frame gradient mẫu..."
                    onSetBusy?.invoke(true)
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) {
                                // Tạo frame mẫu 135x240 RGB565 (Cyan to Purple gradient)
                                val width = S75ProProfile.Screen.WIDTH
                                val height = S75ProProfile.Screen.HEIGHT
                                val rawRgb565 = ByteArray(width * height * 2)
                                var o = 0
                                for (y in 0 until height) {
                                    val r = ((y.toFloat() / height) * 31).toInt().coerceIn(0, 31)
                                    for (x in 0 until width) {
                                        val b = ((x.toFloat() / width) * 31).toInt().coerceIn(0, 31)
                                        val g = 25
                                        val c565 = (r shl 11) or (g shl 5) or b
                                        rawRgb565[o++] = (c565 and 0xFF).toByte()
                                        rawRgb565[o++] = ((c565 shr 8) and 0xFF).toByte()
                                    }
                                }
                                val testFrame = S75ProProfile.ScreenFrame(pixelsRgb565 = rawRgb565, delayMs = 100)

                                transport.log(LogLevel.INFO, "Bắt đầu truyền frame màn hình (135x240) qua Interrupt...")
                                val ok = s75.uploadScreen(transport, listOf(testFrame), slot = 1) { done, total ->
                                    val progress = if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else 0f
                                    uploadProgress = progress
                                    uploadStatusText = "Đang truyền: $done / $total chunks (${(progress * 100).toInt()}%)"
                                }
                                transport.log(
                                    if (ok) LogLevel.INFO else LogLevel.WARN,
                                    if (ok) "Nạp hình ảnh mẫu lên màn hình LCD hoàn tất." else "Không thể truyền frame LCD."
                                )
                            }
                        } catch (e: Exception) {
                            usbHostManager.log(LogLevel.ERROR, "Lỗi nạp frame màn hình: ${e.message}")
                        } finally {
                            isUploading = false
                            onSetBusy?.invoke(false)
                        }
                    }
                },
                enabled = !isBusy && !isUploading && isConnected,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Nạp hình ảnh mẫu (Gradient Test Frame)")
            }

            // 3. ĐỘ SÁNG MÀN HÌNH LCD
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = "Độ sáng màn hình LCD: $screenBrightness/10", fontSize = 12.sp, color = StudioColors.TextMuted)
                OutlinedButton(
                    onClick = {
                        val transport = usbHostManager ?: return@OutlinedButton
                        val s75 = driver as? S75ProDriver ?: return@OutlinedButton
                        onSetBusy?.invoke(true)
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) {
                                    s75.applySettings(transport, linkRole, mapOf("screenBrightness" to screenBrightness))
                                    transport.log(LogLevel.INFO, "Đã cập nhật độ sáng màn hình: $screenBrightness/10")
                                }
                            } catch (e: Exception) {
                                transport.log(LogLevel.ERROR, "Lỗi cập nhật độ sáng: ${e.message}")
                            } finally {
                                onSetBusy?.invoke(false)
                            }
                        }
                    },
                    enabled = !isBusy && isConnected
                ) {
                    Text("Áp dụng độ sáng", fontSize = 11.sp)
                }
            }
            Slider(
                value = screenBrightness.toFloat(),
                onValueChange = { screenBrightness = it.toInt() },
                valueRange = 0f..10f,
                steps = 9
            )

            // 4. THÔNG SỐ VÀ CẢNH BÁO
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = StudioColors.PanelVariant,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, StudioColors.Border)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(text = "Giao thức màn hình aula04:", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = StudioColors.TextPrimary)
                    Text(text = "• Kích thước: 135 × 240 pixel • RGB565 (2 bytes / pixel)", fontSize = 11.sp, color = StudioColors.TextSecondary)
                    Text(text = "• Header: 256 bytes • Kích thước chunk: 4096 bytes", fontSize = 11.sp, color = StudioColors.TextSecondary)
                    Text(text = "• Số frame GIF tối đa: 141 frames • Slot 1: Active display", fontSize = 11.sp, color = StudioColors.TextSecondary)
                    if (!isConnected) {
                        Text(
                            text = "⚠ Chưa kết nối USB OTG. Hãy cắm dây USB / đầu thu 2.4G và bấm Quét & Kết nối.",
                            fontSize = 11.sp,
                            color = Color(0xFFFBBF24)
                        )
                    }
                }
            }
        }
    }
}
