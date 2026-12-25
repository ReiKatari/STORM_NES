package com.stormnes.emulator.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import android.view.InputDevice
import com.stormnes.emulator.data.NesOverlayConfigHelper
import com.stormnes.emulator.model.ConsoleSystem
import com.stormnes.emulator.model.NesCoreConfig
import com.stormnes.emulator.model.SystemOverlayProfile
import com.stormnes.emulator.ui.common.StormBackButtonBottomPadding
import com.stormnes.emulator.ui.common.StormBackButtonIconSize
import com.stormnes.emulator.ui.common.StormBackButtonLandscapeSize
import com.stormnes.emulator.ui.common.StormBackButtonSize
import com.stormnes.emulator.ui.common.StormBackButtonTopPadding
import com.stormnes.emulator.ui.emulator.applyP1P2PortSwap
import com.stormnes.emulator.ui.emulator.isRealPhysicalGamepadDevice
import com.stormnes.emulator.ui.emulator.overlay.isInFloatingStickZone
import com.stormnes.emulator.ui.emulator.routeCombinedSlotMasks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.stormgames.nes.NativeCore
import java.io.File

class Rules21To24ComplianceTest {

    private fun repoRoot(): File {
        var cur: File? = File(".").canonicalFile
        while (cur != null) {
            if (File(cur, "app/build.gradle.kts").isFile) return cur
            cur = cur.parentFile
        }
        error("Could not locate STORM NES root")
    }

    @Test
    fun rule21CompactBackButtonAndLandscapeFullHeightMenus() {
        assertEquals(42.dp, StormBackButtonSize)
        assertEquals(38.dp, StormBackButtonLandscapeSize)
        assertEquals(19.dp, StormBackButtonIconSize)
        assertEquals(4.dp, StormBackButtonTopPadding)
        assertEquals(6.dp, StormBackButtonBottomPadding)

        val root = repoRoot()
        val pauseSrc = File(root, "app/src/main/java/com/stormnes/emulator/ui/emulator/PauseMenuOverlay.kt").readText()
        assertTrue("PauseMenuOverlay must fillMaxHeight in landscape", pauseSrc.contains("it.fillMaxHeight()"))
        assertFalse("PauseMenuOverlay must not cap landscape grid to 220.dp", pauseSrc.contains("220.dp"))

        val dialogsSrc = File(root, "app/src/main/java/com/stormnes/emulator/ui/common/WatermelonDialogs.kt").readText()
        assertTrue("StormDsDialogScaffold must expand full height in landscape", dialogsSrc.contains("isLandscape -> Modifier.fillMaxHeight()"))
    }

