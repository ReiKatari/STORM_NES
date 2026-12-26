package com.stormnes.emulator.data

import android.app.ActivityManager
import android.content.Context
import java.io.File
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.CRC32
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import androidx.documentfile.provider.DocumentFile
import android.provider.DocumentsContract
import android.net.Uri
import android.content.SharedPreferences
import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.core.os.LocaleListCompat
import androidx.preference.PreferenceManager
import com.stormnes.emulator.model.AppOrientation
import com.stormnes.emulator.model.CheatItem
import com.stormnes.emulator.model.ConsoleSystem
import com.stormnes.emulator.model.CustomControlPos
import com.stormnes.emulator.model.DEFAULT_HOTKEY_ORDER
import com.stormnes.emulator.model.NesCoreConfig
import com.stormnes.emulator.model.OrientationControlsLayout
import com.stormnes.emulator.model.OverlayLayoutPreset
import com.stormnes.emulator.model.PhysicalAction
import com.stormnes.emulator.model.RomEntry
import com.stormnes.emulator.model.RomFilter
import com.stormnes.emulator.model.RomSortMode
import com.stormnes.emulator.model.RomViewMode
import com.stormnes.emulator.model.SystemOverlayProfile
import com.stormnes.emulator.sgw.SgwInstalledMeta
import com.stormnes.emulator.vulkandriver.InstalledVulkanDriver
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import ru.stormgames.nes.NativeCore

data class FdsBiosStatus(
    val source: String, // "USER_OVERRIDE", "BUILT_IN", or "MISSING"
    val path: String,
    val sizeBytes: Long,
    val crc32Hex: String,
    val sha256Hex: String,
    val isVerified: Boolean,
)

object NesPrefs {
    internal val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    internal lateinit var prefs: SharedPreferences
    private lateinit var appCtxRef: Context
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
                internal val fastKeyMaps = ConcurrentHashMap<Int, Map<Int, List<PhysicalAction>>>()
    private val warmupStarted = AtomicBoolean(false)

    private val _cachedRomsFlow = MutableStateFlow<List<RomEntry>>(emptyList())
    val cachedRomsFlow: StateFlow<List<RomEntry>> = _cachedRomsFlow.asStateFlow()
    private val _sgwInstalledMetaFlow = MutableStateFlow<Map<String, SgwInstalledMeta>>(emptyMap())
    val sgwInstalledMetaFlow: StateFlow<Map<String, SgwInstalledMeta>> = _sgwInstalledMetaFlow.asStateFlow()

    val coreConfigState = mutableStateOf(NesCoreConfig())
    private val _coreConfigFlow = MutableStateFlow(coreConfigState.value)
    val coreConfigFlow: StateFlow<NesCoreConfig> = _coreConfigFlow.asStateFlow()

    private val skinStates = ConsoleSystem.entries.associateWith {
        mutableStateOf(defaultSkinFor(it))
    }
    private val skinDimmingStates = ConsoleSystem.entries.associateWith {
        mutableIntStateOf(100)
    }
    private val overlayStates = ConsoleSystem.entries.associateWith {
        mutableStateOf(defaultOverlayFor(it))
    }

    val romFoldersState = mutableStateOf<List<String>>(emptyList())
    val raHardcoreState = mutableStateOf(false)
    val raRevisionState = mutableIntStateOf(0)
    val hiddenPauseTilesState = mutableStateOf<Set<String>>(emptySet())
    val pauseTileOrderState = mutableStateOf<List<String>>(emptyList())
    val activeQuickSlotState = mutableIntStateOf(1)
    val continuePlayingCollapsedState = mutableStateOf(false)
    val installedVulkanDriversState = mutableStateOf<List<InstalledVulkanDriver>>(emptyList())
    val coverCacheGenState = mutableStateOf(0)
    private var romFoldersDirty: Boolean = false

    fun isInitialized(): Boolean = ::prefs.isInitialized
    internal fun appContextOrNull(): Context? = if (::appCtxRef.isInitialized) appCtxRef else null

    fun consumeRomFoldersDirty(): Boolean {
        val d = romFoldersDirty
        romFoldersDirty = false
        return d
    }

    var detectedTotalRamMb: Long = 4096L
        private set
    var detectedPrimaryAbi: String = "arm64-v8a"
        private set
    var isLowEndDevice: Boolean = false
        private set

    fun defaultSkinFor(system: ConsoleSystem): String = NesOverlayConfigHelper.defaultSkinFor(system)
    fun defaultOverlayFor(system: ConsoleSystem): SystemOverlayProfile = NesOverlayConfigHelper.defaultOverlayFor(system)

