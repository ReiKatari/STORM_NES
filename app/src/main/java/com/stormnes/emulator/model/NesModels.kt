package com.stormnes.emulator.model

import kotlinx.serialization.Serializable
import ru.stormgames.nes.NativeCore

enum class ConsoleSystem(
    val label: String,
    val fullName: String,
    val linkedGroup: String,
) {
    NES("Nintendo Entertainment System", "Nintendo Entertainment System", "nes_family"),
    FAMICOM("Nintendo Family Computer", "Nintendo Family Computer", "nes_family"),
    FDS("Nintendo Famicom Disk System", "Nintendo Famicom Disk System", "fds"),
    DENDY("Steepler Dendy", "Steepler Dendy", "nes_family"),
    VS_SYSTEM("Nintendo Vs. System", "Nintendo Vs. System", "vs_system"),
    PLAYCHOICE10("Nintendo PlayChoice-10", "Nintendo PlayChoice-10", "playchoice10"),
    NESMAKER("NESmaker", "NESmaker", "nesmaker");

    val isArcadeSystem: Boolean
        get() = this == VS_SYSTEM || this == PLAYCHOICE10

    val nativeId: Int
        get() = when (this) {
            NES -> NativeCore.PLATFORM_NES
            FAMICOM -> NativeCore.PLATFORM_FAMICOM
            FDS -> NativeCore.PLATFORM_FDS
            DENDY -> NativeCore.PLATFORM_DENDY
            VS_SYSTEM -> NativeCore.PLATFORM_VS_SYSTEM
            PLAYCHOICE10 -> NativeCore.PLATFORM_PLAYCHOICE10
            NESMAKER -> NativeCore.PLATFORM_NESMAKER
        }

    fun matchesLinkedGroup(other: ConsoleSystem): Boolean =
        this == other || linkedGroup == other.linkedGroup

    companion object {
        fun fromPlatform(platform: Int): ConsoleSystem = when (platform) {
            NativeCore.PLATFORM_FAMICOM -> FAMICOM
            NativeCore.PLATFORM_FDS -> FDS
            NativeCore.PLATFORM_DENDY -> DENDY
            NativeCore.PLATFORM_VS_SYSTEM -> VS_SYSTEM
            NativeCore.PLATFORM_PLAYCHOICE10 -> PLAYCHOICE10
            NativeCore.PLATFORM_NESMAKER -> NESMAKER
            else -> NES
        }
    }
}

enum class RomFilter {
    ALL,
    FAVORITES,
    RECENTLY_PLAYED,
    UNPLAYED,
    HAS_SAVES,
    NES,
    FAMICOM,
    FDS,
    DENDY,
    VS_SYSTEM,
    PLAYCHOICE10,
    NESMAKER,
    RUS_TRANSLATIONS,
    RETRO_ACHIEVEMENTS;

    val targetSystem: ConsoleSystem?
        get() = when (this) {
            NES -> ConsoleSystem.NES
            FAMICOM -> ConsoleSystem.FAMICOM
            FDS -> ConsoleSystem.FDS
            DENDY -> ConsoleSystem.DENDY
            VS_SYSTEM -> ConsoleSystem.VS_SYSTEM
            PLAYCHOICE10 -> ConsoleSystem.PLAYCHOICE10
            NESMAKER -> ConsoleSystem.NESMAKER
            else -> null
        }

    val linkedGroup: String?
        get() = targetSystem?.linkedGroup

    fun matchesPlatform(platform: Int): Boolean {
        val group = linkedGroup ?: return true
        return ConsoleSystem.fromPlatform(platform).linkedGroup == group
    }
}

enum class RomSortMode {
    TITLE,
    RECENT,
    PLATFORM,
    PLAY_TIME,
}

enum class RomViewMode {
    GRID,
    LIST,
}

enum class OverlayLayoutPreset(val key: String) {
    CLASSIC_HANDHELD("classic_handheld"),
    WIDE_GRIP("wide_grip"),
    COMPACT_MINIMAL("compact_minimal"),
    FLOATING_GLASS("floating_glass"),
    CUSTOM("custom");

    companion object {
        fun fromKey(key: String?): OverlayLayoutPreset =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: CLASSIC_HANDHELD
    }
}

