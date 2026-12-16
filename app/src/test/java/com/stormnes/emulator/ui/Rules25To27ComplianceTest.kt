package com.stormnes.emulator.ui

import com.stormnes.emulator.R
import com.stormnes.emulator.data.RetroArchShaderPreset
import com.stormnes.emulator.data.ShaderRepository
import com.stormnes.emulator.sgw.SgwVersionMatcher
import com.stormnes.emulator.ui.common.BUILTIN_DISPLAY_FILTERS
import com.stormnes.emulator.ui.common.GalleryEntry
import com.stormnes.emulator.ui.common.resolveSelectedGalleryKey
import com.stormnes.emulator.ui.emulator.overlay.SPEED_HOTKEY_DOUBLE_TAP_MS
import com.stormnes.emulator.ui.emulator.overlay.SPEED_HOTKEY_HOLD_MS
import com.stormnes.emulator.ui.emulator.overlay.SpeedHotkeyGestureController
import com.stormnes.emulator.ui.sgw.SgwPlatformIcons
import com.stormnes.emulator.ui.sgw.SgwRegionFilter
import com.stormnes.emulator.ui.sgw.SgwStatusFilter
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.stormgames.nes.NativeCore
import java.io.File

class Rules25To27ComplianceTest {

    private fun repoRoot(): File {
        var cur: File? = File(".").canonicalFile
        while (cur != null) {
            if (File(cur, "app/build.gradle.kts").isFile) return cur
            cur = cur.parentFile
        }
        error("Could not locate STORM NES root")
    }

    @Test
    fun rule25SgwRegionAndSourceTeamIconsAndroidAndWindows() {
        val root = repoRoot()
        val requiredIcons = listOf(
            "ic_reg_all.png",
            "ic_reg_usa.png",
            "ic_reg_eur.png",
            "ic_reg_jpn.png",
            "ic_reg_ww.png",
            "ic_reg_bra.png",
            "ic_reg_kor.png",
            "ic_src_all.png",
            "ic_src_storm_team.png",
            "ic_src_installed.png",
            "ic_src_other_team.png",
            "ic_cat_translations.png",
        )
        for (icon in requiredIcons) {
            assertTrue("Android icon missing: $icon", File(root, "app/src/main/res/drawable-nodpi/$icon").isFile)
            assertTrue("Windows icon missing: $icon", File(root, "windows/src/StormNes.UI/Assets/Icons/Dropdowns/$icon").isFile)
        }

        assertEquals(R.drawable.ic_reg_all, SgwPlatformIcons.iconResForRegion(null))
        assertEquals(R.drawable.ic_reg_usa, SgwPlatformIcons.iconResForRegion("US"))
        assertEquals(R.drawable.ic_reg_eur, SgwPlatformIcons.iconResForRegion("EU"))
        assertEquals(R.drawable.ic_reg_jpn, SgwPlatformIcons.iconResForRegion("JP"))
        assertEquals(R.drawable.ic_reg_ww, SgwPlatformIcons.iconResForRegion("WW"))
        assertEquals(R.drawable.ic_reg_bra, SgwPlatformIcons.iconResForRegion("BR"))
        assertEquals(R.drawable.ic_reg_bra, SgwPlatformIcons.iconResForRegion("BRA"))
        assertEquals(R.drawable.ic_reg_kor, SgwPlatformIcons.iconResForRegion("KR"))
        assertEquals(R.drawable.ic_reg_kor, SgwPlatformIcons.iconResForRegion("KOR"))
        assertEquals(R.drawable.ic_reg_ww, SgwPlatformIcons.iconResForRegion("UNKNOWN_REGION"))

        assertEquals(R.drawable.ic_src_all, SgwPlatformIcons.iconResForSourceFilter(SgwStatusFilter.ALL))
        assertEquals(R.drawable.ic_src_storm_team, SgwPlatformIcons.iconResForSourceFilter(SgwStatusFilter.STORM_TEAM))
        assertEquals(R.drawable.ic_cat_translations, SgwPlatformIcons.iconResForSourceFilter(SgwStatusFilter.TRANSLATIONS))
        assertEquals(R.drawable.ic_src_installed, SgwPlatformIcons.iconResForSourceFilter(SgwStatusFilter.INSTALLED))
        assertEquals(R.drawable.ic_src_other_team, SgwPlatformIcons.iconResForSourceFilter(SgwStatusFilter.TEAM("Shedevr")))
        assertEquals(R.drawable.ic_src_storm_team, SgwPlatformIcons.iconResForSourceFilter(SgwStatusFilter.TEAM("STORM TEAM")))

        assertTrue(SgwRegionFilter.entries.any { it.code == "BR" })
        assertTrue(SgwRegionFilter.entries.any { it.code == "KR" })
        assertEquals(listOf("BR", "KR"), SgwVersionMatcher.normalizeRegions(listOf("BRA", "Korea")))

        val winIcons = File(root, "windows/src/StormNes.UI/Common/StormDropdownIcons.cs").readText(Charsets.UTF_8)
        assertTrue(winIcons.contains("GetRegionIconFile"))
        assertTrue(winIcons.contains("GetSourceIconFile"))
        assertTrue(winIcons.contains("ic_reg_bra.png"))
        assertTrue(winIcons.contains("ic_reg_kor.png"))
        assertTrue(winIcons.contains("ic_src_other_team.png"))

        val winCatalog = File(root, "windows/src/StormNes.UI/Views/Sections/CatalogView.cs").readText(Charsets.UTF_8)
        assertTrue(winCatalog.contains("_sourceDropdown"))
        assertTrue(winCatalog.contains("_regionDropdown"))
        assertTrue(winCatalog.contains("StormDropdownIcons.GetRegionIconFile"))
        assertTrue(winCatalog.contains("StormDropdownIcons.GetSourceIconFile"))
    }

