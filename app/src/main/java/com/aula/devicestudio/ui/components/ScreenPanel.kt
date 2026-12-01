package com.aula.devicestudio.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aula.devicestudio.protocol.DeviceDriver
import com.aula.devicestudio.protocol.LinkRole
import com.aula.devicestudio.protocol.s75pro.S75ProDriver
import com.aula.devicestudio.protocol.s75pro.S75ProProfile
import com.aula.devicestudio.ui.i18n.I18n
import com.aula.devicestudio.ui.theme.StudioColors
import com.aula.devicestudio.usb.LogLevel
import com.aula.devicestudio.usb.UsbHostManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Keyboard Tab 5 — TFT Screen / LCD Manager (Section 8), localized via I18n.S.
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
    val s = I18n.S
    var screenBrightness by remember { mutableStateOf(5) }
    var activeSlot by remember { mutableStateOf(1) }
    var fitMode by remember { mutableStateOf(0) }
    var uploadProgress by remember { mutableFloatStateOf(0f) }
    var isUploading by remember { mutableStateOf(false) }
    var uploadStatusText by remember { mutableStateOf<String?>(null) }

    ContentGrid(
        leftWeight = 1f,
        rightWeight = 1.25f,
        leftContent = {
            SettingsCard(
                title = s.screenPreviewTitle,
                subtitle = s.screenPreviewSubtitle,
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
                                text = s.screenSlotFmt(activeSlot),
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                color = StudioColors.PrimaryLight
                            )
                            Text(
                                text = if (fitMode == 0) s.screenScaleCover else s.screenScaleContain,
                                fontSize = 9.sp,
                                color = StudioColors.TextMuted
                            )
                        }
                    }
                }

                SettingRow(label = s.screenTargetSlotLabel) {
                    SegmentedControl(
                        options = listOf(1 to s.screenSlot1, 2 to s.screenSlot2),
                        selected = activeSlot,
                        onSelect = { activeSlot = it }
                    )
                }

                SettingRow(label = s.screenAspectLabel) {
                    SegmentedControl(
                        options = listOf(0 to s.screenCover, 1 to s.screenFit),
                        selected = fitMode,
                        onSelect = { fitMode = it }
                    )
                }

                HorizontalDivider(color = StudioColors.Border)

                StudioSlider(
                    label = s.screenBrightnessLabel,
                    valueText = "$screenBrightness / 10",
                    value = screenBrightness.toFloat(),
                    onValueChange = { screenBrightness = it.roundToInt().coerceIn(0, 10) },
                    valueRange = 0f..10f,
                    steps = 9
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryActionButton(
                        text = s.screenApplyBrightnessBtn,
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
                        text = s.screenSyncClockBtn,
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
            SettingsCard(
                title = s.screenUploadCardTitle,
                subtitle = s.screenUploadCardSubtitle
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
                        text = s.screenUploadTestBtn,
                        icon = Icons.Default.Upload,
                        enabled = isOnline && !isBusy && !isUploading && linkRole == LinkRole.USB,
                        onClick = {
                            val s75 = driver as? S75ProDriver ?: return@PrimaryActionButton
                            isUploading = true
                            uploadProgress = 0f
                            uploadStatusText = s.screenPreparingFrame
                            val fmtProgress = s.screenUploadingProgressFmt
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
                                            uploadStatusText = fmtProgress(done, total, (p * 100).toInt())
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

                    SecondaryActionButton(
                        text = s.screenChooseMediaBtn,
                        icon = Icons.Default.Image,
                        enabled = false,
                        onClick = {
                            onPlaceholderNotice(s.screenChooseMediaNotice)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                if (linkRole == LinkRole.DONGLE) {
                    Text(
                        text = s.screenUsbRequiredNote,
                        fontSize = 11.sp,
                        color = StudioColors.AccentAmber
                    )
                }
            }

            SettingsCard(
                title = s.screenLibraryTitle,
                subtitle = s.screenLibrarySubtitle,
                headerRight = { UnintegratedBadge(s.screenLibraryUnintegrated) }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    listOf(s.screenLibSlot1, s.screenLibSlot2, s.screenLibEmpty).forEachIndexed { idx, label ->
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
                                    color = StudioColors.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    )
}