enum class RightStickMapping(val key: String) {
    DPAD("dpad"),
    AB_LR("ab_lr"),
    TURBO_AB("turbo_ab"),
    HOTKEYS("hotkeys");

    companion object {
        fun fromKey(key: String?): RightStickMapping =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: AB_LR
    }
}

@Serializable
data class CustomControlPos(
    val xFraction: Float,
    val yFraction: Float,
    val scale: Float = 1.0f,
)

@Serializable
data class OrientationControlsLayout(
    val dpadPos: CustomControlPos,
    val abPos: CustomControlPos,
    val btnAPos: CustomControlPos,
    val btnBPos: CustomControlPos,
    val selectPos: CustomControlPos,
    val startPos: CustomControlPos,
    val lPos: CustomControlPos,
    val rPos: CustomControlPos,
    val menuBtnPos: CustomControlPos,
    val rewindBtnPos: CustomControlPos,
    val fastForwardBtnPos: CustomControlPos,
    val quickSaveBtnPos: CustomControlPos,
    val quickLoadBtnPos: CustomControlPos,
    val screenshotBtnPos: CustomControlPos = CustomControlPos(0.91f, 0.485f, 1.0f),
    val turboAPos: CustomControlPos = CustomControlPos(0.900f, 0.635f, 1.0f),
    val turboBPos: CustomControlPos = CustomControlPos(0.730f, 0.690f, 1.0f),
    val rightStickPos: CustomControlPos = CustomControlPos(0.640f, 0.840f, 1.0f),
) {
    companion object {
        fun defaultPortrait(system: ConsoleSystem = ConsoleSystem.NES): OrientationControlsLayout {
            val qy = 0.485f
            val isDendy = system == ConsoleSystem.DENDY
            val abY = if (isDendy) 0.790f else 0.785f
            val turboY = abY - 0.120f
            return OrientationControlsLayout(
                dpadPos = CustomControlPos(0.195f, 0.775f, 1.0f),
                abPos = CustomControlPos(0.815f, abY, 1.0f),
                // Authentic horizontal B (left) and A (right) on the same Y row (dy = 0)
                btnAPos = CustomControlPos(0.900f, abY, 1.0f),
                btnBPos = CustomControlPos(0.730f, abY, 1.0f),
                // Centered SELECT / START pair like NES-004 / HVC-001
                selectPos = CustomControlPos(0.405f, 0.925f, 1.0f),
                startPos = CustomControlPos(0.595f, 0.925f, 1.0f),
                lPos = CustomControlPos(0.170f, 0.595f, 1.0f),
                rPos = CustomControlPos(0.830f, 0.595f, 1.0f),
                rewindBtnPos = CustomControlPos(0.090f, qy, 1.0f),
                fastForwardBtnPos = CustomControlPos(0.254f, qy, 1.0f),
                menuBtnPos = CustomControlPos(0.418f, qy, 1.0f),
                quickSaveBtnPos = CustomControlPos(0.582f, qy, 1.0f),
                quickLoadBtnPos = CustomControlPos(0.746f, qy, 1.0f),
                screenshotBtnPos = CustomControlPos(0.910f, qy, 1.0f),
                // Authentic Dendy 2x2 grid: TB directly above B, TA directly above A
                turboAPos = CustomControlPos(0.900f, turboY, 1.0f),
                turboBPos = CustomControlPos(0.730f, turboY, 1.0f),
                rightStickPos = CustomControlPos(0.640f, 0.840f, 1.0f),
            )
        }

        fun defaultLandscape(system: ConsoleSystem = ConsoleSystem.NES): OrientationControlsLayout {
            val abY = 0.735f
            val turboY = 0.565f
            return OrientationControlsLayout(
                dpadPos = CustomControlPos(0.082f, 0.665f, 0.88f),
                abPos = CustomControlPos(0.902f, abY, 0.94f),
                btnAPos = CustomControlPos(0.945f, abY, 0.94f),
                btnBPos = CustomControlPos(0.858f, abY, 0.94f),
                selectPos = CustomControlPos(0.082f, 0.915f, 1.0f),
                startPos = CustomControlPos(0.918f, 0.915f, 1.0f),
                lPos = CustomControlPos(0.082f, 0.275f, 1.0f),
                rPos = CustomControlPos(0.918f, 0.275f, 1.0f),
                menuBtnPos = CustomControlPos(0.028f, 0.105f, 1.0f),
                rewindBtnPos = CustomControlPos(0.080f, 0.105f, 1.0f),
                fastForwardBtnPos = CustomControlPos(0.132f, 0.105f, 1.0f),
                quickSaveBtnPos = CustomControlPos(0.868f, 0.105f, 1.0f),
                quickLoadBtnPos = CustomControlPos(0.920f, 0.105f, 1.0f),
                screenshotBtnPos = CustomControlPos(0.972f, 0.105f, 1.0f),
                turboAPos = CustomControlPos(0.945f, turboY, 0.94f),
                turboBPos = CustomControlPos(0.858f, turboY, 0.94f),
                rightStickPos = CustomControlPos(0.880f, 0.420f, 0.90f),
            )
        }
    }
}

