package com.stormnes.emulator.ui.emulator.skin

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.stormnes.emulator.model.ConsoleSystem
import com.stormnes.emulator.ui.emulator.overlay.BezelCutoutSpec
import kotlin.math.roundToInt
internal fun DrawScope.drawStudioImageBezelFrame(
    bmp: ImageBitmap,
    cw: Int,
    ch: Int,
    screenRect: Rect,
    dim: Float,
    cutout: BezelCutoutSpec? = null,
) {
    val bw = bmp.width.coerceAtLeast(4)
    val bh = bmp.height.coerceAtLeast(4)
    val isLandscape = cw >= ch
    if (isLandscape && bw >= bh) {
        drawRect(color = Color(0xFF06080E).copy(alpha = dim), size = Size(cw.toFloat(), ch.toFloat()))
        val cutL = (cutout?.left ?: 0.1589f).coerceIn(0.02f, 0.45f)
        val cutR = (cutout?.right ?: 0.8411f).coerceIn(0.55f, 0.98f)
        val cutT = (cutout?.top ?: 0.0454f).coerceIn(0.0f, 0.30f)
        val cutB = (cutout?.bottom ?: 0.9546f).coerceIn(0.70f, 1.0f)

        val srcCutLeft = (bw * cutL).roundToInt().coerceIn(8, bw / 2 - 4)
        val srcCutRight = (bw * cutR).roundToInt().coerceIn(bw / 2 + 4, bw - 8)
        val srcCutTop = (bh * cutT).roundToInt().coerceIn(0, bh / 2 - 4)
        val srcCutBot = (bh * cutB).roundToInt().coerceIn(bh / 2 + 4, bh)

        val dstLeftW = screenRect.left.roundToInt().coerceIn(0, cw)
        val dstRightX = screenRect.right.roundToInt().coerceIn(dstLeftW, cw)
        val dstRightW = (cw - dstRightX).coerceAtLeast(0)
        val dstTopH = screenRect.top.roundToInt().coerceIn(0, ch)
        val dstBotY = screenRect.bottom.roundToInt().coerceIn(dstTopH, ch)
        val dstBotH = (ch - dstBotY).coerceAtLeast(0)
        val midDstW = (dstRightX - dstLeftW).coerceAtLeast(0)
        val midSrcW = (srcCutRight - srcCutLeft).coerceAtLeast(1)

        if (dstLeftW > 0) {
            drawImage(
                image = bmp,
                srcOffset = IntOffset.Zero,
                srcSize = IntSize(srcCutLeft, bh),
                dstOffset = IntOffset.Zero,
                dstSize = IntSize(dstLeftW, ch),
                alpha = dim,
            )
        }
        if (dstRightW > 0) {
            drawImage(
                image = bmp,
                srcOffset = IntOffset(srcCutRight, 0),
                srcSize = IntSize((bw - srcCutRight).coerceAtLeast(1), bh),
                dstOffset = IntOffset(dstRightX, 0),
                dstSize = IntSize(dstRightW, ch),
                alpha = dim,
            )
        }
        if (midDstW > 0 && dstTopH > 0 && srcCutTop > 0) {
            drawImage(
                image = bmp,
                srcOffset = IntOffset(srcCutLeft, 0),
                srcSize = IntSize(midSrcW, srcCutTop),
                dstOffset = IntOffset(dstLeftW, 0),
                dstSize = IntSize(midDstW, dstTopH),
                alpha = dim,
            )
        }
        if (midDstW > 0 && dstBotH > 0 && bh - srcCutBot > 0) {
            drawImage(
                image = bmp,
                srcOffset = IntOffset(srcCutLeft, srcCutBot),
                srcSize = IntSize(midSrcW, (bh - srcCutBot).coerceAtLeast(1)),
                dstOffset = IntOffset(dstLeftW, dstBotY),
                dstSize = IntSize(midDstW, dstBotH),
                alpha = dim,
            )
        }
    } else if (!isLandscape && bh >= bw) {
        val cutL = (cutout?.portraitLeft ?: 0.0602f).coerceIn(0.01f, 0.30f)
        val cutR = (cutout?.portraitRight ?: 0.9398f).coerceIn(0.70f, 0.99f)
        val cutT = (cutout?.portraitTop ?: 0.1917f).coerceIn(0.02f, 0.45f)
        val cutB = (cutout?.portraitBottom ?: 0.4883f).coerceIn(0.35f, 0.85f)

        val srcCutLeft = (bw * cutL).roundToInt().coerceIn(4, bw / 2 - 4)
        val srcCutRight = (bw * cutR).roundToInt().coerceIn(bw / 2 + 4, bw - 4)
        val srcCutTop = (bh * cutT).roundToInt().coerceIn(8, bh / 2)
        val srcCutBot = (bh * cutB).roundToInt().coerceIn(srcCutTop + 4, bh - 8)

        val dstTopH = screenRect.top.roundToInt().coerceIn(0, ch)
        val dstBotY = screenRect.bottom.roundToInt().coerceIn(dstTopH, ch)
        val dstBotH = (ch - dstBotY).coerceAtLeast(0)
        val dstLeftW = screenRect.left.roundToInt().coerceIn(0, cw)
        val dstRightX = screenRect.right.roundToInt().coerceIn(dstLeftW, cw)
        val dstRightW = (cw - dstRightX).coerceAtLeast(0)
        val midDstH = (dstBotY - dstTopH).coerceAtLeast(0)
        val midSrcH = (srcCutBot - srcCutTop).coerceAtLeast(1)

        if (dstTopH > 0) {
            drawImage(
                image = bmp,
                srcOffset = IntOffset.Zero,
                srcSize = IntSize(bw, srcCutTop),
                dstOffset = IntOffset.Zero,
                dstSize = IntSize(cw, dstTopH),
                alpha = dim,
            )
        }
        if (dstBotH > 0) {
            drawImage(
                image = bmp,
                srcOffset = IntOffset(0, srcCutBot),
                srcSize = IntSize(bw, (bh - srcCutBot).coerceAtLeast(1)),
                dstOffset = IntOffset(0, dstBotY),
                dstSize = IntSize(cw, dstBotH),
                alpha = dim,
            )
        }
        if (midDstH > 0 && dstLeftW > 0) {
            drawImage(
                image = bmp,
                srcOffset = IntOffset(0, srcCutTop),
                srcSize = IntSize(srcCutLeft, midSrcH),
                dstOffset = IntOffset(0, dstTopH),
                dstSize = IntSize(dstLeftW, midDstH),
                alpha = dim,
            )
        }
        if (midDstH > 0 && dstRightW > 0) {
            drawImage(
                image = bmp,
                srcOffset = IntOffset(srcCutRight, srcCutTop),
                srcSize = IntSize((bw - srcCutRight).coerceAtLeast(1), midSrcH),
                dstOffset = IntOffset(dstRightX, dstTopH),
                dstSize = IntSize(dstRightW, midDstH),
                alpha = dim,
            )
        }
    } else {
        drawAdaptiveCustomPngBezel(bmp, cw, ch, screenRect, dim)
    }
}

