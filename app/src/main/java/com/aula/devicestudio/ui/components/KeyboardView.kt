package com.aula.devicestudio.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aula.devicestudio.protocol.s75pro.S75ProProfile
import com.aula.devicestudio.ui.i18n.I18n
import com.aula.devicestudio.ui.model.PaintTool
import com.aula.devicestudio.ui.theme.StudioColors
import kotlin.math.max
import kotlin.math.min

private data class NormalizedKey(
    val def: S75ProProfile.KeyDef,
    val nx: Float,
    val ny: Float,
    val nw: Float,
    val nh: Float
)

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun KeyboardView(
    perKeyColors: Map<Int, Triple<Int, Int, Int>>,
    selectedKeys: Set<Int>,
    onKeyClick: (code: Int, isMulti: Boolean) -> Unit,
    onKeyPaint: ((code: Int) -> Unit)? = null,
    onKeyRightClick: ((code: Int) -> Unit)? = null,
    activeLayer: String = "Base",
    paintTool: PaintTool = PaintTool.SELECT,
    onSelectPaintTool: ((PaintTool) -> Unit)? = null,
    primaryColor: Triple<Int, Int, Int> = Triple(255, 90, 31),
    modifier: Modifier = Modifier
) {
    val keys = remember { S75ProProfile.LAYOUT }

    // Normalize layout dimensions (grow slightly to reduce excessive gaps while keeping positions aligned)
    val normKeys = remember(keys) {
        val grow = 2.5f
        keys.map { k ->
            NormalizedKey(
                def = k,
                nx = k.x - grow / 2f,
                ny = k.y - grow / 2f,
                nw = k.w + grow,
                nh = k.h + grow
            )
        }
    }

    // Layout bounds in vendor image space (with margin for keyboard frame)
    val minX = remember(normKeys) { normKeys.minOf { it.nx } - 14f }
    val maxX = remember(normKeys) { normKeys.maxOf { it.nx + it.nw } + 14f }
    val minY = remember(normKeys) { normKeys.minOf { it.ny } - 14f }
    val maxY = remember(normKeys) { normKeys.maxOf { it.ny + it.nh } + 14f }
    val boardWidth = maxX - minX
    val boardHeight = maxY - minY

    var hoveredKeyCode by remember { mutableStateOf<Int?>(null) }
    var contextMenuKey by remember { mutableStateOf<S75ProProfile.KeyDef?>(null) }
    var contextMenuOffset by remember { mutableStateOf(DpOffset.Zero) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = StudioColors.Panel,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, StudioColors.Border)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header: Status Info & Multi-select badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = I18n.S.kbLayoutTitle,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = StudioColors.TextPrimary
                    )
                    Surface(
                        color = StudioColors.PanelVariant,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, StudioColors.Border)
                    ) {
                        Text(
                            text = I18n.S.kbLayerBadge(I18n.S.trDynamic(activeLayer)),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = StudioColors.Primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val count = selectedKeys.size
                    if (count > 0) {
                        Surface(
                            color = StudioColors.Primary.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, StudioColors.Primary.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = I18n.S.kbSelectedCount(count),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = StudioColors.Primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }

                    hoveredKeyCode?.let { hCode ->
                        val kDef = keys.firstOrNull { it.code == hCode }
                        if (kDef != null) {
                            Text(
                                text = I18n.S.kbHoverFmt(kDef.name, kDef.code),
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                color = StudioColors.TextSecondary
                            )
                        }
                    }
                }
            }

            // Interactive Keyboard Canvas
            val density = LocalDensity.current
            val textPaint = remember {
                Paint().asFrameworkPaint().apply {
                    isAntiAlias = true
                    typeface = android.graphics.Typeface.create(
                        android.graphics.Typeface.DEFAULT,
                        android.graphics.Typeface.BOLD
                    )
                }
            }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(290.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF0C101A))
            ) {
                val cw = constraints.maxWidth.toFloat()
                val ch = constraints.maxHeight.toFloat()
                if (cw <= 1f || ch <= 1f || boardWidth <= 0f || boardHeight <= 0f) {
                    return@BoxWithConstraints
                }
                val scale = max(0.01f, min(cw / boardWidth, ch / boardHeight) * 0.96f)
                val offsetX = (cw - boardWidth * scale) / 2f
                val offsetY = (ch - boardHeight * scale) / 2f

                fun pointToKeyCode(px: Float, py: Float): Int? {
                    if (scale <= 0f || px.isNaN() || py.isNaN()) return null
                    val lx = (px - offsetX) / scale + minX
                    val ly = (py - offsetY) / scale + minY
                    return normKeys.firstOrNull { k ->
                        lx >= k.nx && lx <= k.nx + k.nw && ly >= k.ny && ly <= k.ny + k.nh
                    }?.def?.code
                }

                val currentTool by rememberUpdatedState(paintTool)
                val currentOnKeyPaint by rememberUpdatedState(onKeyPaint)
                val currentOnKeyClick by rememberUpdatedState(onKeyClick)
                val currentOnKeyRightClick by rememberUpdatedState(onKeyRightClick)
                val rgbTransition = rememberInfiniteTransition(label = "kbRgbWave")
                val rgbPhase by rgbTransition.animateFloat(
                    initialValue = 0f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(3200, easing = LinearEasing),
                        repeatMode = RepeatMode.Restart
                    ),
                    label = "kbRgbPhase"
                )

                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(scale, offsetX, offsetY) {
                            awaitPointerEventScope {
                                var isDragSessionActive = false
                                val dragVisitedKeys = mutableSetOf<Int>()
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull()
                                    if (change != null) {
                                        val pos = change.position
                                        val code = pointToKeyCode(pos.x, pos.y)
                                        val tool = currentTool
                                        val paintCb = currentOnKeyPaint
                                        val canDragPaint = (tool == PaintTool.BRUSH || tool == PaintTool.ERASER) && paintCb != null

                                        when (event.type) {
                                            PointerEventType.Move, PointerEventType.Enter -> {
                                                if (hoveredKeyCode != code) {
                                                    hoveredKeyCode = code
                                                }
                                                if (isDragSessionActive && canDragPaint) {
                                                    val isDown = event.buttons.isPrimaryPressed || event.changes.any { it.pressed }
                                                    if (isDown && code != null && dragVisitedKeys.add(code)) {
                                                        paintCb!!.invoke(code)
                                                    } else if (!isDown) {
                                                        isDragSessionActive = false
                                                        dragVisitedKeys.clear()
                                                    }
                                                }
                                            }
                                            PointerEventType.Exit -> {
                                                hoveredKeyCode = null
                                                isDragSessionActive = false
                                                dragVisitedKeys.clear()
                                            }
                                            PointerEventType.Release -> {
                                                isDragSessionActive = false
                                                dragVisitedKeys.clear()
                                            }
                                            PointerEventType.Press -> {
                                                val isRightClick = event.buttons.isSecondaryPressed
                                                if (code != null) {
                                                    if (isRightClick) {
                                                        isDragSessionActive = false
                                                        dragVisitedKeys.clear()
                                                        contextMenuKey = keys.firstOrNull { it.code == code }
                                                        contextMenuOffset = with(density) {
                                                            DpOffset(pos.x.toDp(), pos.y.toDp())
                                                        }
                                                        currentOnKeyRightClick?.invoke(code)
                                                    } else if (canDragPaint) {
                                                        isDragSessionActive = true
                                                        dragVisitedKeys.clear()
                                                        if (dragVisitedKeys.add(code)) {
                                                            paintCb!!.invoke(code)
                                                        }
                                                    } else {
                                                        isDragSessionActive = false
                                                        dragVisitedKeys.clear()
                                                        val isMulti = event.keyboardModifiers.isCtrlPressed ||
                                                            event.keyboardModifiers.isShiftPressed
                                                        currentOnKeyClick(code, isMulti)
                                                    }
                                                }
                                            }
                                        }
                                    } else if (event.type == PointerEventType.Exit || event.type == PointerEventType.Release) {
                                        hoveredKeyCode = null
                                        isDragSessionActive = false
                                        dragVisitedKeys.clear()
                                    }
                                }
                            }
                        }
                ) {
                    // Draw outer chassis / gasket frame
                    val frameLeft = offsetX
                    val frameTop = offsetY
                    val frameWidth = boardWidth * scale
                    val frameHeight = boardHeight * scale

                    drawRoundRect(
                        color = Color(0xFF141A28),
                        topLeft = Offset(frameLeft, frameTop),
                        size = Size(frameWidth, frameHeight),
                        cornerRadius = CornerRadius(16f * scale, 16f * scale)
                    )
                    drawRoundRect(
                        color = Color(0xFF283349),
                        topLeft = Offset(frameLeft, frameTop),
                        size = Size(frameWidth, frameHeight),
                        cornerRadius = CornerRadius(16f * scale, 16f * scale),
                        style = Stroke(width = 1.5f * scale)
                    )

                    // Animated Side-Bar RGB Light Strip along bottom bezel
                    val barStart = frameLeft + 18f * scale
                    val barWidth = (frameWidth - 36f * scale).coerceAtLeast(10f)
                    val barY = frameTop + frameHeight - 6.5f * scale
                    val shift = rgbPhase * barWidth
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                StudioColors.Primary,
                                Color(0xFF38BDF8),
                                Color(0xFFA855F7),
                                StudioColors.Primary
                            ),
                            startX = barStart - shift,
                            endX = barStart + barWidth * 2f - shift
                        ),
                        topLeft = Offset(barStart, barY),
                        size = Size(barWidth, 3f * scale),
                        cornerRadius = CornerRadius(2f * scale, 2f * scale),
                        alpha = 0.85f
                    )

                    // Draw Top-Right Screen & Knob area
                    // S75 Pro Knob is located next to F12 / Del at ~ x=660..710, y=28..70
                    val knobX = (678f - minX) * scale + offsetX
                    val knobY = (47f - minY) * scale + offsetY
                    val knobRadius = 16f * scale

                    // Knob dial
                    drawCircle(
                        color = Color(0xFF0F1522),
                        radius = knobRadius + 2f * scale,
                        center = Offset(knobX, knobY)
                    )
                    drawCircle(
                        color = Color(0xFF2E3A52),
                        radius = knobRadius,
                        center = Offset(knobX, knobY)
                    )
                    drawCircle(
                        color = StudioColors.Primary.copy(alpha = 0.5f),
                        radius = knobRadius,
                        center = Offset(knobX, knobY),
                        style = Stroke(width = 1.5f * scale)
                    )
                    // Knob pointer indicator
                    drawCircle(
                        color = StudioColors.Primary,
                        radius = 2.5f * scale,
                        center = Offset(knobX, knobY - knobRadius * 0.65f)
                    )

                    // Draw 80 Keys
                    normKeys.forEach { k ->
                        val kx = (k.nx - minX) * scale + offsetX
                        val ky = (k.ny - minY) * scale + offsetY
                        val kw = k.nw * scale
                        val kh = k.nh * scale

                        val rgb = perKeyColors[k.def.code]
                        val isSelected = selectedKeys.contains(k.def.code)
                        val isHovered = hoveredKeyCode == k.def.code

                        // Key LED underglow (custom per-key or subtle animated ambient wave)
                        if (rgb != null) {
                            val glowColor = Color(
                                rgb.first.coerceIn(0, 255),
                                rgb.second.coerceIn(0, 255),
                                rgb.third.coerceIn(0, 255),
                                140
                            )
                            drawRoundRect(
                                color = glowColor,
                                topLeft = Offset(kx - 2.5f * scale, ky - 2.5f * scale),
                                size = Size(kw + 5f * scale, kh + 5f * scale),
                                cornerRadius = CornerRadius(6f * scale, 6f * scale)
                            )
                        } else if (perKeyColors.isEmpty()) {
                            val normPos = ((k.nx - minX) / boardWidth).coerceIn(0f, 1f)
                            val hue = ((normPos * 360f + rgbPhase * 360f) % 360f)
                            val ambient = Color.hsv(hue, 0.72f, 0.9f, alpha = 0.14f)
                            drawRoundRect(
                                color = ambient,
                                topLeft = Offset(kx - 1.5f * scale, ky - 1.5f * scale),
                                size = Size(kw + 3f * scale, kh + 3f * scale),
                                cornerRadius = CornerRadius(5.5f * scale, 5.5f * scale)
                            )
                        }

                        // 3D Keycap bottom shadow lip
                        drawRoundRect(
                            color = Color(0xFF0A0D14),
                            topLeft = Offset(kx, ky + 2f * scale),
                            size = Size(kw, kh),
                            cornerRadius = CornerRadius(4.5f * scale, 4.5f * scale)
                        )

                        // Keycap body
                        val keycapColor = when {
                            isSelected -> Color(0xFF331810)
                            isHovered -> StudioColors.KeycapHover
                            rgb != null -> {
                                val factor = 0.65f
                                Color(
                                    (rgb.first * factor).toInt().coerceIn(18, 255),
                                    (rgb.second * factor).toInt().coerceIn(24, 255),
                                    (rgb.third * factor).toInt().coerceIn(36, 255)
                                )
                            }
                            else -> StudioColors.KeycapBase
                        }

                        drawRoundRect(
                            color = keycapColor,
                            topLeft = Offset(kx, ky),
                            size = Size(kw, kh),
                            cornerRadius = CornerRadius(4.5f * scale, 4.5f * scale)
                        )

                        // Keycap border (AULA Orange when hovered or selected)
                        val borderColor = when {
                            isSelected -> StudioColors.Primary
                            isHovered -> StudioColors.PrimaryLight
                            rgb != null -> Color(
                                rgb.first.coerceIn(0, 255),
                                rgb.second.coerceIn(0, 255),
                                rgb.third.coerceIn(0, 255),
                                200
                            )
                            else -> StudioColors.KeycapBorder
                        }
                        val strokeW = if (isSelected || isHovered) 2f * scale else 1f * scale

                        drawRoundRect(
                            color = borderColor,
                            topLeft = Offset(kx, ky),
                            size = Size(kw, kh),
                            cornerRadius = CornerRadius(4.5f * scale, 4.5f * scale),
                            style = Stroke(width = strokeW)
                        )

                        // Key Text Label
                        val label = k.def.name.replace("_L", "").replace("_R", "")
                        val isLong = label.length > 3
                        val textSizePx = (if (isLong) 8.5f else 11.5f) * scale
                        textPaint.textSize = textSizePx

                        val lum = if (rgb != null) (0.299 * rgb.first + 0.587 * rgb.second + 0.114 * rgb.third) / 255.0 else 0.0
                        textPaint.color = when {
                            isSelected -> StudioColors.Primary.toArgb()
                            rgb != null && lum > 0.6 -> android.graphics.Color.BLACK
                            else -> android.graphics.Color.WHITE
                        }

                        val textWidth = textPaint.measureText(label)
                        val textX = kx + (kw - textWidth) / 2f
                        val textY = ky + kh / 2f + textSizePx * 0.35f

                        drawContext.canvas.nativeCanvas.drawText(label, textX, textY, textPaint)
                    }
                }

                // Context Menu on Right Click
                contextMenuKey?.let { targetKey ->
                    DropdownMenu(
                        expanded = true,
                        onDismissRequest = { contextMenuKey = null },
                        offset = contextMenuOffset
                    ) {
                        DropdownMenuItem(
                            text = { Text(I18n.S.kbCtxPaintCurrent(primaryColor.first, primaryColor.second, primaryColor.third)) },
                            onClick = {
                                onKeyPaint?.invoke(targetKey.code)
                                contextMenuKey = null
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(I18n.S.kbCtxAssignKey(targetKey.name)) },
                            onClick = {
                                onKeyClick(targetKey.code, false)
                                contextMenuKey = null
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(I18n.S.kbCtxClearKey) },
                            onClick = {
                                onKeyRightClick?.invoke(targetKey.code)
                                contextMenuKey = null
                            }
                        )
                    }
                }
            }

            // Compact DeX interaction hint (single unified paint toolbar lives in LightingPanel)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = I18n.S.kbDexHint,
                    fontSize = 10.sp,
                    color = StudioColors.TextMuted
                )
            }
        }
    }
}
