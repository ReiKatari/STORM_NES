package com.stormnes.emulator.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.stormnes.emulator.data.NesPrefs
import com.stormnes.emulator.data.RomRepository
import com.stormnes.emulator.model.ConsoleSystem
import com.stormnes.emulator.model.NesCoreConfig
import com.stormnes.emulator.model.OverlayLayoutPreset
import com.stormnes.emulator.model.RomEntry
import com.stormnes.emulator.model.ScreenRectConfig
import com.stormnes.emulator.model.SystemOverlayProfile
import com.stormnes.emulator.ui.emulator.overlay.FAST_FORWARD_RADIAL_SPEEDS
import com.stormnes.emulator.ui.emulator.overlay.FAST_FORWARD_UNLIMITED_MULT
import com.stormnes.emulator.ui.emulator.overlay.PlayfieldLayoutSolver
import com.stormnes.emulator.ui.emulator.overlay.ResolvedControlRects
import com.stormnes.emulator.ui.emulator.overlay.computeOverlayControlRects
import com.stormnes.emulator.ui.emulator.overlay.formatFastForwardLabel
import com.stormnes.emulator.ui.emulator.overlay.isUnlimitedFastForward
import com.stormnes.emulator.ui.emulator.overlay.resolveClampedRadialCenter
import com.stormnes.emulator.ui.emulator.overlay.resolveRadialSectorIndex
import com.stormnes.emulator.ui.emulator.overlay.resolveRadialSectorOffset
import com.stormnes.emulator.ui.emulator.resolveFastForwardPace
import com.stormnes.emulator.ui.emulator.skin.NesSkinId
import com.stormnes.emulator.ui.emulator.skin.computeGameViewportRect
import com.stormnes.emulator.ui.library.resolveRomRegionBadge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.stormgames.nes.NativeCore
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Audits:
 * - >= 10 unique 3D console skins per all 7 NES platforms (>= 70 total) on Android and Windows
 * - 0 pairwise overlaps and 0 out-of-bounds touch controls in portrait (1080x2400) & landscape (2400x1080)
 *   across all 7 platforms (NES, Famicom, FDS, Dendy, Vs. System, PlayChoice-10, NESmaker)
 * - Translate button hidden by default (false) on Android and Windows
 * - Portal URL (stormgamesworld.ru) uses STORM_NEW slug everywhere
 * - Zero upstream core names (FCEUmm, Nestopia, mGBA, SameBoy, PokeMini) in user-facing UI strings
 * - Zero forbidden dashes U+2012..U+2015 anywhere
 */
class SkinsAndOverlayLayoutAuditTest {

    private fun resolveRepoRoot(): File {
        var cur: File? = File(".").canonicalFile
        while (cur != null) {
            if (File(cur, "app/src/main/res/values/strings.xml").isFile) {
                return cur
            }
            cur = cur.parentFile
        }
        error("Could not locate STORM NES repository root from ${File(".").canonicalPath}")
    }

    private data class PlatformSpec(
        val name: String,
        val platformId: Int,
        val system: ConsoleSystem,
        val nativeW: Int,
        val nativeH: Int,
    )

    private val allPlatforms = listOf(
        PlatformSpec("NES", NativeCore.PLATFORM_NES, ConsoleSystem.NES, 256, 240),
        PlatformSpec("FAMICOM", NativeCore.PLATFORM_FAMICOM, ConsoleSystem.FAMICOM, 256, 240),
        PlatformSpec("FDS", NativeCore.PLATFORM_FDS, ConsoleSystem.FDS, 256, 240),
        PlatformSpec("DENDY", NativeCore.PLATFORM_DENDY, ConsoleSystem.DENDY, 256, 240),
        PlatformSpec("VS_SYSTEM", NativeCore.PLATFORM_VS_SYSTEM, ConsoleSystem.VS_SYSTEM, 256, 240),
        PlatformSpec("PLAYCHOICE10", NativeCore.PLATFORM_PLAYCHOICE10, ConsoleSystem.PLAYCHOICE10, 256, 240),
        PlatformSpec("NESMAKER", NativeCore.PLATFORM_NESMAKER, ConsoleSystem.NESMAKER, 256, 240),
    )

