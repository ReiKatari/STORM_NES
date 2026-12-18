package com.stormnes.emulator.ui

import com.stormnes.emulator.data.NesOverlayConfigHelper
import com.stormnes.emulator.data.NesPrefs
import com.stormnes.emulator.model.ConsoleSystem
import com.stormnes.emulator.model.NesCoreConfig
import com.stormnes.emulator.ui.emulator.RewindSpeedAccumulator
import com.stormnes.emulator.ui.emulator.applyP1P2PortSwap
import com.stormnes.emulator.ui.emulator.overlay.REWIND_RADIAL_SPEEDS
import com.stormnes.emulator.ui.emulator.overlay.computeOverlayControlRects
import com.stormnes.emulator.ui.emulator.overlay.formatRewindSpeedLabel
import com.stormnes.emulator.ui.emulator.overlay.resolveNonDpadMaskAt
import com.stormnes.emulator.ui.emulator.overlay.resolvePlatformLayoutMeta
import com.stormnes.emulator.ui.emulator.resolveRewindTapSteps
import com.stormnes.emulator.ui.emulator.routeCombinedSlotMasks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.stormgames.nes.NativeCore

class StormNesDirectivesTest {

    @Test
    fun vsSystemAndAllPlatformsExposeExpectedSelectStartAndCoinControls() {
        for (system in ConsoleSystem.entries) {
            val profile = NesPrefs.defaultOverlayFor(system)
            val meta = resolvePlatformLayoutMeta(system, profile)
            assertTrue("Expected SELECT pill visible on $system", meta.showSelectButton)
            assertTrue("Expected START pill visible on $system", meta.showStartButton)

            val rects = computeOverlayControlRects(
                width = 1080f,
                height = 2400f,
                system = system,
                profile = profile,
            )
            val hitSelect = resolveNonDpadMaskAt(rects.selectCenter, rects, profile, meta)
            val hitStart = resolveNonDpadMaskAt(rects.startCenter, rects, profile, meta)
            val hitShoulderL = resolveNonDpadMaskAt(rects.shoulderLCenter, rects, profile, meta)

            when (system) {
                ConsoleSystem.VS_SYSTEM -> {
                    assertEquals("1P", meta.selectLabel)
                    assertEquals("2P", meta.startLabel)
                    assertEquals(NativeCore.KEY_SELECT, meta.selectKeyBit)
                    assertEquals(NativeCore.KEY_START, meta.startKeyBit)
                    assertEquals(NativeCore.KEY_SELECT, hitSelect)
                    assertEquals(NativeCore.KEY_START, hitStart)
                    assertEquals(NativeCore.KEY_COIN, hitShoulderL)
                    assertEquals("COIN", meta.leftActionLabel)
                }
                ConsoleSystem.PLAYCHOICE10 -> {
                    assertEquals("SELECT", meta.selectLabel)
                    assertEquals("START", meta.startLabel)
                    assertEquals(NativeCore.KEY_PC10_CH_SEL, meta.selectKeyBit)
                    assertEquals(NativeCore.KEY_START, meta.startKeyBit)
                    assertEquals(NativeCore.KEY_PC10_CH_SEL, hitSelect)
                    assertEquals(NativeCore.KEY_START, hitStart)
                    assertEquals(NativeCore.KEY_COIN, hitShoulderL)
                }
                ConsoleSystem.FAMICOM -> {
                    assertEquals(NativeCore.KEY_SELECT, hitSelect)
                    assertEquals(NativeCore.KEY_START, hitStart)
                    assertEquals(NativeCore.KEY_MIC, hitShoulderL)
                }
                ConsoleSystem.FDS -> {
                    assertEquals(NativeCore.KEY_SELECT, hitSelect)
                    assertEquals(NativeCore.KEY_START, hitStart)
                    assertEquals(NativeCore.KEY_DISK_FLIP, hitShoulderL)
                }
                else -> {
                    assertEquals(NativeCore.KEY_SELECT, hitSelect)
                    assertEquals(NativeCore.KEY_START, hitStart)
                }
            }
        }
    }

    @Test
    fun vsSystemLandscapeTouchHitsCoinAndBothPills() {
        val profile = NesPrefs.defaultOverlayFor(ConsoleSystem.VS_SYSTEM)
        val meta = resolvePlatformLayoutMeta(ConsoleSystem.VS_SYSTEM, profile)
        val rects = computeOverlayControlRects(
            width = 2400f,
            height = 1080f,
            system = ConsoleSystem.VS_SYSTEM,
            profile = profile,
        )
        assertEquals(NativeCore.KEY_SELECT, resolveNonDpadMaskAt(rects.selectCenter, rects, profile, meta))
        assertEquals(NativeCore.KEY_START, resolveNonDpadMaskAt(rects.startCenter, rects, profile, meta))
        assertEquals(NativeCore.KEY_COIN, resolveNonDpadMaskAt(rects.shoulderLCenter, rects, profile, meta))
    }

