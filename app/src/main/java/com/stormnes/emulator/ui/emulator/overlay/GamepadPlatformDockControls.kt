package com.stormnes.emulator.ui.emulator.overlay

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Cached
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Eject
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.VideogameAsset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormnes.emulator.R
import com.stormnes.emulator.data.NesPrefs
import com.stormnes.emulator.model.ConsoleSystem
import com.stormnes.emulator.model.SystemOverlayProfile
import com.stormnes.emulator.ui.common.stormTvFocusRing
import com.stormnes.emulator.ui.theme.SpaceGrotesk
import com.stormnes.emulator.ui.theme.WatermelonMono
import ru.stormgames.nes.NativeCore

internal fun hasSystemExtraControls(system: ConsoleSystem, zapperActive: Boolean): Boolean =
    zapperActive || system == ConsoleSystem.FDS

private data class SystemToggleSpec(
    val icon: ImageVector,
    val tag: String,
    val accent: Color,
)

private fun resolveSystemToggleSpec(system: ConsoleSystem): SystemToggleSpec = when (system) {
    ConsoleSystem.FDS -> SystemToggleSpec(Icons.Filled.Album, "FDS", Color(0xFFFACC15))
    ConsoleSystem.PLAYCHOICE10 -> SystemToggleSpec(Icons.Filled.VideogameAsset, "PC10", Color(0xFF38BDF8))
    ConsoleSystem.VS_SYSTEM -> SystemToggleSpec(Icons.Filled.VideogameAsset, "VS", Color(0xFFFACC15))
    ConsoleSystem.FAMICOM -> SystemToggleSpec(Icons.Filled.People, "2P", Color(0xFFFACC15))
    else -> SystemToggleSpec(Icons.Filled.GpsFixed, "Zapper", Color(0xFFF97316))
}

@Composable
internal fun DockCompactBadge(text: String, color: Color, maxWidthDp: Dp = 76.dp) {
    Box(
        modifier = Modifier
            .widthIn(max = maxWidthDp)
            .clip(RoundedCornerShape(7.dp))
            .background(Color(0xBB111827))
            .border(0.8.dp, color.copy(alpha = 0.45f), RoundedCornerShape(7.dp))
            .padding(horizontal = 6.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = color,
            fontFamily = WatermelonMono,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun DockChipButton(
    label: String,
    accent: Color,
    active: Boolean = false,
    icon: ImageVector? = null,
    compact: Boolean = false,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) accent.copy(alpha = 0.25f) else Color(0xCC111827))
            .border(0.9.dp, if (active) accent else accent.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = if (compact) 5.dp else 7.dp, vertical = if (compact) 3.5.dp else 4.5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(if (compact) 11.dp else 12.dp))
        }
        Text(
            text = label,
            color = if (active) accent else Color.White,
            fontFamily = WatermelonMono,
            fontSize = if (compact) 8.5.sp else 9.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}

@Composable
internal fun StormDrawerIconButton(
    icon: ImageVector,
    accent: Color,
    borderGlow: Color,
    active: Boolean,
    onClick: () -> Unit,
    sizeDp: Dp = 40.dp,
    iconSizeDp: Dp = 20.dp,
    hotkeyStyle: String = "circle",
    pulseWhenActive: Boolean = false,
    contentDescription: String? = null,
    gestureModifier: Modifier? = null,
) {
    val shape = remember(hotkeyStyle) { OverlayCustomizationKit.resolveHotkeyShape(hotkeyStyle) }
    val isMinimal = hotkeyStyle.equals("minimal", ignoreCase = true)
    val activeAccent = if (pulseWhenActive && accent == Color(0xFFA855F7)) Color(0xFF00E5FF) else lerp(borderGlow, accent, 0.35f)

    val glowAlpha by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "hotkeyGlowAlpha",
    )
    val scaleAnim by animateFloatAsState(
        targetValue = if (active) 1.05f else 1.0f,
        animationSpec = tween(durationMillis = 220),
        label = "hotkeyScale",
    )
    val idleBg = if (isMinimal) Color(0x55111827) else Color(0xCC111827)
    val bgColor by animateColorAsState(
        targetValue = if (active) lerp(idleBg, activeAccent, 0.30f) else idleBg,
        animationSpec = tween(durationMillis = 220),
        label = "hotkeyBg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (active) activeAccent else borderGlow.copy(alpha = 0.44f),
        animationSpec = tween(durationMillis = 220),
        label = "hotkeyBorder",
    )
    val tintColor by animateColorAsState(
        targetValue = if (active) lerp(activeAccent, Color.White, 0.25f) else accent,
        animationSpec = tween(durationMillis = 220),
        label = "hotkeyTint",
    )

    val pulseAlpha = if (active && pulseWhenActive) {
        val transition = rememberInfiniteTransition(label = "hotkeyPulse")
        val p by transition.animateFloat(
            initialValue = 0.48f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "hotkeyPulsePhase",
        )
        p
    } else {
        1.0f
    }

    val interactionSource = remember { MutableInteractionSource() }
    val clickMod = gestureModifier?.focusable(interactionSource = interactionSource)
        ?: Modifier.clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
    Box(
        modifier = Modifier
            .size(sizeDp)
            .graphicsLayer {
                scaleX = scaleAnim
                scaleY = scaleAnim
            }
            .drawBehind {
                if (glowAlpha > 0.01f) {
                    val haloR = size.minDimension * (0.68f + 0.14f * pulseAlpha)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(activeAccent.copy(alpha = 0.42f * glowAlpha * pulseAlpha), Color.Transparent),
                            center = center,
                            radius = haloR,
                        ),
                        radius = haloR,
                        center = center,
                    )
                }
            }
            .clip(shape)
            .background(bgColor)
            .border(if (active) 1.6.dp else 1.0.dp, borderColor, shape)
            .hoverable(interactionSource)
            .stormTvFocusRing(interactionSource, shape = shape)
            .then(clickMod),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tintColor, modifier = Modifier.size(iconSizeDp))
    }
}

