package com.stormnes.emulator.data

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.documentfile.provider.DocumentFile
import com.stormnes.emulator.R
import com.stormnes.emulator.StormNesApplication
import com.stormnes.emulator.model.RomEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import ru.stormgames.nes.NativeCore
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipInputStream

object RomRepository {
    private const val ACTIVE_ROMS_MAX_BYTES = 64L * 1024L * 1024L
    private val storageKeyCache = ConcurrentHashMap<String, String>()
    private val ROM_EXTENSIONS = setOf("nes", "fds", "unif", "unf", "dendy")
    private val ARCHIVE_EXTENSIONS = setOf("zip", "7z")
    private val AUTO_DISCOVERY_SUBDIRS = listOf(
        "CONSOLES/Nintendo Entertainment System",
        "CONSOLES/Nintendo Family Computer",
        "CONSOLES/Nintendo Famicom Disk System",
        "CONSOLES/Steepler Dendy",
        "CONSOLES/Nintendo Vs. System",
        "CONSOLES/Nintendo PlayChoice-10",
        "ARCADES/Nintendo Vs. System",
        "ARCADES/Nintendo PlayChoice-10",
        "CONSOLES/NESmaker",
        "NES",
        "Famicom",
        "FDS",
        "Dendy",
    )
    private val VALID_PLATFORMS = setOf(
        NativeCore.PLATFORM_NES,
        NativeCore.PLATFORM_FAMICOM,
        NativeCore.PLATFORM_FDS,
        NativeCore.PLATFORM_DENDY,
        NativeCore.PLATFORM_VS_SYSTEM,
        NativeCore.PLATFORM_PLAYCHOICE10,
        NativeCore.PLATFORM_NESMAKER,
    )

    fun getDefaultFallbackRomsDir(context: Context): File =
        StormUserStorage.resolveSubdir(context, "roms")

    fun hasLocalFallbackRoms(context: Context): Boolean {
        val dir = File(context.getExternalFilesDir(null) ?: context.filesDir, "roms")
        if (!dir.isDirectory) return false
        return dir.listFiles()?.any { f ->
            f.isFile && f.extension.lowercase() in (ROM_EXTENSIONS + ARCHIVE_EXTENSIONS)
        } == true
    }

    fun getAutoDiscoveredDirs(): List<File> {
        val gamesRoots = buildList {
            add(File("/storage/emulated/0/GAMES"))
            runCatching { Environment.getExternalStorageDirectory() }.getOrNull()?.let { ext ->
                add(File(ext, "GAMES"))
            }
        }.distinctBy { runCatching { it.canonicalPath }.getOrDefault(it.absolutePath) }

        val out = mutableListOf<File>()
        val seenPaths = HashSet<String>()
        for (root in gamesRoots) {
            if (!root.isDirectory || !root.canRead()) continue
            for (rel in AUTO_DISCOVERY_SUBDIRS) {
                val dir = File(root, rel)
                if (dir.isDirectory && dir.canRead()) {
                    val key = runCatching { dir.canonicalPath }.getOrDefault(dir.absolutePath)
                    if (seenPaths.add(key)) {
                        out.add(dir)
                    }
                }
            }
        }
        return out
    }

    fun hasAnyScanSource(context: Context): Boolean =
        NesPrefs.getRomFolders().isNotEmpty() ||
            hasLocalFallbackRoms(context) ||
            getAutoDiscoveredDirs().isNotEmpty()

