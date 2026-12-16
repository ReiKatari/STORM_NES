package com.stormnes.emulator.ui.common

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Rect
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormnes.emulator.R
import com.stormnes.emulator.data.NesPrefs
import com.stormnes.emulator.data.ShaderRepository
import com.stormnes.emulator.ui.theme.SpaceGrotesk
import com.stormnes.emulator.ui.theme.WatermelonMono
import com.stormnes.emulator.ui.theme.watermelon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.stormgames.nes.NativeCore
import kotlin.math.abs
import kotlin.math.roundToInt

private val NES_GLYPHS_5X7: Map<Char, IntArray> = mapOf(
    'S' to intArrayOf(0x1E, 0x21, 0x20, 0x1E, 0x01, 0x21, 0x1E),
    'T' to intArrayOf(0x3F, 0x0C, 0x0C, 0x0C, 0x0C, 0x0C, 0x0C),
    'O' to intArrayOf(0x1E, 0x21, 0x21, 0x21, 0x21, 0x21, 0x1E),
    'R' to intArrayOf(0x3E, 0x21, 0x21, 0x3E, 0x24, 0x22, 0x21),
    'M' to intArrayOf(0x21, 0x33, 0x2D, 0x21, 0x21, 0x21, 0x21),
    'N' to intArrayOf(0x21, 0x31, 0x29, 0x25, 0x23, 0x21, 0x21),
    'E' to intArrayOf(0x3F, 0x20, 0x20, 0x3E, 0x20, 0x20, 0x3F),
    'C' to intArrayOf(0x1E, 0x21, 0x20, 0x20, 0x20, 0x21, 0x1E),
    'W' to intArrayOf(0x21, 0x21, 0x21, 0x2D, 0x2D, 0x33, 0x21),
    'L' to intArrayOf(0x20, 0x20, 0x20, 0x20, 0x20, 0x20, 0x3F),
    'D' to intArrayOf(0x3E, 0x21, 0x21, 0x21, 0x21, 0x21, 0x3E),
    'I' to intArrayOf(0x1E, 0x0C, 0x0C, 0x0C, 0x0C, 0x0C, 0x1E),
    '0' to intArrayOf(0x1E, 0x21, 0x23, 0x25, 0x29, 0x21, 0x1E),
    '1' to intArrayOf(0x0C, 0x1C, 0x0C, 0x0C, 0x0C, 0x0C, 0x3F),
    '2' to intArrayOf(0x1E, 0x21, 0x01, 0x0E, 0x10, 0x20, 0x3F),
    '3' to intArrayOf(0x1E, 0x21, 0x01, 0x0E, 0x01, 0x21, 0x1E),
    '4' to intArrayOf(0x02, 0x06, 0x0A, 0x12, 0x3F, 0x02, 0x02),
    '8' to intArrayOf(0x1E, 0x21, 0x21, 0x1E, 0x21, 0x21, 0x1E),
    '-' to intArrayOf(0x00, 0x00, 0x00, 0x1E, 0x00, 0x00, 0x00),
    'X' to intArrayOf(0x21, 0x12, 0x0C, 0x0C, 0x0C, 0x12, 0x21),
)

private fun drawNesHudText(px: IntArray, w: Int, h: Int, text: String, startX: Int, startY: Int, color: Int) {
    var cursorX = startX
    for (ch in text) {
        val glyph = NES_GLYPHS_5X7[ch]
        if (glyph != null) {
            for (row in 0 until 7) {
                val py = startY + row
                if (py !in 0 until h) continue
                val bits = glyph[row]
                for (col in 0 until 6) {
                    val pxX = cursorX + col
                    if (pxX in 0 until w && ((bits ushr (5 - col)) and 1) != 0) {
                        px[py * w + pxX] = color
                    }
                }
            }
        }
        cursorX += 7
    }
}

