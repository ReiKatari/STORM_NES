package ru.stormgames.nes

data class RomInfo(
    val platform: Int,
    val title: String,
    val gameCode: String,
    val maker: String,
    val region: String,
    val crc32: Long,
    val md5: String,
    val romSize: Long,
    val hwFlags: Int,
    val activeCore: String,
    val mapper: Int = 0,
    val prgKb: Int = 0,
    val chrKb: Int = 0,
) {
    val hasBattery: Boolean get() = (hwFlags and NativeCore.HW_BATTERY) != 0
    val hasFds: Boolean get() = (hwFlags and NativeCore.HW_FDS) != 0
    val hasZapper: Boolean get() = (hwFlags and NativeCore.HW_ZAPPER) != 0
    val hasFourScore: Boolean get() = (hwFlags and NativeCore.HW_FOUR_SCORE) != 0
    val hasExpAudio: Boolean get() = (hwFlags and NativeCore.HW_EXP_AUDIO) != 0
    val hasVsSystem: Boolean get() = (hwFlags and NativeCore.HW_VS_SYSTEM) != 0
    val hasPlayChoice: Boolean get() = (hwFlags and NativeCore.HW_PLAYCHOICE) != 0
    val hasPalTiming: Boolean get() = (hwFlags and NativeCore.HW_PAL_TIMING) != 0
}

object NativeCore {
    init {
        System.loadLibrary("storm_nes_core")
    }

    // Key bitmask (matches storm_nes_core.h)
    const val KEY_A = 1 shl 0
    const val KEY_B = 1 shl 1
    const val KEY_SELECT = 1 shl 2
    const val KEY_START = 1 shl 3
    const val KEY_RIGHT = 1 shl 4
    const val KEY_LEFT = 1 shl 5
    const val KEY_UP = 1 shl 6
    const val KEY_DOWN = 1 shl 7
    const val KEY_DISK_FLIP = 1 shl 8
    const val KEY_DISK_EJECT = 1 shl 9
    const val KEY_MIC = 1 shl 10
    const val KEY_COIN = 1 shl 11
    const val KEY_COIN2 = 1 shl 12
    const val KEY_POWER = 1 shl 13
    const val KEY_SERVICE = 1 shl 14
    const val KEY_PC10_CH_SEL = 1 shl 15
    const val KEY_PC10_ENTER = 1 shl 16
    const val KEY_PC10_RESET = 1 shl 17

    // Expansion port devices (NES-058)
    const val EXP_DEVICE_AUTO = 0
    const val EXP_DEVICE_NONE = 0
    const val EXP_DEVICE_ZAPPER = 1
    const val EXP_DEVICE_ARKANOID = 2
    const val EXP_DEVICE_POWERPAD_A = 3
    const val EXP_DEVICE_POWERPAD_B = 4
    const val EXP_DEVICE_FOUR_SCORE = 5

    // 7 NES / Famicom / Arcade / Homebrew Platform IDs
    const val PLATFORM_NONE = 0
    const val PLATFORM_NES = 1
    const val PLATFORM_FAMICOM = 2
    const val PLATFORM_FDS = 3
    const val PLATFORM_DENDY = 4
    const val PLATFORM_VS_SYSTEM = 5
    const val PLATFORM_PLAYCHOICE10 = 6
    const val PLATFORM_NESMAKER = 7

    // Internal engine routing (reported publicly as STORM CORE)
    const val CORE_AUTO = 0
    const val CORE_UNIFIED = 0

    // Region timing override
    const val REGION_AUTO = 0
    const val REGION_NTSC = 1
    const val REGION_PAL = 2
    const val REGION_DENDY = 3

    // NES Color Palettes
    const val NES_PALETTE_DEFAULT = 0
    const val NES_PALETTE_SONY_CXA2025AS = 1
    const val NES_PALETTE_CANONICAL = 2
    const val NES_PALETTE_RGB_PPU = 3
    const val NES_PALETTE_UNSATURATED = 4
    const val NES_PALETTE_WAVEBEAM = 5
    const val NES_PALETTE_SMOOTH_FBX = 6
    const val NES_PALETTE_COMPOSITE = 7

    // Pixel formats
    const val PIXEL_FORMAT_RGBA8888 = 0
    const val PIXEL_FORMAT_BGRA8888 = 1

