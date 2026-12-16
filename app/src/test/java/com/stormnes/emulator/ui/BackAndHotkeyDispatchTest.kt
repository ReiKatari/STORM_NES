package com.stormnes.emulator.ui

import android.view.MotionEvent
import com.stormnes.emulator.model.GamepadAxisBinding
import com.stormnes.emulator.model.PhysicalAction
import com.stormnes.emulator.ui.emulator.AxisHotkeyEdgeTracker
import com.stormnes.emulator.ui.emulator.PauseBackDecision
import com.stormnes.emulator.ui.emulator.resolvePauseBackDecision
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class BackAndHotkeyDispatchTest {

    private fun resolveRepoRoot(): File {
        var cur: File? = File(".").canonicalFile
        while (cur != null) {
            if (File(cur, "app/src/main/java/com/stormnes/emulator").isDirectory) return cur
            cur = cur.parentFile
        }
        error("Could not locate STORM NES repository root")
    }

    @Test
    fun gamepadAxisBindingEncodesDecodesAndLabelsAllAxes() {
        val rsRight = GamepadAxisBinding.encode(MotionEvent.AXIS_Z, true)
        assertTrue(GamepadAxisBinding.isAxis(rsRight))
        assertEquals(MotionEvent.AXIS_Z, GamepadAxisBinding.axisCode(rsRight))
        assertTrue(GamepadAxisBinding.isPositive(rsRight))
        assertEquals("RS ->", GamepadAxisBinding.label(rsRight))

        val rxRight = GamepadAxisBinding.encode(MotionEvent.AXIS_RX, true)
        assertEquals(MotionEvent.AXIS_RX, GamepadAxisBinding.axisCode(rxRight))
        assertTrue(GamepadAxisBinding.isPositive(rxRight))
        assertEquals("RX ->", GamepadAxisBinding.label(rxRight))

        val rzUp = GamepadAxisBinding.encode(MotionEvent.AXIS_RZ, false)
        assertEquals(MotionEvent.AXIS_RZ, GamepadAxisBinding.axisCode(rzUp))
        assertFalse(GamepadAxisBinding.isPositive(rzUp))
        assertEquals("RS up", GamepadAxisBinding.label(rzUp))

        val lt = GamepadAxisBinding.encode(MotionEvent.AXIS_LTRIGGER, true)
        assertEquals(MotionEvent.AXIS_LTRIGGER, GamepadAxisBinding.axisCode(lt))
        assertEquals("LT", GamepadAxisBinding.label(lt))

        val rt = GamepadAxisBinding.encode(MotionEvent.AXIS_RTRIGGER, true)
        assertEquals(MotionEvent.AXIS_RTRIGGER, GamepadAxisBinding.axisCode(rt))
        assertEquals("RT", GamepadAxisBinding.label(rt))

        val hatRight = GamepadAxisBinding.encode(MotionEvent.AXIS_HAT_X, true)
        assertEquals(MotionEvent.AXIS_HAT_X, GamepadAxisBinding.axisCode(hatRight))
        assertEquals("HAT ->", GamepadAxisBinding.label(hatRight))
    }

    @Test
    fun baselineCaptureAndNegativeRestingTriggersWorkCleanly() {
        val baseline = GamepadAxisBinding.computeCaptureBaseline(MotionEvent.AXIS_LTRIGGER, -1.0f, -1.0f)
        assertEquals(-1.0f, baseline, 0.001f)
        assertNull(GamepadAxisBinding.resolveCapturedAxis(MotionEvent.AXIS_LTRIGGER, -1.0f, baseline))
        val capturedLt = GamepadAxisBinding.resolveCapturedAxis(MotionEvent.AXIS_LTRIGGER, 0.2f, baseline)
        assertEquals(GamepadAxisBinding.encode(MotionEvent.AXIS_LTRIGGER, true), capturedLt)

        val rsBaseline = GamepadAxisBinding.computeCaptureBaseline(MotionEvent.AXIS_Z, 0.02f, -1.0f)
        assertNull(GamepadAxisBinding.resolveCapturedAxis(MotionEvent.AXIS_Z, 0.40f, rsBaseline))
        val capturedRs = GamepadAxisBinding.resolveCapturedAxis(MotionEvent.AXIS_Z, 0.65f, rsBaseline)
        assertEquals(GamepadAxisBinding.encode(MotionEvent.AXIS_Z, true), capturedRs)
    }

    @Test
    fun edgeTrackingAndContinuousHoldRewindSuppressDuplicatesAndSupportHysteresis() {
        val tracker = AxisHotkeyEdgeTracker()
        val rsRight = GamepadAxisBinding.encode(MotionEvent.AXIS_Z, true)
        val events = ArrayList<Pair<PhysicalAction, Boolean>>()

        tracker.evaluateBindings(0, listOf(Triple(rsRight, PhysicalAction.REWIND, 0.80f to -1.0f))) { a, p ->
            events.add(a to p)
        }
        assertEquals(listOf(PhysicalAction.REWIND to true), events)
        assertTrue(tracker.isActive(0, PhysicalAction.REWIND))

        tracker.evaluateBindings(0, listOf(Triple(rsRight, PhysicalAction.REWIND, 0.90f to -1.0f))) { a, p ->
            events.add(a to p)
        }
        assertEquals(1, events.size)
        assertTrue(tracker.isActive(0, PhysicalAction.REWIND))

        tracker.evaluateBindings(0, listOf(Triple(rsRight, PhysicalAction.REWIND, 0.35f to -1.0f))) { a, p ->
            events.add(a to p)
        }
        assertEquals(1, events.size)
        assertTrue(tracker.isActive(0, PhysicalAction.REWIND))

        tracker.evaluateBindings(0, listOf(Triple(rsRight, PhysicalAction.REWIND, 0.10f to -1.0f))) { a, p ->
            events.add(a to p)
        }
        assertEquals(listOf(PhysicalAction.REWIND to true, PhysicalAction.REWIND to false), events)
        assertFalse(tracker.isActive(0, PhysicalAction.REWIND))
    }

    @Test
    fun allHotkeyActionsAreHandledInEmulatorInputBridgeAndActivityWiresBackCallback() {
        val root = resolveRepoRoot()
        val bridgeText = File(root, "app/src/main/java/com/stormnes/emulator/ui/emulator/EmulatorInputBridge.kt").readText(Charsets.UTF_8)
        val actFile = File(root, "app/src/main/java/com/stormnes/emulator/ui/emulator/EmulatorActivity.kt")
        val actText = actFile.readText(Charsets.UTF_8)

        val hotkeyActions = PhysicalAction.entries.filter { it.coreKeyMask == 0 }
        hotkeyActions.forEach { action ->
            assertTrue(
                "PhysicalAction.${action.name} must be handled in EmulatorInputBridge.handleHotkey",
                bridgeText.contains("PhysicalAction.${action.name}"),
            )
        }
        assertTrue(actText.contains("onBackPressedDispatcher.addCallback"))
        assertTrue(actText.contains("inputBridge.rebuildFastInputCache()"))
    }

    @Test
    fun backButtonPauseMenuStateTransitionsNeverExitDuringGameplay() {
        assertEquals(PauseBackDecision.OPEN_PAUSE_MENU, resolvePauseBackDecision(isPausedMenuOpen = false, hasOpenSubModal = false))
        assertEquals(PauseBackDecision.RESUME_GAMEPLAY, resolvePauseBackDecision(isPausedMenuOpen = true, hasOpenSubModal = false))
        assertEquals(PauseBackDecision.DISMISS_SUB_MODAL, resolvePauseBackDecision(isPausedMenuOpen = true, hasOpenSubModal = true))
    }
}