    fun init(context: Context) {
        if (::prefs.isInitialized) return
        val appCtx = context.applicationContext
        appCtxRef = appCtx
        prefs = PreferenceManager.getDefaultSharedPreferences(appCtx)

        detectedPrimaryAbi = Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a"
        isLowEndDevice = Build.SUPPORTED_64_BIT_ABIS.isEmpty()

        var loaded = loadCoreConfig()
        if (prefs.getInt("ui_badge_defaults_version", 0) < 1) {
            loaded = loaded.copy(
                showPlatformBadge = false,
                showRegionBadge = true,
                showHardwareBadges = true,
                showRaBadge = true,
            )
            prefs.edit()
                .putString("core_config_json", json.encodeToString(loaded))
                .putInt("ui_badge_defaults_version", 2)
                .apply()
        } else if (prefs.getInt("ui_badge_defaults_version", 0) < 2) {
            loaded = loaded.copy(showPlatformBadge = false)
            prefs.edit()
                .putString("core_config_json", json.encodeToString(loaded))
                .putInt("ui_badge_defaults_version", 2)
                .apply()
        }
        if (prefs.getInt("ui_cover_defaults_version", 0) < 1) {
            loaded = loaded.copy(showLibretroCovers = true)
            prefs.edit()
                .putString("core_config_json", json.encodeToString(loaded))
                .putInt("ui_cover_defaults_version", 1)
                .apply()
        }
        coreConfigState.value = loaded
        _coreConfigFlow.value = loaded
        applyAppLanguage(loaded.appLanguage)

        ConsoleSystem.entries.forEach { sys ->
            skinStates.getValue(sys).value =
                prefs.getString("skin_${sys.name.lowercase()}", defaultSkinFor(sys)) ?: defaultSkinFor(sys)
            skinDimmingStates.getValue(sys).intValue =
                prefs.getInt("skin_dimming_${sys.name.lowercase()}", 100).coerceIn(30, 100)
            overlayStates.getValue(sys).value = loadOverlayProfile(sys)
        }

        romFoldersState.value = loadRomFolders()
        raHardcoreState.value = prefs.getBoolean("ra_hardcore", false)
        hiddenPauseTilesState.value = getHiddenPauseTiles()
        pauseTileOrderState.value = NesInputAndRaPrefsHelper.loadPauseTileOrder(appCtx)
        activeQuickSlotState.intValue = getActiveQuickSlot()
        continuePlayingCollapsedState.value = prefs.getBoolean("continue_playing_shelf_collapsed", false)
        installedVulkanDriversState.value = loadInstalledVulkanDrivers()
        warmupAsync(appCtx)
    }

    fun warmupAsync(context: Context) {
        val appCtx = context.applicationContext
        if (!warmupStarted.compareAndSet(false, true)) return
        ioScope.launch {
            migrateLegacyUiPrefsIfNeeded(appCtx)
            ensureBundledBiosExtracted(appCtx)
            detectDeviceCapabilities(appCtx)

            var current = coreConfigState.value
            var configDirty = false
            if (current.optimizationProfile < 0) {
                val autoProfile = if (isLowEndDevice) NativeCore.OPT_LITE else NativeCore.OPT_BALANCED
                current = if (autoProfile == NativeCore.OPT_LITE) {
                    current.copy(
                        optimizationProfile = NativeCore.OPT_LITE,
                        rewindBufferMb = 4,
                        rewindInterval = 2,
                        audioInterpMode = NativeCore.INTERP_NEAREST,
                        runAheadFrames = 0,
                        resolutionScale = 1,
                    )
                } else {
                    current.copy(optimizationProfile = NativeCore.OPT_BALANCED)
                }
                configDirty = true
            }
            if (!prefs.getBoolean("bios_nes_seeded_v2", false) || current.biosFdsPath.isBlank() || !File(current.biosFdsPath).isFile) {
                val biosDir = NesBiosHelper.bundledBiosDir(appCtx)
                val fdsRom = File(biosDir, "disksys.rom")
                val nextFdsPath = if (current.biosFdsPath.isNotBlank() && File(current.biosFdsPath).isFile) {
                    current.biosFdsPath
                } else if (fdsRom.isFile) {
                    fdsRom.absolutePath
                } else {
                    current.biosFdsPath
                }
                current = current.copy(biosFdsPath = nextFdsPath)
                prefs.edit()
                    .putBoolean("bios_nes_seeded_v1", true)
                    .putBoolean("bios_nes_seeded_v2", true)
                    .apply()
                configDirty = true
            }
            if (configDirty) {
                val computed = current
                updateCoreConfig { latest ->
                    var merged = latest
                    if (latest.optimizationProfile < 0 && computed.optimizationProfile >= 0) {
                        merged = merged.copy(
                            optimizationProfile = computed.optimizationProfile,
                            rewindBufferMb = computed.rewindBufferMb,
                            rewindInterval = computed.rewindInterval,
                            audioInterpMode = computed.audioInterpMode,
                            runAheadFrames = computed.runAheadFrames,
                            resolutionScale = computed.resolutionScale,
                        )
                    }
                    if (merged.biosFdsPath.isBlank() && computed.biosFdsPath.isNotBlank()) {
                        merged = merged.copy(biosFdsPath = computed.biosFdsPath)
                    }
                    merged
                }
            }

            installedVulkanDriversState.value = loadInstalledVulkanDrivers()
            _cachedRomsFlow.value = getCachedRoms()
            _sgwInstalledMetaFlow.value = getSgwInstalledMeta()
        }
    }

