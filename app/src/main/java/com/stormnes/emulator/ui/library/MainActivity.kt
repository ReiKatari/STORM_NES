package com.stormnes.emulator.ui.library

import com.stormnes.emulator.data.RomDeleteStatus
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.content.ActivityNotFoundException
import android.provider.Settings
import android.view.KeyEvent
import android.view.MotionEvent
import com.stormnes.emulator.ui.common.isSoftwareKeyboardVisible
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Save
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.stormnes.emulator.R
import com.stormnes.emulator.data.BoxArtRepository
import com.stormnes.emulator.data.NesPrefs
import com.stormnes.emulator.data.RaGameSession
import com.stormnes.emulator.data.RetroAchievementsClient
import com.stormnes.emulator.data.RomRepository
import com.stormnes.emulator.data.RomSaveFileManager
import com.stormnes.emulator.data.ShaderRepository
import com.stormnes.emulator.model.RomEntry
import com.stormnes.emulator.model.RomFilter
import com.stormnes.emulator.sgw.SgwCatalogRepository
import com.stormnes.emulator.ui.common.LocalIsTvMode
import com.stormnes.emulator.ui.common.ProvideStormTvMode
import com.stormnes.emulator.ui.common.StormDsCompactConfirmDialog
import com.stormnes.emulator.ui.common.StormFolderPickerDialog
import com.stormnes.emulator.ui.common.StormFolderPickerLogic
import com.stormnes.emulator.ui.common.StormPickerMode
import com.stormnes.emulator.ui.common.StormTvInputDispatcher
import com.stormnes.emulator.ui.common.StormTvMode
import com.stormnes.emulator.ui.emulator.EmulatorActivity
import com.stormnes.emulator.ui.emulator.MultiplayerHubOverlay
import com.stormnes.emulator.ui.ra.GameAchievementsDialog
import com.stormnes.emulator.ui.ra.RetroAchievementsAccountDialog
import com.stormnes.emulator.ui.romdetails.RomDetailsActivity
import com.stormnes.emulator.ui.settings.SettingsActivity
import com.stormnes.emulator.ui.sgw.SgwStoreTab
import com.stormnes.emulator.ui.sgw.StormGamesWorldActivity
import com.stormnes.emulator.ui.theme.AppThemeManager
import com.stormnes.emulator.ui.theme.StormWatermelonTheme
import com.stormnes.emulator.ui.theme.watermelon
import com.stormnes.emulator.update.DualMirrorUpdateBundle
import com.stormnes.emulator.update.StormUpdateDialog
import com.stormnes.emulator.update.StormUpdateInfoDialog
import com.stormnes.emulator.update.StormUpdateInfoMode
import com.stormnes.emulator.update.StormUpdateMirrorClient
import com.stormnes.emulator.update.StormUpdateProgressDialog
import com.stormnes.emulator.update.StormUpdateSession
import com.stormnes.emulator.update.UpdateCheckResult
import com.stormnes.emulator.update.UpdateDownloadState
import com.stormnes.emulator.utils.DirectoryPickerContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import ru.stormgames.nes.NativeCore
import com.stormnes.emulator.data.StormUserStorage

class MainActivity : AppCompatActivity() {
    private val json = Json { encodeDefaults = true }
    private lateinit var libraryViewModel: LibraryViewModel

    private val latestUpdateState = mutableStateOf<DualMirrorUpdateBundle?>(null)
    private val showUpdateDialogState = mutableStateOf(false)
    private val activeProgressVersionState = mutableStateOf<String?>(null)
    private val updateInfoDialogState = mutableStateOf<Pair<StormUpdateInfoMode, String?>?>(null)
    private val showRaAccountDialogState = mutableStateOf(false)
    private val raGameDialogRomState = mutableStateOf<RomEntry?>(null)
    private val raGameSessionState = mutableStateOf<RaGameSession?>(null)
    private val raGameLoadingState = mutableStateOf(false)