    @Test
    fun rule22ArcadePlatformsCycleStrictlyBetween8WayLeverAndFloatingStickNoDpad() {
        assertTrue(ConsoleSystem.VS_SYSTEM.isArcadeSystem)
        assertTrue(ConsoleSystem.PLAYCHOICE10.isArcadeSystem)
        for (nonArcade in listOf(ConsoleSystem.NES, ConsoleSystem.FAMICOM, ConsoleSystem.FDS, ConsoleSystem.DENDY, ConsoleSystem.NESMAKER)) {
            assertFalse("$nonArcade must not be treated as arcade", nonArcade.isArcadeSystem)
        }

        for (arcade in listOf(ConsoleSystem.VS_SYSTEM, ConsoleSystem.PLAYCHOICE10)) {
            val def = SystemOverlayProfile.defaultFor(arcade)
            assertEquals("Arcade default mode must be 1 (8-Way Lever)", 1, def.effectiveLeftControlMode(arcade))

            val legacyZero = SystemOverlayProfile(leftControlMode = 0, useAnalogStick = false)
            assertEquals("Arcade must never allow mode 0 (D-Pad)", 1, legacyZero.effectiveLeftControlMode(arcade))
            val normalized = NesOverlayConfigHelper.normalizeOverlayProfile(arcade, legacyZero)
            assertEquals(1, normalized.leftControlMode)
            assertTrue(normalized.useAnalogStick)

            assertEquals("Arcade lever -> floating", 2, def.nextLeftControlMode(arcade))
            val floating = def.copy(leftControlMode = 2, useAnalogStick = true)
            assertEquals("Arcade floating -> lever", 1, floating.nextLeftControlMode(arcade))
        }

        val nes = SystemOverlayProfile.defaultFor(ConsoleSystem.NES)
        assertEquals(1, nes.nextLeftControlMode(ConsoleSystem.NES))
        assertEquals(2, nes.copy(leftControlMode = 1, useAnalogStick = true).nextLeftControlMode(ConsoleSystem.NES))
        assertEquals(0, nes.copy(leftControlMode = 2, useAnalogStick = true).nextLeftControlMode(ConsoleSystem.NES))

        assertTrue(isInFloatingStickZone(Offset(200f, 600f), 2400f, swapDpadAndStick = false, isLandscape = true, isStretchMode = false, dockBarBottomPx = 0f))
        assertFalse(isInFloatingStickZone(Offset(1800f, 600f), 2400f, swapDpadAndStick = false, isLandscape = true, isStretchMode = false, dockBarBottomPx = 0f))

        val root = repoRoot()
        val dockSrc = File(root, "app/src/main/java/com/stormnes/emulator/ui/emulator/overlay/GamepadDockBar.kt").readText()
        assertFalse("STICK_TOGGLE must be shown on arcade systems", dockSrc.contains("&& !meta.isArcadeSystem"))
        val overlaySrc = File(root, "app/src/main/java/com/stormnes/emulator/ui/emulator/overlay/VirtualGamepadOverlay.kt").readText()
        assertFalse("VirtualGamepadOverlay must not hardcode arcade leftMode=1", overlaySrc.contains("if (meta.isArcadeSystem) 1"))
        val touchSrc = File(root, "app/src/main/java/com/stormnes/emulator/ui/emulator/overlay/GamepadTouchDispatcher.kt").readText()
        assertFalse("GamepadTouchDispatcher must not hardcode arcade leftMode=1", touchSrc.contains("if (m.isArcadeSystem) 1"))
        val studioSrc = File(root, "app/src/main/java/com/stormnes/emulator/ui/emulator/overlay/OverlayStudioTabs.kt").readText()
        assertTrue("OverlayStudioTabs must separate arcade 2-mode picker", studioSrc.contains("activeTab.isArcadeSystem"))
    }