private fun buildNesSampleBitmap(): Bitmap {
    val w = 256
    val h = 240
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val px = IntArray(w * h)
    val skyBlue = AndroidColor.rgb(92, 148, 252)
    val skyLight = AndroidColor.rgb(124, 176, 252)
    val cloudWhite = AndroidColor.rgb(252, 252, 252)
    val hillDark = AndroidColor.rgb(0, 168, 0)
    val hillLight = AndroidColor.rgb(128, 208, 16)
    val brickMain = AndroidColor.rgb(200, 76, 12)
    val brickDark = AndroidColor.rgb(0, 0, 0)
    val brickLight = AndroidColor.rgb(252, 188, 176)
    val qGold = AndroidColor.rgb(252, 152, 56)
    val qShine = AndroidColor.rgb(252, 216, 168)
    val pipeLight = AndroidColor.rgb(184, 248, 24)
    val pipeMid = AndroidColor.rgb(0, 168, 0)
    val pipeDark = AndroidColor.rgb(0, 88, 0)
    val hudTextWhite = AndroidColor.rgb(252, 252, 252)
    val hudGold = AndroidColor.rgb(252, 216, 56)

    for (y in 0 until h) {
        for (x in 0 until w) {
            val idx = y * w + x
            var c = when {
                y < 32 -> skyLight
                y < 208 -> skyBlue
                else -> {
                    val tx = x and 15
                    val ty = y and 15
                    when {
                        ty == 0 || tx == 0 -> brickLight
                        ty == 15 || tx == 15 || (ty == 8 && tx in 1..14) -> brickDark
                        else -> brickMain
                    }
                }
            }

            if (y in 44..66) {
                val dx1 = (x - 56) / 2f
                val dy1 = (y - 56).toFloat()
                val dx2 = (x - 196) / 2f
                val dy2 = (y - 50).toFloat()
                if (dx1 * dx1 + dy1 * dy1 <= 110f || dx2 * dx2 + dy2 * dy2 <= 95f) {
                    c = cloudWhite
                }
            }

            val hillX = x - 36
            val hillTop = 152 + abs(hillX)
            if (y in hillTop..207 && hillX in -56..56) {
                c = if ((x + y) % 13 == 0) hillLight else hillDark
            }

            if (y in 128..143 && x in 88..167) {
                val blockIdx = (x - 88) / 16
                val bx = (x - 88) and 15
                val by = (y - 128) and 15
                c = if (blockIdx == 1 || blockIdx == 3) {
                    when {
                        bx == 0 || by == 0 || bx == 15 || by == 15 -> brickDark
                        bx in 5..10 && by in 3..9 && (by == 3 || bx == 10 || (by == 7 && bx >= 7)) -> qShine
                        bx in 7..8 && by in 11..12 -> qShine
                        else -> qGold
                    }
                } else {
                    when {
                        by == 0 || by == 7 || by == 15 || bx == 0 || bx == 15 -> brickDark
                        by == 1 -> brickLight
                        else -> brickMain
                    }
                }
            }

            if (y in 160..207) {
                val inRim = y < 176 && x in 190..225
                val inBody = y >= 176 && x in 194..221
                if (inRim || inBody) {
                    val leftEdge = if (inRim) 190 else 194
                    val rightEdge = if (inRim) 225 else 221
                    val rel = x - leftEdge
                    c = when {
                        x == leftEdge || x == rightEdge || y == 160 || y == 175 -> brickDark
                        rel in 3..7 || rel == 10 -> pipeLight
                        rel > (rightEdge - leftEdge) - 6 -> pipeDark
                        else -> pipeMid
                    }
                }
            }

            if (x in 54..69 && y in 184..207) {
                val sx = x - 54
                val sy = y - 184
                if (sy in 0..4 && sx in 3..13) c = AndroidColor.rgb(216, 40, 0)
                else if (sy in 5..11 && sx in 4..12) c = AndroidColor.rgb(252, 152, 56)
                else if (sy in 12..19 && sx in 3..12) c = AndroidColor.rgb(0, 88, 248)
                else if (sy in 20..23 && (sx in 2..6 || sx in 9..13)) c = AndroidColor.rgb(136, 20, 0)
            }

            if (y in 24..31 && x in 16..111) {
                val swatch = (x - 16) / 12
                c = when (swatch) {
                    0 -> AndroidColor.rgb(216, 40, 0)
                    1 -> AndroidColor.rgb(252, 152, 56)
                    2 -> AndroidColor.rgb(252, 216, 56)
                    3 -> AndroidColor.rgb(0, 168, 0)
                    4 -> AndroidColor.rgb(0, 232, 216)
                    5 -> AndroidColor.rgb(0, 88, 248)
                    6 -> AndroidColor.rgb(148, 0, 132)
                    else -> AndroidColor.rgb(252, 252, 252)
                }
            }

            px[idx] = c
        }
    }

    drawNesHudText(px, w, h, "STORM", 16, 10, hudTextWhite)
    drawNesHudText(px, w, h, "004800", 16, 18, hudGold)
    drawNesHudText(px, w, h, "COINS", 82, 10, hudTextWhite)
    drawNesHudText(px, w, h, "X12", 86, 18, hudGold)
    drawNesHudText(px, w, h, "WORLD", 142, 10, hudTextWhite)
    drawNesHudText(px, w, h, "1-1", 148, 18, hudTextWhite)
    drawNesHudText(px, w, h, "TIME", 204, 10, hudTextWhite)
    drawNesHudText(px, w, h, "384", 208, 18, hudGold)

    bmp.setPixels(px, 0, w, 0, 0, w, h)
    return bmp
}