@Serializable
data class ScreenRectConfig(
    val useCustom: Boolean = false,
    val screenPreset: Int = 0, // 0=Inside 3D Skin/Bezel, 1=Max Aspect Fit, 2=Fullscreen Edge-to-Edge, 3=Integer Pixel-Perfect, 4=Free Custom
    val hideSkinInFullscreen: Boolean = true,
    val centerX: Float = 0.50f,
    val centerY: Float = 0.30f,
    val widthFraction: Float = 0.92f,
    val heightFraction: Float = 0.46f,
    val aspectMode: Int = 0, // 0=Fit Original, 1=Integer, 2=Stretch, 3=Free Custom
    val rotationDeg: Int = 0, // 0, 90, 180, 270
)

val DEFAULT_HOTKEY_ORDER: List<String> = listOf(
    "MENU",
    "QUICK_SAVE",
    "QUICK_LOAD",
    "FAST_FORWARD",
    "REWIND",
    "SCREENSHOT",
    "STICK_TOGGLE",
    "SWAP_SIDES",
)

@Serializable
data class SystemOverlayProfile(
    val layoutVersion: Int = 10,
    val layoutPreset: String = OverlayLayoutPreset.CLASSIC_HANDHELD.key,
    val buttonStyle: String = "storm_neon",
    val customAccentColorHex: String = "",
    val stickStyle: String = "classic",
    val hotkeyStyle: String = "circle",
    val hotkeyDisplayMode: String = "docked",
    val hotkeyPlacement: String = "pinned_bar",
    val hotkeyOrder: List<String> = DEFAULT_HOTKEY_ORDER,
    val hotkeyScale: Float = 1.0f,
    val dpadStyle: String = "sculpted",
    val famicomTwoPlayerView: Boolean = false,
    val buttonIconOverrides: Map<String, String> = emptyMap(),
    val uiThemeKey: String = "",
    val shaderOverlay: Int = NativeCore.FILTER_NEAREST,
    val retroArchShaderPath: String = "",
    val bezelStyle: String = "none",
    val customBezelPath: String = "",
    val bezelDimmingPercent: Int = 100,
    val opacityPercent: Int = 78,
    val scalePercent: Int = 100,
    val hapticsEnabled: Boolean = true,
    val showDpad: Boolean = true,
    val showABButtons: Boolean = true,
    val showStartSelect: Boolean = true,
    val showPlatformActions: Boolean = true, // Mic on Famicom, Disk Flip/Eject on FDS, Coin on Vs./PC10
    val showShoulders: Boolean = false, // Legacy alias
    val showQuickStrip: Boolean = true,
    val showMenuBtn: Boolean = true,
    val showRewindBtn: Boolean = true,
    val showFastForwardBtn: Boolean = true,
    val showQuickSaveBtn: Boolean = true,
    val showQuickLoadBtn: Boolean = true,
    val showScreenshotBtn: Boolean = true,
    val showStickToggleBtn: Boolean = true,
    val showSwapSidesBtn: Boolean = true,
    val separateABButtons: Boolean = false,
    val abSpacingPercent: Int = 132,
    val leftControlMode: Int = 0, // 0=D-Pad, 1=Visible Analog Stick, 2=Invisible Floating Stick
    val useAnalogStick: Boolean = false,
    val swapDpadAndStick: Boolean = false,
    val showRightStick: Boolean = false,
    val rightStickMapping: String = RightStickMapping.AB_LR.key,
    val showTurboButtons: Boolean = true,
    val portraitScreen: ScreenRectConfig = ScreenRectConfig(
        useCustom = false, screenPreset = 0, hideSkinInFullscreen = true, centerX = 0.50f, centerY = 0.30f, widthFraction = 0.94f, heightFraction = 0.43f, aspectMode = 0, rotationDeg = 0,
    ),
    val landscapeScreen: ScreenRectConfig = ScreenRectConfig(
        useCustom = false, screenPreset = 0, hideSkinInFullscreen = true, centerX = 0.50f, centerY = 0.50f, widthFraction = 1.0f, heightFraction = 1.0f, aspectMode = 0, rotationDeg = 0,
    ),
    val portraitControls: OrientationControlsLayout = OrientationControlsLayout.defaultPortrait(),
    val landscapeControls: OrientationControlsLayout = OrientationControlsLayout.defaultLandscape(),
    val dpadPos: CustomControlPos = CustomControlPos(0.102f, 0.665f, 1.0f),
    val abPos: CustomControlPos = CustomControlPos(0.895f, 0.725f, 1.0f),
    val btnAPos: CustomControlPos = CustomControlPos(0.938f, 0.682f, 1.0f),
    val btnBPos: CustomControlPos = CustomControlPos(0.852f, 0.768f, 1.0f),
    val startSelectPos: CustomControlPos = CustomControlPos(0.500f, 0.922f, 1.0f),
    val lPos: CustomControlPos = CustomControlPos(0.095f, 0.275f, 1.0f),
    val rPos: CustomControlPos = CustomControlPos(0.905f, 0.275f, 1.0f),
    val quickStripPos: CustomControlPos = CustomControlPos(0.500f, 0.068f, 1.0f),
) {
    fun effectiveHotkeyPlacement(): String = when {
        hotkeyPlacement.equals("minimal", ignoreCase = true) -> "minimal"
        hotkeyPlacement.equals("floating", ignoreCase = true) -> "floating"
        hotkeyDisplayMode.equals("floating", ignoreCase = true) &&
            hotkeyPlacement.equals("pinned_bar", ignoreCase = true) -> "floating"
        else -> "pinned_bar"
    }

    fun normalizedHotkeyOrder(): List<String> {
        val known = DEFAULT_HOTKEY_ORDER.toSet()
        val seen = LinkedHashSet<String>(DEFAULT_HOTKEY_ORDER.size)
        hotkeyOrder.forEach { raw ->
            val key = raw.trim().uppercase()
            if (key in known) seen.add(key)
        }
        DEFAULT_HOTKEY_ORDER.forEach { seen.add(it) }
        return seen.toList()
    }

    fun effectiveLeftControlMode(system: ConsoleSystem? = null): Int {
        val raw = when {
            leftControlMode in 0..2 -> if (leftControlMode == 0 && useAnalogStick) 1 else leftControlMode
            else -> if (useAnalogStick) 1 else 0
        }
        return if (system?.isArcadeSystem == true && raw == 0) 1 else raw
    }

    fun nextLeftControlMode(system: ConsoleSystem): Int {
        val cur = effectiveLeftControlMode(system)
        return if (system.isArcadeSystem) {
            if (cur == 2) 1 else 2
        } else {
            (cur + 1) % 3
        }
    }

    fun effectiveDpadStyle(system: ConsoleSystem): String {
        val normalized = dpadStyle.trim().lowercase()
        return when (normalized) {
            "classic" -> "classic"
            else -> "sculpted"
        }
    }

    companion object {
        fun defaultFor(system: ConsoleSystem): SystemOverlayProfile {
            val isArcade = system == ConsoleSystem.VS_SYSTEM || system == ConsoleSystem.PLAYCHOICE10
            val isDendy = system == ConsoleSystem.DENDY
            return SystemOverlayProfile(
                layoutVersion = 12,
                hotkeyDisplayMode = "docked",
                hotkeyPlacement = "pinned_bar",
                hotkeyOrder = DEFAULT_HOTKEY_ORDER,
                hotkeyScale = 1.0f,
                dpadStyle = "sculpted",
                leftControlMode = if (isArcade) 1 else 0,
                useAnalogStick = isArcade,
                showTurboButtons = isDendy,
                portraitControls = OrientationControlsLayout.defaultPortrait(system),
                landscapeControls = OrientationControlsLayout.defaultLandscape(system),
            )
        }
    }
}

