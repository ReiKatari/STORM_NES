// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Media.Imaging;
using Avalonia.Platform;
using SkiaSharp;
using StormNes.Core.Configuration;
using StormNes.Core.Localization;
using StormNes.Core.Native;
using StormNes.UI.Common;

namespace StormNes.UI.Views.Emulation;

public enum HardwareShellForm
{
    NesFrontLoader = 0,
    NesTopLoader = 1,
    Famicom = 2,
    FdsDrive = 3,
    Dendy = 4,
    VsArcade = 5,
    PlayChoice10 = 6,
    NesmakerDev = 7,
    Aurora = 8,
}

public sealed record ConsoleSkinPalette(
    string DisplayName,
    SKColor BodyTop,
    SKColor BodyBottom,
    SKColor BezelOuter,
    SKColor BezelInner,
    SKColor AccentColor,
    SKColor SecondaryTrim,
    SKColor TextColor,
    SKColor PowerLedColor,
    HardwareShellForm Form,
    bool IsTranslucent,
    bool IsMetallic,
    string BrandTitle
)
{
    public bool IsArcade => Form is HardwareShellForm.VsArcade or HardwareShellForm.PlayChoice10;
    public bool IsNeon => Form == HardwareShellForm.Aurora;
}

/// <summary>
/// SkiaSharp photorealistic 3D console chassis renderer for all 7 NES/Famicom/FDS/Dendy/Arcade/NESmaker platforms
/// (10 unique skins + None per platform = 70 total skins).
/// </summary>
public static class NesConsoleSkinRenderer
{
    public static ConsoleSkinPalette GetNesPalette(NesConsoleSkin skin) => skin switch
    {
        NesConsoleSkin.FrontLoader => new("NES-001 Front Loader", SKColor.Parse("#D6D3CC"), SKColor.Parse("#A7A39A"), SKColor.Parse("#4B5563"), SKColor.Parse("#1F2329"), SKColor.Parse("#DC2626"), SKColor.Parse("#1F2937"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#EF4444"), HardwareShellForm.NesFrontLoader, false, false, "NINTENDO NES"),
        NesConsoleSkin.TopLoader => new("NES-101 Top Loader", SKColor.Parse("#E2E0DA"), SKColor.Parse("#B5B2AA"), SKColor.Parse("#64748B"), SKColor.Parse("#262930"), SKColor.Parse("#DC2626"), SKColor.Parse("#374151"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#EF4444"), HardwareShellForm.NesTopLoader, false, false, "NES TOP LOADER"),
        NesConsoleSkin.ActionSet => new("NES Action Set", SKColor.Parse("#CFCBC4"), SKColor.Parse("#9A958C"), SKColor.Parse("#DC2626"), SKColor.Parse("#191C22"), SKColor.Parse("#EA580C"), SKColor.Parse("#334155"), SKColor.Parse("#FEF2F2"), SKColor.Parse("#EF4444"), HardwareShellForm.NesFrontLoader, false, false, "NES ACTION SET"),
        NesConsoleSkin.ChallengeSet => new("NES Challenge Set", SKColor.Parse("#D8D4CD"), SKColor.Parse("#9E998E"), SKColor.Parse("#374151"), SKColor.Parse("#181A1F"), SKColor.Parse("#E11D48"), SKColor.Parse("#1E293B"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#EF4444"), HardwareShellForm.NesFrontLoader, false, false, "CHALLENGE SET"),
        NesConsoleSkin.ZapperOrange => new("Zapper Orange Shell", SKColor.Parse("#FB923C"), SKColor.Parse("#C2410C"), SKColor.Parse("#475569"), SKColor.Parse("#1E2028"), SKColor.Parse("#FDBA74"), SKColor.Parse("#9A3412"), SKColor.Parse("#FFF7ED"), SKColor.Parse("#F97316"), HardwareShellForm.NesTopLoader, false, false, "ZAPPER EDITION"),
        NesConsoleSkin.MatteBlack => new("NES Matte Black", SKColor.Parse("#2B2E36"), SKColor.Parse("#14161B"), SKColor.Parse("#4B5563"), SKColor.Parse("#0E1014"), SKColor.Parse("#EF4444"), SKColor.Parse("#1F2937"), SKColor.Parse("#F1F5F9"), SKColor.Parse("#EF4444"), HardwareShellForm.NesFrontLoader, false, false, "NES STEALTH"),
        NesConsoleSkin.GoldEdition => new("NES Gold Cart Edition", SKColor.Parse("#F6D365"), SKColor.Parse("#A67C1E"), SKColor.Parse("#78350F"), SKColor.Parse("#1B150B"), SKColor.Parse("#FEF08A"), SKColor.Parse("#92400E"), SKColor.Parse("#FEF9C3"), SKColor.Parse("#22C55E"), HardwareShellForm.NesFrontLoader, false, true, "NES GOLD EDITION"),
        NesConsoleSkin.TransparentCrystal => new("NES Crystal (PCB)", SKColor.Parse("#C5D5E4"), SKColor.Parse("#7C97B2"), SKColor.Parse("#64748B"), SKColor.Parse("#1C2430"), SKColor.Parse("#38BDF8"), SKColor.Parse("#334155"), SKColor.Parse("#F0F9FF"), SKColor.Parse("#38BDF8"), HardwareShellForm.NesFrontLoader, true, false, "NES CRYSTAL"),
        NesConsoleSkin.StormAurora => new("STORM AURORA NES", SKColor.Parse("#0E1526"), SKColor.Parse("#050810"), SKColor.Parse("#00E5FF"), SKColor.Parse("#070A12"), SKColor.Parse("#00E5FF"), SKColor.Parse("#DC2626"), SKColor.Parse("#E0F2FE"), SKColor.Parse("#00E5FF"), HardwareShellForm.Aurora, false, false, "STORM NES AURORA"),
        NesConsoleSkin.StormStyle => new("STORM STYLE NES", SKColor.Parse("#1C0F18"), SKColor.Parse("#0B0509"), SKColor.Parse("#EF4444"), SKColor.Parse("#12080D"), SKColor.Parse("#F43F5E"), SKColor.Parse("#F59E0B"), SKColor.Parse("#FFE4E6"), SKColor.Parse("#F43F5E"), HardwareShellForm.Aurora, false, true, "STORM STYLE NES"),
        _ => new("None", SKColors.Transparent, SKColors.Transparent, SKColor.Parse("#11131A"), SKColor.Parse("#11131A"), SKColor.Parse("#DC2626"), SKColor.Parse("#DC2626"), SKColors.White, SKColor.Parse("#EF4444"), HardwareShellForm.NesFrontLoader, false, false, "NINTENDO NES"),
    };

    public static ConsoleSkinPalette GetFamicomPalette(FamicomConsoleSkin skin) => skin switch
    {
        FamicomConsoleSkin.Hvc001 => new("Famicom HVC-001", SKColor.Parse("#F2ECE1"), SKColor.Parse("#D5CCB8"), SKColor.Parse("#991B1B"), SKColor.Parse("#3E0D14"), SKColor.Parse("#D4AF37"), SKColor.Parse("#B91C1C"), SKColor.Parse("#FEF3C7"), SKColor.Parse("#EF4444"), HardwareShellForm.Famicom, false, false, "FAMILY COMPUTER"),
        FamicomConsoleSkin.AvHvc101 => new("AV Famicom HVC-101", SKColor.Parse("#DEDCD6"), SKColor.Parse("#ABA89F"), SKColor.Parse("#475569"), SKColor.Parse("#1F232B"), SKColor.Parse("#991B1B"), SKColor.Parse("#334155"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#22C55E"), HardwareShellForm.Famicom, false, false, "AV FAMICOM"),
        FamicomConsoleSkin.TwinRed => new("Twin Famicom Red", SKColor.Parse("#DC2626"), SKColor.Parse("#7F1D1D"), SKColor.Parse("#1E1E24"), SKColor.Parse("#111115"), SKColor.Parse("#FCA5A5"), SKColor.Parse("#450A0A"), SKColor.Parse("#FEF2F2"), SKColor.Parse("#22C55E"), HardwareShellForm.Famicom, false, false, "TWIN FAMICOM"),
        FamicomConsoleSkin.TwinBlack => new("Twin Famicom Black", SKColor.Parse("#27272A"), SKColor.Parse("#111114"), SKColor.Parse("#16A34A"), SKColor.Parse("#121316"), SKColor.Parse("#22C55E"), SKColor.Parse("#DC2626"), SKColor.Parse("#F4F4F5"), SKColor.Parse("#22C55E"), HardwareShellForm.Famicom, false, false, "TWIN FAMICOM"),
        FamicomConsoleSkin.SharpC1 => new("Sharp C1 CRT TV", SKColor.Parse("#B91C1C"), SKColor.Parse("#691014"), SKColor.Parse("#334155"), SKColor.Parse("#131720"), SKColor.Parse("#F59E0B"), SKColor.Parse("#450A0A"), SKColor.Parse("#FEF3C7"), SKColor.Parse("#22C55E"), HardwareShellForm.Famicom, false, false, "FAMICOM C1"),
        FamicomConsoleSkin.Titler => new("Famicom Titler", SKColor.Parse("#374151"), SKColor.Parse("#181C24"), SKColor.Parse("#64748B"), SKColor.Parse("#101319"), SKColor.Parse("#38BDF8"), SKColor.Parse("#DC2626"), SKColor.Parse("#E2E8F0"), SKColor.Parse("#38BDF8"), HardwareShellForm.Famicom, false, false, "FAMICOM TITLER"),
        FamicomConsoleSkin.GoldEdition => new("Famicom Gold Edition", SKColor.Parse("#F5D061"), SKColor.Parse("#A87915"), SKColor.Parse("#7F1D1D"), SKColor.Parse("#240A0A"), SKColor.Parse("#FEF08A"), SKColor.Parse("#991B1B"), SKColor.Parse("#FEF9C3"), SKColor.Parse("#22C55E"), HardwareShellForm.Famicom, false, true, "FAMICOM GOLD"),
        FamicomConsoleSkin.TransparentCrystal => new("Famicom Crystal (PCB)", SKColor.Parse("#FCA5A5"), SKColor.Parse("#991B1B"), SKColor.Parse("#94A3B8"), SKColor.Parse("#1F1316"), SKColor.Parse("#FDE68A"), SKColor.Parse("#B91C1C"), SKColor.Parse("#FFF1F2"), SKColor.Parse("#F59E0B"), HardwareShellForm.Famicom, true, false, "FAMICOM CRYSTAL"),
        FamicomConsoleSkin.StormAurora => new("STORM AURORA FC", SKColor.Parse("#1A0D18"), SKColor.Parse("#08040A"), SKColor.Parse("#F43F5E"), SKColor.Parse("#0E060B"), SKColor.Parse("#00E5FF"), SKColor.Parse("#F43F5E"), SKColor.Parse("#FFE4E6"), SKColor.Parse("#00E5FF"), HardwareShellForm.Aurora, false, false, "STORM FC AURORA"),
        FamicomConsoleSkin.StormStyle => new("STORM STYLE FC", SKColor.Parse("#18100A"), SKColor.Parse("#080503"), SKColor.Parse("#F59E0B"), SKColor.Parse("#100A06"), SKColor.Parse("#FBBF24"), SKColor.Parse("#DC2626"), SKColor.Parse("#FEF3C7"), SKColor.Parse("#FBBF24"), HardwareShellForm.Aurora, false, true, "STORM STYLE FC"),
        _ => new("None", SKColors.Transparent, SKColors.Transparent, SKColor.Parse("#11131A"), SKColor.Parse("#11131A"), SKColor.Parse("#B91C1C"), SKColor.Parse("#B91C1C"), SKColors.White, SKColor.Parse("#EF4444"), HardwareShellForm.Famicom, false, false, "FAMILY COMPUTER"),
    };

    public static ConsoleSkinPalette GetFdsPalette(FdsConsoleSkin skin) => skin switch
    {
        FdsConsoleSkin.RedTwin => new("FDS HVC-022 Red", SKColor.Parse("#C81E32"), SKColor.Parse("#7F121F"), SKColor.Parse("#F5ECE1"), SKColor.Parse("#271115"), SKColor.Parse("#FACC15"), SKColor.Parse("#450A0A"), SKColor.Parse("#FEF9C3"), SKColor.Parse("#EF4444"), HardwareShellForm.FdsDrive, false, false, "DISK SYSTEM"),
        FdsConsoleSkin.YellowDisk => new("FDS Yellow Disk Card", SKColor.Parse("#FACC15"), SKColor.Parse("#B45309"), SKColor.Parse("#991B1B"), SKColor.Parse("#24190A"), SKColor.Parse("#EF4444"), SKColor.Parse("#78350F"), SKColor.Parse("#FEF9C3"), SKColor.Parse("#22C55E"), HardwareShellForm.FdsDrive, false, false, "FDS DISK CARD"),
        FdsConsoleSkin.TwinAn500R => new("Twin AN-500R Red", SKColor.Parse("#B91C1C"), SKColor.Parse("#680F12"), SKColor.Parse("#334155"), SKColor.Parse("#181214"), SKColor.Parse("#F87171"), SKColor.Parse("#450A0A"), SKColor.Parse("#FEF2F2"), SKColor.Parse("#22C55E"), HardwareShellForm.FdsDrive, false, false, "TWIN AN-500R"),
        FdsConsoleSkin.TwinAn500B => new("Twin AN-500B Black", SKColor.Parse("#27272A"), SKColor.Parse("#111114"), SKColor.Parse("#DC2626"), SKColor.Parse("#111216"), SKColor.Parse("#EF4444"), SKColor.Parse("#3F3F46"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#22C55E"), HardwareShellForm.FdsDrive, false, false, "TWIN AN-500B"),
        FdsConsoleSkin.TwinAn505Bk => new("Twin AN-505-BK", SKColor.Parse("#1F2937"), SKColor.Parse("#0F172A"), SKColor.Parse("#22C55E"), SKColor.Parse("#0B1018"), SKColor.Parse("#4ADE80"), SKColor.Parse("#334155"), SKColor.Parse("#ECFDF5"), SKColor.Parse("#4ADE80"), HardwareShellForm.FdsDrive, false, false, "TWIN AN-505"),
        FdsConsoleSkin.DiskWriter => new("FDS Disk Writer Kiosk", SKColor.Parse("#F59E0B"), SKColor.Parse("#B45309"), SKColor.Parse("#2563EB"), SKColor.Parse("#1A1A22"), SKColor.Parse("#60A5FA"), SKColor.Parse("#78350F"), SKColor.Parse("#EFF6FF"), SKColor.Parse("#38BDF8"), HardwareShellForm.FdsDrive, false, false, "DISK WRITER"),
        FdsConsoleSkin.GoldEdition => new("FDS Disk Gold", SKColor.Parse("#ECC94B"), SKColor.Parse("#9A6B12"), SKColor.Parse("#7F1D1D"), SKColor.Parse("#19140B"), SKColor.Parse("#FEF08A"), SKColor.Parse("#78350F"), SKColor.Parse("#FEF9C3"), SKColor.Parse("#22C55E"), HardwareShellForm.FdsDrive, false, true, "FDS GOLD"),
        FdsConsoleSkin.TransparentCrystal => new("FDS Crystal Drive", SKColor.Parse("#FDE047"), SKColor.Parse("#A16207"), SKColor.Parse("#CBD5E1"), SKColor.Parse("#1C1A10"), SKColor.Parse("#FEF08A"), SKColor.Parse("#854D0E"), SKColor.Parse("#FEFCE8"), SKColor.Parse("#FACC15"), HardwareShellForm.FdsDrive, true, false, "FDS CRYSTAL"),
        FdsConsoleSkin.StormAurora => new("STORM AURORA FDS", SKColor.Parse("#140D26"), SKColor.Parse("#070412"), SKColor.Parse("#F59E0B"), SKColor.Parse("#0B0714"), SKColor.Parse("#FACC15"), SKColor.Parse("#EF4444"), SKColor.Parse("#FEF3C7"), SKColor.Parse("#FACC15"), HardwareShellForm.Aurora, false, false, "STORM FDS AURORA"),
        FdsConsoleSkin.StormStyle => new("STORM STYLE FDS", SKColor.Parse("#210C10"), SKColor.Parse("#0B0406"), SKColor.Parse("#EF4444"), SKColor.Parse("#12070A"), SKColor.Parse("#FACC15"), SKColor.Parse("#DC2626"), SKColor.Parse("#FEF2F2"), SKColor.Parse("#FACC15"), HardwareShellForm.Aurora, false, true, "STORM STYLE FDS"),
        _ => new("None", SKColors.Transparent, SKColors.Transparent, SKColor.Parse("#11131A"), SKColor.Parse("#11131A"), SKColor.Parse("#D97706"), SKColor.Parse("#D97706"), SKColors.White, SKColor.Parse("#EF4444"), HardwareShellForm.FdsDrive, false, false, "DISK SYSTEM"),
    };

    public static ConsoleSkinPalette GetDendyPalette(DendyConsoleSkin skin) => skin switch
    {
        DendyConsoleSkin.Classic => new("Dendy Classic", SKColor.Parse("#E7E5E4"), SKColor.Parse("#A8A29E"), SKColor.Parse("#64748B"), SKColor.Parse("#1E293B"), SKColor.Parse("#2563EB"), SKColor.Parse("#DC2626"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#EF4444"), HardwareShellForm.Dendy, false, false, "DENDY CLASSIC"),
        DendyConsoleSkin.Junior => new("Dendy Junior", SKColor.Parse("#F5F5F4"), SKColor.Parse("#C7C4BE"), SKColor.Parse("#94A3B8"), SKColor.Parse("#27272A"), SKColor.Parse("#2563EB"), SKColor.Parse("#334155"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#EF4444"), HardwareShellForm.Dendy, false, false, "DENDY JUNIOR"),
        DendyConsoleSkin.JuniorII => new("Dendy Junior II", SKColor.Parse("#E2E8F0"), SKColor.Parse("#94A3B8"), SKColor.Parse("#1D4ED8"), SKColor.Parse("#172554"), SKColor.Parse("#60A5FA"), SKColor.Parse("#1E40AF"), SKColor.Parse("#EFF6FF"), SKColor.Parse("#38BDF8"), HardwareShellForm.Dendy, false, false, "DENDY JUNIOR II"),
        DendyConsoleSkin.JuniorIvp => new("Dendy Junior IVP", SKColor.Parse("#D6D3D1"), SKColor.Parse("#8C8881"), SKColor.Parse("#B91C1C"), SKColor.Parse("#1C1917"), SKColor.Parse("#EF4444"), SKColor.Parse("#2563EB"), SKColor.Parse("#FEF2F2"), SKColor.Parse("#EF4444"), HardwareShellForm.Dendy, false, false, "DENDY IVP"),
        DendyConsoleSkin.SuborPro => new("Subor Keyboard Deck", SKColor.Parse("#E5E7EB"), SKColor.Parse("#9CA3AF"), SKColor.Parse("#374151"), SKColor.Parse("#111827"), SKColor.Parse("#38BDF8"), SKColor.Parse("#4B5563"), SKColor.Parse("#F9FAFB"), SKColor.Parse("#22C55E"), HardwareShellForm.Dendy, false, false, "SUBOR 8-BIT"),
        DendyConsoleSkin.Elephant => new("Dendy Elephant Edition", SKColor.Parse("#93C5FD"), SKColor.Parse("#2563EB"), SKColor.Parse("#1E3A8A"), SKColor.Parse("#0F172A"), SKColor.Parse("#FACC15"), SKColor.Parse("#1D4ED8"), SKColor.Parse("#EFF6FF"), SKColor.Parse("#FACC15"), HardwareShellForm.Dendy, false, false, "DENDY ELEPHANT"),
        DendyConsoleSkin.GoldEdition => new("Dendy Gold Edition", SKColor.Parse("#FDE047"), SKColor.Parse("#B45309"), SKColor.Parse("#1E3A8A"), SKColor.Parse("#17150C"), SKColor.Parse("#FEF08A"), SKColor.Parse("#92400E"), SKColor.Parse("#FEFCE8"), SKColor.Parse("#22C55E"), HardwareShellForm.Dendy, false, true, "DENDY GOLD"),
        DendyConsoleSkin.TransparentCrystal => new("Dendy Crystal (PCB)", SKColor.Parse("#93C5FD"), SKColor.Parse("#1D4ED8"), SKColor.Parse("#64748B"), SKColor.Parse("#101B2E"), SKColor.Parse("#BAE6FD"), SKColor.Parse("#1E40AF"), SKColor.Parse("#F0F9FF"), SKColor.Parse("#38BDF8"), HardwareShellForm.Dendy, true, false, "DENDY CRYSTAL"),
        DendyConsoleSkin.StormAurora => new("STORM AURORA DENDY", SKColor.Parse("#0D1529"), SKColor.Parse("#050914"), SKColor.Parse("#3B82F6"), SKColor.Parse("#070B16"), SKColor.Parse("#60A5FA"), SKColor.Parse("#00E5FF"), SKColor.Parse("#EFF6FF"), SKColor.Parse("#00E5FF"), HardwareShellForm.Aurora, false, false, "STORM DENDY"),
        DendyConsoleSkin.StormStyle => new("STORM STYLE DENDY", SKColor.Parse("#10172A"), SKColor.Parse("#060A14"), SKColor.Parse("#38BDF8"), SKColor.Parse("#0B1120"), SKColor.Parse("#F43F5E"), SKColor.Parse("#2563EB"), SKColor.Parse("#E0F2FE"), SKColor.Parse("#38BDF8"), HardwareShellForm.Aurora, false, true, "STORM STYLE DENDY"),
        _ => new("None", SKColors.Transparent, SKColors.Transparent, SKColor.Parse("#11131A"), SKColor.Parse("#11131A"), SKColor.Parse("#2563EB"), SKColor.Parse("#2563EB"), SKColors.White, SKColor.Parse("#38BDF8"), HardwareShellForm.Dendy, false, false, "DENDY"),
    };

    public static ConsoleSkinPalette GetVsSystemPalette(VsSystemConsoleSkin skin) => skin switch
    {
        VsSystemConsoleSkin.RedTent => new("Vs. Red Tent Cabinet", SKColor.Parse("#DC2626"), SKColor.Parse("#7F1D1D"), SKColor.Parse("#E2E8F0"), SKColor.Parse("#18181B"), SKColor.Parse("#FACC15"), SKColor.Parse("#991B1B"), SKColor.Parse("#FEF2F2"), SKColor.Parse("#FACC15"), HardwareShellForm.VsArcade, false, false, "VS. RED TENT"),
        VsSystemConsoleSkin.UniSystem => new("Vs. UniSystem Upright", SKColor.Parse("#1D4ED8"), SKColor.Parse("#172554"), SKColor.Parse("#38BDF8"), SKColor.Parse("#0F172A"), SKColor.Parse("#F43F5E"), SKColor.Parse("#1E40AF"), SKColor.Parse("#EFF6FF"), SKColor.Parse("#38BDF8"), HardwareShellForm.VsArcade, false, false, "VS. UNISYSTEM"),
        VsSystemConsoleSkin.DualSystem => new("Vs. DualSystem Cab", SKColor.Parse("#6D28D9"), SKColor.Parse("#3B0764"), SKColor.Parse("#A78BFA"), SKColor.Parse("#130924"), SKColor.Parse("#F472B6"), SKColor.Parse("#4C1D95"), SKColor.Parse("#F5F3FF"), SKColor.Parse("#A855F7"), HardwareShellForm.VsArcade, false, false, "VS. DUALSYSTEM"),
        VsSystemConsoleSkin.CrimsonArcade => new("Crimson Arcade Cab", SKColor.Parse("#9F1239"), SKColor.Parse("#4C0519"), SKColor.Parse("#FDA4AF"), SKColor.Parse("#16080E"), SKColor.Parse("#FBBF24"), SKColor.Parse("#881337"), SKColor.Parse("#FFF1F2"), SKColor.Parse("#F43F5E"), HardwareShellForm.VsArcade, false, false, "CRIMSON ARCADE"),
        VsSystemConsoleSkin.SkyBlue => new("Sky Blue Arcade", SKColor.Parse("#0EA5E9"), SKColor.Parse("#0369A1"), SKColor.Parse("#E0F2FE"), SKColor.Parse("#0B1929"), SKColor.Parse("#FACC15"), SKColor.Parse("#0284C7"), SKColor.Parse("#F0F9FF"), SKColor.Parse("#38BDF8"), HardwareShellForm.VsArcade, false, false, "SKY ARCADE"),
        VsSystemConsoleSkin.SteelCabinet => new("Brushed Steel Cab", SKColor.Parse("#94A3B8"), SKColor.Parse("#475569"), SKColor.Parse("#334155"), SKColor.Parse("#141820"), SKColor.Parse("#38BDF8"), SKColor.Parse("#1E293B"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#22C55E"), HardwareShellForm.VsArcade, false, true, "STEEL ARCADE"),
        VsSystemConsoleSkin.GoldEdition => new("Vs. Championship Gold", SKColor.Parse("#ECC94B"), SKColor.Parse("#9A6B12"), SKColor.Parse("#7C2D12"), SKColor.Parse("#1A1308"), SKColor.Parse("#FEF08A"), SKColor.Parse("#78350F"), SKColor.Parse("#FEF9C3"), SKColor.Parse("#FACC15"), HardwareShellForm.VsArcade, false, true, "VS. GOLD CAB"),
        VsSystemConsoleSkin.TransparentCrystal => new("Vs. Crystal Cabinet", SKColor.Parse("#A855F7"), SKColor.Parse("#4C1D95"), SKColor.Parse("#E9D5FF"), SKColor.Parse("#160C24"), SKColor.Parse("#F472B6"), SKColor.Parse("#6D28D9"), SKColor.Parse("#FAF5FF"), SKColor.Parse("#E879F9"), HardwareShellForm.VsArcade, true, false, "VS. CRYSTAL"),
        VsSystemConsoleSkin.StormAurora => new("STORM AURORA VS", SKColor.Parse("#160C2B"), SKColor.Parse("#070412"), SKColor.Parse("#A855F7"), SKColor.Parse("#0C0618"), SKColor.Parse("#00E5FF"), SKColor.Parse("#F43F5E"), SKColor.Parse("#F3E8FF"), SKColor.Parse("#00E5FF"), HardwareShellForm.Aurora, false, false, "STORM VS AURORA"),
        VsSystemConsoleSkin.StormStyle => new("STORM STYLE VS", SKColor.Parse("#220A24"), SKColor.Parse("#0B040D"), SKColor.Parse("#F43F5E"), SKColor.Parse("#120714"), SKColor.Parse("#A855F7"), SKColor.Parse("#F59E0B"), SKColor.Parse("#FCE7F3"), SKColor.Parse("#F43F5E"), HardwareShellForm.Aurora, false, true, "STORM STYLE VS"),
        _ => new("None", SKColors.Transparent, SKColors.Transparent, SKColor.Parse("#11131A"), SKColor.Parse("#11131A"), SKColor.Parse("#7C3AED"), SKColor.Parse("#7C3AED"), SKColors.White, SKColor.Parse("#A855F7"), HardwareShellForm.VsArcade, false, false, "VS. SYSTEM"),
    };

    public static ConsoleSkinPalette GetPlayChoice10Palette(PlayChoice10ConsoleSkin skin) => skin switch
    {
        PlayChoice10ConsoleSkin.ArcadeCab => new("PlayChoice-10 Upright", SKColor.Parse("#0284C7"), SKColor.Parse("#0C4A6E"), SKColor.Parse("#38BDF8"), SKColor.Parse("#091624"), SKColor.Parse("#FACC15"), SKColor.Parse("#0369A1"), SKColor.Parse("#F0F9FF"), SKColor.Parse("#38BDF8"), HardwareShellForm.PlayChoice10, false, false, "PLAYCHOICE-10"),
        PlayChoice10ConsoleSkin.DualMonitor => new("Dual-Monitor Deck", SKColor.Parse("#1E293B"), SKColor.Parse("#0F172A"), SKColor.Parse("#0EA5E9"), SKColor.Parse("#080D16"), SKColor.Parse("#38BDF8"), SKColor.Parse("#334155"), SKColor.Parse("#E0F2FE"), SKColor.Parse("#38BDF8"), HardwareShellForm.PlayChoice10, false, false, "PC-10 DUAL"),
        PlayChoice10ConsoleSkin.Countertop => new("Countertop Mini Cab", SKColor.Parse("#334155"), SKColor.Parse("#1E293B"), SKColor.Parse("#94A3B8"), SKColor.Parse("#11161F"), SKColor.Parse("#F59E0B"), SKColor.Parse("#475569"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#F59E0B"), HardwareShellForm.PlayChoice10, false, false, "PC-10 COUNTERTOP"),
        PlayChoice10ConsoleSkin.MidnightBlue => new("Midnight Blue Cab", SKColor.Parse("#1E3A8A"), SKColor.Parse("#0F172A"), SKColor.Parse("#60A5FA"), SKColor.Parse("#0A1020"), SKColor.Parse("#38BDF8"), SKColor.Parse("#1D4ED8"), SKColor.Parse("#DBEAFE"), SKColor.Parse("#60A5FA"), HardwareShellForm.PlayChoice10, false, false, "PC-10 MIDNIGHT"),
        PlayChoice10ConsoleSkin.Woodgrain => new("Arcade Woodgrain", SKColor.Parse("#92400E"), SKColor.Parse("#451A03"), SKColor.Parse("#F59E0B"), SKColor.Parse("#1C1107"), SKColor.Parse("#FDE68A"), SKColor.Parse("#78350F"), SKColor.Parse("#FEF3C7"), SKColor.Parse("#F59E0B"), HardwareShellForm.PlayChoice10, false, false, "PC-10 WOODGRAIN"),
        PlayChoice10ConsoleSkin.SilverSteel => new("Silver Steel Cab", SKColor.Parse("#CBD5E1"), SKColor.Parse("#64748B"), SKColor.Parse("#475569"), SKColor.Parse("#181C24"), SKColor.Parse("#0284C7"), SKColor.Parse("#334155"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#0EA5E9"), HardwareShellForm.PlayChoice10, false, true, "PC-10 STEEL"),
        PlayChoice10ConsoleSkin.GoldEdition => new("PlayChoice Gold", SKColor.Parse("#ECC94B"), SKColor.Parse("#9A6B12"), SKColor.Parse("#1E3A8A"), SKColor.Parse("#14120B"), SKColor.Parse("#FEF08A"), SKColor.Parse("#78350F"), SKColor.Parse("#FEF9C3"), SKColor.Parse("#FACC15"), HardwareShellForm.PlayChoice10, false, true, "PC-10 GOLD"),
        PlayChoice10ConsoleSkin.TransparentCrystal => new("PlayChoice Crystal", SKColor.Parse("#38BDF8"), SKColor.Parse("#0369A1"), SKColor.Parse("#BAE6FD"), SKColor.Parse("#0A1B2A"), SKColor.Parse("#E0F2FE"), SKColor.Parse("#0284C7"), SKColor.Parse("#F0F9FF"), SKColor.Parse("#38BDF8"), HardwareShellForm.PlayChoice10, true, false, "PC-10 CRYSTAL"),
        PlayChoice10ConsoleSkin.StormAurora => new("STORM AURORA PC-10", SKColor.Parse("#081B2C"), SKColor.Parse("#040C16"), SKColor.Parse("#0EA5E9"), SKColor.Parse("#07101C"), SKColor.Parse("#00E5FF"), SKColor.Parse("#F59E0B"), SKColor.Parse("#E0F2FE"), SKColor.Parse("#00E5FF"), HardwareShellForm.Aurora, false, false, "STORM PC-10 AURORA"),
        PlayChoice10ConsoleSkin.StormStyle => new("STORM STYLE PC-10", SKColor.Parse("#0D1526"), SKColor.Parse("#050912"), SKColor.Parse("#38BDF8"), SKColor.Parse("#080E1A"), SKColor.Parse("#F59E0B"), SKColor.Parse("#0284C7"), SKColor.Parse("#F0F9FF"), SKColor.Parse("#38BDF8"), HardwareShellForm.Aurora, false, true, "STORM STYLE PC-10"),
        _ => new("None", SKColors.Transparent, SKColors.Transparent, SKColor.Parse("#11131A"), SKColor.Parse("#11131A"), SKColor.Parse("#0284C7"), SKColor.Parse("#0284C7"), SKColors.White, SKColor.Parse("#38BDF8"), HardwareShellForm.PlayChoice10, false, false, "PLAYCHOICE-10"),
    };

    public static ConsoleSkinPalette GetNesmakerPalette(NesmakerConsoleSkin skin) => skin switch
    {
        NesmakerConsoleSkin.DevKit => new("NESmaker Dev Kit", SKColor.Parse("#059669"), SKColor.Parse("#064E3B"), SKColor.Parse("#34D399"), SKColor.Parse("#091915"), SKColor.Parse("#6EE7B7"), SKColor.Parse("#047857"), SKColor.Parse("#ECFDF5"), SKColor.Parse("#34D399"), HardwareShellForm.NesmakerDev, false, false, "NESMAKER DEVKIT"),
        NesmakerConsoleSkin.KazzoBlue => new("Kazzo Flasher Blue", SKColor.Parse("#2563EB"), SKColor.Parse("#1E3A8A"), SKColor.Parse("#60A5FA"), SKColor.Parse("#0D1528"), SKColor.Parse("#93C5FD"), SKColor.Parse("#1D4ED8"), SKColor.Parse("#EFF6FF"), SKColor.Parse("#60A5FA"), HardwareShellForm.NesmakerDev, false, false, "KAZZO FLASHER"),
        NesmakerConsoleSkin.IndieOrange => new("Indie Studio Orange", SKColor.Parse("#EA580C"), SKColor.Parse("#7C2D12"), SKColor.Parse("#FDBA74"), SKColor.Parse("#1F120A"), SKColor.Parse("#FED7AA"), SKColor.Parse("#9A3412"), SKColor.Parse("#FFF7ED"), SKColor.Parse("#FB923C"), HardwareShellForm.NesmakerDev, false, false, "INDIE STUDIO"),
        NesmakerConsoleSkin.PixelGreen => new("Pixel Matrix Green", SKColor.Parse("#16A34A"), SKColor.Parse("#14532D"), SKColor.Parse("#4ADE80"), SKColor.Parse("#0A170E"), SKColor.Parse("#BBF7D0"), SKColor.Parse("#15803D"), SKColor.Parse("#F0FDF4"), SKColor.Parse("#4ADE80"), HardwareShellForm.NesmakerDev, false, false, "PIXEL MATRIX"),
        NesmakerConsoleSkin.SynthPurple => new("Synthwave Purple", SKColor.Parse("#7C3AED"), SKColor.Parse("#4C1D95"), SKColor.Parse("#C4B5FD"), SKColor.Parse("#140B24"), SKColor.Parse("#F472B6"), SKColor.Parse("#5B21B6"), SKColor.Parse("#F5F3FF"), SKColor.Parse("#E879F9"), HardwareShellForm.NesmakerDev, false, false, "SYNTH HOMEBREW"),
        NesmakerConsoleSkin.CarbonPro => new("Carbon Dev Pro", SKColor.Parse("#27272A"), SKColor.Parse("#09090B"), SKColor.Parse("#52525B"), SKColor.Parse("#0C0D10"), SKColor.Parse("#34D399"), SKColor.Parse("#18181B"), SKColor.Parse("#F4F4F5"), SKColor.Parse("#10B981"), HardwareShellForm.NesmakerDev, false, true, "CARBON DEV PRO"),
        NesmakerConsoleSkin.GoldEdition => new("NESmaker Gold Kit", SKColor.Parse("#ECC94B"), SKColor.Parse("#9A6B12"), SKColor.Parse("#065F46"), SKColor.Parse("#13150C"), SKColor.Parse("#FEF08A"), SKColor.Parse("#78350F"), SKColor.Parse("#FEF9C3"), SKColor.Parse("#34D399"), HardwareShellForm.NesmakerDev, false, true, "NESMAKER GOLD"),
        NesmakerConsoleSkin.TransparentCrystal => new("NESmaker Crystal PCB", SKColor.Parse("#34D399"), SKColor.Parse("#065F46"), SKColor.Parse("#A7F3D0"), SKColor.Parse("#0A1C16"), SKColor.Parse("#6EE7B7"), SKColor.Parse("#047857"), SKColor.Parse("#ECFDF5"), SKColor.Parse("#34D399"), HardwareShellForm.NesmakerDev, true, false, "NESMAKER PCB"),
        NesmakerConsoleSkin.StormAurora => new("STORM AURORA NM", SKColor.Parse("#091C16"), SKColor.Parse("#030B08"), SKColor.Parse("#10B981"), SKColor.Parse("#06120E"), SKColor.Parse("#00E5FF"), SKColor.Parse("#34D399"), SKColor.Parse("#ECFDF5"), SKColor.Parse("#00E5FF"), HardwareShellForm.Aurora, false, false, "STORM NM AURORA"),
        NesmakerConsoleSkin.StormStyle => new("STORM STYLE NM", SKColor.Parse("#0F1A18"), SKColor.Parse("#050A09"), SKColor.Parse("#34D399"), SKColor.Parse("#091210"), SKColor.Parse("#38BDF8"), SKColor.Parse("#059669"), SKColor.Parse("#ECFDF5"), SKColor.Parse("#34D399"), HardwareShellForm.Aurora, false, true, "STORM STYLE NM"),
        _ => new("None", SKColors.Transparent, SKColors.Transparent, SKColor.Parse("#11131A"), SKColor.Parse("#11131A"), SKColor.Parse("#059669"), SKColor.Parse("#059669"), SKColors.White, SKColor.Parse("#34D399"), HardwareShellForm.NesmakerDev, false, false, "NESMAKER"),
    };

    public static bool IsSkinNone(StormPlatform platform, NesAppSettings settings)
    {
        if (!settings.ConsoleSkinEnabled) return true;
        return platform switch
        {
            StormPlatform.Famicom => settings.FamicomConsoleSkin == FamicomConsoleSkin.None,
            StormPlatform.Fds => settings.FdsConsoleSkin == FdsConsoleSkin.None,
            StormPlatform.Dendy => settings.DendyConsoleSkin == DendyConsoleSkin.None,
            StormPlatform.VsSystem => settings.VsSystemConsoleSkin == VsSystemConsoleSkin.None,
            StormPlatform.PlayChoice10 => settings.PlayChoice10ConsoleSkin == PlayChoice10ConsoleSkin.None,
            StormPlatform.Nesmaker => settings.NesmakerConsoleSkin == NesmakerConsoleSkin.None,
            _ => settings.NesConsoleSkin == NesConsoleSkin.None,
        };
    }

    public static bool ShouldHideSkinForScreen(StormPlatform platform, NesAppSettings settings)
    {
        if (IsSkinNone(platform, settings)) return true;
        var sr = settings.GetOverlayProfileForPlatform(platform).ScreenRect;
        if (sr == null) return false;
        if (sr.ScreenPreset == 2) return true;
        if (!sr.HideSkinInFullscreen) return false;
        if (StormNesUiState.Instance.IsFullscreen) return true;
        if (sr.UseCustom && (sr.WidthFraction >= 0.94f || sr.HeightFraction >= 0.92f)) return true;
        return false;
    }

    public static string GetSkinDisplayName(StormPlatform platform, NesAppSettings settings)
    {
        if (!settings.ConsoleSkinEnabled) return NesLoc.T("SkinNoneLabel");
        var pal = ResolvePalette(platform, settings);
        return string.Equals(pal.DisplayName, "None", StringComparison.OrdinalIgnoreCase)
            ? NesLoc.T("SkinNoneLabel")
            : pal.DisplayName;
    }

    public static string[] GetNesSkinDisplayNames() =>
        Enum.GetValues<NesConsoleSkin>().Select(s => s == NesConsoleSkin.None ? NesLoc.T("SkinNoneLabel") : GetNesPalette(s).DisplayName).ToArray();

    public static string[] GetFamicomSkinDisplayNames() =>
        Enum.GetValues<FamicomConsoleSkin>().Select(s => s == FamicomConsoleSkin.None ? NesLoc.T("SkinNoneLabel") : GetFamicomPalette(s).DisplayName).ToArray();

    public static string[] GetFdsSkinDisplayNames() =>
        Enum.GetValues<FdsConsoleSkin>().Select(s => s == FdsConsoleSkin.None ? NesLoc.T("SkinNoneLabel") : GetFdsPalette(s).DisplayName).ToArray();

    public static string[] GetDendySkinDisplayNames() =>
        Enum.GetValues<DendyConsoleSkin>().Select(s => s == DendyConsoleSkin.None ? NesLoc.T("SkinNoneLabel") : GetDendyPalette(s).DisplayName).ToArray();

    public static string[] GetVsSystemSkinDisplayNames() =>
        Enum.GetValues<VsSystemConsoleSkin>().Select(s => s == VsSystemConsoleSkin.None ? NesLoc.T("SkinNoneLabel") : GetVsSystemPalette(s).DisplayName).ToArray();

    public static string[] GetPlayChoice10SkinDisplayNames() =>
        Enum.GetValues<PlayChoice10ConsoleSkin>().Select(s => s == PlayChoice10ConsoleSkin.None ? NesLoc.T("SkinNoneLabel") : GetPlayChoice10Palette(s).DisplayName).ToArray();

    public static string[] GetNesmakerSkinDisplayNames() =>
        Enum.GetValues<NesmakerConsoleSkin>().Select(s => s == NesmakerConsoleSkin.None ? NesLoc.T("SkinNoneLabel") : GetNesmakerPalette(s).DisplayName).ToArray();

    public static ConsoleSkinPalette ResolvePalette(StormPlatform platform, NesAppSettings settings)
    {
        if (!settings.ConsoleSkinEnabled) return GetNesPalette(NesConsoleSkin.None);
        return platform switch
        {
            StormPlatform.Famicom => GetFamicomPalette(settings.FamicomConsoleSkin),
            StormPlatform.Fds => GetFdsPalette(settings.FdsConsoleSkin),
            StormPlatform.Dendy => GetDendyPalette(settings.DendyConsoleSkin),
            StormPlatform.VsSystem => GetVsSystemPalette(settings.VsSystemConsoleSkin),
            StormPlatform.PlayChoice10 => GetPlayChoice10Palette(settings.PlayChoice10ConsoleSkin),
            StormPlatform.Nesmaker => GetNesmakerPalette(settings.NesmakerConsoleSkin),
            _ => GetNesPalette(settings.NesConsoleSkin),
        };
    }

    /// <summary>
    /// Computes exact viewport rectangle inside container (width x height), honoring all 5 ScreenPresets:
    /// 0 = Inside 3D Skin, 1 = Max Aspect Fit, 2 = Fullscreen 100% Stretch, 3 = Integer Pixel-Perfect, 4 = Free Custom.
    /// </summary>
    public static Rect ComputeScreenViewport(
        double width,
        double height,
        int nativeW,
        int nativeH,
        StormPlatform platform,
        NesAppSettings settings,
        NesScaleMode? scaleModeOverride = null)
    {
        var overlay = settings.GetOverlayProfileForPlatform(platform);
        var custom = overlay.ScreenRect;
        var scaleMode = scaleModeOverride ?? settings.ScaleMode;
        bool rotated = custom != null && (custom.RotationDeg == 90 || custom.RotationDeg == 270);
        double srcW = Math.Max(1, rotated ? nativeH : nativeW);
        double srcH = Math.Max(1, rotated ? nativeW : nativeH);
        double aspect = scaleMode == NesScaleMode.AspectFit
            ? (rotated ? (3.0 / 4.0) : (4.0 / 3.0))
            : (srcW / srcH);

        int preset = custom?.ScreenPreset ?? 0;

        // 1. Free Custom screen geometry
        if (custom != null && (custom.UseCustom || preset == 4))
        {
            double boxW = Math.Max(80, width * Math.Clamp(custom.WidthFraction, 0.25f, 1.0f));
            double boxH = Math.Max(64, height * Math.Clamp(custom.HeightFraction, 0.20f, 1.0f));
            double cDrawW, cDrawH;
            if (scaleMode == NesScaleMode.StretchFill)
            {
                cDrawW = boxW;
                cDrawH = boxH;
            }
            else if (scaleMode == NesScaleMode.IntegerPixelPerfect)
            {
                int k = Math.Max(1, (int)Math.Floor(Math.Min(boxW / srcW, boxH / srcH)));
                cDrawW = Math.Min(boxW, srcW * k);
                cDrawH = Math.Min(boxH, srcH * k);
            }
            else
            {
                if (boxW / boxH > aspect)
                {
                    cDrawH = boxH;
                    cDrawW = cDrawH * aspect;
                }
                else
                {
                    cDrawW = boxW;
                    cDrawH = cDrawW / aspect;
                }
            }
            double cx = width * Math.Clamp(custom.CenterX, 0.10f, 0.90f);
            double cy = height * Math.Clamp(custom.CenterY, 0.10f, 0.90f);
            double left = Math.Clamp(cx - cDrawW * 0.5, 0, Math.Max(0, width - cDrawW));
            double top = Math.Clamp(cy - cDrawH * 0.5, 0, Math.Max(0, height - cDrawH));
            return new Rect(Math.Round(left), Math.Round(top), Math.Round(cDrawW), Math.Round(cDrawH));
        }

        // 2. Fullscreen 100% edge-to-edge fill
        if (preset == 2)
        {
            return new Rect(0, 0, Math.Round(width), Math.Round(height));
        }

        // 3. Max Aspect Fit (edge-to-edge preserving aspect ratio)
        if (preset == 1)
        {
            double mW, mH;
            if (width / height > aspect)
            {
                mH = height;
                mW = mH * aspect;
            }
            else
            {
                mW = width;
                mH = mW / aspect;
            }
            return new Rect(Math.Round((width - mW) * 0.5), Math.Round((height - mH) * 0.5), Math.Round(mW), Math.Round(mH));
        }

        // 4. Integer Pixel-Perfect centered
        if (preset == 3)
        {
            int k = Math.Max(1, (int)Math.Floor(Math.Min(width / srcW, height / srcH)));
            double pW = Math.Min(width, srcW * k);
            double pH = Math.Min(height, srcH * k);
            return new Rect(Math.Round((width - pW) * 0.5), Math.Round((height - pH) * 0.5), Math.Round(pW), Math.Round(pH));
        }

        // 5. Default Inside 3D Skin (or Bezel / No Skin)
        bool none = IsSkinNone(platform, settings);
        bool hasBezel = overlay.BezelTheme != SystemBezelTheme.None;
        double deckReserve = overlay.ShowControlsDeck ? Math.Clamp(height * 0.25 * Math.Clamp(overlay.Scale, 0.7f, 1.4f), 104, 195) : 14;

        double padX = !none
            ? Math.Clamp(width * 0.08, 28, 120)
            : (hasBezel ? Math.Clamp(width * 0.14, 72, 220) : 0);
        double padTop = !none
            ? Math.Clamp(height * 0.055, 22, 54)
            : (hasBezel && width <= height ? Math.Clamp(height * 0.085, 36, 72) : 0);
        double padBottom = none ? (overlay.ShowControlsDeck ? deckReserve : (hasBezel ? Math.Clamp(height * 0.04, 14, 36) : 0)) : Math.Max(deckReserve, 46);

        double availW = Math.Max(80, width - padX * 2);
        double availH = Math.Max(64, height - padTop - padBottom);

        double drawW, drawH;
        if (scaleMode == NesScaleMode.StretchFill && none)
        {
            drawW = availW;
            drawH = availH;
        }
        else if (scaleMode == NesScaleMode.IntegerPixelPerfect)
        {
            int k = Math.Max(1, (int)Math.Floor(Math.Min(availW / srcW, availH / srcH)));
            drawW = Math.Min(availW, srcW * k);
            drawH = Math.Min(availH, srcH * k);
        }
        else
        {
            if (availW / availH > aspect)
            {
                drawH = availH;
                drawW = drawH * aspect;
            }
            else
            {
                drawW = availW;
                drawH = drawW / aspect;
            }
        }

        double x = Math.Round((width - drawW) * 0.5);
        double y = Math.Round(padTop + (availH - drawH) * 0.5);
        return new Rect(x, y, Math.Round(drawW), Math.Round(drawH));
    }

    public static WriteableBitmap RenderChassisBitmap(
        int width,
        int height,
        Rect screenRect,
        StormPlatform platform,
        ConsoleSkinPalette palette,
        bool nightDimming)
    {
        int w = Math.Max(64, width);
        int h = Math.Max(64, height);
        var wb = new WriteableBitmap(new PixelSize(w, h), new Vector(96, 96), PixelFormat.Bgra8888, AlphaFormat.Premul);

        using var locked = wb.Lock();
        var info = new SKImageInfo(w, h, SKColorType.Bgra8888, SKAlphaType.Premul);
        using var surface = SKSurface.Create(info, locked.Address, locked.RowBytes);
        var canvas = surface.Canvas;
        canvas.Clear(SKColors.Transparent);

        DrawChassis(canvas, w, h, screenRect, platform, palette, nightDimming, isPreview: false);
        canvas.Flush();
        return wb;
    }

    public static WriteableBitmap RenderPreviewBitmap(
        int width,
        int height,
        StormPlatform platform,
        ConsoleSkinPalette palette)
    {
        var wb = new WriteableBitmap(new PixelSize(width, height), new Vector(96, 96), PixelFormat.Bgra8888, AlphaFormat.Premul);
        using var locked = wb.Lock();
        var info = new SKImageInfo(width, height, SKColorType.Bgra8888, SKAlphaType.Premul);
        using var surface = SKSurface.Create(info, locked.Address, locked.RowBytes);
        var canvas = surface.Canvas;
        canvas.Clear(SKColor.Parse("#0B0D16"));

        double padX = width * 0.16;
        double padY = height * 0.16;
        var screenRect = new Rect(padX, padY, width - padX * 2, height - padY * 2.25);
        DrawChassis(canvas, width, height, screenRect, platform, palette, nightDimming: false, isPreview: true);
        canvas.Flush();
        return wb;
    }

    private static void DrawChassis(
        SKCanvas canvas,
        int w,
        int h,
        Rect screenRect,
        StormPlatform platform,
        ConsoleSkinPalette p,
        bool nightDimming,
        bool isPreview)
    {
        if (p.DisplayName == "None")
        {
            if (isPreview)
            {
                using var nonePaint = new SKPaint { Color = SKColor.Parse("#334155"), Style = SKPaintStyle.Stroke, StrokeWidth = 2, IsAntialias = true };
                canvas.DrawRoundRect(new SKRoundRect(new SKRect(12, 12, w - 12, h - 12), 10), nonePaint);
                using var txtFont = new SKFont(SKTypeface.Default, 11.5f);
                using var txtPaint = new SKPaint { Color = SKColor.Parse("#E2E8F0"), IsAntialias = true };
                canvas.DrawText(NesLoc.T("SkinNoneUpper"), w * 0.5f, h * 0.54f, SKTextAlign.Center, txtFont, txtPaint);
            }
            return;
        }

        float sx = (float)screenRect.X;
        float sy = (float)screenRect.Y;
        float sw = (float)screenRect.Width;
        float sh = (float)screenRect.Height;

        float margin = isPreview ? 6f : 12f;
        float bezelPadX = isPreview ? 11f : Math.Clamp(sw * 0.08f, 18f, 52f);
        float bezelPadTop = isPreview ? 9f : Math.Clamp(sh * 0.075f, 15f, 36f);
        float bezelPadBottom = isPreview ? 13f : Math.Clamp(sh * 0.11f, 22f, 44f);

        float extraSide = p.IsArcade ? (isPreview ? 14f : 40f) : (isPreview ? 10f : 32f);
        float shellLeft = Math.Max(margin, sx - bezelPadX - extraSide);
        float shellTop = Math.Max(margin, sy - bezelPadTop - (isPreview ? 6f : 18f));
        float shellRight = Math.Min(w - margin, sx + sw + bezelPadX + extraSide);
        float shellBottom = Math.Min(h - margin, sy + sh + bezelPadBottom + (isPreview ? 16f : 28f));

        float rCorner = p.Form switch
        {
            HardwareShellForm.NesFrontLoader => isPreview ? 8f : 14f,
            HardwareShellForm.Dendy => isPreview ? 16f : 26f,
            HardwareShellForm.VsArcade or HardwareShellForm.PlayChoice10 => isPreview ? 10f : 16f,
            _ => isPreview ? 14f : 22f,
        };

        var shellRect = new SKRect(shellLeft, shellTop, shellRight, shellBottom);
        var shellRr = new SKRoundRect(shellRect, rCorner, rCorner);

        // 1. 3D Drop Shadow
        using (var shadowPaint = new SKPaint
        {
            Color = new SKColor(0, 0, 0, 155),
            MaskFilter = SKMaskFilter.CreateBlur(SKBlurStyle.Normal, isPreview ? 4f : 14f),
            IsAntialias = true
        })
        {
            var shRect = shellRect;
            shRect.Offset(0, isPreview ? 2.5f : 8f);
            canvas.DrawRoundRect(new SKRoundRect(shRect, rCorner, rCorner), shadowPaint);
        }

        // 2. Main 3D Metallic / Molded Console Shell Body
        using (var bodyPaint = new SKPaint
        {
            IsAntialias = true,
            Shader = SKShader.CreateLinearGradient(
                new SKPoint(shellLeft, shellTop),
                new SKPoint(shellRight, shellBottom),
                p.IsMetallic ? [p.BodyTop, MixColor(p.BodyTop, SKColors.White, 0.22f), p.BodyBottom] : [p.BodyTop, p.BodyBottom],
                (float[]?)null,
                SKShaderTileMode.Clamp)
        })
        {
            canvas.DrawRoundRect(shellRr, bodyPaint);
        }

        // 3. Translucent shell internal PCB traces & custom mapper IC
        if (p.IsTranslucent)
        {
            canvas.Save();
            canvas.ClipRoundRect(shellRr, SKClipOperation.Intersect, true);
            using var pcbFill = new SKPaint { Color = new SKColor(20, 88, 60, 68), IsAntialias = true };
            canvas.DrawRect(new SKRect(shellLeft + 6, shellTop + 6, shellRight - 6, shellBottom - 6), pcbFill);

            using var tracePaint = new SKPaint { Color = new SKColor(235, 198, 92, 85), Style = SKPaintStyle.Stroke, StrokeWidth = isPreview ? 0.9f : 1.5f, IsAntialias = true };
            float step = isPreview ? 12f : 24f;
            for (float tx = shellLeft + 10; tx < shellRight - 10; tx += step)
            {
                canvas.DrawLine(tx, shellTop + 5, tx + 6, shellTop + (isPreview ? 14 : 26), tracePaint);
                canvas.DrawLine(tx, shellBottom - 5, tx - 5, shellBottom - (isPreview ? 12 : 22), tracePaint);
            }
            using var chipPaint = new SKPaint { Color = new SKColor(15, 18, 24, 95), IsAntialias = true };
            float chipSz = isPreview ? 11f : 24f;
            canvas.DrawRoundRect(new SKRoundRect(new SKRect(shellLeft + 10, shellBottom - chipSz - 6, shellLeft + 10 + chipSz, shellBottom - 6), 2f), chipPaint);
            canvas.Restore();
        }

        // 4. Platform-Specific Hardware Trim
        if (p.Form == HardwareShellForm.NesFrontLoader)
        {
            // Iconic NES black cartridge-slot stripe across top edge
            float stripeW = isPreview ? 14f : 32f;
            float stripeX = shellLeft + (shellRight - shellLeft) * 0.22f;
            using var darkStripe = new SKPaint { Color = SKColor.Parse("#1F2329"), IsAntialias = true };
            canvas.DrawRect(new SKRect(stripeX, shellTop + 1, stripeX + stripeW, shellBottom - 1), darkStripe);
        }
        else if (p.Form == HardwareShellForm.Famicom)
        {
            // Maroon/crimson lower trim band + metallic gold nameplate accent
            float bandH = isPreview ? 12f : 24f;
            using var trim = new SKPaint { Color = p.BezelOuter.WithAlpha(185), IsAntialias = true };
            canvas.DrawRect(new SKRect(shellLeft + 3, shellBottom - bandH - 3, shellRight - 3, shellBottom - 3), trim);
        }
        else if (p.Form == HardwareShellForm.FdsDrive)
        {
            // Disk slot indicator bar along bottom left
            float slotW = isPreview ? 28f : 72f;
            float slotH = isPreview ? 4f : 8f;
            using var slotPaint = new SKPaint { Color = new SKColor(10, 12, 16, 180), IsAntialias = true };
            canvas.DrawRoundRect(new SKRoundRect(new SKRect(shellLeft + 16, shellBottom - slotH - 6, shellLeft + 16 + slotW, shellBottom - 6), 3f), slotPaint);
        }
        else if (p.IsArcade)
        {
            // Arcade marquee banner bar across top
            float marqH = isPreview ? 6f : 12f;
            using var marqPaint = new SKPaint { Color = p.AccentColor.WithAlpha(180), IsAntialias = true };
            canvas.DrawRoundRect(new SKRoundRect(new SKRect(shellLeft + 14, shellTop + 4, shellRight - 14, shellTop + 4 + marqH), 3f), marqPaint);
        }

        // 5. Outer 3D Bevel Rim
        using (var rimPaint = new SKPaint
        {
            Style = SKPaintStyle.Stroke,
            StrokeWidth = p.IsNeon ? 2.2f : 1.5f,
            IsAntialias = true,
            Color = p.IsNeon ? p.AccentColor : new SKColor(255, 255, 255, 115)
        })
        {
            var inset = shellRect;
            inset.Inflate(-1.5f, -1.5f);
            canvas.DrawRoundRect(new SKRoundRect(inset, Math.Max(4f, rCorner - 1.5f), Math.Max(4f, rCorner - 1.5f)), rimPaint);
        }

        // 6. Recessed Screen CRT / Monitor Bezel
        var bezelRect = new SKRect(sx - bezelPadX, sy - bezelPadTop, sx + sw + bezelPadX, sy + sh + bezelPadBottom);
        var bezelRr = new SKRoundRect(bezelRect, 12f, 12f);

        using (var bezelPaint = new SKPaint { Color = p.BezelInner, IsAntialias = true })
        {
            canvas.DrawRoundRect(bezelRr, bezelPaint);
        }
        using (var bezelRim = new SKPaint
        {
            Color = p.IsNeon ? p.AccentColor : p.BezelOuter,
            Style = SKPaintStyle.Stroke,
            StrokeWidth = p.Form == HardwareShellForm.Aurora ? 2.2f : 1.5f,
            IsAntialias = true
        })
        {
            canvas.DrawRoundRect(bezelRr, bezelRim);
        }

        // 7. Power LED
        float ledX = bezelRect.Left + (isPreview ? 5.5f : 13f);
        float ledY = bezelRect.Top + bezelRect.Height * 0.34f;
        SKColor ledCol = nightDimming ? p.PowerLedColor.WithAlpha(110) : p.PowerLedColor;

        using (var glowPaint = new SKPaint
        {
            Color = ledCol.WithAlpha(nightDimming ? (byte)55 : (byte)165),
            MaskFilter = SKMaskFilter.CreateBlur(SKBlurStyle.Normal, isPreview ? 2.5f : 6.5f),
            IsAntialias = true
        })
        {
            canvas.DrawCircle(ledX, ledY, isPreview ? 3.2f : 6.5f, glowPaint);
        }
        using (var ledCore = new SKPaint { Color = ledCol, IsAntialias = true })
        {
            canvas.DrawCircle(ledX, ledY, isPreview ? 1.6f : 3.1f, ledCore);
        }

        // 8. Authentic Branding inside bottom bezel
        float brandSize = isPreview ? 6.8f : Math.Clamp(bezelPadBottom * 0.44f, 11f, 16f);
        float brandY = bezelRect.Bottom - (isPreview ? 3.5f : bezelPadBottom * 0.28f);
        using (var brandTypeface = SKTypeface.FromFamilyName("Segoe UI", SKFontStyleWeight.Bold, SKFontStyleWidth.Normal, SKFontStyleSlant.Italic))
        using (var brandFont = new SKFont(brandTypeface, brandSize))
        using (var brandPaint = new SKPaint { Color = p.TextColor, IsAntialias = true })
        {
            canvas.DrawText(p.BrandTitle, bezelRect.MidX, brandY, SKTextAlign.Center, brandFont, brandPaint);
        }

        // 9. Recessed Viewport Cutout / Preview Screen Mockup
        var lcdRect = new SKRect(sx, sy, sx + sw, sy + sh);
        if (isPreview)
        {
            using var lcdFill = new SKPaint
            {
                Shader = SKShader.CreateLinearGradient(
                    new SKPoint(lcdRect.Left, lcdRect.Top),
                    new SKPoint(lcdRect.Right, lcdRect.Bottom),
                    [SKColor.Parse("#1E3A5F"), SKColor.Parse("#0F172A")],
                    null,
                    SKShaderTileMode.Clamp),
                IsAntialias = true
            };
            canvas.DrawRect(lcdRect, lcdFill);
            using var dotFont = new SKFont(SKTypeface.Default, 8.5f);
            using var dotPaint = new SKPaint { Color = p.AccentColor, IsAntialias = true };
            string platCode = platform switch
            {
                StormPlatform.Famicom => "FC",
                StormPlatform.Fds => "FDS",
                StormPlatform.Dendy => "DENDY",
                StormPlatform.VsSystem => "VS",
                StormPlatform.PlayChoice10 => "PC10",
                StormPlatform.Nesmaker => "NM",
                _ => "NES",
            };
            canvas.DrawText(platCode, lcdRect.MidX, lcdRect.MidY + 3f, SKTextAlign.Center, dotFont, dotPaint);
        }
        else
        {
            using var lcdCutout = new SKPaint { Color = SKColor.Parse("#05060A"), IsAntialias = false };
            canvas.DrawRect(lcdRect, lcdCutout);
        }

        // 10. Cooling Vent Grille
        if (!isPreview)
        {
            using var spPaint = new SKPaint { Color = new SKColor(0, 0, 0, 145), StrokeWidth = 2.6f, StrokeCap = SKStrokeCap.Round, IsAntialias = true };
            float spX = shellRight - 54f;
            float spY = shellBottom - 22f;
            for (int i = 0; i < 6; i++)
            {
                float ox = i * 7.2f;
                canvas.DrawLine(spX + ox, spY, spX + ox + 5f, spY + 12f, spPaint);
            }
        }

        // 11. Optional Night Dimming Veil
        if (nightDimming && !isPreview)
        {
            using var dimPaint = new SKPaint { Color = new SKColor(4, 6, 12, 105), IsAntialias = true };
            canvas.DrawRoundRect(shellRr, dimPaint);
        }
    }

    private static SKColor MixColor(SKColor a, SKColor b, float t) => new(
        (byte)(a.Red + (b.Red - a.Red) * t),
        (byte)(a.Green + (b.Green - a.Green) * t),
        (byte)(a.Blue + (b.Blue - a.Blue) * t),
        a.Alpha);
}
