package com.stormnes.emulator.model

import java.util.Locale

object ArcadeTitleResolver {
    private val SHORTNAME_TO_TITLE: Map<String, String> = mapOf(
        "bnglngby" to "Vs. Raid on Bungeling Bay",
        "btlecity" to "Vs. Battle City",
        "cluclu" to "Vs. Clu Clu Land",
        "cstlevna" to "Vs. Castlevania",
        "drmario" to "Vs. Dr. Mario",
        "duckhunt" to "Vs. Duck Hunt",
        "excitebk" to "Vs. Excitebike",
        "goonies" to "Vs. The Goonies",
        "hogalley" to "Vs. Hogan's Alley",
        "iceclimb" to "Vs. Ice Climber",
        "machridr" to "Vs. Mach Rider",
        "mightybj" to "Vs. Mighty Bomb Jack",
        "pc_1942" to "1942 (PlayChoice-10)",
        "pc_bball" to "Baseball (PlayChoice-10)",
        "pc_bfght" to "Balloon Fight (PlayChoice-10)",
        "pc_bstar" to "Baseball Stars (PlayChoice-10)",
        "pc_cntra" to "Contra (PlayChoice-10)",
        "pc_cshwk" to "Captain Skyhawk (PlayChoice-10)",
        "pc_cvnia" to "Castlevania (PlayChoice-10)",
        "pc_dbldr" to "Double Dragon (PlayChoice-10)",
        "pc_ddrgn" to "Double Dribble (PlayChoice-10)",
        "pc_drmro" to "Dr. Mario (PlayChoice-10)",
        "pc_duckh" to "Duck Hunt (PlayChoice-10)",
        "pc_ebike" to "Excitebike (PlayChoice-10)",
        "pc_ftqst" to "Fester's Quest (PlayChoice-10)",
        "pc_gntlt" to "Gauntlet (PlayChoice-10)",
        "pc_golf" to "Golf (PlayChoice-10)",
        "pc_goons" to "The Goonies (PlayChoice-10)",
        "pc_grdus" to "Gradius (PlayChoice-10)",
        "pc_hgaly" to "Hogan's Alley (PlayChoice-10)",
        "pc_kngfu" to "Kung Fu (PlayChoice-10)",
        "pc_mario" to "Mario Bros. (PlayChoice-10)",
        "pc_miket" to "Mike Tyson's Punch-Out!! (PlayChoice-10)",
        "pc_mman3" to "Mega Man 3 (PlayChoice-10)",
        "pc_moglf" to "Mario's Open Golf (PlayChoice-10)",
        "pc_mtoid" to "Metroid (PlayChoice-10)",
        "pc_ngai2" to "Ninja Gaiden II (PlayChoice-10)",
        "pc_ngai3" to "Ninja Gaiden III (PlayChoice-10)",
        "pc_ngaid" to "Ninja Gaiden (PlayChoice-10)",
        "pc_pinbt" to "Pin-Bot (PlayChoice-10)",
        "pc_pwbld" to "Power Blade (PlayChoice-10)",
        "pc_pwrst" to "Pro Wrestling (PlayChoice-10)",
        "pc_radr2" to "Rad Racer II (PlayChoice-10)",
        "pc_radrc" to "Rad Racer (PlayChoice-10)",
        "pc_rcpam" to "R.C. Pro-Am (PlayChoice-10)",
        "pc_rkats" to "Rockin' Kats (PlayChoice-10)",
        "pc_rnatk" to "Rush'n Attack (PlayChoice-10)",
        "pc_rrngr" to "Chip 'n Dale: Rescue Rangers (PlayChoice-10)",
        "pc_rygar" to "Rygar (PlayChoice-10)",
        "pc_sjetm" to "Solar Jetman (PlayChoice-10)",
        "pc_smb" to "Super Mario Bros. (PlayChoice-10)",
        "pc_smb2" to "Super Mario Bros. 2 (PlayChoice-10)",
        "pc_smb3" to "Super Mario Bros. 3 (PlayChoice-10)",
        "pc_suprc" to "Super C (PlayChoice-10)",
        "pc_tbowl" to "Tecmo Bowl (PlayChoice-10)",
        "pc_tenis" to "Tennis (PlayChoice-10)",
        "pc_tkfld" to "Track & Field (PlayChoice-10)",
        "pc_tmnt" to "Teenage Mutant Ninja Turtles (PlayChoice-10)",
        "pc_tmnt2" to "Teenage Mutant Ninja Turtles II (PlayChoice-10)",
        "pc_trjan" to "Trojan (PlayChoice-10)",
        "pc_vball" to "Volleyball (PlayChoice-10)",
        "pc_wcup" to "Nintendo World Cup (PlayChoice-10)",
        "pc_wgnmn" to "Wild Gunman (PlayChoice-10)",
        "pc_ynoid" to "Yo! Noid (PlayChoice-10)",
        "pinball" to "Vs. Pinball",
        "platoon" to "Vs. Platoon",
        "rbibb" to "Vs. Atari R.B.I. Baseball",
        "slalom" to "Vs. Slalom",
        "smgolf" to "Vs. Stroke & Match Golf",
        "smgolfj" to "Vs. Stroke & Match Golf",
        "starlstr" to "Vs. Star Luster",
        "suprmrio" to "Vs. Super Mario Bros.",
        "suprskyk" to "Vs. Super Sky Kid",
        "suprxevi" to "Vs. Super Xevious",
        "tennis" to "Vs. Tennis",
        "tkoboxng" to "Vs. TKO Boxing",
        "topgun" to "Vs. Top Gun",
        "vsgradus" to "Vs. Gradius",
        "vsgshoe" to "Vs. Gumshoe",
        "vssmb" to "Vs. Super Mario Bros.",
    )

    fun resolveOrNull(fileNameOrStem: String): String? {
        val stem = fileNameOrStem.substringAfterLast('/').substringAfterLast('\\').substringBeforeLast('.').trim()
        if (stem.isBlank()) return null
        val low = stem.lowercase(Locale.ROOT)
        SHORTNAME_TO_TITLE[low]?.let { return it }
        val beforeTag = low.substringBefore('(').substringBefore('[').trim()
        if (beforeTag.isNotEmpty()) {
            SHORTNAME_TO_TITLE[beforeTag]?.let { return it }
        }
        return null
    }
}
