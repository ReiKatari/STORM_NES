package com.stormnes.emulator.data

import android.content.Context
import android.net.Uri
import java.io.File
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.CRC32

internal object NesBiosHelper {
    private const val FDS_BIOS_SIZE_BYTES = 8192L
    private val biosExtractLock = Any()

    fun bundledBiosDir(context: Context): File =
        File(context.filesDir, "bios").apply { mkdirs() }

    fun ensureFdsBiosExtracted(context: Context) {
        ensureBundledBiosExtracted(context)
    }

    fun ensureBundledBiosExtracted(context: Context) {
        synchronized(biosExtractLock) {
            val dir = bundledBiosDir(context)
            val userOverride = File(dir, "disksys_user.rom")
            val activeFds = File(dir, "disksys.rom")
            if (userOverride.isFile && userOverride.length() == FDS_BIOS_SIZE_BYTES) {
                if (!activeFds.isFile || activeFds.length() != FDS_BIOS_SIZE_BYTES) {
                    runCatching { NesStorageHelper.writeBytesAtomically(activeFds, userOverride.readBytes()) }
                }
            }
            fun walk(assetRel: String) {
                val children = runCatching { context.assets.list(assetRel) }.getOrNull() ?: return
                if (children.isEmpty()) {
                    val rel = assetRel.removePrefix("bios/").trimStart('/')
                    if (rel.isEmpty()) return
                    if (rel.equals("disksys.rom", ignoreCase = true) && userOverride.isFile && userOverride.length() > 0L) {
                        return
                    }
                    val dst = File(dir, rel)
                    if (dst.isFile && dst.length() > 0L) return
                    dst.parentFile?.mkdirs()
                    val tmp = File(dst.parentFile, "${dst.name}.tmp")
                    runCatching {
                        context.assets.open(assetRel).use { input ->
                            tmp.outputStream().use { output -> input.copyTo(output) }
                        }
                        if (!tmp.renameTo(dst)) {
                            tmp.copyTo(dst, overwrite = true)
                            tmp.delete()
                        }
                    }.onFailure {
                        runCatching { tmp.delete() }
                    }
                    return
                }
                for (child in children) {
                    walk("$assetRel/$child")
                }
            }
            walk("bios")
        }
    }

    private const val FDS_BIOS_VERIFIED_CRC32 = "5e607dcf"
    private const val FDS_BIOS_VERIFIED_SHA256 = "99c18490ed9002d9c6d999b9d8d15be5c051bdfa7cc7e73318053c9a994b0178"

    fun getFdsBiosStatus(context: Context): FdsBiosStatus {
        val systemDir = bundledBiosDir(context)
        val userOverride = File(systemDir, "disksys_user.rom")
        val activeFile = File(systemDir, "disksys.rom")
        if (!activeFile.isFile || activeFile.length() == 0L) {
            ensureBundledBiosExtracted(context)
        }
        val source = when {
            userOverride.isFile && userOverride.length() > 0L -> "USER_OVERRIDE"
            activeFile.isFile && activeFile.length() > 0L -> "BUILT_IN"
            else -> "MISSING"
        }
        if (source == "MISSING" || !activeFile.isFile) {
            return FdsBiosStatus(
                source = "MISSING",
                path = activeFile.absolutePath,
                sizeBytes = 0L,
                crc32Hex = "",
                sha256Hex = "",
                isVerified = false,
            )
        }
        val bytes = runCatching { activeFile.readBytes() }.getOrNull() ?: ByteArray(0)
        if (bytes.isEmpty()) {
            return FdsBiosStatus(
                source = "MISSING",
                path = activeFile.absolutePath,
                sizeBytes = 0L,
                crc32Hex = "",
                sha256Hex = "",
                isVerified = false,
            )
        }
        val sizeBytes = bytes.size.toLong()
        val crc = CRC32().apply { update(bytes) }.value
        val crc32Hex = String.format(Locale.US, "%08x", crc)
        val sha256Bytes = MessageDigest.getInstance("SHA-256").digest(bytes)
        val sha256Hex = sha256Bytes.joinToString("") { String.format(Locale.US, "%02x", it.toInt() and 0xFF) }
        val isVerified = sizeBytes == FDS_BIOS_SIZE_BYTES && (
            crc32Hex.equals(FDS_BIOS_VERIFIED_CRC32, ignoreCase = true) ||
                sha256Hex.equals(FDS_BIOS_VERIFIED_SHA256, ignoreCase = true)
            )
        return FdsBiosStatus(
            source = source,
            path = activeFile.absolutePath,
            sizeBytes = sizeBytes,
            crc32Hex = crc32Hex,
            sha256Hex = sha256Hex,
            isVerified = isVerified,
        )
    }

    fun importCustomFdsBios(context: Context, uri: Uri): Result<FdsBiosStatus> = runCatching {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Unable to read FDS BIOS file")
        if (bytes.size.toLong() != FDS_BIOS_SIZE_BYTES) {
            throw IllegalArgumentException("Invalid FDS BIOS size: ${bytes.size} bytes (expected 8192)")
        }
        val systemDir = bundledBiosDir(context)
        val userOverride = File(systemDir, "disksys_user.rom")
        val activeFile = File(systemDir, "disksys.rom")
        synchronized(biosExtractLock) {
            NesStorageHelper.writeBytesAtomically(userOverride, bytes)
            NesStorageHelper.writeBytesAtomically(activeFile, bytes)
        }
        if (NesPrefs.isInitialized()) {
            NesPrefs.updateCoreConfig { it.copy(biosFdsPath = activeFile.absolutePath) }
        }
        getFdsBiosStatus(context)
    }

    fun resetFdsBiosToBuiltIn(context: Context): FdsBiosStatus {
        val systemDir = bundledBiosDir(context)
        val userOverride = File(systemDir, "disksys_user.rom")
        val activeFile = File(systemDir, "disksys.rom")
        synchronized(biosExtractLock) {
            if (userOverride.exists()) {
                runCatching { userOverride.delete() }
            }
            val builtInBytes = runCatching {
                context.assets.open("bios/disksys.rom").use { it.readBytes() }
            }.getOrNull()
            if (builtInBytes != null && builtInBytes.isNotEmpty()) {
                NesStorageHelper.writeBytesAtomically(activeFile, builtInBytes)
            } else if (activeFile.exists()) {
                runCatching { activeFile.delete() }
            }
        }
        if (NesPrefs.isInitialized()) {
            NesPrefs.updateCoreConfig { it.copy(biosFdsPath = if (activeFile.isFile) activeFile.absolutePath else "") }
        }
        return getFdsBiosStatus(context)
    }

}
