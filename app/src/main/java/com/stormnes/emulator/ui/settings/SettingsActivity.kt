package com.stormnes.emulator.ui.settings

import android.content.Intent
import android.os.Bundle
import android.provider.DocumentsContract
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import com.stormnes.emulator.ui.common.isSoftwareKeyboardVisible
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.stormnes.emulator.R
import com.stormnes.emulator.data.NesPrefs
import com.stormnes.emulator.data.RomRepository
import com.stormnes.emulator.data.ShaderRepository
import com.stormnes.emulator.model.ConsoleSystem
import com.stormnes.emulator.model.GamepadAxisBinding
import com.stormnes.emulator.model.PhysicalAction
import com.stormnes.emulator.ui.common.ProvideStormTvMode
import com.stormnes.emulator.ui.common.StormFolderPickerDialog
import com.stormnes.emulator.ui.common.StormFolderPickerLogic
import com.stormnes.emulator.ui.common.StormPickerMode
import com.stormnes.emulator.ui.common.StormTvInputDispatcher
import com.stormnes.emulator.ui.common.StormTvMode
import com.stormnes.emulator.ui.emulator.overlay.LayoutEditorActivity
import com.stormnes.emulator.ui.emulator.skin.BezelRepository
import com.stormnes.emulator.ui.emulator.skin.SystemBezelStyle
import com.stormnes.emulator.ui.theme.AppThemeManager
import com.stormnes.emulator.ui.theme.StormWatermelonTheme
import com.stormnes.emulator.update.StormUpdateSession
import com.stormnes.emulator.utils.DirectoryPickerContract
import kotlinx.coroutines.launch
import ru.stormgames.nes.NativeCore
import java.io.File

private enum class SettingsTvPickerTarget { NONE, ROM_FOLDER, FDS_BIOS, SHADER_FILE, BEZEL_FILE }

class SettingsActivity : AppCompatActivity() {
    private lateinit var settingsViewModel: SettingsViewModel
    private val awaitingActionState = mutableStateOf<PhysicalAction?>(null)
    private val selectedInputPlayerState = mutableIntStateOf(0)
    private val axisBaselines = HashMap<Long, Float>()
    private var pendingShaderSystem: ConsoleSystem = ConsoleSystem.NES
    private var pendingBezelSystem: ConsoleSystem = ConsoleSystem.NES
    private val shaderRefreshTick = mutableIntStateOf(0)
    private val tvPickerTargetState = mutableStateOf(SettingsTvPickerTarget.NONE)
    private var activeFocusManager: FocusManager? = null
    private var cycleTabAction: ((Int) -> Unit)? = null

    private val tvInputDispatcher = StormTvInputDispatcher(
        focusManagerProvider = { activeFocusManager },
        isGameplayPassthrough = { awaitingActionState.value != null },
        onBack = {
            if (tvPickerTargetState.value != SettingsTvPickerTarget.NONE) {
                tvPickerTargetState.value = SettingsTvPickerTarget.NONE
                true
            } else {
                onBackPressedDispatcher.onBackPressed()
                true
            }
        },
        onPrevTab = { cycleTabAction?.invoke(-1); true },
        onNextTab = { cycleTabAction?.invoke(1); true },
    )

