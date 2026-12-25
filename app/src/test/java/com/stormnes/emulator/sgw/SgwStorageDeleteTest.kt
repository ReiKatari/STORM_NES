package com.stormnes.emulator.sgw

import com.stormnes.emulator.data.RomDeleteStatus
import com.stormnes.emulator.data.RomDeletionHelper
import com.stormnes.emulator.model.RomEntry
import com.stormnes.emulator.ui.sgw.SgwPlatformIcons
import com.stormnes.emulator.utils.RemovableStorageHelper
import com.stormnes.emulator.utils.StorageVolumeKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.stormgames.nes.NativeCore
import java.io.File
import java.nio.file.Files

class SgwStorageDeleteTest {

    private fun resolveRepoRoot(): File {
        var cur: File? = File(".").canonicalFile
        while (cur != null) {
            if (File(cur, "app/src/main/res/values/strings.xml").isFile) return cur
            cur = cur.parentFile
        }
        error("Could not locate STORM NES repository root")
    }

    private fun makeRom(
        uriString: String,
        fileName: String,
        internalTitle: String,
        platform: Int = NativeCore.PLATFORM_NES,
        gameCode: String = "",
        region: String = "World",
        crc32: Long = 0L,
        md5: String = "",
        romSize: Long = 1024L,
        hwFlags: Int = 0,
        isCloudSgw: Boolean = false,
        sgwGameId: Int = 0,
    ) = RomEntry(
        uriString = uriString,
        fileName = fileName,
        internalTitle = internalTitle,
        platform = platform,
        gameCode = gameCode,
        region = region,
        crc32 = crc32,
        md5 = md5,
        romSize = romSize,
        hwFlags = hwFlags,
        isCloudSgw = isCloudSgw,
        sgwGameId = sgwGameId,
    )

    @Test
    fun sgwPlatformIconsCoverAllPlatformsAndAssetsExist() {
        val root = resolveRepoRoot()
        val androidDir = File(root, "app/src/main/res/drawable-nodpi")
        assertTrue(File(root, "windows/assets/icon.png").isFile)
        val winAppJs = File(root, "windows/ui/app.js").readText(Charsets.UTF_8)
        assertTrue("Rust UI app.js must define inline SVG ICON map", winAppJs.contains("const ICON = {"))
        assertTrue("Rust UI app.js must wire SGW platform filter", winAppJs.contains("sgwPlatform"))
        val winSgwRs = File(root, "windows/src/sgw.rs").readText(Charsets.UTF_8)
        assertTrue("Rust sgw.rs must target stormgamesworld.ru", winSgwRs.contains("https://stormgamesworld.ru"))

        assertEquals("ic_plat_all", SgwPlatformIcons.iconNameForPlatform(null))
        assertTrue(File(androidDir, "ic_plat_all.png").isFile)

        SgwPlatform.entries.forEach { plat ->
            val iconName = SgwPlatformIcons.iconNameForPlatform(plat)
            assertTrue("Icon name must start with ic_plat_ for $plat", iconName.startsWith("ic_plat_"))
            assertTrue("Missing Android drawable $iconName.png", File(androidDir, "$iconName.png").isFile)
        }
    }

