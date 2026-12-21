package com.stormnes.emulator.data

import android.content.Context
import android.net.Uri
import android.util.Log
import com.stormnes.emulator.BuildConfig
import com.stormnes.emulator.model.ConsoleSystem
import com.stormnes.emulator.model.RomEntry
import com.stormnes.emulator.sgw.SgwApiClient
import com.stormnes.emulator.sgw.SgwCatalogRepository
import com.stormnes.emulator.sgw.SgwGameEntry
import com.stormnes.emulator.sgw.SgwPlatform
import com.stormnes.emulator.sgw.SgwSmartDns
import com.stormnes.emulator.sgw.SgwVersionMatcher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.URI
import java.net.URLEncoder
import java.security.MessageDigest
import java.text.Normalizer
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Dual-source boxart repository (STORM DS parity):
 * 1. Libretro Thumbnails via bundled offline index (NES / FDS)
 *    with raw.githubusercontent.com primary + cdn.jsdelivr.net mirror fallback.
 * 2. RetroAchievements official boxart / title art via independent toggle.
 * 3. Custom user-selected cover image.
 *
 * All automatic cover sources default to OFF in NesCoreConfig (matching STORM DS).
 */
object BoxArtRepository {
    private const val TAG = "BoxArtRepository"
    private val USER_AGENT: String
        get() = "STORM-NES/${BuildConfig.VERSION_NAME.trim().removePrefix("v").removePrefix("V")} (Android)"
    private const val FUZZY_MATCH_THRESHOLD = 0.58

    private const val REPO_NES = "Nintendo_-_Nintendo_Entertainment_System"
    private const val REPO_FDS = "Nintendo_-_Family_Computer_Disk_System"



    private val sgwDownloadSemaphore = Semaphore(6)

    private val failedLibretro = ConcurrentHashMap<String, Long>()
    private val failedRa = ConcurrentHashMap<String, Long>()
    private val failedSgw = ConcurrentHashMap<String, Long>()

    private fun libretroCacheDir(context: Context): File =
        File(context.filesDir, "boxart").apply { mkdirs() }

    private fun sgwCoverCacheDir(context: Context): File =
        File(context.cacheDir, "sgw_covers").apply { mkdirs() }

    private fun raCacheDir(context: Context): File =
        File(context.filesDir, "ra_boxart").apply { mkdirs() }

    private fun customDir(context: Context): File =
        File(StormUserStorage.resolveSubdir(context, "covers"), "custom").apply { mkdirs() }


    private fun coverKey(rom: RomEntry): String {
        val base = when {
            (rom.isCloudSgw || rom.uriString.startsWith("sgw://")) && rom.sgwGameId > 0 -> "sgw_${rom.sgwGameId}"
            rom.md5.isNotBlank() -> rom.md5
            rom.crc32 != 0L -> rom.crc32.toString(16)
            else -> rom.fileName.hashCode().toString()
        }
        return "${rom.consoleSystem.name.lowercase()}_${base.replace(Regex("[^a-zA-Z0-9_-]"), "_")}"
    }

    private fun repoNameFor(system: ConsoleSystem): String = when (system) {
        ConsoleSystem.FDS -> REPO_FDS
        else -> REPO_NES
    }


    private fun buildImageUrls(system: ConsoleSystem, fileName: String, folder: String = "Named_Boxarts"): List<String> {
        val repo = repoNameFor(system)
        val libretroDir = encodePathSegment(repo.replace('_', ' '))
        val encoded = encodePathSegment(fileName)
        return listOf(
            "https://raw.githubusercontent.com/libretro-thumbnails/$repo/master/$folder/$encoded",
            "https://thumbnails.libretro.com/$libretroDir/$folder/$encoded",
            "https://cdn.jsdelivr.net/gh/libretro-thumbnails/$repo@master/$folder/$encoded",
            "https://fastly.jsdelivr.net/gh/libretro-thumbnails/$repo@master/$folder/$encoded",
        )
    }

