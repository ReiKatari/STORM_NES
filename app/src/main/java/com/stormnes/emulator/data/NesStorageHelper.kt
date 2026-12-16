package com.stormnes.emulator.data

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import com.stormnes.emulator.model.RomEntry
import com.stormnes.emulator.sgw.SgwInstalledMeta
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

internal object NesStorageHelper {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val romCacheLock = Any()
    private val sgwMetaLock = Any()

    @Volatile
    private var cachedRomsLoaded = false

    @Volatile
    private var sgwMetaLoaded = false

    private fun storeDir(context: Context): File =
        File(context.filesDir, "store").apply { mkdirs() }

    private fun cachedRomsStoreFile(appCtx: Context?): File? =
        appCtx?.let { File(storeDir(it), "cached_roms.json") }

    private fun sgwMetaStoreFile(appCtx: Context?): File? =
        appCtx?.let { File(storeDir(it), "sgw_installed_meta.json") }

    fun writeBytesAtomically(target: File, bytes: ByteArray) {
        target.parentFile?.mkdirs()
        val tmp = File(target.parentFile, "${target.name}.tmp")
        try {
            tmp.writeBytes(bytes)
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
        } finally {
            if (tmp.exists()) runCatching { tmp.delete() }
        }
    }

    fun writeFileAtomically(target: File, text: String) {
        writeBytesAtomically(target, text.toByteArray(Charsets.UTF_8))
    }

    fun loadRomFolders(prefs: SharedPreferences): List<String> {
        val raw = prefs.getString("rom_folder_uris_json", null)
        if (!raw.isNullOrBlank()) {
            val parsed = runCatching { json.decodeFromString<List<String>>(raw) }.getOrNull()
            if (parsed != null) {
                return parsed.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            }
        }
        val legacy = prefs.getStringSet("rom_folder_uris", null)
        if (!legacy.isNullOrEmpty()) {
            val migrated = legacy.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            saveRomFolders(prefs, migrated)
            return migrated
        }
        return emptyList()
    }

    fun saveRomFolders(prefs: SharedPreferences, list: List<String>) {
        val clean = list.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        prefs.edit()
            .putString("rom_folder_uris_json", json.encodeToString(clean))
            .putStringSet("rom_folder_uris", HashSet(clean))
            .apply()
    }

    fun getCachedRoms(
        prefs: SharedPreferences,
        appCtx: Context?,
        flow: MutableStateFlow<List<RomEntry>>,
    ): List<RomEntry> {
        if (cachedRomsLoaded) return flow.value
        synchronized(romCacheLock) {
            if (cachedRomsLoaded) return flow.value
            val storeFile = cachedRomsStoreFile(appCtx)
            val list = if (storeFile != null && storeFile.isFile) {
                runCatching { json.decodeFromString<List<RomEntry>>(storeFile.readText()) }.getOrDefault(emptyList())
            } else {
                val legacyRaw = prefs.getString("cached_roms_json", null)
                val parsed = if (!legacyRaw.isNullOrBlank()) {
                    runCatching { json.decodeFromString<List<RomEntry>>(legacyRaw) }.getOrDefault(emptyList())
                } else {
                    emptyList()
                }
                if (storeFile != null && parsed.isNotEmpty()) {
                    runCatching { writeFileAtomically(storeFile, json.encodeToString(parsed)) }
                    prefs.edit().remove("cached_roms_json").apply()
                } else if (legacyRaw != null) {
                    prefs.edit().remove("cached_roms_json").apply()
                }
                parsed
            }.filterNot { it.isCloudSgw || it.uriString.startsWith("sgw://") }
            flow.value = list
            cachedRomsLoaded = true
            return list
        }
    }