    // Color correction modes
    const val CC_DISABLED = 0
    const val CC_CORRECT_CURVES = 1
    const val CC_MODERN_BALANCED = 2
    const val CC_MODERN_BOOST = 3
    const val CC_REDUCE_CONTRAST = 4
    const val CC_LOW_CONTRAST = 5
    const val CC_MODERN_ACCURATE = 6

    // Video filter / GLES3 display modes
    const val FILTER_NEAREST = 0
    const val FILTER_BILINEAR = 1
    const val FILTER_LCD_GRID = 2
    const val FILTER_RGB_SUBPIXEL = 3
    const val FILTER_XBRZ_LITE = 4
    const val FILTER_CRT_SCANLINES = 5
    const val FILTER_SHARP_BILINEAR = 6
    const val FILTER_FSR1 = 7
    const val FILTER_FSR3 = 8

    // Audio highpass & interp
    const val HIGHPASS_OFF = 0
    const val HIGHPASS_ACCURATE = 1
    const val HIGHPASS_REMOVE_DC = 2

    const val INTERP_NEAREST = 0
    const val INTERP_LINEAR = 1
    const val INTERP_HERMITE = 2

    // Hardware capability flags
    const val HW_BATTERY = 1 shl 0
    const val HW_FDS = 1 shl 1
    const val HW_ZAPPER = 1 shl 2
    const val HW_FOUR_SCORE = 1 shl 3
    const val HW_EXP_AUDIO = 1 shl 4
    const val HW_VS_SYSTEM = 1 shl 5
    const val HW_PLAYCHOICE = 1 shl 6
    const val HW_PAL_TIMING = 1 shl 7

    // Memory regions
    const val MEM_SYSTEM_RAM = 0
    const val MEM_SAVE_RAM = 1
    const val MEM_CART_ROM = 2
    const val MEM_SYSTEM_BUS = 3

    fun parseRomInfo(raw: String?): RomInfo? {
        if (raw.isNullOrBlank()) return null
        val parts = raw.split('\t')
        if (parts.size < 10) return null
        return RomInfo(
            platform = parts[0].toIntOrNull() ?: PLATFORM_NONE,
            title = parts[1],
            gameCode = parts[2],
            maker = parts[3],
            region = parts[4],
            crc32 = parts[5].toLongOrNull() ?: 0L,
            md5 = parts[6],
            romSize = parts[7].toLongOrNull() ?: 0L,
            hwFlags = parts[8].toIntOrNull() ?: 0,
            activeCore = parts[9],
            mapper = parts.getOrNull(10)?.toIntOrNull() ?: 0,
            prgKb = parts.getOrNull(11)?.toIntOrNull() ?: 0,
            chrKb = parts.getOrNull(12)?.toIntOrNull() ?: 0,
        )
    }

    fun inspectRomFile(path: String): RomInfo? = parseRomInfo(nativeInspectRomFile(path))
    fun inspectRomBuffer(data: ByteArray, virtualName: String): RomInfo? = parseRomInfo(nativeInspectRomBuffer(data, virtualName))
    fun getRomInfo(handle: Long): RomInfo? = parseRomInfo(nativeGetRomInfo(handle))

    @JvmStatic external fun nativeVersion(): String
    @JvmStatic external fun nativeCreate(): Long
    @JvmStatic external fun nativeDestroy(handle: Long)
    @JvmStatic external fun nativeReset(handle: Long)
    @JvmStatic external fun nativeLoadRomFile(handle: Long, path: String): Int
    @JvmStatic external fun nativeLoadRomFd(handle: Long, fd: Int, virtualName: String): Int
    @JvmStatic external fun nativeLoadRomBuffer(handle: Long, data: ByteArray, virtualName: String): Int
    @JvmStatic external fun nativeSetSystemDir(handle: Long, systemDir: String)
    @JvmStatic external fun nativeUnloadRom(handle: Long)
    @JvmStatic external fun nativeInspectRomFile(path: String): String?
    @JvmStatic external fun nativeInspectRomBuffer(data: ByteArray, virtualName: String): String?
    @JvmStatic external fun nativeGetRomInfo(handle: Long): String?
    @JvmStatic external fun nativeApplyPatchFile(handle: Long, patchPath: String): Int