    private fun handleFdsBiosUri(uri: android.net.Uri) {
        settingsViewModel.importFdsBios(this, uri) { result ->
            result.onSuccess {
                Toast.makeText(
                    this@SettingsActivity,
                    getString(R.string.bios_import_success),
                    Toast.LENGTH_SHORT,
                ).show()
            }.onFailure { err ->
                val message = if (err is IllegalArgumentException) {
                    getString(R.string.bios_invalid_size)
                } else {
                    err.message?.takeIf { it.isNotBlank() } ?: getString(R.string.bios_invalid_size)
                }
                Toast.makeText(this@SettingsActivity, message, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun handleShaderImportUri(uri: android.net.Uri) {
        lifecycleScope.launch {
            val docName = runCatching { DocumentFile.fromSingleUri(this@SettingsActivity, uri)?.name }.getOrNull()
                ?: uri.lastPathSegment
            val imported = ShaderRepository.importCustomShader(this@SettingsActivity, uri, docName)
            if (imported != null) {
                NesPrefs.updateOverlayProfile(pendingShaderSystem) { it.copy(retroArchShaderPath = imported.path) }
                val playable = ShaderRepository.resolvePlayableSlangpPath(this@SettingsActivity, imported.path)
                runCatching { NativeCore.nativeSetRetroArchShader(playable) }
                shaderRefreshTick.intValue++
                Toast.makeText(this@SettingsActivity, "${pendingShaderSystem.label}: ${imported.name}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun handleBezelImportUri(uri: android.net.Uri) {
        val targetSys = pendingBezelSystem
        lifecycleScope.launch {
            val savedPath = BezelRepository.importCustomBezel(this@SettingsActivity, uri, targetSys)
            if (savedPath != null) {
                NesPrefs.updateOverlayProfile(targetSys) {
                    it.copy(bezelStyle = SystemBezelStyle.CUSTOM.key, customBezelPath = savedPath)
                }
                Toast.makeText(this@SettingsActivity, "${targetSys.label}: ${getString(R.string.bezel_style_custom)}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun handleAddRomFolderUri(uri: android.net.Uri) {
        DirectoryPickerContract.takePersistableUriPermissionSafe(contentResolver, uri)
        NesPrefs.addRomFolder(uri.toString())
        lifecycleScope.launch { RomRepository.scanFolders(this@SettingsActivity) }
        Toast.makeText(this, getString(R.string.add_rom_folder), Toast.LENGTH_SHORT).show()
    }

    private fun exportBackupFallbackLocally() {
        runCatching {
            val outDir = getExternalFilesDir(null) ?: filesDir
            val outFile = File(outDir, "storm_nes_backup.json")
            outFile.writeText(NesPrefs.exportAllPrefsJson())
            Toast.makeText(this, "${getString(R.string.export_backup)}: ${outFile.absolutePath}", Toast.LENGTH_LONG).show()
        }.onFailure {
            Toast.makeText(this, getString(R.string.tv_picker_no_saf), Toast.LENGTH_SHORT).show()
        }
    }

    private val treeIntentPicker = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val uri = res.data?.data
        if (res.resultCode == RESULT_OK && uri != null) {
            handleAddRomFolderUri(uri)
        }
    }

    private val fdsBiosPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) handleFdsBiosUri(uri)
    }

    private val shaderImportPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) handleShaderImportUri(uri)
    }

    private val bezelImportPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) handleBezelImportUri(uri)
    }

    private val backupExportPicker = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            runCatching {
                contentResolver.openOutputStream(uri)?.use { it.write(NesPrefs.exportAllPrefsJson().toByteArray()) }
                Toast.makeText(this, getString(R.string.export_backup), Toast.LENGTH_SHORT).show()
            }
        }
    }

    private val romFolderPicker = registerForActivityResult(DirectoryPickerContract()) { uri ->
        if (uri != null) handleAddRomFolderUri(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        supportActionBar?.hide()
        AppThemeManager.applyEdgeToEdgeTheme(this)
        AppThemeManager.applyImmersiveFullscreen(this)

        settingsViewModel = ViewModelProvider(this)[SettingsViewModel::class.java]
        settingsViewModel.syncConfigFromPrefs()
        settingsViewModel.refreshBiosStatus(this)

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    if (awaitingActionState.value != null) {
                        axisBaselines.clear()
                        awaitingActionState.value = null
                    } else {
                        isEnabled = false
                        onBackPressedDispatcher.onBackPressed()
                    }
                }
            },
        )

        val launchedInGame = intent.getBooleanExtra("in_game", false) || intent.getBooleanExtra("extra_in_game", false)