    private fun encodePathSegment(segment: String): String {
        return URLEncoder.encode(segment, "UTF-8")
            .replace("+", "%20")
            .replace("%28", "(")
            .replace("%29", ")")
            .replace("%2C", ",")
            .replace("%27", "'")
    }

    /**
     * Maps SGW / No-Intro region tokens (including comma/slash-separated strings like "US, EU")
     * to canonical Libretro region tags: USA, EUROPE, JAPAN, AUSTRALIA, WORLD, RUSSIA.
     */
    internal fun mapRegionsToLibretro(regions: List<String>): List<String> {
        val out = LinkedHashSet<String>()
        for (raw in regions) {
            for (part in raw.split(Regex("[,/|]+"))) {
                when (part.trim().uppercase(Locale.ROOT)) {
                    "US", "USA", "U" -> out.add("USA")
                    "EU", "EUR", "EUROPE", "E",
                    "FRANCE", "GERMANY", "SPAIN", "ITALY", "NETHERLANDS", "SWEDEN", "UK" -> out.add("EUROPE")
                    "JP", "JPN", "JAPAN", "J" -> out.add("JAPAN")
                    "AU", "AUS", "AUSTRALIA" -> out.add("AUSTRALIA")
                    "WW", "WORLD", "W" -> out.add("WORLD")
                    "RU", "RUS", "RUSSIA" -> out.add("RUSSIA")
                }
            }
        }
        return out.toList()
    }

    suspend fun resolveCoverUrlForSgw(
        context: Context,
        title: String,
        platform: ConsoleSystem,
        regions: List<String>,
        explicitCoverUrl: String? = null,
    ): String? = withContext(Dispatchers.IO) {
        val validExplicit = explicitCoverUrl?.trim()?.takeIf { it.isNotBlank() }
        if (validExplicit != null) {
            return@withContext validExplicit
        }

        val normalizedRegions = mapRegionsToLibretro(regions)
        val candidates = BoxArtIndexAndFetcher.buildSgwTitleVariants(title, normalizedRegions)
        if (candidates.isEmpty()) return@withContext null

        for (sys in systemsWithFallback(platform)) {
            val entries = BoxArtIndexAndFetcher.ensureIndex(context, sys, forceRefresh = false)
            if (entries.isEmpty()) continue
            val match = BoxArtIndexAndFetcher.findBestMatch(candidates, sys, entries, normalizedRegions)
            if (match != null) {
                return@withContext buildImageUrls(sys, match.fileName, "Named_Boxarts").first()
            }
        }
        null
    }

