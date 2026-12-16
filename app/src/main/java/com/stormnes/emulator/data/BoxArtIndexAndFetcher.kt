package com.stormnes.emulator.data

import com.stormnes.emulator.sgw.SgwApiClient

import android.content.Context
import android.util.Log
import com.stormnes.emulator.BuildConfig
import com.stormnes.emulator.model.ConsoleSystem
import com.stormnes.emulator.model.RomEntry
import com.stormnes.emulator.sgw.SgwSmartDns
import com.stormnes.emulator.sgw.SgwVersionMatcher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.URI
import java.security.MessageDigest
import java.text.Normalizer
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

internal data class BoxArtIndexEntry(
    val fileName: String,
    val normalized: String,
    val tokens: Set<String>,
    val regionScore: Int,
    val regionTags: Set<String>,
    val isSecondaryRelease: Boolean,
)

internal object BoxArtIndexAndFetcher {
    private const val TAG = "BoxArtRepository"
    internal val USER_AGENT: String
        get() = "STORM-NES/${BuildConfig.VERSION_NAME.trim().removePrefix("v").removePrefix("V")} (Android)"
    private const val FUZZY_MATCH_THRESHOLD = 0.58

    private const val REPO_NES = "Nintendo_-_Nintendo_Entertainment_System"
    private const val REPO_FDS = "Nintendo_-_Family_Computer_Disk_System"