    private fun migrateLegacyUiPrefsIfNeeded(context: Context) {
        if (prefs.getBoolean("migrated_gbca_ui_prefs_v1", false)) return
        runCatching {
            val legacy = context.getSharedPreferences("storm_nes_ui_prefs", Context.MODE_PRIVATE)
            val all = legacy.all
            if (all.isNotEmpty()) {
                val target = context.getSharedPreferences("storm_nes_ui_prefs", Context.MODE_PRIVATE)
                val edit = target.edit()
                for ((k, v) in all) {
                    if (target.contains(k)) continue
                    when (v) {
                        is Boolean -> edit.putBoolean(k, v)
                        is Int -> edit.putInt(k, v)
                        is Long -> edit.putLong(k, v)
                        is Float -> edit.putFloat(k, v)
                        is String -> edit.putString(k, v)
                        is Set<*> -> {
                            @Suppress("UNCHECKED_CAST")
                            edit.putStringSet(k, v as Set<String>)
                        }
                    }
                }
                edit.apply()
            }
            prefs.edit().putBoolean("migrated_gbca_ui_prefs_v1", true).apply()
        }
    }

    fun setContinuePlayingCollapsed(collapsed: Boolean) {
        continuePlayingCollapsedState.value = collapsed
        if (::prefs.isInitialized) {
            prefs.edit().putBoolean("continue_playing_shelf_collapsed", collapsed).apply()
        }
    }

    private fun detectDeviceCapabilities(context: Context) {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val mi = ActivityManager.MemoryInfo()
        if (am != null) {
            am.getMemoryInfo(mi)
            detectedTotalRamMb = (mi.totalMem / (1024L * 1024L)).coerceAtLeast(512L)
        }
        detectedPrimaryAbi = Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a"
        val profile = runCatching {
            com.stormnes.emulator.impl.DevicePerformanceProfiler.inspectDevice(context)
        }.getOrNull()
        val is32BitOnly = Build.SUPPORTED_64_BIT_ABIS.isEmpty()
        isLowEndDevice = profile?.recommendsLiteMode ?: (is32BitOnly || detectedTotalRamMb < 3200L || (am?.isLowRamDevice == true))
    }

    fun applyAppLanguage(tag: String) {
        val locales = if (tag.isBlank() || tag == "system") {
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.forLanguageTags(tag)
        }
        if (AppCompatDelegate.getApplicationLocales() != locales) {
            AppCompatDelegate.setApplicationLocales(locales)
        }
    }

    fun getAppOrientation(): AppOrientation {
        if (!::prefs.isInitialized) return AppOrientation.AUTO
        return AppOrientation.fromPrefValue(coreConfigState.value.appOrientation)
    }

    fun setAppOrientation(orientation: AppOrientation) {
        if (!::prefs.isInitialized) return
        updateCoreConfig { it.copy(appOrientation = orientation.prefValue) }
    }

    fun getEffectiveOptimizationProfile(): Int {
        val p = coreConfigState.value.optimizationProfile
        return if (p in 0..3) p else if (isLowEndDevice) NativeCore.OPT_LITE else NativeCore.OPT_BALANCED
    }

    private fun sanitizeCoreConfig(cfg: NesCoreConfig): NesCoreConfig = NesOverlayConfigHelper.sanitizeCoreConfig(cfg)

    fun setConsoleSkinEnabled(enabled: Boolean) {
        if (enabled) {
            if (!coreConfigState.value.autoSkinBezelOrientation) {
                ConsoleSystem.entries.forEach { sys ->
                    val cur = getOverlayProfile(sys)
                    if (!cur.bezelStyle.equals("none", ignoreCase = true)) {
                        saveOverlayProfile(sys, cur.copy(bezelStyle = "none"))
                    }
                }
            }
            updateCoreConfig {
                it.copy(
                    consoleSkinEnabled = true,
                    aspectMode = if (it.aspectMode == 2) 0 else it.aspectMode,
                    depth3dMode = 0,
                )
            }
        } else {
            updateCoreConfig { it.copy(consoleSkinEnabled = false) }
        }
    }