    suspend fun resolveCoverFileForSgw(
        context: Context,
        title: String,
        platform: ConsoleSystem,
        regions: List<String>,
        explicitCoverUrl: String? = null,
    ): File? = withContext(Dispatchers.IO) {
        val normalizedRegions = mapRegionsToLibretro(regions)
        val normTitle = BoxArtIndexAndFetcher.normalize(title)
        val rawCacheKey = "${platform.name}_${normalizedRegions.joinToString("-")}_$normTitle"
        val hash = BoxArtIndexAndFetcher.sha1Hex24(rawCacheKey)
        val outFile = File(sgwCoverCacheDir(context), "$hash.img")
        if (outFile.isFile && outFile.length() > 128L) {
            return@withContext outFile
        }

        sgwDownloadSemaphore.withPermit {
            if (outFile.isFile && outFile.length() > 128L) {
                return@withPermit outFile
            }

            val validExplicit = explicitCoverUrl?.trim()?.takeIf { it.isNotBlank() }
            if (validExplicit != null) {
                if (BoxArtIndexAndFetcher.downloadImageToFile(validExplicit, outFile, httpClientOverride = SgwApiClient.imageHttpClient) != null) {
                    return@withPermit outFile
                }
            }

            val candidates = BoxArtIndexAndFetcher.buildSgwTitleVariants(title, normalizedRegions)
            if (candidates.isEmpty()) return@withPermit null

            val folders = listOf("Named_Boxarts", "Named_Titles", "Named_Snaps")
            for (sys in systemsWithFallback(platform)) {
                val entries = BoxArtIndexAndFetcher.ensureIndex(context, sys, forceRefresh = false)
                if (entries.isEmpty()) continue
                val match = BoxArtIndexAndFetcher.findBestMatch(candidates, sys, entries, normalizedRegions)
                if (match != null) {
                    for (folder in folders) {
                        for (url in buildImageUrls(sys, match.fileName, folder)) {
                            if (BoxArtIndexAndFetcher.downloadImageToFile(url, outFile) != null) {
                                return@withPermit outFile
                            }
                        }
                    }
                }
            }
            val cleanBase = BoxArtIndexAndFetcher.sanitizeLibretroFileName(candidates.first())
            val probeNames = buildList {
                for (r in normalizedRegions) {
                    when (r) {
                        "USA" -> { add("$cleanBase (USA).png"); add("$cleanBase (USA, Europe).png") }
                        "EUROPE" -> add("$cleanBase (Europe).png")
                        "JAPAN" -> add("$cleanBase (Japan).png")
                        "AUSTRALIA" -> add("$cleanBase (Australia).png")
                        "WORLD" -> add("$cleanBase (World).png")
                    }
                }
                add("$cleanBase (USA, Europe).png")
                add("$cleanBase (USA).png")
                add("$cleanBase (Europe).png")
                add("$cleanBase (World).png")
                add("$cleanBase (Japan).png")
            }.distinct()
            for (sys in systemsWithFallback(platform)) {
                for (name in probeNames) {
                    for (url in buildImageUrls(sys, name, "Named_Boxarts")) {
                        if (BoxArtIndexAndFetcher.downloadImageToFile(url, outFile) != null) {
                            return@withPermit outFile
                        }
                    }
                }
            }
            for (sys in systemsWithFallback(platform)) {
                val onlineEntries = BoxArtIndexAndFetcher.ensureOnlineGithubIndex(context, sys)
                if (onlineEntries.isEmpty()) continue
                val match = BoxArtIndexAndFetcher.findBestMatch(candidates, sys, onlineEntries, normalizedRegions)
                if (match != null) {
                    for (folder in folders) {
                        for (url in buildImageUrls(sys, match.fileName, folder)) {
                            if (BoxArtIndexAndFetcher.downloadImageToFile(url, outFile) != null) {
                                return@withPermit outFile
                            }
                        }
                    }
                }
            }
            null
        }
    }

    private fun systemsWithFallback(platform: ConsoleSystem): List<ConsoleSystem> = when (platform) {
        ConsoleSystem.FDS -> listOf(ConsoleSystem.FDS, ConsoleSystem.FAMICOM, ConsoleSystem.NES)
        else -> listOf(ConsoleSystem.NES, ConsoleSystem.FDS)
    }

    /**
     * Returns the best available cached cover respecting user toggles:
     * Custom cover (if set) -> Libretro cover (if enabled) -> RA cover (if enabled).
     */
    fun getCachedBoxArtPath(
        context: Context,
        rom: RomEntry,
        allowLibretro: Boolean = true,
        allowRa: Boolean = false,
    ): String? {
        val key = coverKey(rom)
        val custom = File(customDir(context), "$key.png")
        if (custom.isFile && custom.length() > 128L) return custom.absolutePath

        if (allowLibretro) {
            val cached = File(libretroCacheDir(context), "$key.png")
            if (cached.isFile && cached.length() > 128L) return cached.absolutePath
        }
        if (allowRa) {
            val raCached = File(raCacheDir(context), "$key.png")
            if (raCached.isFile && raCached.length() > 128L) return raCached.absolutePath
            val fallbackCached = File(libretroCacheDir(context), "$key.png")
            if (fallbackCached.isFile && fallbackCached.length() > 128L) return fallbackCached.absolutePath
        }
        return null
    }

    fun getCustomCoverFile(context: Context, rom: RomEntry): File =
        File(customDir(context), "${coverKey(rom)}.png")

    fun hasCustomCover(context: Context, rom: RomEntry): Boolean {
        val custom = getCustomCoverFile(context, rom)
        return custom.isFile && custom.length() > 128L
    }