    internal val client = OkHttpClient.Builder()
        .dns(SgwSmartDns)
        .protocols(listOf(Protocol.HTTP_1_1))
        .retryOnConnectionFailure(true)
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .callTimeout(18, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val indexMutexes = ConsoleSystem.entries.associateWith { Mutex() }
    private val onlineTreeMutexes = ConsoleSystem.entries.associateWith { Mutex() }
    internal val indexCache = ConcurrentHashMap<ConsoleSystem, List<BoxArtIndexEntry>>()
    internal val exactIndexMultiMap = ConcurrentHashMap<ConsoleSystem, Map<String, MutableList<BoxArtIndexEntry>>>()
    internal val onlineTreeAttemptedAtMs = ConcurrentHashMap<ConsoleSystem, Long>()

    internal fun libretroCacheDir(context: Context): File =
        File(context.filesDir, "boxart").apply { mkdirs() }

    private fun downloadedIndexFile(context: Context, system: ConsoleSystem): File =
        File(libretroCacheDir(context), "gh_index_${system.name.lowercase()}_v3.txt")

    internal fun repoNameFor(system: ConsoleSystem): String = when (system) {
        ConsoleSystem.FDS -> REPO_FDS
        else -> REPO_NES
    }

    private fun assetNameFor(system: ConsoleSystem): String = when (system) {
        ConsoleSystem.FDS -> "boxart_index_fds.txt"
        else -> "boxart_index_nes.txt"
    }

    suspend fun ensureIndex(
        context: Context,
        system: ConsoleSystem,
        forceRefresh: Boolean,
    ): List<BoxArtIndexEntry> {
        if (!forceRefresh) {
            indexCache[system]?.let { if (it.isNotEmpty()) return it }
        }
        val mutex = indexMutexes[system] ?: return emptyList()
        return mutex.withLock {
            if (!forceRefresh) {
                indexCache[system]?.let { if (it.isNotEmpty()) return@withLock it }
            }

            val liveFile = downloadedIndexFile(context, system)
            if (forceRefresh) {
                fetchGithubTreeIndex(system)?.let { txt ->
                    runCatching { liveFile.writeText(txt) }
                    return@withLock parseIndex(system, txt)
                }
            }

            val assetText = runCatching {
                context.assets.open(assetNameFor(system)).bufferedReader(Charsets.UTF_8).use { it.readText() }
            }.onFailure { Log.w(TAG, "Bundled index missing for $system: ${it.message}") }.getOrNull()

            val liveText = if (liveFile.isFile && liveFile.length() > 1024L) {
                runCatching { liveFile.readText() }.getOrNull()?.takeIf { it.isNotBlank() }
            } else null

            if (!assetText.isNullOrBlank() && (liveText == null || assetText.length >= liveText.length)) {
                return@withLock parseIndex(system, assetText)
            }
            if (!liveText.isNullOrBlank()) {
                return@withLock parseIndex(system, liveText)
            }

            fetchGithubTreeIndex(system)?.let { txt ->
                runCatching { liveFile.writeText(txt) }
                return@withLock parseIndex(system, txt)
            }

            emptyList()
        }
    }

    suspend fun ensureOnlineGithubIndex(
        context: Context,
        system: ConsoleSystem,
    ): List<BoxArtIndexEntry> {
        val mutex = onlineTreeMutexes[system] ?: return emptyList()
        return mutex.withLock {
            val liveFile = downloadedIndexFile(context, system)
            val now = System.currentTimeMillis()
            if (liveFile.isFile && liveFile.length() > 1024L && (now - liveFile.lastModified()) < 24L * 3600_000L) {
                val liveText = runCatching { liveFile.readText() }.getOrNull()?.takeIf { it.isNotBlank() }
                if (!liveText.isNullOrBlank()) {
                    return@withLock parseIndex(system, liveText)
                }
            }

            val lastAttempt = onlineTreeAttemptedAtMs[system] ?: 0L
            if (now - lastAttempt < 15L * 60_000L) {
                return@withLock emptyList()
            }
            onlineTreeAttemptedAtMs[system] = now

            fetchGithubTreeIndex(system)?.let { txt ->
                runCatching { liveFile.writeText(txt) }
                return@withLock parseIndex(system, txt)
            }

            emptyList()
        }
    }

    fun fetchGithubTreeIndex(system: ConsoleSystem): String? {
        val repo = repoNameFor(system)
        val url = "https://api.github.com/repos/libretro-thumbnails/$repo/git/trees/master?recursive=1"
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .header("Accept", "application/vnd.github+json")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string() ?: return@use null
                val arr = JSONObject(body).optJSONArray("tree") ?: return@use null
                val names = ArrayList<String>(arr.length() / 2)
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val p = obj.optString("path")
                    if (p.startsWith("Named_Boxarts/") && p.endsWith(".png")) {
                        names.add(p.removePrefix("Named_Boxarts/"))
                    }
                }
                val minCount = 50
                if (names.size < minCount) null else names.sorted().joinToString("\n")
            }
        }.onFailure { Log.w(TAG, "GitHub tree fetch failed for $system: ${it.message}") }.getOrNull()
    }

    fun parseIndex(system: ConsoleSystem, raw: String): List<BoxArtIndexEntry> {
        val exactMulti = HashMap<String, MutableList<BoxArtIndexEntry>>(4096)
        val entries = ArrayList<BoxArtIndexEntry>(4096)
        val parenGroupRegex = Regex("""\(([^)]+)\)""")

        raw.lineSequence().forEach { line ->
            val fileName = line.trim()
            if (fileName.isEmpty() || !fileName.endsWith(".png", ignoreCase = true)) return@forEach

            val regionTags = LinkedHashSet<String>()
            for (m in parenGroupRegex.findAll(fileName)) {
                val inner = m.groupValues[1]
                for (token in inner.split(Regex("""[,/]+"""))) {
                    when (token.trim().uppercase(Locale.ROOT)) {
                        "USA" -> regionTags.add("USA")
                        "EUROPE" -> regionTags.add("EUROPE")
                        "JAPAN" -> regionTags.add("JAPAN")
                        "AUSTRALIA" -> regionTags.add("AUSTRALIA")
                        "WORLD" -> regionTags.add("WORLD")
                    }
                }
            }

            val regionScore = when {
                fileName.contains("(USA, Europe", ignoreCase = true) -> 5
                "USA" in regionTags -> 4
                "WORLD" in regionTags -> 3
                "EUROPE" in regionTags -> 2
                "AUSTRALIA" in regionTags -> 2
                "JAPAN" in regionTags -> 1
                else -> 0
            }
            val isSecondary = fileName.contains("(Virtual Console", ignoreCase = true) ||
                fileName.contains("(Beta", ignoreCase = true) ||
                fileName.contains("(Proto", ignoreCase = true) ||
                fileName.contains("(Sample", ignoreCase = true) ||
                fileName.contains("(Demo", ignoreCase = true)

            val clean = fileName.removeSuffix(".png").substringBefore(" (").substringBefore(" [")
            val norm = normalize(clean)
            if (norm.isNotEmpty()) {
                val toks = norm.split(' ').filter { it.isNotEmpty() }.toSet()
                val entry = BoxArtIndexEntry(
                    fileName = fileName,
                    normalized = norm,
                    tokens = toks,
                    regionScore = regionScore,
                    regionTags = regionTags,
                    isSecondaryRelease = isSecondary,
                )
                entries.add(entry)
                exactMulti.getOrPut(norm) { ArrayList(2) }.add(entry)
            }
        }

        exactIndexMultiMap[system] = exactMulti
        indexCache[system] = entries
        return entries
    }

    fun regionMatchRank(entry: BoxArtIndexEntry, preferredRegions: List<String>): Int {
        if (preferredRegions.isEmpty()) return 0
        if ("RUSSIA" in preferredRegions &&
            preferredRegions.none { it == "USA" || it == "EUROPE" || it == "JAPAN" || it == "AUSTRALIA" }
        ) {
            return when {
                "USA" in entry.regionTags -> 3
                "EUROPE" in entry.regionTags -> 2
                "WORLD" in entry.regionTags -> 1
                else -> 0
            }
        }
        val primary = preferredRegions.first()
        return when {
            entry.regionTags.size == 1 && entry.regionTags.first() == primary -> 5
            preferredRegions.all { it in entry.regionTags } -> 4
            entry.regionTags.any { it in preferredRegions } -> 3
            "WORLD" in entry.regionTags -> 2
            "WORLD" in preferredRegions -> 1
            else -> 0
        }
    }

    fun compareEntriesByRegion(a: BoxArtIndexEntry, b: BoxArtIndexEntry, preferredRegions: List<String>): Int {
        val rankCmp = regionMatchRank(a, preferredRegions).compareTo(regionMatchRank(b, preferredRegions))
        if (rankCmp != 0) return rankCmp
        val primaryReleaseCmp = (!a.isSecondaryRelease).compareTo(!b.isSecondaryRelease)
        if (primaryReleaseCmp != 0) return primaryReleaseCmp
        return a.regionScore.compareTo(b.regionScore)
    }

    fun findBestMatch(
        candidates: List<String>,
        system: ConsoleSystem,
        entries: List<BoxArtIndexEntry>,
        preferredRegions: List<String> = emptyList(),
    ): BoxArtIndexEntry? {
        val exactMap = exactIndexMultiMap[system] ?: emptyMap()

        // Pass 1: O(1) exact normalized title lookup ranking strictly by regionMatchRank first, then regionScore
        for (c in candidates) {
            val norm = normalize(c)
            if (norm.isEmpty()) continue
            val variants = exactMap[norm]
            if (!variants.isNullOrEmpty()) {
                return variants.maxWithOrNull { a, b -> compareEntriesByRegion(a, b, preferredRegions) }
            }
        }

        // Pass 2: Token Jaccard + containment fuzzy scoring (threshold >= 0.58)
        var best: BoxArtIndexEntry? = null
        var bestComposite = 0.0
        var bestTitleScore = 0.0
        for (c in candidates) {
            val norm = normalize(c)
            if (norm.length < 2) continue
            val tokens = norm.split(' ').filter { it.isNotEmpty() }.toSet()
            if (tokens.isEmpty()) continue
            for (e in entries) {
                if (e.tokens.isEmpty()) continue
                val inter = tokens.intersect(e.tokens).size.toDouble()
                if (inter == 0.0) continue
                val union = tokens.union(e.tokens).size.toDouble()
                val jaccard = inter / union
                val contain = inter / minOf(tokens.size, e.tokens.size).toDouble()
                var titleScore = jaccard * 0.72 + contain * 0.28
                if (e.normalized.startsWith(norm) || norm.startsWith(e.normalized)) {
                    titleScore += 0.08
                }
                val regRank = regionMatchRank(e, preferredRegions)
                val composite = titleScore +
                    regRank * 0.05 +
                    (if (!e.isSecondaryRelease) 0.01 else 0.0) +
                    e.regionScore * 0.002

                if (composite > bestComposite) {
                    bestComposite = composite
                    bestTitleScore = titleScore
                    best = e
                }
            }
        }
        return if (bestTitleScore >= FUZZY_MATCH_THRESHOLD) best else null
    }

    suspend fun downloadImageToFile(
        url: String,
        outFile: File,
        httpClientOverride: OkHttpClient? = null,
    ): String? {
        val parent = outFile.parentFile ?: return null
        parent.mkdirs()
        val host = runCatching { URI(url).host.orEmpty().lowercase(Locale.ROOT) }.getOrDefault("")
        val ua = if (host == "retroachievements.org" || host.endsWith(".retroachievements.org")) {
            RetroAchievementsClient.buildUserAgent()
        } else {
            USER_AGENT
        }
        val activeClient = httpClientOverride ?: if (
            host == "stormgamesworld.ru" || host.endsWith(".stormgamesworld.ru")
        ) {
            SgwApiClient.imageHttpClient
        } else {
            client
        }

        for (attempt in 0 until 3) {
            if (attempt > 0) {
                delay(150L * attempt)
            }
            val tmpFile = File(parent, "${outFile.name}.tmp_${System.nanoTime()}")
            var shouldRetry = false
            try {
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", ua)
                    .build()
                activeClient.newCall(req).execute().use { resp ->
                    val code = resp.code
                    if (!resp.isSuccessful) {
                        shouldRetry = code == 408 || code == 429 || code in 500..599
                        return@use
                    }
                    val bytes = resp.body?.bytes() ?: return@use
                    if (!isValidImageBytes(bytes)) return@use
                    FileOutputStream(tmpFile, false).use {
                        it.write(bytes)
                        it.flush()
                    }
                    if (outFile.exists() && !outFile.delete()) {
                        return@use
                    }
                    if (!tmpFile.renameTo(outFile)) {
                        tmpFile.copyTo(outFile, overwrite = true)
                    }
                    if (outFile.isFile && outFile.length() > 128L) {
                        return outFile.absolutePath
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                shouldRetry = true
            } finally {
                if (tmpFile.exists()) {
                    runCatching { tmpFile.delete() }
                }
            }
            if (!shouldRetry) {
                break
            }
        }
        return null
    }

    fun isValidImageBytes(bytes: ByteArray): Boolean {
        if (bytes.size < 256) return false
        val isPng = bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte()
        val isJpg = bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte()
        val isWebp = bytes[0] == 0x52.toByte() && bytes[1] == 0x49.toByte() &&
            bytes[2] == 0x46.toByte() && bytes[3] == 0x46.toByte()
        return isPng || isJpg || isWebp
    }

    private val japanRomajiAliases: Map<String, List<String>> = mapOf(
        "mega man" to listOf("rockman"),
        "mega man 2" to listOf("rockman 2 dr wily no nazo"),
        "mega man 3" to listOf("rockman 3 dr wily no saigo"),
        "mega man 4" to listOf("rockman 4 aratanaru yabou"),
        "mega man 5" to listOf("rockman 5 blues no wana"),
        "mega man 6" to listOf("rockman 6 shijou saidai no tatakai"),
        "castlevania" to listOf("akumajou dracula"),
        "castlevania 2 simons quest" to listOf("dracula ii noroi no fuuin"),
        "castlevania 3 draculas curse" to listOf("akumajou densetsu"),
        "earthbound beginnings" to listOf("mother"),
        "ghosts n goblins" to listOf("makaimura"),
        "super mario bros 2" to listOf("super mario usa", "super mario bros 2"),
        "super mario bros 2 japan" to listOf("super mario bros 2"),
        "the legend of zelda" to listOf("zelda no densetsu the hyrule fantasy"),
        "zelda 2 the adventure of link" to listOf("link no bouken"),
        "metroid" to listOf("metroid"),
        "contra" to listOf("contra", "gryzor"),
        "super c" to listOf("super contra"),
        "gradius" to listOf("gradius"),
        "twinbee" to listOf("twinbee"),
        "dragon warrior" to listOf("dragon quest"),
        "dragon warrior 2" to listOf("dragon quest ii akuryou no kamigami"),
        "dragon warrior 3" to listOf("dragon quest iii soshite densetsu e"),
        "dragon warrior 4" to listOf("dragon quest iv michibikareshi monotachi"),
        "river city ransom" to listOf("downtown nekketsu monogatari"),
        "super dodge ball" to listOf("nekketsu koukou dodgeball bu"),
        "crash n the boys street challenge" to listOf("bikkuri nekketsu shinkiroku"),
        "nintendo world cup" to listOf("nekketsu koukou dodgeball bu soccer hen"),
        "famicom detective club" to listOf("famicom tantei club kieta koukeisha"),
        "famicom tantei club part ii" to listOf("famicom tantei club part ii ushiro ni tatsu shoujo"),
        "ninja gaiden" to listOf("ninja ryuukenden"),
        "ninja gaiden 2" to listOf("ninja ryuukenden ii ankoku no jashinken"),
        "ninja gaiden 3" to listOf("ninja ryuukenden iii yomi no hakobune"),
        "double dragon" to listOf("sou setsuryuu"),
        "final fantasy" to listOf("final fantasy"),
        "final fantasy 2" to listOf("final fantasy ii"),
        "final fantasy 3" to listOf("final fantasy iii"),
    )

    fun buildSgwTitleVariants(
        title: String,
        preferredRegions: List<String> = emptyList(),
    ): List<String> {
        val raw = title.trim()
        if (raw.isEmpty()) return emptyList()
        val stripped = raw
            .replace(Regex("""\[[^\]]*\]"""), " ")
            .replace(Regex("""\([^)]*\)"""), " ")
            .replace("_", " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
        val res = LinkedHashSet<String>()
        if ("JAPAN" in preferredRegions) {
            val lookupKeys = listOf(normalize(stripped), normalize(raw)).filter { it.isNotBlank() }.distinct()
            for (key in lookupKeys) {
                japanRomajiAliases[key]?.forEach(res::add)
            }
        }
        if (stripped.isNotBlank()) {
            res.add(stripped)
            if (stripped.startsWith("The ", ignoreCase = true)) {
                val tail = stripped.drop(4)
                val colonIdx = tail.indexOf(':')
                if (colonIdx > 0) {
                    val mainPart = tail.substring(0, colonIdx).trim()
                    val subPart = tail.substring(colonIdx + 1).trim()
                    res.add("$mainPart, The - $subPart")
                }
                res.add("$tail, The")
            }
            if (stripped.contains(":")) {
                res.add(stripped.replace(": ", " - ").replace(":", " -"))
            }
            if (stripped.contains(" - ")) {
                res.add(stripped.substringBefore(" - ").trim())
            }
            val noVer = stripped.replace(
                Regex("""\b(v\d[\d.]*|rev\s*\d+|rus|eng|mod|m\.\s*rus|hack|patched|nes|fds|famicom|dendy)\b""", RegexOption.IGNORE_CASE),
                " ",
            ).replace(Regex("""\s+"""), " ").trim()
            if (noVer.isNotBlank()) res.add(noVer)
        }
        res.add(raw)
        if (raw.contains(":")) {
            res.add(raw.replace(": ", " - ").replace(":", " -"))
        }
        return res.filter { it.isNotBlank() }
    }

    fun buildCandidates(
        rom: RomEntry,
        preferredRegions: List<String> = emptyList(),
    ): List<String> {
        val raw = rom.fileName.substringBeforeLast('.')
        val res = LinkedHashSet<String>(buildSgwTitleVariants(raw, preferredRegions))
        if (rom.internalTitle.isNotBlank() && rom.internalTitle.length >= 3) {
            res.add(rom.internalTitle.trim())
        }
        return res.toList()
    }

    fun directProbeNames(rom: RomEntry, preferredRegions: List<String>): List<String> {
        val raw = rom.fileName.substringBeforeLast('.').trim()
        val clean = raw.replace(Regex("""\[[^\]]*\]"""), " ")
            .replace(Regex("""\([^)]*\)"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .replace(":", " -")
        val out = LinkedHashSet<String>()
        out.add(raw)
        val baseNames = LinkedHashSet<String>()
        if (clean.isNotBlank()) baseNames.add(clean)
        for (variant in buildSgwTitleVariants(raw, preferredRegions)) {
            val vClean = variant.replace(Regex("""\[[^\]]*\]"""), " ")
                .replace(Regex("""\([^)]*\)"""), " ")
                .replace(Regex("""\s+"""), " ")
                .trim()
                .replace(":", " -")
            if (vClean.isNotBlank()) baseNames.add(vClean)
        }
        for (base in baseNames) {
            for (reg in preferredRegions) {
                when (reg) {
                    "USA" -> {
                        out.add("$base (USA)")
                        out.add("$base (USA, Europe)")
                    }
                    "EUROPE" -> out.add("$base (Europe)")
                    "JAPAN" -> out.add("$base (Japan)")
                    "AUSTRALIA" -> out.add("$base (Australia)")
                    "WORLD" -> out.add("$base (World)")
                }
            }
            out.add("$base (USA, Europe)")
            out.add("$base (USA)")
            out.add("$base (Europe)")
            out.add("$base (World)")
            out.add("$base (Japan)")
        }
        return out.filter { it.isNotBlank() }
    }

    fun sanitizeLibretroFileName(name: String): String {
        val sb = StringBuilder(name.length)
        for (c in name) {
            sb.append(if (c in "&*/:`<>?\\|") '_' else c)
        }
        return sb.toString().trim()
    }

    fun sha1Hex24(input: String): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(input.toByteArray(Charsets.UTF_8))
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }

    fun normalize(value: String): String {
        val decomposed = Normalizer.normalize(value, Normalizer.Form.NFD)
        return decomposed
            .replace(Regex("""\p{M}+"""), "")
            .lowercase(Locale.ROOT)
            .replace("&", " and ")
            .replace("'", "")
            .replace(Regex("""\([^)]*\)|\[[^\]]*]"""), " ")
            .replace(Regex("""\b(19\d\d|20\d\d)\b"""), " ")
            .replace(Regex("""\biii\b"""), "3")
            .replace(Regex("""\bii\b"""), "2")
            .replace(Regex("""\biv\b"""), "4")
            .replace(Regex("""\bvi\b"""), "6")
            .replace(Regex("""[^a-z0-9]+"""), " ")
            .trim()
            .replace(Regex("""\s+"""), " ")
    }
}
