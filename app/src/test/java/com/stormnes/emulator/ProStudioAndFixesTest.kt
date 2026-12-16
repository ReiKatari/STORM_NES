package com.stormnes.emulator

import androidx.compose.ui.geometry.Offset
import com.stormnes.emulator.data.NesPrefs
import com.stormnes.emulator.model.ConsoleSystem
import com.stormnes.emulator.model.CustomControlPos
import com.stormnes.emulator.model.OrientationControlsLayout
import com.stormnes.emulator.model.SystemOverlayProfile
import com.stormnes.emulator.ui.emulator.overlay.EditorElement
import com.stormnes.emulator.ui.emulator.overlay.EditorSiblingBox
import com.stormnes.emulator.ui.emulator.overlay.GridSnapMode
import com.stormnes.emulator.ui.emulator.overlay.GuideAxis
import com.stormnes.emulator.ui.emulator.overlay.GuideKind
import com.stormnes.emulator.ui.emulator.overlay.LayoutEditorSnapEngine
import com.stormnes.emulator.ui.emulator.overlay.SnapRectFraction
import com.stormnes.emulator.ui.emulator.overlay.applyControlMove
import com.stormnes.emulator.ui.emulator.overlay.isInFloatingStickZone
import com.stormnes.emulator.vulkandriver.InstalledVulkanDriver
import com.stormnes.emulator.vulkandriver.VulkanDriverManager
import com.stormnes.emulator.vulkandriver.VulkanDriverRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.io.path.createTempFile

class ProStudioAndFixesTest {

    private fun projectRoot(): File {
        var cur: File? = File(".").canonicalFile
        while (cur != null) {
            if (File(cur, "app/build.gradle.kts").isFile) return cur
            cur = cur.parentFile
        }
        error("Could not locate STORM NES root")
    }

    @Test
    fun snapEngineGridModesAndCycleOrderWork() {
        assertEquals(GridSnapMode.PCT_4, GridSnapMode.OFF.cycleNext())
        assertEquals(GridSnapMode.PCT_5, GridSnapMode.PCT_4.cycleNext())
        assertEquals(GridSnapMode.PCT_8, GridSnapMode.PCT_5.cycleNext())
        assertEquals(GridSnapMode.PCT_2, GridSnapMode.PCT_8.cycleNext())
        assertEquals(GridSnapMode.OFF, GridSnapMode.PCT_2.cycleNext())

        assertEquals(0.14f, LayoutEditorSnapEngine.snapToGrid(0.136f, GridSnapMode.PCT_2, 0.03f, 0.97f), 0.0001f)
        assertEquals(0.16f, LayoutEditorSnapEngine.snapToGrid(0.151f, GridSnapMode.PCT_4, 0.03f, 0.97f), 0.0001f)
        assertEquals(0.20f, LayoutEditorSnapEngine.snapToGrid(0.184f, GridSnapMode.PCT_5, 0.03f, 0.97f), 0.0001f)
        assertEquals(0.24f, LayoutEditorSnapEngine.snapToGrid(0.215f, GridSnapMode.PCT_8, 0.03f, 0.97f), 0.0001f)
    }