    @Test
    fun deleteHelperDeletesLocalFileAndBlocksCloudSgw() {
        val tempDir = Files.createTempDirectory("storm_nes_del_test").toFile()
        try {
            val romFile = File(tempDir, "SuperMarioBros.nes").apply { writeBytes(ByteArray(1024) { 0x4E }) }
            val localRom = makeRom(
                uriString = romFile.toURI().toString(),
                fileName = romFile.name,
                internalTitle = "Super Mario Bros.",
                platform = NativeCore.PLATFORM_NES,
            )
            val res = RomDeletionHelper.deleteLocalFileEntry(localRom)
            assertEquals(RomDeleteStatus.DELETED, res.status)
            assertEquals(1, res.deletedFilesCount)
            assertFalse("Local ROM file must be removed", romFile.exists())

            val cloudRom = makeRom(
                uriString = "sgw://game/nes/77/0",
                fileName = "CloudMario.nes",
                internalTitle = "Cloud Mario",
                platform = NativeCore.PLATFORM_NES,
                isCloudSgw = true,
                sgwGameId = 77,
            )
            val cloudRes = RomDeletionHelper.deleteLocalFileEntry(cloudRom)
            assertEquals(RomDeleteStatus.BLOCKED_CLOUD, cloudRes.status)
            assertEquals(0, cloudRes.deletedFilesCount)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun removableStorageHandlesNullUuidAndPreservesUnreachableFolders() {
        val keyFromMedia = RemovableStorageHelper.resolveVolumeKey(
            uuid = null,
            mediaStoreVolumeName = "usb_otg_exfat",
            directoryPath = "/storage/USB1",
            description = "USB Drive",
            fallbackIndex = 1,
        )
        assertEquals("usb_otg_exfat", keyFromMedia)

        val keyFromFallback = RemovableStorageHelper.resolveVolumeKey(
            uuid = null,
            mediaStoreVolumeName = null,
            directoryPath = null,
            description = "Kingston USB OTG",
            fallbackIndex = 2,
        )
        assertTrue("Synthetic key must be non-blank", keyFromFallback.startsWith("usb_"))
        assertEquals(StorageVolumeKind.USB_OTG, RemovableStorageHelper.classifyVolumeKind("USB Mass Storage", "/mnt/usb"))
        assertEquals(StorageVolumeKind.MICRO_SD, RemovableStorageHelper.classifyVolumeKind("SD Card", "/storage/1234-5678"))

        val unreachableSaf = listOf("content://com.android.externalstorage.documents/tree/ABCD-1234%3ARoms")
        val safChild = "content://com.android.externalstorage.documents/tree/ABCD-1234%3ARoms/document/ABCD-1234%3ARoms%2FContra.nes"
        val otherSaf = "content://com.android.externalstorage.documents/tree/primary%3ARoms/document/primary%3ARoms%2FMetroid.nes"
        assertTrue(RomDeletionHelper.belongsToUnreachableFolder(safChild, unreachableSaf))
        assertFalse(RomDeletionHelper.belongsToUnreachableFolder(otherSaf, unreachableSaf))

        val unreachableLocal = listOf("file:///storage/USB1/ROMS")
        assertTrue(RomDeletionHelper.belongsToUnreachableFolder("file:///storage/USB1/ROMS/Sub/Contra.nes", unreachableLocal))
        assertFalse(RomDeletionHelper.belongsToUnreachableFolder("file:///storage/emulated/0/ROMS/Contra.nes", unreachableLocal))
    }

    @Test
    fun sgwDirectPlayMergesCloudItemsAndEvictsLruStreamCache() {
        val localContra = makeRom(
            uriString = "file:///roms/Contra.nes",
            fileName = "Contra.nes",
            internalTitle = "Contra",
            platform = NativeCore.PLATFORM_NES,
            md5 = "11111111111111111111111111111111",
        )
        val installedMeta = mapOf(
            localContra.uriString to SgwInstalledMeta(
                gameId = 10,
                platform = SgwPlatform.NES,
                version = "1.0",
                isTranslated = false,
                md5 = localContra.md5,
            ),
        )
        val catalog = listOf(
            SgwGameEntry(
                id = 10,
                title = "Contra",
                normalizedTitle = "contra",
                platform = SgwPlatform.NES,
                version = "1.0",
                releaseYear = 1988,
                fileSizeBytes = 131_088L,
                coverUrl = "https://stormgamesworld.ru/covers/10.png",
                downloadUrl = "https://stormgamesworld.ru/api/games/10/download",
                fallbackDownloadUrl = null,
                sourceKind = SgwSourceKind.MAIN_CATALOG,
                hasTranslation = false,
                translatorTeam = null,
            ),
            SgwGameEntry(
                id = 20,
                title = "Battletoads",
                normalizedTitle = "battletoads",
                platform = SgwPlatform.NES,
                version = "1.0",
                releaseYear = 1991,
                fileSizeBytes = 262_160L,
                coverUrl = "https://stormgamesworld.ru/covers/20.png",
                downloadUrl = "https://stormgamesworld.ru/api/games/20/download",
                fallbackDownloadUrl = null,
                sourceKind = SgwSourceKind.TRANSLATION,
                hasTranslation = true,
                translatorTeam = "STORM TEAM",
                translationReleaseId = 5,
                isStormTeam = true,
            ),
        )

        val disabled = SgwDirectPlayManager.mergeCatalogWithLocalRoms(
            localRoms = listOf(localContra),
            catalogEntries = catalog,
            installedMetaByUri = installedMeta,
            directPlayEnabled = false,
        )
        assertEquals(1, disabled.size)

        val enabled = SgwDirectPlayManager.mergeCatalogWithLocalRoms(
            localRoms = listOf(localContra),
            catalogEntries = catalog,
            installedMetaByUri = installedMeta,
            directPlayEnabled = true,
            cloudFavoriteUris = setOf("sgw://game/nes/20/5"),
        )
        assertEquals("Installed SGW game must deduplicate; only cloud game 20 added", 2, enabled.size)
        val cloud = enabled.first { it.isCloudSgw }
        assertEquals(20, cloud.sgwGameId)
        assertTrue(cloud.isFavorite)
        assertTrue(cloud.sgwIsStormTeam)
        assertEquals("RUS", cloud.region)

        val cacheRoot = Files.createTempDirectory("storm_nes_lru_test").toFile()
        try {
            val oldDir = File(cacheRoot, "1_100_0").apply { mkdirs() }
            File(oldDir, "old.nes").writeBytes(ByteArray(600))
            oldDir.setLastModified(1_000_000L)

            val midDir = File(cacheRoot, "1_101_0").apply { mkdirs() }
            File(midDir, "mid.nes").writeBytes(ByteArray(600))
            midDir.setLastModified(2_000_000L)

            val keepDir = File(cacheRoot, "1_102_0").apply { mkdirs() }
            File(keepDir, "new.nes").writeBytes(ByteArray(600))
            keepDir.setLastModified(3_000_000L)

            val evicted = SgwDirectPlayManager.trimStreamCache(cacheRoot, maxBytes = 1000L, keepDir = keepDir)
            assertEquals(2, evicted)
            assertFalse(oldDir.exists())
            assertFalse(midDir.exists())
            assertTrue("Protected keepDir must survive eviction", keepDir.exists())
        } finally {
            cacheRoot.deleteRecursively()
        }
    }
}
