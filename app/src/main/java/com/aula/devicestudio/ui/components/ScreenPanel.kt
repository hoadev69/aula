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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.DisplaySettings
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import kotlin.math.roundToInt

/**
 * Keyboard Tab 5 — TFT Screen / LCD Manager (Section 8).
 * Preserves real S75ProDriver.syncTime, uploadScreen (test RGB565 frame), and applySettings brightness,
 * while clearly marking GIF/Image file decoder & media library persistence as UI Foundation.
 */
@Composable
fun ScreenPanel(
    driver: DeviceDriver,
    scope: CoroutineScope,
    usbHostManager: UsbHostManager,
    isOnline: Boolean,
    linkRole: LinkRole,
    isBusy: Boolean,
    onSetBusy: (Boolean) -> Unit,
    onPlaceholderNotice: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var screenBrightness by remember { mutableStateOf(5) }
    var activeSlot by remember { mutableStateOf(1) }
    var fitMode by remember { mutableStateOf(0) } // 0 = Cover, 1 = Fit
    var uploadProgress by remember { mutableFloatStateOf(0f) }
    var isUploading by remember { mutableStateOf(false) }
    var uploadStatusText by remember { mutableStateOf<String?>(null) }

    ContentGrid(
        leftWeight = 1f,
        rightWeight = 1.25f,
        leftContent = {
            // 1. TFT 1.14" 135x240 Preview Card + Preview Mode Controls
            SettingsCard(
                title = "TFT Display Preview",
                subtitle = "1.14\" IPS · 135 × 240 px · RGB565",
                modifier = modifier
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(StudioColors.InputBg)
                        .border(1.dp, StudioColors.Border, RoundedCornerShape(10.dp))
                        .padding(vertical = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 135.dp, height = 220.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF090C12))
                            .border(2.dp, StudioColors.Primary.copy(alpha = 0.65f), RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DisplaySettings,
                                contentDescription = null,
                                tint = StudioColors.Primary,
                                modifier = Modifier.size(30.dp)
                            )
                            Text(
                                text = "AULA S75 PRO",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = StudioColors.TextPrimary
                            )
                            Text(
                                text = "SLOT $activeSlot · 135×240",
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                color = StudioColors.PrimaryLight
                            )
                            Text(
                                text = if (fitMode == 0) "Scale: Cover" else "Scale: Contain",
                                fontSize = 9.sp,
                                color = StudioColors.TextMuted
                            )
                        }
                    }
                }

                SettingRow(label = "Preview Target Slot") {
                    SegmentedControl(
                        options = listOf(1 to "Slot 1", 2 to "Slot 2"),
                        selected = activeSlot,
                        onSelect = { activeSlot = it }
                    )
                }

                SettingRow(label = "Aspect Scaling") {
                    SegmentedControl(
                        options = listOf(0 to "Cover", 1 to "Fit"),
                        selected = fitMode,
                        onSelect = { fitMode = it }
                    )
                }

                HorizontalDivider(color = StudioColors.Border)

                StudioSlider(
                    label = "Screen Brightness",
                    valueText = "$screenBrightness / 10",
                    value = screenBrightness.toFloat(),
                    onValueChange = { screenBrightness = it.roundToInt().coerceIn(0, 10) },
                    valueRange = 0f..10f,
                    steps = 9
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryActionButton(
                        text = "Apply Brightness",
                        enabled = isOnline && !isBusy,
                        onClick = {
                            val s75 = driver as? S75ProDriver ?: return@SecondaryActionButton
                            onSetBusy(true)
                            scope.launch {
                                try {
                                    withContext(Dispatchers.IO) {
                                        s75.applySettings(
                                            usbHostManager,
                                            linkRole,
                                            mapOf("screenBrightness" to screenBrightness)
                                        )
                                        usbHostManager.log(LogLevel.INFO, "Updated TFT brightness: $screenBrightness/10")
                                    }
                                } catch (e: Exception) {
                                    usbHostManager.log(LogLevel.ERROR, "Brightness error: ${e.message}")
                                } finally {
                                    onSetBusy(false)
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )

                    PrimaryActionButton(
                        text = "Sync Clock",
                        icon = Icons.Default.AccessTime,
                        enabled = isOnline && !isBusy,
                        onClick = {
                            val s75 = driver as? S75ProDriver ?: return@PrimaryActionButton
                            onSetBusy(true)
                            scope.launch {
                                try {
                                    withContext(Dispatchers.IO) {
                                        s75.syncTime(usbHostManager, linkRole, slot = activeSlot)
                                        usbHostManager.log(LogLevel.INFO, "RTC Clock synced to TFT Slot $activeSlot")
                                    }
                                } catch (e: Exception) {
                                    usbHostManager.log(LogLevel.ERROR, "RTC Sync error: ${e.message}")
                                } finally {
                                    onSetBusy(false)
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        rightContent = {
            // 2. Upload Area (Real RGB565 Test Frame Upload + Placeholder File Picker)
            SettingsCard(
                title = "Frame & Animation Upload",
                subtitle = "Max 141 frames · 4096-byte USB Interrupt chunks · Min 30ms frame delay"
            ) {
                if (isUploading) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LinearProgressIndicator(
                            progress = { uploadProgress },
                            color = StudioColors.Primary,
                            trackColor = StudioColors.BorderLight,
                            modifier = Modifier.fillMaxWidth()
                        )
                        uploadStatusText?.let {
                            Text(text = it, fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = StudioColors.PrimaryLight)
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryActionButton(
                        text = "Upload RGB565 Test Frame",
                        icon = Icons.Default.Upload,
                        enabled = isOnline && !isBusy && !isUploading && linkRole == LinkRole.USB,
                        onClick = {
                            val s75 = driver as? S75ProDriver ?: return@PrimaryActionButton
                            isUploading = true
                            uploadProgress = 0f
                            uploadStatusText = "Preparing 135×240 RGB565 frame…"
                            onSetBusy(true)
                            scope.launch {
                                try {
                                    withContext(Dispatchers.IO) {
                                        val width = S75ProProfile.Screen.WIDTH
                                        val height = S75ProProfile.Screen.HEIGHT
                                        val rawRgb565 = ByteArray(width * height * 2)
                                        var o = 0
                                        for (y in 0 until height) {
                                            val r = ((y.toFloat() / height) * 31).toInt().coerceIn(0, 31)
                                            for (x in 0 until width) {
                                                val b = ((x.toFloat() / width) * 31).toInt().coerceIn(0, 31)
                                                val g = 12
                                                val c565 = (r shl 11) or (g shl 5) or b
                                                rawRgb565[o++] = (c565 and 0xFF).toByte()
                                                rawRgb565[o++] = ((c565 shr 8) and 0xFF).toByte()
                                            }
                                        }
                                        val frame = S75ProProfile.ScreenFrame(pixelsRgb565 = rawRgb565, delayMs = 100)
                                        val ok = s75.uploadScreen(usbHostManager, listOf(frame), slot = activeSlot) { done, total ->
                                            val p = if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else 0f
                                            uploadProgress = p
                                            uploadStatusText = "Uploading: %d / %d chunks (%d%%)".format(done, total, (p * 100).toInt())
                                        }
                                        usbHostManager.log(
                                            if (ok) LogLevel.INFO else LogLevel.WARN,
                                            if (ok) "TFT test frame uploaded to Slot $activeSlot" else "TFT frame upload aborted"
                                        )
                                    }
                                } catch (e: Exception) {
                                    usbHostManager.log(LogLevel.ERROR, "TFT upload error: ${e.message}")
                                } finally {
                                    isUploading = false
                                    onSetBusy(false)
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )

                    // TODO(Phase-ScreenMedia): Wire Android Photo Picker + GIF frame decoder -> S75ProProfile.rgbaToRgb565
                    SecondaryActionButton(
                        text = "Choose Image / GIF (TODO)",
                        icon = Icons.Default.Image,
                        enabled = false,
                        onClick = {
                            onPlaceholderNotice("Image/GIF decoder chưa tích hợp trong giai đoạn UI Foundation.")
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                if (linkRole == LinkRole.DONGLE) {
                    Text(
                        text = "Note: Bulk TFT frame upload requires USB Wired mode (aula04 4KB chunks).",
                        fontSize = 11.sp,
                        color = StudioColors.AccentAmber
                    )
                }
            }

            // 3. Image / GIF Library & Media Management Area (UI Foundation Shell)
            SettingsCard(
                title = "Image / GIF Library & Media Slots",
                subtitle = "Local media management workspace",
                headerRight = { UnintegratedBadge("UI Shell · Chưa nối Media Library") }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    listOf("Slot 1 · System Status", "Slot 2 · Custom Art", "Library · Empty").forEachIndexed { idx, label ->
                        Surface(
                            modifier = Modifier.weight(1f),
                            color = StudioColors.InputBg,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(
                                1.dp,
                                if (idx + 1 == activeSlot) StudioColors.Primary.copy(alpha = 0.6f) else StudioColors.Border
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Image,
                                    contentDescription = null,
                                    tint = StudioColors.TextMuted,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = label,
                                    fontSize = 11.sp,
                                    color = StudioColors.TextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    )
}