    @JvmStatic external fun nativeSetConfig(
        handle: Long,
        compilerMode: Int,
        regionMode: Int,
        nesPalette: Int,
        removeSpriteLimit: Boolean,
        overclockMode: Int,
        expVrc6: Int,
        expVrc7: Int,
        expFds: Int,
        expMmc5: Int,
        expN163: Int,
        fourScoreMode: Int,
        zapperMode: Int,
        fdsAutoInsert: Boolean,
        biosFdsPath: String?,
        overscanCrop: Boolean,
        colorCorrectionMode: Int,
        videoFilter: Int,
        audioHighpassMode: Int,
        audioInterpMode: Int,
        channelVolumes: FloatArray?,
        masterVolume: Float,
        runAheadFrames: Int,
        rewindEnabled: Boolean,
        rewindBufferMb: Int,
        rewindInterval: Int,
        dynamicRateControl: Boolean,
        drcMaxSkew: Float,
        optimizationProfile: Int,
    ): Int

    @JvmStatic external fun nativeSetKeys(handle: Long, mask: Int)
    @JvmStatic external fun nativeSetPlayerKeys(handle: Long, player: Int, mask: Int)
    @JvmStatic external fun nativeSetZapper(handle: Long, normX: Float, normY: Float, pressed: Boolean, offscreen: Boolean)
    @JvmStatic external fun nativeFdsFlipSide(handle: Long)
    @JvmStatic external fun nativeFdsEjectInsert(handle: Long)
    @JvmStatic external fun nativeFdsGetStatus(handle: Long, outStatus: IntArray): Int
    @JvmStatic external fun nativeFdsSetDiskSide(handle: Long, disk: Int, side: Int): Int
    @JvmStatic external fun nativeSetExpansionDevice(handle: Long, deviceType: Int)
    @JvmStatic external fun nativeGetDipOptions(handle: Long): String
    @JvmStatic external fun nativeSetDipOption(handle: Long, key: String, value: String): Int
    @JvmStatic external fun nativeInsertCoin(handle: Long, slot: Int)
    @JvmStatic external fun nativeSetMic(handle: Long, pressed: Boolean)
    @JvmStatic external fun nativePc10IsActive(handle: Long): Boolean
    @JvmStatic external fun nativePc10GetHintInfo(handle: Long): String
    @JvmStatic external fun nativePc10RenderHintRgba(handle: Long, dstPixels: IntArray): Boolean

    @JvmStatic external fun nativeRunFrame(handle: Long): Int
    @JvmStatic external fun nativeSetFastForward(handle: Long, mult: Float)
    @JvmStatic external fun nativeGetVideoInfo(handle: Long, outWH: IntArray): Float
    @JvmStatic external fun nativeCopyFrame(handle: Long, dstPixels: IntArray, dstStridePx: Int, pixelFormat: Int): Int
    @JvmStatic external fun nativeRewindStep(handle: Long): Int
    @JvmStatic external fun nativeRewindAvailableFrames(handle: Long): Int

    @JvmStatic external fun nativeSaveStateFile(handle: Long, path: String): Int
    @JvmStatic external fun nativeLoadStateFile(handle: Long, path: String): Int
    @JvmStatic external fun nativeSaveSramFile(handle: Long, path: String): Int
    @JvmStatic external fun nativeLoadSramFile(handle: Long, path: String): Int
    @JvmStatic external fun nativeIsSramDirty(handle: Long): Boolean

    @JvmStatic external fun nativeCheatsClear(handle: Long)
    @JvmStatic external fun nativeCheatAdd(handle: Long, name: String, code: String, enabled: Boolean): Int
    @JvmStatic external fun nativeReadMemory(handle: Long, region: Int, addr: Int, dst: ByteArray): Int
    @JvmStatic external fun nativeComputeRaHash(path: String, platform: Int): String?
    @JvmStatic external fun nativeComputeRaHashBuffer(data: ByteArray, platform: Int): String?

    @JvmStatic external fun nativeAudioStart(handle: Long): Boolean
    @JvmStatic external fun nativeAudioStop()
    @JvmStatic external fun nativeAudioPause(paused: Boolean)
    @JvmStatic external fun nativeSetAudioLatencyMs(handle: Long, latencyMs: Int)
    @JvmStatic external fun nativeSetAudioStereoPanorama(handle: Long, level: Int)
    @JvmStatic external fun nativeSetRewindActive(handle: Long, active: Boolean)
    @JvmStatic external fun nativeFlushRewindAudio(handle: Long)