    fun setAutoSkinBezelOrientation(enabled: Boolean, activeSystem: ConsoleSystem? = null) {
        if (enabled) {
            val targets = activeSystem?.let { listOf(it) } ?: ConsoleSystem.entries
            targets.forEach { sys ->
                val cur = getOverlayProfile(sys)
                if (cur.bezelStyle.isBlank() || cur.bezelStyle.equals("none", ignoreCase = true)) {
                    saveOverlayProfile(sys, cur.copy(bezelStyle = "hardware_art"))
                }
            }
            updateCoreConfig {
                it.copy(
                    autoSkinBezelOrientation = true,
                    consoleSkinEnabled = true,
                    aspectMode = if (it.aspectMode == 2) 0 else it.aspectMode,
                    depth3dMode = 0,
                )
            }
        } else {
            val bezelEnabled = false
            ConsoleSystem.entries.forEach { sys ->
                val cur = getOverlayProfile(sys)
                if (!cur.bezelStyle.equals("none", ignoreCase = true)) {
                    saveOverlayProfile(sys, cur.copy(bezelStyle = if (bezelEnabled) cur.bezelStyle else "none"))
                }
            }
            updateCoreConfig {
                it.copy(
                    autoSkinBezelOrientation = false,
                    consoleSkinEnabled = false,
                )
            }
        }
    }

    private fun loadCoreConfig(): NesCoreConfig {
        val raw = prefs.getString("core_config_json", null)
        if (!raw.isNullOrBlank()) {
            runCatching {
                val decoded = json.decodeFromString<NesCoreConfig>(raw)
                val directPlayPref = if (prefs.contains("sgw_direct_play_enabled")) {
                    prefs.getBoolean("sgw_direct_play_enabled", decoded.sgwDirectPlayEnabled)
                } else {
                    decoded.sgwDirectPlayEnabled
                }
                val autoSkinBezelPref = if (prefs.contains("auto_skin_bezel_orientation")) {
                    prefs.getBoolean("auto_skin_bezel_orientation", decoded.autoSkinBezelOrientation)
                } else {
                    decoded.autoSkinBezelOrientation
                }
                return sanitizeCoreConfig(decoded.copy(sgwDirectPlayEnabled = directPlayPref, autoSkinBezelOrientation = autoSkinBezelPref))
            }
        }
        val directPlay = prefs.getBoolean("sgw_direct_play_enabled", false)
        val autoSkinBezel = prefs.getBoolean("auto_skin_bezel_orientation", false)
        return NesCoreConfig(sgwDirectPlayEnabled = directPlay, autoSkinBezelOrientation = autoSkinBezel)
    }

    fun updateCoreConfig(transform: (NesCoreConfig) -> NesCoreConfig) {
        val next = sanitizeCoreConfig(transform(coreConfigState.value))
        coreConfigState.value = next
        _coreConfigFlow.value = next
        if (::prefs.isInitialized) {
            prefs.edit()
                .putString("core_config_json", json.encodeToString(next))
                .putBoolean("sgw_direct_play_enabled", next.sgwDirectPlayEnabled)
                .putBoolean("auto_skin_bezel_orientation", next.autoSkinBezelOrientation)
                .commit()
        }
    }

    fun skinStateFor(system: ConsoleSystem) = skinStates.getValue(system)
    fun skinDimmingStateFor(system: ConsoleSystem) = skinDimmingStates.getValue(system)
    fun overlayStateFor(system: ConsoleSystem) = overlayStates.getValue(system)

    fun getSkinKey(system: ConsoleSystem): String = skinStates.getValue(system).value

    fun setSkinKey(system: ConsoleSystem, key: String) {
        skinStates.getValue(system).value = key
        prefs.edit().putString("skin_${system.name.lowercase()}", key).apply()
    }

    fun getSkinDimming(system: ConsoleSystem): Int = skinDimmingStates.getValue(system).intValue

    fun setSkinDimming(system: ConsoleSystem, percent: Int) {
        val clamped = percent.coerceIn(30, 100)
        skinDimmingStates.getValue(system).intValue = clamped
        prefs.edit().putInt("skin_dimming_${system.name.lowercase()}", clamped).apply()
    }