    fun saveCachedRoms(
        prefs: SharedPreferences,
        appCtx: Context?,
        flow: MutableStateFlow<List<RomEntry>>,
        roms: List<RomEntry>,
    ) {
        synchronized(romCacheLock) {
            val snapshot = roms.filterNot { it.isCloudSgw || it.uriString.startsWith("sgw://") }
            val storeFile = cachedRomsStoreFile(appCtx)
            if (storeFile != null) {
                runCatching { writeFileAtomically(storeFile, json.encodeToString(snapshot)) }
                if (prefs.contains("cached_roms_json")) {
                    prefs.edit().remove("cached_roms_json").apply()
                }
            } else {
                prefs.edit().putString("cached_roms_json", json.encodeToString(snapshot)).apply()
            }
            cachedRomsLoaded = true
            flow.value = snapshot
        }
    }

    fun pruneMissingCachedRoms(
        context: Context,
        prefs: SharedPreferences,
        appCtx: Context?,
        romsFlow: MutableStateFlow<List<RomEntry>>,
        sgwFlow: MutableStateFlow<Map<String, SgwInstalledMeta>>,
    ): List<RomEntry> {
        val cached = getCachedRoms(prefs, appCtx, romsFlow)
        val meta = getSgwInstalledMeta(prefs, appCtx, sgwFlow)
        val unreachableFolders = collectUnreachableConfiguredFolders(context, loadRomFolders(prefs))
        val existingRoms = cached.filter { rom ->
            RomDeletionHelper.belongsToUnreachableFolder(rom.uriString, unreachableFolders) ||
                doesRomExistOnDisk(context, rom.uriString)
        }
        if (existingRoms.size != cached.size) {
            saveCachedRoms(prefs, appCtx, romsFlow, existingRoms)
        }
        val existingUris = existingRoms.mapTo(HashSet(existingRoms.size)) { it.uriString }
        val staleMetaKeys = meta.keys.filter { key ->
            key !in existingUris &&
                !RomDeletionHelper.belongsToUnreachableFolder(key, unreachableFolders) &&
                !doesRomExistOnDisk(context, key)
        }
        if (staleMetaKeys.isNotEmpty()) {
            val cleaned = meta.toMutableMap()
            staleMetaKeys.forEach { cleaned.remove(it) }
            saveSgwInstalledMetaMap(prefs, appCtx, sgwFlow, cleaned)
        }
        return existingRoms
    }

    private fun collectUnreachableConfiguredFolders(context: Context, folders: List<String>): List<String> {
        if (folders.isEmpty()) return emptyList()
        val unreachable = ArrayList<String>()
        for (folderStr in folders) {
            val uri = runCatching { Uri.parse(folderStr) }.getOrNull() ?: continue
            val ok = if (uri.scheme == "file" || uri.scheme == null) {
                val dir = uri.path?.let(::File)
                dir != null && dir.isDirectory && dir.canRead()
            } else {
                val root = runCatching { DocumentFile.fromTreeUri(context, uri) }.getOrNull()
                root != null && root.exists() && root.isDirectory
            }
            if (!ok) unreachable.add(folderStr)
        }
        return unreachable
    }

    fun doesRomExistOnDisk(context: Context, uriStr: String): Boolean {
        if (uriStr.isBlank()) return false
        val uri = runCatching { Uri.parse(uriStr) }.getOrNull() ?: return false
        val scheme = uri.scheme
        if (scheme == null || scheme == "file") {
            val path = uri.path ?: uriStr
            val f = File(path)
            return f.exists() && f.isFile && f.length() > 0L
        }
        val docExists = runCatching {
            DocumentFile.fromSingleUri(context, uri)?.let { it.exists() && it.isFile }
        }.getOrNull()
        if (docExists == true) return true
        val fdExists = runCatching {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { it.statSize > 0L } ?: false
        }.getOrDefault(false)
        if (fdExists) return true
        if (scheme == "content" && uri.authority == "com.android.externalstorage.documents") {
            val docId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull()
            if (docId != null && docId.startsWith("primary:")) {
                val rel = docId.removePrefix("primary:").trimStart('/')
                val f = File("/storage/emulated/0", rel)
                return f.exists() && f.isFile && f.length() > 0L
            }
        }
        return false
    }

