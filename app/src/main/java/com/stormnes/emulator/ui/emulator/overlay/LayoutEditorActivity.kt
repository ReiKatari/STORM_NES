package com.stormnes.emulator.ui.emulator.overlay

import android.content.res.Configuration
import com.stormnes.emulator.ui.common.isSoftwareKeyboardVisible
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Upload
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormnes.emulator.R
import com.stormnes.emulator.data.NesPrefs
import com.stormnes.emulator.model.ConsoleSystem
import com.stormnes.emulator.model.CustomControlPos
import com.stormnes.emulator.model.OrientationControlsLayout
import com.stormnes.emulator.model.OverlayLayoutPreset
import com.stormnes.emulator.model.ScreenRectConfig
import com.stormnes.emulator.model.SystemOverlayProfile
import com.stormnes.emulator.ui.common.StormBackButtonBottomPadding
import com.stormnes.emulator.ui.common.StormBottomBackBar
import com.stormnes.emulator.ui.common.UnifiedBackButton
import com.stormnes.emulator.ui.common.stormHorizontalSafePadding
import com.stormnes.emulator.ui.emulator.skin.ConsoleBezelOverlayView
import com.stormnes.emulator.ui.emulator.skin.ConsoleSkinOverlayView
import com.stormnes.emulator.ui.emulator.skin.NesSkinId
import com.stormnes.emulator.ui.emulator.skin.SystemBezelStyle
import com.stormnes.emulator.ui.emulator.skin.computeGameViewportRect
import com.stormnes.emulator.ui.theme.AppOrientationManager
import com.stormnes.emulator.ui.theme.AppThemeManager
import com.stormnes.emulator.ui.theme.SpaceGrotesk
import com.stormnes.emulator.ui.theme.StormWatermelonTheme
import com.stormnes.emulator.ui.theme.WatermelonMono
import com.stormnes.emulator.ui.theme.watermelon
import kotlin.math.abs
import kotlin.math.roundToInt

class LayoutEditorActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        supportActionBar?.hide()
        if (AppOrientationManager.isLocked()) {
            AppOrientationManager.applyToActivity(this)
        }
        AppThemeManager.applyEdgeToEdgeTheme(this)
        val systemName = intent.getStringExtra("system") ?: ConsoleSystem.NES.name
        val initialSystem = runCatching { ConsoleSystem.valueOf(systemName) }.getOrDefault(ConsoleSystem.NES)

        setContent {
            StormWatermelonTheme {
                LayoutEditorScreen(
                    initialSystem = initialSystem,
                    onDone = { finish() },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (AppOrientationManager.isLocked()) {
            AppOrientationManager.applyToActivity(this)
        }
        AppThemeManager.applyImmersiveFullscreen(this)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) if (!isSoftwareKeyboardVisible(window?.decorView)) AppThemeManager.applyImmersiveFullscreen(this)
    }
}

private data class TextNodeSpec(
    val visible: Boolean,
    val element: EditorElement,
    val label: String,
    val pos: CustomControlPos,
    val sizeDp: Int,
    val accent: Color,
)

private data class IconNodeSpec(
    val visible: Boolean,
    val element: EditorElement,
    val icon: ImageVector,
    val label: String,
    val pos: CustomControlPos,
    val accent: Color,
)