    private var pendingPatchRom: RomEntry? = null
    private var pendingCoverRom: RomEntry? = null
    private var pendingImportSaveTargetRom: RomEntry? = null
    private val pendingImportSaveConfirmState = mutableStateOf<Pair<RomEntry, Uri>?>(null)
    private val showMultiplayerHubState = mutableStateOf(false)
    private val tvPickerModeState = mutableStateOf<Pair<StormPickerMode, String?>?>(null)
    private val topToastState = mutableStateOf<String?>(null)
    private lateinit var cloudLaunchController: SgwCloudLaunchController
    private var activeFocusManager: FocusManager? = null
    private var cycleFocusBlockAction: ((Int) -> Boolean)? = null

    private val libraryFilterOrder = listOf(
        RomFilter.ALL, RomFilter.FAVORITES, RomFilter.RECENTLY_PLAYED, RomFilter.UNPLAYED,
        RomFilter.HAS_SAVES, RomFilter.NES, RomFilter.FAMICOM, RomFilter.FDS,
        RomFilter.DENDY, RomFilter.VS_SYSTEM, RomFilter.PLAYCHOICE10, RomFilter.NESMAKER,
        RomFilter.RUS_TRANSLATIONS, RomFilter.RETRO_ACHIEVEMENTS,
    )

    private val tvInputDispatcher = StormTvInputDispatcher(
        focusManagerProvider = { activeFocusManager },
        onBack = {
            when {
                ::cloudLaunchController.isInitialized && cloudLaunchController.streamState.value != null -> { cloudLaunchController.cancel(); true }
                tvPickerModeState.value != null -> { tvPickerModeState.value = null; true }
                showMultiplayerHubState.value -> { showMultiplayerHubState.value = false; true }
                pendingImportSaveConfirmState.value != null -> { pendingImportSaveConfirmState.value = null; true }
                showRaAccountDialogState.value -> { showRaAccountDialogState.value = false; true }
                raGameDialogRomState.value != null -> { raGameDialogRomState.value = null; true }
                showUpdateDialogState.value -> { showUpdateDialogState.value = false; true }
                updateInfoDialogState.value != null -> { updateInfoDialogState.value = null; true }
                else -> false
            }
        },
        onMenu = {
            startActivity(Intent(this, SettingsActivity::class.java))
            true
        },
        onPrevTab = { cycleFocusBlockAction?.invoke(-1) ?: run { cycleLibraryFilter(-1); true } },
        onNextTab = { cycleFocusBlockAction?.invoke(1) ?: run { cycleLibraryFilter(1); true } },
    )

    private fun cycleLibraryFilter(delta: Int) {
        val cur = libraryViewModel.uiState.value.filter
        val idx = libraryFilterOrder.indexOf(cur).let { if (it < 0) 0 else it }
        val next = libraryFilterOrder[(idx + delta + libraryFilterOrder.size) % libraryFilterOrder.size]
        libraryViewModel.setFilter(next)
    }

