package com.stormnes.emulator.sgw

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import androidx.documentfile.provider.DocumentFile
import com.stormnes.emulator.R
import com.stormnes.emulator.StormNesApplication
import com.stormnes.emulator.data.BoxArtRepository
import com.stormnes.emulator.data.NesPrefs
import com.stormnes.emulator.data.RomRepository
import com.stormnes.emulator.model.RomEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale
import java.util.zip.ZipInputStream

object RomFileReplacementManager {
    private const val TAG = "RomFileReplacement"
    private const val MIN_VALID_ROM_BYTES = 512L
    private val romExtensions = setOf("nes", "fds", "unif", "unf", "dendy")

    suspend fun downloadNewRom(
        context: Context,
        entry: SgwGameEntry,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
        isCancelled: () -> Boolean,
    ): SgwReplaceResult = withContext(Dispatchers.IO) {
        val targetDirDoc = RomReplacementStorageHelper.resolveInstallDirectoryDoc(context)
            ?: return@withContext SgwReplaceResult(
                success = false,
                errorMessage = StormNesApplication.appString(R.string.err_no_writable_rom_dir),
            )

        val workDir = File(context.cacheDir, "sgw_stage").apply { mkdirs() }
        val partFile = File(workDir, "entry_${entry.id}_${entry.translationReleaseId ?: 0}.part")
        var extractedTempFile: File? = null

        try {
            val outcome = SgwApiClient.downloadWithResume(entry, partFile, onProgress, isCancelled)
            if (!outcome.success) {
                return@withContext SgwReplaceResult(
                    success = false,
                    httpStatusCode = outcome.httpStatusCode,
                    errorMessage = if (outcome.httpStatusCode == 404) {
                        StormNesApplication.appString(R.string.sgw_err_file_missing_on_server)
                    } else {
                        outcome.errorMessage ?: StormNesApplication.appString(R.string.err_download_failed)
                    },
                )
            }

            if (isCancelled() || !currentCoroutineContext().isActive) {
                return@withContext SgwReplaceResult(
                    success = false,
                    errorMessage = StormNesApplication.appString(R.string.err_cancelled),
                )
            }

            val (romPayload, cleanTargetName) = RomReplacementStorageHelper.prepareRomPayload(partFile, outcome.suggestedFileName, entry)
            extractedTempFile = if (romPayload.absolutePath != partFile.absolutePath) romPayload else null
            RomReplacementStorageHelper.verifyRomPayload(romPayload)

            val inspectedPayload = RomRepository.inspectUri(context, Uri.fromFile(romPayload), cleanTargetName)
                ?: return@withContext SgwReplaceResult(
                    success = false,
                    errorMessage = StormNesApplication.appString(R.string.err_invalid_rom),
                )

            if (isCancelled() || !currentCoroutineContext().isActive) {
                return@withContext SgwReplaceResult(
                    success = false,
                    errorMessage = StormNesApplication.appString(R.string.err_cancelled),
                )
            }

            RomReplacementStorageHelper.deleteMatchingFilesIgnoreCase(context, targetDirDoc, cleanTargetName)

            val writtenDoc = RomReplacementStorageHelper.writeVerifiedFileDirectly(context, targetDirDoc, romPayload, cleanTargetName)
                ?: return@withContext SgwReplaceResult(
                    success = false,
                    errorMessage = StormNesApplication.appString(R.string.err_write_rom_failed),
                )

            val resolvedName = writtenDoc.name ?: cleanTargetName
            val inspected = (RomRepository.inspectUri(context, writtenDoc.uri, resolvedName) ?: inspectedPayload).copy(
                uriString = writtenDoc.uri.toString(),
                fileName = resolvedName,
            )

            val updatedCached = NesPrefs.getCachedRoms().toMutableList()
            val existingIdx = updatedCached.indexOfFirst { it.uriString == inspected.uriString }
            if (existingIdx >= 0) updatedCached[existingIdx] = inspected else updatedCached.add(inspected)
            NesPrefs.saveCachedRoms(updatedCached.distinctBy { it.uriString })

            saveInstalledMetaForEntry(inspected, resolvedName, entry)

            partFile.delete()
            extractedTempFile?.delete()
            RomRepository.scanFolders(context, forceRescan = true)

            SgwReplaceResult(
                success = true,
                newRomUri = writtenDoc.uri,
                newFileName = resolvedName,
            )
        } catch (t: Throwable) {
            SgwReplaceResult(success = false, errorMessage = t.message ?: t::class.java.simpleName)
        } finally {
            extractedTempFile?.takeIf { it.exists() }?.delete()
        }
    }