@Serializable
data class CheatItem(
    val id: String,
    val name: String,
    val code: String,
    val enabled: Boolean = true,
)

private val YEAR_TAG_REGEX = Regex("""\s*[\(\[]\s*(?:19|20)\d{2}\b.*""")
private val BRACKET_TAG_REGEX = Regex("""\s*[\(\[].*""")

@Serializable
data class RomEntry(
    val uriString: String,
    val fileName: String,
    val internalTitle: String,
    val platform: Int,
    val gameCode: String,
    val region: String,
    val crc32: Long,
    val md5: String,
    val romSize: Long,
    val hwFlags: Int,
    val mapper: Int = 0,
    val prgKb: Int = 0,
    val chrKb: Int = 0,
    val isFavorite: Boolean = false,
    val coreOverride: Int = -1,
    val softPatchUri: String = "",
    val customName: String = "",
    val lastPlayedEpochMs: Long = 0L,
    val totalPlaySeconds: Long = 0L,
    val isCloudSgw: Boolean = false,
    val sgwGameId: Int = 0,
    val sgwReleaseId: Int = 0,
    val sgwDownloadUrl: String = "",
    val sgwFallbackUrls: List<String> = emptyList(),
    val sgwCoverUrl: String? = null,
    val sgwIsStormTeam: Boolean = false,
    val sgwTranslator: String = "",
    val sgwVersion: String = "",
) {
    val isLocalRom: Boolean get() = !isCloudSgw && !uriString.startsWith("sgw://")
    @kotlinx.serialization.Transient
    var cachedStorageKey: String? = null

    val consoleSystem: ConsoleSystem get() = ConsoleSystem.fromPlatform(platform)

    val platformLabel: String get() = ConsoleSystem.fromPlatform(platform).fullName

    val fileExtension: String get() {
        val ext = fileName.substringAfterLast('.', "").trim()
        return if (ext.isNotBlank() && ext.length <= 8) ".${ext.uppercase()}" else "-"
    }

    val displayTitle: String get() {
        ArcadeTitleResolver.resolveOrNull(fileName)?.let { return it }
        val base = fileName.substringBeforeLast('.').replace('_', ' ').replace(Regex("""\s+"""), " ").trim()
        return if (base.isNotBlank()) base else internalTitle.ifBlank { fileName.replace('_', ' ') }
    }

    val cleanTitleBeforeYear: String get() {
        val raw = displayTitle
        val yearMatch = YEAR_TAG_REGEX.find(raw)
        val cut = if (yearMatch != null) {
            raw.substring(0, yearMatch.range.first)
        } else {
            raw.replace(BRACKET_TAG_REGEX, "")
        }
        val trimmed = cut.trim().trimEnd('-', '_').trim()
        return trimmed.ifBlank { raw }
    }

    fun formattedTitle(useInternalTitle: Boolean): String =
        customName.trim().ifBlank {
            if (useInternalTitle && internalTitle.isNotBlank()) internalTitle else displayTitle
        }

    val hasBattery: Boolean get() = (hwFlags and NativeCore.HW_BATTERY) != 0
    val hasFds: Boolean get() = (hwFlags and NativeCore.HW_FDS) != 0
    val hasZapper: Boolean get() = (hwFlags and NativeCore.HW_ZAPPER) != 0
    val hasFourScore: Boolean get() = (hwFlags and NativeCore.HW_FOUR_SCORE) != 0
    val hasExpAudio: Boolean get() = (hwFlags and NativeCore.HW_EXP_AUDIO) != 0
    val hasVsSystem: Boolean get() = (hwFlags and NativeCore.HW_VS_SYSTEM) != 0
    val hasPlayChoice: Boolean get() = (hwFlags and NativeCore.HW_PLAYCHOICE) != 0
    val hasPalTiming: Boolean get() = (hwFlags and NativeCore.HW_PAL_TIMING) != 0
}