    @Test
    fun rule23SinglePlayerOverlayOnlyAndSimultaneousP1P2AndNetplayRouting() {
        val root = repoRoot()
        val quickActions = File(root, "app/src/main/java/com/stormnes/emulator/ui/emulator/PauseMenuQuickActions.kt").readText()
        assertFalse("Pause menu must not expose 1P/2P virtual port toggle", quickActions.contains("\"virtual_port\""))

        val studioTabs = File(root, "app/src/main/java/com/stormnes/emulator/ui/emulator/overlay/OverlayStudioTabs.kt").readText()
        assertFalse("Overlay studio must not expose 1P/2P virtual port toggle", studioTabs.contains("virtual_port_title"))

        val emuAct = File(root, "app/src/main/java/com/stormnes/emulator/ui/emulator/EmulatorActivity.kt").readText()
        assertTrue("VirtualGamepadOverlay must always receive virtualPort = 0", emuAct.contains("virtualPort = 0"))

        // Simultaneous P1 + P2 physical controller routing (touch drives P1 only)
        val routed = routeCombinedSlotMasks(
            virtualPort = 0,
            touchKeyMask = NativeCore.KEY_A,
            touchTurboMask = 0,
            turboPulse = false,
            playerKeyMasks = intArrayOf(NativeCore.KEY_RIGHT, NativeCore.KEY_B, 0, 0),
            playerTurboMasks = intArrayOf(0, 0, 0, 0),
            playerAxisKeyMasks = intArrayOf(0, NativeCore.KEY_UP, 0, 0),
            playerAxisTurboMasks = intArrayOf(0, 0, 0, 0),
            playerAxisDpadMasks = intArrayOf(0, 0, 0, 0),
        )
        assertEquals(NativeCore.KEY_A or NativeCore.KEY_RIGHT, routed[0])
        assertEquals(NativeCore.KEY_B or NativeCore.KEY_UP, routed[1])
        assertEquals(0, applyP1P2PortSwap(0, swapP1P2 = false))
        assertEquals(1, applyP1P2PortSwap(0, swapP1P2 = true))
        assertEquals(0, applyP1P2PortSwap(1, swapP1P2 = true))

        // Netplay relay loop must survive dialog dismissal and drain native outbound relay packets
        val relayUi = File(root, "app/src/main/java/com/stormnes/emulator/netplay/UnifiedNetplay4ModeSection.kt").readText()
        assertTrue("Netplay UI must use shared StormInternetRelayClient", relayUi.contains("StormInternetRelayClient.shared"))
        assertFalse("Netplay UI must not kill relay loop in onDispose", relayUi.contains("onDispose { relayClient.stopRelayLoop() }"))

        val relayClient = File(root, "app/src/main/java/com/stormnes/emulator/netplay/StormInternetRelayClient.kt").readText()
        assertTrue(relayClient.contains("nativeNetplayPollOutboundRelay"))
        assertTrue(relayClient.contains("nativeNetplaySetRelayInfo"))

        val winInput = File(root, "windows/src/input.rs").readText(Charsets.UTF_8)
        assertTrue("Rust input.rs must poll all 4 controller ports", winInput.contains("pub fn poll_all_ports(&self) -> [u32; 4]"))
        val winAppJs = File(root, "windows/ui/app.js").readText(Charsets.UTF_8)
        assertTrue("Rust UI must wire Netplay section", winAppJs.contains("nav_netplay"))
    }

    @Test
    fun rule24AutoHideTouchOnGamepadDefaultTrueAndRealDeviceFiltering() {
        assertTrue("Android hideTouchOnGamepad must default to true", NesCoreConfig().hideTouchOnGamepad)

        val root = repoRoot()
        val winModels = File(root, "windows/src/models.rs").readText(Charsets.UTF_8)
        assertTrue("Rust AppSettings must default skin3d_enabled to false", winModels.contains("skin3d_enabled: false"))
        assertTrue("Rust AppSettings must default rewind_enabled to true", winModels.contains("rewind_enabled: true"))

        assertTrue(isRealPhysicalGamepadDevice("Xbox Wireless Controller", isVirtual = false, sources = InputDevice.SOURCE_GAMEPAD, hasGamepadButtons = true, hasJoystickAxes = true))
        assertTrue(isRealPhysicalGamepadDevice("USB Gamepad", isVirtual = false, sources = InputDevice.SOURCE_JOYSTICK, hasGamepadButtons = false, hasJoystickAxes = true))
        assertFalse(isRealPhysicalGamepadDevice("Virtual Gamepad", isVirtual = true, sources = InputDevice.SOURCE_GAMEPAD, hasGamepadButtons = true, hasJoystickAxes = true))
        assertFalse(isRealPhysicalGamepadDevice("uinput-fpc fingerprint", isVirtual = false, sources = InputDevice.SOURCE_JOYSTICK, hasGamepadButtons = true, hasJoystickAxes = false))
        assertFalse(isRealPhysicalGamepadDevice("Accelerometer Sensor", isVirtual = false, sources = InputDevice.SOURCE_JOYSTICK, hasGamepadButtons = false, hasJoystickAxes = true))
        assertFalse(isRealPhysicalGamepadDevice("AT Translated Set 2 keyboard", isVirtual = false, sources = InputDevice.SOURCE_KEYBOARD, hasGamepadButtons = false, hasJoystickAxes = false))

        val emuAct = File(root, "app/src/main/java/com/stormnes/emulator/ui/emulator/EmulatorActivity.kt").readText()
        assertTrue(emuAct.contains("inputBridge.registerDeviceListener()"))
        assertTrue(emuAct.contains("inputBridge.refreshConnectedGamepadState()"))
    }
}