internal fun DrawScope.drawAdaptiveCustomPngBezel(
    bmp: ImageBitmap,
    cw: Int,
    ch: Int,
    screenRect: Rect,
    dim: Float,
) {
    val isLandscape = cw >= ch
    if (isLandscape || bmp.height >= bmp.width) {
        drawImage(
            image = bmp,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(bmp.width, bmp.height),
            dstOffset = IntOffset.Zero,
            dstSize = IntSize(cw, ch),
            alpha = dim,
        )
    } else {
        // Auto-adapt wide 16:9 RetroArch bezel PNG into Portrait top + bottom decorative banners!
        val stripW = (bmp.width * 0.22f).roundToInt().coerceIn(32, bmp.width / 2)
        val topH = screenRect.top.roundToInt().coerceAtLeast(32)
        val botY = screenRect.bottom.roundToInt().coerceIn(topH, ch)
        val botH = (ch - botY).coerceAtLeast(32)

        drawRect(Color(0xFF0A0D16), size = Size(cw.toFloat(), ch.toFloat()), alpha = dim)
        drawImage(
            image = bmp,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(stripW, bmp.height),
            dstOffset = IntOffset.Zero,
            dstSize = IntSize(cw, topH),
            alpha = dim,
        )
        drawImage(
            image = bmp,
            srcOffset = IntOffset(bmp.width - stripW, 0),
            srcSize = IntSize(stripW, bmp.height),
            dstOffset = IntOffset(0, botY),
            dstSize = IntSize(cw, botH),
            alpha = dim,
        )
    }
}