        setContent {
            ProvideStormTvMode {
                StormWatermelonTheme {
                    val fm = LocalFocusManager.current
                    SideEffect { activeFocusManager = fm }
                    val cfg by settingsViewModel.config.collectAsState()
                    val fdsBiosStatus by settingsViewModel.fdsBiosStatus.collectAsState()

                    SettingsScreen(
                        cfg = cfg,
                        fdsBiosStatus = fdsBiosStatus,
                        onUpdateConfig = settingsViewModel::updateConfig,
                        onSyncConfig = settingsViewModel::syncConfigFromPrefs,
                        onResetFdsBios = {
                            settingsViewModel.resetFdsBios(this@SettingsActivity) {
                                Toast.makeText(this@SettingsActivity, getString(R.string.bios_reset_success), Toast.LENGTH_SHORT).show()
                            }
                        },
                        awaitingAction = awaitingActionState.value,
                        selectedInputPlayer = selectedInputPlayerState.intValue,
                        onSelectInputPlayer = { player -> selectedInputPlayerState.intValue = player.coerceIn(0, 3) },
                        shaderTick = shaderRefreshTick.intValue,
                        launchedInGame = launchedInGame,
                        onRegisterTabCycler = { cycler -> cycleTabAction = cycler },
                        onReturnToGame = {
                            setResult(RESULT_OK, Intent().putExtra("return_direct_to_game", true))
                            finish()
                        },
                        onCloseActivity = { finish() },
                        onPickFdsBios = {
                            if (StormTvMode.isTv(this@SettingsActivity)) {
                                tvPickerTargetState.value = SettingsTvPickerTarget.FDS_BIOS
                            } else {
                                StormFolderPickerLogic.safeLaunchSaf(fdsBiosPicker, arrayOf("*/*")) {
                                    tvPickerTargetState.value = SettingsTvPickerTarget.FDS_BIOS
                                }
                            }
                        },
                        onImportShader = { sys ->
                            pendingShaderSystem = sys
                            if (StormTvMode.isTv(this@SettingsActivity)) {
                                tvPickerTargetState.value = SettingsTvPickerTarget.SHADER_FILE
                            } else {
                                StormFolderPickerLogic.safeLaunchSaf(shaderImportPicker, arrayOf("*/*")) {
                                    tvPickerTargetState.value = SettingsTvPickerTarget.SHADER_FILE
                                }
                            }
                        },
                        onImportBezel = { sys ->
                            pendingBezelSystem = sys
                            if (StormTvMode.isTv(this@SettingsActivity)) {
                                tvPickerTargetState.value = SettingsTvPickerTarget.BEZEL_FILE
                            } else {
                                StormFolderPickerLogic.safeLaunchSaf(bezelImportPicker, arrayOf("image/*")) {
                                    tvPickerTargetState.value = SettingsTvPickerTarget.BEZEL_FILE
                                }
                            }
                        },
                        onOpenLayoutEditor = { sys ->
                            startActivity(Intent(this@SettingsActivity, LayoutEditorActivity::class.java).apply { putExtra("system", sys.name) })
                        },
                        onStartBindKey = { action ->
                            axisBaselines.clear()
                            awaitingActionState.value = action
                        },
                        onCancelBindKey = {
                            axisBaselines.clear()
                            awaitingActionState.value = null
                        },
                        onExportBackup = {
                            StormFolderPickerLogic.safeLaunchSaf(backupExportPicker, "storm_nes_backup.json") {
                                exportBackupFallbackLocally()
                            }
                        },
                        onAddRomFolder = { initialUri ->
                            if (StormTvMode.isTv(this@SettingsActivity)) {
                                tvPickerTargetState.value = SettingsTvPickerTarget.ROM_FOLDER
                            } else {
                                val matchingVol = if (initialUri == null) null else com.stormnes.emulator.utils.RemovableStorageHelper.listStorageVolumes(this@SettingsActivity).firstOrNull { it.rootTreeUri == initialUri }
                                val fallbackTreeIntent = matchingVol?.openTreeIntent
                                val resolvedInitial = initialUri ?: DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:GAMES")
                                StormFolderPickerLogic.safeLaunchSaf(romFolderPicker, resolvedInitial) {
                                    if (fallbackTreeIntent != null && runCatching { treeIntentPicker.launch(fallbackTreeIntent) }.isSuccess) {
                                        // launched via volume tree intent fallback
                                    } else {
                                        tvPickerTargetState.value = SettingsTvPickerTarget.ROM_FOLDER
                                    }
                                }
                            }
                        },
                    )

                    when (tvPickerTargetState.value) {
                        SettingsTvPickerTarget.ROM_FOLDER -> StormFolderPickerDialog(
                            mode = StormPickerMode.FOLDER,
                            onSelectUri = ::handleAddRomFolderUri,
                            onOpenSystemPicker = {
                                val initialUri = DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:GAMES")
                                StormFolderPickerLogic.safeLaunchSaf(romFolderPicker, initialUri) {
                                    Toast.makeText(this@SettingsActivity, getString(R.string.tv_picker_no_saf), Toast.LENGTH_SHORT).show()
                                }
                            },
                            onDismiss = { tvPickerTargetState.value = SettingsTvPickerTarget.NONE },
                        )
                        SettingsTvPickerTarget.FDS_BIOS -> StormFolderPickerDialog(
                            mode = StormPickerMode.FILE,
                            allowedExtensions = setOf("rom", "bin", "nes", "zip"),
                            onSelectUri = ::handleFdsBiosUri,
                            onDismiss = { tvPickerTargetState.value = SettingsTvPickerTarget.NONE },
                        )
                        SettingsTvPickerTarget.SHADER_FILE -> StormFolderPickerDialog(
                            mode = StormPickerMode.FILE,
                            allowedExtensions = setOf("slangp", "slang", "glslp", "glsl", "zip"),
                            onSelectUri = ::handleShaderImportUri,
                            onDismiss = { tvPickerTargetState.value = SettingsTvPickerTarget.NONE },
                        )
                        SettingsTvPickerTarget.BEZEL_FILE -> StormFolderPickerDialog(
                            mode = StormPickerMode.FILE,
                            allowedExtensions = setOf("png", "webp", "jpg", "jpeg"),
                            onSelectUri = ::handleBezelImportUri,
                            onDismiss = { tvPickerTargetState.value = SettingsTvPickerTarget.NONE },
                        )
                        SettingsTvPickerTarget.NONE -> {}
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        supportActionBar?.hide()
        AppThemeManager.applyImmersiveFullscreen(this)
        StormUpdateSession.retryPendingInstallIfPermitted(this)
        settingsViewModel.syncConfigFromPrefs()
        settingsViewModel.refreshBiosStatus(this)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) if (!isSoftwareKeyboardVisible(window?.decorView)) AppThemeManager.applyImmersiveFullscreen(this)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (isSoftwareKeyboardVisible(window?.decorView) && event.keyCode != KeyEvent.KEYCODE_BUTTON_B) {
            return super.dispatchKeyEvent(event)
        }
        return tvInputDispatcher.dispatchKeyEvent(event) { super.dispatchKeyEvent(it) }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        val action = awaitingActionState.value ?: return super.onKeyDown(keyCode, event)
        if (isReservedSystemKey(keyCode)) {
            return super.onKeyDown(keyCode, event)
        }
        NesPrefs.setPlayerKeyCodeForAction(selectedInputPlayerState.intValue, action, keyCode)
        axisBaselines.clear()
        awaitingActionState.value = null
        val cleanKey = KeyEvent.keyCodeToString(keyCode).replace("KEYCODE_", "").replace("BUTTON_", "").replace("_", " ")
        Toast.makeText(this, "${selectedInputPlayerState.intValue + 1}P ${getString(actionLabelRes(action))}: $cleanKey", Toast.LENGTH_SHORT).show()
        return true
    }

    private fun isReservedSystemKey(keyCode: Int): Boolean = when (keyCode) {
        KeyEvent.KEYCODE_UNKNOWN,
        KeyEvent.KEYCODE_BACK,
        KeyEvent.KEYCODE_HOME,
        KeyEvent.KEYCODE_POWER,
        KeyEvent.KEYCODE_VOLUME_UP,
        KeyEvent.KEYCODE_VOLUME_DOWN,
        KeyEvent.KEYCODE_VOLUME_MUTE,
        KeyEvent.KEYCODE_APP_SWITCH,
        KeyEvent.KEYCODE_CAMERA,
        KeyEvent.KEYCODE_CALL,
        KeyEvent.KEYCODE_ENDCALL,
        -> true
        else -> false
    }

    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
        if (isSoftwareKeyboardVisible(window?.decorView)) {
            return super.dispatchGenericMotionEvent(ev)
        }
        val action = awaitingActionState.value
        val isGamepadOrJoystick = (ev.source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
            (ev.source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
        if (action != null && isGamepadOrJoystick && ev.actionMasked == MotionEvent.ACTION_MOVE) {
            val candidateAxes = intArrayOf(
                MotionEvent.AXIS_Z,
                MotionEvent.AXIS_RZ,
                MotionEvent.AXIS_RX,
                MotionEvent.AXIS_RY,
                MotionEvent.AXIS_X,
                MotionEvent.AXIS_Y,
                MotionEvent.AXIS_HAT_X,
                MotionEvent.AXIS_HAT_Y,
                MotionEvent.AXIS_LTRIGGER,
                MotionEvent.AXIS_RTRIGGER,
                MotionEvent.AXIS_BRAKE,
                MotionEvent.AXIS_GAS,
            )
            val dev = ev.device
            for (axis in candidateAxes) {
                val value = ev.getAxisValue(axis)
                val key = (ev.deviceId.toLong() shl 32) or (axis.toLong() and 0xFFFFFFFFL)
                val baseline = axisBaselines.getOrPut(key) {
                    val rangeMin = dev?.getMotionRange(axis, ev.source)?.min ?: 0.0f
                    GamepadAxisBinding.computeCaptureBaseline(axis, value, rangeMin)
                }
                val encoded = GamepadAxisBinding.resolveCapturedAxis(axis, value, baseline)
                if (encoded != null) {
                    NesPrefs.setPlayerKeyCodeForAction(selectedInputPlayerState.intValue, action, encoded)
                    axisBaselines.clear()
                    awaitingActionState.value = null
                    Toast.makeText(
                        this,
                        "${selectedInputPlayerState.intValue + 1}P ${getString(actionLabelRes(action))}: ${GamepadAxisBinding.label(encoded)}",
                        Toast.LENGTH_SHORT,
                    ).show()
                    return true
                }
            }
        }
        return tvInputDispatcher.dispatchGenericMotionEvent(ev) { super.dispatchGenericMotionEvent(it) }
    }
}