    suspend fun downloadAndReplaceRom(
        context: Context,
        oldRom: RomEntry,
        entry: SgwGameEntry,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
        isCancelled: () -> Boolean,
    ): SgwReplaceResult = withContext(Dispatchers.IO) {
        val oldUri = runCatching { Uri.parse(oldRom.uriString) }.getOrNull()
        val parentDirDoc = RomReplacementStorageHelper.resolveParentDirectoryForRom(context, oldUri)
            ?: return@withContext SgwReplaceResult(
                success = false,
                errorMessage = StormNesApplication.appString(R.string.err_rom_dir_readonly),
            )

        val workDir = File(context.cacheDir, "sgw_stage").apply { mkdirs() }
        val partFile = File(workDir, "replace_${entry.id}_${entry.translationReleaseId ?: 0}.part")
        var extractedTempFile: File? = null

        try {
            // 1. Download to cacheDir/sgw_stage/...part with Range resume
            val outcome = SgwApiClient.downloadWithResume(entry, partFile, onProgress, isCancelled)
            if (!outcome.success) {
                return@withContext SgwReplaceResult(
                    success = false,
                    httpStatusCode = outcome.httpStatusCode,
                    errorMessage = if (outcome.httpStatusCode == 404) {
                        StormNesApplication.appString(R.string.sgw_err_file_missing_on_server)
                    } else {
                        outcome.errorMessage ?: StormNesApplication.appString(R.string.err_download_failed)
                    },
                )
            }

            if (isCancelled() || !currentCoroutineContext().isActive) {
                return@withContext SgwReplaceResult(
                    success = false,
                    errorMessage = StormNesApplication.appString(R.string.err_cancelled),
                )
            }

            // 2. Extract archive (ZIP/7z/RAR) into cache staging file with exact clean server/archive filename
            val (romPayload, cleanTargetName) = RomReplacementStorageHelper.prepareRomPayload(partFile, outcome.suggestedFileName, entry)
            extractedTempFile = if (romPayload.absolutePath != partFile.absolutePath) romPayload else null

            // 3. Verify payload (>= 512 bytes, valid NES/FDS/UNIF ROM, not HTML/JSON/archive)
            RomReplacementStorageHelper.verifyRomPayload(romPayload)
            val inspectedPayload = RomRepository.inspectUri(context, Uri.fromFile(romPayload), cleanTargetName)
                ?: return@withContext SgwReplaceResult(
                    success = false,
                    errorMessage = StormNesApplication.appString(R.string.err_invalid_replacement_rom),
                )

            if (isCancelled() || !currentCoroutineContext().isActive) {
                return@withContext SgwReplaceResult(
                    success = false,
                    errorMessage = StormNesApplication.appString(R.string.err_cancelled),
                )
            }

            // 4. BEFORE deleting oldRom, migrate saves (.sav/.srm/.rtc), save states, cheats, covers, play stats
            val stagedRom = inspectedPayload.copy(
                fileName = cleanTargetName,
                isFavorite = oldRom.isFavorite,
                coreOverride = oldRom.coreOverride,
                softPatchUri = if (entry.hasTranslation) "" else oldRom.softPatchUri,
                lastPlayedEpochMs = oldRom.lastPlayedEpochMs,
                totalPlaySeconds = oldRom.totalPlaySeconds,
            )
            val (migratedSaves, migratedStates) = migrateRomData(context, oldRom, stagedRom, parentDirDoc)

            if (isCancelled() || !currentCoroutineContext().isActive) {
                return@withContext SgwReplaceResult(
                    success = false,
                    errorMessage = StormNesApplication.appString(R.string.err_cancelled),
                )
            }

            // 5. Delete oldRom AND any pre-existing file matching cleanTargetName BEFORE calling createFile
            var oldDeleted = true
            if (oldUri != null) {
                oldDeleted = RomReplacementStorageHelper.deleteDocumentSafely(context, oldUri)
                if (!oldDeleted && oldRom.fileName.equals(cleanTargetName, ignoreCase = true)) {
                    Log.w(TAG, "Primary delete failed for ${oldRom.uriString}, retrying via deleteMatchingFilesIgnoreCase")
                    RomReplacementStorageHelper.deleteMatchingFilesIgnoreCase(context, parentDirDoc, cleanTargetName)
                    oldDeleted = parentDirDoc.listFiles().none {
                        !it.isDirectory && it.name?.equals(cleanTargetName, ignoreCase = true) == true
                    }
                }
                if (!oldDeleted) {
                    oldDeleted = RomReplacementStorageHelper.tryDirectFileDeleteFallback(oldUri, parentDirDoc, oldRom.fileName)
                }
                if (!oldDeleted) {
                    Log.w(TAG, "Failed to delete old ROM before replacement: ${oldRom.uriString}")
                }
            }
            RomReplacementStorageHelper.deleteMatchingFilesIgnoreCase(context, parentDirDoc, cleanTargetName)

            // 6. Write verified payload directly into cleanTargetName and verify length == payload.length()
            val finalDoc = RomReplacementStorageHelper.writeVerifiedFileDirectly(context, parentDirDoc, romPayload, cleanTargetName)
                ?: return@withContext SgwReplaceResult(
                    success = false,
                    errorMessage = StormNesApplication.appString(R.string.err_write_replacement_failed),
                )

            val resolvedNewName = finalDoc.name ?: cleanTargetName
            val finalRom = (RomRepository.inspectUri(context, finalDoc.uri, resolvedNewName) ?: inspectedPayload).copy(
                fileName = resolvedNewName,
                uriString = finalDoc.uri.toString(),
                isFavorite = oldRom.isFavorite,
                coreOverride = oldRom.coreOverride,
                softPatchUri = if (entry.hasTranslation) "" else oldRom.softPatchUri,
                lastPlayedEpochMs = oldRom.lastPlayedEpochMs,
                totalPlaySeconds = oldRom.totalPlaySeconds,
            )
            if (RomRepository.getRomStorageKey(finalRom) != RomRepository.getRomStorageKey(stagedRom)) {
                migrateRomData(context, stagedRom, finalRom, parentDirDoc)
            }

            // 7. Migrate URI-keyed metadata, update NesPrefs SgwInstalledMeta, remove oldUri, rescan
            val existingCached = NesPrefs.getCachedRoms().toMutableList()
            existingCached.removeAll { it.uriString == oldRom.uriString }
            val existingNewIdx = existingCached.indexOfFirst { it.uriString == finalRom.uriString }
            if (existingNewIdx >= 0) {
                existingCached[existingNewIdx] = finalRom
            } else {
                existingCached.add(finalRom)
            }
            NesPrefs.saveCachedRoms(existingCached.distinctBy { it.uriString })
            NesPrefs.removeSgwInstalledMeta(oldRom.uriString)
            saveInstalledMetaForEntry(finalRom, resolvedNewName, entry)

            partFile.delete()
            extractedTempFile?.delete()
            val rescanned = RomRepository.scanFolders(context, forceRescan = true)
            if (!oldDeleted) {
                val cleaned = rescanned.filterNot { candidate ->
                    candidate.uriString == oldRom.uriString ||
                        (oldRom.fileName != resolvedNewName &&
                            candidate.uriString != finalRom.uriString &&
                            candidate.fileName == oldRom.fileName &&
                            candidate.md5 == oldRom.md5 &&
                            candidate.platform == oldRom.platform)
                }
                if (cleaned.size != rescanned.size) {
                    NesPrefs.saveCachedRoms(cleaned)
                }
            }

            SgwReplaceResult(
                success = true,
                newRomUri = finalDoc.uri,
                newFileName = resolvedNewName,
                migratedSavesCount = migratedSaves,
                migratedStatesCount = migratedStates,
            )
        } catch (t: Throwable) {
            SgwReplaceResult(success = false, errorMessage = t.message ?: t::class.java.simpleName)
        } finally {
            extractedTempFile?.takeIf { it.exists() }?.delete()
        }
    }