    private fun overlayPrefKey(system: ConsoleSystem): String = NesOverlayConfigHelper.overlayPrefKey(system)
    private fun normalizeOverlayProfile(system: ConsoleSystem, p: SystemOverlayProfile): SystemOverlayProfile = NesOverlayConfigHelper.normalizeOverlayProfile(system, p)
    fun loadOverlayProfile(system: ConsoleSystem): SystemOverlayProfile = NesOverlayConfigHelper.loadOverlayProfile(system)

    fun getOverlayProfile(system: ConsoleSystem): SystemOverlayProfile = overlayStates.getValue(system).value

    fun saveOverlayProfile(system: ConsoleSystem, profile: SystemOverlayProfile) {
        val normalized = normalizeOverlayProfile(system, profile)
        overlayStates.getValue(system).value = normalized
        prefs.edit().putString(overlayPrefKey(system), json.encodeToString(normalized)).apply()
    }

    fun updateOverlayProfile(system: ConsoleSystem, transform: (SystemOverlayProfile) -> SystemOverlayProfile) {
        val prev = getOverlayProfile(system)
        val rawNext = transform(prev)
        val next = normalizeOverlayProfile(system, rawNext)
        if (!next.bezelStyle.equals("none", ignoreCase = true) && coreConfigState.value.consoleSkinEnabled && !coreConfigState.value.autoSkinBezelOrientation) {
            updateCoreConfig { it.copy(consoleSkinEnabled = false) }
        }
        saveOverlayProfile(system, next)
    }

    fun resetAllSettings() {
        val defaultCfg = sanitizeCoreConfig(
            NesCoreConfig(
                optimizationProfile = if (isLowEndDevice) NativeCore.OPT_LITE else NativeCore.OPT_BALANCED,
            ),
        )
        coreConfigState.value = defaultCfg
        _coreConfigFlow.value = defaultCfg
        prefs.edit().putString("core_config_json", json.encodeToString(defaultCfg)).apply()

        ConsoleSystem.entries.forEach { sys ->
            setSkinKey(sys, defaultSkinFor(sys))
            setSkinDimming(sys, 100)
            saveOverlayProfile(sys, defaultOverlayFor(sys))
        }
        resetKeyMappings()
        setHiddenPauseTiles(emptySet())
        setPauseTileOrder(emptyList())
        setActiveQuickSlot(1)
        applyAppLanguage(defaultCfg.appLanguage)
    }

    fun getCachedRaGameIds(): MutableMap<String, Int> {
        val raw = prefs.getString("ra_hash_gameid_cache_v1", null) ?: return mutableMapOf()
        return runCatching { json.decodeFromString<Map<String, Int>>(raw).toMutableMap() }.getOrDefault(mutableMapOf())
    }

    fun saveCachedRaGameIds(map: Map<String, Int>) {
        prefs.edit().putString("ra_hash_gameid_cache_v1", json.encodeToString(map)).apply()
    }

    fun getCheatsForRom(romKey: String): List<CheatItem> {
        val raw = prefs.getString("cheats_$romKey", null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<CheatItem>>(raw) }.getOrDefault(emptyList())
    }

    fun saveCheatsForRom(romKey: String, cheats: List<CheatItem>) {
        prefs.edit().putString("cheats_$romKey", json.encodeToString(cheats)).apply()
    }

    fun getRomFilter(): RomFilter {
        val name = prefs.getString("rom_filter", RomFilter.ALL.name) ?: RomFilter.ALL.name
        return runCatching { RomFilter.valueOf(name) }.getOrDefault(RomFilter.ALL)
    }

    fun setRomFilter(filter: RomFilter) {
        prefs.edit().putString("rom_filter", filter.name).apply()
    }

    fun getRomSortMode(): RomSortMode {
        val name = prefs.getString("rom_sort_mode", RomSortMode.TITLE.name) ?: RomSortMode.TITLE.name
        return runCatching { RomSortMode.valueOf(name) }.getOrDefault(RomSortMode.TITLE)
    }

    fun setRomSortMode(mode: RomSortMode) {
        prefs.edit().putString("rom_sort_mode", mode.name).apply()
    }

    fun getRomViewMode(): RomViewMode {
        val name = prefs.getString("rom_view_mode", RomViewMode.LIST.name) ?: RomViewMode.LIST.name
        return runCatching { RomViewMode.valueOf(name) }.getOrDefault(RomViewMode.LIST)
    }

    fun setRomViewMode(mode: RomViewMode) {
        prefs.edit().putString("rom_view_mode", mode.name).apply()
    }


