package com.stormnes.emulator.ui.emulator.overlay

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormnes.emulator.ui.theme.WatermelonMono
import com.stormnes.emulator.ui.theme.watermelon
import java.util.Locale
import kotlin.math.roundToInt

private val CYAN_GUIDE = Color(0xFF00E5FF)
private val MAGENTA_GUIDE = Color(0xFFFF2E93)

@Composable
internal fun LayoutEditorRulersAndGuidesOverlay(
    showRulers: Boolean,
    gridMode: GridSnapMode,
    isLandscape: Boolean,
    viewportRect: Rect,
    activeGuides: List<SmartAlignmentGuide>,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    val density = LocalDensity.current
    val tickPaint = remember(density.density) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color(0xCC94A3B8).toArgb()
            textSize = 9.5f * density.density
            typeface = Typeface.MONOSPACE
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        // 1. Snap Grid Lines
        if (gridMode != GridSnapMode.OFF && gridMode.stepFraction > 0f) {
            val step = gridMode.stepFraction
            var gx = step
            while (gx < 0.999f) {
                val x = w * gx
                drawLine(
                    color = colors.green.copy(alpha = 0.14f),
                    start = Offset(x, 0f),
                    end = Offset(x, h),
                    strokeWidth = 1f,
                )
                gx += step
            }
            var gy = step
            while (gy < 0.999f) {
                val y = h * gy
                drawLine(
                    color = colors.green.copy(alpha = 0.14f),
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1f,
                )
                gy += step
            }
        }

        // 2. Emphasized 50% Screen Centerlines
        val centerDash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
        drawLine(
            color = colors.green.copy(alpha = 0.34f),
            start = Offset(w * 0.5f, 0f),
            end = Offset(w * 0.5f, h),
            strokeWidth = 1.8f,
            pathEffect = centerDash,
        )
        drawLine(
            color = colors.green.copy(alpha = 0.34f),
            start = Offset(0f, h * 0.5f),
            end = Offset(w, h * 0.5f),
            strokeWidth = 1.8f,
            pathEffect = centerDash,
        )

        // 3. Landscape Left-Wing & Right-Wing Centerlines
        if (isLandscape && viewportRect.width > 0f) {
            val wingDash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
            if (viewportRect.left > 40f) {
                val lx = viewportRect.left * 0.5f
                drawLine(
                    color = CYAN_GUIDE.copy(alpha = 0.30f),
                    start = Offset(lx, 0f),
                    end = Offset(lx, h),
                    strokeWidth = 1.4f,
                    pathEffect = wingDash,
                )
            }
            if (w - viewportRect.right > 40f) {
                val rx = viewportRect.right + (w - viewportRect.right) * 0.5f
                drawLine(
                    color = CYAN_GUIDE.copy(alpha = 0.30f),
                    start = Offset(rx, 0f),
                    end = Offset(rx, h),
                    strokeWidth = 1.4f,
                    pathEffect = wingDash,
                )
            }
        }

        // 4. Bright Cyan gameRect Boundary Box
        if (viewportRect.width > 4f && viewportRect.height > 4f) {
            drawRect(
                color = CYAN_GUIDE.copy(alpha = 0.65f),
                topLeft = Offset(viewportRect.left - 1.5f, viewportRect.top - 1.5f),
                size = Size(viewportRect.width + 3f, viewportRect.height + 3f),
                style = Stroke(width = 2.0f),
            )
        }

        // 5. Magnetic Smart Guides
        activeGuides.forEach { guide ->
            val guideColor = when (guide.kind) {
                GuideKind.MIRROR, GuideKind.GAME_RECT_EDGE -> MAGENTA_GUIDE
                else -> CYAN_GUIDE
            }
            if (guide.axis == GuideAxis.VERTICAL) {
                val x = w * guide.positionFraction
                drawLine(
                    color = guideColor.copy(alpha = 0.32f),
                    start = Offset(x, 0f),
                    end = Offset(x, h),
                    strokeWidth = 6f,
                )
                drawLine(
                    color = guideColor,
                    start = Offset(x, 0f),
                    end = Offset(x, h),
                    strokeWidth = 2.2f,
                )
            } else {
                val y = h * guide.positionFraction
                drawLine(
                    color = guideColor.copy(alpha = 0.32f),
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 6f,
                )
                drawLine(
                    color = guideColor,
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 2.2f,
                )
            }
        }

        // 6. Top Horizontal & Left Vertical Rulers (0%..100%, major 10%, minor 5%)
        if (showRulers) {
            val topRulerH = 16.dp.toPx()
            val leftRulerW = 20.dp.toPx()
            drawRect(color = Color(0xB8080C18), topLeft = Offset.Zero, size = Size(w, topRulerH))
            drawRect(color = Color(0xB8080C18), topLeft = Offset(0f, topRulerH), size = Size(leftRulerW, h - topRulerH))
            drawLine(Color(0x55475569), Offset(0f, topRulerH), Offset(w, topRulerH), strokeWidth = 1f)
            drawLine(Color(0x55475569), Offset(leftRulerW, 0f), Offset(leftRulerW, h), strokeWidth = 1f)

            drawIntoCanvas { canvas ->
                for (pct in 0..100 step 5) {
                    val isMajor = pct % 10 == 0
                    val fx = (pct / 100f) * w
                    val tickH = if (isMajor) topRulerH * 0.55f else topRulerH * 0.28f
                    drawLine(
                        color = if (pct == 50) colors.green else Color(0xCC94A3B8),
                        start = Offset(fx, topRulerH - tickH),
                        end = Offset(fx, topRulerH),
                        strokeWidth = if (isMajor) 1.4f else 1f,
                    )
                    if (isMajor && pct in 10..90) {
                        tickPaint.textAlign = Paint.Align.CENTER
                        canvas.nativeCanvas.drawText("$pct", fx, topRulerH * 0.48f, tickPaint)
                    }

                    val fy = (pct / 100f) * h
                    if (fy > topRulerH + 2f) {
                        val tickW = if (isMajor) leftRulerW * 0.50f else leftRulerW * 0.26f
                        drawLine(
                            color = if (pct == 50) colors.green else Color(0xCC94A3B8),
                            start = Offset(leftRulerW - tickW, fy),
                            end = Offset(leftRulerW, fy),
                            strokeWidth = if (isMajor) 1.4f else 1f,
                        )
                        if (isMajor && pct in 10..90) {
                            tickPaint.textAlign = Paint.Align.LEFT
                            canvas.nativeCanvas.drawText("$pct", 2f, fy + tickPaint.textSize * 0.32f, tickPaint)
                        }
                    }
                }
            }
        }
    }

    // Guide Alignment Badges positioned directly along active guides
    if (activeGuides.isNotEmpty()) {
        BoxWithConstraints(modifier = modifier.fillMaxSize()) {
            val cw = constraints.maxWidth.toFloat().coerceAtLeast(1f)
            val ch = constraints.maxHeight.toFloat().coerceAtLeast(1f)
            val densityPx = density.density
            activeGuides.forEach { guide ->
                val badgeColor = if (guide.kind == GuideKind.MIRROR || guide.kind == GuideKind.GAME_RECT_EDGE) {
                    MAGENTA_GUIDE
                } else {
                    CYAN_GUIDE
                }
                val label = if (guide.targetLabel.isNotBlank()) "${guide.badgeText} ${guide.targetLabel}" else guide.badgeText
                val offsetX = if (guide.axis == GuideAxis.VERTICAL) {
                    (guide.positionFraction * cw - 22f * densityPx).coerceIn(22f * densityPx, (cw - 80f * densityPx).coerceAtLeast(22f * densityPx))
                } else {
                    (26f * densityPx)
                }
                val offsetY = if (guide.axis == GuideAxis.HORIZONTAL) {
                    (guide.positionFraction * ch - 10f * densityPx).coerceIn(20f * densityPx, (ch - 26f * densityPx).coerceAtLeast(20f * densityPx))
                } else {
                    (20f * densityPx)
                }
                Box(
                    modifier = Modifier
                        .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xEB070B14))
                        .border(1.dp, badgeColor, RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(label, color = badgeColor, fontFamily = WatermelonMono, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
internal fun LayoutEditorHudReadoutPill(
    label: String,
    xFraction: Float,
    yFraction: Float,
    scale: Float,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    val xPct = String.format(Locale.US, "%.1f%%", xFraction * 100f)
    val yPct = String.format(Locale.US, "%.1f%%", yFraction * 100f)
    val scalePct = (scale * 100f).roundToInt()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(Color(0xEB070B14))
            .border(1.dp, CYAN_GUIDE.copy(alpha = 0.70f), RoundedCornerShape(999.dp))
            .padding(horizontal = 12.dp, vertical = 5.dp),
    ) {
        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(CYAN_GUIDE))
        Spacer(Modifier.width(7.dp))
        Text(
            text = "$label \u00B7 X: $xPct \u00B7 Y: $yPct \u00B7 $scalePct%",
            color = colors.text,
            fontFamily = WatermelonMono,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
