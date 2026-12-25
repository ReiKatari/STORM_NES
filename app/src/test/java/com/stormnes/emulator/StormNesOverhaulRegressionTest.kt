package com.stormnes.emulator

import com.stormnes.emulator.model.ConsoleSystem
import com.stormnes.emulator.model.OrientationControlsLayout
import com.stormnes.emulator.model.SystemOverlayProfile
import com.stormnes.emulator.ui.emulator.overlay.PlayfieldLayoutSolver
import com.stormnes.emulator.ui.emulator.skin.NesSkinId
import com.stormnes.emulator.ui.settings.FullInterlockSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class StormNesOverhaulRegressionTest {

    private fun projectRoot(): File {
        val cwd = File(System.getProperty("user.dir") ?: ".")
        return if (File(cwd, "app/build.gradle.kts").exists()) cwd else cwd.parentFile ?: cwd
    }

    @Test
    fun portraitLayoutHasZeroOverlapBetweenGameDockAndControls() {
        val layout = PlayfieldLayoutSolver.solve(
            containerW = 1080,
            containerH = 2400,
            nativeW = 256,
            nativeH = 240,
            skinId = NesSkinId.NONE,
            aspectMode = 0,
            safeTopPx = 96f,
            safeBottomPx = 48f,
            densityPx = 3.0f,
        )
        assertFalse(layout.isLandscape)
        assertTrue("gameRect top must respect safeTopPx", layout.gameRect.top >= 96f - 0.5f)
        assertTrue(
            "dockBarRect must sit strictly below gameRect (gameBottom=${layout.gameRect.bottom}, dockTop=${layout.dockBarRect.top})",
            layout.dockBarRect.top >= layout.gameRect.bottom - 0.5f,
        )
        assertTrue(
            "controlsDeckRect must sit strictly below dockBarRect",
            layout.controlsDeckRect.top >= layout.dockBarRect.bottom - 0.5f,
        )
        assertTrue("dockBarRect must have positive height", layout.dockBarRect.height >= 100f)
    }

    @Test
    fun landscapeLayoutFillsFullHeightWithZeroOverlapSideWings() {
        val layout = PlayfieldLayoutSolver.solve(
            containerW = 2400,
            containerH = 1080,
            nativeW = 256,
            nativeH = 240,
            skinId = NesSkinId.NONE,
            aspectMode = 0,
            safeLeftPx = 80f,
            safeRightPx = 80f,
            densityPx = 3.0f,
        )
        assertTrue(layout.isLandscape)
        assertTrue("4:3 NES on 20:9 phone must expose non-overlapping side wings", layout.hasSideWings)
        assertTrue("Landscape 4:3 unified ergonomic height (80-92% for spacious side wings)", layout.gameRect.height in 860f..1085f)
        assertTrue("leftWing must not overlap gameRect", layout.leftWingRect.right <= layout.gameRect.left + 0.5f)
        assertTrue("rightWing must not overlap gameRect", layout.rightWingRect.left >= layout.gameRect.right - 0.5f)
        assertTrue("leftWing must be usable width", layout.leftWingRect.width >= 150f)
        assertTrue("rightWing must be usable width", layout.rightWingRect.width >= 150f)
    }

    @Test
    fun accuracyCoreAndHardcoreInterlocksLockOverclock() {
        val accSnap = FullInterlockSnapshot(isAccuracyCore = true)
        assertTrue("Nestopia accuracy core must lock overclock", accSnap.overclockLocked)
        val hcSnap = FullInterlockSnapshot(raHardcoreActive = true)
        assertTrue(hcSnap.cheatsLocked)
        assertTrue(hcSnap.rewindLocked)
        assertTrue(hcSnap.fastForwardLocked)
        assertTrue(hcSnap.saveStateLoadLocked)
        assertTrue(hcSnap.overclockLocked)
        assertTrue(hcSnap.netplayStartLocked)
    }

    @Test
    fun noGbcaFilesAndBuildHardeningInPlace() {
        val root = projectRoot()
        assertFalse(
            "GbcaPrefs.kt must be renamed to NesPrefs.kt",
            File(root, "app/src/main/java/com/stormnes/emulator/data/GbcaPrefs.kt").exists(),
        )
        assertFalse(
            "Legacy Avalonia StormNes.Core directory must not exist",
            File(root, "windows/src/StormNes.Core").exists(),
        )
        assertTrue(
            "Rust Cargo.toml must exist",
            File(root, "windows/Cargo.toml").isFile,
        )
        assertTrue(
            "Rust main.rs must exist",
            File(root, "windows/src/main.rs").isFile,
        )
        assertTrue(
            "Rust core_abi.rs must exist",
            File(root, "windows/src/core_abi.rs").isFile,
        )
        val specRs = File(root, "windows/src/spec.rs").readText(Charsets.UTF_8)
        assertTrue("Rust spec.rs must declare SGW_SLUG STORM_NEW", specRs.contains("SGW_SLUG: &str = \"STORM_NEW\""))
        assertTrue("Rust spec.rs must bind storm_nes_core.dll", specRs.contains("storm_nes_core.dll"))
        assertTrue(
            "NesPrefs.kt must exist",
            File(root, "app/src/main/java/com/stormnes/emulator/data/NesPrefs.kt").exists(),
        )
        assertTrue(
            "NesModels.kt must exist",
            File(root, "app/src/main/java/com/stormnes/emulator/model/NesModels.kt").exists(),
        )
        assertTrue(
            "Baseline profile must exist",
            File(root, "app/src/main/baseline-prof.txt").exists(),
        )
        val gradle = File(root, "app/build.gradle.kts").readText()
        assertTrue("useLegacyPackaging must be false", gradle.contains("useLegacyPackaging = false"))
        assertTrue("profileinstaller must be wired", gradle.contains("profileinstaller"))
        assertTrue("versionName 1.4.23 must be set", gradle.contains("versionName = \"1.4.23\""))
        val cargoToml = File(root, "windows/Cargo.toml").readText(Charsets.UTF_8)
        assertTrue("Rust Cargo.toml version 1.4.23 must be set", cargoToml.contains("version = \"1.4.23\""))

        val settingsSrc = File(root, "app/src/main/java/com/stormnes/emulator/ui/settings")
            .listFiles { f -> f.isFile && f.extension == "kt" }
            ?.sortedBy { it.name }
            ?.joinToString("\n") { it.readText(Charsets.UTF_8) }
            .orEmpty()
        assertTrue("Settings must display 256x240 NES scale", settingsSrc.contains("256x240"))
        assertFalse("Settings must not display GBA 240x160 scale", settingsSrc.contains("\"240x160\""))
    }

    @Test
    fun all12LocalesAreTranslatedAndFreeOfGbaRelicsAndForbiddenDashes() {
        val root = projectRoot()
        val resDir = File(root, "app/src/main/res")
        val locales = listOf(
            "values", "values-b+ru", "values-de", "values-b+es", "values-b+fr", "values-b+it",
            "values-b+pt+BR", "values-b+id", "values-b+hi", "values-ja", "values-ko", "values-b+zh+Hans",
        )
        val dbf = DocumentBuilderFactory.newInstance()

        fun loadMap(dir: String): Map<String, String> {
            val out = LinkedHashMap<String, String>()
            for (name in listOf("strings.xml", "strings_v280.xml")) {
                val f = File(resDir, "$dir/$name")
                assertTrue("Missing $dir/$name", f.exists())
                val raw = f.readText()
                assertFalse("Forbidden dash in $dir/$name", raw.any { it in '\u2012'..'\u2015' })
                assertFalse("GBA AGS-101 relic in $dir/$name", raw.contains("AGS-101", ignoreCase = true))
                assertFalse("GBA ARM7TDMI relic in $dir/$name", raw.contains("ARM7TDMI", ignoreCase = true))
                val doc = dbf.newDocumentBuilder().parse(f)
                val nodes = doc.getElementsByTagName("string")
                for (i in 0 until nodes.length) {
                    val el = nodes.item(i)
                    val k = el.attributes.getNamedItem("name").nodeValue
                    out[k] = el.textContent ?: ""
                }
            }
            return out
        }

        val base = loadMap("values")
        assertTrue("Base EN must have >= 1500 strings", base.size >= 1500)
        for (loc in locales.drop(1)) {
            val map = loadMap(loc)
            assertEquals("Key count mismatch in $loc", base.size, map.size)
            val identical = map.count { (k, v) -> base[k] == v }
            val ratio = identical.toDouble() / base.size.toDouble()
            assertTrue(
                "Locale $loc has too many untranslated strings identical to EN: $identical/${base.size} (${"%.2f".format(ratio * 100)}%)",
                ratio < 0.04,
            )
        }
    }

    @Test
    fun authenticPlatformOverlayDefaultsAreConfigured() {
        val nesProfile = SystemOverlayProfile.defaultFor(ConsoleSystem.NES)
        assertEquals("docked", nesProfile.hotkeyDisplayMode)
        val dendyProfile = SystemOverlayProfile.defaultFor(ConsoleSystem.DENDY)
        assertTrue("Dendy must enable turbo buttons by default", dendyProfile.showTurboButtons)
        val vsProfile = SystemOverlayProfile.defaultFor(ConsoleSystem.VS_SYSTEM)
        assertTrue("Vs. System must use 8-way arcade lever by default", vsProfile.useAnalogStick)
        val pc10Profile = SystemOverlayProfile.defaultFor(ConsoleSystem.PLAYCHOICE10)
        assertTrue("PlayChoice-10 must use 8-way arcade lever by default", pc10Profile.useAnalogStick)

        val nesPortrait = OrientationControlsLayout.defaultPortrait(ConsoleSystem.NES)
        assertEquals(
            "NES B and A must be aligned horizontally (same Y)",
            nesPortrait.btnAPos.yFraction,
            nesPortrait.btnBPos.yFraction,
            0.001f,
        )
    }

    @Test
    fun nes007ZeroNonNesShadersInAssetsAndCatalog() {
        val root = projectRoot()
        val shadersDir = File(root, "app/src/main/assets/shaders")
        assertTrue("Shaders asset dir must exist", shadersDir.isDirectory)

        val forbiddenTokens = listOf("gba-color-ags101", "lcd-3ds", "lcd-gba-grid")
        val allShaderFiles = shadersDir.walkTopDown().filter { it.isFile }.toList()
        assertTrue("Expected shader assets", allShaderFiles.isNotEmpty())
        allShaderFiles.forEach { file ->
            val nameLower = file.name.lowercase()
            forbiddenTokens.forEach { token ->
                assertFalse("Forbidden non-NES shader file ${file.name}", nameLower.contains(token))
            }
            assertFalse("Forbidden Saturn shader file ${file.name}", nameLower.startsWith("saturn-"))
        }

        val catalogText = File(shadersDir, "shaders_catalog.json").readText(Charsets.UTF_8)
        forbiddenTokens.forEach { token ->
            assertFalse("Forbidden non-NES shader $token in shaders_catalog.json", catalogText.contains(token))
        }
        assertFalse(
            "Forbidden saturn-* shader in shaders_catalog.json",
            Regex("""saturn-[A-Za-z0-9_-]+""").containsMatchIn(catalogText),
        )
    }

    @Test
    fun nes008StrictAndroidLintIsEnabledInGradle() {
        val root = projectRoot()
        val gradle = File(root, "app/build.gradle.kts").readText(Charsets.UTF_8)
        val lintIdx = gradle.indexOf("lint {")
        assertTrue("lint block missing in app/build.gradle.kts", lintIdx >= 0)
        val lintBlock = gradle.substring(lintIdx, (lintIdx + 300).coerceAtMost(gradle.length))
        assertTrue("checkReleaseBuilds = true must be set in lint block", lintBlock.contains("checkReleaseBuilds = true"))
        assertTrue("abortOnError = true must be set in lint block", lintBlock.contains("abortOnError = true"))
    }

    @Test
    fun nes032SlangShaderPreviewerWiredWithoutGbaRelics() {
        val root = projectRoot()
        val rendererSrc = File(root, "app/src/main/java/com/stormnes/emulator/ui/common/ShaderPreviewRenderer.kt")
            .readText(Charsets.UTF_8)
        val gallerySrc = File(root, "app/src/main/java/com/stormnes/emulator/ui/common/StormShaderGalleryDialog.kt")
            .readText(Charsets.UTF_8)
        val combined = "$rendererSrc\n$gallerySrc"

        assertTrue("ShaderPreviewRenderer must call nativeRenderSlangPresetPreview", combined.contains("nativeRenderSlangPresetPreview"))
        assertTrue("ShaderPreviewRenderer must call nativeReleaseSlangPreviewer", combined.contains("nativeReleaseSlangPreviewer"))
        assertFalse("Legacy buildGbaSampleBitmap must be removed", combined.contains("buildGbaSampleBitmap"))
        assertFalse("Legacy AGS-101 relic must be removed", combined.contains("AGS-101"))
    }

    @Test
    fun nes042ModularArchitectureFilesExistAndRespectLocLimit() {
        val root = projectRoot()
        val expectedFiles = listOf(
            "app/src/main/java/com/stormnes/emulator/ui/library/LibraryViewModel.kt",
            "app/src/main/java/com/stormnes/emulator/ui/settings/SettingsViewModel.kt",
            "app/src/main/java/com/stormnes/emulator/ui/emulator/EmulatorController.kt",
            "app/src/main/java/com/stormnes/emulator/ui/emulator/overlay/Pc10HintScreenPanel.kt",
            "core/jni/storm_vk_swapchain.cpp",
            "core/jni/storm_vk_pipelines.cpp",
            "core/jni/storm_vk_postprocess.cpp",
            "core/src/storm_nes_archive.cpp",
            "core/src/storm_nes_input.cpp",
            "core/src/storm_nes_video_audio.cpp",
            "core/src/storm_pc10_hint.cpp",
        )
        expectedFiles.forEach { rel ->
            assertTrue("Expected modular file missing: $rel", File(root, rel).isFile)
        }

        val excludedNames = setOf("LayoutEditorActivity.kt", "ConsoleBezelOverlayView.kt")
        val maxLoc = 750

        listOf(
            "app/src/main/java/com/stormnes/emulator/ui/library",
            "app/src/main/java/com/stormnes/emulator/ui/settings",
            "app/src/main/java/com/stormnes/emulator/ui/emulator",
        ).forEach { dirRel ->
            val files = File(root, dirRel).listFiles { f -> f.isFile && f.extension == "kt" && f.name !in excludedNames }
                ?.sortedBy { it.name }
                ?: emptyList()
            assertTrue("No Kotlin files found in $dirRel", files.isNotEmpty())
            files.forEach { f ->
                val loc = f.readLines(Charsets.UTF_8).size
                assertTrue("$dirRel/${f.name} exceeds $maxLoc LOC ($loc)", loc <= maxLoc)
            }
        }

        val coreNesCpp = File(root, "core/src").listFiles { f ->
            f.isFile && f.name.startsWith("storm_nes_") && f.extension == "cpp"
        }?.sortedBy { it.name } ?: emptyList()
        assertTrue("Expected storm_nes_*.cpp files", coreNesCpp.isNotEmpty())
        coreNesCpp.forEach { f ->
            val loc = f.readLines(Charsets.UTF_8).size
            assertTrue("core/src/${f.name} exceeds $maxLoc LOC ($loc)", loc <= maxLoc)
        }

        val vkCpp = File(root, "core/jni").listFiles { f ->
            f.isFile && f.name.startsWith("storm_vk") && f.extension == "cpp"
        }?.sortedBy { it.name } ?: emptyList()
        assertTrue("Expected storm_vk*.cpp files", vkCpp.isNotEmpty())
        vkCpp.forEach { f ->
            val loc = f.readLines(Charsets.UTF_8).size
            assertTrue("core/jni/${f.name} exceeds $maxLoc LOC ($loc)", loc <= maxLoc)
        }
    }

    @Test
    fun nes050StaleReleaseNotesRemovedAndGitignoreHardened() {
        val root = projectRoot()
        listOf("RELEASE_NOTES_1.1.0.md", "RELEASE_NOTES_1.2.0.md", "RELEASE_NOTES_1.3.0.md").forEach { rel ->
            assertFalse("Stale release notes must not exist at repo root: $rel", File(root, rel).exists())
        }
        val gitignore = File(root, ".gitignore").readLines(Charsets.UTF_8).map { it.trim() }
        assertTrue(".gitignore must ignore Files/*.apk", gitignore.contains("Files/*.apk"))
        assertTrue(".gitignore must ignore releases/", gitignore.contains("releases/"))
    }

    @Test
    fun nes057PlayChoice10HintScreenNativeAndComposeWired() {
        val root = projectRoot()
        val nativeCore = File(root, "app/src/main/java/ru/stormgames/nes/NativeCore.kt").readText(Charsets.UTF_8)
        listOf("nativePc10IsActive", "nativePc10GetHintInfo", "nativePc10RenderHintRgba").forEach { fn ->
            assertTrue("NativeCore.kt must declare $fn", nativeCore.contains(fn))
        }
        val hintPanel = File(root, "app/src/main/java/com/stormnes/emulator/ui/emulator/overlay/Pc10HintScreenPanel.kt")
            .readText(Charsets.UTF_8)
        assertTrue("Pc10HintScreenPanel.kt must declare fun Pc10HintScreenPanel(", hintPanel.contains("fun Pc10HintScreenPanel("))
        val emuDir = File(root, "app/src/main/java/com/stormnes/emulator/ui/emulator")
            .walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .joinToString("\n") { it.readText(Charsets.UTF_8) }
        assertTrue("Emulator UI must call nativePc10IsActive", emuDir.contains("nativePc10IsActive"))
        assertTrue("Emulator UI must call nativePc10GetHintInfo", emuDir.contains("nativePc10GetHintInfo"))
        assertTrue("Emulator UI must call nativePc10RenderHintRgba", emuDir.contains("nativePc10RenderHintRgba"))
        assertTrue("Emulator UI must render Pc10HintScreenPanel", emuDir.contains("Pc10HintScreenPanel("))
    }

    @Test
    fun nes061FdsBiosStatusImportResetAndBundledAssetPresent() {
        val root = projectRoot()
        val prefsSrc = File(root, "app/src/main/java/com/stormnes/emulator/data/NesPrefs.kt").readText(Charsets.UTF_8)
        listOf("FdsBiosStatus", "getFdsBiosStatus", "importCustomFdsBios", "resetFdsBiosToBuiltIn").forEach { sym ->
            assertTrue("NesPrefs.kt must expose $sym", prefsSrc.contains(sym))
        }
        val fdsAsset = File(root, "app/src/main/assets/bios/disksys.rom")
        assertTrue("Bundled disksys.rom asset must exist", fdsAsset.isFile)
        assertEquals("Bundled disksys.rom must be 8192 bytes", 8192L, fdsAsset.length())

        val coreBiosSection = File(root, "app/src/main/java/com/stormnes/emulator/ui/settings/SettingsCoreBiosSection.kt")
            .readText(Charsets.UTF_8)
        assertTrue("SettingsCoreBiosSection.kt must wire FdsBiosStatusCard", coreBiosSection.contains("FdsBiosStatusCard("))
        assertTrue("SettingsCoreBiosSection.kt must wire onPickFdsBios", coreBiosSection.contains("onPickFdsBios"))
        assertTrue("SettingsCoreBiosSection.kt must wire onResetFdsBios", coreBiosSection.contains("onResetFdsBios"))
    }

    @Test
    fun pc10HintHiddenByDefaultAndFullCrtDialogBounded() {
        val root = projectRoot()
        val controllerSrc = File(root, "app/src/main/java/com/stormnes/emulator/ui/emulator/EmulatorController.kt")
            .readText(Charsets.UTF_8)
        assertTrue(
            "pc10HintVisibleState must initialize to false",
            controllerSrc.contains("val pc10HintVisibleState = mutableStateOf(false)"),
        )
        val pollStart = controllerSrc.indexOf("private fun pollPc10Hint")
        assertTrue("pollPc10Hint must exist", pollStart >= 0)
        val pollEnd = controllerSrc.indexOf("fun applyCoreConfig()", pollStart)
        val pollBody = controllerSrc.substring(pollStart, pollEnd)
        assertFalse(
            "pollPc10Hint must never auto-open pc10HintVisibleState",
            pollBody.contains("pc10HintVisibleState.value = true"),
        )
        val assignments = Regex("""pc10HintVisibleState\.value\s*=""").findAll(controllerSrc).count()
        assertEquals("Only togglePc10Hint should assign pc10HintVisibleState.value", 1, assignments)

        val panelSrc = File(root, "app/src/main/java/com/stormnes/emulator/ui/emulator/overlay/Pc10HintScreenPanel.kt")
            .readText(Charsets.UTF_8)
        assertTrue("Pc10FullCrtDialog must disable platform default width", panelSrc.contains("usePlatformDefaultWidth = false"))
        assertTrue("Pc10FullCrtDialog must disable decorFitsSystemWindows", panelSrc.contains("decorFitsSystemWindows = false"))
        assertTrue("Pc10FullCrtDialog must apply system bars padding", panelSrc.contains(".stormAllSystemBarsPadding()"))
        assertTrue("Pc10CrtPreviewBox must fit bitmap inside viewport", panelSrc.contains("ContentScale.Fit"))
        assertFalse("Pc10FullCrtDialog must not use unconstrained aspectRatio", panelSrc.contains("aspectRatio("))
    }
}
