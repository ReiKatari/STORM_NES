package com.stormnes.emulator.ui.emulator.overlay

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.OpenInFull
import com.stormnes.emulator.ui.common.UnifiedBackButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.stormnes.emulator.R
import com.stormnes.emulator.ui.common.StormDialogImmersiveEffect
import com.stormnes.emulator.ui.common.stormAllSystemBarsPadding
import com.stormnes.emulator.ui.theme.SpaceGrotesk
import com.stormnes.emulator.ui.theme.WatermelonMono
import org.json.JSONObject
import ru.stormgames.nes.NativeCore
import kotlin.math.roundToInt

data class Pc10HintInfo(
    val active: Boolean = false,
    val title: String = "",
    val timeSeconds: Int = 0,
    val credits: Int = 0,
    val channel: Int = 0,
    val page: Int = 0,
    val pageCount: Int = 0,
    val hasInstRom: Boolean = false,
    val lines: List<String> = emptyList(),
)

fun parsePc10HintInfo(jsonStr: String): Pc10HintInfo {
    if (jsonStr.isBlank()) return Pc10HintInfo()
    return runCatching {
        val obj = JSONObject(jsonStr)
        val linesArr = obj.optJSONArray("lines")
        val lines = buildList {
            if (linesArr != null) {
                for (i in 0 until linesArr.length()) {
                    val line = linesArr.optString(i, "")
                    if (line.isNotEmpty()) add(line)
                }
            }
        }
        Pc10HintInfo(
            active = obj.optBoolean("active", false),
            title = obj.optString("title", ""),
            timeSeconds = obj.optInt("timeSeconds", obj.optInt("time_seconds", obj.optInt("time", 0))),
            credits = obj.optInt("credits", 0),
            channel = obj.optInt("channel", 0),
            page = obj.optInt("page", 0),
            pageCount = obj.optInt("pageCount", obj.optInt("page_count", 0)),
            hasInstRom = obj.optBoolean("hasInstRom", obj.optBoolean("has_inst_rom", false)),
            lines = lines,
        )
    }.getOrDefault(Pc10HintInfo())
}

@Composable
fun Pc10HintScreenPanel(
    hintInfo: Pc10HintInfo,
    hintBitmap: Bitmap?,
    effectiveLayout: PlayfieldLayout,
    glow: Color,
    onPc10KeyPulse: ((Int) -> Unit)?,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    portraitControlsTopPx: Float? = null,
    landscapeRightControlsTopPx: Float? = null,
) {
    @Suppress("UNUSED_VARIABLE")
    val unusedRightTop = landscapeRightControlsTopPx
    val density = LocalDensity.current
    val pad6 = with(density) { 6.dp.toPx() }
    val pad8 = with(density) { 8.dp.toPx() }
    var showFullCrtModal by remember { mutableStateOf(false) }

    val closeLabel = stringResource(R.string.close)
    val screenLabel = stringResource(R.string.pc10_hint_screen)
    val baseTitle = stringResource(R.string.sgw_tab_pc10)
    val headerTitle = if (hintInfo.title.isNotBlank()) "PlayChoice-10 - ${hintInfo.title}" else baseTitle
    val channelLabel = stringResource(R.string.pc10_hint_channel)
    val fallbackLines = remember(hintInfo, channelLabel) {
        if (hintInfo.lines.isNotEmpty()) hintInfo.lines
        else listOfNotNull(hintInfo.title.takeIf { it.isNotBlank() }, "$channelLabel: ${hintInfo.channel}")
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (!effectiveLayout.isLandscape && !effectiveLayout.isStretchMode) {
            val deck = effectiveLayout.controlsDeckRect
            val leftPx = deck.left + pad8
            val topPx = effectiveLayout.dockBarRect.bottom + pad6
            val bottomLimitPx = (portraitControlsTopPx ?: deck.bottom) - pad8
            val maxW = (deck.width - pad8 * 2f).coerceAtLeast(160f)
            val maxH = (bottomLimitPx - topPx).coerceAtLeast(with(density) { 72.dp.toPx() })
            Pc10HintCard(
                headerTitle = headerTitle,
                screenLabel = screenLabel,
                closeLabel = closeLabel,
                hintBitmap = hintBitmap,
                fallbackLines = fallbackLines,
                glow = glow,
                onOpenFullCrt = { showFullCrtModal = true },
                onPc10KeyPulse = onPc10KeyPulse,
                onClose = onClose,
                modifier = Modifier
                    .offset { IntOffset(leftPx.roundToInt(), topPx.roundToInt()) }
                    .width(with(density) { maxW.toDp() })
                    .height(with(density) { maxH.toDp() }),
            )
        } else {
            val containerWDp = with(density) { effectiveLayout.containerW.toFloat().toDp() }
            val containerHDp = with(density) { effectiveLayout.containerH.toFloat().toDp() }
            val safeTopDp = with(density) { effectiveLayout.safeTopPx.toDp() }
            val cardWDp = if (effectiveLayout.hasSideWings) {
                val gameWDp = with(density) { effectiveLayout.gameRect.width.toDp() }
                minOf(268.dp, (gameWDp - 12.dp).coerceAtLeast(216.dp))
            } else {
                minOf(268.dp, (containerWDp - 24.dp).coerceAtLeast(216.dp))
            }
            val cardHDp = minOf(212.dp, (containerHDp - safeTopDp - 20.dp).coerceAtLeast(124.dp))
            val topPx = with(density) {
                if (effectiveLayout.hasSideWings) maxOf(effectiveLayout.safeTopPx + 8.dp.toPx(), 10.dp.toPx())
                else effectiveLayout.safeTopPx + 44.dp.toPx()
            }
            val centerX = if (effectiveLayout.hasSideWings) effectiveLayout.gameRect.center.x else effectiveLayout.containerW * 0.5f
            val leftPx = (centerX - with(density) { cardWDp.toPx() } * 0.5f).coerceAtLeast(pad8)

            Pc10HintCard(
                headerTitle = headerTitle,
                screenLabel = screenLabel,
                closeLabel = closeLabel,
                hintBitmap = hintBitmap,
                fallbackLines = fallbackLines,
                glow = glow,
                onOpenFullCrt = { showFullCrtModal = true },
                onPc10KeyPulse = onPc10KeyPulse,
                onClose = onClose,
                modifier = Modifier
                    .offset { IntOffset(leftPx.roundToInt(), topPx.roundToInt()) }
                    .width(cardWDp)
                    .height(cardHDp),
            )
        }
    }

    if (showFullCrtModal) {
        Pc10FullCrtDialog(
            headerTitle = headerTitle,
            screenLabel = screenLabel,
            closeLabel = closeLabel,
            hintBitmap = hintBitmap,
            fallbackLines = fallbackLines,
            glow = glow,
            onPc10KeyPulse = onPc10KeyPulse,
            onDismiss = { showFullCrtModal = false },
        )
    }
}