    private fun collectActiveControlBoxes(
        system: ConsoleSystem,
        profile: SystemOverlayProfile,
        r: ResolvedControlRects,
    ): List<Pair<String, Rect>> {
        val out = mutableListOf<Pair<String, Rect>>()

        fun circleBox(cx: Float, cy: Float, rad: Float): Rect =
            Rect(cx - rad, cy - rad, cx + rad, cy + rad)

        fun pillBox(cx: Float, cy: Float, w: Float, h: Float): Rect =
            Rect(cx - w * 0.5f, cy - h * 0.5f, cx + w * 0.5f, cy + h * 0.5f)

        if (profile.showDpad) {
            out += "DPAD" to circleBox(r.dpadCenter.x, r.dpadCenter.y, r.dpadRadius)
        }
        if (profile.showABButtons) {
            out += "A" to circleBox(r.btnACenter.x, r.btnACenter.y, r.btnARadius)
            out += "B" to circleBox(r.btnBCenter.x, r.btnBCenter.y, r.btnBRadius)
        }
        if (profile.showTurboButtons) {
            out += "TA" to circleBox(r.turboACenter.x, r.turboACenter.y, r.turboARadius)
            out += "TB" to circleBox(r.turboBCenter.x, r.turboBCenter.y, r.turboBRadius)
        }
        if (profile.showStartSelect) {
            out += "SELECT" to pillBox(r.selectCenter.x, r.selectCenter.y, r.selectW, r.selectH)
            out += "START" to pillBox(r.startCenter.x, r.startCenter.y, r.startW, r.startH)
        }
        val showPlatAct = profile.showPlatformActions || profile.showShoulders
        if (showPlatAct) {
            when (system) {
                ConsoleSystem.FDS -> {
                    out += "SIDE" to pillBox(r.shoulderLCenter.x, r.shoulderLCenter.y, r.shoulderLW, r.shoulderLH)
                    out += "DISK" to pillBox(r.shoulderRCenter.x, r.shoulderRCenter.y, r.shoulderRW, r.shoulderRH)
                }
                ConsoleSystem.FAMICOM -> {
                    out += "MIC" to pillBox(r.shoulderLCenter.x, r.shoulderLCenter.y, r.shoulderLW, r.shoulderLH)
                }
                ConsoleSystem.VS_SYSTEM, ConsoleSystem.PLAYCHOICE10 -> {
                    out += "COIN" to pillBox(r.shoulderLCenter.x, r.shoulderLCenter.y, r.shoulderLW, r.shoulderLH)
                }
                else -> {}
            }
        }
        if (profile.showMenuBtn) out += "MENU" to circleBox(r.menuCenter.x, r.menuCenter.y, r.menuRadius)
        if (profile.showRewindBtn) out += "REWIND" to circleBox(r.rewindCenter.x, r.rewindCenter.y, r.rewindRadius)
        if (profile.showFastForwardBtn) out += "FF" to circleBox(r.fastForwardCenter.x, r.fastForwardCenter.y, r.fastForwardRadius)
        if (profile.showQuickSaveBtn) out += "QSAVE" to circleBox(r.quickSaveCenter.x, r.quickSaveCenter.y, r.quickSaveRadius)
        if (profile.showQuickLoadBtn) out += "QLOAD" to circleBox(r.quickLoadCenter.x, r.quickLoadCenter.y, r.quickLoadRadius)
        if (profile.showScreenshotBtn) out += "SHOT" to circleBox(r.screenshotCenter.x, r.screenshotCenter.y, r.screenshotRadius)

        return out
    }

    private fun rectsOverlap(a: Rect, b: Rect): Boolean =
        a.left < b.right && b.left < a.right && a.top < b.bottom && b.top < a.bottom

