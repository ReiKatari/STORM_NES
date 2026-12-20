package com.stormnes.emulator.ui.emulator.overlay

import androidx.compose.ui.geometry.Offset
import com.stormnes.emulator.model.ConsoleSystem
import com.stormnes.emulator.model.CustomControlPos
import com.stormnes.emulator.model.OrientationControlsLayout
import com.stormnes.emulator.model.OverlayLayoutPreset
import com.stormnes.emulator.model.RightStickMapping
import com.stormnes.emulator.model.SystemOverlayProfile
import com.stormnes.emulator.ui.emulator.skin.NesSkinId
import ru.stormgames.nes.NativeCore
import kotlin.math.roundToInt

internal enum class QuickActionId {
    REWIND,
    FAST_FORWARD,
    QUICK_SAVE,
    QUICK_LOAD,
    SCREENSHOT,
    MENU,
}

internal data class PlatformLayoutMeta(
    val isFloatingHotkeys: Boolean,
    val isArcadeSystem: Boolean,
    val isFamicom2P: Boolean,
    val showPlatActions: Boolean,
    val showSelectButton: Boolean,
    val showStartButton: Boolean,
    val selectKeyBit: Int,
    val startKeyBit: Int,
    val selectLabel: String,
    val startLabel: String,
    val leftActionBit: Int,
    val leftActionLabel: String,
    val rightActionBit: Int,
    val rightActionLabel: String,
    val rightStickMapping: RightStickMapping,
)

internal fun resolvePlatformLayoutMeta(
    system: ConsoleSystem,
    profile: SystemOverlayProfile,
): PlatformLayoutMeta {
    val isArcadeSystem = system == ConsoleSystem.VS_SYSTEM || system == ConsoleSystem.PLAYCHOICE10
    val isFamicom2P = system == ConsoleSystem.FAMICOM && profile.famicomTwoPlayerView
    val leftActionBit = when (system) {
        ConsoleSystem.FDS -> NativeCore.KEY_DISK_FLIP
        ConsoleSystem.FAMICOM -> NativeCore.KEY_MIC
        ConsoleSystem.VS_SYSTEM, ConsoleSystem.PLAYCHOICE10 -> NativeCore.KEY_COIN
        else -> 0
    }
    val leftActionLabel = when (system) {
        ConsoleSystem.FDS -> "SIDE"
        ConsoleSystem.FAMICOM -> "MIC"
        ConsoleSystem.VS_SYSTEM, ConsoleSystem.PLAYCHOICE10 -> "COIN"
        else -> ""
    }
    val selectKeyBit = if (system == ConsoleSystem.PLAYCHOICE10) {
        NativeCore.KEY_PC10_CH_SEL
    } else {
        NativeCore.KEY_SELECT
    }
    val selectLabel = if (system == ConsoleSystem.VS_SYSTEM) "1P" else "SELECT"
    val startLabel = if (system == ConsoleSystem.VS_SYSTEM) "2P" else "START"
    return PlatformLayoutMeta(
        isFloatingHotkeys = profile.effectiveHotkeyPlacement() == "floating",
        isArcadeSystem = isArcadeSystem,
        isFamicom2P = isFamicom2P,
        showPlatActions = profile.showPlatformActions || profile.showShoulders,
        showSelectButton = profile.showStartSelect && !isFamicom2P,
        showStartButton = profile.showStartSelect && !isFamicom2P,
        selectKeyBit = selectKeyBit,
        startKeyBit = NativeCore.KEY_START,
        selectLabel = selectLabel,
        startLabel = startLabel,
        leftActionBit = leftActionBit,
        leftActionLabel = leftActionLabel,
        rightActionBit = if (system == ConsoleSystem.FDS) NativeCore.KEY_DISK_EJECT else 0,
        rightActionLabel = if (system == ConsoleSystem.FDS) "DISK" else "",
        rightStickMapping = RightStickMapping.fromKey(profile.rightStickMapping),
    )
}

data class ResolvedControlRects(
    val dpadCenter: Offset,
    val dpadRadius: Float,
    val rightStickCenter: Offset,
    val rightStickRadius: Float,
    val btnACenter: Offset,
    val btnARadius: Float,
    val btnBCenter: Offset,
    val btnBRadius: Float,
    val turboACenter: Offset,
    val turboARadius: Float,
    val turboBCenter: Offset,
    val turboBRadius: Float,
    val selectCenter: Offset,
    val selectW: Float,
    val selectH: Float,
    val startCenter: Offset,
    val startW: Float,
    val startH: Float,
    val shoulderLCenter: Offset,
    val shoulderLW: Float,
    val shoulderLH: Float,
    val shoulderRCenter: Offset,
    val shoulderRW: Float,
    val shoulderRH: Float,
    val menuCenter: Offset,
    val menuRadius: Float,
    val rewindCenter: Offset,
    val rewindRadius: Float,
    val fastForwardCenter: Offset,
    val fastForwardRadius: Float,
    val quickSaveCenter: Offset,
    val quickSaveRadius: Float,
    val quickLoadCenter: Offset,
    val quickLoadRadius: Float,
    val screenshotCenter: Offset,
    val screenshotRadius: Float,
)