@Composable
private fun Pc10HintCard(
    headerTitle: String,
    screenLabel: String,
    closeLabel: String,
    hintBitmap: Bitmap?,
    fallbackLines: List<String>,
    glow: Color,
    onOpenFullCrt: () -> Unit,
    onPc10KeyPulse: ((Int) -> Unit)?,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xF20A0F18))
            .border(1.1.dp, glow.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(30.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = headerTitle,
                color = Color(0xFF4ADE80),
                fontFamily = SpaceGrotesk,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 2.dp),
            )
            DockChipButton("CH", Color(0xFF38BDF8), compact = true) {
                onPc10KeyPulse?.invoke(NativeCore.KEY_PC10_CH_SEL)
            }
            DockChipButton("ENT", Color(0xFF4ADE80), compact = true) {
                onPc10KeyPulse?.invoke(NativeCore.KEY_PC10_ENTER)
            }
            HintHeaderIconButton(Icons.Filled.OpenInFull, Color(0xFF94A3B8), screenLabel, onOpenFullCrt)
            HintHeaderIconButton(Icons.Filled.Close, Color(0xFFF87171), closeLabel, onClose)
        }

        Pc10CrtPreviewBox(
            hintBitmap = hintBitmap,
            screenLabel = screenLabel,
            fallbackLines = fallbackLines,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clickable(onClick = onOpenFullCrt),
        )
    }
}

@Composable
private fun HintHeaderIconButton(
    icon: ImageVector,
    accent: Color,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(24.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(accent.copy(alpha = 0.16f))
            .border(0.8.dp, accent.copy(alpha = 0.52f), RoundedCornerShape(7.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = accent, modifier = Modifier.size(13.dp))
    }
}

@Composable
private fun Pc10FullCrtDialog(
    headerTitle: String,
    screenLabel: String,
    closeLabel: String,
    hintBitmap: Bitmap?,
    fallbackLines: List<String>,
    glow: Color,
    onPc10KeyPulse: ((Int) -> Unit)?,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        StormDialogImmersiveEffect()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xE6050812))
                .stormAllSystemBarsPadding()
                .padding(14.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.Center,
        ) {
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                val isLandscape = maxWidth > maxHeight
                val cardModifier = if (isLandscape) {
                    Modifier.widthIn(max = 680.dp).fillMaxSize()
                } else {
                    Modifier.widthIn(max = 680.dp).fillMaxWidth().fillMaxHeight(0.84f)
                }
                Column(
                    modifier = cardModifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFA0A0F18))
                        .border(1.4.dp, glow.copy(alpha = 0.75f), RoundedCornerShape(14.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        )
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(38.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = headerTitle,
                            color = Color(0xFF4ADE80),
                            fontFamily = SpaceGrotesk,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 4.dp),
                        )
                        DockChipButton("CH", Color(0xFF38BDF8), compact = true) {
                            onPc10KeyPulse?.invoke(NativeCore.KEY_PC10_CH_SEL)
                        }
                        DockChipButton("ENT", Color(0xFF4ADE80), compact = true) {
                            onPc10KeyPulse?.invoke(NativeCore.KEY_PC10_ENTER)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Pc10CrtPreviewBox(
                            hintBitmap = hintBitmap,
                            screenLabel = screenLabel,
                            fallbackLines = fallbackLines,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        UnifiedBackButton(onClick = onDismiss)
                    }
                }
            }
        }
    }
}

@Composable
private fun Pc10CrtPreviewBox(
    hintBitmap: Bitmap?,
    screenLabel: String,
    fallbackLines: List<String>,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF040806))
            .border(1.dp, Color(0xFF22C55E).copy(alpha = 0.50f), RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center,
    ) {
        val imageBitmap = remember(hintBitmap) { hintBitmap?.asImageBitmap() }
        if (imageBitmap != null) {
            Image(
                bitmap = imageBitmap,
                contentDescription = screenLabel,
                filterQuality = FilterQuality.None,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(2.dp),
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                fallbackLines.forEach { line ->
                    Text(
                        text = line,
                        color = Color(0xFF4ADE80),
                        fontFamily = WatermelonMono,
                        fontSize = 9.sp,
                        lineHeight = 11.5.sp,
                    )
                }
            }
        }
        Canvas(modifier = Modifier.fillMaxSize()) {
            val step = 4f
            var y = 0f
            while (y < size.height) {
                drawLine(Color.Black.copy(alpha = 0.22f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                y += step
            }
        }
    }
}
