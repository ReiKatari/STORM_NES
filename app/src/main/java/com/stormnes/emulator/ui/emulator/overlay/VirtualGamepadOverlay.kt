package com.stormnes.emulator.ui.emulator.overlay

import androidx.compose.foundation.layout.padding

import android.graphics.Bitmap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.Text
import androidx.compose.ui.Alignment
import com.stormnes.emulator.ui.theme.WatermelonMono
import com.stormnes.emulator.model.ConsoleSystem
import com.stormnes.emulator.model.OverlayLayoutPreset
import com.stormnes.emulator.model.RightStickMapping
import com.stormnes.emulator.model.SystemOverlayProfile
import com.stormnes.emulator.ui.emulator.skin.NesSkinId
import com.stormnes.emulator.ui.emulator.skin.Skin3DRepository
import com.stormnes.emulator.ui.emulator.skin.Skin3DTouchAlignmentMapper
import ru.stormgames.nes.NativeCore
import kotlin.math.roundToInt

@Composable
fun VirtualGamepadOverlay(
    system: ConsoleSystem,
    profile: SystemOverlayProfile,
    fastForwardActive: Boolean,
    fastForwardMultiplier: Float = 2.0f,
    rewindActive: Boolean = false,
    rewindSpeedMultiplier: Float = 1.0f,
    virtualPort: Int = 0,
    onKeyMaskChanged: (Int) -> Unit,
    onQuickSave: () -> Unit,
    onQuickLoad: () -> Unit,
    onToggleFastForward: () -> Unit,
    onSetFastForward: ((Boolean) -> Unit)? = null,
    onSetRewind: ((Boolean) -> Unit)? = null,
    onSelectFastForwardSpeed: (Float) -> Unit = {},
    onSelectRewindSpeed: (Float) -> Unit = {},
    onRewindTap: () -> Unit,
    onOpenMenu: () -> Unit,
    onTakeScreenshot: () -> Unit = {},
    modifier: Modifier = Modifier,
    onTurboMaskChanged: (Int) -> Unit = {},
    hideGameplayControls: Boolean = false,
    playfieldLayout: PlayfieldLayout? = null,
    zapperActive: Boolean = false,
    zapperPadOverride: Boolean = false,
    onToggleZapperPadMode: (() -> Unit)? = null,
    onZapperReload: (() -> Unit)? = null,
    fdsStatus: IntArray? = null,
    onFdsFlipSide: (() -> Unit)? = null,
    onFdsEjectInsert: (() -> Unit)? = null,
    onFdsNextDisk: (() -> Unit)? = null,
    onCoinSlotTap: ((Int) -> Unit)? = null,
    onServiceTap: (() -> Unit)? = null,
    onPc10KeyPulse: ((Int) -> Unit)? = null,
    onPlayer1StartPulse: (() -> Unit)? = null,
    onPlayer2StartPulse: (() -> Unit)? = null,
    onMicChanged: ((Boolean) -> Unit)? = null,
    pc10HintVisible: Boolean = false,
    onTogglePc10Hint: (() -> Unit)? = null,
    pc10HintInfo: Pc10HintInfo? = null,
    pc10HintBitmap: Bitmap? = null,
    zapperReticleNormalized: Offset? = null,
    zapperFlashPulse: Long = 0L,
    skinId: NesSkinId = NesSkinId.NONE,
) {
    val context = LocalContext.current
    val vibrator = remember(context) { resolveVibrator(context) }
    val style = remember(profile.buttonStyle, profile.customAccentColorHex, virtualPort) {
        val base = OverlayCustomizationKit.applyAccentTint(ButtonThemeManager.resolve(profile.buttonStyle), profile.customAccentColorHex)
        if (virtualPort == 1) {
            val p2Emerald = Color(0xFF10B981)
            base.copy(
                glow = lerp(base.glow, p2Emerald, 0.72f),
                dpadBorder = lerp(base.dpadBorder, p2Emerald, 0.65f),
            )
        } else {
            base
        }
    }
    val alpha = (profile.opacityPercent.coerceIn(20, 100) / 100f)
    val baseScale = (profile.scalePercent.coerceIn(70, 140) / 100f)
    val preset = OverlayLayoutPreset.fromKey(profile.layoutPreset)
    val meta = remember(system, profile) { resolvePlatformLayoutMeta(system, profile) }
    val touchState = rememberGamepadTouchState()
    val radialState = rememberFastForwardRadialState()
    val rewindRadialState = rememberFastForwardRadialState()

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val w = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val h = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        radialState.containerW = w
        radialState.containerH = h
        rewindRadialState.containerW = w
        rewindRadialState.containerH = h
        val density = LocalDensity.current
        val layoutDirection = LocalLayoutDirection.current
        val safeDrawing = WindowInsets.safeDrawing
        val safeLeftPx = safeDrawing.getLeft(density, layoutDirection).toFloat()
        val safeTopPx = safeDrawing.getTop(density).toFloat()
        val safeRightPx = safeDrawing.getRight(density, layoutDirection).toFloat()
        val safeBottomPx = safeDrawing.getBottom(density).toFloat()
        val densityPx = density.density

        val effectiveLayout = playfieldLayout ?: remember(
            w, h, safeLeftPx, safeTopPx, safeRightPx, safeBottomPx, densityPx,
        ) {
            PlayfieldLayoutSolver.solve(
                containerW = w.roundToInt(),
                containerH = h.roundToInt(),
                nativeW = 256,
                nativeH = 240,
                skinId = NesSkinId.NONE,
                aspectMode = 0,
                customScreen = null,
                safeLeftPx = safeLeftPx,
                safeTopPx = safeTopPx,
                safeRightPx = safeRightPx,
                safeBottomPx = safeBottomPx,
                densityPx = densityPx,
            )
        }
        val isLandscape = effectiveLayout.isLandscape
        val activeControls = if (isLandscape) profile.landscapeControls else profile.portraitControls

        val rawRects = remember(
            w, h, system, isLandscape, preset, profile, baseScale, activeControls,
            safeLeftPx, safeTopPx, safeRightPx, safeBottomPx, densityPx, effectiveLayout,
        ) {
            computeOverlayControlRects(
                width = w,
                height = h,
                system = system,
                profile = profile,
                safeLeftPx = safeLeftPx,
                safeTopPx = safeTopPx,
                safeRightPx = safeRightPx,
                safeBottomPx = safeBottomPx,
                densityPx = densityPx,
                playfieldLayout = effectiveLayout,
            )
        }
        val rects = remember(
            rawRects, context, skinId, system, isLandscape, w, h, preset,
            profile.swapDpadAndStick, safeLeftPx, safeTopPx, safeRightPx, safeBottomPx, effectiveLayout,
        ) {
            alignNesRectsWithSkin3D(
                context = context,
                rects = rawRects,
                system = system,
                skinId = skinId,
                preset = preset,
                isLandscape = isLandscape,
                containerW = w,
                containerH = h,
                swapDpadAndStick = profile.swapDpadAndStick,
                safeLeftPx = safeLeftPx,
                safeTopPx = safeTopPx,
                safeRightPx = safeRightPx,
                safeBottomPx = safeBottomPx,
                dockRect = effectiveLayout.dockBarRect,
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .alpha(alpha)
                .gamepadTouchDispatcher(
                    state = touchState,
                    rects = rects,
                    system = system,
                    profile = profile,
                    meta = meta,
                    effectiveLayout = effectiveLayout,
                    hideGameplayControls = hideGameplayControls,
                    vibrator = vibrator,
                    onKeyMaskChanged = onKeyMaskChanged,
                    onTurboMaskChanged = onTurboMaskChanged,
                    onToggleFastForward = onToggleFastForward,
                    onRewindTap = onRewindTap,
                    onQuickSave = onQuickSave,
                    onQuickLoad = onQuickLoad,
                    onMicChanged = onMicChanged,
                ),
        ) {
            val gameplayAlpha by animateFloatAsState(
                targetValue = if (hideGameplayControls) 0f else if (zapperActive && !zapperPadOverride) 0.35f else 1f,
                animationSpec = tween(200),
                label = "gameplayOverlayFade",
            )
            if (gameplayAlpha > 0.01f) {
                Box(modifier = Modifier.fillMaxSize().alpha(gameplayAlpha)) {
                    if (profile.showDpad) {
                        val leftMode = profile.effectiveLeftControlMode(system)
                        if (leftMode == 2) {
                            val floatingOrigin = if (touchState.stickPointerId != -1) touchState.floatingStickOrigin else null
                            if (floatingOrigin != null) {
                                Box(modifier = Modifier.fillMaxSize().alpha(0.58f)) {
                                    ModernAnalogStick(
                                        center = floatingOrigin,
                                        isArcadeLever = meta.isArcadeSystem,
                                        radius = rects.dpadRadius,
                                        stickDxProvider = touchState.stickDxProvider,
                                        stickDyProvider = touchState.stickDyProvider,
                                        style = style,
                                        touchMaskProvider = touchState.touchMaskProvider,
                                        stickStyle = if (meta.isArcadeSystem) "arcade_octo" else profile.stickStyle,
                                    )
                                }
                            }
                        } else if (leftMode == 1 || meta.isArcadeSystem) {
                            ModernAnalogStick(
                                center = rects.dpadCenter,
                                isArcadeLever = meta.isArcadeSystem,
                                radius = rects.dpadRadius,
                                stickDxProvider = touchState.stickDxProvider,
                                stickDyProvider = touchState.stickDyProvider,
                                style = style,
                                touchMaskProvider = touchState.touchMaskProvider,
                                stickStyle = if (meta.isArcadeSystem) "arcade_octo" else profile.stickStyle,
                            )
                        } else {
                            Modern3DDpad(
                                center = rects.dpadCenter,
                                radius = rects.dpadRadius,
                                style = style,
                                touchMaskProvider = touchState.touchMaskProvider,
                                isDendyRounded = (system == ConsoleSystem.DENDY),
                                dpadStyle = profile.effectiveDpadStyle(system),
                            )
                        }
                    }

                    if (profile.showRightStick) {
                        val rBadge = when (meta.rightStickMapping) {
                            RightStickMapping.DPAD -> "D"
                            RightStickMapping.AB_LR -> "R"
                            RightStickMapping.TURBO_AB -> "T"
                            RightStickMapping.HOTKEYS -> "H"
                        }
                        ModernAnalogStick(
                            center = rects.rightStickCenter,
                            radius = rects.rightStickRadius,
                            stickDxProvider = touchState.rightStickDxProvider,
                            stickDyProvider = touchState.rightStickDyProvider,
                            style = style,
                            touchMaskProvider = touchState.touchMaskProvider,
                            stickStyle = profile.stickStyle,
                            centerBadge = rBadge,
                        )
                    }

                    if (profile.showABButtons) {
                        ConcaveCircleButton(
                            label = "B",
                            center = rects.btnBCenter,
                            radius = rects.btnBRadius,
                            topColor = style.btnBTop,
                            bottomColor = style.btnBBottom,
                            borderGlow = style.glow,
                            textColor = style.labelColor,
                            keyBit = NativeCore.KEY_B,
                            touchMaskProvider = touchState.touchMaskProvider,
                            overrideIcon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides["B"]),
                        )
                        ConcaveCircleButton(
                            label = "A",
                            center = rects.btnACenter,
                            radius = rects.btnARadius,
                            topColor = style.btnATop,
                            bottomColor = style.btnABottom,
                            borderGlow = style.glow,
                            textColor = style.labelColor,
                            keyBit = NativeCore.KEY_A,
                            touchMaskProvider = touchState.touchMaskProvider,
                            overrideIcon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides["A"]),
                        )
                    }

                    if (profile.showTurboButtons) {
                        ConcaveCircleButton(
                            label = "TB",
                            center = rects.turboBCenter,
                            radius = rects.turboBRadius,
                            topColor = style.btnBTop.copy(alpha = 0.88f),
                            bottomColor = style.btnBBottom.copy(alpha = 0.88f),
                            borderGlow = style.glow,
                            textColor = style.labelColor,
                            keyBit = NativeCore.KEY_B,
                            touchMaskProvider = touchState.turboMaskProvider,
                        )
                        ConcaveCircleButton(
                            label = "TA",
                            center = rects.turboACenter,
                            radius = rects.turboARadius,
                            topColor = style.btnATop.copy(alpha = 0.88f),
                            bottomColor = style.btnABottom.copy(alpha = 0.88f),
                            borderGlow = style.glow,
                            textColor = style.labelColor,
                            keyBit = NativeCore.KEY_A,
                            touchMaskProvider = touchState.turboMaskProvider,
                        )
                    }

                    if (!isLandscape && meta.showSelectButton && meta.showStartButton) {
                        val boxL = minOf(rects.selectCenter.x - rects.selectW * 0.62f, rects.startCenter.x - rects.startW * 0.62f)
                        val boxR = maxOf(rects.selectCenter.x + rects.selectW * 0.62f, rects.startCenter.x + rects.startW * 0.62f)
                        val boxT = minOf(rects.selectCenter.y - rects.selectH, rects.startCenter.y - rects.startH) * 0.996f
                        val boxB = maxOf(rects.selectCenter.y + rects.selectH, rects.startCenter.y + rects.startH)
                        val padV = with(density) { 4.dp.toPx() }
                        val barW = (boxR - boxL).coerceAtLeast(1f)
                        val barH = ((boxB - boxT) * 0.68f + padV * 2f).coerceAtLeast(1f)
                        Box(
                            modifier = Modifier
                                .offset { IntOffset(boxL.roundToInt(), (rects.selectCenter.y - barH * 0.5f).roundToInt()) }
                                .size(with(density) { barW.toDp() }, with(density) { barH.toDp() })
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0x660B0F1A))
                                .border(1.dp, style.dpadBorder.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
                        )
                    }

                    if (meta.showSelectButton) {
                        val isVs = system == ConsoleSystem.VS_SYSTEM
                        PillButton(
                            label = meta.selectLabel,
                            center = rects.selectCenter,
                            widthPx = rects.selectW,
                            heightPx = rects.selectH,
                            bgColor = if (isVs) Color(0xFF2563EB) else style.pillBg,
                            borderColor = if (isVs) Color(0xFF93C5FD) else style.dpadBorder,
                            glowColor = if (isVs) Color(0xFF60A5FA) else style.glow,
                            textColor = if (isVs) Color.White else style.labelColor,
                            keyBit = meta.selectKeyBit,
                            touchMaskProvider = touchState.touchMaskProvider,
                        )
                    }
                    if (meta.showStartButton) {
                        val isVs = system == ConsoleSystem.VS_SYSTEM
                        PillButton(
                            label = meta.startLabel,
                            center = rects.startCenter,
                            widthPx = rects.startW,
                            heightPx = rects.startH,
                            bgColor = if (isVs) Color(0xFF16A34A) else style.pillBg,
                            borderColor = if (isVs) Color(0xFF86EFAC) else style.dpadBorder,
                            glowColor = if (isVs) Color(0xFF4ADE80) else style.glow,
                            textColor = if (isVs) Color.White else style.labelColor,
                            keyBit = meta.startKeyBit,
                            touchMaskProvider = touchState.touchMaskProvider,
                        )
                    }

                    if (meta.showPlatActions && meta.leftActionBit != 0) {
                        if (system == ConsoleSystem.FAMICOM) {
                            ConcaveCircleButton(
                                label = "MIC",
                                center = rects.shoulderLCenter,
                                radius = rects.shoulderLW * 0.48f,
                                topColor = style.shoulderTop,
                                bottomColor = style.shoulderBottom,
                                borderGlow = style.glow,
                                textColor = style.labelColor,
                                keyBit = NativeCore.KEY_MIC,
                                touchMaskProvider = touchState.touchMaskProvider,
                                overrideIcon = Icons.Filled.Mic,
                            )
                        } else if (system != ConsoleSystem.FDS || meta.isFloatingHotkeys) {
                            ShoulderButton(
                                label = meta.leftActionLabel,
                                isLeft = !profile.swapDpadAndStick,
                                center = rects.shoulderLCenter,
                                widthPx = rects.shoulderLW,
                                heightPx = rects.shoulderLH,
                                topColor = style.shoulderTop,
                                bottomColor = style.shoulderBottom,
                                borderGlow = style.glow,
                                textColor = style.labelColor,
                                keyBit = meta.leftActionBit,
                                touchMaskProvider = touchState.touchMaskProvider,
                            )
                        }
                    }
                    if (meta.showPlatActions && meta.rightActionBit != 0 && meta.isFloatingHotkeys) {
                        ShoulderButton(
                            label = meta.rightActionLabel,
                            isLeft = profile.swapDpadAndStick,
                            center = rects.shoulderRCenter,
                            widthPx = rects.shoulderRW,
                            heightPx = rects.shoulderRH,
                            topColor = style.shoulderTop,
                            bottomColor = style.shoulderBottom,
                            borderGlow = style.glow,
                            textColor = style.labelColor,
                            keyBit = meta.rightActionBit,
                            touchMaskProvider = touchState.touchMaskProvider,
                        )
                    }
                }
            }
        }

        ZapperReticleOverlay(
            zapperActive = zapperActive,
            zapperPadOverride = zapperPadOverride,
            reticleNormalized = zapperReticleNormalized,
            flashPulse = zapperFlashPulse,
            gameRect = effectiveLayout.gameRect,
            glow = style.glow,
        )

        GamepadHotkeysAndDockLayer(
            system = system,
            profile = profile,
            meta = meta,
            style = style,
            alpha = alpha,
            fastForwardActive = fastForwardActive,
            rewindActive = rewindActive,
            effectiveLayout = effectiveLayout,
            rects = rects,
            touchState = touchState,
            radialState = radialState,
            rewindRadialState = rewindRadialState,
            vibrator = vibrator,
            safeLeftPx = safeLeftPx,
            safeTopPx = safeTopPx,
            zapperActive = zapperActive,
            zapperPadOverride = zapperPadOverride,
            fdsStatus = fdsStatus,
            pc10HintVisible = pc10HintVisible,
            onTogglePc10Hint = onTogglePc10Hint,
            actions = DockActionCallbacks(
                onOpenMenu = onOpenMenu,
                onRewindTap = onRewindTap,
                onToggleFastForward = onToggleFastForward,
                onQuickSave = onQuickSave,
                onQuickLoad = onQuickLoad,
                onTakeScreenshot = onTakeScreenshot,
                onFdsNextDisk = onFdsNextDisk,
                onFdsFlipSide = onFdsFlipSide,
                onFdsEjectInsert = onFdsEjectInsert,
                onToggleZapperPadMode = onToggleZapperPadMode,
                onZapperReload = onZapperReload,
                onCoinSlotTap = onCoinSlotTap,
                onServiceTap = onServiceTap,
                onPc10KeyPulse = onPc10KeyPulse,
                onPlayer1StartPulse = onPlayer1StartPulse,
                onPlayer2StartPulse = onPlayer2StartPulse,
                onSelectFastForwardSpeed = onSelectFastForwardSpeed,
                onSelectRewindSpeed = onSelectRewindSpeed,
                onSetFastForward = onSetFastForward,
                onSetRewind = onSetRewind,
            ),
        )

        if (system == ConsoleSystem.PLAYCHOICE10 && pc10HintVisible) {
            val portraitControlsTopPx = computePortraitControlsTopPx(profile, meta, rects, system)
            val landscapeRightControlsTopPx = computeRightWingControlsTopPx(profile, meta, rects)
            Pc10HintScreenPanel(
                hintInfo = pc10HintInfo ?: Pc10HintInfo(),
                hintBitmap = pc10HintBitmap,
                effectiveLayout = effectiveLayout,
                glow = style.glow,
                onPc10KeyPulse = onPc10KeyPulse,
                onClose = { onTogglePc10Hint?.invoke() },
                portraitControlsTopPx = portraitControlsTopPx,
                landscapeRightControlsTopPx = landscapeRightControlsTopPx,
            )
        }

        StormFastForwardRadialMenuOverlay(
            state = radialState,
            currentMultiplier = fastForwardMultiplier,
            glowColor = style.glow,
            vibrator = vibrator,
            hapticsEnabled = profile.hapticsEnabled,
            onSelectSpeed = onSelectFastForwardSpeed,
            onDismiss = { radialState.close() },
        )
        StormRewindRadialMenuOverlay(
            state = rewindRadialState,
            currentMultiplier = rewindSpeedMultiplier,
            vibrator = vibrator,
            hapticsEnabled = profile.hapticsEnabled,
            onSelectSpeed = onSelectRewindSpeed,
            onDismiss = { rewindRadialState.close() },
        )
    }
}

