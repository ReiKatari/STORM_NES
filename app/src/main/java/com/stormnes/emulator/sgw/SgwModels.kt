package com.stormnes.emulator.sgw

import android.net.Uri
import com.stormnes.emulator.model.ConsoleSystem
import com.stormnes.emulator.model.RomEntry
import kotlinx.serialization.Serializable
import ru.stormgames.nes.NativeCore

enum class SgwPlatform(val platformId: Int, val label: String) {
    NES(170, "Nintendo Entertainment System"),
    FAMICOM(171, "Nintendo Family Computer"),
    FDS(172, "Nintendo Famicom Disk System"),
    DENDY(173, "Steepler Dendy"),
    VS_SYSTEM(174, "Nintendo Vs. System"),
    PLAYCHOICE10(175, "Nintendo PlayChoice-10"),
    NESMAKER(176, "NESmaker");

    fun toConsoleSystem(): ConsoleSystem = when (this) {
        NES -> ConsoleSystem.NES
        FAMICOM -> ConsoleSystem.FAMICOM
        FDS -> ConsoleSystem.FDS
        DENDY -> ConsoleSystem.DENDY
        VS_SYSTEM -> ConsoleSystem.VS_SYSTEM
        PLAYCHOICE10 -> ConsoleSystem.PLAYCHOICE10
        NESMAKER -> ConsoleSystem.NESMAKER
    }

    companion object {
        fun fromPlatformId(id: Int): SgwPlatform? = entries.firstOrNull { it.platformId == id }

        fun fromConsoleSystem(system: ConsoleSystem): SgwPlatform = when (system) {
            ConsoleSystem.NES -> NES
            ConsoleSystem.FAMICOM -> FAMICOM
            ConsoleSystem.FDS -> FDS
            ConsoleSystem.DENDY -> DENDY
            ConsoleSystem.VS_SYSTEM -> VS_SYSTEM
            ConsoleSystem.PLAYCHOICE10 -> PLAYCHOICE10
            ConsoleSystem.NESMAKER -> NESMAKER
        }

        fun fromNativePlatform(platform: Int): SgwPlatform = when (platform) {
            NativeCore.PLATFORM_FAMICOM -> FAMICOM
            NativeCore.PLATFORM_FDS -> FDS
            NativeCore.PLATFORM_DENDY -> DENDY
            NativeCore.PLATFORM_VS_SYSTEM -> VS_SYSTEM
            NativeCore.PLATFORM_PLAYCHOICE10 -> PLAYCHOICE10
            NativeCore.PLATFORM_NESMAKER -> NESMAKER
            else -> NES
        }
    }
}

enum class SgwSourceKind {
    MAIN_CATALOG,
    TRANSLATION,
}

enum class SgwEntryStatus {
    NOT_INSTALLED,
    INSTALLED,
    UPDATE_AVAILABLE,
}

data class SgwTranslationRelease(
    val id: Int,
    val gameId: Int,
    val version: String,
    val translatorTeam: String,
    val notes: String,
    val fileUrl: String,
    val fileSizeBytes: Long,
    val updatedAt: String,
    val translationType: String? = null,
    val progress: Int? = null,
    val fileName: String? = null,
)

data class SgwGameEntry(
    val id: Int,
    val title: String,
    val normalizedTitle: String,
    val platform: SgwPlatform,
    val version: String,
    val releaseYear: Int?,
    val fileSizeBytes: Long,
    val coverUrl: String?,
    val downloadUrl: String,
    val fallbackDownloadUrl: String?,
    val sourceKind: SgwSourceKind,
    val hasTranslation: Boolean = false,
    val translatorTeam: String? = null,
    val translationReleaseId: Int? = null,
    val isStormTeam: Boolean = false,
    val regions: List<String> = emptyList(),
    val codeName: String? = null,
    val serialId: String? = null,
    val translationVersion: String? = null,
    val translationType: String? = null,
    val translationProgress: Int? = null,
    val translationNotes: String? = null,
    val fallbackDownloadUrls: List<String> = emptyList(),
    val md5: String? = null,
    val crc: String? = null,
    val fileName: String? = null,
    val gameVersion: String? = null,
) {
    val entryKey: String
        get() = "${platform.name}_${sourceKind.name}_${id}_${translationReleaseId ?: 0}"
}

data class SgwUpdateCandidate(
    val localRom: RomEntry,
    val localVersion: String?,
    val remoteEntry: SgwGameEntry,
    val updateReason: SgwUpdateReason,
)

enum class SgwUpdateReason {
    NEWER_VERSION,
    RUSSIAN_TRANSLATION_AVAILABLE,
    TRANSLATION_UPDATE,
}

data class SgwCatalogSnapshot(
    val nesGames: List<SgwGameEntry> = emptyList(),
    val famicomGames: List<SgwGameEntry> = emptyList(),
    val fdsGames: List<SgwGameEntry> = emptyList(),
    val dendyGames: List<SgwGameEntry> = emptyList(),
    val vsSystemGames: List<SgwGameEntry> = emptyList(),
    val playChoice10Games: List<SgwGameEntry> = emptyList(),
    val nesmakerGames: List<SgwGameEntry> = emptyList(),
    val translations: List<SgwGameEntry> = emptyList(),
    val updates: List<SgwUpdateCandidate> = emptyList(),
    val fetchedAtEpochMs: Long = 0L,
    val errorMessage: String? = null,
) {
    val allMainGames: List<SgwGameEntry>
        get() = nesGames + famicomGames + fdsGames + dendyGames + vsSystemGames + playChoice10Games + nesmakerGames
}

data class SgwDownloadProgress(
    val entryId: Int,
    val title: String,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val statusText: String,
    val isCompleted: Boolean = false,
    val isError: Boolean = false,
)

data class SgwReplaceResult(
    val success: Boolean,
    val newRomUri: Uri? = null,
    val newFileName: String? = null,
    val migratedSavesCount: Int = 0,
    val migratedStatesCount: Int = 0,
    val errorMessage: String? = null,
    val httpStatusCode: Int? = null,
)

@Serializable
data class SgwInstalledMeta(
    val uriString: String = "",
    val gameId: Int = 0,
    val releaseId: Int = 0,
    val platform: SgwPlatform? = null,
    val version: String = "",
    val translationVersion: String? = null,
    val internalBuild: Int = 0,
    val md5: String? = null,
    val crc32: String? = null,
    val isRussian: Boolean = false,
    val isTranslated: Boolean = false,
    val isStormTeam: Boolean = false,
    val translatorTeam: String? = null,
    val fileName: String = "",
    val regions: List<String> = emptyList(),
    val installedAtEpochMs: Long = 0L,
)