private data class LayoutMeasureEnv(
    val w: Float,
    val h: Float,
    val d: Float,
    val safeLeftPx: Float,
    val safeTopPx: Float,
    val safeRightPx: Float,
    val safeBottomPx: Float,
    val safeW: Float,
    val safeH: Float,
    val layout: PlayfieldLayout,
    val system: ConsoleSystem,
    val profile: SystemOverlayProfile,
    val preset: OverlayLayoutPreset,
    val isFloatingHotkeys: Boolean,
    val activeControls: OrientationControlsLayout,
    val baseScale: Float,
    val dpadR: Float,
    val rStickR: Float,
    val baseAbR: Float,
    val btnAR: Float,
    val btnBR: Float,
    val selectW: Float,
    val selectH: Float,
    val startW: Float,
    val startH: Float,
    val isFamicomMic: Boolean,
    val shLW: Float,
    val shLH: Float,
    val shRW: Float,
    val shRH: Float,
    val baseQBtnR: Float,
) {
    fun dpPx(v: Float): Float = v * d
    fun ctrlScale(s: Float): Float = s.coerceIn(0.60f, 1.60f)

    fun clampPos(pos: CustomControlPos, halfW: Float, halfH: Float = halfW): Offset {
        val minX = safeLeftPx + halfW + 6f
        val maxX = (w - safeRightPx - halfW - 6f).coerceAtLeast(minX)
        val minY = safeTopPx + halfH + 6f
        val maxY = (h - safeBottomPx - halfH - 6f).coerceAtLeast(minY)
        return Offset(
            (safeLeftPx + safeW * pos.xFraction).coerceIn(minX, maxX),
            (safeTopPx + safeH * pos.yFraction).coerceIn(minY, maxY),
        )
    }
}

fun computeOverlayControlRects(
    width: Float,
    height: Float,
    system: ConsoleSystem,
    profile: SystemOverlayProfile,
    safeLeftPx: Float = 0f,
    safeTopPx: Float = 0f,
    safeRightPx: Float = 0f,
    safeBottomPx: Float = 0f,
    densityPx: Float = 3.0f,
    playfieldLayout: PlayfieldLayout? = null,
): ResolvedControlRects {
    val w = width.coerceAtLeast(1f)
    val h = height.coerceAtLeast(1f)
    val d = densityPx.coerceIn(1.5f, 4.5f)
    fun dpPx(v: Float): Float = v * d
    fun ctrlScale(s: Float): Float = s.coerceIn(0.60f, 1.60f)

    val layout = playfieldLayout ?: PlayfieldLayoutSolver.solve(
        containerW = w.roundToInt(), containerH = h.roundToInt(),
        nativeW = 256, nativeH = 240, skinId = NesSkinId.NONE, aspectMode = 0, customScreen = null,
        safeLeftPx = safeLeftPx, safeTopPx = safeTopPx, safeRightPx = safeRightPx, safeBottomPx = safeBottomPx, densityPx = d,
    )

    val isLandscape = layout.isLandscape
    val preset = OverlayLayoutPreset.fromKey(profile.layoutPreset)
    val baseScale = (profile.scalePercent.coerceIn(70, 140) / 100f)
    val activeControls = if (isLandscape) profile.landscapeControls else profile.portraitControls
    val safeW = (w - safeLeftPx - safeRightPx).coerceAtLeast(1f)
    val safeH = (h - safeTopPx - safeBottomPx).coerceAtLeast(1f)
    val minDim = minOf(w, h)

    val dpadR = (minDim * (if (isLandscape) 0.185f else 0.172f) * baseScale * ctrlScale(activeControls.dpadPos.scale))
        .coerceIn(dpPx(46f), dpPx(96f))
    val rStickR = (minDim * 0.132f * baseScale * ctrlScale(activeControls.rightStickPos.scale))
        .coerceIn(dpPx(38f), dpPx(74f))
    val baseAbR = (minDim * (if (isLandscape) 0.088f else 0.082f) * baseScale).coerceIn(dpPx(24f), dpPx(39f))
    val abClusterScale = ctrlScale(activeControls.abPos.scale)
    val btnAR = (baseAbR * if (profile.separateABButtons) ctrlScale(activeControls.btnAPos.scale) else abClusterScale)
        .coerceIn(dpPx(18f), dpPx(48f))
    val btnBR = (baseAbR * if (profile.separateABButtons) ctrlScale(activeControls.btnBPos.scale) else abClusterScale)
        .coerceIn(dpPx(18f), dpPx(48f))

    val basePillW = (minDim * 0.162f * baseScale).coerceIn(dpPx(48f), dpPx(76f))
    val selectW = (basePillW * ctrlScale(activeControls.selectPos.scale)).coerceIn(dpPx(40f), dpPx(92f))
    val startW = (basePillW * ctrlScale(activeControls.startPos.scale)).coerceIn(dpPx(40f), dpPx(92f))
    val isFamicomMic = system == ConsoleSystem.FAMICOM
    val baseShW = if (isFamicomMic) {
        (minDim * 0.110f * baseScale).coerceIn(dpPx(36f), dpPx(46f))
    } else {
        (minDim * 0.200f * baseScale).coerceIn(dpPx(58f), dpPx(78f))
    }
    val shLW = (baseShW * ctrlScale(activeControls.lPos.scale)).coerceIn(dpPx(34f), dpPx(104f))
    val shRW = (baseShW * ctrlScale(activeControls.rPos.scale)).coerceIn(dpPx(40f), dpPx(104f))

    val env = LayoutMeasureEnv(
        w = w, h = h, d = d,
        safeLeftPx = safeLeftPx, safeTopPx = safeTopPx, safeRightPx = safeRightPx, safeBottomPx = safeBottomPx,
        safeW = safeW, safeH = safeH,
        layout = layout, system = system, profile = profile, preset = preset,
        isFloatingHotkeys = profile.effectiveHotkeyPlacement() == "floating",
        activeControls = activeControls,
        baseScale = baseScale,
        dpadR = dpadR, rStickR = rStickR, baseAbR = baseAbR, btnAR = btnAR, btnBR = btnBR,
        selectW = selectW, selectH = selectW * 0.39f, startW = startW, startH = startW * 0.39f,
        isFamicomMic = isFamicomMic, shLW = shLW, shLH = if (isFamicomMic) shLW else shLW * 0.40f,
        shRW = shRW, shRH = shRW * 0.40f,
        baseQBtnR = (minDim * 0.045f * baseScale).coerceIn(dpPx(15f), dpPx(21f)),
    )

    return when {
        preset == OverlayLayoutPreset.CUSTOM -> {
            val raw = computeCustomControlRects(env)
            val swapped = if (profile.swapDpadAndStick) raw.mirroredHorizontally(safeLeftPx + (w - safeRightPx)) else raw
            swapped.clampedToSafeBounds(env)
        }
        !isLandscape -> {
            val raw = computePortraitControlRects(env)
            val deck = layout.controlsDeckRect
            val swapped = if (profile.swapDpadAndStick) raw.mirroredHorizontally(deck.left + deck.right) else raw
            swapped.clampedToSafeBounds(env)
        }
        else -> computeLandscapeControlRects(env)
    }
}

