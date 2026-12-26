package com.stormnes.emulator.vulkandriver

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

class VulkanDriverPersistenceRegressionTest {

    @Test
    fun safeProbe_samePidConcurrentProbesNeverFalseRevert_otherPidDoesRevert() {
        val tmpDir = Files.createTempDirectory("storm_vk_probe_test").toFile()
        try {
            val lock = File(tmpDir, "vk_driver_probe.lock")
            val drv = "/data/user/0/com.stormnes.emulator/files/vulkan_drivers/driver-1/libvulkan_malisx2.so"

            // 1. Concurrent probes within the SAME live PID must all return true (no false crash revert).
            val threads = 6
            val pool = Executors.newFixedThreadPool(threads)
            val start = CountDownLatch(1)
            val done = CountDownLatch(threads)
            val reverted = AtomicInteger(0)
            for (i in 0 until threads) {
                pool.submit {
                    try {
                        start.await()
                        val ok = VulkanDriverSafeProbe.beginProbeWithPid(lock, drv, pid = 12345)
                        if (!ok) reverted.incrementAndGet()
                    } finally {
                        done.countDown()
                    }
                }
            }
            start.countDown()
            done.await()
            pool.shutdown()
            assertEquals("Same-PID concurrent probes must never falsely revert", 0, reverted.get())

            // 2. Single stale lock from a DIFFERENT PID (e.g. swipe/OOM) must NOT wipe manual selection;
            //    a 2nd consecutive cross-PID crash marker DOES revert to system driver.
            lock.writeText(VulkanDriverSafeProbe.encodeLockPayload(drv, pid = 99999), Charsets.UTF_8)
            assertTrue(
                "First stale lock must tolerate single kill without wiping manual driver",
                VulkanDriverSafeProbe.beginProbeWithPid(lock, drv, pid = 12345),
            )
            lock.writeText(VulkanDriverSafeProbe.encodeLockPayload(drv, pid = 88888), Charsets.UTF_8)
            assertFalse(
                "Two consecutive cross-PID crash markers must trigger revert",
                VulkanDriverSafeProbe.beginProbeWithPid(lock, drv, pid = 12345),
            )
            assertFalse("Stale lock file should be cleared after detecting repeated crash", lock.exists())

            // 3. Subsequent probe after lock cleared succeeds cleanly.
            assertTrue(VulkanDriverSafeProbe.beginProbeWithPid(lock, drv, pid = 12345))
        } finally {
            tmpDir.deleteRecursively()
        }
    }

    @Test
    fun diskReconcile_recoversInstalledDriverAndClearsOrphanActivePath() {
        val root = Files.createTempDirectory("storm_vk_disk_test").toFile()
        try {
            val pkgDir = File(root, "driver-11111111-2222-3333-4444-555555555555").apply { mkdirs() }
            val soFile = File(pkgDir, "libvulkan_malisx2.so").apply { writeBytes(ByteArray(32) { 1 }) }
            File(pkgDir, "meta.json").writeText(
                """
                {
                  "name": "malisx2 0.8.1 (62af14b8d4)",
                  "description": "Clean-room Vulkan driver for Arm Mali on kbase",
                  "author": "malisx2",
                  "driverVersion": "44.1.0",
                  "libraryName": "libvulkan_malisx2.so"
                }
                """.trimIndent(),
                Charsets.UTF_8,
            )

            // Prefs list is empty, active path points to a vanished legacy .so.
            val orphanPath = File(root, "driver-deleted/libvulkan_malisx2.so").absolutePath
            val res = VulkanDriverManager.reconcileInstalledDriversFromDisk(
                driversRootDir = root,
                existingList = emptyList(),
                activePath = orphanPath,
            )
            assertTrue("Reconcile must flag changed=true", res.changed)
            assertEquals("Orphaned missing active path must be cleared to system", "", res.activePath)
            assertEquals("On-disk driver must be recovered into installed list", 1, res.drivers.size)
            val recovered = res.drivers.first()
            assertEquals(soFile.absolutePath, recovered.soPath)
            assertEquals("libvulkan_malisx2.so", recovered.soFileName)
            assertEquals("malisx2", recovered.author)
            assertEquals("44.1.0", recovered.driverVersion)
            assertTrue(recovered.displayName.contains("malisx2 0.8.1"))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun uiAndPrefsContracts_validateFileExistenceAndCommitSync() {
        val projectRoot = File(System.getProperty("user.dir") ?: ".").let {
            if (File(it, "src/main/java").isDirectory) it else File(it, "app")
        }
        val cards = File(projectRoot, "src/main/java/com/stormnes/emulator/vulkandriver/VulkanDriverCards.kt").readText(Charsets.UTF_8)
        val telemetry = File(projectRoot, "src/main/java/com/stormnes/emulator/vulkandriver/VulkanTelemetryPanel.kt").readText(Charsets.UTF_8)
        val sheet = File(projectRoot, "src/main/java/com/stormnes/emulator/vulkandriver/VulkanDriverManagerSheet.kt").readText(Charsets.UTF_8)
        val prefs = File(projectRoot, "src/main/java/com/stormnes/emulator/data/NesPrefs.kt").readText(Charsets.UTF_8)

        assertTrue("VulkanDriverCards must verify activeDriverPath file exists", cards.contains("File(activeDriverPath).isFile"))
        assertTrue("VulkanTelemetryPanel must verify activeDriverPath file exists", telemetry.contains("File(activeDriverPath).isFile"))
        assertTrue("VulkanDriverManagerSheet must call syncInstalledDriversFromDisk", sheet.contains("syncInstalledDriversFromDisk(context)"))
        assertTrue("NesPrefs must persist core_config_json synchronously with commit()", prefs.contains(".commit()"))
    }
}