    fun getCustomCoverPath(context: Context, rom: RomEntry): String? {
        val custom = getCustomCoverFile(context, rom)
        return if (custom.isFile && custom.length() > 128L) custom.absolutePath else null
    }

    fun clearCustomCover(context: Context, rom: RomEntry): Boolean {
        val custom = getCustomCoverFile(context, rom)
        return custom.exists() && custom.delete()
    }

    suspend fun saveCustomCover(context: Context, rom: RomEntry, uri: Uri): String? = withContext(Dispatchers.IO) {
        val key = coverKey(rom)
        val outFile = File(customDir(context), "$key.png")
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(outFile).use { output -> input.copyTo(output) }
            }
            if (outFile.length() > 128L) outFile.absolutePath else null
        }.getOrNull()
    }

    fun clearAllCachedCovers(context: Context): Int {
        failedLibretro.clear()
        failedRa.clear()
        failedSgw.clear()
        BoxArtIndexAndFetcher.onlineTreeAttemptedAtMs.clear()
        var removed = 0
        libretroCacheDir(context).listFiles()?.forEach { f ->
            if (f.name.endsWith(".png") && f.delete()) removed++
        }
        raCacheDir(context).listFiles()?.forEach { f ->
            if (f.name.endsWith(".png") && f.delete()) removed++
        }
        sgwCoverCacheDir(context).listFiles()?.forEach { f ->
            if (f.delete()) removed++
        }
        return removed
    }

    /**
     * Fetches cover art according to enabled sources (Libretro BoxArt and/or RetroAchievements BoxArt).
     */
    suspend fun fetchOrGetBoxArt(
        context: Context,
        rom: RomEntry,
        useLibretro: Boolean = true,
        useRa: Boolean = false,
        forceRefresh: Boolean = false,
    ): String? = withContext(Dispatchers.IO) {
        val key = coverKey(rom)
        getCustomCoverPath(context, rom)?.let { return@withContext it }

        if (!useLibretro && !useRa) return@withContext null

        if (!forceRefresh) {
            getCachedBoxArtPath(context, rom, allowLibretro = useLibretro, allowRa = useRa)?.let {
                return@withContext it
            }
        } else {
            failedLibretro.remove(key)
            failedRa.remove(key)
            failedSgw.remove(key)
        }

        if (rom.isCloudSgw) {
            val explicit = rom.sgwCoverUrl?.trim()?.takeIf { it.isNotBlank() }
            if (explicit != null) {
                val outFile = File(libretroCacheDir(context), "$key.png")
                BoxArtIndexAndFetcher.downloadImageToFile(explicit, outFile)?.let { return@withContext it }
            }
        }
        if (useLibretro) {
            fetchLibretroBoxArt(context, rom, key, forceRefresh)?.let { return@withContext it }
        }
        if (useRa) {
            fetchRaBoxArt(context, rom, key, forceRefresh)?.let { return@withContext it }
            fetchLibretroBoxArt(context, rom, key, forceRefresh)?.let { return@withContext it }
        }
        fetchSgwCoverFallback(context, rom, key, forceRefresh)?.let { return@withContext it }
        null
    }

    private fun extractPreferredRegionsForRom(rom: RomEntry): List<String> {
        val extracted = SgwVersionMatcher.extractRegionsFromRom(rom.gameCode, rom.fileName, rom.displayTitle)
        val mappedExtracted = mapRegionsToLibretro(extracted)
        if (mappedExtracted.isNotEmpty()) {
            return mappedExtracted
        }
        val fromRomField = mapRegionsToLibretro(listOf(rom.region))
        return fromRomField.filter { it != "WORLD" }
    }

    private suspend fun fetchLibretroBoxArt(
        context: Context,
        rom: RomEntry,
        key: String,
        forceRefresh: Boolean,
    ): String? {
        if (!forceRefresh) {
            val lastFail = failedLibretro[key]
            if (lastFail != null && (System.currentTimeMillis() - lastFail) < 2L * 60 * 1000) {
                return null
            }
        }

        val systemsToTry = systemsWithFallback(rom.consoleSystem)
        val preferredRegions = extractPreferredRegionsForRom(rom)
        val candidates = BoxArtIndexAndFetcher.buildCandidates(rom, preferredRegions)
        val outFile = File(libretroCacheDir(context), "$key.png")

        for (sys in systemsToTry) {
            val entries = BoxArtIndexAndFetcher.ensureIndex(context, sys, forceRefresh)
            if (entries.isNotEmpty()) {
                val match = BoxArtIndexAndFetcher.findBestMatch(candidates, sys, entries, preferredRegions)
                if (match != null) {
                    for (folder in listOf("Named_Boxarts", "Named_Titles", "Named_Snaps")) {
                        for (url in buildImageUrls(sys, match.fileName, folder)) {
                            val saved = BoxArtIndexAndFetcher.downloadImageToFile(url, outFile)
                            if (saved != null) return saved
                        }
                    }
                }
            }
        }

        for (sys in systemsToTry) {
            for (folder in listOf("Named_Boxarts", "Named_Titles", "Named_Snaps")) {
                for (name in BoxArtIndexAndFetcher.directProbeNames(rom, preferredRegions)) {
                    val sanitized = BoxArtIndexAndFetcher.sanitizeLibretroFileName(name)
                    for (url in buildImageUrls(sys, "$sanitized.png", folder)) {
                        val saved = BoxArtIndexAndFetcher.downloadImageToFile(url, outFile)
                        if (saved != null) return saved
                    }
                }
            }
        }

        if (!forceRefresh) {
            for (sys in systemsToTry) {
                val onlineEntries = BoxArtIndexAndFetcher.ensureOnlineGithubIndex(context, sys)
                if (onlineEntries.isNotEmpty()) {
                    val match = BoxArtIndexAndFetcher.findBestMatch(candidates, sys, onlineEntries, preferredRegions)
                    if (match != null) {
                        for (folder in listOf("Named_Boxarts", "Named_Titles", "Named_Snaps")) {
                            for (url in buildImageUrls(sys, match.fileName, folder)) {
                                val saved = BoxArtIndexAndFetcher.downloadImageToFile(url, outFile)
                                if (saved != null) return saved
                            }
                        }
                    }
                }
            }
        }

        failedLibretro[key] = System.currentTimeMillis()
        return null
    }

    private suspend fun fetchSgwCoverFallback(
        context: Context,
        rom: RomEntry,
        key: String,
        forceRefresh: Boolean,
    ): String? {
        if (!forceRefresh) {
            val lastFail = failedSgw[key]
            if (lastFail != null && (System.currentTimeMillis() - lastFail) < 2L * 60 * 1000) {
                return null
            }
        }

        var snap = SgwCatalogRepository.snapshot.value
        if (snap.allMainGames.isEmpty() && snap.translations.isEmpty()) {
            runCatching {
                SgwCatalogRepository.refreshCatalog(listOf(rom), forceRefresh = false)
            }.getOrNull()?.let { snap = it }
        }

        val candidatesWithCover = (snap.allMainGames + snap.translations)
            .filter { !it.coverUrl.isNullOrBlank() }
        if (candidatesWithCover.isEmpty()) {
            return null
        }

        val outFile = File(libretroCacheDir(context), "$key.png")
        val matchedEntries = findBestSgwMatchesForRom(rom, candidatesWithCover)
        for (entry in matchedEntries.take(2)) {
            val url = entry.coverUrl?.trim()?.takeIf { it.isNotBlank() } ?: continue
            val saved = BoxArtIndexAndFetcher.downloadImageToFile(url, outFile, httpClientOverride = SgwApiClient.imageHttpClient)
            if (saved != null) {
                return saved
            }
        }

        failedSgw[key] = System.currentTimeMillis()
        return null
    }

    private fun findBestSgwMatchesForRom(
        rom: RomEntry,
        entries: List<SgwGameEntry>,
    ): List<SgwGameEntry> {
        val ranked = ArrayList<Pair<Double, SgwGameEntry>>()
        val installedMeta = NesPrefs.getSgwInstalledMeta()[rom.uriString]
        val romMd5 = rom.md5.trim().lowercase(Locale.ROOT)
        val romCrc = if (rom.crc32 != 0L) "%08x".format(rom.crc32 and 0xFFFFFFFFL) else ""
        val romPlatform = SgwPlatform.fromNativePlatform(rom.platform)
        val romRegions = SgwVersionMatcher.extractRegionsFromRom(rom.gameCode, rom.fileName, rom.displayTitle)
            .map { it.uppercase(Locale.ROOT) }
            .toSet()

        val romNorms = listOf(
            rom.displayTitle,
            rom.fileName.substringBeforeLast('.'),
            rom.internalTitle,
        ).map { SgwVersionMatcher.normalizeTitle(it) }
            .filter { it.length >= 2 }
            .distinct()

        val romTokens = romNorms.firstOrNull()?.split(' ')?.filter { it.isNotEmpty() }?.toSet().orEmpty()

        for (entry in entries) {
            if (installedMeta != null && installedMeta.gameId > 0 && entry.id == installedMeta.gameId) {
                ranked.add(1000.0 to entry)
                continue
            }
            if (romMd5.length == 32 && !entry.md5.isNullOrBlank() &&
                entry.md5.trim().equals(romMd5, ignoreCase = true)
            ) {
                ranked.add(950.0 to entry)
                continue
            }
            if (romCrc.isNotEmpty() && !entry.crc.isNullOrBlank()) {
                val remoteCrc = entry.crc.trim().trimStart('0', 'x', 'X').padStart(8, '0').lowercase(Locale.ROOT)
                if (remoteCrc == romCrc) {
                    ranked.add(900.0 to entry)
                    continue
                }
            }

            val entryNorm = entry.normalizedTitle.ifBlank { SgwVersionMatcher.normalizeTitle(entry.title) }
            if (entryNorm.length < 2) continue

            var titleScore = 0.0
            if (entryNorm in romNorms) {
                titleScore = 100.0
            } else if (romTokens.isNotEmpty()) {
                val eTokens = entryNorm.split(' ').filter { it.isNotEmpty() }.toSet()
                if (eTokens.isNotEmpty()) {
                    val inter = romTokens.intersect(eTokens).size.toDouble()
                    if (inter > 0.0) {
                        val union = romTokens.union(eTokens).size.toDouble()
                        val jaccard = inter / union
                        val contain = inter / minOf(romTokens.size, eTokens.size).toDouble()
                        val sim = jaccard * 0.72 + contain * 0.28
                        if (sim >= 0.65) {
                            titleScore = sim * 80.0
                        }
                    }
                }
            }
            if (titleScore <= 0.0) continue

            val platBonus = when {
                entry.platform == romPlatform -> 25.0
                entry.platform.linkedGroup == romPlatform.linkedGroup -> 15.0
                else -> 0.0
            }
            val entryRegions = SgwVersionMatcher.normalizeRegions(entry.regions).toSet()
            val regBonus = if (romRegions.isNotEmpty() && entryRegions.any { it in romRegions }) 15.0 else 0.0
            ranked.add((titleScore + platBonus + regBonus) to entry)
        }

        return ranked.sortedByDescending { it.first }.map { it.second }
    }

    private suspend fun fetchRaBoxArt(
        context: Context,
        rom: RomEntry,
        key: String,
        forceRefresh: Boolean,
    ): String? {
        if (!forceRefresh) {
            val lastFail = failedRa[key]
            if (lastFail != null && (System.currentTimeMillis() - lastFail) < 5L * 60 * 1000) {
                return null
            }
        }
        val hash = rom.md5.trim().lowercase(Locale.ROOT)
        if (hash.length != 32) return null

        val outFile = File(raCacheDir(context), "$key.png")
        val artUrl = RetroAchievementsClient.resolveGameBoxArtUrl(context, hash) ?: run {
            failedRa[key] = System.currentTimeMillis()
            return null
        }
        val saved = BoxArtIndexAndFetcher.downloadImageToFile(artUrl, outFile)
        if (saved == null) {
            failedRa[key] = System.currentTimeMillis()
        }
        return saved
    }

}