internal fun DrawScope.drawBezelInnerFrame(
    screenRect: Rect,
    theme: BezelSystemThemeColors,
    dim: Float,
) {
    // Dark inner bezel trim (resembling classic RetroArch handheld overlay cutout border)
    val rimPad = 6f
    val outer = Rect(
        left = (screenRect.left - rimPad).coerceAtLeast(0f),
        top = (screenRect.top - rimPad).coerceAtLeast(0f),
        right = (screenRect.right + rimPad).coerceAtMost(size.width),
        bottom = (screenRect.bottom + rimPad).coerceAtMost(size.height),
    )
    drawRoundRect(
        color = Color(0xFF07090F).copy(alpha = 0.94f * dim),
        topLeft = Offset(outer.left, outer.top),
        size = Size(outer.width, outer.height),
        cornerRadius = CornerRadius(9f, 9f),
        style = Stroke(width = 7f),
    )
    drawRoundRect(
        color = theme.accent.copy(alpha = 0.35f * dim),
        topLeft = Offset(screenRect.left - 1f, screenRect.top - 1f),
        size = Size(screenRect.width + 2f, screenRect.height + 2f),
        cornerRadius = CornerRadius(5f, 5f),
        style = Stroke(width = 1.6f),
    )
}

internal fun DrawScope.drawProceduralBezelArtwork(
    w: Float,
    h: Float,
    screenRect: Rect,
    system: ConsoleSystem,
    style: SystemBezelStyle,
    dim: Float,
) {
    val theme = bezelThemeFor(system)
    val isLandscape = w >= h

    fun Color.d(a: Float = 1f): Color = copy(alpha = (alpha * a * dim).coerceIn(0f, 1f))

    // Base studio backdrop
    val bgTop = when (style) {
        SystemBezelStyle.MUSEUM_DARK -> Color(0xFF11141C)
        SystemBezelStyle.CYBER_ARCADE -> Color(0xFF060916)
        SystemBezelStyle.RETRO_MAGAZINE -> theme.secondary.copy(alpha = 0.95f)
        else -> Color(0xFF0B0E17)
    }
    val bgBot = when (style) {
        SystemBezelStyle.MUSEUM_DARK -> Color(0xFF191E28)
        SystemBezelStyle.CYBER_ARCADE -> Color(0xFF100A26)
        else -> theme.secondary
    }
    drawRect(
        brush = Brush.verticalGradient(listOf(bgTop.d(), bgBot.d())),
        size = Size(w, h),
    )

    if (isLandscape) {
        val leftW = screenRect.left.coerceAtLeast(0f)
        val rightX = screenRect.right.coerceAtMost(w)
        val rightW = (w - rightX).coerceAtLeast(0f)

        // Subtle pillar separation glow + inner shadow edge
        if (leftW > 8f) {
            drawPillarDecor(Offset.Zero, Size(leftW, h), isLeft = true, theme = theme, style = style, dim = dim)
            drawRect(
                brush = Brush.horizontalGradient(
                    listOf(Color.Transparent, Color.Black.d(0.70f)),
                    startX = (leftW - 18f).coerceAtLeast(0f),
                    endX = leftW,
                ),
                topLeft = Offset((leftW - 18f).coerceAtLeast(0f), 0f),
                size = Size(minOf(18f, leftW), h),
            )
        }
        if (rightW > 8f) {
            drawPillarDecor(Offset(rightX, 0f), Size(rightW, h), isLeft = false, theme = theme, style = style, dim = dim)
            drawRect(
                brush = Brush.horizontalGradient(
                    listOf(Color.Black.d(0.70f), Color.Transparent),
                    startX = rightX,
                    endX = (rightX + 18f).coerceAtMost(w),
                ),
                topLeft = Offset(rightX, 0f),
                size = Size(minOf(18f, rightW), h),
            )
        }
    } else {
        // Portrait auto-adapted top header marquee + lower console console surface
        val topH = screenRect.top.coerceAtLeast(0f)
        val botY = screenRect.bottom.coerceAtMost(h)
        val botH = (h - botY).coerceAtLeast(0f)
        drawPortraitBezelDecor(w, h, topH, botY, botH, theme, style, dim)
    }
}