@Serializable
data class NesCoreConfig(
    val stormCompilerMode: Int = NativeCore.COMPILER_AUTO,
    val enableStormCompiler: Boolean = true,
    val regionMode: Int = NativeCore.REGION_AUTO,
    val nesPalette: Int = NativeCore.NES_PALETTE_DEFAULT,
    val removeSpriteLimit: Boolean = false,
    val overclockMode: Int = 0, // 0=Off, 1=2x Postrender, 2=2x VBlank
    val expAudioVrc6: Int = 100,
    val expAudioVrc7: Int = 100,
    val expAudioFds: Int = 100,
    val expAudioMmc5: Int = 100,
    val expAudioN163: Int = 100,
    val fourScoreMode: Int = 0, // 0=Auto, 1=Force On, 2=Off
    val zapperMode: Int = 0, // 0=Auto, 1=Port2 Zapper, 2=Off
    val expansionDevice: Int = NativeCore.EXP_DEVICE_AUTO,
    val fdsAutoInsert: Boolean = true,
    val biosFdsPath: String = "",
    val overscanCrop: Boolean = false,
    val colorCorrectionMode: Int = NativeCore.CC_DISABLED,
    val videoFilter: Int = NativeCore.FILTER_CRT_SCANLINES,
    val aspectMode: Int = 0, // 0=Fit Aspect (4:3), 1=Integer, 2=Stretch
    val audioHighpassMode: Int = NativeCore.HIGHPASS_ACCURATE,
    val audioInterpMode: Int = NativeCore.INTERP_HERMITE,
    val channelVolumes: List<Float> = listOf(1f, 1f, 1f, 1f, 1f, 1f),
    val masterVolume: Float = 1.0f,
    val audioMuted: Boolean = false,
    val runAheadFrames: Int = 0,
    val rewindEnabled: Boolean = true,
    val rewindBufferMb: Int = 16,
    val rewindInterval: Int = 1,
    val dynamicRateControl: Boolean = true,
    val drcMaxSkew: Float = 0.005f,
    val fastForwardMultiplier: Float = 2.0f,
    val rewindSpeedMultiplier: Float = 1.0f,
    val showBootSplash: Boolean = false,
    val showTranslateButton: Boolean = false, // Hidden by default

    // Cover & Badge toggles
    val showLibretroCovers: Boolean = true,
    val showRaCovers: Boolean = false,
    val showPlatformBadge: Boolean = false,
    val showRegionBadge: Boolean = true,
    val showHardwareBadges: Boolean = true,
    val showRaBadge: Boolean = true,
    val romDisplayNameMode: Int = 0,

    // Graphics, Vulkan, Upscaling, AMD FSR & Device Optimization
    val graphicsBackend: Int = 1, // 0=OpenGL, 1=Vulkan
    val customVulkanDriverPath: String = "",
    val resolutionScale: Int = 1,
    val upscaleMode: Int = NativeCore.UPSCALE_NONE,
    val fsrSharpness: Int = 65,
    val fsrQualityMode: Int = 1,
    val frameGenerationEnabled: Boolean = false,
    val depth3dMode: Int = 0,
    val depth3dStrength: Int = 50,
    val cpuOverclockPct: Int = 100,
    val frameSkip: Int = 0,
    val optimizationProfile: Int = -1,

    // App language, Orientation, Pause Menu, Auto-Update
    val appLanguage: String = "system",
    val appOrientation: String = "auto",
    val extendedPauseMenu: Boolean = false,
    val autoCheckUpdates: Boolean = true,
    val updateChannel: String = "stable",
    val updateSourcePref: String = "auto",
    val autoCheckGameUpdates: Boolean = true,

    // HUD, Audio & Auto-save defaults
    val showFpsCounter: Boolean = false,
    val fpsCounterPosition: Int = 0,
    val muteAudioOnFastForward: Boolean = false,
    val audioLatencyMs: Int = 48,
    val autoSaveOnExit: Boolean = true,
    val autoLoadOnStart: Boolean = false,
    val periodicAutoSaveMin: Int = 0,
    val consoleSkinEnabled: Boolean = false,
    val autoSkinBezelOrientation: Boolean = false,
    val turboRateHz: Int = 15,
    val showTouchControls: Boolean = true,
    val hideTouchOnGamepad: Boolean = true,
    val keepHotkeysOnGamepad: Boolean = false,
    val fastForwardMode: String = FastForwardMode.TOGGLE.prefValue,
    val screenViewLocked: Boolean = false,
    val sgwDirectPlayEnabled: Boolean = false,
    val swapPlayer1And2Ports: Boolean = false,
    val player1DeadzonePercent: Int = 30,
    val player2DeadzonePercent: Int = 30,
    val player1DeviceDescriptor: String = "",
    val player2DeviceDescriptor: String = "",
    val player2TurboRateHz: Int = 15,
    val player2VibrationEnabled: Boolean = true,
    val player2RightStickMapping: String = RightStickMapping.AB_LR.key,
    val audioStereoPanorama: Int = 0,
    val tvCalibrationMode: String = "off",
    val tvCalibrationAsBackground: Boolean = false,
)