    @Test
    fun rule26ShaderGalleryDeduplicationAndStrictSingleRowSelection() {
        val root = repoRoot()
        for (rel in listOf(
            "app/src/main/assets/shaders/shaders_catalog.json",
            "windows/assets/shaders/shaders_catalog.json",
        )) {
            val arr = Json.parseToJsonElement(File(root, rel).readText(Charsets.UTF_8)).jsonArray
            val ids = HashSet<String>()
            val names = HashSet<String>()
            val paths = HashSet<String>()
            for (el in arr) {
                val obj = el.jsonObject
                val id = obj["id"]?.jsonPrimitive?.content ?: ""
                val name = (obj["name"]?.jsonPrimitive?.content ?: "").trim().lowercase()
                val fb = obj["slangpFallback"]?.jsonPrimitive?.content ?: ""
                val path = fb.ifBlank { obj["presetPath"]?.jsonPrimitive?.content ?: "" }.trim().lowercase()
                assertTrue("Duplicate shader id $id in $rel", ids.add(id))
                assertTrue("Duplicate shader name $name in $rel", names.add(name))
                assertTrue("Duplicate shader path $path in $rel", paths.add(path))
            }
            assertFalse("Duplicate dot_glsl must be removed in $rel", ids.contains("dot_glsl"))
            assertFalse("Duplicate ds_builtin_lcd must be removed in $rel", ids.contains("ds_builtin_lcd"))
            assertFalse("Duplicate storm_lcd3x_sharp must be removed in $rel", ids.contains("storm_lcd3x_sharp"))
            assertFalse("Duplicate ds_builtin_hq4x must be removed in $rel", ids.contains("ds_builtin_hq4x"))
        }

        val dupes = listOf(
            RetroArchShaderPreset("dot_matrix_slang", "Dot Matrix", "", "/data/shaders/handheld/dot.slangp"),
            RetroArchShaderPreset("dot_glsl", "Dot Matrix (dot.glsl)", "", "/data/shaders\\handheld\\dot.slangp"),
            RetroArchShaderPreset("ra_hq2x", "hq2x", "", "/data/shaders/edge-smoothing/hqx/hq2x.slangp"),
        )
        val deduped = ShaderRepository.deduplicatePresets(dupes)
        assertEquals(2, deduped.size)

        val galleryEntries = BUILTIN_DISPLAY_FILTERS.map { GalleryEntry.BuiltinFilter(it) } +
            deduped.map { GalleryEntry.SlangpPreset(it) }
        val builtinSelected = resolveSelectedGalleryKey(galleryEntries, NativeCore.FILTER_CRT_SCANLINES, "")
        assertEquals(1, galleryEntries.count { it.stableKey == builtinSelected })

        val slangSelected = resolveSelectedGalleryKey(
            galleryEntries,
            NativeCore.FILTER_NEAREST,
            "/data/shaders\\handheld\\dot.slangp",
        )
        assertEquals("slangp_dot_matrix_slang", slangSelected)
        assertEquals(1, galleryEntries.count { it.stableKey == slangSelected })

        val winEngine = File(root, "windows/src/StormNes.UI/Views/Emulation/RetroArchSkslShaderEngine.cs").readText(Charsets.UTF_8)
        assertTrue(winEngine.contains("DiscoverCatalogEntries"))
        val winSettings = File(root, "windows/src/StormNes.UI/Views/Settings/SettingsView.cs").readText(Charsets.UTF_8)
        assertTrue(winSettings.contains("ResolveSelectedShaderId"))
    }