    private fun saveInstalledMetaForEntry(rom: RomEntry, fileName: String, entry: SgwGameEntry) {
        val baseVer = SgwVersionMatcher.baseGameVersion(entry).ifBlank { "1.0" }
        val transVer = entry.translationVersion
            ?.let(SgwVersionMatcher::stripVersionPrefix)
            ?.takeIf { it.isNotBlank() }
        val crcHex = if (rom.crc32 != 0L) {
            rom.crc32.toString(16).lowercase(Locale.ROOT).padStart(8, '0')
        } else {
            entry.crc?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotBlank() }
        }
        val isTranslated = SgwVersionMatcher.isTranslatedCatalogEntry(entry)
        NesPrefs.saveSgwInstalledMeta(
            SgwInstalledMeta(
                uriString = rom.uriString,
                gameId = entry.id,
                releaseId = entry.translationReleaseId ?: 0,
                platform = entry.platform,
                version = baseVer,
                translationVersion = transVer,
                internalBuild = 0,
                md5 = rom.md5.ifBlank { entry.md5.orEmpty() }.takeIf { it.isNotBlank() },
                crc32 = crcHex,
                isRussian = isTranslated,
                isTranslated = isTranslated,
                isStormTeam = entry.isStormTeam,
                translatorTeam = entry.translatorTeam?.takeIf { it.isNotBlank() },
                fileName = fileName,
                regions = entry.regions,
                installedAtEpochMs = System.currentTimeMillis(),
            )
        )
    }


    private fun migrateRomData(
        context: Context,
        oldRom: RomEntry,
        newRom: RomEntry,
        parentDirDoc: DocumentFile? = null,
    ): Pair<Int, Int> {
        var migratedSaves = 0
        var migratedStates = 0
        val oldKey = RomRepository.getRomStorageKey(oldRom)
        val newKey = RomRepository.getRomStorageKey(newRom)

        if (oldKey != newKey) {
            val saveDir = RomRepository.getSaveDir(context)
            for (ext in listOf("sav", "srm", "rtc", "sav.rtc")) {
                val oldSave = File(saveDir, "$oldKey.$ext")
                val newSave = File(saveDir, "$newKey.$ext")
                if (oldSave.isFile && oldSave.length() > 0L) {
                    if (runCatching { oldSave.copyTo(newSave, overwrite = true) }.isSuccess) {
                        if (ext == "sav" || ext == "srm") migratedSaves++
                    }
                }
            }

            val stateDir = RomRepository.getStateDir(context)
            for (slot in 0..10) {
                val oldSs = File(stateDir, "${oldKey}_slot$slot.ss")
                val newSs = File(stateDir, "${newKey}_slot$slot.ss")
                if (oldSs.isFile && oldSs.length() > 0L) {
                    if (runCatching { oldSs.copyTo(newSs, overwrite = true) }.isSuccess) {
                        migratedStates++
                    }
                }
                val oldPng = File(stateDir, "${oldKey}_slot$slot.png")
                val newPng = File(stateDir, "${newKey}_slot$slot.png")
                if (oldPng.isFile) {
                    runCatching { oldPng.copyTo(newPng, overwrite = true) }
                }
                val oldRaProg = File(stateDir, "${oldKey}_slot$slot.ss.raprog")
                val newRaProg = File(stateDir, "${newKey}_slot$slot.ss.raprog")
                if (oldRaProg.isFile) {
                    runCatching { oldRaProg.copyTo(newRaProg, overwrite = true) }
                }
            }

            val oldCheats = NesPrefs.getCheatsForRom(oldKey)
            if (oldCheats.isNotEmpty()) {
                NesPrefs.saveCheatsForRom(newKey, oldCheats)
            }

            val oldCover = BoxArtRepository.getCustomCoverFile(context, oldRom)
            val newCover = BoxArtRepository.getCustomCoverFile(context, newRom)
            if (oldCover.isFile && oldCover.length() > 128L && oldCover.absolutePath != newCover.absolutePath) {
                runCatching { oldCover.copyTo(newCover, overwrite = true) }
            }
        }

        // Migrate sidecar save files in ROM folder (local file:// or SAF content://) if basename changed
        val oldBase = oldRom.fileName.substringBeforeLast('.').trim()
        val newBase = newRom.fileName.substringBeforeLast('.').trim()
        if (oldBase.isNotBlank() && newBase.isNotBlank() && oldBase != newBase && parentDirDoc != null) {
            val parentPath = parentDirDoc.uri.path
            if (parentDirDoc.uri.scheme == "file" && !parentPath.isNullOrBlank()) {
                val dir = File(parentPath)
                for (ext in listOf("sav", "srm", "rtc")) {
                    val oldSidecar = File(dir, "$oldBase.$ext")
                    val newSidecar = File(dir, "$newBase.$ext")
                    if (oldSidecar.isFile && oldSidecar.length() > 0L && oldSidecar.absolutePath != newSidecar.absolutePath) {
                        if (runCatching { oldSidecar.copyTo(newSidecar, overwrite = true) }.isSuccess) {
                            if (ext == "sav" || ext == "srm") migratedSaves++
                        }
                    }
                }
            } else {
                val children = runCatching { parentDirDoc.listFiles().toList() }.getOrDefault(emptyList())
                for (ext in listOf("sav", "srm", "rtc")) {
                    val oldName = "$oldBase.$ext"
                    val newName = "$newBase.$ext"
                    val oldSidecar = children.firstOrNull {
                        !it.isDirectory && it.name?.equals(oldName, ignoreCase = true) == true
                    } ?: continue
                    val bytes = runCatching {
                        context.contentResolver.openInputStream(oldSidecar.uri)?.use { it.readBytes() }
                    }.getOrNull() ?: continue
                    if (bytes.isEmpty()) continue
                    RomReplacementStorageHelper.deleteMatchingFilesIgnoreCase(context, parentDirDoc, newName)
                    val newSidecar = parentDirDoc.createFile("application/octet-stream", newName) ?: continue
                    val out = runCatching { context.contentResolver.openOutputStream(newSidecar.uri, "wt") }.getOrNull()
                        ?: runCatching { context.contentResolver.openOutputStream(newSidecar.uri, "w") }.getOrNull()
                        ?: runCatching { context.contentResolver.openOutputStream(newSidecar.uri, "rwt") }.getOrNull()
                    val copied = out?.use { stream ->
                        runCatching {
                            stream.write(bytes)
                            stream.flush()
                            true
                        }.getOrDefault(false)
                    } ?: false
                    if (copied) {
                        if (ext == "sav" || ext == "srm") migratedSaves++
                    } else {
                        runCatching { newSidecar.delete() }
                    }
                }
            }
        }

        return migratedSaves to migratedStates
    }

}