    @JvmStatic external fun nativeGlesInit(shaderSource: String): Boolean
    @JvmStatic external fun nativeGlesResize(width: Int, height: Int)
    @JvmStatic external fun nativeGlesSetRotation(rotDeg: Int)
    @JvmStatic external fun nativeGlesRender(
        handle: Long,
        vpX: Int,
        vpY: Int,
        vpW: Int,
        vpH: Int,
        displayMode: Int,
        ghosting: Float,
        ccStrength: Float,
        isGrayscale: Boolean,
        integerScaling: Boolean,
    )
    @JvmStatic external fun nativeGlesDestroy()

    // Upscaling, Performance, RAM Cheat Finder, RetroArch librashader, Vulkan
    const val UPSCALE_NONE = 0
    const val UPSCALE_XBRZ = 1
    const val UPSCALE_SCALE_EPX = 2
    const val UPSCALE_MMPX = 3
    const val UPSCALE_LCD_HD = 4
    const val UPSCALE_CRT_HD = 5

    const val SEARCH_EQ = 0
    const val SEARCH_NEQ = 1
    const val SEARCH_GT = 2
    const val SEARCH_LT = 3
    const val SEARCH_CHANGED = 4
    const val SEARCH_UNCHANGED = 5
    const val SEARCH_INCREASED = 6
    const val SEARCH_DECREASED = 7

    @JvmStatic external fun nativeSetUpscale(handle: Long, scale: Int, mode: Int)
    @JvmStatic external fun nativeSetPerformance(handle: Long, cpuOverclockPct: Int, frameSkip: Int)
    @JvmStatic external fun nativeWriteMemory(handle: Long, region: Int, addr: Int, value: Int, sizeBytes: Int): Int
    @JvmStatic external fun nativeMemSearchReset(handle: Long, region: Int, valueSize: Int): Int
    @JvmStatic external fun nativeMemSearchFilter(handle: Long, cmpOp: Int, targetValue: Int): Int
    @JvmStatic external fun nativeMemSearchGetResults(handle: Long, outAddrs: IntArray, outVals: IntArray): Int

    @JvmStatic external fun nativeIsLibrashaderAvailable(): Boolean
    @JvmStatic external fun nativeGetLibrashaderStatus(): String
    @JvmStatic external fun nativeSetRetroArchShader(presetPath: String)
    @JvmStatic external fun nativeRenderSlangPresetPreview(
        srcPixels: IntArray,
        srcW: Int,
        srcH: Int,
        presetPath: String,
        dstPixels: IntArray,
        dstW: Int,
        dstH: Int,
        colorCorrectionMode: Int,
    ): Boolean
    @JvmStatic external fun nativeReleaseSlangPreviewer()

    @JvmStatic external fun nativeSetCacheDir(cacheDir: String)
    @JvmStatic external fun nativeSetEmulationThreadTuning(pinBigCores: Boolean, adpfEnabled: Boolean)

    @JvmStatic external fun nativeIsVulkanSupported(): Boolean
    @JvmStatic external fun nativeGetVulkanDeviceName(): String
    @JvmStatic external fun nativeVkInit(
        surface: android.view.Surface,
        customDriverPath: String,
        nativeLibDir: String = "",
        tmpDir: String = "",
    ): Boolean
    @JvmStatic external fun nativeVkResize(width: Int, height: Int)
    @JvmStatic external fun nativeVkRender(
        handle: Long,
        vpX: Int,
        vpY: Int,
        vpW: Int,
        vpH: Int,
        displayMode: Int,
        rotDeg: Int,
        ghosting: Float,
        ccStrength: Float,
        isGrayscale: Boolean,
        integerScaling: Boolean,
    ): Boolean
    @JvmStatic external fun nativeVkDestroy()

    // Device Optimization & 5-profile STORM COMPILER
    const val CORE_BRAND_NAME = "STORM CORE"
    const val COMPILER_BRAND_NAME = "STORM COMPILER"

    const val OPT_LITE = 0
    const val OPT_BALANCED = 1
    const val OPT_PERFORMANCE = 2
    const val OPT_HIGH_ACCURACY = 3

    const val COMPILER_LOW_LATENCY = 0
    const val COMPILER_BALANCED = 1
    const val COMPILER_PERFORMANCE = 2
    const val COMPILER_MAXIMUM = 3
    const val COMPILER_ACCURACY = 4
    const val COMPILER_AUTO = 5

