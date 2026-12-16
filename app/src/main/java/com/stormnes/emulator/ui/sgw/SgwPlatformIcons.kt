package com.stormnes.emulator.ui.sgw

import androidx.annotation.DrawableRes
import com.stormnes.emulator.R
import com.stormnes.emulator.sgw.SgwPlatform
import java.util.Locale

internal object SgwPlatformIcons {
    fun iconNameForPlatform(platform: SgwPlatform?): String = when (platform) {
        null -> "ic_plat_all"
        SgwPlatform.NES -> "ic_plat_nes"
        SgwPlatform.FAMICOM -> "ic_plat_famicom"
        SgwPlatform.FDS -> "ic_plat_fds"
        SgwPlatform.DENDY -> "ic_plat_dendy"
        SgwPlatform.VS_SYSTEM -> "ic_plat_vs_system"
        SgwPlatform.PLAYCHOICE10 -> "ic_plat_playchoice10"
        SgwPlatform.NESMAKER -> "ic_plat_nesmaker"
    }

    @DrawableRes
    fun iconResForPlatform(platform: SgwPlatform?): Int = when (platform) {
        null -> R.drawable.ic_plat_all
        SgwPlatform.NES -> R.drawable.ic_plat_nes
        SgwPlatform.FAMICOM -> R.drawable.ic_plat_famicom
        SgwPlatform.FDS -> R.drawable.ic_plat_fds
        SgwPlatform.DENDY -> R.drawable.ic_plat_dendy
        SgwPlatform.VS_SYSTEM -> R.drawable.ic_plat_vs_system
        SgwPlatform.PLAYCHOICE10 -> R.drawable.ic_plat_playchoice10
        SgwPlatform.NESMAKER -> R.drawable.ic_plat_nesmaker
    }

    @DrawableRes
    fun iconResForTab(tab: SgwStoreTab): Int? = when (tab) {
        SgwStoreTab.ALL -> R.drawable.ic_plat_all
        SgwStoreTab.NES -> R.drawable.ic_plat_nes
        SgwStoreTab.FAMICOM -> R.drawable.ic_plat_famicom
        SgwStoreTab.FDS -> R.drawable.ic_plat_fds
        SgwStoreTab.DENDY -> R.drawable.ic_plat_dendy
        SgwStoreTab.VS_SYSTEM -> R.drawable.ic_plat_vs_system
        SgwStoreTab.PLAYCHOICE10 -> R.drawable.ic_plat_playchoice10
        SgwStoreTab.NESMAKER -> R.drawable.ic_plat_nesmaker
        SgwStoreTab.TRANSLATIONS -> R.drawable.ic_cat_translations
        SgwStoreTab.UPDATES -> null
    }

    fun iconNameForRegion(code: String?): String = when (code?.trim()?.uppercase(Locale.ROOT)) {
        null, "", "ALL" -> "ic_reg_all"
        "US", "USA" -> "ic_reg_usa"
        "EU", "EUR", "EUROPE" -> "ic_reg_eur"
        "JP", "JPN", "JAPAN" -> "ic_reg_jpn"
        "WW", "WORLD", "WLD" -> "ic_reg_ww"
        "BR", "BRA", "BRAZIL" -> "ic_reg_bra"
        "KR", "KOR", "KOREA" -> "ic_reg_kor"
        else -> "ic_reg_ww"
    }

    @DrawableRes
    fun iconResForRegion(code: String?): Int = when (code?.trim()?.uppercase(Locale.ROOT)) {
        null, "", "ALL" -> R.drawable.ic_reg_all
        "US", "USA" -> R.drawable.ic_reg_usa
        "EU", "EUR", "EUROPE" -> R.drawable.ic_reg_eur
        "JP", "JPN", "JAPAN" -> R.drawable.ic_reg_jpn
        "WW", "WORLD", "WLD" -> R.drawable.ic_reg_ww
        "BR", "BRA", "BRAZIL" -> R.drawable.ic_reg_bra
        "KR", "KOR", "KOREA" -> R.drawable.ic_reg_kor
        else -> R.drawable.ic_reg_ww
    }

    @DrawableRes
    fun iconResForSourceFilter(filter: SgwStatusFilter): Int = when (filter) {
        SgwStatusFilter.ALL -> R.drawable.ic_src_all
        SgwStatusFilter.STORM_TEAM -> R.drawable.ic_src_storm_team
        SgwStatusFilter.TRANSLATIONS -> R.drawable.ic_cat_translations
        SgwStatusFilter.INSTALLED -> R.drawable.ic_src_installed
        is SgwStatusFilter.TEAM -> {
            if (filter.name.contains("STORM", ignoreCase = true)) {
                R.drawable.ic_src_storm_team
            } else {
                R.drawable.ic_src_other_team
            }
        }
    }
}