private class PreviewRenderScratch {
    var srcPx = IntArray(0)
    var outPx = IntArray(0)

    fun ensureBuffers(srcLen: Int, outLen: Int) {
        if (srcPx.size < srcLen) srcPx = IntArray(srcLen)
        if (outPx.size < outLen) outPx = IntArray(outLen)
    }

    fun release() {
        srcPx = IntArray(0)
        outPx = IntArray(0)
    }
}

private fun hasNonBlackPreviewPixels(pixels: IntArray, count: Int): Boolean {
    val n = count.coerceAtMost(pixels.size)
    // Sample with a small stride if large, or scan all (512x480 = 245k ints < 0.2ms)
    for (i in 0 until n step 4) {
        if ((pixels[i] and 0x00FFFFFF) != 0) return true
    }
    return false
}

private fun resolveFallbackPreviewFilterMode(filterMode: Int, slangpPath: String): Int {
    if (slangpPath.isBlank()) return filterMode
    val name = slangpPath.substringAfterLast('/').substringAfterLast('\\').lowercase()
    return when {
        name.contains("crt") || name.contains("lottes") || name.contains("scanline") -> NativeCore.FILTER_CRT_SCANLINES
        name.contains("lcd") || name.contains("dot") -> NativeCore.FILTER_LCD_GRID
        name.contains("fsr3") -> NativeCore.FILTER_FSR3
        name.contains("fsr") -> NativeCore.FILTER_FSR1
        name.contains("xbr") || name.contains("sabr") || name.contains("hq") || name.contains("scalefx") || name.contains("scale2x") -> NativeCore.FILTER_XBRZ_LITE
        name.contains("sharp") || name.contains("pixellate") -> NativeCore.FILTER_SHARP_BILINEAR
        name.contains("bilinear") -> NativeCore.FILTER_BILINEAR
        name.contains("nearest") -> NativeCore.FILTER_NEAREST
        else -> filterMode
    }
}