@Composable
private fun LayoutEditorScreen(
    initialSystem: ConsoleSystem,
    onDone: () -> Unit,
) {
    val colors = watermelon
    var activeSystem by remember { mutableStateOf(initialSystem) }
    val initialSnapshots = remember {
        ConsoleSystem.entries.associateWith { NesPrefs.getOverlayProfile(it) }
    }
    var draftProfiles by remember { mutableStateOf(initialSnapshots) }
    val undoStack = remember { mutableStateListOf<Pair<ConsoleSystem, SystemOverlayProfile>>() }
    val redoStack = remember { mutableStateListOf<Pair<ConsoleSystem, SystemOverlayProfile>>() }
    var panelExpanded by remember { mutableStateOf(false) }
    var elementsPanelExpanded by remember { mutableStateOf(false) }
    var selectedElement by remember { mutableStateOf<EditorElement?>(null) }
    var showRulers by remember { mutableStateOf(true) }
    var gridMode by remember { mutableStateOf(GridSnapMode.OFF) }
    var mirrorSymmetry by remember { mutableStateOf(false) }
    var liveTestMode by remember { mutableStateOf(false) }
    var livePressedLabel by remember { mutableStateOf<String?>(null) }
    var activeGuides by remember { mutableStateOf<List<SmartAlignmentGuide>>(emptyList()) }
    var showExitConfirm by remember { mutableStateOf(false) }

    val profile = draftProfiles[activeSystem] ?: NesPrefs.getOverlayProfile(activeSystem)
    val hasUnsavedChanges = remember(draftProfiles, initialSnapshots) {
        ConsoleSystem.entries.any { draftProfiles[it] != initialSnapshots[it] }
    }

    fun pushUndoSnapshot() {
        if (undoStack.size >= 40) undoStack.removeAt(0)
        undoStack.add(activeSystem to profile)
        redoStack.clear()
    }

    fun setDraftProfile(next: SystemOverlayProfile, recordUndo: Boolean = true) {
        if (next == profile) return
        if (recordUndo) pushUndoSnapshot()
        draftProfiles = draftProfiles + (activeSystem to next)
    }

    fun saveAllAndExit() {
        ConsoleSystem.entries.forEach { sys ->
            val draft = draftProfiles[sys]
            if (draft != null && draft != initialSnapshots[sys]) {
                NesPrefs.saveOverlayProfile(sys, draft)
            }
        }
        onDone()
    }

    fun requestExit() {
        if (hasUnsavedChanges) {
            showExitConfirm = true
        } else {
            onDone()
        }
    }

    BackHandler(onBack = ::requestExit)

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE ||
        configuration.screenWidthDp > configuration.screenHeightDp
    val coreCfg = NesPrefs.coreConfigState.value
    val currentScreenCfg = if (isLandscape) profile.landscapeScreen else profile.portraitScreen
    val currentControls = if (isLandscape) profile.landscapeControls else profile.portraitControls

    fun updateScreenCfg(recordUndo: Boolean = true, transform: (ScreenRectConfig) -> ScreenRectConfig) {
        val nextCfg = transform(currentScreenCfg)
        val next = if (isLandscape) {
            profile.copy(landscapeScreen = nextCfg)
        } else {
            profile.copy(portraitScreen = nextCfg)
        }
        setDraftProfile(next, recordUndo = recordUndo)
    }

    fun updateControls(recordUndo: Boolean = true, transform: (OrientationControlsLayout) -> OrientationControlsLayout) {
        val nextCtrl = transform(currentControls)
        val next = if (isLandscape) {
            profile.copy(layoutPreset = OverlayLayoutPreset.CUSTOM.key, landscapeControls = nextCtrl)
        } else {
            profile.copy(layoutPreset = OverlayLayoutPreset.CUSTOM.key, portraitControls = nextCtrl)
        }
        setDraftProfile(next, recordUndo = recordUndo)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF05070E)),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
        LayoutEditorToolbar(
            activeSystem = activeSystem,
            isLandscape = isLandscape,
            profile = profile,
            currentControls = currentControls,
            selectedElement = selectedElement,
            panelExpanded = panelExpanded,
            elementsPanelExpanded = elementsPanelExpanded,
            canUndo = undoStack.isNotEmpty(),
            canRedo = redoStack.isNotEmpty(),
            showRulers = showRulers,
            gridMode = gridMode,
            mirrorSymmetry = mirrorSymmetry,
            liveTestMode = liveTestMode,
            livePressedLabel = livePressedLabel,
            onSelectSystem = { activeSystem = it },
            onRequestExit = ::requestExit,
            onTogglePanel = { panelExpanded = !panelExpanded },
            onToggleElements = { elementsPanelExpanded = !elementsPanelExpanded },
            onUndo = {
                val last = undoStack.removeAt(undoStack.lastIndex)
                if (redoStack.size >= 40) redoStack.removeAt(0)
                redoStack.add(activeSystem to profile)
                activeSystem = last.first
                draftProfiles = draftProfiles + (last.first to last.second)
            },
            onRedo = {
                val nextSnap = redoStack.removeAt(redoStack.lastIndex)
                if (undoStack.size >= 40) undoStack.removeAt(0)
                undoStack.add(activeSystem to profile)
                activeSystem = nextSnap.first
                draftProfiles = draftProfiles + (nextSnap.first to nextSnap.second)
            },
            onToggleRulers = { showRulers = !showRulers },
            onCycleGridMode = { gridMode = gridMode.cycleNext() },
            onToggleMirror = { mirrorSymmetry = !mirrorSymmetry },
            onToggleLiveTest = {
                liveTestMode = !liveTestMode
                livePressedLabel = null
                activeGuides = emptyList()
            },
            onResetAll = {
                val def = NesPrefs.defaultOverlayFor(activeSystem)
                setDraftProfile(def, recordUndo = true)
            },
            onDone = { saveAllAndExit() },
            onPushUndo = ::pushUndoSnapshot,
            onClearSelection = { selectedElement = null },
            onUpdateControls = { recordUndo, transform -> updateControls(recordUndo, transform) },
            onSetDraftProfile = { setDraftProfile(it) },
        )

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clipToBounds(),
        ) {
            val w = constraints.maxWidth.toFloat().coerceAtLeast(1f)
            val h = constraints.maxHeight.toFloat().coerceAtLeast(1f)
            val density = LocalDensity.current

            val nativeW = 256
            val nativeH = 240
            val effectiveSkinEnabled = if (coreCfg.autoSkinBezelOrientation) !isLandscape else coreCfg.consoleSkinEnabled
            val effectiveBezelStyle = if (coreCfg.autoSkinBezelOrientation) {
                if (isLandscape) profile.bezelStyle.takeIf { it.isNotBlank() && !it.equals("none", ignoreCase = true) } ?: "hardware_art" else "none"
            } else {
                profile.bezelStyle
            }
            val activeSkin = if (effectiveSkinEnabled) {
                NesSkinId.fromKey(NesPrefs.getSkinKey(activeSystem), activeSystem)
            } else {
                NesSkinId.NONE
            }
            val viewportRect = computeGameViewportRect(
                containerW = w.roundToInt(),
                containerH = h.roundToInt(),
                skinId = activeSkin,
                aspectMode = currentScreenCfg.aspectMode,
                nativeW = nativeW,
                nativeH = nativeH,
                customScreen = currentScreenCfg,
                densityPx = density.density,
            )

            val hideSkinNow = currentScreenCfg.hideSkinInFullscreen && (
                currentScreenCfg.screenPreset == 1 ||
                    currentScreenCfg.screenPreset == 2 ||
                    (currentScreenCfg.useCustom && currentScreenCfg.widthFraction >= 0.96f && currentScreenCfg.heightFraction >= 0.88f)
                )
            if (!hideSkinNow && activeSkin != NesSkinId.NONE) {
                ConsoleSkinOverlayView(
                    skinId = activeSkin,
                    screenRect = viewportRect,
                    dimmingPercent = NesPrefs.getSkinDimming(activeSystem),
                    modifier = Modifier.fillMaxSize(),
                )
            } else if (!hideSkinNow && SystemBezelStyle.fromKey(effectiveBezelStyle) != SystemBezelStyle.NONE) {
                ConsoleBezelOverlayView(
                    system = activeSystem,
                    profile = if (profile.bezelStyle == effectiveBezelStyle) profile else profile.copy(bezelStyle = effectiveBezelStyle),
                    screenRect = viewportRect,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            LayoutEditorRulersAndGuidesOverlay(
                showRulers = showRulers,
                gridMode = gridMode,
                isLandscape = isLandscape,
                viewportRect = viewportRect,
                activeGuides = activeGuides,
            )

            // Interactive Draggable & Resizable Game Screen Frame
            val vpWidthDp = with(density) { viewportRect.width.toDp() }
            val vpHeightDp = with(density) { viewportRect.height.toDp() }
            val latestW by rememberUpdatedState(w)
            val latestH by rememberUpdatedState(h)
            val latestViewportRect by rememberUpdatedState(viewportRect)
            val latestScreenCfg by rememberUpdatedState(currentScreenCfg)
            val latestGridMode by rememberUpdatedState(gridMode)
            val latestLiveTest by rememberUpdatedState(liveTestMode)
            val latestPushUndo by rememberUpdatedState(::pushUndoSnapshot)
            val latestUpdateScreenCfg by rememberUpdatedState(::updateScreenCfg)

            Box(
                modifier = Modifier
                    .offset { IntOffset(viewportRect.left.roundToInt(), viewportRect.top.roundToInt()) }
                    .size(width = vpWidthDp, height = vpHeightDp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xBB0F172A))
                    .border(2.dp, colors.green, RoundedCornerShape(8.dp))
                    .pointerInput(activeSystem, isLandscape, liveTestMode) {
                        if (latestLiveTest) return@pointerInput
                        detectDragGestures(
                            onDragStart = { latestPushUndo() },
                        ) { change, dragAmount ->
                            change.consume()
                            val cw = latestW
                            val ch = latestH
                            val vr = latestViewportRect
                            val curCx = (vr.left + vr.width / 2f) / cw
                            val curCy = (vr.top + vr.height / 2f) / ch
                            val curWf = vr.width / cw
                            val curHf = vr.height / ch
                            var nx = LayoutEditorSnapEngine.snapToGrid(curCx + dragAmount.x / cw, latestGridMode, 0.05f, 0.95f)
                            val ny = LayoutEditorSnapEngine.snapToGrid(curCy + dragAmount.y / ch, latestGridMode, 0.05f, 0.95f)
                            if (abs(nx - 0.5f) < 0.018f) nx = 0.5f
                            latestUpdateScreenCfg(false) {
                                it.copy(
                                    useCustom = true,
                                    screenPreset = 4,
                                    centerX = nx,
                                    centerY = ny,
                                    widthFraction = if (it.useCustom) it.widthFraction else curWf.coerceIn(0.20f, 1.0f),
                                    heightFraction = if (it.useCustom) it.heightFraction else curHf.coerceIn(0.20f, 1.0f),
                                )
                            }
                        }
                    },
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.align(Alignment.Center).padding(6.dp),
                ) {
                    Icon(Icons.Filled.OpenWith, contentDescription = null, tint = colors.green, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(
                            R.string.layout_screen_title_fmt,
                            activeSystem.label,
                            stringResource(if (isLandscape) R.string.layout_landscape else R.string.layout_portrait),
                        ),
                        color = Color.White,
                        fontFamily = SpaceGrotesk,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                    )
                    Text(
                        text = "${viewportRect.width.roundToInt()}x${viewportRect.height.roundToInt()} px | ${currentScreenCfg.rotationDeg}\u00B0",
                        color = colors.green,
                        fontFamily = WatermelonMono,
                        fontSize = 10.sp,
                    )
                    Text(
                        text = stringResource(R.string.layout_drag_hint),
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 9.5.sp,
                    )
                }

                if (!liveTestMode) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(36.dp)
                            .clip(RoundedCornerShape(topStart = 10.dp))
                            .background(colors.green)
                            .pointerInput(activeSystem, isLandscape) {
                                detectDragGestures(
                                    onDragStart = { latestPushUndo() },
                                ) { change, dragAmount ->
                                    change.consume()
                                    val cw = latestW
                                    val ch = latestH
                                    val vr = latestViewportRect
                                    val cfgSnap = latestScreenCfg
                                    val curWf = if (cfgSnap.useCustom) cfgSnap.widthFraction else (vr.width / cw)
                                    val curHf = if (cfgSnap.useCustom) cfgSnap.heightFraction else (vr.height / ch)
                                    val nwf = LayoutEditorSnapEngine.snapToGrid(curWf + (dragAmount.x * 1.6f) / cw, latestGridMode, 0.20f, 1.0f)
                                    val nhf = LayoutEditorSnapEngine.snapToGrid(curHf + (dragAmount.y * 1.6f) / ch, latestGridMode, 0.20f, 1.0f)
                                    latestUpdateScreenCfg(false) {
                                        it.copy(
                                            useCustom = true,
                                            screenPreset = 4,
                                            aspectMode = if (it.aspectMode == 1) 1 else 3,
                                            widthFraction = nwf,
                                            heightFraction = nhf,
                                        )
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("\u2921", color = Color(0xFF05060A), fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                    }
                }
            }

            val hideSelectForPlatform = activeSystem == ConsoleSystem.VS_SYSTEM ||
                activeSystem == ConsoleSystem.PLAYCHOICE10 ||
                (activeSystem == ConsoleSystem.FAMICOM && profile.famicomTwoPlayerView)
            val showAct = profile.showPlatformActions || profile.showShoulders
            val showActPlatform = showAct && (
                activeSystem == ConsoleSystem.FDS ||
                    activeSystem == ConsoleSystem.FAMICOM ||
                    activeSystem == ConsoleSystem.VS_SYSTEM ||
                    activeSystem == ConsoleSystem.PLAYCHOICE10
                )
            val lLbl = when (activeSystem) {
                ConsoleSystem.FDS -> "SIDE"
                ConsoleSystem.FAMICOM -> "MIC"
                else -> "COIN"
            }
            val leftLabel = when (profile.effectiveLeftControlMode(activeSystem)) {
                1 -> stringResource(if (activeSystem.isArcadeSystem) R.string.left_mode_arcade_lever else R.string.layout_stick)
                2 -> stringResource(if (activeSystem.isArcadeSystem) R.string.left_mode_arcade_floating else R.string.left_mode_floating)
                else -> stringResource(R.string.layout_dpad)
            }
            val textNodes = listOf(
                TextNodeSpec(profile.showDpad, EditorElement.DPAD, leftLabel, currentControls.dpadPos, 96, colors.green),
                TextNodeSpec(profile.showRightStick, EditorElement.RIGHT_STICK, stringResource(R.string.layout_rstick), currentControls.rightStickPos, 88, Color(0xFF00E5FF)),
                TextNodeSpec(profile.showABButtons && profile.separateABButtons, EditorElement.BTN_A, "A", currentControls.btnAPos, 64, colors.green),
                TextNodeSpec(profile.showABButtons && profile.separateABButtons, EditorElement.BTN_B, "B", currentControls.btnBPos, 64, colors.red),
                TextNodeSpec(profile.showABButtons && !profile.separateABButtons, EditorElement.AB_CLUSTER, "B / A", currentControls.abPos, 98, colors.red),
                TextNodeSpec(profile.showTurboButtons, EditorElement.TURBO_A, "TA", currentControls.turboAPos, 48, Color(0xFFF59E0B)),
                TextNodeSpec(profile.showTurboButtons, EditorElement.TURBO_B, "TB", currentControls.turboBPos, 48, Color(0xFFF59E0B)),
                TextNodeSpec(profile.showStartSelect && !hideSelectForPlatform, EditorElement.SELECT, "SELECT", currentControls.selectPos, 68, colors.green),
                TextNodeSpec(profile.showStartSelect && !(activeSystem == ConsoleSystem.FAMICOM && profile.famicomTwoPlayerView), EditorElement.START, if (activeSystem == ConsoleSystem.VS_SYSTEM || activeSystem == ConsoleSystem.PLAYCHOICE10) "1P" else "START", currentControls.startPos, 68, colors.green),
                TextNodeSpec(showActPlatform, EditorElement.SHOULDER_L, lLbl, currentControls.lPos, 78, colors.green),
                TextNodeSpec(showActPlatform && activeSystem == ConsoleSystem.FDS, EditorElement.SHOULDER_R, "DISK", currentControls.rPos, 78, colors.green),
            )
            val iconNodes = listOf(
                IconNodeSpec(profile.showQuickStrip && profile.showRewindBtn, EditorElement.REWIND, Icons.Filled.History, stringResource(R.string.qbtn_rewind), currentControls.rewindBtnPos, Color(0xFF94A3B8)),
                IconNodeSpec(profile.showQuickStrip && profile.showFastForwardBtn, EditorElement.FAST_FORWARD, Icons.Filled.FastForward, stringResource(R.string.qbtn_ff), currentControls.fastForwardBtnPos, colors.green),
                IconNodeSpec(profile.showQuickStrip && profile.showQuickSaveBtn, EditorElement.QUICK_SAVE, Icons.Filled.Save, stringResource(R.string.qbtn_qsave), currentControls.quickSaveBtnPos, Color(0xFF38BDF8)),
                IconNodeSpec(profile.showQuickStrip && profile.showQuickLoadBtn, EditorElement.QUICK_LOAD, Icons.Filled.Upload, stringResource(R.string.qbtn_qload), currentControls.quickLoadBtnPos, Color(0xFFA855F7)),
                IconNodeSpec(profile.showQuickStrip && profile.showScreenshotBtn, EditorElement.SCREENSHOT, Icons.Filled.CameraAlt, stringResource(R.string.qbtn_screenshot), currentControls.screenshotBtnPos, Color(0xFF00E5FF)),
                IconNodeSpec(profile.showMenuBtn || !profile.showQuickStrip, EditorElement.MENU, Icons.Filled.Menu, stringResource(R.string.qbtn_menu), currentControls.menuBtnPos, Color.White),
            )

            val densityPx = density.density
            val siblings = remember(textNodes, iconNodes, w, h, densityPx) {
                buildList {
                    textNodes.filter { it.visible }.forEach { spec ->
                        val halfPx = (spec.sizeDp * spec.pos.scale.coerceIn(0.60f, 1.60f) * densityPx) * 0.5f
                        add(EditorSiblingBox(spec.element.name, spec.label, spec.pos.xFraction, spec.pos.yFraction, halfPx / w, halfPx / h))
                    }
                    iconNodes.filter { it.visible }.forEach { spec ->
                        val halfPx = (44f * spec.pos.scale.coerceIn(0.60f, 1.60f) * densityPx) * 0.5f
                        add(EditorSiblingBox(spec.element.name, spec.label, spec.pos.xFraction, spec.pos.yFraction, halfPx / w, halfPx / h))
                    }
                }
            }
            val gameRectFrac = remember(viewportRect, w, h) {
                SnapRectFraction(
                    left = (viewportRect.left / w).coerceIn(0f, 1f),
                    top = (viewportRect.top / h).coerceIn(0f, 1f),
                    right = (viewportRect.right / w).coerceIn(0f, 1f),
                    bottom = (viewportRect.bottom / h).coerceIn(0f, 1f),
                )
            }
            val leftWingCenterX = if (isLandscape && viewportRect.left > 40f) (viewportRect.left * 0.5f) / w else null
            val rightWingCenterX = if (isLandscape && w - viewportRect.right > 40f) (viewportRect.right + (w - viewportRect.right) * 0.5f) / w else null

            textNodes.filter { it.visible }.forEach { spec ->
                val liveKey = if (spec.element == EditorElement.START) "START" else spec.label
                DraggableNode(
                    elementId = spec.element.name,
                    label = spec.label,
                    pos = spec.pos,
                    containerW = w,
                    containerH = h,
                    sizeDp = spec.sizeDp,
                    accent = spec.accent,
                    gridMode = gridMode,
                    siblings = siblings,
                    isLandscape = isLandscape,
                    gameRectFrac = gameRectFrac,
                    leftWingCenterX = leftWingCenterX,
                    rightWingCenterX = rightWingCenterX,
                    liveTestMode = liveTestMode,
                    isSelected = selectedElement == spec.element,
                    isLivePressed = livePressedLabel == liveKey,
                    onSelect = { selectedElement = spec.element },
                    onLivePressChange = { pressed -> livePressedLabel = if (pressed) liveKey else if (livePressedLabel == liveKey) null else livePressedLabel },
                    onDragStart = {
                        selectedElement = spec.element
                        pushUndoSnapshot()
                    },
                    onMove = { next, guides ->
                        activeGuides = guides
                        updateControls(false) { applyControlMove(it, spec.element, next, mirrorSymmetry) }
                    },
                    onDragEnd = { activeGuides = emptyList() },
                )
            }

            iconNodes.filter { it.visible }.forEach { spec ->
                DraggableIconNode(
                    elementId = spec.element.name,
                    icon = spec.icon,
                    label = spec.label,
                    pos = spec.pos,
                    containerW = w,
                    containerH = h,
                    accent = spec.accent,
                    gridMode = gridMode,
                    siblings = siblings,
                    isLandscape = isLandscape,
                    gameRectFrac = gameRectFrac,
                    leftWingCenterX = leftWingCenterX,
                    rightWingCenterX = rightWingCenterX,
                    liveTestMode = liveTestMode,
                    isSelected = selectedElement == spec.element,
                    isLivePressed = livePressedLabel == spec.label,
                    onSelect = { selectedElement = spec.element },
                    onLivePressChange = { pressed -> livePressedLabel = if (pressed) spec.label else if (livePressedLabel == spec.label) null else livePressedLabel },
                    onDragStart = {
                        selectedElement = spec.element
                        pushUndoSnapshot()
                    },
                    onMove = { next, guides ->
                        activeGuides = guides
                        updateControls(false) { applyControlMove(it, spec.element, next, mirrorSymmetry) }
                    },
                    onDragEnd = { activeGuides = emptyList() },
                )
            }

            if (!liveTestMode) {
                selectedElement?.let { selEl ->
                    val selPos = getControlPos(currentControls, selEl)
                    val selLbl = editorElementLabel(selEl, profile, activeSystem)
                    LayoutEditorHudReadoutPill(
                        label = selLbl,
                        xFraction = selPos.xFraction,
                        yFraction = selPos.yFraction,
                        scale = selPos.scale,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = if (showRulers) 22.dp else 8.dp, end = 10.dp),
                    )
                }
            }
        }

            if (!isLandscape) {
                StormBottomBackBar(onBack = ::requestExit)
            }
        }
        if (isLandscape) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .stormHorizontalSafePadding()
                    .padding(bottom = StormBackButtonBottomPadding),
                contentAlignment = Alignment.Center,
            ) {
                UnifiedBackButton(onClick = ::requestExit)
            }
        }
    }

    if (panelExpanded) {
        LayoutScreenSettingsDialog(
            activeSystem = activeSystem,
            isLandscape = isLandscape,
            profile = profile,
            coreCfg = coreCfg,
            onSetDraftProfile = { setDraftProfile(it) },
            onDismiss = { panelExpanded = false },
        )
    }

    if (elementsPanelExpanded) {
        LayoutElementsDialog(
            activeSystem = activeSystem,
            profile = profile,
            currentControls = currentControls,
            onSetDraftProfile = { setDraftProfile(it) },
            onUpdateControls = { recordUndo, transform -> updateControls(recordUndo, transform) },
            onDismiss = { elementsPanelExpanded = false },
        )
    }

    if (showExitConfirm) {
        LayoutExitConfirmDialog(
            onSaveAndExit = {
                showExitConfirm = false
                saveAllAndExit()
            },
            onDiscardAndExit = {
                showExitConfirm = false
                onDone()
            },
            onDismiss = { showExitConfirm = false },
        )
    }
}