@Composable
internal fun SystemControlsToggleButton(
    system: ConsoleSystem,
    borderGlow: Color,
    expanded: Boolean,
    hotkeyStyle: String,
    onClick: () -> Unit,
    pillMode: Boolean = false,
    sizeDp: Dp = 34.dp,
    iconSizeDp: Dp = 18.dp,
) {
    val spec = remember(system) { resolveSystemToggleSpec(system) }
    val interactionSource = remember { MutableInteractionSource() }
    if (pillMode) {
        val pillShape = RoundedCornerShape(9.dp)
        Row(
            modifier = Modifier
                .height(28.dp)
                .clip(pillShape)
                .background(if (expanded) borderGlow.copy(alpha = 0.28f) else Color(0xCC111827))
                .border(
                    width = if (expanded) 1.4.dp else 1.0.dp,
                    color = if (expanded) borderGlow else spec.accent.copy(alpha = 0.58f),
                    shape = pillShape,
                )
                .hoverable(interactionSource)
                .stormTvFocusRing(interactionSource, shape = pillShape)
                .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = spec.icon,
                contentDescription = spec.tag,
                tint = if (expanded) borderGlow else spec.accent,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = spec.tag,
                color = if (expanded) borderGlow else Color.White,
                fontFamily = WatermelonMono,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            Icon(
                imageVector = if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                contentDescription = spec.tag,
                tint = if (expanded) borderGlow else spec.accent,
                modifier = Modifier.size(12.dp),
            )
        }
        return
    }

    val shape = remember(hotkeyStyle) { OverlayCustomizationKit.resolveHotkeyShape(hotkeyStyle) }
    val isMinimal = hotkeyStyle.equals("minimal", ignoreCase = true)
    Box(
        modifier = Modifier
            .size(sizeDp)
            .clip(shape)
            .background(if (expanded) borderGlow.copy(alpha = 0.28f) else if (isMinimal) Color(0x55111827) else Color(0xCC111827))
            .border(
                width = if (expanded) 1.5.dp else 1.0.dp,
                color = if (expanded) borderGlow else spec.accent.copy(alpha = 0.58f),
                shape = shape,
            )
            .hoverable(interactionSource)
            .stormTvFocusRing(interactionSource, shape = shape)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
    ) {
        Icon(
            imageVector = spec.icon,
            contentDescription = spec.tag,
            tint = if (expanded) borderGlow else spec.accent,
            modifier = Modifier
                .align(Alignment.Center)
                .size(iconSizeDp),
        )
        Icon(
            imageVector = if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
            contentDescription = spec.tag,
            tint = if (expanded) borderGlow else spec.accent,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(2.dp)
                .size(9.dp),
        )
    }
}