private fun ResolvedControlRects.clampedToSafeBounds(env: LayoutMeasureEnv): ResolvedControlRects = with(env) {
    fun clampX(x: Float, halfW: Float): Float {
        val minX = safeLeftPx + halfW + dpPx(2f)
        val maxX = (w - safeRightPx - halfW - dpPx(2f)).coerceAtLeast(minX)
        return x.coerceIn(minX, maxX)
    }
    copy(
        dpadCenter = Offset(clampX(dpadCenter.x, dpadRadius), dpadCenter.y),
        rightStickCenter = Offset(clampX(rightStickCenter.x, rightStickRadius), rightStickCenter.y),
        btnACenter = Offset(clampX(btnACenter.x, btnARadius), btnACenter.y),
        btnBCenter = Offset(clampX(btnBCenter.x, btnBRadius), btnBCenter.y),
        turboACenter = Offset(clampX(turboACenter.x, turboARadius), turboACenter.y),
        turboBCenter = Offset(clampX(turboBCenter.x, turboBRadius), turboBCenter.y),
        selectCenter = Offset(clampX(selectCenter.x, selectW * 0.5f), selectCenter.y),
        startCenter = Offset(clampX(startCenter.x, startW * 0.5f), startCenter.y),
        shoulderLCenter = Offset(clampX(shoulderLCenter.x, shoulderLW * 0.5f), shoulderLCenter.y),
        shoulderRCenter = Offset(clampX(shoulderRCenter.x, shoulderRW * 0.5f), shoulderRCenter.y),
        menuCenter = Offset(clampX(menuCenter.x, menuRadius), menuCenter.y),
        rewindCenter = Offset(clampX(rewindCenter.x, rewindRadius), rewindCenter.y),
        fastForwardCenter = Offset(clampX(fastForwardCenter.x, fastForwardRadius), fastForwardCenter.y),
        quickSaveCenter = Offset(clampX(quickSaveCenter.x, quickSaveRadius), quickSaveCenter.y),
        quickLoadCenter = Offset(clampX(quickLoadCenter.x, quickLoadRadius), quickLoadCenter.y),
        screenshotCenter = Offset(clampX(screenshotCenter.x, screenshotRadius), screenshotCenter.y),
    )
}

private fun ResolvedControlRects.mirroredHorizontally(axisSum: Float): ResolvedControlRects {
    fun m(pt: Offset): Offset = Offset(axisSum - pt.x, pt.y)
    return copy(
        dpadCenter = m(dpadCenter),
        rightStickCenter = m(rightStickCenter),
        btnACenter = m(btnACenter),
        btnBCenter = m(btnBCenter),
        turboACenter = m(turboACenter),
        turboBCenter = m(turboBCenter),
        selectCenter = m(selectCenter),
        startCenter = m(startCenter),
        shoulderLCenter = m(shoulderLCenter),
        shoulderRCenter = m(shoulderRCenter),
        menuCenter = m(menuCenter),
        rewindCenter = m(rewindCenter),
        fastForwardCenter = m(fastForwardCenter),
        quickSaveCenter = m(quickSaveCenter),
        quickLoadCenter = m(quickLoadCenter),
        screenshotCenter = m(screenshotCenter),
    )
}