    private val treeIntentPicker = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val uri = res.data?.data
        if (res.resultCode == RESULT_OK && uri != null) {
            DirectoryPickerContract.takePersistableUriPermissionSafe(contentResolver, uri)
            NesPrefs.addRomFolder(uri.toString())
            libraryViewModel.rescanLibrary(this, forceRescan = true)
        }
    }

    private fun launchFolderPickerSafe(initialUri: Uri?, initialPath: String? = null, openTreeIntent: Intent? = null) {
        if (StormTvMode.isTv(this)) {
            tvPickerModeState.value = StormPickerMode.FOLDER to initialPath
            return
        }
        if (initialUri == null && openTreeIntent != null) {
            val launched = runCatching { treeIntentPicker.launch(openTreeIntent) }.isSuccess
            if (launched) return
        }
        StormFolderPickerLogic.safeLaunchSaf(folderPicker, initialUri) {
            tvPickerModeState.value = StormPickerMode.FOLDER to initialPath
        }
    }

    private fun launchSingleRomPickerSafe() {
        if (StormTvMode.isTv(this)) {
            tvPickerModeState.value = StormPickerMode.FILE to null
            return
        }
        StormFolderPickerLogic.safeLaunchSaf(singleFilePicker, arrayOf("*/*")) {
            tvPickerModeState.value = StormPickerMode.FILE to null
        }
    }

    private val folderPicker = registerForActivityResult(DirectoryPickerContract()) { uri ->
        if (uri != null) {
            DirectoryPickerContract.takePersistableUriPermissionSafe(contentResolver, uri)
            NesPrefs.addRomFolder(uri.toString())
            libraryViewModel.rescanLibrary(this)
        }
    }

    private val singleFilePicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) openRomFromUri(uri)
    }

    private val patchPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val rom = pendingPatchRom ?: return@registerForActivityResult
        pendingPatchRom = null
        if (uri != null) {
            DirectoryPickerContract.takePersistableUriPermissionSafe(contentResolver, uri)
            libraryViewModel.linkSoftPatch(rom, uri)
            Toast.makeText(this, getString(R.string.toast_patch_linked), Toast.LENGTH_SHORT).show()
        }
    }

    private val coverPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val rom = pendingCoverRom ?: return@registerForActivityResult
        pendingCoverRom = null
        if (uri != null) {
            libraryViewModel.saveCustomCover(this, rom, uri) { success ->
                val msg = if (success) R.string.custom_cover_updated else R.string.custom_cover_error
                Toast.makeText(this, getString(msg), Toast.LENGTH_SHORT).show()
            }
        }
    }

    private val saveImportPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val rom = pendingImportSaveTargetRom ?: return@registerForActivityResult
        pendingImportSaveTargetRom = null
        if (uri != null) pendingImportSaveConfirmState.value = rom to uri
    }

    private val showStoragePermissionDialogState = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        supportActionBar?.hide()
        AppThemeManager.applyEdgeToEdgeTheme(this)

        libraryViewModel = ViewModelProvider(this)[LibraryViewModel::class.java]
        libraryViewModel.initialize(this)
        cloudLaunchController = SgwCloudLaunchController(this, lifecycleScope, json)

        checkAndRequestStoragePermission()
        lifecycleScope.launch(Dispatchers.IO) {
            ShaderRepository.ensureExtractedAsync(this@MainActivity)
        }

        setContent {
            ProvideStormTvMode {
                StormWatermelonTheme {
                    val fm = LocalFocusManager.current
                    SideEffect { activeFocusManager = fm }
                    val uiState by libraryViewModel.uiState.collectAsState()
                    val coreCfg = NesPrefs.coreConfigState.value
                    var showMultiplayerHub by showMultiplayerHubState
                    val showStoragePrompt by showStoragePermissionDialogState
                    if (showStoragePrompt) {
                        val markPrompted = {
                            getSharedPreferences("storm_storage_prefs", MODE_PRIVATE)
                                .edit().putBoolean("storage_all_files_prompted", true).commit()
                            showStoragePermissionDialogState.value = false
                        }
                        StoragePermissionPromptDialog(
                            onAllow = { showStoragePermissionDialogState.value = false; launchAllFilesAccessSettings() },
                            onLater = { markPrompted() },
                        )
                    }

                val sgwSnapshot by SgwCatalogRepository.snapshot.collectAsState()
                val sgwUpdatesMap = remember(sgwSnapshot.updates, coreCfg.autoCheckGameUpdates) {
                    if (coreCfg.autoCheckGameUpdates) {
                        sgwSnapshot.updates.associateBy { it.localRom.uriString }
                    } else {
                        emptyMap()
                    }
                }

                LaunchedEffect(coreCfg.romDisplayNameMode) {
                    libraryViewModel.refreshDerivedForDisplayMode()
                }

                val coverCacheGen = NesPrefs.coverCacheGenState.value
                LaunchedEffect(uiState.roms, coreCfg.showLibretroCovers, coreCfg.showRaCovers, coverCacheGen) {
                    libraryViewModel.refreshCovers(
                        context = this@MainActivity,
                        useLibretro = coreCfg.showLibretroCovers,
                        useRa = coreCfg.showRaCovers,
                        coverCacheGen = coverCacheGen,
                    )
                }

                LaunchedEffect(uiState.roms, uiState.continuePlayingRoms) {
                    libraryViewModel.refreshSavesIndex(this@MainActivity)
                }

                LaunchedEffect(uiState.roms, coreCfg.showRaBadge, uiState.filter) {
                    libraryViewModel.verifyRaBadgesIfNeeded(coreCfg.showRaBadge)
                }

                RomBrowserScreen(
                    onRegisterFocusBlockCycler = { cycleFocusBlockAction = it },
                    roms = uiState.filteredRoms,
                    continuePlayingRoms = uiState.continuePlayingRoms,
                    quickResumeHasSave = uiState.quickResumeHasSave,
                    quickResumeSaveTimestampMs = uiState.quickResumeSaveTimestampMs,
                    boxArtMap = uiState.boxArtMap,
                    installedMetaByUri = uiState.installedMetaByUri,
                    confirmedRaHashes = uiState.confirmedRaHashes,
                    gameUpdatesMap = sgwUpdatesMap,
                    filter = uiState.filter,
                    modFilter = uiState.modFilter,
                    availableModOptions = uiState.availableModOptions,
                    totalModRomsCount = uiState.totalModRomsCount,
                    sortMode = uiState.sortMode,
                    sortAscending = uiState.sortAscending,
                    viewMode = uiState.viewMode,
                    searchQuery = uiState.searchQuery,
                    isScanning = uiState.isScanning,
                    hasUpdateAvailable = latestUpdateState.value != null,
                    onSearchQueryChange = libraryViewModel::setSearchQuery,
                    onFilterChange = libraryViewModel::setFilter,
                    onModFilterChange = libraryViewModel::toggleModFilter,
                    onSortChange = libraryViewModel::toggleSort,
                    onToggleViewMode = libraryViewModel::toggleViewMode,
                    onOpenCatalog = { openUpdates -> openStormGamesWorld(openUpdates = openUpdates) },
                    onUpdateRomFromSgw = { cand ->
                        openStormGamesWorld(openUpdates = true, highlightRomUri = cand.localRom.uriString)
                    },
                    onAddFolder = { launchFolderPickerSafe(null) },
                    storageVolumes = uiState.storageVolumes,
                    onPickStorageVolume = { vol -> launchFolderPickerSafe(vol.rootTreeUri, vol.path, vol.openTreeIntent) },
                    onOpenSingleFile = { launchSingleRomPickerSafe() },
                    onRefresh = { libraryViewModel.rescanLibrary(this@MainActivity, forceRescan = true) },
                    onCheckUpdates = { runManualUpdateCheck() },
                    onOpenSettings = { startActivity(Intent(this@MainActivity, SettingsActivity::class.java)) },
                    onOpenUpdateDialog = {
                        val st = StormUpdateSession.state.value
                        if (st is UpdateDownloadState.Downloading || st is UpdateDownloadState.Ready) {
                            StormUpdateSession.showForeground()
                        } else {
                            showUpdateDialogState.value = true
                        }
                    },
                    onLaunchRom = { launchRom(it) },
                    onOpenRomDetails = { rom -> startActivity(RomDetailsActivity.createIntent(this@MainActivity, rom)) },
                    onToggleFavorite = libraryViewModel::toggleFavorite,
                    onSendSaveFile = { rom -> RomSaveFileManager.shareSaveFile(this@MainActivity, rom) },
                    onImportSaveFile = { rom ->
                        pendingImportSaveTargetRom = rom
                        StormFolderPickerLogic.safeLaunchSaf(saveImportPicker, arrayOf("*/*")) {
                            Toast.makeText(this@MainActivity, getString(R.string.tv_picker_no_saf), Toast.LENGTH_SHORT).show()
                        }
                    },
                    onPickCustomCover = { rom ->
                        pendingCoverRom = rom
                        StormFolderPickerLogic.safeLaunchSaf(coverPicker, arrayOf("image/*")) {
                            Toast.makeText(this@MainActivity, getString(R.string.tv_picker_no_saf), Toast.LENGTH_SHORT).show()
                        }
                    },
                    onClearCustomCover = { rom ->
                        libraryViewModel.clearCustomCover(this@MainActivity, rom) { removed ->
                            if (removed) {
                                Toast.makeText(this@MainActivity, getString(R.string.custom_cover_removed), Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    onDeleteRom = { rom ->
                        libraryViewModel.deleteLocalRom(this@MainActivity, rom) { res ->
                            val msg = when (res.status) {
                                RomDeleteStatus.DELETED -> getString(R.string.toast_game_deleted_fmt, resolveDisplayTitle(rom))
                                RomDeleteStatus.NO_WRITE_PERMISSION -> getString(R.string.err_delete_no_write_permission)
                                RomDeleteStatus.BLOCKED_CLOUD -> getString(R.string.err_delete_cloud_blocked)
                                RomDeleteStatus.FAILED -> res.errorMessage ?: getString(R.string.err_delete_failed)
                            }
                            showTopCenterToast(this@MainActivity, msg, topToastState)
                        }
                    },
                    topToastMessage = topToastState.value,
                    onDismissTopToast = { topToastState.value = null },
                    hasCustomCover = { rom -> BoxArtRepository.hasCustomCover(this@MainActivity, rom) },
                    onOpenMultiplayer = { showMultiplayerHub = true },
                    hasNearbyRooms = uiState.hasNearbyRooms,
                )

                if (showMultiplayerHub) {
                    MultiplayerHubOverlay(onDismiss = { showMultiplayerHub = false })
                }

                cloudLaunchController.streamState.value?.let { st ->
                    SgwStreamLaunchDialog(
                        title = resolveDisplayTitle(st.rom),
                        downloadedBytes = st.downloadedBytes,
                        totalBytes = st.totalBytes,
                        onCancel = { cloudLaunchController.cancel() },
                    )
                }

                pendingImportSaveConfirmState.value?.let { (targetRom, importUri) ->
                    val colors = watermelon
                    val title = targetRom.formattedTitle(coreCfg.romDisplayNameMode == 1)
                    StormDsCompactConfirmDialog(
                        onDismiss = { pendingImportSaveConfirmState.value = null },
                        onConfirm = {
                            pendingImportSaveConfirmState.value = null
                            lifecycleScope.launch {
                                val res = RomSaveFileManager.validateAndImportSaveFile(this@MainActivity, targetRom, importUri)
                                val msgRes = when (res) {
                                    RomSaveFileManager.ImportResult.SUCCESS -> {
                                        libraryViewModel.markRomHasSave(targetRom.uriString)
                                        R.string.rom_save_file_import_success
                                    }
                                    RomSaveFileManager.ImportResult.INVALID_FILE -> R.string.rom_save_file_import_invalid
                                    RomSaveFileManager.ImportResult.FAILED -> R.string.rom_save_file_import_failed
                                }
                                Toast.makeText(this@MainActivity, getString(msgRes), Toast.LENGTH_SHORT).show()
                            }
                        },
                        title = stringResource(R.string.rom_save_file_import_title),
                        subtitle = title,
                        message = stringResource(R.string.rom_save_file_import_message, title),
                        icon = Icons.Filled.Save,
                        iconTint = colors.red,
                        cancelLabel = stringResource(R.string.cancel),
                        confirmLabel = stringResource(R.string.ok),
                        confirmColor = colors.red,
                    )
                }

                if (showRaAccountDialogState.value) {
                    RetroAchievementsAccountDialog(onDismiss = { showRaAccountDialogState.value = false })
                }

                raGameDialogRomState.value?.let { rom ->
                    GameAchievementsDialog(
                        gameTitleFallback = rom.displayTitle,
                        session = raGameSessionState.value,
                        isLoading = raGameLoadingState.value,
                        onOpenLogin = {
                            raGameDialogRomState.value = null
                            showRaAccountDialogState.value = true
                        },
                        onDismiss = { raGameDialogRomState.value = null },
                    )
                }

                val sessionDownloadState by StormUpdateSession.state.collectAsState()
                val sessionBackgrounded by StormUpdateSession.isBackgrounded.collectAsState()
                val updateRes = latestUpdateState.value
                val showProgModal = activeProgressVersionState.value != null &&
                    !sessionBackgrounded &&
                    sessionDownloadState !is UpdateDownloadState.Idle

                if (showProgModal) {
                    StormUpdateProgressDialog(
                        version = activeProgressVersionState.value ?: updateRes?.primary?.version.orEmpty(),
                        downloadState = sessionDownloadState,
                        onMoveToBackground = { StormUpdateSession.moveToBackground() },
                        onCancelDownload = {
                            StormUpdateSession.cancelDownload()
                            activeProgressVersionState.value = null
                        },
                        onInstallApk = { apk ->
                            StormUpdateMirrorClient.installApkWithPermissionCheck(this@MainActivity, apk)
                        },
                    )
                } else if (showUpdateDialogState.value && updateRes != null) {
                    StormUpdateDialog(
                        release = updateRes.primary,
                        stormRelease = updateRes.stormRelease,
                        githubRelease = updateRes.githubRelease,
                        preferredSource = NesPrefs.coreConfigState.value.updateSourcePref,
                        downloadState = sessionDownloadState,
                        onStartDownload = { selectedRel ->
                            activeProgressVersionState.value = selectedRel.version
                            showUpdateDialogState.value = false
                            StormUpdateSession.startDownload(this@MainActivity, updateRes, selectedRel)
                        },
                        onInstallApk = { apk ->
                            StormUpdateMirrorClient.installApkWithPermissionCheck(this@MainActivity, apk)
                        },
                        onSkipVersion = {
                            NesPrefs.setSkippedUpdateVersion(updateRes.primary.version)
                            showUpdateDialogState.value = false
                        },
                        onDismiss = { showUpdateDialogState.value = false },
                    )
                }

                updateInfoDialogState.value?.let { (infoMode, infoMsg) ->
                    StormUpdateInfoDialog(
                        mode = infoMode,
                        message = infoMsg,
                        onRetry = if (infoMode == StormUpdateInfoMode.ERROR) {
                            { runManualUpdateCheck() }
                        } else null,
                        onDismiss = { updateInfoDialogState.value = null },
                    )
                }

                tvPickerModeState.value?.let { (pickerMode, initialPath) ->
                    val isFolder = pickerMode == StormPickerMode.FOLDER
                    StormFolderPickerDialog(
                        mode = pickerMode,
                        allowedExtensions = if (isFolder) emptySet() else setOf("nes", "fds", "unif", "unf", "dendy", "zip", "7z"),
                        initialPath = initialPath,
                        onSelectUri = { uri ->
                            if (isFolder) {
                                NesPrefs.addRomFolder(uri.toString())
                                libraryViewModel.rescanLibrary(this@MainActivity)
                            } else {
                                openRomFromUri(uri)
                            }
                        },
                        onOpenSystemPicker = {
                            if (isFolder) {
                                StormFolderPickerLogic.safeLaunchSaf(folderPicker, null) {
                                    Toast.makeText(this@MainActivity, getString(R.string.tv_picker_no_saf), Toast.LENGTH_SHORT).show()
                                }
                            } else {
                                StormFolderPickerLogic.safeLaunchSaf(singleFilePicker, arrayOf("*/*")) {
                                    Toast.makeText(this@MainActivity, getString(R.string.tv_picker_no_saf), Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        onDismiss = { tvPickerModeState.value = null },
                    )
                }
            }
            }
        }

        val viewData = intent?.data
        if (intent?.action == Intent.ACTION_VIEW && viewData != null) {
            openRomFromUri(viewData)
        } else {
            libraryViewModel.rescanLibrary(this)
            checkUpdatesOnLaunch()
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        return tvInputDispatcher.dispatchKeyEvent(event) { super.dispatchKeyEvent(it) }
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (isSoftwareKeyboardVisible(window?.decorView)) {
            return super.dispatchGenericMotionEvent(event)
        }
        return tvInputDispatcher.dispatchGenericMotionEvent(event) { super.dispatchGenericMotionEvent(it) }
    }

    override fun onResume() {
        super.onResume()
        StormUserStorage.ensureAndMigrateAsync(this, force = true)
        supportActionBar?.hide()
        window?.decorView?.post { if (!isFinishing && !isDestroyed) AppThemeManager.applyImmersiveFullscreen(this) }
        StormUpdateSession.retryPendingInstallIfPermitted(this)
        libraryViewModel.refreshStorageVolumes(this)
        libraryViewModel.onResumeRefresh(this)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            if (!isSoftwareKeyboardVisible(window?.decorView)) AppThemeManager.applyImmersiveFullscreen(this)
        }
    }

    private fun checkAndRequestStoragePermission() {
        val prefs = getSharedPreferences("storm_storage_prefs", MODE_PRIVATE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !Environment.isExternalStorageManager()) {
            if (!prefs.getBoolean("storage_all_files_prompted", false)) {
                window?.decorView?.post {
                    if (!isFinishing && !isDestroyed && !Environment.isExternalStorageManager()) {
                        showStoragePermissionDialogState.value = true
                    }
                }
            }
        }
    }

    private fun launchAllFilesAccessSettings() {
        val prefs = getSharedPreferences("storm_storage_prefs", MODE_PRIVATE)
        prefs.edit().putBoolean("storage_all_files_prompted", true).commit()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                data = Uri.parse("package:$packageName")
                addFlags(Intent.FLAG_ACTIVITY_NO_HISTORY)
            }
            try {
                startActivity(intent)
            } catch (_: ActivityNotFoundException) {
                runCatching {
                    startActivity(
                        Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NO_HISTORY)
                        },
                    )
                }
            } catch (_: Exception) {
                runCatching {
                    startActivity(
                        Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NO_HISTORY)
                        },
                    )
                }
            }
        }
    }

    private fun openRomAchievements(rom: RomEntry) {
        raGameDialogRomState.value = rom
        raGameSessionState.value = null
        if (NesPrefs.getRaUsername().isBlank() || NesPrefs.getRaToken().isBlank()) {
            raGameLoadingState.value = false
            return
        }
        raGameLoadingState.value = true
        lifecycleScope.launch {
            val hash = withContext(Dispatchers.IO) {
                if (rom.isCloudSgw || rom.uriString.startsWith("sgw://")) {
                    return@withContext rom.md5
                }
                val uri = runCatching { Uri.parse(rom.uriString) }.getOrNull() ?: return@withContext rom.md5
                val f = RomRepository.materializeUriToCache(this@MainActivity, uri, "ra_lookup")
                val computed = f?.let { NativeCore.nativeComputeRaHash(it.absolutePath, rom.platform) }
                f?.delete()
                computed ?: rom.md5
            }
            raGameSessionState.value = RetroAchievementsClient.lookupGameSession(hash)
            raGameLoadingState.value = false
        }
    }

    private fun openStormGamesWorld(openUpdates: Boolean = false, highlightRomUri: String? = null) {
        val intent = Intent(this, StormGamesWorldActivity::class.java).apply {
            if (openUpdates) putExtra(StormGamesWorldActivity.EXTRA_INITIAL_TAB, SgwStoreTab.UPDATES.name)
            if (!highlightRomUri.isNullOrBlank()) putExtra(StormGamesWorldActivity.EXTRA_HIGHLIGHT_ROM_URI, highlightRomUri)
        }
        startActivity(intent)
    }

    private fun openRomFromUri(uri: Uri) {
        if (uri.scheme.equals("content", ignoreCase = true)) {
            DirectoryPickerContract.takePersistableUriPermissionSafe(contentResolver, uri)
        }
        lifecycleScope.launch {
            val entry = withContext(Dispatchers.IO) { RomRepository.inspectUri(this@MainActivity, uri) }
            if (entry != null) {
                launchRom(entry)
            } else {
                Toast.makeText(this@MainActivity, getString(R.string.toast_unsupported_rom), Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun launchRom(rom: RomEntry) {
        cloudLaunchController.launch(rom)
    }

    private fun runManualUpdateCheck() {
        lifecycleScope.launch {
            val cfg = NesPrefs.coreConfigState.value
            when (
                val res = StormUpdateMirrorClient.checkLatestUpdateDetailed(
                    preferredSource = cfg.updateSourcePref,
                    updateChannel = cfg.updateChannel,
                )
            ) {
                is UpdateCheckResult.Available -> {
                    latestUpdateState.value = res.bundle
                    showUpdateDialogState.value = true
                }
                is UpdateCheckResult.UpToDate -> {
                    updateInfoDialogState.value = StormUpdateInfoMode.UP_TO_DATE to null
                }
                is UpdateCheckResult.Error -> {
                    updateInfoDialogState.value = StormUpdateInfoMode.ERROR to res.message
                }
            }
        }
    }

    private fun checkUpdatesOnLaunch() {
        val cfg = NesPrefs.coreConfigState.value
        if (!cfg.autoCheckUpdates) return
        lifecycleScope.launch {
            val res = StormUpdateMirrorClient.checkLatestUpdate(
                preferredSource = cfg.updateSourcePref,
                updateChannel = cfg.updateChannel,
            )
            if (res != null && res.primary.version != NesPrefs.getSkippedUpdateVersion()) {
                latestUpdateState.value = res
                showUpdateDialogState.value = true
            }
        }
    }
}
