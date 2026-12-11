using System;
using System.Collections.Generic;
using System.IO;

namespace StormNes.Core.Configuration;

public static class ArcadeTitleResolver
{
    private static readonly Dictionary<string, string> s_titles = new(StringComparer.OrdinalIgnoreCase)
    {
        ["bnglngby"] = "Vs. Raid on Bungeling Bay",
        ["btlecity"] = "Vs. Battle City",
        ["cluclu"] = "Vs. Clu Clu Land",
        ["cstlevna"] = "Vs. Castlevania",
        ["drmario"] = "Vs. Dr. Mario",
        ["duckhunt"] = "Vs. Duck Hunt",
        ["excitebk"] = "Vs. Excitebike",
        ["goonies"] = "Vs. The Goonies",
        ["hogalley"] = "Vs. Hogan's Alley",
        ["iceclimb"] = "Vs. Ice Climber",
        ["machridr"] = "Vs. Mach Rider",
        ["mightybj"] = "Vs. Mighty Bomb Jack",
        ["pc_1942"] = "1942 (PlayChoice-10)",
        ["pc_bball"] = "Baseball (PlayChoice-10)",
        ["pc_bfght"] = "Balloon Fight (PlayChoice-10)",
        ["pc_bstar"] = "Baseball Stars (PlayChoice-10)",
        ["pc_cntra"] = "Contra (PlayChoice-10)",
        ["pc_cshwk"] = "Captain Skyhawk (PlayChoice-10)",
        ["pc_cvnia"] = "Castlevania (PlayChoice-10)",
        ["pc_dbldr"] = "Double Dragon (PlayChoice-10)",
        ["pc_ddrgn"] = "Double Dribble (PlayChoice-10)",
        ["pc_drmro"] = "Dr. Mario (PlayChoice-10)",
        ["pc_duckh"] = "Duck Hunt (PlayChoice-10)",
        ["pc_ebike"] = "Excitebike (PlayChoice-10)",
        ["pc_ftqst"] = "Fester's Quest (PlayChoice-10)",
        ["pc_gntlt"] = "Gauntlet (PlayChoice-10)",
        ["pc_golf"] = "Golf (PlayChoice-10)",
        ["pc_goons"] = "The Goonies (PlayChoice-10)",
        ["pc_grdus"] = "Gradius (PlayChoice-10)",
        ["pc_hgaly"] = "Hogan's Alley (PlayChoice-10)",
        ["pc_kngfu"] = "Kung Fu (PlayChoice-10)",
        ["pc_mario"] = "Mario Bros. (PlayChoice-10)",
        ["pc_miket"] = "Mike Tyson's Punch-Out!! (PlayChoice-10)",
        ["pc_mman3"] = "Mega Man 3 (PlayChoice-10)",
        ["pc_moglf"] = "Mario's Open Golf (PlayChoice-10)",
        ["pc_mtoid"] = "Metroid (PlayChoice-10)",
        ["pc_ngai2"] = "Ninja Gaiden II (PlayChoice-10)",
        ["pc_ngai3"] = "Ninja Gaiden III (PlayChoice-10)",
        ["pc_ngaid"] = "Ninja Gaiden (PlayChoice-10)",
        ["pc_pinbt"] = "Pin-Bot (PlayChoice-10)",
        ["pc_pwbld"] = "Power Blade (PlayChoice-10)",
        ["pc_pwrst"] = "Pro Wrestling (PlayChoice-10)",
        ["pc_radr2"] = "Rad Racer II (PlayChoice-10)",
        ["pc_radrc"] = "Rad Racer (PlayChoice-10)",
        ["pc_rcpam"] = "R.C. Pro-Am (PlayChoice-10)",
        ["pc_rkats"] = "Rockin' Kats (PlayChoice-10)",
        ["pc_rnatk"] = "Rush'n Attack (PlayChoice-10)",
        ["pc_rrngr"] = "Chip 'n Dale: Rescue Rangers (PlayChoice-10)",
        ["pc_rygar"] = "Rygar (PlayChoice-10)",
        ["pc_sjetm"] = "Solar Jetman (PlayChoice-10)",
        ["pc_smb"] = "Super Mario Bros. (PlayChoice-10)",
        ["pc_smb2"] = "Super Mario Bros. 2 (PlayChoice-10)",
        ["pc_smb3"] = "Super Mario Bros. 3 (PlayChoice-10)",
        ["pc_suprc"] = "Super C (PlayChoice-10)",
        ["pc_tbowl"] = "Tecmo Bowl (PlayChoice-10)",
        ["pc_tenis"] = "Tennis (PlayChoice-10)",
        ["pc_tkfld"] = "Track & Field (PlayChoice-10)",
        ["pc_tmnt"] = "Teenage Mutant Ninja Turtles (PlayChoice-10)",
        ["pc_tmnt2"] = "Teenage Mutant Ninja Turtles II (PlayChoice-10)",
        ["pc_trjan"] = "Trojan (PlayChoice-10)",
        ["pc_vball"] = "Volleyball (PlayChoice-10)",
        ["pc_wcup"] = "Nintendo World Cup (PlayChoice-10)",
        ["pc_wgnmn"] = "Wild Gunman (PlayChoice-10)",
        ["pc_ynoid"] = "Yo! Noid (PlayChoice-10)",
        ["pinball"] = "Vs. Pinball",
        ["platoon"] = "Vs. Platoon",
        ["rbibb"] = "Vs. Atari R.B.I. Baseball",
        ["slalom"] = "Vs. Slalom",
        ["smgolf"] = "Vs. Stroke & Match Golf",
        ["smgolfj"] = "Vs. Stroke & Match Golf",
        ["starlstr"] = "Vs. Star Luster",
        ["suprmrio"] = "Vs. Super Mario Bros.",
        ["suprskyk"] = "Vs. Super Sky Kid",
        ["suprxevi"] = "Vs. Super Xevious",
        ["tennis"] = "Vs. Tennis",
        ["tkoboxng"] = "Vs. TKO Boxing",
        ["topgun"] = "Vs. Top Gun",
        ["vsgradus"] = "Vs. Gradius",
        ["vsgshoe"] = "Vs. Gumshoe",
        ["vssmb"] = "Vs. Super Mario Bros.",
    };

    public static string? ResolveOrNull(string? fileNameOrStem)
    {
        if (string.IsNullOrWhiteSpace(fileNameOrStem)) return null;
        string stem = Path.GetFileNameWithoutExtension(fileNameOrStem).Trim();
        if (stem.Length == 0) return null;
        if (s_titles.TryGetValue(stem, out string? exact)) return exact;
        int cut = stem.IndexOfAny(['(', '[']);
        if (cut > 0)
        {
            string baseStem = stem[..cut].Trim();
            if (baseStem.Length > 0 && s_titles.TryGetValue(baseStem, out string? mapped)) return mapped;
        }
        return null;
    }
}