    suspend fun scanFolders(context: Context, forceRescan: Boolean = false): List<RomEntry> = withContext(Dispatchers.IO) {
        val cachedRoms = NesPrefs.getCachedRoms()
        val existingByUri = cachedRoms.associateBy { it.uriString }
        val result = mutableListOf<RomEntry>()
        val folders = NesPrefs.getRomFolders()
        val scannedLocalDirKeys = HashSet<String>()
        val unreachableFolders = mutableListOf<String>()

        for (folderStr in folders) {
            val treeUri = runCatching { Uri.parse(folderStr) }.getOrNull()
            if (treeUri == null) {
                unreachableFolders.add(folderStr)
                continue
            }
            if (treeUri.scheme == "file" || treeUri.scheme == null) {
                val dir = treeUri.path?.let { File(it) }
                if (dir != null && dir.isDirectory && dir.canRead()) {
                    val canonical = runCatching { dir.canonicalPath }.getOrDefault(dir.absolutePath)
                    if (scannedLocalDirKeys.add(canonical)) {
                        scanLocalDir(context, dir, existingByUri, result, depth = 0, forceRescan = forceRescan)
                    }
                } else {
                    unreachableFolders.add(folderStr)
                }
                continue
            }
            val rootDoc = runCatching { DocumentFile.fromTreeUri(context, treeUri) }.getOrNull()
            if (rootDoc == null || !rootDoc.exists() || !rootDoc.isDirectory) {
                unreachableFolders.add(folderStr)
                continue
            }
            val ok = scanDocumentDir(
                context = context,
                dir = rootDoc,
                existingByUri = existingByUri,
                out = result,
                depth = 0,
                forceRescan = forceRescan,
            )
            if (!ok) {
                unreachableFolders.add(folderStr)
            }
        }

        val fallbackDir = File(context.getExternalFilesDir(null) ?: context.filesDir, "roms")
        if (fallbackDir.isDirectory && fallbackDir.canRead()) {
            val canonical = runCatching { fallbackDir.canonicalPath }.getOrDefault(fallbackDir.absolutePath)
            if (scannedLocalDirKeys.add(canonical)) {
                scanLocalDir(context, fallbackDir, existingByUri, result, depth = 0, forceRescan = forceRescan)
            }
        }

        for (autoDir in getAutoDiscoveredDirs()) {
            val canonical = runCatching { autoDir.canonicalPath }.getOrDefault(autoDir.absolutePath)
            if (scannedLocalDirKeys.add(canonical)) {
                scanLocalDir(context, autoDir, existingByUri, result, depth = 0, forceRescan = forceRescan)
            }
        }

        if (unreachableFolders.isNotEmpty()) {
            for (prev in cachedRoms) {
                if (RomDeletionHelper.belongsToUnreachableFolder(prev.uriString, unreachableFolders)) {
                    result.add(prev)
                }
            }
        }

        val seenUris = HashSet<String>(result.size)
        val seenPhysicalKeys = HashSet<String>(result.size)
        val deduped = ArrayList<RomEntry>(result.size)
        for (entry in result) {
            if (!seenUris.add(entry.uriString)) continue
            val physicalKey = resolvePhysicalPathKey(entry.uriString)
            if (physicalKey != null && !seenPhysicalKeys.add(physicalKey)) continue
            deduped.add(entry)
        }
        NesPrefs.saveCachedRoms(deduped)
        deduped
    }

    private fun resolvePhysicalPathKey(uriString: String): String? {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return null
        if (uri.scheme == "file") {
            val p = uri.path ?: return null
            return runCatching { File(p).canonicalPath }.getOrDefault(p)
        }
        if (uri.scheme == "content" && uri.authority == "com.android.externalstorage.documents") {
            val docId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull() ?: return null
            if (docId.startsWith("primary:")) {
                val rel = docId.removePrefix("primary:").trimStart('/')
                val f = File("/storage/emulated/0", rel)
                return runCatching { f.canonicalPath }.getOrDefault(f.absolutePath)
            }
        }
        return null
    }