    fun getSgwInstalledMeta(
        prefs: SharedPreferences,
        appCtx: Context?,
        flow: MutableStateFlow<Map<String, SgwInstalledMeta>>,
    ): Map<String, SgwInstalledMeta> {
        if (sgwMetaLoaded) return flow.value
        synchronized(sgwMetaLock) {
            if (sgwMetaLoaded) return flow.value
            val storeFile = sgwMetaStoreFile(appCtx)
            val map = if (storeFile != null && storeFile.isFile) {
                runCatching { json.decodeFromString<Map<String, SgwInstalledMeta>>(storeFile.readText()) }.getOrDefault(emptyMap())
            } else {
                val legacyRaw = prefs.getString("sgw_installed_meta_v1", null)
                val parsed = if (!legacyRaw.isNullOrBlank()) {
                    runCatching { json.decodeFromString<Map<String, SgwInstalledMeta>>(legacyRaw) }.getOrDefault(emptyMap())
                } else {
                    emptyMap()
                }
                if (storeFile != null && parsed.isNotEmpty()) {
                    runCatching { writeFileAtomically(storeFile, json.encodeToString(parsed)) }
                    prefs.edit().remove("sgw_installed_meta_v1").apply()
                } else if (legacyRaw != null) {
                    prefs.edit().remove("sgw_installed_meta_v1").apply()
                }
                parsed
            }
            flow.value = map
            sgwMetaLoaded = true
            return map
        }
    }

    fun saveSgwInstalledMeta(
        prefs: SharedPreferences,
        appCtx: Context?,
        flow: MutableStateFlow<Map<String, SgwInstalledMeta>>,
        meta: SgwInstalledMeta,
    ) {
        synchronized(sgwMetaLock) {
            val map = getSgwInstalledMeta(prefs, appCtx, flow).toMutableMap()
            map[meta.uriString] = meta
            saveSgwInstalledMetaMapLocked(prefs, appCtx, flow, map)
        }
    }

    fun saveSgwInstalledMetaMap(
        prefs: SharedPreferences,
        appCtx: Context?,
        flow: MutableStateFlow<Map<String, SgwInstalledMeta>>,
        map: Map<String, SgwInstalledMeta>,
    ) {
        synchronized(sgwMetaLock) {
            saveSgwInstalledMetaMapLocked(prefs, appCtx, flow, map)
        }
    }

    fun removeSgwInstalledMeta(
        prefs: SharedPreferences,
        appCtx: Context?,
        flow: MutableStateFlow<Map<String, SgwInstalledMeta>>,
        uriString: String,
    ) {
        synchronized(sgwMetaLock) {
            val map = getSgwInstalledMeta(prefs, appCtx, flow).toMutableMap()
            if (map.remove(uriString) != null) {
                saveSgwInstalledMetaMapLocked(prefs, appCtx, flow, map)
            }
        }
    }

    private fun saveSgwInstalledMetaMapLocked(
        prefs: SharedPreferences,
        appCtx: Context?,
        flow: MutableStateFlow<Map<String, SgwInstalledMeta>>,
        map: Map<String, SgwInstalledMeta>,
    ) {
        val copy = map.toMap()
        val storeFile = sgwMetaStoreFile(appCtx)
        if (storeFile != null) {
            runCatching { writeFileAtomically(storeFile, json.encodeToString(copy)) }
            if (prefs.contains("sgw_installed_meta_v1")) {
                prefs.edit().remove("sgw_installed_meta_v1").apply()
            }
        } else {
            prefs.edit().putString("sgw_installed_meta_v1", json.encodeToString(copy)).apply()
        }
        sgwMetaLoaded = true
        flow.value = copy
    }
}
