package com.stormnes.emulator.ui.emulator

import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.os.Bundle
import android.util.Log
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import com.stormnes.emulator.ui.common.isSoftwareKeyboardVisible
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.stormnes.emulator.netplay.StormNetplayUiSync
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.viewinterop.AndroidView
import com.stormnes.emulator.R
import com.stormnes.emulator.data.BoxArtRepository
import com.stormnes.emulator.data.NesPrefs
import com.stormnes.emulator.data.RetroAchievementsClient
import com.stormnes.emulator.data.RomRepository
import com.stormnes.emulator.data.ShaderRepository
import com.stormnes.emulator.model.AppOrientation
import com.stormnes.emulator.model.CheatItem
import com.stormnes.emulator.model.ConsoleSystem
import com.stormnes.emulator.model.GamepadAxisBinding
import com.stormnes.emulator.model.NesCoreConfig
import com.stormnes.emulator.model.RomEntry
import com.stormnes.emulator.ui.common.LocalIsTvMode
import com.stormnes.emulator.ui.common.ProvideStormTvMode
import com.stormnes.emulator.ui.common.StormFolderPickerDialog
import com.stormnes.emulator.ui.common.StormFolderPickerLogic
import com.stormnes.emulator.ui.common.StormPickerMode
import com.stormnes.emulator.ui.common.StormTvInputDispatcher
import com.stormnes.emulator.ui.emulator.overlay.BezelCutoutSpec
import com.stormnes.emulator.ui.emulator.overlay.LayoutEditorActivity
import com.stormnes.emulator.ui.emulator.overlay.OverlayPickerDialog
import com.stormnes.emulator.ui.emulator.overlay.PlayfieldLayoutSolver
import com.stormnes.emulator.ui.emulator.overlay.VirtualGamepadOverlay
import com.stormnes.emulator.ui.emulator.overlay.formatFastForwardLabel
import com.stormnes.emulator.ui.emulator.overlay.formatRewindSpeedLabel
import com.stormnes.emulator.ui.emulator.skin.BezelRepository
import com.stormnes.emulator.ui.emulator.skin.ConsoleBezelOverlayView
import com.stormnes.emulator.ui.emulator.skin.ConsoleSkinOverlayView
import com.stormnes.emulator.ui.emulator.skin.ConsoleSkinPickerDialog
import com.stormnes.emulator.ui.emulator.skin.NesSkinId
import com.stormnes.emulator.ui.emulator.skin.SystemBezelStyle
import com.stormnes.emulator.ui.ra.RaSwitchToHardcoreConfirmDialog
import com.stormnes.emulator.ui.ra.RetroAchievementsAccountDialog
import com.stormnes.emulator.ui.settings.SettingsActivity
import com.stormnes.emulator.ui.theme.AppOrientationManager
import com.stormnes.emulator.ui.theme.AppThemeManager
import com.stormnes.emulator.ui.theme.StormWatermelonTheme
import com.stormnes.emulator.ui.theme.Theme
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import ru.stormgames.nes.NativeCore
import java.util.UUID
import kotlin.concurrent.withLock
import kotlin.math.roundToInt

class EmulatorActivity : AppCompatActivity(), SensorEventListener {
    companion object {
        const val EXTRA_ROM_JSON = "extra_rom_json"
        const val EXTRA_FRESH_START = "extra_fresh_start"
        const val EXTRA_STREAMED_ROM_PATH = "extra_streamed_rom_path"
    }

    private val json = Json { ignoreUnknownKeys = true }
    private val activityScope = CoroutineScope(
        SupervisorJob() + Dispatchers.Main + CoroutineExceptionHandler { _, throwable ->
            Log.e("StormNesEmu", "Uncaught coroutine exception in EmulatorActivity", throwable)
        },
    )

    private lateinit var controller: EmulatorController
    private lateinit var surfaceHost: EmulatorSurfaceHost
    private lateinit var inputBridge: EmulatorInputBridge
    private lateinit var saveManager: EmulatorSaveStateManager
    private lateinit var netplayBridge: EmulatorNetplayBridge
    private lateinit var raBridge: EmulatorRaBridge

    private val showSkinPickerState = mutableStateOf(false)
    private val showOverlayPickerState = mutableStateOf(false)
    private val showRamFinderState = mutableStateOf(false)
    private val showMultiplayerState = mutableStateOf(false)
    private val showRaAccountState = mutableStateOf(false)
    private val showTvPatchPickerState = mutableStateOf(false)
    private val surfaceMountReadyState = mutableStateOf(false)
    private var activeFocusManager: FocusManager? = null
    private var prevGameplayRightMouseDown = false