enum class FastForwardMode(val prefValue: String) {
    TOGGLE("toggle"),
    HOLD("hold");

    companion object {
        fun fromPrefValue(value: String?): FastForwardMode =
            entries.firstOrNull { it.prefValue.equals(value?.trim(), ignoreCase = true) } ?: TOGGLE
    }
}

object GamepadAxisBinding {
    const val AXIS_FLAG: Int = 0x40000000
    const val NEGATIVE_FLAG: Int = 0x20000000
    private const val AXIS_MASK: Int = 0x0000FFFF
    const val PRESS_THRESHOLD: Float = 0.45f
    const val RELEASE_THRESHOLD: Float = 0.30f
    const val CAPTURE_THRESHOLD: Float = 0.50f

    fun encode(axis: Int, positive: Boolean): Int {
        val sign = if (positive) 0 else NEGATIVE_FLAG
        return AXIS_FLAG or sign or (axis and AXIS_MASK)
    }

    fun isAxis(code: Int): Boolean = code != 0 && (code and AXIS_FLAG) != 0

    fun axisCode(code: Int): Int = code and AXIS_MASK

    fun isPositive(code: Int): Boolean = (code and NEGATIVE_FLAG) == 0

    fun isTriggerAxis(axis: Int): Boolean =
        axis == android.view.MotionEvent.AXIS_LTRIGGER ||
            axis == android.view.MotionEvent.AXIS_RTRIGGER ||
            axis == android.view.MotionEvent.AXIS_BRAKE ||
            axis == android.view.MotionEvent.AXIS_GAS