private fun computeCustomControlRects(env: LayoutMeasureEnv): ResolvedControlRects = with(env) {
    val dpadC = clampPos(activeControls.dpadPos, dpadR)
    val btnA: Offset
    val btnB: Offset
    if (profile.separateABButtons) {
        btnA = clampPos(activeControls.btnAPos, btnAR)
        btnB = clampPos(activeControls.btnBPos, btnBR)
    } else {
        val abBase = Offset(safeLeftPx + safeW * activeControls.abPos.xFraction, safeTopPx + safeH * activeControls.abPos.yFraction)
        val spacingFactor = (profile.abSpacingPercent.coerceIn(100, 180) / 100f)
        val dx = btnAR * 1.08f * spacingFactor * 0.96f
        val minCX = safeLeftPx + btnBR + dx + 8f
        val maxCX = (w - safeRightPx - btnAR - 8f - dx).coerceAtLeast(minCX)
        val cx = abBase.x.coerceIn(minCX, maxCX)
        val cy = abBase.y.coerceIn(safeTopPx + btnAR + 6f, (h - safeBottomPx - btnAR - 6f).coerceAtLeast(safeTopPx + btnAR + 6f))
        btnB = Offset(cx - dx, cy)
        btnA = Offset(cx + dx, cy)
    }
    val baseTurboR = (baseAbR * 0.76f).coerceIn(dpPx(14f), dpPx(26f))
    val turboAR = (baseTurboR * ctrlScale(activeControls.turboAPos.scale)).coerceIn(dpPx(12f), dpPx(32f))
    val turboBR = (baseTurboR * ctrlScale(activeControls.turboBPos.scale)).coerceIn(dpPx(12f), dpPx(32f))
    fun clampQuick(pos: CustomControlPos): Pair<Offset, Float> {
        val r = (baseQBtnR * ctrlScale(pos.scale)).coerceIn(dpPx(14f), dpPx(30f))
        return clampPos(pos, r) to r
    }
    val (menuC, menuR) = clampQuick(activeControls.menuBtnPos)
    val (rewC, rewR) = clampQuick(activeControls.rewindBtnPos)
    val (ffC, ffR) = clampQuick(activeControls.fastForwardBtnPos)
    val (qsC, qsR) = clampQuick(activeControls.quickSaveBtnPos)
    val (qlC, qlR) = clampQuick(activeControls.quickLoadBtnPos)
    val (shC, shR) = clampQuick(activeControls.screenshotBtnPos)

    ResolvedControlRects(
        dpadCenter = dpadC, dpadRadius = dpadR,
        rightStickCenter = clampPos(activeControls.rightStickPos, rStickR), rightStickRadius = rStickR,
        btnACenter = btnA, btnARadius = btnAR, btnBCenter = btnB, btnBRadius = btnBR,
        turboACenter = clampPos(activeControls.turboAPos, turboAR), turboARadius = turboAR,
        turboBCenter = clampPos(activeControls.turboBPos, turboBR), turboBRadius = turboBR,
        selectCenter = clampPos(activeControls.selectPos, selectW * 0.5f, selectH * 0.5f), selectW = selectW, selectH = selectH,
        startCenter = clampPos(activeControls.startPos, startW * 0.5f, startH * 0.5f), startW = startW, startH = startH,
        shoulderLCenter = clampPos(activeControls.lPos, shLW * 0.5f, shLH * 0.5f), shoulderLW = shLW, shoulderLH = shLH,
        shoulderRCenter = clampPos(activeControls.rPos, shRW * 0.5f, shRH * 0.5f), shoulderRW = shRW, shoulderRH = shRH,
        menuCenter = menuC, menuRadius = menuR, rewindCenter = rewC, rewindRadius = rewR,
        fastForwardCenter = ffC, fastForwardRadius = ffR, quickSaveCenter = qsC, quickSaveRadius = qsR,
        quickLoadCenter = qlC, quickLoadRadius = qlR, screenshotCenter = shC, screenshotRadius = shR,
    )
}