    // RetroAchievements Hardcore Compliance & Live Runtime
    const val RA_EVT_ACH_TRIGGERED = 1
    const val RA_EVT_ACH_PRIMED = 2
    const val RA_EVT_ACH_UNPRIMED = 3
    const val RA_EVT_ACH_MEASURED = 4
    const val RA_EVT_LBOARD_STARTED = 5
    const val RA_EVT_LBOARD_UPDATED = 6
    const val RA_EVT_LBOARD_CANCELED = 7
    const val RA_EVT_LBOARD_TRIGGERED = 8
    const val RA_EVT_ACH_RESET = 9
    const val STORM_ERR_HARDCORE_BLOCKED = -10

    @JvmStatic external fun setHardcoreMode(ctx: Long, enabled: Boolean): Int
    @JvmStatic external fun isHardcoreMode(ctx: Long): Boolean
    @JvmStatic external fun raReset(ctx: Long)
    @JvmStatic external fun raClearAll(ctx: Long)
    @JvmStatic external fun raActivateAchievement(ctx: Long, id: Int, memAddr: String): Int
    @JvmStatic external fun raDeactivateAchievement(ctx: Long, id: Int)
    @JvmStatic external fun raActivateLeaderboard(ctx: Long, id: Int, memAddr: String, format: String): Int
    @JvmStatic external fun raDeactivateLeaderboard(ctx: Long, id: Int)
    @JvmStatic external fun raActivateRichPresence(ctx: Long, script: String): Int
    @JvmStatic external fun raPollEvent(ctx: Long): String?
    @JvmStatic external fun raGetRichPresence(ctx: Long): String?
    @JvmStatic external fun raGetAchievementMeasured(ctx: Long, id: Int): Long
    @JvmStatic external fun raGetAchievementState(ctx: Long, id: Int): Int
    @JvmStatic external fun raSerializeProgress(ctx: Long): ByteArray?
    @JvmStatic external fun raDeserializeProgress(ctx: Long, data: ByteArray): Int
    @JvmStatic external fun raBuildLoginRequest(username: String, password: String, apiToken: String): Array<String>?
    @JvmStatic external fun raBuildStartSessionRequest(username: String, apiToken: String, gameId: Int, gameHash: String, hardcore: Boolean): Array<String>?
    @JvmStatic external fun raBuildAwardRequest(username: String, apiToken: String, achievementId: Int, hardcore: Boolean, gameHash: String): Array<String>?
    @JvmStatic external fun raBuildLboardRequest(username: String, apiToken: String, lboardId: Int, score: Int, gameHash: String): Array<String>?
    @JvmStatic external fun raBuildPingRequest(username: String, apiToken: String, gameId: Int, richPresence: String, gameHash: String, hardcore: Boolean): Array<String>?
    @JvmStatic external fun raGetLoadedRomHash(ctx: Long): String?

    const val FSR_QUALITY_NATIVE = 0
    const val FSR_QUALITY_SUPER_QUALITY = 1
    const val FSR_QUALITY_ULTRA = 1
    const val FSR_QUALITY_QUALITY = 2
    const val FSR_QUALITY_BALANCED = 3
    const val FSR_QUALITY_PERFORMANCE = 4
    const val FSR_QUALITY_ULTRA_PERFORMANCE = 5

    const val DEPTH_3D_OFF = 0
    const val DEPTH_3D_GYRO_PARALLAX = 1
    const val DEPTH_3D_ANAGLYPH = 2
    const val DEPTH_3D_SBS_XR = 3

    @JvmStatic external fun nativeGetVulkanInfo(): String
    @JvmStatic external fun nativeGetVulkanInfoWithDriver(customDriverPath: String, nativeLibDir: String, tmpDir: String): String
    @JvmStatic external fun nativeGetGlesVersion(): String
    @JvmStatic external fun nativeSetPostProcess(fsrMode: Int, rcasSharpness: Float, fsrQuality: Int, frameGenEnabled: Boolean)
    @JvmStatic external fun nativeSetFrameGenAlpha(alpha: Float)
    @JvmStatic external fun nativeSetDepth3d(mode: Int, strength: Float)
    @JvmStatic external fun nativeSetDepth3dTilt(tiltX: Float, tiltY: Float)
    @JvmStatic external fun nativeRenderPostProcessPreview(
        srcRgba: IntArray,
        w: Int,
        h: Int,
        filterMode: Int,
        ccMode: Int,
        dstRgba: IntArray,
        dstW: Int,
        dstH: Int,
    ): Int