    @Test
    fun snapEngineSnapsToSiblingCenterEdgeMirrorAndGameRectEdge() {
        val siblings = listOf(
            EditorSiblingBox("BTN_A", "A", xFraction = 0.85f, yFraction = 0.72f, halfWFraction = 0.04f, halfHFraction = 0.04f),
        )
        // Sibling center Y + horizontal mirror X (1 - 0.85 = 0.15)
        val resCenterMirror = LayoutEditorSnapEngine.snapControlDrag(
            dragId = "DPAD",
            rawX = 0.152f,
            rawY = 0.721f,
            dragHalfWFraction = 0.05f,
            dragHalfHFraction = 0.05f,
            canvasW = 1080f,
            canvasH = 2400f,
            densityPx = 3f,
            gridMode = GridSnapMode.OFF,
            siblings = siblings,
            isLandscape = false,
            gameRectFrac = SnapRectFraction(0.05f, 0.10f, 0.95f, 0.50f),
        )
        assertEquals(0.15f, resCenterMirror.xFraction, 0.0001f)
        assertEquals(0.72f, resCenterMirror.yFraction, 0.0001f)
        assertTrue(resCenterMirror.guides.any { it.axis == GuideAxis.VERTICAL && it.kind == GuideKind.MIRROR })
        assertTrue(resCenterMirror.guides.any { it.axis == GuideAxis.HORIZONTAL && it.kind == GuideKind.SIBLING_CENTER })

        // Sibling left-edge alignment + gameRect bottom edge (within 8dp = 24px / 2400px = 0.010f)
        val resEdge = LayoutEditorSnapEngine.snapControlDrag(
            dragId = "TURBO_A",
            rawX = 0.841f,
            rawY = 0.538f,
            dragHalfWFraction = 0.03f,
            dragHalfHFraction = 0.03f,
            canvasW = 1080f,
            canvasH = 2400f,
            densityPx = 3f,
            gridMode = GridSnapMode.OFF,
            siblings = siblings,
            isLandscape = false,
            gameRectFrac = SnapRectFraction(0.05f, 0.10f, 0.95f, 0.50f),
        )
        assertEquals(0.84f, resEdge.xFraction, 0.0001f)
        assertEquals(0.53f, resEdge.yFraction, 0.0001f)
        assertTrue(resEdge.guides.any { it.kind == GuideKind.SIBLING_EDGE })
        assertTrue(resEdge.guides.any { it.kind == GuideKind.GAME_RECT_EDGE })
    }

    @Test
    fun mirrorSymmetryHelperMirrorsPartnerHorizontally() {
        val base = OrientationControlsLayout.defaultPortrait(ConsoleSystem.NES)
        val moved = applyControlMove(
            ctrl = base,
            el = EditorElement.SELECT,
            pos = CustomControlPos(0.32f, 0.88f, 1.1f),
            mirrorSymmetry = true,
        )
        assertEquals(0.32f, moved.selectPos.xFraction, 0.0001f)
        assertEquals(0.68f, moved.startPos.xFraction, 0.0001f)
        assertEquals(0.88f, moved.startPos.yFraction, 0.0001f)
    }

    @Test
    fun threeModeLeftControlAndFloatingZoneBackwardsCompatWork() {
        val dpad = SystemOverlayProfile(leftControlMode = 0, useAnalogStick = false)
        assertEquals(0, dpad.effectiveLeftControlMode())

        val legacyStick = SystemOverlayProfile(leftControlMode = 0, useAnalogStick = true)
        assertEquals(1, legacyStick.effectiveLeftControlMode())

        val visibleStick = SystemOverlayProfile(leftControlMode = 1, useAnalogStick = true)
        assertEquals(1, visibleStick.effectiveLeftControlMode())

        val floatingStick = SystemOverlayProfile(leftControlMode = 2, useAnalogStick = true)
        assertEquals(2, floatingStick.effectiveLeftControlMode())

        // Portrait floating stick requires left half (when not swapped) and y >= dockBarBottomPx
        assertTrue(isInFloatingStickZone(Offset(200f, 1500f), 1080f, swapDpadAndStick = false, isLandscape = false, isStretchMode = false, dockBarBottomPx = 1200f))
        assertFalse(isInFloatingStickZone(Offset(200f, 900f), 1080f, swapDpadAndStick = false, isLandscape = false, isStretchMode = false, dockBarBottomPx = 1200f))
        assertFalse(isInFloatingStickZone(Offset(700f, 1500f), 1080f, swapDpadAndStick = false, isLandscape = false, isStretchMode = false, dockBarBottomPx = 1200f))
        // Left-handed mode swaps active half to right half
        assertTrue(isInFloatingStickZone(Offset(700f, 1500f), 1080f, swapDpadAndStick = true, isLandscape = false, isStretchMode = false, dockBarBottomPx = 1200f))
    }