    @Test
    fun rewindRadialSpeedsSanitizationAndAccumulatorWorkAccurately() {
        assertEquals(listOf("0.5x", "1x", "1.5x", "2x", "3x", "4x"), REWIND_RADIAL_SPEEDS.map { it.label })
        assertEquals("0.5x", formatRewindSpeedLabel(0.5f))
        assertEquals("1x", formatRewindSpeedLabel(1.0f))
        assertEquals("1.5x", formatRewindSpeedLabel(1.5f))
        assertEquals("4x", formatRewindSpeedLabel(4.0f))

        assertEquals(1.0f, NesOverlayConfigHelper.sanitizeCoreConfig(NesCoreConfig(rewindSpeedMultiplier = Float.NaN)).rewindSpeedMultiplier, 0.001f)
        assertEquals(0.5f, NesOverlayConfigHelper.sanitizeCoreConfig(NesCoreConfig(rewindSpeedMultiplier = 0.1f)).rewindSpeedMultiplier, 0.001f)
        assertEquals(4.0f, NesOverlayConfigHelper.sanitizeCoreConfig(NesCoreConfig(rewindSpeedMultiplier = 9.0f)).rewindSpeedMultiplier, 0.001f)

        val acc = RewindSpeedAccumulator()
        val stepsHalf = (0 until 10).sumOf { acc.nextStepCount(0.5f) }
        assertEquals(1, stepsHalf)

        acc.reset()
        val steps15 = (0 until 4).map { acc.nextStepCount(1.5f) }
        assertEquals(listOf(0, 1, 0, 1), steps15)

        acc.reset()
        assertEquals(20, (0 until 10).sumOf { acc.nextStepCount(3.0f) })
        acc.reset()
        assertEquals(35, (0 until 10).sumOf { acc.nextStepCount(4.0f) })
        assertEquals(1, resolveRewindTapSteps(0.5f))
        assertEquals(2, resolveRewindTapSteps(2.0f))
        assertEquals(4, resolveRewindTapSteps(4.0f))
    }

    @Test
    fun player2PhysicalAndVirtualPortRoutingAndSwapWorkCleanly() {
        assertEquals(0, applyP1P2PortSwap(0, swapP1P2 = false))
        assertEquals(1, applyP1P2PortSwap(1, swapP1P2 = false))
        assertEquals(1, applyP1P2PortSwap(0, swapP1P2 = true))
        assertEquals(0, applyP1P2PortSwap(1, swapP1P2 = true))
        assertEquals(2, applyP1P2PortSwap(2, swapP1P2 = true))

        val pKeys = intArrayOf(NativeCore.KEY_LEFT, NativeCore.KEY_RIGHT, 0, 0)
        val pTurbo = intArrayOf(0, 0, 0, 0)
        val axKeys = intArrayOf(0, 0, 0, 0)
        val axTurbo = intArrayOf(0, 0, 0, 0)
        val axDpad = intArrayOf(0, 0, 0, 0)

        // Touch on Virtual Port 0 (1P) merges with P1 while physical P2 keeps its own mask
        val port0Masks = routeCombinedSlotMasks(
            virtualPort = 0,
            touchKeyMask = NativeCore.KEY_A,
            touchTurboMask = NativeCore.KEY_B,
            turboPulse = true,
            playerKeyMasks = pKeys,
            playerTurboMasks = pTurbo,
            playerAxisKeyMasks = axKeys,
            playerAxisTurboMasks = axTurbo,
            playerAxisDpadMasks = axDpad,
        )
        assertEquals(NativeCore.KEY_LEFT or NativeCore.KEY_A or NativeCore.KEY_B, port0Masks[0])
        assertEquals(NativeCore.KEY_RIGHT, port0Masks[1])

        // Touch on Virtual Port 1 (2P) routes touch + turbo cleanly to P2 without polluting P1
        val port1Masks = routeCombinedSlotMasks(
            virtualPort = 1,
            touchKeyMask = NativeCore.KEY_A,
            touchTurboMask = NativeCore.KEY_B,
            turboPulse = true,
            playerKeyMasks = pKeys,
            playerTurboMasks = pTurbo,
            playerAxisKeyMasks = axKeys,
            playerAxisTurboMasks = axTurbo,
            playerAxisDpadMasks = axDpad,
        )
        assertEquals(NativeCore.KEY_LEFT, port1Masks[0])
        assertEquals(NativeCore.KEY_RIGHT or NativeCore.KEY_A or NativeCore.KEY_B, port1Masks[1])
    }
}