private fun computePortraitControlRects(env: LayoutMeasureEnv): ResolvedControlRects = with(env) {
    val dock = layout.dockBarRect
    val deck = layout.controlsDeckRect
    val deckTop = deck.top
    val deckBot = deck.bottom
    val deckH = deck.height.coerceAtLeast(dpPx(120f))

    val qR = minOf(baseQBtnR, dock.height * 0.38f).coerceAtLeast(dpPx(12f))
    fun dockSlot(idx: Int, total: Int): Offset {
        val padX = qR + dpPx(8f)
        val span = (dock.width - padX * 2f).coerceAtLeast(1f)
        val frac = if (total <= 1) 0.5f else idx.toFloat() / (total - 1).toFloat()
        return Offset(dock.left + padX + span * frac, dock.center.y)
    }

    val quickOffsets = if (isFloatingHotkeys) {
        val y = (deckTop + qR + dpPx(6f)).coerceAtMost(deckBot - qR)
        listOf(
            activeControls.menuBtnPos, activeControls.rewindBtnPos, activeControls.fastForwardBtnPos,
            activeControls.quickSaveBtnPos, activeControls.quickLoadBtnPos, activeControls.screenshotBtnPos,
        ).map { Offset(safeLeftPx + safeW * it.xFraction, y) }
    } else {
        List(6) { idx -> dockSlot(idx, 6) }
    }

    val padY = dpPx(8f)
    val shLCenter = Offset(
        (safeLeftPx + safeW * 0.16f).coerceIn(safeLeftPx + shLW * 0.5f + dpPx(6f), w - safeRightPx - shLW * 0.5f - dpPx(6f)),
        (deckTop + shLH * 0.5f + padY).coerceAtMost(deckBot - shLH * 0.5f - padY),
    )
    val shRCenter = Offset(
        (safeLeftPx + safeW * 0.84f).coerceIn(safeLeftPx + shRW * 0.5f + dpPx(6f), w - safeRightPx - shRW * 0.5f - dpPx(6f)),
        (deckTop + shRH * 0.5f + padY).coerceAtMost(deckBot - shRH * 0.5f - padY),
    )

    val presetSideSpread = when (preset) {
        OverlayLayoutPreset.WIDE_GRIP -> 0.175f
        OverlayLayoutPreset.COMPACT_MINIMAL -> 0.215f
        else -> 0.200f
    }
    val midY = (deckTop + deckH * 0.48f).coerceIn(
        deckTop + dpadR + dpPx(10f),
        (deckBot - maxOf(dpadR, btnAR) - selectH - dpPx(18f)).coerceAtLeast(deckTop + dpadR + dpPx(10f)),
    )
    val dpadCenterX = (safeLeftPx + safeW * presetSideSpread).coerceIn(safeLeftPx + dpadR + dpPx(8f), safeLeftPx + safeW * 0.44f)
    val dpadC = Offset(dpadCenterX, midY)

    val abTargetX = safeLeftPx + safeW * (1f - presetSideSpread)
    val spacingFactor = (profile.abSpacingPercent.coerceIn(100, 180) / 100f)
    val dx = btnAR * 1.08f * spacingFactor * 0.96f
    val minAbX = safeLeftPx + safeW * 0.56f + btnBR + dx
    val maxAbX = (w - safeRightPx - btnAR - dpPx(8f) - dx).coerceAtLeast(minAbX)
    val clampedAbX = abTargetX.coerceIn(minAbX, maxAbX)
    val btnB = Offset(clampedAbX - dx, midY)
    val btnA = Offset(clampedAbX + dx, midY)

    val baseTurboR = (baseAbR * 0.76f).coerceIn(dpPx(14f), dpPx(25f))
    val turboAR = (baseTurboR * ctrlScale(activeControls.turboAPos.scale)).coerceIn(dpPx(12f), dpPx(32f))
    val turboBR = (baseTurboR * ctrlScale(activeControls.turboBPos.scale)).coerceIn(dpPx(12f), dpPx(32f))
    val turboGap = if (system == ConsoleSystem.DENDY) dpPx(10f) else dpPx(14f)
    val shBlockY = shRCenter.y + shRH * 0.5f
    val minTurboY = maxOf(deckTop + turboAR + dpPx(6f), shBlockY + turboAR + dpPx(8f))
    val turboY = (midY - maxOf(btnAR, btnBR) - maxOf(turboAR, turboBR) - turboGap)
        .coerceAtLeast(minTurboY)
        .coerceAtMost((midY - maxOf(btnAR, btnBR) - maxOf(turboAR, turboBR) - dpPx(4f)).coerceAtLeast(minTurboY))

    val pillY = (deckBot - maxOf(selectH, startH) * 0.5f - dpPx(16f))
        .coerceAtLeast(maxOf(dpadC.y + dpadR, btnA.y + btnAR) + maxOf(selectH, startH) * 0.5f + dpPx(10f))
        .coerceAtMost(deckBot - maxOf(selectH, startH) * 0.5f - dpPx(4f))
    val pillGap = dpPx(14f)
    val selectC = Offset(
        (safeLeftPx + safeW * 0.5f - selectW * 0.5f - pillGap * 0.5f).coerceAtLeast(safeLeftPx + selectW * 0.5f + dpPx(6f)),
        pillY,
    )
    val startC = Offset(
        (safeLeftPx + safeW * 0.5f + startW * 0.5f + pillGap * 0.5f).coerceAtMost(w - safeRightPx - startW * 0.5f - dpPx(6f)),
        pillY,
    )
    val rightStickC = Offset(
        safeLeftPx + safeW * 0.5f,
        ((midY + pillY) * 0.5f).coerceIn(deckTop + rStickR + dpPx(6f), deckBot - rStickR - dpPx(6f)),
    )

    return ResolvedControlRects(
        dpadCenter = dpadC, dpadRadius = dpadR, rightStickCenter = rightStickC, rightStickRadius = rStickR,
        btnACenter = btnA, btnARadius = btnAR, btnBCenter = btnB, btnBRadius = btnBR,
        turboACenter = Offset(btnA.x, turboY), turboARadius = turboAR, turboBCenter = Offset(btnB.x, turboY), turboBRadius = turboBR,
        selectCenter = selectC, selectW = selectW, selectH = selectH, startCenter = startC, startW = startW, startH = startH,
        shoulderLCenter = shLCenter, shoulderLW = shLW, shoulderLH = shLH,
        shoulderRCenter = shRCenter, shoulderRW = shRW, shoulderRH = shRH,
        menuCenter = quickOffsets[0], menuRadius = qR, rewindCenter = quickOffsets[1], rewindRadius = qR,
        fastForwardCenter = quickOffsets[2], fastForwardRadius = qR, quickSaveCenter = quickOffsets[3], quickSaveRadius = qR,
        quickLoadCenter = quickOffsets[4], quickLoadRadius = qR, screenshotCenter = quickOffsets[5], screenshotRadius = qR,
    )
}