private fun alignNesRectsWithSkin3D(
    context: android.content.Context,
    rects: ResolvedControlRects,
    system: ConsoleSystem,
    skinId: NesSkinId,
    preset: OverlayLayoutPreset,
    isLandscape: Boolean,
    containerW: Float,
    containerH: Float,
    swapDpadAndStick: Boolean,
    safeLeftPx: Float,
    safeTopPx: Float,
    safeRightPx: Float,
    safeBottomPx: Float,
    dockRect: androidx.compose.ui.geometry.Rect,
): ResolvedControlRects {
    if (skinId == NesSkinId.NONE || preset == OverlayLayoutPreset.CUSTOM) return rects
    val styleKey = Skin3DRepository.resolveStyleForSkin(skinId) ?: return rects
    val platKey = (skinId.system ?: system).name.lowercase()
    val regions = Skin3DTouchAlignmentMapper.resolveComposeRegions(
        context = context,
        skinAssetPathOrId = "${platKey}__${styleKey}",
        isLandscape = isLandscape,
        containerWidth = containerW,
        containerHeight = containerH,
    )
    if (regions.isEmpty()) return rects

    val minYFloor = if (!isLandscape && !dockRect.isEmpty) maxOf(safeTopPx, dockRect.bottom + 4f) else safeTopPx
    fun alignedCenter(key: String, halfW: Float, halfH: Float, fallback: Offset): Offset {
        val reg = regions[key] ?: return fallback
        val cxRaw = if (swapDpadAndStick) (containerW - reg.center.x) else reg.center.x
        val minX = safeLeftPx + halfW + 2f
        val maxX = (containerW - safeRightPx - halfW - 2f).coerceAtLeast(minX)
        val minY = minYFloor + halfH + 2f
        val maxY = (containerH - safeBottomPx - halfH - 2f).coerceAtLeast(minY)
        return Offset(cxRaw.coerceIn(minX, maxX), reg.center.y.coerceIn(minY, maxY))
    }

    return rects.copy(
        dpadCenter = alignedCenter("dpad", rects.dpadRadius, rects.dpadRadius, rects.dpadCenter),
        btnACenter = alignedCenter("a", rects.btnARadius, rects.btnARadius, rects.btnACenter),
        btnBCenter = alignedCenter("b", rects.btnBRadius, rects.btnBRadius, rects.btnBCenter),
        selectCenter = alignedCenter("select", rects.selectW * 0.5f, rects.selectH * 0.5f, rects.selectCenter),
        startCenter = alignedCenter("start", rects.startW * 0.5f, rects.startH * 0.5f, rects.startCenter),
        shoulderLCenter = alignedCenter("l", rects.shoulderLW * 0.5f, rects.shoulderLH * 0.5f, rects.shoulderLCenter),
        shoulderRCenter = alignedCenter("r", rects.shoulderRW * 0.5f, rects.shoulderRH * 0.5f, rects.shoulderRCenter),
    )
}