internal fun DrawScope.drawPillarDecor(
    origin: Offset,
    area: Size,
    isLeft: Boolean,
    theme: BezelSystemThemeColors,
    style: SystemBezelStyle,
    dim: Float,
) {
    fun Color.d(a: Float = 1f): Color = copy(alpha = (alpha * a * dim).coerceIn(0f, 1f))
    val px = origin.x
    val pw = area.width
    val ph = area.height

    when (style) {
        SystemBezelStyle.HARDWARE_ART -> {
            // Screenshot-1 inspired: metallic console body graphic + vertical silver strip badge near screen edge
            drawRect(
                brush = Brush.linearGradient(
                    listOf(theme.shellTint.d(0.92f), theme.secondary.d(0.98f)),
                    start = Offset(px, 0f),
                    end = Offset(px + pw, ph),
                ),
                topLeft = origin,
                size = area,
            )

            // Angled stylized handheld shell artwork in background of pillar
            val artCx = px + pw * (if (isLeft) 0.34f else 0.66f)
            val artCy = ph * 0.54f
            val cardW = pw * 0.85f
            val cardH = ph * 0.68f
            rotate(degrees = if (isLeft) -16f else 14f, pivot = Offset(artCx, artCy)) {
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(theme.primary.d(0.95f), theme.shellTint.d(0.85f))),
                    topLeft = Offset(artCx - cardW / 2f, artCy - cardH / 2f),
                    size = Size(cardW, cardH),
                    cornerRadius = CornerRadius(24f, 24f),
                )
                drawRoundRect(
                    color = Color.White.d(0.22f),
                    topLeft = Offset(artCx - cardW / 2f, artCy - cardH / 2f),
                    size = Size(cardW, cardH),
                    cornerRadius = CornerRadius(24f, 24f),
                    style = Stroke(width = 2.5f),
                )
                if (isLeft) {
                    // Stylized Cross D-Pad + Start/Select + speaker/stripe accents
                    val dpadSz = minOf(cardW, cardH) * 0.36f
                    val dCx = artCx
                    val dCy = artCy - cardH * 0.14f
                    drawRoundRect(
                        color = Color(0xFF151822).d(),
                        topLeft = Offset(dCx - dpadSz * 0.5f, dCy - dpadSz * 0.16f),
                        size = Size(dpadSz, dpadSz * 0.32f),
                        cornerRadius = CornerRadius(5f, 5f),
                    )
                    drawRoundRect(
                        color = Color(0xFF151822).d(),
                        topLeft = Offset(dCx - dpadSz * 0.16f, dCy - dpadSz * 0.5f),
                        size = Size(dpadSz * 0.32f, dpadSz),
                        cornerRadius = CornerRadius(5f, 5f),
                    )
                    // Twin pill buttons
                    val btnR = dpadSz * 0.24f
                    drawCircle(theme.accent.d(), radius = btnR, center = Offset(artCx + cardW * 0.14f, artCy + cardH * 0.16f))
                    drawCircle(theme.accent.d(), radius = btnR, center = Offset(artCx - cardW * 0.12f, artCy + cardH * 0.23f))
                } else {
                    // Right pillar: Stylized cartridge slot ribs, LCD grille, LED power dot
                    for (i in 0..5) {
                        val ry = artCy - cardH * 0.32f + i * 16f
                        drawRoundRect(
                            color = Color(0xFF0A0D14).d(0.75f),
                            topLeft = Offset(artCx - cardW * 0.34f, ry),
                            size = Size(cardW * 0.68f, 7f),
                            cornerRadius = CornerRadius(3f, 3f),
                        )
                    }
                    drawCircle(Color(0xFF22C55E).d(), radius = 7f, center = Offset(artCx - cardW * 0.26f, artCy + cardH * 0.18f))
                    drawRoundRect(
                        color = Color(0xFF0F172A).d(0.85f),
                        topLeft = Offset(artCx - cardW * 0.32f, artCy + cardH * 0.04f),
                        size = Size(cardW * 0.64f, cardH * 0.32f),
                        cornerRadius = CornerRadius(12f, 12f),
                    )
                }
            }

            // Signature vertical plaque column hugging the LCD screen edge (like Screenshot 1!)
            val stripW = (pw * 0.28f).coerceIn(22f, 54f)
            val stripX = if (isLeft) px + pw - stripW else px
            drawRect(
                brush = Brush.verticalGradient(listOf(Color(0xFFE5E7EB).d(0.95f), Color(0xFF9CA3AF).d(0.90f))),
                topLeft = Offset(stripX, 0f),
                size = Size(stripW, ph),
            )
            // Vertical colored console pill crest inside the silver strip
            val pillW = stripW * 0.56f
            val pillH = (ph * 0.36f).coerceIn(72f, 175f)
            drawRoundRect(
                color = theme.accent.d(0.96f),
                topLeft = Offset(stripX + (stripW - pillW) / 2f, ph * 0.14f),
                size = Size(pillW, pillH),
                cornerRadius = CornerRadius(pillW / 2f, pillW / 2f),
                style = Stroke(width = 3f),
            )
            drawRoundRect(
                color = theme.stripeB.d(0.85f),
                topLeft = Offset(stripX + (stripW - pillW * 0.4f) / 2f, ph * 0.55f),
                size = Size(pillW * 0.4f, ph * 0.24f),
                cornerRadius = CornerRadius(4f, 4f),
            )
        }

        SystemBezelStyle.CLASSIC_CARTRIDGE -> {
            // Retro diagonal scan grid + cartridge art
            val step = 28f
            var y = 0f
            while (y < ph) {
                drawLine(theme.accent.d(0.08f), Offset(px, y), Offset(px + pw, y), strokeWidth = 1f)
                y += step
            }
            val cartW = pw * 0.66f
            val cartH = cartW * 1.18f
            val cartX = px + (pw - cartW) / 2f
            val cartY = ph * 0.28f
            drawRoundRect(
                color = theme.primary.d(0.90f),
                topLeft = Offset(cartX, cartY),
                size = Size(cartW, cartH),
                cornerRadius = CornerRadius(12f, 12f),
            )
            // Cartridge notch & grip ribs
            for (r in 0..3) {
                drawRect(
                    color = theme.secondary.d(0.55f),
                    topLeft = Offset(cartX + 8f, cartY + 12f + r * 9f),
                    size = Size(cartW - 16f, 4f),
                )
            }
            // Inner artwork label
            drawRoundRect(
                brush = Brush.linearGradient(listOf(theme.stripeA.d(), theme.stripeB.d())),
                topLeft = Offset(cartX + cartW * 0.12f, cartY + cartH * 0.34f),
                size = Size(cartW * 0.76f, cartH * 0.50f),
                cornerRadius = CornerRadius(8f, 8f),
            )
        }

        SystemBezelStyle.SUPER_BORDER -> {
            // Super Game Boy / Game Boy Player studio gallery frame
            drawRect(color = theme.shellTint.d(0.92f), topLeft = origin, size = area)
            val pad = pw * 0.14f
            drawRoundRect(
                color = theme.secondary.d(0.65f),
                topLeft = Offset(px + pad, ph * 0.08f),
                size = Size((pw - pad * 2f).coerceAtLeast(8f), ph * 0.84f),
                cornerRadius = CornerRadius(14f, 14f),
                style = Stroke(width = 3f),
            )
            // Classic corner screws/rivets
            listOf(0.11f, 0.89f).forEach { yf ->
                drawCircle(theme.accent.d(0.7f), radius = 5f, center = Offset(px + pw * 0.5f, ph * yf))
            }
        }

        SystemBezelStyle.CYBER_ARCADE -> {
            // Neon vertical light beams + synth perspective lines
            val beamX = if (isLeft) px + pw - 10f else px + 10f
            drawLine(theme.stripeA.d(0.95f), Offset(beamX, 0f), Offset(beamX, ph), strokeWidth = 5f)
            drawLine(theme.stripeB.d(0.85f), Offset(beamX + (if (isLeft) -14f else 14f), 0f), Offset(beamX + (if (isLeft) -14f else 14f), ph), strokeWidth = 2.5f)
            for (i in 0..8) {
                val yy = ph * (0.1f + i * 0.1f)
                drawLine(theme.accent.d(0.20f), Offset(px, yy), Offset(px + pw, yy + (if (isLeft) 28f else -28f)), strokeWidth = 1.5f)
            }
        }

        SystemBezelStyle.MUSEUM_DARK -> {
            // Minimalist brushed anodized aluminum lines
            for (i in 0..16) {
                val yy = ph * (i / 16f)
                drawLine(Color.White.d(0.03f), Offset(px, yy), Offset(px + pw, yy), strokeWidth = 1f)
            }
            val lineX = if (isLeft) px + pw - 16f else px + 16f
            drawLine(theme.accent.d(0.28f), Offset(lineX, ph * 0.15f), Offset(lineX, ph * 0.85f), strokeWidth = 2f)
        }

        SystemBezelStyle.RETRO_MAGAZINE -> {
            // Bold 90s geometric blocks & stripes
            drawRect(color = theme.stripeA.d(0.22f), topLeft = Offset(px, ph * 0.14f), size = Size(pw, ph * 0.16f))
            drawRect(color = theme.stripeB.d(0.28f), topLeft = Offset(px, ph * 0.68f), size = Size(pw, ph * 0.16f))
            drawCircle(theme.accent.d(0.85f), radius = minOf(pw, ph) * 0.24f, center = Offset(px + pw * 0.5f, ph * 0.48f), style = Stroke(width = 6f))
            drawCircle(theme.primary.d(0.75f), radius = minOf(pw, ph) * 0.12f, center = Offset(px + pw * 0.5f, ph * 0.48f))
        }

        SystemBezelStyle.NONE, SystemBezelStyle.CUSTOM -> Unit
    }
}

