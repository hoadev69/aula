package io.github.hoadev69.aulaandroid.ui.components

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DisplaySettings
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.hoadev69.aulaandroid.protocol.DeviceDriver
import io.github.hoadev69.aulaandroid.protocol.LinkRole
import io.github.hoadev69.aulaandroid.protocol.s75pro.DecodedTftMedia
import io.github.hoadev69.aulaandroid.protocol.s75pro.S75ProDriver
import io.github.hoadev69.aulaandroid.protocol.s75pro.S75ProProfile
import io.github.hoadev69.aulaandroid.protocol.s75pro.bitmapToScreenFrame
import io.github.hoadev69.aulaandroid.protocol.s75pro.decodeTftMediaUri
import io.github.hoadev69.aulaandroid.protocol.s75pro.renderTftScaledBitmap
import io.github.hoadev69.aulaandroid.ui.i18n.I18n
import io.github.hoadev69.aulaandroid.ui.theme.StudioColors
import io.github.hoadev69.aulaandroid.usb.LogLevel
import io.github.hoadev69.aulaandroid.usb.UsbHostManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Keyboard Tab 5 — TFT Screen / LCD Manager (Section 8), localized via I18n.S.
 * Aligned with ref-aulatoolkit S75 Pro (135x240 RGB565, USB-only 4KB chunks, max 141 frames).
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
    val context = LocalContext.current

    var activeSlot by remember { mutableStateOf(1) }
    var fitMode by remember { mutableStateOf(0) } // 0 = Cover, 1 = Fit
    var selectedMedia by remember { mutableStateOf<DecodedTftMedia?>(null) }
    var selectedFrameLimit by remember { mutableStateOf(S75ProProfile.Screen.MAX_FRAMES) }
    var previewFrameIdx by remember { mutableStateOf(0) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var uploadedSlot by remember { mutableStateOf<Int?>(null) }
    var isDecoding by remember { mutableStateOf(false) }
    var mediaError by remember { mutableStateOf<String?>(null) }
    var uploadError by remember { mutableStateOf<String?>(null) }

    var uploadProgress by remember { mutableFloatStateOf(0f) }
    var isUploading by remember { mutableStateOf(false) }
    var uploadCancelled by remember { mutableStateOf(false) }
    var uploadJob by remember { mutableStateOf<Job?>(null) }
    var uploadStatusText by remember { mutableStateOf<String?>(null) }

    val decodedFrames = selectedMedia?.frames.orEmpty()
    val activeFrames = remember(decodedFrames, selectedFrameLimit) {
        if (decodedFrames.isEmpty()) emptyList()
        else decodedFrames.take(selectedFrameLimit.coerceIn(1, decodedFrames.size))
    }

    // Animate multi-frame GIF preview smoothly without triggering any USB writes
    LaunchedEffect(activeFrames) {
        previewFrameIdx = 0
        if (activeFrames.size <= 1) return@LaunchedEffect
        while (true) {
            val delayMs = activeFrames.getOrNull(previewFrameIdx)?.delayMs?.toLong()?.coerceIn(30L, 500L) ?: 100L
            delay(delayMs)
            previewFrameIdx = (previewFrameIdx + 1) % activeFrames.size
        }
    }

    // Re-render 135x240 preview bitmap whenever frame index or Cover/Fit scaling changes
    LaunchedEffect(activeFrames, previewFrameIdx, fitMode) {
        val src = activeFrames.getOrNull(previewFrameIdx)?.bitmap
        previewBitmap = if (src != null) {
            withContext(Dispatchers.Default) {
                renderTftScaledBitmap(src, coverMode = fitMode == 0)
            }
        } else {
            null
        }
    }

    // Cancel any active upload on disconnect or when leaving the screen
    LaunchedEffect(isOnline) {
        if (!isOnline && isUploading) {
            uploadCancelled = true
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            uploadCancelled = true
            uploadJob?.cancel()
        }
    }

    val pickMediaLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        mediaError = null
        uploadError = null
        isDecoding = true
        scope.launch {
            val decoded = withContext(Dispatchers.IO) {
                runCatching { decodeTftMediaUri(context, uri) }
            }
            isDecoding = false
            decoded.onSuccess { media ->
                selectedMedia = media
                selectedFrameLimit = media.frames.size.coerceAtMost(S75ProProfile.Screen.MAX_FRAMES)
                uploadedSlot = null
                previewFrameIdx = 0
            }.onFailure { err ->
                mediaError = "${s.screenInvalidImageErr}: ${err.message ?: ""}".trim()
                usbHostManager.log(LogLevel.ERROR, "TFT media decode error: ${err.message}")
            }
        }
    }

    ContentGrid(
        leftWeight = 1f,
        rightWeight = 1.25f,
        leftContent = {
            SettingsCard(
                title = s.screenPreviewTitle,
                subtitle = s.screenPreviewSubtitle,
                headerRight = {
                    val badgeSlot = uploadedSlot
                    if (badgeSlot != null) {
                        StatusBadge(text = s.screenPreviewUploadedBadge(badgeSlot), color = StudioColors.PrimaryLight)
                    } else {
                        StatusBadge(text = s.screenPreviewDraftBadge, color = StudioColors.TextSecondary)
                    }
                },
                modifier = modifier
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(StudioColors.InputBg)
                        .border(1.dp, StudioColors.Border, RoundedCornerShape(10.dp))
                        .padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    // Exact 135 x 240 px aspect ratio matching S75 Pro 1.14" TFT
                    Box(
                        modifier = Modifier
                            .size(width = 135.dp, height = 240.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.Black)
                            .border(2.dp, StudioColors.Primary.copy(alpha = 0.65f), RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        val bmp = previewBitmap
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = s.screenPreviewTitle,
                                contentScale = ContentScale.FillBounds,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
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
                }

                selectedMedia?.let { media ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = media.fileName,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = StudioColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = s.screenSourceSizeFmt(media.sourceWidth, media.sourceHeight),
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            color = StudioColors.TextMuted
                        )
                        Text(
                            text = s.screenFramesInfoFmt(activeFrames.size),
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            color = StudioColors.TextSecondary
                        )
                    }
                }

                SettingRow(label = s.screenTargetSlotLabel) {
                    SegmentedControl(
                        options = listOf(1 to s.screenSlot1, 2 to s.screenSlot2),
                        selected = activeSlot,
                        onSelect = {
                            activeSlot = it
                            if (uploadedSlot != it) uploadedSlot = null
                        },
                        enabled = !isUploading
                    )
                }

                SettingRow(label = s.screenAspectLabel) {
                    SegmentedControl(
                        options = listOf(0 to s.screenCover, 1 to s.screenFit),
                        selected = fitMode,
                        onSelect = {
                            fitMode = it
                            uploadedSlot = null
                        },
                        enabled = !isUploading
                    )
                }

                HorizontalDivider(color = StudioColors.Border)

                PrimaryActionButton(
                    text = s.screenSyncClockBtn,
                    icon = Icons.Default.AccessTime,
                    enabled = isOnline && !isBusy && !isUploading,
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
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        rightContent = {
            SettingsCard(
                title = s.screenUploadCardTitle,
                subtitle = s.screenUploadCardSubtitle
            ) {
                if (decodedFrames.size > 1) {
                    StudioSlider(
                        label = s.screenFramesInfoFmt(selectedFrameLimit),
                        valueText = "$selectedFrameLimit / ${decodedFrames.size.coerceAtMost(S75ProProfile.Screen.MAX_FRAMES)}",
                        value = selectedFrameLimit.toFloat(),
                        onValueChange = {
                            selectedFrameLimit = it.roundToInt().coerceIn(
                                1,
                                decodedFrames.size.coerceAtMost(S75ProProfile.Screen.MAX_FRAMES)
                            )
                            uploadedSlot = null
                        },
                        valueRange = 1f..decodedFrames.size.coerceAtMost(S75ProProfile.Screen.MAX_FRAMES).toFloat(),
                        enabled = !isUploading
                    )
                }

                if (isDecoding) {
                    LinearProgressIndicator(
                        color = StudioColors.Primary,
                        trackColor = StudioColors.BorderLight,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(text = s.screenDecodingMedia, fontSize = 12.sp, color = StudioColors.TextSecondary)
                }

                mediaError?.let { err ->
                    Text(text = err, fontSize = 12.sp, color = StudioColors.AccentRed)
                }
                uploadError?.let { err ->
                    Text(text = err, fontSize = 12.sp, color = StudioColors.AccentRed)
                }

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
                    val hasCustomMedia = activeFrames.isNotEmpty()
                    SecondaryActionButton(
                        text = if (hasCustomMedia) s.screenRechooseMediaBtn else s.screenChooseMediaBtn,
                        icon = Icons.Default.Image,
                        enabled = !isUploading && !isDecoding && !isBusy,
                        onClick = { pickMediaLauncher.launch(arrayOf("image/*")) },
                        modifier = Modifier.weight(1f)
                    )

                    if (isUploading) {
                        SecondaryActionButton(
                            text = s.screenCancelUploadBtn,
                            icon = Icons.Default.Close,
                            onClick = { uploadCancelled = true },
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        PrimaryActionButton(
                            text = if (hasCustomMedia) s.screenUploadSelectedBtn else s.screenUploadTestBtn,
                            icon = Icons.Default.Upload,
                            enabled = isOnline && !isBusy && !isDecoding && linkRole == LinkRole.USB,
                            onClick = {
                                val s75 = driver as? S75ProDriver ?: return@PrimaryActionButton
                                val targetSlot = activeSlot
                                val cover = fitMode == 0
                                val framesToEncode = activeFrames
                                isUploading = true
                                uploadCancelled = false
                                uploadError = null
                                uploadProgress = 0f
                                uploadStatusText = s.screenPreparingFrame
                                val fmtProgress = s.screenUploadingProgressFmt
                                onSetBusy(true)
                                uploadJob = scope.launch {
                                    try {
                                        val result = withContext(Dispatchers.IO) {
                                            val screenFrames = if (framesToEncode.isNotEmpty()) {
                                                framesToEncode.map { f ->
                                                    bitmapToScreenFrame(f.bitmap, coverMode = cover, delayMs = f.delayMs)
                                                }
                                            } else {
                                                listOf(buildDefaultTestFrame())
                                            }
                                            s75.uploadScreen(
                                                transport = usbHostManager,
                                                frames = screenFrames,
                                                slot = targetSlot,
                                                linkRole = linkRole,
                                                isCancelled = { uploadCancelled },
                                                onStage = { stage ->
                                                    when (stage) {
                                                        S75ProDriver.ScreenUploadStage.ACQUIRING_INTERFACE ->
                                                            uploadStatusText = s.screenStageAcquiring
                                                        S75ProDriver.ScreenUploadStage.WAITING_ACK ->
                                                            if (uploadProgress <= 0f) uploadStatusText = s.screenStageWaitingAck
                                                        S75ProDriver.ScreenUploadStage.FINALIZING ->
                                                            uploadStatusText = s.screenStageFinalizing
                                                        S75ProDriver.ScreenUploadStage.UPLOADING_CHUNKS -> Unit
                                                    }
                                                }
                                            ) { done, total, _ ->
                                                val p = if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else 0f
                                                uploadProgress = p
                                                uploadStatusText = fmtProgress(done, total, (p * 100).toInt())
                                            }
                                        }
                                        when (result) {
                                            is S75ProDriver.ScreenUploadResult.Success -> {
                                                uploadedSlot = targetSlot
                                                usbHostManager.log(LogLevel.INFO, "TFT screen uploaded to Slot $targetSlot (${result.chunks} chunks)")
                                            }
                                            is S75ProDriver.ScreenUploadResult.Failed -> {
                                                uploadError = s.toastErrorFmt(result.reason)
                                                usbHostManager.log(LogLevel.WARN, "TFT upload failed: ${result.reason}")
                                            }
                                        }
                                    } catch (e: Exception) {
                                        uploadError = s.toastErrorFmt(e.message ?: "")
                                        usbHostManager.log(LogLevel.ERROR, "TFT upload error: ${e.message}")
                                    } finally {
                                        isUploading = false
                                        uploadJob = null
                                        onSetBusy(false)
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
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

private fun buildDefaultTestFrame(): S75ProProfile.ScreenFrame {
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
    return S75ProProfile.ScreenFrame(pixelsRgb565 = rawRgb565, delayMs = 100)
}
