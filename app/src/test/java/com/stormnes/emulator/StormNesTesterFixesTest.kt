package com.stormnes.emulator

import com.stormnes.emulator.model.NesCoreConfig
import com.stormnes.emulator.ui.emulator.RewindSpeedAccumulator
import com.stormnes.emulator.ui.emulator.applyP1P2PortSwap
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
 * Regression tests for Tester Feedback BUG-T1..BUG-T7:
 * - BUG-T2: Rewind pacing with rewindInterval 1 & 2, and generous double-tap radial menu window.
 * - BUG-T3: Explicit Player 1 & Player 2 physical controller binding and independent P2 config fields.
 * - BUG-T7: Custom Vulkan driver rich detailed label and meta.json disk self-healing after restart.
 */
class StormNesTesterFixesTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun rewindAccumulator_matchesExactRealTimeSpeedAcrossIntervals() {
        val acc1xInterval1 = RewindSpeedAccumulator()
        var steps1x = 0
        repeat(60) { steps1x += acc1xInterval1.nextStepCount(1.0f, rewindInterval = 1) }
        assertEquals("1x at interval=1 should step 60 snapshots/sec", 60, steps1x)

        val acc1xInterval2 = RewindSpeedAccumulator()
        var steps1xInt2 = 0
        repeat(60) { steps1xInt2 += acc1xInterval2.nextStepCount(1.0f, rewindInterval = 2) }
        assertEquals("1x at interval=2 should step 30 snapshots/sec (=60 game frames/sec)", 30, steps1xInt2)

        val accHalf = RewindSpeedAccumulator()
        var stepsHalf = 0
        repeat(60) { stepsHalf += accHalf.nextStepCount(0.5f, rewindInterval = 1) }
        assertEquals("0.5x at interval=1 should step 30 snapshots/sec", 30, stepsHalf)

        val acc4xInterval2 = RewindSpeedAccumulator()
        var steps4xInt2 = 0
        repeat(60) { steps4xInt2 += acc4xInterval2.nextStepCount(4.0f, rewindInterval = 2) }
        assertEquals("4x at interval=2 should step 120 snapshots/sec (=240 game frames/sec)", 120, steps4xInt2)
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

        // Second tap 360ms later (used to miss at 280ms!) must open radial menu and restore pre-tap state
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
        // Explicitly bind DualSense to P1 and Xbox to P2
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
        // Simulate legacy stored driver missing driverVersion/author after restart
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