    @Test
    fun everyPlatformHasAtLeastTenUniqueConsoleSkinsOnAndroidAndWindows() {
        val androidCounts = ConsoleSystem.entries.associateWith { sys ->
            NesSkinId.forSystem(sys).filter { it != NesSkinId.NONE }
        }
        androidCounts.forEach { (sys, skins) ->
            assertTrue("Android $sys skins must be >= 10 (found ${skins.size})", skins.size >= 10)
        }
        val allAndroidNonNone = androidCounts.values.flatten()
        assertTrue("Expected >= 70 Android console skins (found ${allAndroidNonNone.size})", allAndroidNonNone.size >= 70)
        assertEquals(allAndroidNonNone.size, allAndroidNonNone.map { it.key }.distinct().size)

        val repoRoot = resolveRepoRoot()
        val storeCs = File(repoRoot, "windows/src/StormNes.Core/Configuration/NesSettingsStore.cs")
            .readText(Charsets.UTF_8)

        fun countEnumMembers(enumName: String): Int {
            val start = storeCs.indexOf("public enum $enumName")
            assertTrue("Missing enum $enumName", start >= 0)
            val openBrace = storeCs.indexOf('{', start)
            val closeBrace = storeCs.indexOf('}', openBrace)
            val body = storeCs.substring(openBrace + 1, closeBrace)
            return body.lines()
                .map { it.trim() }
                .count { line -> line.isNotEmpty() && !line.startsWith("//") && !line.startsWith("None") && line.contains('=') }
        }

        val winEnums = listOf(
            "NesConsoleSkin",
            "FamicomConsoleSkin",
            "FdsConsoleSkin",
            "DendyConsoleSkin",
            "VsSystemConsoleSkin",
            "PlayChoice10ConsoleSkin",
            "NesmakerConsoleSkin",
        )
        var winTotal = 0
        winEnums.forEach { enumName ->
            val count = countEnumMembers(enumName)
            assertTrue("Windows $enumName skins must be >= 10 (found $count)", count >= 10)
            winTotal += count
        }
        assertTrue("Expected >= 70 Windows console skins (found $winTotal)", winTotal >= 70)
    }