    fun normalizeAxisValue(axis: Int, rawValue: Float, rangeMin: Float = 0f): Float =
        if (isTriggerAxis(axis) && rangeMin < -0.5f) {
            ((rawValue + 1.0f) * 0.5f).coerceIn(0.0f, 1.0f)
        } else {
            rawValue
        }

    fun computeCaptureBaseline(axis: Int, rawValue: Float, rangeMin: Float = 0f): Float {
        val resting = if (isTriggerAxis(axis) && rangeMin < -0.5f) rangeMin else 0.0f
        return if (kotlin.math.abs(rawValue - resting) < 0.35f) rawValue else resting
    }

    fun resolveCapturedAxis(
        axis: Int,
        rawValue: Float,
        baseline: Float,
        threshold: Float = CAPTURE_THRESHOLD,
    ): Int? {
        val delta = rawValue - baseline
        val trigger = isTriggerAxis(axis)
        val deflected = if (trigger) delta >= threshold else kotlin.math.abs(delta) >= threshold
        return if (deflected) encode(axis, trigger || delta >= 0.0f) else null
    }

    fun isAxisActive(
        encoded: Int,
        rawValue: Float,
        wasActive: Boolean,
        rangeMin: Float = 0f,
        pressThreshold: Float = PRESS_THRESHOLD,
        releaseThreshold: Float = RELEASE_THRESHOLD,
    ): Boolean {
        if (!isAxis(encoded)) return false
        val axis = axisCode(encoded)
        val threshold = if (wasActive) releaseThreshold else pressThreshold
        val norm = normalizeAxisValue(axis, rawValue, rangeMin)
        if (isTriggerAxis(axis)) {
            return norm >= threshold
        }
        return if (isPositive(encoded)) norm >= threshold else norm <= -threshold
    }

    fun label(code: Int): String = formatAxisChip(code)