internal fun DrawScope.drawPortraitBezelDecor(
    w: Float,
    h: Float,
    topH: Float,
    botY: Float,
    botH: Float,
    theme: BezelSystemThemeColors,
    style: SystemBezelStyle,
    dim: Float,
) {
    fun Color.d(a: Float = 1f): Color = copy(alpha = (alpha * a * dim).coerceIn(0f, 1f))

    // Top console header banner auto-adapted for portrait mode
    if (topH > 20f) {
        drawRect(
            brush = Brush.horizontalGradient(listOf(theme.secondary.d(), theme.shellTint.d(0.85f), theme.secondary.d())),
            topLeft = Offset.Zero,
            size = Size(w, topH),
        )
        drawRect(
            brush = Brush.horizontalGradient(listOf(theme.stripeA.d(), theme.accent.d(), theme.stripeB.d())),
            topLeft = Offset(0f, (topH - 5f).coerceAtLeast(0f)),
            size = Size(w, 5f),
        )
    }

    // Bottom textured console deck under portrait viewport
    if (botH > 24f) {
        drawRect(
            brush = Brush.verticalGradient(listOf(theme.secondary.d(0.95f), Color(0xFF06080F).d())),
            topLeft = Offset(0f, botY),
            size = Size(w, botH),
        )
        if (style == SystemBezelStyle.CYBER_ARCADE || style == SystemBezelStyle.RETRO_MAGAZINE) {
            drawLine(theme.accent.d(0.35f), Offset(0f, botY + 12f), Offset(w, botY + 12f), strokeWidth = 2f)
        } else {
            // Subtle speaker vents bottom corner
            for (i in 0..4) {
                val sx = w * 0.44f + i * 14f
                drawLine(Color.Black.d(0.45f), Offset(sx, h - 28f), Offset(sx + 5f, h - 14f), strokeWidth = 3f)
            }
        }
    }
}
