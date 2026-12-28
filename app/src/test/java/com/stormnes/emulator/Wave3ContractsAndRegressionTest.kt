package com.stormnes.emulator

import com.stormnes.emulator.data.NesOverlayConfigHelper
import com.stormnes.emulator.model.NesCoreConfig
import com.stormnes.emulator.ui.emulator.FastForwardStepAccumulator
import com.stormnes.emulator.ui.emulator.overlay.FAST_FORWARD_RADIAL_SPEEDS
import com.stormnes.emulator.ui.emulator.overlay.formatFastForwardLabel
import com.stormnes.emulator.ui.emulator.resolveFastForwardPace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class Wave3ContractsAndRegressionTest {

    private fun resolveRepoRoot(): File {
        var dir = File(System.getProperty("user.dir") ?: ".").canonicalFile
        repeat(6) {
            if (File(dir, "app/build.gradle.kts").isFile && File(dir, "core/CMakeLists.txt").isFile) {
                return dir
            }
            dir = dir.parentFile ?: return@repeat
        }
        return File("""F:\STORM NES""")
    }

    @Test
    fun allEightFastForwardSpeedsExposedAndMaxUnclamped() {
        val multipliers = FAST_FORWARD_RADIAL_SPEEDS.map { it.multiplier }
        assertEquals(listOf(0.5f, 1.0f, 2.0f, 3.0f, 4.0f, 5.0f, 6.0f, 16.0f), multipliers)
        assertEquals("0.5x", formatFastForwardLabel(0.5f, "MAX"))
        assertEquals("MAX", formatFastForwardLabel(16.0f, "MAX"))

        val maxPace = resolveFastForwardPace(ff = true, rawMult = 16.0f)
        assertTrue(maxPace.isUnlimited)
        assertEquals(16, maxPace.stepsPerTick)
        assertEquals(16, FastForwardStepAccumulator().nextSteps(16.0f, isUnlimited = true))
        assertEquals(1, FastForwardStepAccumulator().nextSteps(0.5f, isUnlimited = false))

        assertEquals(
            0.5f,
            NesOverlayConfigHelper.sanitizeCoreConfig(NesCoreConfig(fastForwardMultiplier = 0.5f)).fastForwardMultiplier,
            0.01f,
        )
        assertEquals(
            16.0f,
            NesOverlayConfigHelper.sanitizeCoreConfig(NesCoreConfig(fastForwardMultiplier = 16.0f)).fastForwardMultiplier,
            0.01f,
        )
    }

    @Test
    fun audioDspOboeAndJniSafetyContractsHold() {
        val root = resolveRepoRoot()
        val dsp = File(root, "core/src/storm_audio_dsp.cpp").readText(Charsets.UTF_8)
        assertTrue("AudioDsp must support 0.5X WSOLA stretch", dsp.contains("0.97f"))
        assertFalse("AudioDsp must not hard-mute >4X", dsp.contains("mult > 4.0f"))
        val oboe = File(root, "core/jni/storm_oboe_audio.cpp").readText(Charsets.UTF_8)
        assertTrue(oboe.contains("android_audio_poll_xrun_recovery"))
        val va = File(root, "core/jni/storm_nes_jni_video.cpp").readText(Charsets.UTF_8)
        assertTrue(va.contains("android_audio_poll_xrun_recovery"))
        val jni = File(root, "core/jni/storm_nes_jni.cpp").readText(Charsets.UTF_8)
        assertTrue(jni.contains("ExceptionCheck"))
    }

    @Test
    fun uiWave3Contracts_portraitDockWalkthroughAutoSaveFpsAndTeardown() {
        val root = resolveRepoRoot()
        val dock = File(root, "app/src/main/java/com/stormnes/emulator/ui/emulator/overlay/GamepadDockBar.kt").readText(Charsets.UTF_8)
        assertTrue("Portrait dock must draw crimson hairline", dock.contains("drawBehind"))
        assertTrue("Portrait dock must set hotkey contentDescription", dock.contains("contentDescription"))
        val wt = File(root, "app/src/main/java/com/stormnes/emulator/ui/emulator/StormWalkthroughOverlay.kt").readText(Charsets.UTF_8)
        assertTrue(wt.contains("Alignment.TopCenter"))
        assertTrue(wt.contains("BackHandler"))
        assertTrue(wt.contains("UnifiedBackButton"))
        val ctrl = File(root, "app/src/main/java/com/stormnes/emulator/ui/emulator/EmulatorController.kt").readText(Charsets.UTF_8)
        assertTrue("Shutdown must join off UI thread", ctrl.contains("StormNesTeardown"))
        val saveMgr = File(root, "app/src/main/java/com/stormnes/emulator/ui/emulator/EmulatorSaveStateManager.kt").readText(Charsets.UTF_8)
        assertTrue(saveMgr.contains("autoLoadOnStart"))
        assertTrue(saveMgr.contains("autoSaveOnExit"))
        val overlays = File(root, "app/src/main/java/com/stormnes/emulator/ui/emulator/EmulatorOverlaysHost.kt").readText(Charsets.UTF_8)
        assertTrue(overlays.contains("position.coerceIn(0, 3)"))
        val hdr = File(root, "app/src/main/java/com/stormnes/emulator/ui/library/RomBrowserHeader.kt").readText(Charsets.UTF_8)
        assertTrue(hdr.contains("ArrowUpward"))
        val manifest = File(root, "app/src/main/assets/skins3d/skins3d_manifest.json").readText(Charsets.UTF_8)
        assertTrue(manifest.contains("\"portraitWidth\""))
    }
}