    private fun scanLocalDir(
        context: Context,
        dir: File,
        existingByUri: Map<String, RomEntry>,
        out: MutableList<RomEntry>,
        depth: Int,
        forceRescan: Boolean,
    ) {
        if (depth > 8) return
        val children = dir.listFiles() ?: return
        for (child in children) {
            if (child.isDirectory) {
                scanLocalDir(context, child, existingByUri, out, depth + 1, forceRescan)
                continue
            }
            val name = child.name
            val ext = name.substringAfterLast('.', "").lowercase()
            if (ext !in ROM_EXTENSIONS && ext !in ARCHIVE_EXTENSIONS) continue
            val uri = Uri.fromFile(child)
            val uriStr = uri.toString()
            val isArchive = ext in ARCHIVE_EXTENSIONS
            val childSize = child.length()
            val prev = existingByUri[uriStr]
            if (!forceRescan && prev != null && prev.platform in VALID_PLATFORMS && prev.md5.isNotBlank() && (isArchive || childSize <= 0L || prev.romSize == childSize)) {
                out.add(prev)
                continue
            }
            val inspected = inspectUri(context, uri, name)?.let { fresh ->
                if (prev != null) {
                    fresh.copy(
                        isFavorite = prev.isFavorite,
                        coreOverride = prev.coreOverride,
                        softPatchUri = prev.softPatchUri,
                        customName = prev.customName,
                        lastPlayedEpochMs = prev.lastPlayedEpochMs,
                        totalPlaySeconds = prev.totalPlaySeconds,
                    )
                } else {
                    fresh
                }
            }
            if (inspected != null) {
                out.add(inspected)
            }
        }
    }

    private fun scanDocumentDir(
        context: Context,
        dir: DocumentFile,
        existingByUri: Map<String, RomEntry>,
        out: MutableList<RomEntry>,
        depth: Int,
        forceRescan: Boolean,
    ): Boolean {
        if (depth > 8) return true
        val children = runCatching { dir.listFiles() }.getOrNull() ?: return false
        for (child in children) {
            val childName = child.name ?: continue
            if (child.isDirectory) {
                scanDocumentDir(context, child, existingByUri, out, depth + 1, forceRescan)
                continue
            }
            val ext = childName.substringAfterLast('.', "").lowercase()
            if (ext !in ROM_EXTENSIONS && ext !in ARCHIVE_EXTENSIONS) continue

            val uriStr = child.uri.toString()
            val isArchive = ext in ARCHIVE_EXTENSIONS
            val childSize = child.length()
            val prev = existingByUri[uriStr]
            if (!forceRescan && prev != null && prev.platform in VALID_PLATFORMS && prev.md5.isNotBlank() && (isArchive || childSize <= 0L || prev.romSize == childSize)) {
                out.add(prev)
                continue
            }

            val inspected = inspectUri(context, child.uri, childName)?.let { fresh ->
                if (prev != null) {
                    fresh.copy(
                        isFavorite = prev.isFavorite,
                        coreOverride = prev.coreOverride,
                        softPatchUri = prev.softPatchUri,
                        customName = prev.customName,
                        lastPlayedEpochMs = prev.lastPlayedEpochMs,
                        totalPlaySeconds = prev.totalPlaySeconds,
                    )
                } else {
                    fresh
                }
            }
            if (inspected != null) {
                out.add(inspected)
            }
        }
        return true
    }

    fun inspectUri(
        context: Context,
        uri: Uri,
        fileNameHint: String? = null,
    ): RomEntry? {
        val name = fileNameHint ?: resolveFileName(context, uri)
        val ext = name.substringAfterLast('.', "").lowercase()
        val romBytesPair = runCatching { extractRomBytes(context, uri, name, ext) }.getOrNull() ?: return null
        val (bytes, innerName) = romBytesPair
        val info = NativeCore.inspectRomBuffer(bytes, "${uri.path ?: ""}/$innerName") ?: return null
        if (info.platform == NativeCore.PLATFORM_NONE) return null

        return RomEntry(
            uriString = uri.toString(),
            fileName = name,
            internalTitle = info.title.ifBlank { name.substringBeforeLast('.') },
            platform = info.platform,
            gameCode = info.gameCode,
            region = resolveNormalizedRomRegion(info.region, name),
            crc32 = info.crc32,
            md5 = info.md5,
            romSize = info.romSize,
            hwFlags = info.hwFlags,
            mapper = info.mapper,
            prgKb = info.prgKb,
            chrKb = info.chrKb,
        )
    }

    fun resolveFileName(context: Context, uri: Uri): String {
        DocumentFile.fromSingleUri(context, uri)?.name?.let { return it }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "game.nes"
    }

    fun openDirectRomFd(context: Context, rom: RomEntry): ParcelFileDescriptor? {
        val ext = rom.fileName.substringAfterLast('.', "").lowercase()
        if (ext !in ROM_EXTENSIONS) return null
        val uri = runCatching { Uri.parse(rom.uriString) }.getOrNull() ?: return null
        return runCatching { context.contentResolver.openFileDescriptor(uri, "r") }.getOrNull()
    }