    fun formatAxisChip(code: Int): String {
        if (!isAxis(code)) return ""
        val axis = axisCode(code)
        val pos = isPositive(code)
        return when (axis) {
            android.view.MotionEvent.AXIS_Z -> if (pos) "RS ->" else "RS <-"
            android.view.MotionEvent.AXIS_RZ -> if (pos) "RS down" else "RS up"
            android.view.MotionEvent.AXIS_RX -> if (pos) "RX ->" else "RX <-"
            android.view.MotionEvent.AXIS_RY -> if (pos) "RY down" else "RY up"
            android.view.MotionEvent.AXIS_X -> if (pos) "LS ->" else "LS <-"
            android.view.MotionEvent.AXIS_Y -> if (pos) "LS down" else "LS up"
            android.view.MotionEvent.AXIS_HAT_X -> if (pos) "HAT ->" else "HAT <-"
            android.view.MotionEvent.AXIS_HAT_Y -> if (pos) "HAT down" else "HAT up"
            android.view.MotionEvent.AXIS_LTRIGGER,
            android.view.MotionEvent.AXIS_BRAKE -> "LT"
            android.view.MotionEvent.AXIS_RTRIGGER,
            android.view.MotionEvent.AXIS_GAS -> "RT"
            else -> {
                val name = android.view.MotionEvent.axisToString(axis).removePrefix("AXIS_")
                if (pos) "$name +" else "$name -"
            }
        }
    }
}

enum class PhysicalAction(val defaultKeyCode: Int, val coreKeyMask: Int = 0, val isTurbo: Boolean = false) {
    UP(android.view.KeyEvent.KEYCODE_DPAD_UP, NativeCore.KEY_UP),
    DOWN(android.view.KeyEvent.KEYCODE_DPAD_DOWN, NativeCore.KEY_DOWN),
    LEFT(android.view.KeyEvent.KEYCODE_DPAD_LEFT, NativeCore.KEY_LEFT),
    RIGHT(android.view.KeyEvent.KEYCODE_DPAD_RIGHT, NativeCore.KEY_RIGHT),
    A(android.view.KeyEvent.KEYCODE_BUTTON_A, NativeCore.KEY_A),
    B(android.view.KeyEvent.KEYCODE_BUTTON_B, NativeCore.KEY_B),
    TURBO_A(android.view.KeyEvent.KEYCODE_BUTTON_X, NativeCore.KEY_A, isTurbo = true),
    TURBO_B(android.view.KeyEvent.KEYCODE_BUTTON_Y, NativeCore.KEY_B, isTurbo = true),
    START(android.view.KeyEvent.KEYCODE_BUTTON_START, NativeCore.KEY_START),
    SELECT(android.view.KeyEvent.KEYCODE_BUTTON_SELECT, NativeCore.KEY_SELECT),
    DISK_FLIP(android.view.KeyEvent.KEYCODE_BUTTON_L1, NativeCore.KEY_DISK_FLIP),
    DISK_EJECT(android.view.KeyEvent.KEYCODE_BUTTON_R1, NativeCore.KEY_DISK_EJECT),
    MIC(android.view.KeyEvent.KEYCODE_BUTTON_THUMBL, NativeCore.KEY_MIC),
    COIN(android.view.KeyEvent.KEYCODE_BUTTON_THUMBR, NativeCore.KEY_COIN),
    POWER(0, NativeCore.KEY_POWER),
    FAST_FORWARD(android.view.KeyEvent.KEYCODE_BUTTON_R2),
    HOLD_FAST_FORWARD(0),
    REWIND(android.view.KeyEvent.KEYCODE_BUTTON_L2),
    SLOW_MOTION(0),
    FRAME_ADVANCE(0),
    QUICK_SAVE(0),
    QUICK_LOAD(0),
    SAVE_SLOT_PREV(0),
    SAVE_SLOT_NEXT(0),
    TAKE_SCREENSHOT(0),
    OPEN_MENU(0),
    PAUSE_TOGGLE(0),
    TOGGLE_SOFT_INPUT(0),
    SCREEN_VIEW_LOCK(0),
    LOCK_ROTATION(0),
    CYCLE_LAYOUT(0),
    RESET_ROM(0),
}