    fun ensureFdsBiosExtracted(context: Context) = NesBiosHelper.ensureFdsBiosExtracted(context)
    fun ensureBundledBiosExtracted(context: Context) = NesBiosHelper.ensureBundledBiosExtracted(context)
    fun getFdsBiosStatus(context: Context): FdsBiosStatus = NesBiosHelper.getFdsBiosStatus(context)
    fun importCustomFdsBios(context: Context, uri: Uri): Result<FdsBiosStatus> = NesBiosHelper.importCustomFdsBios(context, uri)
    fun resetFdsBiosToBuiltIn(context: Context): FdsBiosStatus = NesBiosHelper.resetFdsBiosToBuiltIn(context)

    private fun loadRomFolders(): List<String> = NesStorageHelper.loadRomFolders(prefs)
    private fun saveRomFolders(list: List<String>) = NesStorageHelper.saveRomFolders(prefs, list)
    fun getRomFolders(): Set<String> = romFoldersState.value.toSet()
    fun getRomFoldersList(): List<String> = romFoldersState.value
    fun addRomFolder(uriString: String) {
        val trimmed = uriString.trim()
        if (trimmed.isBlank()) return
        val current = romFoldersState.value
        if (trimmed in current) return
        val next = current + trimmed
        saveRomFolders(next)
        romFoldersState.value = next
        romFoldersDirty = true
    }
    fun removeRomFolder(uriString: String) {
        val current = romFoldersState.value
        if (uriString !in current) return
        val next = current.filterNot { it == uriString }
        saveRomFolders(next)
        romFoldersState.value = next
        romFoldersDirty = true
    }
    fun getCachedRoms(): List<RomEntry> =
        if (!::prefs.isInitialized) emptyList() else NesStorageHelper.getCachedRoms(prefs, if (::appCtxRef.isInitialized) appCtxRef else null, _cachedRomsFlow)
    fun saveCachedRoms(roms: List<RomEntry>) {
        if (::prefs.isInitialized) NesStorageHelper.saveCachedRoms(prefs, if (::appCtxRef.isInitialized) appCtxRef else null, _cachedRomsFlow, roms)
    }
    fun pruneMissingCachedRoms(context: Context): List<RomEntry> =
        if (!::prefs.isInitialized) emptyList() else NesStorageHelper.pruneMissingCachedRoms(context, prefs, if (::appCtxRef.isInitialized) appCtxRef else null, _cachedRomsFlow, _sgwInstalledMetaFlow)

    fun getPlayerKeyCodeForAction(player: Int, action: PhysicalAction): Int = NesInputAndRaPrefsHelper.getPlayerKeyCodeForAction(player, action)
    fun setPlayerKeyCodeForAction(player: Int, action: PhysicalAction, keyCode: Int) = NesInputAndRaPrefsHelper.setPlayerKeyCodeForAction(player, action, keyCode)
    fun clearPlayerKeyCodeForAction(player: Int, action: PhysicalAction) = NesInputAndRaPrefsHelper.clearPlayerKeyCodeForAction(player, action)
    fun clearAllPlayerKeyMappings(player: Int) = NesInputAndRaPrefsHelper.clearAllPlayerKeyMappings(player)
    fun resetPlayerKeyMappings(player: Int) = NesInputAndRaPrefsHelper.resetPlayerKeyMappings(player)
    fun swapPlayerKeyMappings(playerA: Int = 0, playerB: Int = 1) = NesInputAndRaPrefsHelper.swapPlayerKeyMappings(playerA, playerB)
    fun buildFastKeyMap(player: Int): Map<Int, List<PhysicalAction>> = NesInputAndRaPrefsHelper.buildFastKeyMap(player)
    fun getKeyCodeForAction(action: PhysicalAction): Int = NesInputAndRaPrefsHelper.getKeyCodeForAction(action)
    fun setKeyCodeForAction(action: PhysicalAction, keyCode: Int) = NesInputAndRaPrefsHelper.setKeyCodeForAction(action, keyCode)
    fun clearKeyCodeForAction(action: PhysicalAction) = NesInputAndRaPrefsHelper.clearKeyCodeForAction(action)
    fun clearAllKeyMappings() = NesInputAndRaPrefsHelper.clearAllKeyMappings()
    fun resetKeyMappings() = NesInputAndRaPrefsHelper.resetKeyMappings()
    fun getPauseTileOrder(): List<String> = NesInputAndRaPrefsHelper.getPauseTileOrder()
    fun setPauseTileOrder(order: List<String>) = NesInputAndRaPrefsHelper.setPauseTileOrder(order)
    fun getHiddenPauseTiles(): Set<String> = NesInputAndRaPrefsHelper.getHiddenPauseTiles()
    fun setHiddenPauseTiles(keys: Set<String>) = NesInputAndRaPrefsHelper.setHiddenPauseTiles(keys)
    fun getActiveQuickSlot(): Int = NesInputAndRaPrefsHelper.getActiveQuickSlot()
    fun setActiveQuickSlot(slot: Int) = NesInputAndRaPrefsHelper.setActiveQuickSlot(slot)