    private val tvInputDispatcher = StormTvInputDispatcher(
        focusManagerProvider = { activeFocusManager },
        isGameplayPassthrough = {
            !::controller.isInitialized || (
                !controller.showPauseMenuState.value &&
                    !showSkinPickerState.value &&
                    !showOverlayPickerState.value &&
                    !showRamFinderState.value &&
                    !showMultiplayerState.value &&
                    !showRaAccountState.value &&
                    !showTvPatchPickerState.value &&
                    !raBridge.showSwitchToHardcoreDialogState.value
                )
        },
        onBack = {
            onBackPressedDispatcher.onBackPressed()
            true
        },
        onMenu = {
            if (::controller.isInitialized &&
                controller.showPauseMenuState.value &&
                !showSkinPickerState.value &&
                !showOverlayPickerState.value &&
                !showRamFinderState.value &&
                !showMultiplayerState.value &&
                !showRaAccountState.value &&
                !showTvPatchPickerState.value
            ) {
                controller.setPaused(false, keepOverlayBitmap = showOverlayPickerState.value)
                true
            } else {
                false
            }
        },
    )

    private val patchPickerLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) saveManager.applySoftPatchFromUri(uri, keepOverlayBitmap = showOverlayPickerState.value)
    }

    private fun resolveCompilerMode(cfg: NesCoreConfig): Int {
        val effCompilerMode = if (cfg.enableStormCompiler) cfg.stormCompilerMode else NativeCore.COMPILER_ACCURACY
        return effCompilerMode
    }

    private fun setRewindHeldState(pressed: Boolean) = controller.setRewindActive(pressed)

    private fun toggleOrientationLock() {
        val next = when (NesPrefs.getAppOrientation()) {
            AppOrientation.PORTRAIT -> AppOrientation.LANDSCAPE
            AppOrientation.LANDSCAPE -> AppOrientation.AUTO
            else -> AppOrientation.LANDSCAPE
        }
        AppOrientationManager.applyAll(next)
        controller.showToast(getString(when (next) {
            AppOrientation.PORTRAIT -> R.string.app_orientation_portrait
            AppOrientation.LANDSCAPE -> R.string.app_orientation_landscape
            AppOrientation.AUTO -> R.string.app_orientation_auto
        }))
    }

    private fun hasOpenOverlayModal(): Boolean =
        raBridge.showSwitchToHardcoreDialogState.value || showTvPatchPickerState.value ||
            showRaAccountState.value || showRamFinderState.value || showOverlayPickerState.value ||
            showSkinPickerState.value || showMultiplayerState.value

    private fun handleEmulatorBackPressed() {
        if (!::controller.isInitialized) return
        when (resolvePauseBackDecision(controller.showPauseMenuState.value, hasOpenOverlayModal())) {
            PauseBackDecision.DISMISS_SUB_MODAL -> {
                if (raBridge.showSwitchToHardcoreDialogState.value) { raBridge.showSwitchToHardcoreDialogState.value = false; NesPrefs.setRaHardcore(false) }
                else if (showTvPatchPickerState.value) showTvPatchPickerState.value = false
                else if (showRaAccountState.value) showRaAccountState.value = false
                else if (showRamFinderState.value) showRamFinderState.value = false
                else if (showOverlayPickerState.value) showOverlayPickerState.value = false
                else if (showSkinPickerState.value) showSkinPickerState.value = false
                else showMultiplayerState.value = false
            }
            PauseBackDecision.RESUME_GAMEPLAY -> { inputBridge.rebuildFastInputCache(); controller.setPaused(false, keepOverlayBitmap = showOverlayPickerState.value) }
            PauseBackDecision.OPEN_PAUSE_MENU -> controller.setPaused(true)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        supportActionBar?.hide()
        if (AppOrientationManager.isLocked()) AppOrientationManager.applyToActivity(this)
        AppThemeManager.applyEdgeToEdgeTheme(this)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        AppThemeManager.applyImmersiveFullscreen(this)

        val rom = intent.getStringExtra(EXTRA_ROM_JSON)
            ?.let { runCatching { json.decodeFromString<RomEntry>(it) }.getOrNull() }
            ?: run { Toast.makeText(this, getString(R.string.toast_open_rom_fail), Toast.LENGTH_SHORT).show(); finish(); return }

        controller = EmulatorController(this, activityScope, ::resolveCompilerMode).apply {
            romEntry = rom; activeSystem = rom.consoleSystem
            perGameOverrides = PerGameRuntimeOverrides.load(this@EmulatorActivity, rom)
        }
        netplayBridge = EmulatorNetplayBridge()
        surfaceHost = EmulatorSurfaceHost(this, activityScope, controller)
        raBridge = EmulatorRaBridge(this, activityScope, controller)
        saveManager = EmulatorSaveStateManager(this, controller)
        inputBridge = EmulatorInputBridge(
            this, activityScope, controller, ::setRewindHeldState, ::toggleOrientationLock,
            isAxisBinding = { code -> GamepadAxisBinding.isAxis(code) },
        )
        controller.attachSubsystems(this, surfaceHost, inputBridge, saveManager, netplayBridge, raBridge)

        inputBridge.registerDeviceListener()
        inputBridge.rebuildFastInputCache()
        surfaceHost.initBackend()
        surfaceMountReadyState.value = surfaceHost.useVulkanState.value

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = handleEmulatorBackPressed()
        })
        setContent { ProvideStormTvMode { EmulatorScreenContent(rom) } }
        val streamedPath = intent.getStringExtra(EXTRA_STREAMED_ROM_PATH)
        val freshStart = intent.getBooleanExtra(EXTRA_FRESH_START, false)
        controller.bootNativeCore(rom, streamedPath, freshStart)
    }

    @Composable
    private fun EmulatorScreenContent(rom: RomEntry) {
        val activeSystem = controller.activeSystem
        val initOverlayForTheme = NesPrefs.overlayStateFor(activeSystem).value
        val systemThemeOverride = remember(initOverlayForTheme.uiThemeKey) {
            initOverlayForTheme.uiThemeKey.takeIf { it.isNotBlank() }?.let { Theme.fromPreference(it) }
        }
        StormWatermelonTheme(themeOverride = systemThemeOverride) {
            val fm = LocalFocusManager.current
            SideEffect { activeFocusManager = fm }
            val isTv = LocalIsTvMode.current
            val skinKey = NesPrefs.skinStateFor(activeSystem).value
            val skinDim = NesPrefs.skinDimmingStateFor(activeSystem).intValue
            val perGameOv = remember(rom) { controller.perGameOverrides }
            val rawOverlayProfile = NesPrefs.overlayStateFor(activeSystem).value
            val rawCoreCfg = NesPrefs.coreConfigState.value
            val overlayProfile = remember(rawOverlayProfile, perGameOv) { perGameOv.applyOverlay(rawOverlayProfile) }
            val coreCfg = remember(rawCoreCfg, perGameOv) { perGameOv.applyCoreConfig(rawCoreCfg) }

            LaunchedEffect(overlayProfile.retroArchShaderPath) {
                val playable = ShaderRepository.resolvePlayableSlangpPath(this@EmulatorActivity, overlayProfile.retroArchShaderPath)
                NativeCore.nativeSetRetroArchShader(playable); surfaceHost.requestVideoRender()
            }
            LaunchedEffect(overlayProfile.shaderOverlay, coreCfg.fsrSharpness, coreCfg.fsrQualityMode, coreCfg.frameGenerationEnabled) {
                surfaceHost.syncPostProcessConfig(); surfaceHost.requestVideoRender()
            }
            LaunchedEffect(coreCfg.turboRateHz, coreCfg.player2TurboRateHz) {
                controller.turboRateHz = coreCfg.turboRateHz.coerceIn(5, 30)
                controller.player2TurboRateHz = coreCfg.player2TurboRateHz.coerceIn(5, 30)
            }
            BackHandler { handleEmulatorBackPressed() }

            BoxWithConstraints(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                val density = LocalDensity.current
                val wPx = with(density) { maxWidth.toPx() }.roundToInt().coerceAtLeast(1)
                val hPx = with(density) { maxHeight.toPx() }.roundToInt().coerceAtLeast(1)
                val isLandscape = wPx > hPx
                val effectiveAutoSkinEnabled = perGameOv.resolveEffectiveSkinEnabled(rawCoreCfg.consoleSkinEnabled, coreCfg.autoSkinBezelOrientation, isLandscape)
                val effectiveBezelStyle = perGameOv.resolveEffectiveBezelStyle(rawOverlayProfile.bezelStyle, coreCfg.autoSkinBezelOrientation, isLandscape)
                val skinId = remember(skinKey, activeSystem, effectiveAutoSkinEnabled) {
                    if (effectiveAutoSkinEnabled) NesSkinId.fromKey(skinKey, activeSystem) else NesSkinId.NONE
                }
                val effectiveOverlayProfile = remember(overlayProfile, effectiveBezelStyle) {
                    if (overlayProfile.bezelStyle == effectiveBezelStyle) overlayProfile else overlayProfile.copy(bezelStyle = effectiveBezelStyle)
                }
                val activeScreenCfg = if (isLandscape) effectiveOverlayProfile.landscapeScreen else effectiveOverlayProfile.portraitScreen

                LaunchedEffect(activeScreenCfg.rotationDeg) {
                    surfaceHost.activeRotationDeg = activeScreenCfg.rotationDeg
                    NativeCore.nativeGlesSetRotation(activeScreenCfg.rotationDeg)
                    surfaceHost.requestVideoRender()
                }

                val vpLayoutDir = LocalLayoutDirection.current
                val vpSafeInsets = WindowInsets.safeDrawing
                val safeL = vpSafeInsets.getLeft(density, vpLayoutDir).toFloat()
                val safeT = vpSafeInsets.getTop(density).toFloat()
                val safeR = vpSafeInsets.getRight(density, vpLayoutDir).toFloat()
                val safeB = vpSafeInsets.getBottom(density).toFloat()
                val activeBezelCutout by produceState<BezelCutoutSpec?>(null, activeSystem, effectiveBezelStyle, skinId) {
                    value = if (skinId == NesSkinId.NONE && SystemBezelStyle.fromKey(effectiveBezelStyle) != SystemBezelStyle.NONE) {
                        withContext(Dispatchers.IO) { BezelRepository.getCutoutSpec(this@EmulatorActivity, effectiveBezelStyle, activeSystem) }
                    } else null
                }

                val playfieldLayout = remember(
                    wPx, hPx, activeSystem, skinId, coreCfg.aspectMode,
                    surfaceHost.videoWidthState.intValue, surfaceHost.videoHeightState.intValue,
                    activeScreenCfg, safeL, safeT, safeR, safeB, density.density, activeBezelCutout,
                ) {
                    PlayfieldLayoutSolver.solve(
                        containerW = wPx, containerH = hPx,
                        nativeW = surfaceHost.videoWidthState.intValue, nativeH = surfaceHost.videoHeightState.intValue,
                        skinId = skinId, aspectMode = coreCfg.aspectMode, customScreen = activeScreenCfg,
                        safeLeftPx = safeL,
                        safeTopPx = safeT,
                        safeRightPx = safeR,
                        safeBottomPx = safeB,
                        densityPx = density.density, bezelCutout = activeBezelCutout,
                    )
                }
                val screenRect = playfieldLayout.gameRect
                SideEffect {
                    surfaceHost.updateSafeInsets(safeL, safeT, safeR, safeB)
                    surfaceHost.updateViewportFromRect(screenRect, hPx)
                }

                val zapperActive = coreCfg.zapperMode == 1 || (coreCfg.zapperMode == 0 && rom.hasZapper) ||
                    coreCfg.expansionDevice == NativeCore.EXP_DEVICE_ZAPPER
                val zapperPadOverride = inputBridge.zapperPadOverrideState.value

                LaunchedEffect(inputBridge.zapperReticleState.value) {
                    if (inputBridge.zapperReticleState.value != null) {
                        delay(260L); inputBridge.zapperReticleState.value = null; inputBridge.zapperReticleNormalizedState.value = null
                    }
                }

                @OptIn(ExperimentalComposeUiApi::class)
                val videoMod = if (zapperActive && !zapperPadOverride) {
                    Modifier.fillMaxSize().pointerInteropFilter { ev -> inputBridge.handleZapperTouch(ev, screenRect) }
                } else Modifier.fillMaxSize()
                LaunchedEffect(surfaceMountReadyState.value) {
                    if (!surfaceMountReadyState.value) {
                        delay(1200L)
                        surfaceMountReadyState.value = true
                    }
                }
                val activeSurface = if (surfaceHost.useVulkanState.value) surfaceHost.vkView else surfaceHost.glView
                if (activeSurface != null && surfaceMountReadyState.value) {
                    key(surfaceHost.useVulkanState.value) {
                        AndroidView(factory = { activeSurface }, modifier = videoMod)
                    }
                }

                val isFullscreenMode = activeScreenCfg.screenPreset == 1 || activeScreenCfg.screenPreset == 2 ||
                    (activeScreenCfg.useCustom && activeScreenCfg.widthFraction >= 0.96f && activeScreenCfg.heightFraction >= 0.88f)
                val effectiveSkinId = if (isFullscreenMode && activeScreenCfg.hideSkinInFullscreen) NesSkinId.NONE else skinId

                ConsoleSkinOverlayView(effectiveSkinId, screenRect, dimmingPercent = skinDim, modifier = Modifier.fillMaxSize())
                if (effectiveSkinId == NesSkinId.NONE && SystemBezelStyle.fromKey(effectiveBezelStyle) != SystemBezelStyle.NONE &&
                    (!isFullscreenMode || !activeScreenCfg.hideSkinInFullscreen)
                ) ConsoleBezelOverlayView(activeSystem, effectiveOverlayProfile, screenRect, Modifier.fillMaxSize())

                val hideGameplayForGamepad = coreCfg.hideTouchOnGamepad && (inputBridge.isGamepadConnectedState.value || isTv)
                val showOverlayRoot = (coreCfg.showTouchControls && (!hideGameplayForGamepad || coreCfg.keepHotkeysOnGamepad)) ||
                    zapperActive || activeSystem == ConsoleSystem.FDS || activeSystem == ConsoleSystem.PLAYCHOICE10

                AnimatedVisibility(visible = showOverlayRoot, enter = fadeIn(tween(200)), exit = fadeOut(tween(200)), modifier = Modifier.fillMaxSize()) {
                    VirtualGamepadOverlay(
                        system = activeSystem, profile = overlayProfile,
                        fastForwardActive = controller.fastForwardState.value,
                        fastForwardMultiplier = coreCfg.fastForwardMultiplier,
                        rewindActive = controller.rewindHeldState.value || controller.rewindTapGlowState.value,
                        rewindSpeedMultiplier = coreCfg.rewindSpeedMultiplier,
                        virtualPort = 0,
                        onKeyMaskChanged = { mask -> inputBridge.touchKeyMask.set(mask); inputBridge.pushCombinedKeys() },
                        onQuickSave = { saveManager.saveStateSlot(0) }, onQuickLoad = { saveManager.loadStateSlot(0) },
                        onToggleFastForward = {
                            val next = !controller.fastForward.get(); val mult = controller.applyFastForwardState(next)
                            val label = formatFastForwardLabel(mult, getString(R.string.ff_speed_unlimited))
                            controller.showToast(if (next) getString(R.string.toast_ff_on_label_fmt, label) else getString(R.string.toast_ff_off))
                        },
                        onSetFastForward = { enabled ->
                            if (controller.fastForward.get() != enabled) {
                                val mult = controller.applyFastForwardState(enabled)
                                val label = formatFastForwardLabel(mult, getString(R.string.ff_speed_unlimited))
                                controller.showToast(if (enabled) getString(R.string.toast_ff_on_label_fmt, label) else getString(R.string.toast_ff_off))
                            }
                        },
                        onSetRewind = { enabled -> controller.setRewindActive(enabled) },
                        onSelectFastForwardSpeed = { selectedMult ->
                            NesPrefs.updateCoreConfig { it.copy(fastForwardMultiplier = selectedMult) }
                            val applied = controller.applyFastForwardState(true)
                            val label = formatFastForwardLabel(applied, getString(R.string.ff_speed_unlimited))
                            controller.showToast(getString(R.string.toast_ff_on_label_fmt, label))
                        },
                        onSelectRewindSpeed = { selectedMult ->
                            NesPrefs.updateCoreConfig { it.copy(rewindSpeedMultiplier = selectedMult) }
                            controller.showToast(getString(R.string.toast_rewind_speed_fmt, formatRewindSpeedLabel(selectedMult)))
                        },
                        onRewindTap = { controller.performRewindStep() }, onOpenMenu = { controller.togglePauseMenu() },
                        onTakeScreenshot = { saveManager.captureScreenshot() }, onTurboMaskChanged = { inputBridge.touchTurboMask.set(it) },
                        hideGameplayControls = hideGameplayForGamepad || !coreCfg.showTouchControls,
                        playfieldLayout = playfieldLayout, zapperActive = zapperActive, zapperPadOverride = zapperPadOverride,
                        onToggleZapperPadMode = { inputBridge.zapperPadOverrideState.value = !inputBridge.zapperPadOverrideState.value },
                        onZapperReload = { controller.triggerZapperOffscreenReload() },
                        zapperReticleNormalized = inputBridge.zapperReticleNormalizedState.value,
                        zapperFlashPulse = inputBridge.zapperFlashPulseState.longValue,
                        fdsStatus = controller.fdsStatusState.value,
                        onFdsFlipSide = { controller.flipFdsSide() }, onFdsEjectInsert = { controller.ejectInsertFds() },
                        onFdsNextDisk = { controller.cycleFdsDiskSide() }, onCoinSlotTap = { controller.insertCoin(it) },
                        onServiceTap = { inputBridge.pulseCoreKey(0, NativeCore.KEY_SERVICE) },
                        onPc10KeyPulse = { inputBridge.pulseCoreKey(0, it) },
                        pc10HintVisible = controller.pc10HintVisibleState.value,
                        onTogglePc10Hint = { controller.togglePc10Hint() },
                        pc10HintInfo = controller.pc10HintInfoState.value, pc10HintBitmap = controller.pc10HintBitmapState.value,
                        onPlayer1StartPulse = { inputBridge.pulseCoreKey(0, NativeCore.KEY_SELECT) },
                        onPlayer2StartPulse = { inputBridge.pulseCoreKey(1, NativeCore.KEY_START) },
                        onMicChanged = { inputBridge.setMicPressed(it) },
                        skinId = effectiveSkinId,
                    )
                }

                if (coreCfg.showFpsCounter) {
                    EmulatorFpsOverlayBadge(controller.fpsValueState, screenRect, wPx, safeT, safeR, density, coreCfg.fpsCounterPosition)
                }

                EmulatorToastsAndBannersHost(raBridge, controller.statusToastState.value)
                EmulatorPauseAndDialogs(rom)
            }
        }
    }

    @Composable
    private fun EmulatorPauseAndDialogs(rom: RomEntry) {
        val activeSystem = controller.activeSystem

                    // Wave 2: Floating In-Game SGW Walkthrough Overlay (never pauses gameplay)
                    StormWalkthroughHudHost(
                        gameTitle = rom.displayTitle,
                        platformName = "NES",
                        sgwPlatformId = 186,
                        isRaHardcore = raBridge.raHardcoreActiveState.value,
                        onApplyCheat = { chTitle, chCode ->
                            if (raBridge.raHardcoreActive.get()) false
                            else {
                                val rKey = RomRepository.getRomStorageKey(rom)
                                val list = NesPrefs.getCheatsForRom(rKey).toMutableList()
                                val existingIdx = list.indexOfFirst { it.code.trim().equals(chCode.trim(), ignoreCase = true) }
                                if (existingIdx >= 0) {
                                    list[existingIdx] = list[existingIdx].copy(enabled = true)
                                } else {
                                    list.add(CheatItem(id = "wt_${System.currentTimeMillis()}", name = chTitle, code = chCode.trim(), enabled = true))
                                }
                                NesPrefs.saveCheatsForRom(rKey, list)
                                controller.applyCheats(list)
                                true
                            }
                        },
                    )
        if (controller.showPauseMenuState.value) {
            val coverPath = remember(rom) {
                BoxArtRepository.getCachedBoxArtPath(this@EmulatorActivity, rom, allowLibretro = true, allowRa = true)
            }
            LaunchedEffect(StormNetplayUiSync.statusVersion.intValue) { netplayBridge.refreshLinkStatus(controller.nativeHandle) }
            PauseMenuOverlay(
                rom = rom, system = activeSystem, boxArtPath = coverPath, sessionStartMs = controller.sessionStartMs,
                activeCoreName = controller.activeCoreLabelState.value.ifBlank { NativeCore.CORE_BRAND_NAME },
                activeBackendLabel = surfaceHost.activeBackendLabelState.value, fastForwardActive = controller.fastForwardState.value,
                rewindAvailableFrames = saveManager.rewindFramesState.intValue, raSession = raBridge.raSessionState.value,
                raHardcoreActive = raBridge.raHardcoreActiveState.value, raRichPresence = raBridge.raRichPresenceState.value,
                raPrimedIds = raBridge.raPrimedMapState.value.keys, raMeasuredMap = raBridge.raMeasuredMapState.value,
                linkStatus = netplayBridge.linkStatusState.value, nativeHandle = controller.nativeHandle,
                onResume = { inputBridge.rebuildFastInputCache(); controller.setPaused(false, keepOverlayBitmap = showOverlayPickerState.value) },
                onQuickSave = { saveManager.saveStateSlot(it) }, onQuickLoad = { saveManager.loadStateSlot(it) },
                onSaveSlot = { saveManager.saveStateSlot(it) }, onLoadSlot = { saveManager.loadStateSlot(it) },
                onRewindStep = { controller.performRewindStep() },
                onToggleFastForward = { controller.applyFastForwardState(!controller.fastForward.get()) },
                onToggleHardcoreMode = { raBridge.requestRaModeSwitch(it) },
                onHardcoreBlocked = { controller.showToast(it) },
                onOpenSkinPicker = { showSkinPickerState.value = true }, onOpenOverlayPicker = { showOverlayPickerState.value = true },
                onOpenLayoutEditor = {
                    startActivity(Intent(this@EmulatorActivity, LayoutEditorActivity::class.java).putExtra("system", activeSystem.name))
                },
                onOpenRamFinder = {
                    if (raBridge.raHardcoreActive.get()) controller.showToast(getString(R.string.ra_hardcore_blocked_ram_finder))
                    else showRamFinderState.value = true
                },
                onOpenMultiplayer = { showMultiplayerState.value = true }, onOpenRaAccount = { showRaAccountState.value = true },
                onFdsFlipSide = if (activeSystem == ConsoleSystem.FDS) ({ controller.flipFdsSide(closePause = true) }) else null,
                onFdsEjectInsert = if (activeSystem == ConsoleSystem.FDS) ({ controller.ejectInsertFds(closePause = true) }) else null,
                onInsertCoin = if (activeSystem == ConsoleSystem.VS_SYSTEM || activeSystem == ConsoleSystem.PLAYCHOICE10) {
                    { controller.insertCoin(0, closePause = true) }
                } else null,
                onMicPulse = if (activeSystem == ConsoleSystem.FAMICOM) {
                    { inputBridge.pulseMic(); controller.setPaused(false) }
                } else null,
                pc10HintVisible = controller.pc10HintVisibleState.value,
                pc10HintInfo = controller.pc10HintInfoState.value,
                onTogglePc10Hint = { visible -> controller.togglePc10Hint(visible) },
                onConfigApplied = { controller.applyCoreConfig() }, onCheatsUpdated = { controller.applyCheats(it) },
                onApplySoftPatch = {
                    if (raBridge.raHardcoreActive.get()) {
                        controller.showToast(getString(R.string.ra_hardcore_blocked_patch))
                    } else {
                        StormFolderPickerLogic.safeLaunchSaf(patchPickerLauncher, arrayOf("*/*")) {
                            showTvPatchPickerState.value = true
                        }
                    }
                },
                onTakeScreenshot = { saveManager.captureScreenshot() },
                onOpenSettings = { startActivity(Intent(this@EmulatorActivity, SettingsActivity::class.java).putExtra("in_game", true)) },
                onReset = { raBridge.resetRaOnCoreReset(clearInCore = true); controller.setPaused(false) },
                onExit = { saveManager.flushSram(); saveManager.saveAutoStateOnExit(raBridge.raHardcoreActive.get()); finish() }, liveFrameBitmap = saveManager.livePauseFrameState.value,
            )
        }
        if (showMultiplayerState.value) {
            MultiplayerDialog(controller.nativeHandle, rom.displayTitle, { controller.applyCoreConfig() }, { showMultiplayerState.value = false })
        }
        if (showSkinPickerState.value) ConsoleSkinPickerDialog(activeSystem) { showSkinPickerState.value = false }
        if (showOverlayPickerState.value) {
            OverlayPickerDialog(
                initialSystem = activeSystem, liveFrameBitmap = saveManager.livePauseFrameState.value,
                onShaderChanged = { sys, path ->
                    if (sys == activeSystem) { NativeCore.nativeSetRetroArchShader(path); surfaceHost.requestVideoRender() }
                },
                onDismiss = { showOverlayPickerState.value = false },
            )
        }
        if (showRamFinderState.value) {
            val romKey = remember(rom) { RomRepository.getRomStorageKey(rom) }
            RamCheatFinderDialog(
                system = activeSystem,
                onResetSearch = { r, s -> controller.coreLock.withLock { if (controller.nativeHandle != 0L) NativeCore.nativeMemSearchReset(controller.nativeHandle, r, s) else 0 } },
                onFilterSearch = { op, t -> controller.coreLock.withLock { if (controller.nativeHandle != 0L) NativeCore.nativeMemSearchFilter(controller.nativeHandle, op, t) else 0 } },
                onFetchResults = {
                    controller.coreLock.withLock {
                        val h = controller.nativeHandle
                        if (h == 0L) emptyList() else {
                            val a = IntArray(64); val v = IntArray(64)
                            (0 until NativeCore.nativeMemSearchGetResults(h, a, v)).map { RamSearchHit(a[it], v[it]) }
                        }
                    }
                },
                onWriteValue = { r, off, v, s -> controller.coreLock.withLock { controller.nativeHandle != 0L && NativeCore.nativeWriteMemory(controller.nativeHandle, r, off, v, s) == 0 } },
                onAddAsCheat = { name, code ->
                    val next = NesPrefs.getCheatsForRom(romKey) + CheatItem(UUID.randomUUID().toString(), name, code, true)
                    NesPrefs.saveCheatsForRom(romKey, next); controller.applyCheats(next)
                },
                onDismiss = { showRamFinderState.value = false },
            )
        }
        if (showRaAccountState.value) {
            RetroAchievementsAccountDialog(
                onHardcoreChanged = { wantsHc ->
                    if (raBridge.raSessionState.value != null || RetroAchievementsClient.isLoggedIn()) raBridge.requestRaModeSwitch(wantsHc)
                    else { NesPrefs.setRaHardcore(wantsHc); if (wantsHc) NesPrefs.setRaRichPresence(true) }
                },
                onDismiss = { showRaAccountState.value = false; raBridge.refreshRaSessionAsync() },
            )
        }
        if (raBridge.showSwitchToHardcoreDialogState.value) {
            RaSwitchToHardcoreConfirmDialog(
                onConfirm = { raBridge.showSwitchToHardcoreDialogState.value = false; raBridge.executeSwitchToHardcore() },
                onDismiss = { raBridge.showSwitchToHardcoreDialogState.value = false; NesPrefs.setRaHardcore(false) },
            )
        }
        if (showTvPatchPickerState.value) {
            StormFolderPickerDialog(
                mode = StormPickerMode.FILE,
                allowedExtensions = setOf("ips", "ups", "bps"),
                onSelectUri = { uri -> saveManager.applySoftPatchFromUri(uri, keepOverlayBitmap = showOverlayPickerState.value) },
                onDismiss = { showTvPatchPickerState.value = false },
            )
        }
    }

    override fun onResume() {
        super.onResume(); supportActionBar?.hide()
        if (AppOrientationManager.isLocked()) AppOrientationManager.applyToActivity(this)
        AppThemeManager.applyImmersiveFullscreen(this)
        if (::inputBridge.isInitialized) {
            inputBridge.rebuildFastInputCache()
            inputBridge.refreshConnectedGamepadState()
        }
        if (::controller.isInitialized) controller.onResume()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            if (!isSoftwareKeyboardVisible(window?.decorView)) AppThemeManager.applyImmersiveFullscreen(this)
            surfaceMountReadyState.value = true
        }
    }

    override fun onPause() { super.onPause(); if (::controller.isInitialized) controller.onPause() }
    override fun onStop() { super.onStop(); if (::controller.isInitialized) controller.onStop() }
    override fun onDestroy() {
        if (::controller.isInitialized) controller.onDestroy()
        activityScope.cancel(); super.onDestroy()
    }

    override fun onSensorChanged(event: SensorEvent?) { if (::controller.isInitialized) controller.onSensorChanged(event) }
    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        return tvInputDispatcher.dispatchKeyEvent(event) { super.dispatchKeyEvent(it) }
    }
    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (isSoftwareKeyboardVisible(window?.decorView)) {
            return super.dispatchGenericMotionEvent(event)
        }
        val isMouse = (event.source and InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE ||
            (event.source and InputDevice.SOURCE_TOUCHPAD) == InputDevice.SOURCE_TOUCHPAD
        if (isMouse && ::controller.isInitialized && !controller.showPauseMenuState.value) {
            val secMask = MotionEvent.BUTTON_SECONDARY or MotionEvent.BUTTON_BACK
            val secNow = (event.buttonState and secMask) != 0
            val pressed = (event.actionMasked == MotionEvent.ACTION_BUTTON_PRESS &&
                (event.actionButton == MotionEvent.BUTTON_SECONDARY || event.actionButton == MotionEvent.BUTTON_BACK)) ||
                (event.actionMasked == MotionEvent.ACTION_DOWN && secNow && !prevGameplayRightMouseDown)
            prevGameplayRightMouseDown = secNow
            if (pressed) {
                controller.togglePauseMenu()
                return true
            }
        }
        if (::controller.isInitialized && ::inputBridge.isInitialized &&
            !controller.showPauseMenuState.value && !hasOpenOverlayModal() && inputBridge.onGenericMotionEvent(event)
        ) return true
        return tvInputDispatcher.dispatchGenericMotionEvent(event) { super.dispatchGenericMotionEvent(it) }
    }
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean =
        (if (::inputBridge.isInitialized) inputBridge.onKeyDown(keyCode, event) else null) ?: super.onKeyDown(keyCode, event)
    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean =
        (if (::inputBridge.isInitialized) inputBridge.onKeyUp(keyCode, event) else null) ?: super.onKeyUp(keyCode, event)
    override fun onGenericMotionEvent(event: MotionEvent?): Boolean =
        (::controller.isInitialized && !controller.showPauseMenuState.value && !hasOpenOverlayModal() &&
            ::inputBridge.isInitialized && inputBridge.onGenericMotionEvent(event)) || super.onGenericMotionEvent(event)
}