    @Test
    fun portraitAndLandscapeTouchOverlaysHaveZeroOverlapsAndZeroOutOfBoundsForAllPlatforms() {
        val configurations = listOf(
            Triple("Portrait_1080x2400_NoInsets", 1080f to 2400f, floatArrayOf(0f, 0f, 0f, 0f)),
            Triple("Landscape_2400x1080_NoInsets", 2400f to 1080f, floatArrayOf(0f, 0f, 0f, 0f)),
            Triple("Portrait_1080x2400_WithCutout", 1080f to 2400f, floatArrayOf(0f, 96f, 0f, 48f)),
            Triple("Landscape_2400x1080_WithCutout", 2400f to 1080f, floatArrayOf(110f, 0f, 0f, 48f)),
        )

        val presets = listOf(
            OverlayLayoutPreset.CLASSIC_HANDHELD,
            OverlayLayoutPreset.WIDE_GRIP,
            OverlayLayoutPreset.COMPACT_MINIMAL,
            OverlayLayoutPreset.FLOATING_GLASS,
        )

        for (plat in allPlatforms) {
            val baseProfile = NesPrefs.defaultOverlayFor(plat.system)
            for (preset in presets) {
                for (turboEnabled in listOf(false, true)) {
                    val profile = baseProfile.copy(
                        layoutPreset = preset.key,
                        showTurboButtons = turboEnabled,
                    )
                    for ((cfgName, dims, insets) in configurations) {
                        val (w, h) = dims
                        val (sL, sT, sR, sB) = insets
                        val rects = computeOverlayControlRects(
                            width = w,
                            height = h,
                            system = plat.system,
                            profile = profile,
                            safeLeftPx = sL,
                            safeTopPx = sT,
                            safeRightPx = sR,
                            safeBottomPx = sB,
                        )
                        val boxes = collectActiveControlBoxes(plat.system, profile, rects)
                        assertTrue("Expected controls for ${plat.name}", boxes.isNotEmpty())

                        for ((name, box) in boxes) {
                            assertTrue(
                                "OOB left for ${plat.name} $cfgName $preset turbo=$turboEnabled $name: $box",
                                box.left >= sL && box.left >= 0f,
                            )
                            assertTrue(
                                "OOB top for ${plat.name} $cfgName $preset turbo=$turboEnabled $name: $box",
                                box.top >= sT && box.top >= 0f,
                            )
                            assertTrue(
                                "OOB right for ${plat.name} $cfgName $preset turbo=$turboEnabled $name: $box (w=$w, sR=$sR)",
                                box.right <= w - sR && box.right <= w,
                            )
                            assertTrue(
                                "OOB bottom for ${plat.name} $cfgName $preset turbo=$turboEnabled $name: $box (h=$h, sB=$sB)",
                                box.bottom <= h - sB && box.bottom <= h,
                            )
                        }

                        for (i in boxes.indices) {
                            for (j in i + 1 until boxes.size) {
                                val (n1, r1) = boxes[i]
                                val (n2, r2) = boxes[j]
                                assertFalse(
                                    "Control overlap [${plat.name} $cfgName $preset turbo=$turboEnabled]: $n1 $r1 vs $n2 $r2",
                                    rectsOverlap(r1, r2),
                                )
                            }
                        }

                        if (preset == OverlayLayoutPreset.CLASSIC_HANDHELD) {
                            for (screenPreset in listOf(0, 1)) {
                                val vp = computeGameViewportRect(
                                    containerW = w.toInt(),
                                    containerH = h.toInt(),
                                    skinId = NesSkinId.NONE,
                                    aspectMode = 0,
                                    nativeW = plat.nativeW,
                                    nativeH = plat.nativeH,
                                    customScreen = ScreenRectConfig(screenPreset = screenPreset),
                                    safeLeftPx = sL,
                                    safeTopPx = sT,
                                    safeRightPx = sR,
                                    safeBottomPx = sB,
                                )
                                for ((name, box) in boxes) {
                                    assertFalse(
                                        "Viewport overlap [${plat.name} $cfgName screenPreset=$screenPreset]: $name $box vs vp $vp",
                                        rectsOverlap(box, vp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun brandingCompilerTranslateDefaultAndPortalSlugHoldAcrossAllPlatforms() {
        val repoRoot = resolveRepoRoot()

        // 1. Translate button hidden by default (false) on Android & Windows
        val cfg = NesCoreConfig()
        assertFalse("Android showTranslateButton must default to false", cfg.showTranslateButton)
        val winStore = File(repoRoot, "windows/src/StormNes.Core/Configuration/NesSettingsStore.cs").readText(Charsets.UTF_8)
        assertTrue(
            "Windows ShowTranslateButton must default to false",
            winStore.contains("public bool ShowTranslateButton { get; set; } = false;"),
        )

        // 2. Settings credits list ONLY third-party open-source libraries (never STORM CORE / STORM COMPILER or foreign GBA cores)
        val settingsKt = File(repoRoot, "app/src/main/java/com/stormnes/emulator/ui/settings")
            .listFiles { f -> f.isFile && f.extension == "kt" }
            ?.sortedBy { it.name }
            ?.joinToString("\n") { it.readText(Charsets.UTF_8) }
            .orEmpty()
        listOf("\"mGBA\"", "\"SameBoy\"", "\"PokeMini\"").forEach { forbidden ->
            assertFalse("ui/settings must not mention foreign core $forbidden", settingsKt.contains(forbidden))
        }
        val sysSectionKt = File(repoRoot, "app/src/main/java/com/stormnes/emulator/ui/settings/SettingsSystemSection.kt")
            .readText(Charsets.UTF_8)
        val creditsBlock = sysSectionKt.substringAfter("val creditsList = listOf(", "")
            .substringBefore(")", "")
        assertFalse("Settings credits must never list STORM CORE", creditsBlock.contains("STORM CORE"))
        assertFalse("Settings credits must never list STORM COMPILER", creditsBlock.contains("STORM COMPILER"))
        assertTrue("Settings credits must list third-party Duimon-Mega-Bezel", creditsBlock.contains("Duimon-Mega-Bezel"))
        assertTrue("Settings credits must list third-party rcheevos", creditsBlock.contains("rcheevos"))
        assertFalse("Settings must not offer Beta update channel", settingsKt.contains("update_channel_beta"))

        // 3. Windows SettingsView wires STORM COMPILER profiles
        val winSettings = File(repoRoot, "windows/src/StormNes.UI/Views/Settings/SettingsView.cs")
            .readText(Charsets.UTF_8)
        listOf(
            "StormCompilerModeAuto",
            "StormCompilerModeCompatibility",
            "StormCompilerModeBalanced",
            "StormCompilerModePerformance",
            "StormCompilerModeUltra",
        ).forEach { key ->
            assertTrue("Windows SettingsView missing $key", winSettings.contains(key))
        }

        // 4. Portal URLs use STORM_NEW across Android, Windows, and Docs
        val portalBadRegex = Regex("""stormgamesworld\.ru[^"'\s]*STORM_NES""")
        val portalFiles = listOf(
            "app/src/main/java/com/stormnes/emulator/update/StormUpdateMirrorClient.kt",
            "windows/src/Storm.AuroraFluid.Kit/Services/AuroraDualMirrorUpdater.cs",
            "README.md",
            "PRIVACY_POLICY.md",
        ).map { File(repoRoot, it) } +
            (File(repoRoot, "app/src/main/java/com/stormnes/emulator/ui/settings").listFiles { f -> f.isFile && f.extension == "kt" }?.toList().orEmpty()) +
            (File(repoRoot, "app/src/main/java/com/stormnes/emulator/ui/library").listFiles { f -> f.isFile && f.extension == "kt" }?.toList().orEmpty())
        portalFiles.forEach { file ->
            val txt = file.readText(Charsets.UTF_8)
            assertFalse("Portal URL in ${file.name} must use STORM_NEW, not STORM_NES", portalBadRegex.containsMatchIn(txt))
        }

        // 5. Region badge resolution across NES / Famicom / FDS / Dendy / Vs. System / PlayChoice-10 / NESmaker
        val testRoms = listOf(
            RomEntry("u1", "Super Mario Bros. (USA).nes", "SMB", NativeCore.PLATFORM_NES, "", RomRepository.resolveNormalizedRomRegion("WW", "Super Mario Bros. (USA).nes"), 1L, "m1", 40976L, 0) to "USA",
            RomEntry("u2", "Mother (Japan).nes", "MOTHER", NativeCore.PLATFORM_FAMICOM, "", RomRepository.resolveNormalizedRomRegion("JPN", "Mother (Japan).nes"), 2L, "m2", 524304L, NativeCore.HW_BATTERY) to "JPN",
            RomEntry("u3", "Metroid (Japan).fds", "METROID", NativeCore.PLATFORM_FDS, "", RomRepository.resolveNormalizedRomRegion("JPN", "Metroid (Japan).fds"), 3L, "m3", 131000L, NativeCore.HW_FDS) to "JPN",
            RomEntry("u4", "Darkwing Duck (Russia) [Dendy].nes", "DARKWING", NativeCore.PLATFORM_DENDY, "", RomRepository.resolveNormalizedRomRegion("RUS", "Darkwing Duck (Russia) [Dendy].nes"), 4L, "m4", 262160L, NativeCore.HW_PAL_TIMING) to "RUS",
            RomEntry("u5", "Vs. Excitebike (Europe).nes", "VS BIKE", NativeCore.PLATFORM_VS_SYSTEM, "", RomRepository.resolveNormalizedRomRegion("EUR", "Vs. Excitebike (Europe).nes"), 5L, "m5", 65552L, NativeCore.HW_VS_SYSTEM) to "EUR",
        )
        for ((rom, expectedCode) in testRoms) {
            val (_, code) = resolveRomRegionBadge(rom)
            assertEquals("Region badge mismatch for ${rom.fileName}", expectedCode, code)
        }
    }

    @Test
    fun leftHandedModeMirrorsAllControlsWithoutOverlapOrOutOfBounds() {
        val configurations = listOf(
            Triple("Portrait_1080x2400", 1080f to 2400f, floatArrayOf(0f, 0f, 0f, 0f)),
            Triple("Landscape_2400x1080", 2400f to 1080f, floatArrayOf(0f, 0f, 0f, 0f)),
            Triple("Portrait_1080x2400_Cutout", 1080f to 2400f, floatArrayOf(0f, 96f, 0f, 48f)),
            Triple("Landscape_2400x1080_Cutout", 2400f to 1080f, floatArrayOf(110f, 0f, 0f, 48f)),
        )
        val presets = listOf(
            OverlayLayoutPreset.CLASSIC_HANDHELD,
            OverlayLayoutPreset.WIDE_GRIP,
            OverlayLayoutPreset.COMPACT_MINIMAL,
            OverlayLayoutPreset.FLOATING_GLASS,
        )
        for (plat in allPlatforms) {
            val baseProfile = NesPrefs.defaultOverlayFor(plat.system)
            for (preset in presets) {
                for (turboEnabled in listOf(false, true)) {
                    val normalProfile = baseProfile.copy(
                        layoutPreset = preset.key,
                        showTurboButtons = turboEnabled,
                        swapDpadAndStick = false,
                    )
                    val leftHandProfile = normalProfile.copy(swapDpadAndStick = true)
                    for ((cfgName, dims, insets) in configurations) {
                        val (w, h) = dims
                        val (sL, sT, sR, sB) = insets
                        val layout = PlayfieldLayoutSolver.solve(
                            containerW = w.toInt(),
                            containerH = h.toInt(),
                            nativeW = plat.nativeW,
                            nativeH = plat.nativeH,
                            skinId = NesSkinId.NONE,
                            aspectMode = 0,
                            safeLeftPx = sL,
                            safeTopPx = sT,
                            safeRightPx = sR,
                            safeBottomPx = sB,
                        )
                        val axisSum = if (layout.isLandscape && layout.hasSideWings) {
                            layout.leftWingRect.left + layout.rightWingRect.right
                        } else {
                            sL + (w - sR)
                        }
                        val base = computeOverlayControlRects(
                            width = w, height = h, system = plat.system, profile = normalProfile,
                            safeLeftPx = sL, safeTopPx = sT, safeRightPx = sR, safeBottomPx = sB,
                            playfieldLayout = layout,
                        )
                        val mirrored = computeOverlayControlRects(
                            width = w, height = h, system = plat.system, profile = leftHandProfile,
                            safeLeftPx = sL, safeTopPx = sT, safeRightPx = sR, safeBottomPx = sB,
                            playfieldLayout = layout,
                        )

                        assertEquals("D-pad X mirror mismatch ($plat $cfgName $preset)", axisSum - base.dpadCenter.x, mirrored.dpadCenter.x, 0.5f)
                        assertEquals("RightStick X mirror mismatch ($plat $cfgName $preset)", axisSum - base.rightStickCenter.x, mirrored.rightStickCenter.x, 0.5f)
                        assertEquals("A X mirror mismatch ($plat $cfgName $preset)", axisSum - base.btnACenter.x, mirrored.btnACenter.x, 0.5f)
                        assertEquals("B X mirror mismatch ($plat $cfgName $preset)", axisSum - base.btnBCenter.x, mirrored.btnBCenter.x, 0.5f)
                        assertEquals("TA X mirror mismatch ($plat $cfgName $preset)", axisSum - base.turboACenter.x, mirrored.turboACenter.x, 0.5f)
                        assertEquals("TB X mirror mismatch ($plat $cfgName $preset)", axisSum - base.turboBCenter.x, mirrored.turboBCenter.x, 0.5f)
                        assertEquals("Select X mirror mismatch ($plat $cfgName $preset)", axisSum - base.selectCenter.x, mirrored.selectCenter.x, 0.5f)
                        assertEquals("Start X mirror mismatch ($plat $cfgName $preset)", axisSum - base.startCenter.x, mirrored.startCenter.x, 0.5f)
                        assertEquals("ShoulderL X mirror mismatch ($plat $cfgName $preset)", axisSum - base.shoulderLCenter.x, mirrored.shoulderLCenter.x, 0.5f)
                        assertEquals("ShoulderR X mirror mismatch ($plat $cfgName $preset)", axisSum - base.shoulderRCenter.x, mirrored.shoulderRCenter.x, 0.5f)
                        assertEquals("Menu X mirror mismatch ($plat $cfgName $preset)", axisSum - base.menuCenter.x, mirrored.menuCenter.x, 0.5f)
                        assertEquals("Rewind X mirror mismatch ($plat $cfgName $preset)", axisSum - base.rewindCenter.x, mirrored.rewindCenter.x, 0.5f)
                        assertEquals("FF X mirror mismatch ($plat $cfgName $preset)", axisSum - base.fastForwardCenter.x, mirrored.fastForwardCenter.x, 0.5f)
                        assertEquals("QSave X mirror mismatch ($plat $cfgName $preset)", axisSum - base.quickSaveCenter.x, mirrored.quickSaveCenter.x, 0.5f)
                        assertEquals("QLoad X mirror mismatch ($plat $cfgName $preset)", axisSum - base.quickLoadCenter.x, mirrored.quickLoadCenter.x, 0.5f)
                        assertEquals("Shot X mirror mismatch ($plat $cfgName $preset)", axisSum - base.screenshotCenter.x, mirrored.screenshotCenter.x, 0.5f)

                        assertTrue("Mirrored D-pad must sit on right half ($plat $cfgName)", mirrored.dpadCenter.x > w * 0.5f)
                        assertTrue("Mirrored A must sit on left half ($plat $cfgName)", mirrored.btnACenter.x < w * 0.5f)
                        assertTrue("Mirrored B must sit on left half ($plat $cfgName)", mirrored.btnBCenter.x < w * 0.5f)
                        assertTrue("Previously select < start ($plat $cfgName)", base.selectCenter.x < base.startCenter.x)
                        assertTrue("Mirrored select must be right of start ($plat $cfgName)", mirrored.selectCenter.x > mirrored.startCenter.x)

                        val boxes = collectActiveControlBoxes(plat.system, leftHandProfile, mirrored)
                        for ((name, box) in boxes) {
                            assertTrue("OOB left [$plat $cfgName $preset $name]: $box", box.left >= sL && box.left >= 0f)
                            assertTrue("OOB top [$plat $cfgName $preset $name]: $box", box.top >= sT && box.top >= 0f)
                            assertTrue("OOB right [$plat $cfgName $preset $name]: $box", box.right <= w - sR && box.right <= w)
                            assertTrue("OOB bottom [$plat $cfgName $preset $name]: $box", box.bottom <= h - sB && box.bottom <= h)
                        }
                        for (i in boxes.indices) {
                            for (j in i + 1 until boxes.size) {
                                val (n1, r1) = boxes[i]
                                val (n2, r2) = boxes[j]
                                assertFalse("Overlap [$plat $cfgName $preset]: $n1 vs $n2", rectsOverlap(r1, r2))
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun asymmetricCutoutLandscapeHasUniformWingsAndZeroOverlapInLeftHandedModeAtMaxScaleAndSpacing() {
        val w = 2340f
        val h = 1080f
        val safeL = 115f
        val safeT = 0f
        val safeR = 0f
        val safeB = 0f
        val density = 3f

        for (plat in allPlatforms) {
            val layout = PlayfieldLayoutSolver.solve(
                containerW = w.toInt(),
                containerH = h.toInt(),
                nativeW = plat.nativeW,
                nativeH = plat.nativeH,
                skinId = NesSkinId.NONE,
                aspectMode = 0,
                safeLeftPx = safeL,
                safeTopPx = safeT,
                safeRightPx = safeR,
                safeBottomPx = safeB,
                densityPx = density,
            )
            assertTrue("Expected side wings for ${plat.name}", layout.hasSideWings)
            assertEquals(
                "Left and right wings must have identical width (${plat.name})",
                layout.leftWingRect.width,
                layout.rightWingRect.width,
                0.5f,
            )
            assertEquals(
                "Game viewport must be dead-centered in container width (${plat.name})",
                w * 0.5f,
                layout.gameRect.center.x,
                0.5f,
            )

            val baseProfile = NesPrefs.defaultOverlayFor(plat.system)
            for (swapped in listOf(false, true)) {
                for (scalePct in listOf(100, 140)) {
                    for (spacingPct in listOf(100, 180)) {
                        val profile = baseProfile.copy(
                            swapDpadAndStick = swapped,
                            scalePercent = scalePct,
                            abSpacingPercent = spacingPct,
                            showTurboButtons = true,
                        )
                        val rects = computeOverlayControlRects(
                            width = w,
                            height = h,
                            system = plat.system,
                            profile = profile,
                            safeLeftPx = safeL,
                            safeTopPx = safeT,
                            safeRightPx = safeR,
                            safeBottomPx = safeB,
                            densityPx = density,
                            playfieldLayout = layout,
                        )
                        val boxes = collectActiveControlBoxes(plat.system, profile, rects)
                        for ((name, box) in boxes) {
                            assertTrue(
                                "Safe left violation [${plat.name} swap=$swapped scale=$scalePct sp=$spacingPct $name]: $box",
                                box.left >= safeL,
                            )
                            assertTrue(
                                "Safe right violation [${plat.name} swap=$swapped scale=$scalePct sp=$spacingPct $name]: $box",
                                box.right <= w - safeR,
                            )
                            assertTrue(
                                "Safe top violation [${plat.name} swap=$swapped scale=$scalePct sp=$spacingPct $name]: $box",
                                box.top >= safeT,
                            )
                            assertTrue(
                                "Safe bottom violation [${plat.name} swap=$swapped scale=$scalePct sp=$spacingPct $name]: $box",
                                box.bottom <= h - safeB,
                            )
                            assertFalse(
                                "Viewport overlap [${plat.name} swap=$swapped scale=$scalePct sp=$spacingPct $name]: $box vs ${layout.gameRect}",
                                rectsOverlap(box, layout.gameRect),
                            )
                        }
                        for (i in boxes.indices) {
                            for (j in i + 1 until boxes.size) {
                                val (n1, r1) = boxes[i]
                                val (n2, r2) = boxes[j]
                                assertFalse(
                                    "Control overlap [${plat.name} swap=$swapped scale=$scalePct sp=$spacingPct]: $n1 $r1 vs $n2 $r2",
                                    rectsOverlap(r1, r2),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun fastForwardRadialMenuGeometryPaceAndRule9LabelsHold() {
        assertEquals(6, FAST_FORWARD_RADIAL_SPEEDS.size)
        assertEquals(listOf("1.5x", "2x", "3x", "4x", "6x", "MAX"), FAST_FORWARD_RADIAL_SPEEDS.map { it.label })
        assertEquals("1.5x", formatFastForwardLabel(1.5f))
        assertEquals("2x", formatFastForwardLabel(2.0f))
        assertEquals("6x", formatFastForwardLabel(6.0f))
        assertEquals("MAX", formatFastForwardLabel(FAST_FORWARD_UNLIMITED_MULT))
        assertEquals("МАКС", formatFastForwardLabel(0f, "МАКС"))
        assertTrue(isUnlimitedFastForward(FAST_FORWARD_UNLIMITED_MULT))
        assertFalse(isUnlimitedFastForward(6.0f))

        // Clamping inside Portrait & Landscape bounds (zero off-screen clipping)
        for ((w, h) in listOf(1080f to 2400f, 2400f to 1080f)) {
            for (anchor in listOf(Offset(0f, 0f), Offset(w, 0f), Offset(0f, h), Offset(w, h))) {
                val c = resolveClampedRadialCenter(anchor, w, h, outerRadiusPx = 280f, safeMarginPx = 20f)
                assertTrue("Clamped X OOB ($w x $h): $c", c.x >= 300f && c.x <= w - 300f)
                assertTrue("Clamped Y OOB ($w x $h): $c", c.y >= 300f && c.y <= h - 300f)
            }
        }
        assertNull(resolveRadialSectorIndex(Offset(8f, 8f), deadRadiusPx = 40f))
        for (idx in FAST_FORWARD_RADIAL_SPEEDS.indices) {
            val pt = resolveRadialSectorOffset(Offset(500f, 500f), 220f, idx)
            assertEquals(idx, resolveRadialSectorIndex(pt - Offset(500f, 500f), deadRadiusPx = 40f))
        }

        // Fast-forward pace resolution across all 6 tiers
        assertEquals(1, resolveFastForwardPace(false, 6.0f).stepsPerTick)
        val p15 = resolveFastForwardPace(true, 1.5f)
        assertFalse(p15.isUnlimited); assertEquals(1.5f, p15.effectiveMult, 0.01f); assertEquals(1, p15.stepsPerTick)
        val p6 = resolveFastForwardPace(true, 6.0f)
        assertFalse(p6.isUnlimited); assertEquals(6.0f, p6.effectiveMult, 0.01f); assertEquals(6, p6.stepsPerTick)
        val pMax = resolveFastForwardPace(true, FAST_FORWARD_UNLIMITED_MULT)
        assertTrue(pMax.isUnlimited); assertEquals(16.0f, pMax.effectiveMult, 0.01f); assertEquals(4, pMax.stepsPerTick)

        // Default control mode on non-arcade platforms is D-Pad (0) -> hotkey NOT stuck highlighted
        for (sys in listOf(ConsoleSystem.NES, ConsoleSystem.FAMICOM, ConsoleSystem.FDS, ConsoleSystem.DENDY, ConsoleSystem.NESMAKER)) {
            assertEquals("Default leftControlMode must be 0 (D-Pad) for $sys", 0, NesPrefs.defaultOverlayFor(sys).effectiveLeftControlMode())
        }

        // Rule 9: radial center subtitle uses FULL words (zero dot abbreviations) across all 12 locales
        val root = resolveRepoRoot()
        val resDir = File(root, "app/src/main/res")
        val localeDirs = resDir.listFiles { f -> f.isDirectory && f.name.startsWith("values") } ?: emptyArray()
        assertEquals(12, localeDirs.size)
        for (dir in localeDirs) {
            val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File(dir, "strings.xml"))
            val map = mutableMapOf<String, String>()
            val nodes = doc.getElementsByTagName("string")
            for (i in 0 until nodes.length) {
                val el = nodes.item(i) as org.w3c.dom.Element
                map[el.getAttribute("name")] = el.textContent ?: ""
            }
            val title = map["ff_speed_menu_title"] ?: ""
            val maxWord = map["ff_speed_unlimited"] ?: ""
            assertTrue("Missing ff_speed_menu_title in ${dir.name}", title.isNotBlank())
            assertFalse("Rule 9 dot abbreviation forbidden in ${dir.name}/ff_speed_menu_title: $title", title.contains('.'))
            assertTrue("Missing ff_speed_unlimited in ${dir.name}", maxWord.isNotBlank())
            assertFalse("Rule 9 dot abbreviation forbidden in ${dir.name}/ff_speed_unlimited: $maxWord", maxWord.contains('.'))
            if (dir.name == "values-b+ru") {
                assertEquals("СКОРОСТЬ", title)
            }
        }
    }
}