    fun getRaUsername(): String = NesInputAndRaPrefsHelper.getRaUsername()
    fun getRaToken(): String = NesInputAndRaPrefsHelper.getRaToken()
    fun isRaEnabled(): Boolean = NesInputAndRaPrefsHelper.isRaEnabled()
    fun isRaHardcore(): Boolean = NesInputAndRaPrefsHelper.isRaHardcore()
    fun isRaRichPresence(): Boolean = NesInputAndRaPrefsHelper.isRaRichPresence()
    fun isRaEncore(): Boolean = NesInputAndRaPrefsHelper.isRaEncore()
    fun isRaUnofficial(): Boolean = NesInputAndRaPrefsHelper.isRaUnofficial()
    fun isRaNotifications(): Boolean = NesInputAndRaPrefsHelper.isRaNotifications()
    fun isRaOfflineSoftcore(): Boolean = NesInputAndRaPrefsHelper.isRaOfflineSoftcore()
    fun isRaChallengeIndicators(): Boolean = NesInputAndRaPrefsHelper.isRaChallengeIndicators()
    fun isRaProgressIndicators(): Boolean = NesInputAndRaPrefsHelper.isRaProgressIndicators()
    fun isRaLeaderboardIndicators(): Boolean = NesInputAndRaPrefsHelper.isRaLeaderboardIndicators()
    fun isLeaderboardPopupsEnabled(): Boolean = NesInputAndRaPrefsHelper.isLeaderboardPopupsEnabled()
    fun getRaNotifPosition(): String = NesInputAndRaPrefsHelper.getRaNotifPosition()
    fun getRaNotifStyle(): String = NesInputAndRaPrefsHelper.getRaNotifStyle()
    fun getRaNotifSound(): String = NesInputAndRaPrefsHelper.getRaNotifSound()
    fun getRaPendingQueueCount(): Int = NesInputAndRaPrefsHelper.getRaPendingQueueCount()
    fun getRaPoints(): Int = NesInputAndRaPrefsHelper.getRaPoints()
    fun getRaSoftcorePoints(): Int = NesInputAndRaPrefsHelper.getRaSoftcorePoints()
    fun getRaRank(): Int = NesInputAndRaPrefsHelper.getRaRank()
    fun getRaMotto(): String = NesInputAndRaPrefsHelper.getRaMotto()
    fun setRaCredentials(username: String, token: String) = NesInputAndRaPrefsHelper.setRaCredentials(username, token)
    fun setRaProfileStats(points: Int, softcorePoints: Int, rank: Int, motto: String) = NesInputAndRaPrefsHelper.setRaProfileStats(points, softcorePoints, rank, motto)
    fun setRaEnabled(v: Boolean) = NesInputAndRaPrefsHelper.setRaEnabled(v)
    fun setRaHardcore(v: Boolean) = NesInputAndRaPrefsHelper.setRaHardcore(v)
    fun setRaRichPresence(v: Boolean) = NesInputAndRaPrefsHelper.setRaRichPresence(v)
    fun setRaEncore(v: Boolean) = NesInputAndRaPrefsHelper.setRaEncore(v)
    fun setRaUnofficial(v: Boolean) = NesInputAndRaPrefsHelper.setRaUnofficial(v)
    fun setRaNotifications(v: Boolean) = NesInputAndRaPrefsHelper.setRaNotifications(v)
    fun setRaOfflineSoftcore(v: Boolean) = NesInputAndRaPrefsHelper.setRaOfflineSoftcore(v)
    fun setRaChallengeIndicators(v: Boolean) = NesInputAndRaPrefsHelper.setRaChallengeIndicators(v)
    fun setRaProgressIndicators(v: Boolean) = NesInputAndRaPrefsHelper.setRaProgressIndicators(v)
    fun setRaLeaderboardIndicators(v: Boolean) = NesInputAndRaPrefsHelper.setRaLeaderboardIndicators(v)
    fun setLeaderboardPopupsEnabled(v: Boolean) = NesInputAndRaPrefsHelper.setLeaderboardPopupsEnabled(v)
    fun setRaNotifPosition(v: String) = NesInputAndRaPrefsHelper.setRaNotifPosition(v)
    fun setRaNotifStyle(v: String) = NesInputAndRaPrefsHelper.setRaNotifStyle(v)
    fun setRaNotifSound(v: String) = NesInputAndRaPrefsHelper.setRaNotifSound(v)
    fun getRaPendingQueueJson(): String = NesInputAndRaPrefsHelper.getRaPendingQueueJson()
    fun saveRaPendingQueueJson(jsonArrayStr: String) = NesInputAndRaPrefsHelper.saveRaPendingQueueJson(jsonArrayStr)
    fun clearRaPendingQueue() = NesInputAndRaPrefsHelper.clearRaPendingQueue()
    fun clearRaAccount() = NesInputAndRaPrefsHelper.clearRaAccount()