    @Test
    fun rule27UnifiedSpeedHotkeyGesturesAndMutualExclusion() {
        assertEquals(260L, SPEED_HOTKEY_HOLD_MS)
        assertEquals(280L, SPEED_HOTKEY_DOUBLE_TAP_MS)

        var active = false
        var radialOpened = 0
        val ctrl = SpeedHotkeyGestureController(
            isActive = { active },
            onSetActive = { active = it },
            onOpenRadialMenu = { radialOpened++ },
        )

        // 1. Short tap toggles OFF -> ON, then spaced tap toggles ON -> OFF
        assertFalse(ctrl.onPointerDown(100L))
        ctrl.onPointerUp(220L)
        assertTrue("Short tap must toggle ON", active)
        assertEquals(0, radialOpened)

        assertFalse(ctrl.onPointerDown(600L))
        ctrl.onPointerUp(700L)
        assertFalse("Second spaced tap must toggle OFF", active)
        assertEquals(0, radialOpened)

        // 2. Hold >= 260ms activates momentarily and turns OFF on release without opening radial menu
        assertFalse(ctrl.onPointerDown(1000L))
        assertTrue(ctrl.onHoldThresholdElapsed())
        assertTrue("Hold must activate momentarily", active)
        assertEquals(0, radialOpened)
        ctrl.onPointerUp(1400L)
        assertFalse("Releasing hold must turn OFF", active)

        // 3. Fast double-tap (<= 280ms) restores pre-tap state (OFF) and opens radial menu
        active = false
        assertFalse(ctrl.onPointerDown(2000L))
        ctrl.onPointerUp(2080L)
        assertTrue(active)
        assertTrue(ctrl.onPointerDown(2250L))
        assertFalse("Double-tap must restore pre-tap OFF state", active)
        assertEquals(1, radialOpened)
        ctrl.onPointerUp(2310L)
        assertFalse(active)

        // Fast double-tap when starting ON restores ON state
        active = true
        assertFalse(ctrl.onPointerDown(3000L))
        ctrl.onPointerUp(3080L)
        assertFalse(active)
        assertTrue(ctrl.onPointerDown(3220L))
        assertTrue("Double-tap must restore pre-tap ON state", active)
        assertEquals(2, radialOpened)
        ctrl.onPointerUp(3290L)
        assertTrue(active)

        val root = repoRoot()
        val emuCtrlFile = File(root, "app/src/main/java/com/stormnes/emulator/ui/emulator/EmulatorController.kt")
        val emuCtrlLines = emuCtrlFile.readLines(Charsets.UTF_8)
        assertTrue("EmulatorController.kt must stay <= 680 LOC (was ${emuCtrlLines.size})", emuCtrlLines.size <= 680)
        val emuCtrlSrc = emuCtrlLines.joinToString("\n")
        assertTrue(emuCtrlSrc.contains("fun setRewindActive(enabled: Boolean)"))
        assertTrue(emuCtrlSrc.contains("if (enabled && rewindHeld.get()) setRewindActive(false)"))
        assertTrue(emuCtrlSrc.contains("if (enabled && fastForward.get()) applyFastForwardState(false)"))
        assertTrue(emuCtrlSrc.contains("if (!didRewind || avail <= 0)"))

        val dockSrc = File(root, "app/src/main/java/com/stormnes/emulator/ui/emulator/overlay/GamepadDockBar.kt").readText(Charsets.UTF_8)
        assertTrue(dockSrc.contains("speedHotkeyGestures"))
        val winSession = File(root, "windows/src/StormNes.Core/Engine/NesEmulatorSession.cs").readText(Charsets.UTF_8)
        assertTrue(winSession.contains("SetRewindActive"))
        assertTrue(winSession.contains("_latchedRewindActive"))
    }
}