    // Step 1.3 Part B: Unified Netplay (Local / LAN / Internet / Local-over-Internet)
    const val NETPLAY_MODE_NONE = 0
    const val NETPLAY_MODE_LOCAL = 1
    const val NETPLAY_MODE_LAN_HOST = 2
    const val NETPLAY_MODE_LAN_CLIENT = 3
    const val NETPLAY_MODE_INTERNET_HOST = 4
    const val NETPLAY_MODE_INTERNET_CLIENT = 5
    const val NETPLAY_MODE_LOCAL_NET_HOST = 6
    const val NETPLAY_MODE_LOCAL_NET_CLIENT = 7

    @JvmStatic external fun nativeNetplayStartLocal(handle: Long, gameTitle: String): Int
    @JvmStatic external fun nativeNetplayStartLanHost(handle: Long, gameTitle: String, roomName: String, tcpPort: Int): Int
    @JvmStatic external fun nativeNetplayStartLanClient(handle: Long, hostIp: String, tcpPort: Int): Int
    @JvmStatic external fun nativeNetplayStartInternet(handle: Long, mode: Int, roomCode: String, playerSlot: Int, gameTitle: String): Int
    @JvmStatic external fun nativeNetplayDiscoverLan(timeoutMs: Int): Array<String>?
    @JvmStatic external fun nativeNetplayPushRelayPacket(handle: Long, frame: Int, channel: Int, playerSlot: Int, flags: Int, payload: ByteArray?): Int
    @JvmStatic external fun nativeNetplaySendInput(handle: Long, frame: Int, playerSlot: Int, padMask: Int): Int
    @JvmStatic external fun nativeNetplayPollInput(handle: Long, outFrameSlotMask: IntArray): Int
    @JvmStatic external fun nativeNetplaySyncState(handle: Long): Int
    @JvmStatic external fun nativeNetplayGetStatus(handle: Long): String?
    @JvmStatic external fun nativeNetplayStop(handle: Long)
    @JvmStatic external fun nativeNetplaySetRelayInfo(handle: Long, playerCount: Int, pingMs: Int): Int
    @JvmStatic external fun nativeNetplayPollOutboundRelay(handle: Long, outMeta4: IntArray, outPayload: ByteArray): Int

    data class NetplayStatusInfo(
        val mode: Int = NETPLAY_MODE_NONE,
        val active: Boolean = false,
        val connected: Boolean = false,
        val playerSlot: Int = 0,
        val playerCount: Int = 1,
        val pingMs: Int = 0,
        val txPackets: Long = 0L,
        val rxPackets: Long = 0L,
        val roomCode: String = "",
        val statusText: String = "",
    )

    data class NetplayLanRoomInfo(
        val hostIp: String,
        val port: Int,
        val roomName: String,
        val emulator: String,
        val gameTitle: String,
        val playerCount: Int,
    )

    fun parseNetplayStatus(raw: String?): NetplayStatusInfo {
        if (raw.isNullOrBlank()) return NetplayStatusInfo()
        val p = raw.split('|')
        if (p.size < 10) return NetplayStatusInfo(statusText = raw)
        return NetplayStatusInfo(
            mode = p[0].toIntOrNull() ?: NETPLAY_MODE_NONE,
            active = (p[1].toIntOrNull() ?: 0) != 0,
            connected = (p[2].toIntOrNull() ?: 0) != 0,
            playerSlot = p[3].toIntOrNull() ?: 0,
            playerCount = p[4].toIntOrNull() ?: 1,
            pingMs = p[5].toIntOrNull() ?: 0,
            txPackets = p[6].toLongOrNull() ?: 0L,
            rxPackets = p[7].toLongOrNull() ?: 0L,
            roomCode = p[8],
            statusText = p[9],
        )
    }

    fun parseNetplayLanRooms(arr: Array<String>?): List<NetplayLanRoomInfo> {
        if (arr == null || arr.isEmpty()) return emptyList()
        return arr.mapNotNull { line ->
            val p = line.split('|')
            if (p.size < 6) return@mapNotNull null
            NetplayLanRoomInfo(
                hostIp = p[0],
                port = p[1].toIntOrNull() ?: 55435,
                roomName = p[2],
                emulator = p[3],
                gameTitle = p[4],
                playerCount = p[5].toIntOrNull() ?: 1,
            )
        }
    }
}