    @Test
    fun stormDriver13AndSemanticSortingAndCoreConfigFlowUpdateImmediately() {
        assertEquals("13.0.0", VulkanDriverRepository.LATEST_STORM_DRIVER_VERSION)
        val stormSpec = VulkanDriverRepository.ALL_REPOSITORIES.first { it.id == "storm_driver" }
        val fallback = VulkanDriverRepository.getOfflineFallbackForRepo(stormSpec)
        assertEquals(1, fallback.size)
        assertEquals("13.0.0", fallback.first().tagName)
        assertEquals("STORM_DRIVER_13.0.0.zip", fallback.first().assets.first().name)
        assertEquals(10453646L, fallback.first().assets.first().sizeBytes)

        val mirrors = VulkanDriverRepository.stormDriverMirrorsFor("13.0.0", "STORM_DRIVER_13.0.0.zip")
        assertEquals(4, mirrors.size)
        assertTrue(mirrors.any { it.contains("STORM_DRIVER_13.0.0.zip") && it.contains("stormgamesworld.ru") })
        assertTrue(mirrors.any { it.contains("releases/download/13.0.0/STORM_DRIVER_13.0.0.zip") })

        // Semantic sorting puts 13.0.0 before 12.0.0 even if 12.0.0 has a later published_at timestamp
        val jsonOutOfOrder = """
            [
              {
                "id": 12,
                "tag_name": "12.0.0",
                "name": "STORM DRIVER 12.0.0",
                "published_at": "2026-12-10T00:00:00Z",
                "assets": [
                  {"name": "STORM_DRIVER_12.0.0.zip", "browser_download_url": "https://example.com/12.zip", "size": 1000}
                ]
              },
              {
                "id": 13,
                "tag_name": "13.0.0",
                "name": "STORM DRIVER 13.0.0",
                "published_at": "2026-12-01T00:00:00Z",
                "assets": [
                  {"name": "STORM_DRIVER_13.0.0.zip", "browser_download_url": "https://example.com/13.zip", "size": 10453646}
                ]
              }
            ]
        """.trimIndent()
        val parsed = VulkanDriverRepository.parseReleasesJson(stormSpec, jsonOutOfOrder, isOfflineFallback = false)
        assertEquals(2, parsed.size)
        assertEquals("13.0.0", parsed[0].tagName)
        assertEquals("12.0.0", parsed[1].tagName)

        // CoreConfigFlow emits immediately on selectDriver & setSystemDriver
        val tempSo = createTempFile("libvulkan_test", ".so").toFile()
        try {
            val drv = InstalledVulkanDriver(
                id = "test-13",
                driverDir = tempSo.parentFile?.absolutePath.orEmpty(),
                soPath = tempSo.absolutePath,
                soFileName = tempSo.name,
                displayName = "STORM DRIVER 13.0.0",
                installedAtEpochMs = 1L,
            )
            VulkanDriverManager.selectDriver(drv)
            assertEquals(tempSo.absolutePath, NesPrefs.coreConfigFlow.value.customVulkanDriverPath)
            VulkanDriverManager.setSystemDriver()
            assertEquals("", NesPrefs.coreConfigFlow.value.customVulkanDriverPath)
        } finally {
            tempSo.delete()
        }
    }

    @Test
    fun settingsVideoHasNoDuplicateShaderAndFilterGalleryEntry() {
        val root = projectRoot()
        val videoSrc = File(root, "app/src/main/java/com/stormnes/emulator/ui/settings/SettingsVideoSection.kt")
            .readText(Charsets.UTF_8)
        val searchSrc = File(root, "app/src/main/java/com/stormnes/emulator/ui/settings/SettingsSearchDialog.kt")
            .readText(Charsets.UTF_8)

        assertFalse(
            "SettingsVideoSection must not duplicate vid_builtin_filter card",
            videoSrc.contains("R.string.vid_builtin_filter"),
        )
        assertFalse(
            "SettingsVideoSection must not use SettingsChoiceKind.VIDEO_FILTER",
            videoSrc.contains("SettingsChoiceKind.VIDEO_FILTER"),
        )
        assertTrue(
            "SettingsVideoSection must expose unified shader_gallery_title card",
            videoSrc.contains("R.string.shader_gallery_title") && videoSrc.contains("SettingsChoiceKind.SHADER_PRESET"),
        )
        assertFalse(
            "SettingsSearchDialog must not duplicate vid_builtin_filter entry",
            searchSrc.contains("R.string.vid_builtin_filter"),
        )
    }
}
