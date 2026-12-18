package com.stormnes.emulator

import com.stormnes.emulator.model.NesCoreConfig
import com.stormnes.emulator.ui.emulator.FastForwardStepAccumulator
import com.stormnes.emulator.ui.emulator.RewindSpeedAccumulator
import com.stormnes.emulator.ui.emulator.applyP1P2PortSwap
import com.stormnes.emulator.ui.emulator.calibratedRewindFramesPerTick
import com.stormnes.emulator.ui.emulator.overlay.SPEED_HOTKEY_DOUBLE_TAP_MS
import com.stormnes.emulator.ui.emulator.overlay.SpeedHotkeyGestureController
import com.stormnes.emulator.ui.emulator.resolveExplicitPlayerAssignments
import com.stormnes.emulator.vulkandriver.InstalledVulkanDriver
import com.stormnes.emulator.vulkandriver.VulkanDriverManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * Regression tests for Tester Feedback BUG-T1..BUG-T7 and REQ-F1..REQ-F7:
 * - REQ-F1: Oboe DRC inversion removed, TV-safe buffer >= 1024, FCEUmm High sound quality, no Vulkan double VSync.
 * - REQ-F2: Soft keyboard (IME) gamepad typing pass-through in StormTvNavigation.
 * - REQ-F3: Sleek v1.3.0 bottom-center blue pill toast style.
 * - REQ-F4: Settings initial gamepad focus on every subpage.
 * - REQ-F5: Android 13 / Rockchip TV box stability (ADPF guard, safe HDMI refresh, configChanges).
 * - REQ-F6: Dedicated Full Exit button & confirmation dialog on Home screen.
 * - REQ-F7: Calibrated precision Rewind (0.5x = 2.5x slower) & exact fractional Fast-Forward (1.5x..8x + MAX).
 */
class StormNesTesterFixesTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun rewindAccumulator_matchesCalibratedPrecisionCurveAcrossAllLevels() {
        val expectedPer120Ticks = linkedMapOf(
            0.5f to 12,
            1.0f to 30,
            1.5f to 60,
            2.0f to 120,
            3.0f to 240,
            4.0f to 420,
        )
        var prev = 0
        for ((mult, expected) in expectedPer120Ticks) {
            val acc = RewindSpeedAccumulator()
            var steps = 0
            repeat(120) { steps += acc.nextStepCount(mult, rewindInterval = 1) }
            assertEquals("Rewind ${mult}x over 120 ticks (interval=1)", expected, steps)
            assertTrue("Rewind ${mult}x ($steps) must strictly exceed previous tier ($prev)", steps > prev)
            prev = steps
        }

        val accHalfInt2 = RewindSpeedAccumulator()
        var stepsHalfInt2 = 0
        repeat(120) { stepsHalfInt2 += accHalfInt2.nextStepCount(0.5f, rewindInterval = 2) }
        assertEquals("Rewind 0.5x at interval=2 should step 6 snapshots per 120 ticks", 6, stepsHalfInt2)