private fun renderShaderPreviewBitmap(
    context: Context,
    source: Bitmap,
    filterMode: Int,
    slangpPath: String,
    ccMode: Int,
    scratch: PreviewRenderScratch,
): Bitmap {
    val sw = source.width.coerceAtLeast(1)
    val sh = source.height.coerceAtLeast(1)
    var scaledTemp: Bitmap? = null
    val normSrc = if (sw > 256 || sh > 240) {
        Bitmap.createScaledBitmap(source, 256, 240, false).also { scaledTemp = it }
    } else {
        source
    }
    val nw = normSrc.width
    val nh = normSrc.height
    val scale = 2
    val dw = nw * scale
    val dh = nh * scale
    val outLen = dw * dh

    scratch.ensureBuffers(nw * nh, outLen)
    val srcPx = scratch.srcPx
    val out = scratch.outPx
    normSrc.getPixels(srcPx, 0, nw, 0, 0, nw, nh)

    // Always allocate a distinct Bitmap per render so Compose ImageBitmap state never sees stale mutated pixels
    val outBitmap = Bitmap.createBitmap(dw, dh, Bitmap.Config.ARGB_8888)

    val playablePath = if (slangpPath.isNotBlank()) {
        runCatching { ShaderRepository.resolvePlayableSlangpPath(context, slangpPath) }.getOrDefault(slangpPath)
    } else {
        ""
    }
    val slangRendered = if (playablePath.isNotBlank()) {
        runCatching {
            NativeCore.nativeRenderSlangPresetPreview(
                srcPx,
                nw,
                nh,
                playablePath,
                out,
                dw,
                dh,
                ccMode,
            ) && hasNonBlackPreviewPixels(out, outLen)
        }.getOrDefault(false)
    } else {
        false
    }

    if (slangRendered) {
        scaledTemp?.let { if (!it.isRecycled) it.recycle() }
        outBitmap.setPixels(out, 0, dw, 0, 0, dw, dh)
        return outBitmap
    }

    val fallbackMode = resolveFallbackPreviewFilterMode(filterMode, slangpPath)
    val rc = runCatching {
        NativeCore.nativeRenderPostProcessPreview(srcPx, nw, nh, fallbackMode, ccMode, out, dw, dh)
    }.getOrDefault(-1)

    if (rc == 0) {
        scaledTemp?.let { if (!it.isRecycled) it.recycle() }
        outBitmap.setPixels(out, 0, dw, 0, 0, dw, dh)
        return outBitmap
    }

    AndroidCanvas(outBitmap).drawBitmap(
        normSrc,
        Rect(0, 0, nw, nh),
        Rect(0, 0, dw, dh),
        Paint().apply { isFilterBitmap = false },
    )
    scaledTemp?.let { if (!it.isRecycled) it.recycle() }
    return outBitmap
}