@Composable
internal fun PlatformControlsPopupCard(
    system: ConsoleSystem,
    profile: SystemOverlayProfile,
    fdsStatus: IntArray?,
    zapperActive: Boolean,
    zapperPadOverride: Boolean,
    glow: Color,
    pc10HintVisible: Boolean,
    onTogglePc10Hint: (() -> Unit)?,
    actions: DockActionCallbacks,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val titleText = when (system) {
        ConsoleSystem.FDS -> stringResource(R.string.sgw_tab_fds)
        ConsoleSystem.PLAYCHOICE10 -> stringResource(R.string.sgw_tab_pc10)
        ConsoleSystem.VS_SYSTEM -> stringResource(R.string.sgw_tab_vs)
        ConsoleSystem.FAMICOM -> stringResource(R.string.sgw_tab_famicom)
        else -> stringResource(R.string.nes_zapper_title)
    }
    val closeDesc = stringResource(R.string.close)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xF00B0F1A))
            .border(1.dp, glow.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 24.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = titleText,
                color = Color(0xFFE2E8F0),
                fontFamily = SpaceGrotesk,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 6.dp),
            )
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(Color(0x2EF87171))
                    .border(0.8.dp, Color(0x88F87171), RoundedCornerShape(7.dp))
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = closeDesc,
                    tint = Color(0xFFF87171),
                    modifier = Modifier.size(13.dp),
                )
            }
        }

        when (system) {
            ConsoleSystem.FDS -> {
                val curDisk = (fdsStatus?.getOrNull(1) ?: 0) + 1
                val curSide = if ((fdsStatus?.getOrNull(2) ?: 0) == 0) "A" else "B"
                val inserted = (fdsStatus?.getOrNull(3) ?: 1) != 0
                val diskTag = if (inserted) "D$curDisk:$curSide" else "D$curDisk:OUT"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PopupGridButton(diskTag, Color(0xFFFACC15), active = inserted, modifier = Modifier.weight(1f)) {
                        actions.onFdsNextDisk?.invoke()
                    }
                    PopupGridButton("Flip", glow, icon = Icons.Filled.Cached, modifier = Modifier.weight(1f)) {
                        actions.onFdsFlipSide?.invoke()
                    }
                    PopupGridButton("Eject", Color(0xFFF87171), icon = Icons.Filled.Eject, modifier = Modifier.weight(1f)) {
                        actions.onFdsEjectInsert?.invoke()
                    }
                }
            }
            ConsoleSystem.PLAYCHOICE10 -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PopupGridButton("CH", Color(0xFF38BDF8), modifier = Modifier.weight(1f)) {
                        actions.onPc10KeyPulse?.invoke(NativeCore.KEY_PC10_CH_SEL)
                    }
                    PopupGridButton("ENT", Color(0xFF4ADE80), modifier = Modifier.weight(1f)) {
                        actions.onPc10KeyPulse?.invoke(NativeCore.KEY_PC10_ENTER)
                    }
                    PopupGridButton("RST", Color(0xFFF87171), modifier = Modifier.weight(1f)) {
                        actions.onPc10KeyPulse?.invoke(NativeCore.KEY_PC10_RESET)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PopupGridButton("COIN", Color(0xFFFACC15), icon = Icons.Filled.MonetizationOn, modifier = Modifier.weight(1f)) {
                        actions.onCoinSlotTap?.invoke(0)
                    }
                    PopupGridButton("SRV", Color(0xFFCBD5E1), modifier = Modifier.weight(1f)) {
                        actions.onServiceTap?.invoke()
                    }
                    PopupGridButton("HINT", glow, active = pc10HintVisible, modifier = Modifier.weight(1f)) {
                        onDismiss()
                        onTogglePc10Hint?.invoke()
                    }
                }
            }
            ConsoleSystem.VS_SYSTEM -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PopupGridButton("COIN 1", Color(0xFFFACC15), modifier = Modifier.weight(1f)) {
                        actions.onCoinSlotTap?.invoke(0)
                    }
                    PopupGridButton("COIN 2", Color(0xFFFACC15), modifier = Modifier.weight(1f)) {
                        actions.onCoinSlotTap?.invoke(1)
                    }
                    PopupGridButton("SRV", Color(0xFF38BDF8), modifier = Modifier.weight(1f)) {
                        actions.onServiceTap?.invoke()
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PopupGridButton("1P", Color(0xFF60A5FA), modifier = Modifier.weight(1f)) {
                        actions.onPlayer1StartPulse?.invoke()
                    }
                    PopupGridButton("2P", Color(0xFF4ADE80), modifier = Modifier.weight(1f)) {
                        actions.onPlayer2StartPulse?.invoke()
                    }
                }
            }
            ConsoleSystem.FAMICOM -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PopupGridButton(
                        label = if (profile.famicomTwoPlayerView) "2P View" else "1P / 2P View",
                        accent = Color(0xFFFACC15),
                        active = profile.famicomTwoPlayerView,
                        icon = Icons.Filled.People,
                        modifier = Modifier.weight(1f),
                    ) {
                        NesPrefs.updateOverlayProfile(system) { it.copy(famicomTwoPlayerView = !it.famicomTwoPlayerView) }
                    }
                }
            }
            else -> {}
        }

        if (zapperActive) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PopupGridButton("Reload", Color(0xFFF97316), icon = Icons.Filled.GpsFixed, modifier = Modifier.weight(1f)) {
                    actions.onZapperReload?.invoke()
                }
                PopupGridButton(
                    label = if (zapperPadOverride) "Pad" else "Aim",
                    accent = glow,
                    active = !zapperPadOverride,
                    modifier = Modifier.weight(1f),
                ) {
                    actions.onToggleZapperPadMode?.invoke()
                }
            }
        }
    }
}

@Composable
private fun PopupGridButton(
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    icon: ImageVector? = null,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(9.dp)
    Row(
        modifier = modifier
            .height(34.dp)
            .clip(shape)
            .background(if (active) accent.copy(alpha = 0.26f) else Color(0xFF141B2D))
            .border(if (active) 1.2.dp else 0.9.dp, if (active) accent else accent.copy(alpha = 0.45f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(13.dp))
        }
        Text(
            text = label,
            color = if (active) accent else Color.White,
            fontFamily = WatermelonMono,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