    fun getSkippedUpdateVersion(): String = prefs.getString("skipped_update_version", "") ?: ""
    fun setSkippedUpdateVersion(ver: String) { prefs.edit().putString("skipped_update_version", ver).apply() }

    fun getSgwInstalledMeta(): Map<String, SgwInstalledMeta> =
        if (!::prefs.isInitialized) emptyMap() else NesStorageHelper.getSgwInstalledMeta(prefs, if (::appCtxRef.isInitialized) appCtxRef else null, _sgwInstalledMetaFlow)
    fun putSgwInstalledMeta(meta: SgwInstalledMeta) = saveSgwInstalledMeta(meta)
    fun saveSgwInstalledMeta(meta: SgwInstalledMeta) {
        if (::prefs.isInitialized) NesStorageHelper.saveSgwInstalledMeta(prefs, if (::appCtxRef.isInitialized) appCtxRef else null, _sgwInstalledMetaFlow, meta)
    }
    fun saveSgwInstalledMetaMap(map: Map<String, SgwInstalledMeta>) {
        if (::prefs.isInitialized) NesStorageHelper.saveSgwInstalledMetaMap(prefs, if (::appCtxRef.isInitialized) appCtxRef else null, _sgwInstalledMetaFlow, map)
    }
    fun removeSgwInstalledMeta(uriString: String) {
        if (::prefs.isInitialized) NesStorageHelper.removeSgwInstalledMeta(prefs, if (::appCtxRef.isInitialized) appCtxRef else null, _sgwInstalledMetaFlow, uriString)
    }

    fun getCloudFavoriteUris(): Set<String> =
        if (!::prefs.isInitialized) emptySet() else prefs.getStringSet("sgw_cloud_favorites", emptySet())?.toSet().orEmpty()

    fun toggleCloudFavorite(uriString: String): Set<String> {
        if (!::prefs.isInitialized) return emptySet()
        val next = getCloudFavoriteUris().toMutableSet()
        if (!next.add(uriString)) next.remove(uriString)
        prefs.edit().putStringSet("sgw_cloud_favorites", next).apply()
        return next
    }

    private fun loadInstalledVulkanDrivers(): List<InstalledVulkanDriver> {
        val raw = prefs.getString("installed_vulkan_drivers", null) ?: return emptyList()
        val parsed = runCatching { json.decodeFromString<List<InstalledVulkanDriver>>(raw) }
            .getOrDefault(emptyList())
            .filter { java.io.File(it.soPath).isFile }
        val enriched = parsed.map { com.stormnes.emulator.vulkandriver.VulkanDriverManager.enrichDriverFromDisk(it) }
        if (enriched != parsed && ::prefs.isInitialized) {
            prefs.edit().putString("installed_vulkan_drivers", json.encodeToString(enriched)).commit()
        }
        return enriched
    }

    fun getInstalledVulkanDrivers(): List<InstalledVulkanDriver> {
        if (!::prefs.isInitialized) return emptyList()
        return installedVulkanDriversState.value
    }

    fun saveInstalledVulkanDrivers(drivers: List<InstalledVulkanDriver>) {
        installedVulkanDriversState.value = drivers
        if (::prefs.isInitialized) {
            prefs.edit().putString("installed_vulkan_drivers", json.encodeToString(drivers)).commit()
        }
    }

    fun getFsrSharpness(): Int = coreConfigState.value.fsrSharpness.coerceIn(0, 100)
    fun getFsrQualityMode(): Int = coreConfigState.value.fsrQualityMode.coerceIn(0, 5)
    fun isFrameGenerationEnabled(): Boolean = coreConfigState.value.frameGenerationEnabled

    fun exportAllPrefsJson(): String = buildString {
        appendLine("{")
        ConsoleSystem.entries.forEach { sys ->
            appendLine("  \"skin_${sys.name.lowercase()}\": \"${getSkinKey(sys)}\",")
        }
        appendLine("  \"coreConfig\": ${json.encodeToString(coreConfigState.value)}")
        append("}")
    }
}