        val acc4xInt2 = RewindSpeedAccumulator()
        var steps4xInt2 = 0
        repeat(120) { steps4xInt2 += acc4xInt2.nextStepCount(4.0f, rewindInterval = 2) }
        assertEquals("Rewind 4.0x at interval=2 should step 210 snapshots per 120 ticks", 210, steps4xInt2)
        assertTrue("0.5x calibrated rate must be true slow-motion <= 0.12f", calibratedRewindFramesPerTick(0.5f) <= 0.12f)
    }

    @Test
    fun fastForwardAccumulator_matchesExactTargetSpeedAcrossAllLevels() {
        val expectedPer120Ticks = linkedMapOf(
            1.5f to 180,
            2.0f to 240,
            3.0f to 360,
            4.0f to 480,
            6.0f to 720,
            8.0f to 960,
        )
        var prev = 120
        for ((mult, expected) in expectedPer120Ticks) {
            val ffAcc = FastForwardStepAccumulator()
            var frames = 0
            repeat(120) { frames += ffAcc.nextSteps(mult, isUnlimited = false) }
            assertEquals("FastForward ${mult}x over 120 ticks", expected, frames)
            assertTrue("FastForward ${mult}x ($frames) must strictly exceed previous tier ($prev)", frames > prev)
            prev = frames
        }
        val unlimitedAcc = FastForwardStepAccumulator()
        var unlimFrames = 0
        repeat(120) { unlimFrames += unlimitedAcc.nextSteps(0f, isUnlimited = true) }
        assertEquals("Unlimited FastForward over 120 ticks", 960, unlimFrames)
    }

    @Test
    fun reqF1ToF6_audioImeBlueToastSettingsFocusStabilityAndExitInvariantsHold() {
        var dir = File(System.getProperty("user.dir") ?: ".").canonicalFile
        if (!File(dir, "core/jni/storm_oboe_audio.cpp").isFile && dir.parentFile != null) {
            dir = dir.parentFile
        }
        val oboe = File(dir, "core/jni/storm_oboe_audio.cpp").readText()
        assertFalse("Oboe must NOT call stream->getAvailableFrames()", oboe.contains("stream->getAvailableFrames()"))
        assertTrue("Oboe must configure TV-safe buffer size", oboe.contains("setBufferSizeInFrames"))
        val nesVa = File(dir, "core/src/storm_nes_video_audio.cpp").readText()
        assertTrue("FCEUmm must use High sound quality outside Lite", nesVa.contains("STORM_OPT_LITE ? \"Low\" : \"High\""))
        assertFalse("FCEUmm must NOT force muffled low-pass filter by default (E243)", nesVa.contains("fceumm_sndlowpass\") == 0) {\n        return set_val(opt_prof"))
        val vkSw = File(dir, "core/jni/storm_vk_swapchain.cpp").readText()
        assertTrue("Vulkan swapchain must recreate img_avail semaphore on failure (E265)", vkSw.contains("recreate_frame_img_avail_locked"))
        val vkInt = File(dir, "core/jni/storm_vk_internal.hpp").readText()
        assertTrue("Vulkan must use safe_close_vk_lib for custom ICDs (E265)", vkInt.contains("safe_close_vk_lib"))
        val surfHost = File(dir, "app/src/main/java/com/stormnes/emulator/ui/emulator/EmulatorSurfaceHost.kt").readText()
        assertTrue("EmulatorSurfaceHost must lazily allocate only the active surface (E266)", surfHost.contains("if (wantVulkan) ensureVkView() else ensureGlView()"))
        val dockBar = File(dir, "app/src/main/java/com/stormnes/emulator/ui/emulator/overlay/GamepadDockBar.kt").readText()
        assertTrue("Landscape wing hotkeys must be >= 46dp base (E250)", dockBar.contains("46.dp * hotkeyScale"))
        val platLay = File(dir, "app/src/main/java/com/stormnes/emulator/ui/emulator/overlay/GamepadPlatformLayouts.kt").readText()
        assertTrue("Landscape top reserve must protect MIC/COIN from overlapping 2x2 hotkeys (E251)", platLay.contains("landscapeHotkeyReservePx"))
        val ctrl = File(dir, "app/src/main/java/com/stormnes/emulator/ui/emulator/EmulatorController.kt").readText()
        assertTrue("EmulatorController must skip Choreographer VSync when Vulkan FIFO is active", ctrl.contains("!surfaceHost.useVulkanState.value"))

        val tvNav = File(dir, "app/src/main/java/com/stormnes/emulator/ui/common/StormTvNavigation.kt").readText()
        assertTrue("StormTvNavigation must pass through keys when IME is visible", tvNav.contains("isSoftwareKeyboardVisible"))

        val overlays = File(dir, "app/src/main/java/com/stormnes/emulator/ui/emulator/EmulatorOverlaysHost.kt").readText()
        assertTrue("statusToast must be anchored at BottomCenter", overlays.contains("Alignment.BottomCenter"))
        assertTrue("statusToast must use v1.3.0 blue gradient", overlays.contains("0xEB1D5FD6"))

        val settings = File(dir, "app/src/main/java/com/stormnes/emulator/ui/settings/SettingsScreen.kt").readText()
        assertTrue("SettingsScreen must focus pageContentFocus on subpages", settings.contains("pageContentFocus"))

        val adpf = File(dir, "core/jni/storm_adpf.cpp").readText()
        assertTrue("ADPF must guard Android API < 34 and Rockchip SoCs", adpf.contains("is_adpf_safe_device()"))
        assertTrue("ADPF must throttle and clamp duration reports (E266)", adpf.contains("tl_report_div"))
        val manifest = File(dir, "app/src/main/AndroidManifest.xml").readText()
        assertTrue("EmulatorActivity configChanges must cover uiMode and density", manifest.contains("uiMode|density"))

        val header = File(dir, "app/src/main/java/com/stormnes/emulator/ui/library/RomBrowserHeader.kt").readText()
        assertTrue("Home header must expose Full Exit button & confirm dialog", header.contains("showFullExitConfirm"))
        assertTrue("Home header must use STORM GCW-style StormIconDropdown Sort Bar (E256)", header.contains("StormIconDropdown") && header.contains("Icons.Filled.SortByAlpha"))
    }

    @Test
    fun speedHotkeyDoubleTapWindow_opensRadialMenuWithin450ms() {
        assertTrue("Double-tap window must be at least 400ms", SPEED_HOTKEY_DOUBLE_TAP_MS >= 400L)
        var active = false
        var radialOpened = 0
        val ctrl = SpeedHotkeyGestureController(
            isActive = { active },
            onSetActive = { active = it },
            onOpenRadialMenu = { radialOpened++ },
        )
        assertFalse(ctrl.onPointerDown(1000L))
        ctrl.onPointerUp(1070L)
        assertTrue("First short tap should toggle active ON", active)

        assertTrue("Second tap within window must open radial menu", ctrl.onPointerDown(1430L))
        assertEquals(1, radialOpened)
        assertFalse("Pre-tap inactive state must be restored when radial menu opens", active)
        ctrl.onPointerUp(1490L)
    }

    @Test
    fun explicitPlayerAssignments_honorPlayer1AndPlayer2Descriptors() {
        val devices = listOf(
            Triple(10, "desc-xbox-a", "Xbox Wireless Controller" to 1),
            Triple(20, "desc-dualsense-b", "DualSense Wireless Controller" to 2),
        )
        val assigned = resolveExplicitPlayerAssignments(
            devices = devices,
            player1Descriptor = "desc-dualsense-b",
            player2Descriptor = "desc-xbox-a",
        )
        assertEquals(0, assigned[20])
        assertEquals(1, assigned[10])
        assertEquals(1, applyP1P2PortSwap(0, swapP1P2 = true))
        assertEquals(0, applyP1P2PortSwap(1, swapP1P2 = true))
    }

    @Test
    fun coreConfigDefaults_includePlayer2SettingsAndHideFpsByDefault() {
        val cfg = NesCoreConfig()
        assertFalse("FPS counter must be disabled by default", cfg.showFpsCounter)
        assertTrue("Touch overlay must auto-hide when physical gamepad connects", cfg.hideTouchOnGamepad)
        assertEquals("", cfg.player1DeviceDescriptor)
        assertEquals("", cfg.player2DeviceDescriptor)
        assertEquals(15, cfg.player2TurboRateHz)
        assertTrue(cfg.player2VibrationEnabled)
    }

    @Test
    fun vulkanDriverMetadata_preservesVersionAndSelfHealsFromMetaJsonOnDisk() {
        val driverDir = tempFolder.newFolder("driver-malisx2")
        val soFile = File(driverDir, "libvulkan_panfrost.so").apply { writeBytes(byteArrayOf(0x7F, 0x45, 0x4C, 0x46)) }
        File(driverDir, "meta.json").writeText(
            """
            {
              "name": "MaliSX2 PanVK",
              "version": "v2.4.1",
              "author": "bmdhacks",
              "description": "Arm Mali PanVK driver"
            }
            """.trimIndent(),
        )
        val bareStored = InstalledVulkanDriver(
            id = "malisx2-id",
            driverDir = driverDir.absolutePath,
            soPath = soFile.absolutePath,
            soFileName = soFile.name,
            displayName = "MaliSX2 PanVK",
            author = null,
            driverVersion = null,
            description = null,
        )
        val healed = VulkanDriverManager.findInstalledDriverByPath(soFile.absolutePath, listOf(bareStored))
        assertNotNull(healed)
        assertEquals("v2.4.1", healed!!.driverVersion)
        assertEquals("bmdhacks", healed.author)
        val label = healed.formattedDetailedLabel()
        assertTrue("Label must preserve version without v prefix: $label", label.contains("2.4.1"))
        assertTrue("Label must preserve author: $label", label.contains("bmdhacks"))
        assertFalse("Label must not contain bare v2.4.1 prefix: $label", label.contains("v2.4.1"))
    }
}