private fun computeLandscapeControlRects(env: LayoutMeasureEnv): ResolvedControlRects = with(env) {
    val lw = layout.leftWingRect
    val rw = layout.rightWingRect
    val hasWings = layout.hasSideWings && lw.width >= dpPx(48f) && rw.width >= dpPx(48f)
    val swapped = profile.swapDpadAndStick

    val edgeAnchorMargin = dpPx(8f)
    val bezelInvariantRail = minOf(safeW * 0.19f, dpPx(148f))
    val leftBoundL = if (hasWings) lw.left else safeLeftPx + edgeAnchorMargin
    val leftBoundR = if (hasWings) (lw.right - dpPx(2f)).coerceAtLeast(leftBoundL + dpPx(32f)) else leftBoundL + bezelInvariantRail
    val rightBoundR = if (hasWings) rw.right else w - safeRightPx - edgeAnchorMargin
    val rightBoundL = if (hasWings) (rw.left + dpPx(2f)).coerceAtMost(rightBoundR - dpPx(32f)) else rightBoundR - bezelInvariantRail
    val leftWingW = (leftBoundR - leftBoundL).coerceAtLeast(dpPx(32f))
    val rightWingW = (rightBoundR - rightBoundL).coerceAtLeast(dpPx(32f))
    val wingTop = safeTopPx + dpPx(6f)
    val wingBot = h - safeBottomPx - dpPx(6f)

    val dpadBoundL = if (swapped) rightBoundL else leftBoundL
    val dpadBoundR = if (swapped) rightBoundR else leftBoundR
    val dpadWingW = if (swapped) rightWingW else leftWingW
    val dpadCenterX = dpadBoundL + dpadWingW * 0.5f

    val abBoundL = if (swapped) leftBoundL else rightBoundL
    val abBoundR = if (swapped) leftBoundR else rightBoundR
    val abWingW = if (swapped) leftWingW else rightWingW
    val abCenterX = abBoundL + abWingW * 0.5f

    fun clampInWing(x: Float, bL: Float, bR: Float, halfW: Float): Float {
        val minX = bL + halfW
        val maxX = (bR - halfW).coerceAtLeast(minX)
        return x.coerceIn(minX, maxX)
    }

    val maxWingQR = ((minOf(leftWingW, rightWingW) - dpPx(12f)) / 6.6f).coerceAtLeast(dpPx(10f))
    val qR = minOf(baseQBtnR, maxWingQR)
    val quickRowY = (wingTop + qR + dpPx(2f)).coerceAtMost(wingBot - qR)
    fun wingSlotX(bL: Float, bR: Float, bW: Float, idx: Int, count: Int): Float {
        val pad = qR + dpPx(2f)
        val span = (bW - pad * 2f).coerceAtLeast(1f)
        val frac = if (count <= 1) 0.5f else idx.toFloat() / (count - 1).toFloat()
        return clampInWing(bL + pad + span * frac, bL, bR, qR)
    }

    // E250/E251: Reserve full height for the 2x2 landscape hotkey cluster (>= 46dp buttons + gap + platform toggle)
    // so platform controls like Famicom MIC and Vs. System / PlayChoice-10 COIN NEVER overlap or clip hotkeys!
    val wingH = (wingBot - wingTop).coerceAtLeast(dpPx(180f))
    val hasPlatformToggleRow = system == ConsoleSystem.FAMICOM || system == ConsoleSystem.FDS ||
        system == ConsoleSystem.VS_SYSTEM || system == ConsoleSystem.PLAYCHOICE10
    val hkScale = profile.hotkeyScale.coerceIn(0.85f, 1.35f)
    val estHotkeyBtnPx = dpPx((46f * hkScale).coerceIn(38f, 54f))
    val estHotkeyBlockPx = estHotkeyBtnPx * 2f + dpPx(6f) + (if (hasPlatformToggleRow) dpPx(30f) else 0f) + dpPx(10f)
    val landscapeHotkeyReservePx = maxOf(dpPx(100f), estHotkeyBlockPx).coerceAtMost(wingH * 0.35f)
    val topReserve = maxOf(qR * 2f + dpPx(10f), landscapeHotkeyReservePx)
    val contentTop = (wingTop + topReserve).coerceAtMost(wingBot - dpPx(80f))
    val availWingH = (wingBot - contentTop).coerceAtLeast(dpPx(80f))

    // Generous thumb-friendly landscape D-pad / 8-way arcade lever
    val rawDpadR = minOf(dpadWingW * 0.42f, h * 0.23f) * baseScale * ctrlScale(activeControls.dpadPos.scale)
    val effDpadR = rawDpadR.coerceIn(
        minOf(dpPx(24f), dpadWingW * 0.46f),
        minOf((dpadWingW * 0.46f).coerceAtLeast(dpPx(24f)), dpPx(104f)),
    )

    val effSelectW = minOf(selectW, (dpadWingW * 0.88f).coerceAtLeast(dpPx(28f)))
    val effSelectH = effSelectW * 0.39f
    val effStartW = minOf(startW, (abWingW * 0.88f).coerceAtLeast(dpPx(28f)))
    val effStartH = effStartW * 0.39f
    val effShLW = minOf(shLW, (dpadWingW * 0.86f).coerceAtLeast(dpPx(26f)))
    val effShLH = if (isFamicomMic) effShLW else effShLW * 0.40f
    val effShRW = minOf(shRW, (abWingW * 0.86f).coerceAtLeast(dpPx(26f)))
    val effShRH = effShRW * 0.40f

    // Generous thumb-friendly landscape B & A buttons (64-78dp diameter on standard landscape screens)
    val targetAbR = minOf(abWingW * 0.215f, h * 0.105f) * baseScale
    val abClusterScale = ctrlScale(activeControls.abPos.scale)
    var effBtnAR = (targetAbR * if (profile.separateABButtons) ctrlScale(activeControls.btnAPos.scale) else abClusterScale)
        .coerceIn(dpPx(20f), dpPx(44f))
    var effBtnBR = (targetAbR * if (profile.separateABButtons) ctrlScale(activeControls.btnBPos.scale) else abClusterScale)
        .coerceIn(dpPx(20f), dpPx(44f))
    var effBaseAbR = targetAbR
    val spacingFactor = (profile.abSpacingPercent.coerceIn(100, 180) / 100f)
    val landscapeDxMul = 1.06f + (spacingFactor - 1f) * 0.42f
    val maxBtnR = maxOf(effBtnAR, effBtnBR)
    val rawClusterHalfSpan = maxBtnR * (1f + landscapeDxMul)
    val maxClusterHalfSpan = (abWingW * 0.46f).coerceAtLeast(dpPx(22f))
    if (rawClusterHalfSpan > maxClusterHalfSpan) {
        val ratio = maxClusterHalfSpan / rawClusterHalfSpan
        effBtnAR *= ratio
        effBtnBR *= ratio
        effBaseAbR *= ratio
    }
    val dx = maxOf(effBtnAR, effBtnBR) * landscapeDxMul
    val arcDy = if (system == ConsoleSystem.DENDY) 0f else maxOf(effBtnAR, effBtnBR) * 0.20f

    val shLCenter = Offset(
        clampInWing(dpadCenterX, dpadBoundL, dpadBoundR, effShLW * 0.5f),
        (contentTop + effShLH * 0.5f + dpPx(2f)).coerceAtMost(wingBot - effShLH * 0.5f),
    )
    val shRCenter = Offset(
        clampInWing(abCenterX, abBoundL, abBoundR, effShRW * 0.5f),
        (contentTop + effShRH * 0.5f + dpPx(2f)).coerceAtMost(wingBot - effShRH * 0.5f),
    )
    val selectC = Offset(
        clampInWing(dpadCenterX, dpadBoundL, dpadBoundR, effSelectW * 0.5f),
        (wingBot - effSelectH * 0.5f - dpPx(4f)).coerceAtLeast(contentTop + effSelectH * 0.5f),
    )
    val startC = Offset(
        clampInWing(abCenterX, abBoundL, abBoundR, effStartW * 0.5f),
        (wingBot - effStartH * 0.5f - dpPx(4f)).coerceAtLeast(contentTop + effStartH * 0.5f),
    )

    val shLBottom = shLCenter.y + effShLH * 0.5f
    val dpadBottomLimit = selectC.y - effSelectH * 0.5f
    val maxDpadVertR = ((dpadBottomLimit - shLBottom - dpPx(14f)) * 0.5f).coerceAtLeast(dpPx(20f))
    val fitDpadR = minOf(effDpadR, maxDpadVertR)
    val dpadMinY = shLBottom + fitDpadR + dpPx(7f)
    val dpadMaxY = (dpadBottomLimit - fitDpadR - dpPx(7f)).coerceAtLeast(dpadMinY)
    val dpadC = Offset(
        clampInWing(dpadCenterX, dpadBoundL, dpadBoundR, fitDpadR),
        (contentTop + availWingH * 0.54f).coerceIn(dpadMinY, dpadMaxY),
    )

    val baseTurboR = (effBaseAbR * 0.76f).coerceIn(dpPx(14f), dpPx(30f))
    val turboAR = (baseTurboR * ctrlScale(activeControls.turboAPos.scale)).coerceIn(dpPx(12f), minOf(effBtnAR * 0.92f, dpPx(32f)))
    val turboBR = (baseTurboR * ctrlScale(activeControls.turboBPos.scale)).coerceIn(dpPx(12f), minOf(effBtnBR * 0.92f, dpPx(32f)))
    val turboGap = if (system == ConsoleSystem.DENDY) dpPx(7f) else dpPx(10f)
    val abBottomLimit = startC.y - effStartH * 0.5f
    val abMaxY = (abBottomLimit - maxOf(effBtnAR, effBtnBR) - arcDy - dpPx(10f))
        .coerceAtLeast(contentTop + maxOf(effBtnAR, effBtnBR) + arcDy)
    val abMinY = (shRCenter.y + effShRH * 0.5f + maxOf(turboAR, turboBR) * 2f + maxOf(effBtnAR, effBtnBR) + arcDy + turboGap + dpPx(8f))
        .coerceAtMost(abMaxY)
    val abY = (contentTop + availWingH * 0.60f).coerceIn(abMinY, abMaxY)
    val btnB = if (swapped) {
        Offset(clampInWing(abCenterX + dx, abBoundL, abBoundR, effBtnBR), abY + arcDy)
    } else {
        Offset(clampInWing(abCenterX - dx, abBoundL, abBoundR, effBtnBR), abY + arcDy)
    }
    val btnA = if (swapped) {
        Offset(clampInWing(abCenterX - dx, abBoundL, abBoundR, effBtnAR), abY - arcDy)
    } else {
        Offset(clampInWing(abCenterX + dx, abBoundL, abBoundR, effBtnAR), abY - arcDy)
    }
    val turboBY = (btnB.y - effBtnBR - turboBR - turboGap)
        .coerceAtLeast(shRCenter.y + effShRH * 0.5f + turboBR + dpPx(4f))
    val turboAY = (btnA.y - effBtnAR - turboAR - turboGap)
        .coerceAtLeast(shRCenter.y + effShRH * 0.5f + turboAR + dpPx(4f))

    val effRStickR = minOf(rStickR, (abWingW * 0.42f).coerceAtLeast(dpPx(20f)))
    val rightStickC = Offset(
        clampInWing(abCenterX, abBoundL, abBoundR, effRStickR),
        (contentTop + effRStickR + dpPx(6f)).coerceAtMost(wingBot - effRStickR),
    )

    val dpadSlots = if (swapped) intArrayOf(2, 1, 0) else intArrayOf(0, 1, 2)
    val abSlots = if (swapped) intArrayOf(2, 1, 0) else intArrayOf(0, 1, 2)

    return ResolvedControlRects(
        dpadCenter = dpadC, dpadRadius = fitDpadR, rightStickCenter = rightStickC, rightStickRadius = effRStickR,
        btnACenter = btnA, btnARadius = effBtnAR, btnBCenter = btnB, btnBRadius = effBtnBR,
        turboACenter = Offset(clampInWing(btnA.x, abBoundL, abBoundR, turboAR), turboAY), turboARadius = turboAR,
        turboBCenter = Offset(clampInWing(btnB.x, abBoundL, abBoundR, turboBR), turboBY), turboBRadius = turboBR,
        selectCenter = selectC, selectW = effSelectW, selectH = effSelectH, startCenter = startC, startW = effStartW, startH = effStartH,
        shoulderLCenter = shLCenter, shoulderLW = effShLW, shoulderLH = effShLH,
        shoulderRCenter = shRCenter, shoulderRW = effShRW, shoulderRH = effShRH,
        menuCenter = Offset(wingSlotX(dpadBoundL, dpadBoundR, dpadWingW, dpadSlots[0], 3), quickRowY), menuRadius = qR,
        rewindCenter = Offset(wingSlotX(dpadBoundL, dpadBoundR, dpadWingW, dpadSlots[1], 3), quickRowY), rewindRadius = qR,
        fastForwardCenter = Offset(wingSlotX(dpadBoundL, dpadBoundR, dpadWingW, dpadSlots[2], 3), quickRowY), fastForwardRadius = qR,
        quickSaveCenter = Offset(wingSlotX(abBoundL, abBoundR, abWingW, abSlots[0], 3), quickRowY), quickSaveRadius = qR,
        quickLoadCenter = Offset(wingSlotX(abBoundL, abBoundR, abWingW, abSlots[1], 3), quickRowY), quickLoadRadius = qR,
        screenshotCenter = Offset(wingSlotX(abBoundL, abBoundR, abWingW, abSlots[2], 3), quickRowY), screenshotRadius = qR,
    )
}