    suspend fun materializeRomToCache(context: Context, rom: RomEntry): File? = withContext(Dispatchers.IO) {
        val uri = runCatching { Uri.parse(rom.uriString) }.getOrNull() ?: return@withContext null
        val ext = rom.fileName.substringAfterLast('.', "").lowercase()
        val key = getRomStorageKey(rom)
        val cacheDir = File(context.cacheDir, "active_roms").apply { mkdirs() }
        val keyPrefix = "${key}_"

        val existing = cacheDir.listFiles()?.firstOrNull { f ->
            f.isFile && f.name.startsWith(keyPrefix) && f.length() > 0L &&
                (ext in ARCHIVE_EXTENSIONS || rom.romSize <= 0L || f.length() == rom.romSize)
        }
        if (existing != null) {
            runCatching { existing.setLastModified(System.currentTimeMillis()) }
            return@withContext existing
        }

        val tmpFile = File.createTempFile("rom_stage_", ".tmp", cacheDir)
        var innerName: String? = null
        val ok = runCatching {
            when (ext) {
                "zip" -> {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        ZipInputStream(stream).use { zis ->
                            while (true) {
                                val entry = zis.nextEntry ?: break
                                if (entry.isDirectory) continue
                                val eExt = entry.name.substringAfterLast('.', "").lowercase()
                                if (eExt in ROM_EXTENSIONS) {
                                    innerName = entry.name.substringAfterLast('/')
                                    FileOutputStream(tmpFile).use { out -> zis.copyTo(out) }
                                    break
                                }
                            }
                        }
                    }
                    innerName != null && tmpFile.length() > 0L
                }
                "7z" -> {
                    val tmpArchive = File.createTempFile("storm_nes_", ".7z", context.cacheDir)
                    try {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            FileOutputStream(tmpArchive).use { output -> input.copyTo(output) }
                        } ?: return@runCatching false
                        SevenZFile.builder().setFile(tmpArchive).get().use { sz ->
                            val buf = ByteArray(32 * 1024)
                            while (true) {
                                val entry = sz.nextEntry ?: break
                                if (entry.isDirectory) continue
                                val eExt = entry.name.substringAfterLast('.', "").lowercase()
                                if (eExt in ROM_EXTENSIONS) {
                                    innerName = entry.name.substringAfterLast('/')
                                    FileOutputStream(tmpFile).use { out ->
                                        var remaining = entry.size
                                        while (remaining > 0L) {
                                            val toRead = minOf(buf.size.toLong(), remaining).toInt()
                                            val rd = sz.read(buf, 0, toRead)
                                            if (rd <= 0) break
                                            out.write(buf, 0, rd)
                                            remaining -= rd
                                        }
                                    }
                                    break
                                }
                            }
                        }
                    } finally {
                        tmpArchive.delete()
                    }
                    innerName != null && tmpFile.length() > 0L
                }
                else -> {
                    innerName = rom.fileName
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(tmpFile).use { output -> input.copyTo(output) }
                    } ?: return@runCatching false
                    tmpFile.length() > 0L
                }
            }
        }.getOrDefault(false)

        if (!ok) {
            runCatching { tmpFile.delete() }
            return@withContext null
        }

        val safeName = (innerName ?: rom.fileName).replace(Regex("[^A-Za-z0-9._-]"), "_")
        val outFile = File(cacheDir, "${keyPrefix}$safeName")
        if (outFile.exists()) runCatching { outFile.delete() }
        if (!tmpFile.renameTo(outFile)) {
            tmpFile.copyTo(outFile, overwrite = true)
            tmpFile.delete()
        }
        runCatching { outFile.setLastModified(System.currentTimeMillis()) }
        trimActiveRomsCache(cacheDir, ACTIVE_ROMS_MAX_BYTES, outFile)
        outFile
    }

    private fun trimActiveRomsCache(cacheDir: File, maxBytes: Long, keepFile: File) {
        val files = cacheDir.listFiles()?.filter { it.isFile } ?: return
        var total = files.sumOf { it.length() }
        if (total <= maxBytes) return
        val victims = files
            .filter { it.absolutePath != keepFile.absolutePath }
            .sortedBy { it.lastModified() }
        for (f in victims) {
            if (total <= maxBytes) break
            val len = f.length()
            if (f.delete()) {
                total -= len
            }
        }
    }

    suspend fun materializeUriToCache(context: Context, uri: Uri, prefix: String): File? = withContext(Dispatchers.IO) {
        val name = resolveFileName(context, uri).replace(Regex("[^A-Za-z0-9._-]"), "_")
        val dir = File(context.cacheDir, prefix).apply { mkdirs() }
        val outFile = File(dir, name)
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(outFile).use { output -> input.copyTo(output) }
            } ?: return@withContext null
            outFile
        }.getOrNull()
    }

    private fun readStreamChunked(input: java.io.InputStream): ByteArray {
        val baos = java.io.ByteArrayOutputStream()
        val buf = ByteArray(64 * 1024)
        while (true) {
            val n = input.read(buf)
            if (n <= 0) break
            baos.write(buf, 0, n)
        }
        return baos.toByteArray()
    }

    private fun extractRomBytes(context: Context, uri: Uri, name: String, ext: String): Pair<ByteArray, String>? {
        if (ext == "zip") {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ZipInputStream(stream).use { zis ->
                    while (true) {
                        val entry = zis.nextEntry ?: break
                        if (entry.isDirectory) continue
                        val eExt = entry.name.substringAfterLast('.', "").lowercase()
                        if (eExt in ROM_EXTENSIONS) {
                            return readStreamChunked(zis) to entry.name.substringAfterLast('/')
                        }
                    }
                }
            }
            return null
        }

        if (ext == "7z") {
            val tmpArchive = File.createTempFile("storm_nes_", ".7z", context.cacheDir)
            try {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(tmpArchive).use { output -> input.copyTo(output) }
                } ?: return null
                SevenZFile.builder().setFile(tmpArchive).get().use { sz ->
                    while (true) {
                        val entry = sz.nextEntry ?: break
                        if (entry.isDirectory) continue
                        val eExt = entry.name.substringAfterLast('.', "").lowercase()
                        if (eExt in ROM_EXTENSIONS) {
                            val bytes = ByteArray(entry.size.toInt())
                            var offset = 0
                            while (offset < bytes.size) {
                                val rd = sz.read(bytes, offset, bytes.size - offset)
                                if (rd <= 0) break
                                offset += rd
                            }
                            return bytes to entry.name.substringAfterLast('/')
                        }
                    }
                }
            } finally {
                tmpArchive.delete()
            }
            return null
        }

        val bytes = context.contentResolver.openInputStream(uri)?.use { readStreamChunked(it) } ?: return null
        return bytes to name
    }

    fun getRomStorageKey(rom: RomEntry): String {
        rom.cachedStorageKey?.takeIf { it.isNotBlank() }?.let { return it }
        val seed = when {
            (rom.isCloudSgw || rom.uriString.startsWith("sgw://")) && rom.sgwGameId > 0 ->
                "sgw_${rom.platform}_${rom.sgwGameId}"
            rom.md5.isNotBlank() -> rom.md5
            else -> rom.uriString
        }
        val cached = storageKeyCache[seed]
        if (cached != null) {
            rom.cachedStorageKey = cached
            return cached
        }
        val md = MessageDigest.getInstance("SHA-1").digest(seed.toByteArray())
        val computed = md.take(12).joinToString("") { "%02x".format(it) }
        storageKeyCache[seed] = computed
        rom.cachedStorageKey = computed
        return computed
    }

    fun getSaveDir(context: Context): File =
        StormUserStorage.resolveSubdir(context, "saves")

    fun getStateDir(context: Context): File =
        StormUserStorage.resolveSubdir(context, "states")

    fun getSramFile(context: Context, rom: RomEntry): File =
        File(getSaveDir(context), "${getRomStorageKey(rom)}.sav")

    fun getStateFile(context: Context, rom: RomEntry, slot: Int): File =
        File(getStateDir(context), "${getRomStorageKey(rom)}_slot$slot.ss")

    fun getStateThumbFile(context: Context, rom: RomEntry, slot: Int): File =
        File(getStateDir(context), "${getRomStorageKey(rom)}_slot$slot.png")

    fun updateRomInCache(uriString: String, transform: (RomEntry) -> RomEntry): List<RomEntry> {
        val current = NesPrefs.getCachedRoms()
        val updated = current.map { entry ->
            if (entry.uriString == uriString) transform(entry) else entry
        }
        NesPrefs.saveCachedRoms(updated)
        return updated
    }

    @StringRes
    fun regionRes(rawRegion: String): Int? = when (rawRegion.trim().lowercase()) {
        "usa", "us", "u" -> R.string.region_usa
        "europe", "eur", "eu", "e" -> R.string.region_europe
        "japan", "jpn", "jp", "j" -> R.string.region_japan
        "russia", "rus", "ru" -> R.string.region_russia
        "world", "ww", "wld", "w" -> R.string.region_world
        else -> null
    }

    private fun canonicalRegionCode(rawRegion: String): String = when (rawRegion.trim().uppercase()) {
        "USA", "US", "U" -> "USA"
        "EUROPE", "EUR", "EU", "E" -> "EUR"
        "JAPAN", "JPN", "JP", "J" -> "JPN"
        "RUSSIA", "RUS", "RU", "R" -> "RUS"
        "KOREA", "KOR", "KR" -> "KOR"
        "CHINA", "CHN", "CN" -> "CHN"
        "GERMANY", "GER", "DE" -> "GER"
        "FRANCE", "FRA", "FR" -> "FRA"
        "ITALY", "ITA", "IT" -> "ITA"
        "SPAIN", "SPA", "ES" -> "SPA"
        "AUSTRALIA", "AUS", "AU" -> "AUS"
        "TAIWAN", "TWN", "TW" -> "TWN"
        "WORLD", "WW", "WLD", "W", "" -> "WW"
        else -> rawRegion.trim().uppercase()
    }

    fun localizeRegion(rawRegion: String): String {
        val resId = regionRes(rawRegion)
        return if (resId != null) StormNesApplication.appString(resId) else canonicalRegionCode(rawRegion)
    }

    @Composable
    fun localizedRegion(rawRegion: String): String {
        val resId = regionRes(rawRegion)
        return if (resId != null) stringResource(resId) else canonicalRegionCode(rawRegion)
    }

    internal fun resolveNormalizedRomRegion(headerRegion: String, fileName: String): String {
        val u = fileName.uppercase()
        if ("[RUS]" in u || "[M. RUS]" in u || "(RU)" in u || "[RU]" in u || "(RUSSIA)" in u) {
            return "RUS"
        }
        val clean = headerRegion.trim()
        if (clean.isBlank() || clean.equals("WW", ignoreCase = true) ||
            clean.equals("WLD", ignoreCase = true) || clean.equals("World", ignoreCase = true)
        ) {
            return detectRegionFallback(fileName)
        }
        return clean
    }

    private fun detectRegionFallback(fileName: String): String {
        val u = fileName.uppercase()
        return when {
            "[RUS]" in u || "[M. RUS]" in u || "(RU)" in u || "[RU]" in u || "(RUS" in u || "(RUSSIA" in u -> "RUS"
            "(USA" in u || "(U)" in u || "[U]" in u || "[US]" in u -> "USA"
            "(EUR" in u || "(E)" in u || "[E]" in u || "[EU]" in u || "(EUROPE" in u -> "EUR"
            "(JPN" in u || "(JAPAN" in u || "(J)" in u || "[J]" in u || "[JP]" in u -> "JPN"
            "(AUS" in u || "(AUSTRALIA" in u || "(A)" in u -> "AUS"
            "(GER" in u || "(GERMANY" in u -> "GER"
            "(FRA" in u || "(FRANCE" in u -> "FRA"
            "(ITA" in u || "(ITALY" in u -> "ITA"
            "(SPA" in u || "(SPAIN" in u -> "SPA"
            else -> "WW"
        }
    }
}