@Composable
fun ShaderBeforeAfterPreviewCard(
    filterMode: Int,
    slangpPath: String,
    activeLabel: String,
    liveFrameBitmap: Bitmap? = null,
    modifier: Modifier = Modifier,
    previewHeight: Dp? = 180.dp,
    fillPreviewHeight: Boolean = false,
    compactHeader: Boolean = false,
) {
    val colors = watermelon
    val context = LocalContext.current
    var previewMode by remember { mutableStateOf(ShaderPreviewMode.SPLIT) }
    var splitFraction by remember { mutableFloatStateOf(0.5f) }
    val ccMode = NesPrefs.coreConfigState.value.colorCorrectionMode

    val ownedSampleBitmap = remember { buildNesSampleBitmap() }
    val scratch = remember { PreviewRenderScratch() }
    val sourceBitmap = remember(liveFrameBitmap, ownedSampleBitmap) {
        if (liveFrameBitmap != null && !liveFrameBitmap.isRecycled) liveFrameBitmap else ownedSampleBitmap
    }
    val isNearestPreview = remember(filterMode, slangpPath) {
        slangpPath.isBlank() && filterMode == NativeCore.FILTER_NEAREST
    }

    var beforeImg by remember(sourceBitmap) { mutableStateOf<ImageBitmap?>(null) }
    var afterImg by remember(sourceBitmap, filterMode, slangpPath) { mutableStateOf<ImageBitmap?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            scratch.release()
            if (!ownedSampleBitmap.isRecycled) {
                ownedSampleBitmap.recycle()
            }
            runCatching { NativeCore.nativeReleaseSlangPreviewer() }
        }
    }

    LaunchedEffect(sourceBitmap, filterMode, slangpPath, ccMode) {
        val (origBmp, procBmp) = withContext(Dispatchers.Default) {
            sourceBitmap.asImageBitmap() to renderShaderPreviewBitmap(
                context = context,
                source = sourceBitmap,
                filterMode = filterMode,
                slangpPath = slangpPath,
                ccMode = ccMode,
                scratch = scratch,
            ).asImageBitmap()
        }
        beforeImg = origBmp
        afterImg = procBmp
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.bg)
            .border(1.dp, colors.line, RoundedCornerShape(14.dp))
            .padding(if (compactHeader) 8.dp else 10.dp),
        verticalArrangement = Arrangement.spacedBy(if (compactHeader) 6.dp else 8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (compactHeader) Modifier.height(28.dp) else Modifier),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = Icons.Filled.Visibility,
                    contentDescription = null,
                    tint = colors.green,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = activeLabel,
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                ShaderPreviewMode.entries.forEach { mode ->
                    val selected = previewMode == mode
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(if (selected) colors.greenDim else colors.surface2)
                            .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(7.dp))
                            .clickable { previewMode = mode }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = stringResource(mode.labelRes),
                            color = if (selected) colors.green else colors.text2,
                            fontFamily = WatermelonMono,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }

        val previewSizeModifier = when {
            fillPreviewHeight -> Modifier.fillMaxWidth().weight(1f)
            previewHeight != null -> Modifier.fillMaxWidth().height(previewHeight)
            else -> Modifier.fillMaxWidth().height(180.dp)
        }
        Box(
            modifier = previewSizeModifier
                .clip(RoundedCornerShape(10.dp))
                .background(Color.Black)
                .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                .pointerInput(previewMode) {
                    detectTapGestures { offset ->
                        if (previewMode == ShaderPreviewMode.SPLIT && size.width > 0) {
                            splitFraction = (offset.x / size.width.toFloat()).coerceIn(0.05f, 0.95f)
                        }
                    }
                }
                .pointerInput(previewMode) {
                    detectHorizontalDragGestures { change, _ ->
                        if (previewMode == ShaderPreviewMode.SPLIT && size.width > 0) {
                            change.consume()
                            splitFraction = (change.position.x / size.width.toFloat()).coerceIn(0.05f, 0.95f)
                        }
                    }
                },
        ) {
            val orig = beforeImg
            val proc = afterImg
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cw = size.width.roundToInt().coerceAtLeast(1)
                val ch = size.height.roundToInt().coerceAtLeast(1)
                val dstSize = IntSize(cw, ch)
                when (previewMode) {
                    ShaderPreviewMode.BEFORE -> {
                        if (orig != null) {
                            drawImage(
                                image = orig,
                                dstOffset = IntOffset.Zero,
                                dstSize = dstSize,
                                filterQuality = FilterQuality.None,
                            )
                        }
                    }
                    ShaderPreviewMode.AFTER -> {
                        if (proc != null) {
                            drawImage(
                                image = proc,
                                dstOffset = IntOffset.Zero,
                                dstSize = dstSize,
                                filterQuality = if (isNearestPreview) FilterQuality.None else FilterQuality.Low,
                            )
                        }
                    }
                    ShaderPreviewMode.SPLIT -> {
                        val splitX = size.width * splitFraction
                        if (orig != null) {
                            clipRect(left = 0f, top = 0f, right = splitX, bottom = size.height) {
                                drawImage(
                                    image = orig,
                                    dstOffset = IntOffset.Zero,
                                    dstSize = dstSize,
                                    filterQuality = FilterQuality.None,
                                )
                            }
                        }
                        if (proc != null) {
                            clipRect(left = splitX, top = 0f, right = size.width, bottom = size.height) {
                                drawImage(
                                    image = proc,
                                    dstOffset = IntOffset.Zero,
                                    dstSize = dstSize,
                                    filterQuality = if (isNearestPreview) FilterQuality.None else FilterQuality.Low,
                                )
                            }
                        }
                        drawLine(
                            color = colors.green,
                            start = Offset(splitX, 0f),
                            end = Offset(splitX, size.height),
                            strokeWidth = 3f,
                        )
                        drawCircle(
                            color = colors.surface,
                            radius = 16f,
                            center = Offset(splitX, size.height * 0.5f),
                        )
                        drawCircle(
                            color = colors.green,
                            radius = 16f,
                            center = Offset(splitX, size.height * 0.5f),
                            style = Stroke(width = 3f),
                        )
                    }
                }
            }

            if (previewMode != ShaderPreviewMode.AFTER) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = stringResource(R.string.shader_preview_original),
                        color = Color.White,
                        fontFamily = WatermelonMono,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            if (previewMode != ShaderPreviewMode.BEFORE) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .border(1.dp, colors.green.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = stringResource(R.string.shader_preview_after),
                        color = colors.green,
                        fontFamily = WatermelonMono,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}
