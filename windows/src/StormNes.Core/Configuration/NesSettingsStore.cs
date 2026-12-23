// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System.Text.Json;
using System.Text.Json.Serialization;
using System.Text.RegularExpressions;
using StormNes.Core.Native;
using StormNes.Core.Paths;

namespace StormNes.Core.Configuration;

public enum NesConsoleSkin
{
    None = 0,
    FrontLoader = 1,
    TopLoader = 2,
    ActionSet = 3,
    ChallengeSet = 4,
    ZapperOrange = 5,
    MatteBlack = 6,
    GoldEdition = 7,
    TransparentCrystal = 8,
    StormAurora = 9,
    StormStyle = 10,
}

public enum FamicomConsoleSkin
{
    None = 0,
    Hvc001 = 1,
    AvHvc101 = 2,
    TwinRed = 3,
    TwinBlack = 4,
    SharpC1 = 5,
    Titler = 6,
    GoldEdition = 7,
    TransparentCrystal = 8,
    StormAurora = 9,
    StormStyle = 10,
}

public enum FdsConsoleSkin
{
    None = 0,
    RedTwin = 1,
    YellowDisk = 2,
    TwinAn500R = 3,
    TwinAn500B = 4,
    TwinAn505Bk = 5,
    DiskWriter = 6,
    GoldEdition = 7,
    TransparentCrystal = 8,
    StormAurora = 9,
    StormStyle = 10,
}

public enum DendyConsoleSkin
{
    None = 0,
    Classic = 1,
    Junior = 2,
    JuniorII = 3,
    JuniorIvp = 4,
    SuborPro = 5,
    Elephant = 6,
    GoldEdition = 7,
    TransparentCrystal = 8,
    StormAurora = 9,
    StormStyle = 10,
}

public enum VsSystemConsoleSkin
{
    None = 0,
    RedTent = 1,
    UniSystem = 2,
    DualSystem = 3,
    CrimsonArcade = 4,
    SkyBlue = 5,
    SteelCabinet = 6,
    GoldEdition = 7,
    TransparentCrystal = 8,
    StormAurora = 9,
    StormStyle = 10,
}

public enum PlayChoice10ConsoleSkin
{
    None = 0,
    ArcadeCab = 1,
    DualMonitor = 2,
    Countertop = 3,
    MidnightBlue = 4,
    Woodgrain = 5,
    SilverSteel = 6,
    GoldEdition = 7,
    TransparentCrystal = 8,
    StormAurora = 9,
    StormStyle = 10,
}

public enum NesmakerConsoleSkin
{
    None = 0,
    DevKit = 1,
    KazzoBlue = 2,
    IndieOrange = 3,
    PixelGreen = 4,
    SynthPurple = 5,
    CarbonPro = 6,
    GoldEdition = 7,
    TransparentCrystal = 8,
    StormAurora = 9,
    StormStyle = 10,
}

public enum OverlayBezelStyle
{
    None = 0,
    MinimalFrame = 1,
    ClassicBezel = 2,
    GlassDeck = 3,
    RetroPlastic = 4,
    StormNeonDeck = 5,
    CyberGrid = 6,
    ArcadeMarquee = 7,
}

public enum SystemBezelTheme
{
    None = 0,
    HardwareArt = 1,
    ClassicCartridge = 2,
    SuperBorder = 3,
    CyberArcade = 4,
    MuseumDark = 5,
    RetroMagazine = 6,
    CustomPng = 7,
}

public enum OverlayButtonStyle
{
    NesClassic = 0,
    FamicomCrimson = 1,
    FdsRuby = 2,
    DendyRetro = 3,
    ArcadeRedTent = 4,
    ArcadeNeonBlue = 5,
    StormNeon = 6,
    MatteDark = 7,
    CrystalGlass = 8,
    Cyberpunk = 9,
    Sakura = 10,
    CrimsonGold = 11,
    EmeraldMint = 12,
    MinimalBlack = 13,
    SmokedGlass = 14,
    StudioCyan = 15,
}

public enum NesScaleMode
{
    AspectFit = 0,
    IntegerPixelPerfect = 1,
    StretchFill = 2,
}

public sealed class ScreenRectSettings
{
    public bool UseCustom { get; set; } = false;
    public int ScreenPreset { get; set; } = 0;
    public bool HideSkinInFullscreen { get; set; } = true;
    public float CenterX { get; set; } = 0.50f;
    public float CenterY { get; set; } = 0.46f;
    public float WidthFraction { get; set; } = 0.84f;
    public float HeightFraction { get; set; } = 0.80f;
    public int RotationDeg { get; set; } = 0;
}

public sealed class SystemOverlayProfile
{
    public OverlayBezelStyle OverlayLayout { get; set; } = OverlayBezelStyle.GlassDeck;
    public OverlayButtonStyle ButtonStyle { get; set; } = OverlayButtonStyle.StormNeon;
    public StormVideoFilter LcdFilter { get; set; } = StormVideoFilter.CrtScanlines;
    public string RetroArchShaderPath { get; set; } = string.Empty;
    public float Opacity { get; set; } = 0.88f;
    public float Scale { get; set; } = 1.0f;
    public bool ShowControlsDeck { get; set; } = true;
    public bool ShowPlatformActions { get; set; } = true;
    public bool SeparateABButtons { get; set; } = false;
    public int AbSpacingPercent { get; set; } = 128;
    public bool ShowTurboButtons { get; set; } = true;
    public SystemBezelTheme BezelTheme { get; set; } = SystemBezelTheme.None;
    public string CustomBezelPath { get; set; } = string.Empty;
    public int BezelDimmingPercent { get; set; } = 100;
    public ScreenRectSettings ScreenRect { get; set; } = new();
}

public sealed class NesAppSettings
{
    // Appearance & Window
    public string Theme { get; set; } = "STORM MIDNIGHT";
    public string AccentName { get; set; } = "DefaultThemeAccent";
    public string TypographyName { get; set; } = "Inter";
    public string Language { get; set; } = "ru";
    public double UiScaleFactor { get; set; } = 0.0;
    public double WindowWidth { get; set; } = 1320;
    public double WindowHeight { get; set; } = 840;
    public bool WindowMaximized { get; set; } = false;
    public bool UiTactileAudioEnabled { get; set; } = true;
    public bool MinimizeToTrayOnClose { get; set; } = true;
    public bool AutoCheckUpdates { get; set; } = true;
    public string DefaultUpdateSource { get; set; } = "ask";
    [JsonIgnore]
    public int DefaultUpdateSourceSetting
    {
        get => string.Equals(DefaultUpdateSource, "github", StringComparison.OrdinalIgnoreCase)
            ? 2
            : (string.Equals(DefaultUpdateSource, "ask", StringComparison.OrdinalIgnoreCase) ? 0 : 1);
        set => DefaultUpdateSource = value switch
        {
            0 => "ask",
            2 => "github",
            _ => "storm",
        };
    }
    public bool AutoCheckGameUpdates { get; set; } = true;
    public string SkippedUpdateVersion { get; set; } = string.Empty;
    public bool Show3DBootSplash { get; set; } = false;
    public bool AutoFetchCovers { get; set; } = false;
    public bool ShowTranslateButton { get; set; } = false; // Hidden by default

    // Badges & Covers
    public bool ShowLibretroCovers { get; set; } = true;
    public bool ShowRaCovers { get; set; } = false;
    public bool ShowPlatformBadge { get; set; } = false;
    public bool ShowRegionBadge { get; set; } = true;
    public bool ShowHardwareBadges { get; set; } = true;
    public bool ShowRaBadge { get; set; } = true;
    public int UiBadgeDefaultsVersion { get; set; } = 0;

    // Hardware Optimization & 5-Profile STORM COMPILER
    public StormOptimizationProfile OptimizationProfile { get; set; } = StormOptimizationProfile.Balanced;
    public bool EnableStormCompiler { get; set; } = true;
    public int StormCompilerMode { get; set; } = (int)StormNes.Core.Native.StormCompilerMode.Auto; // 0..5

    // NES / Famicom / FDS / Dendy Hardware & Peripherals
    public StormNesRegion RegionMode { get; set; } = StormNesRegion.Auto;
    public StormNesPalette NesPalette { get; set; } = StormNesPalette.Default;
    public bool RemoveSpriteLimit { get; set; } = false;
    public int OverclockMode { get; set; } = 0; // 0=Off, 1=2x Postrender, 2=2x VBlank
    public int ExpAudioVrc6 { get; set; } = 100;
    public int ExpAudioVrc7 { get; set; } = 100;
    public int ExpAudioFds { get; set; } = 100;
    public int ExpAudioMmc5 { get; set; } = 100;
    public int ExpAudioN163 { get; set; } = 100;
    public int FourScoreMode { get; set; } = 0; // 0=Auto, 1=On, 2=Off
    public int ZapperMode { get; set; } = 0; // 0=Auto, 1=Port2 Zapper, 2=Off
    public bool FdsAutoInsert { get; set; } = true;
    public string BiosFdsPath { get; set; } = string.Empty;
    public bool OverscanCrop { get; set; } = false;

    public int RunAheadFrames { get; set; } = 0;
    public bool RewindEnabled { get; set; } = true;
    public int RewindBufferMb { get; set; } = 16;
    public int RewindInterval { get; set; } = 1;
    public float RewindSpeedMultiplier { get; set; } = 1.0f;
    public float FastForwardMultiplier { get; set; } = 3.0f;
    public bool SwapPlayer1And2Ports { get; set; } = false;
    public bool ShowTouchControls { get; set; } = true;
    public bool HideTouchOnGamepad { get; set; } = true;
    public string FastForwardMode { get; set; } = "toggle";
    public bool ScreenViewLocked { get; set; } = false;

    // Video & Shaders
    public int GraphicsBackend { get; set; } = 1; // 0=OpenGL, 1=Vulkan
    public StormColorCorrectionMode ColorCorrectionMode { get; set; } = StormColorCorrectionMode.Disabled;
    public StormVideoFilter VideoFilter { get; set; } = StormVideoFilter.CrtScanlines;
    public int FsrSharpness { get; set; } = 65;
    public int FsrQualityMode { get; set; } = 1;
    public bool FrameGeneration { get; set; } = false;
    public int Depth3dMode { get; set; } = 0;
    public int Depth3dStrength { get; set; } = 50;
    public NesScaleMode ScaleMode { get; set; } = NesScaleMode.AspectFit;
    public int ResolutionScale { get; set; } = 1;
    public StormUpscaleMode UpscaleMode { get; set; } = StormUpscaleMode.None;
    public int CpuOverclockPct { get; set; } = 100;
    public int FrameSkip { get; set; } = 0;
    public bool ShowFpsOverlay { get; set; } = false;

    // Audio & 6-Channel Mixer
    public StormAudioHighpassMode AudioHighpassMode { get; set; } = StormAudioHighpassMode.Accurate;
    public StormAudioInterpMode AudioInterpMode { get; set; } = StormAudioInterpMode.Hermite;
    public float MasterVolume { get; set; } = 1.0f;
    public float[] ChannelVolumes { get; set; } = [1.0f, 1.0f, 1.0f, 1.0f, 1.0f, 1.0f];
    public bool DynamicRateControl { get; set; } = true;
    public float DrcMaxSkew { get; set; } = 0.005f;
    public bool AudioMuted { get; set; } = false;
    public int StereoPanoramaLevel { get; set; } = 0;
    public string TvCalibrationMode { get; set; } = "off";
    public bool TvCalibrationAsBackground { get; set; } = false;
    public double TvCalibrationOpacity { get; set; } = -1.0;
    public bool ShowStatusBarSpeed { get; set; } = true;
    public bool ShowStatusBarFps { get; set; } = true;
    public bool ShowStatusBarFrametime { get; set; } = true;
    public bool ShowStatusBarRam { get; set; } = true;
    public bool MuteAudioOnFastForward { get; set; } = false;

    // Independent Per-System 3D Console Skins (OFF by default; 10 per platform = 70 total)
    public bool ConsoleSkinEnabled { get; set; } = false;
    public NesConsoleSkin NesConsoleSkin { get; set; } = NesConsoleSkin.FrontLoader;
    public FamicomConsoleSkin FamicomConsoleSkin { get; set; } = FamicomConsoleSkin.Hvc001;
    public FdsConsoleSkin FdsConsoleSkin { get; set; } = FdsConsoleSkin.RedTwin;
    public DendyConsoleSkin DendyConsoleSkin { get; set; } = DendyConsoleSkin.Classic;
    public VsSystemConsoleSkin VsSystemConsoleSkin { get; set; } = VsSystemConsoleSkin.RedTent;
    public PlayChoice10ConsoleSkin PlayChoice10ConsoleSkin { get; set; } = PlayChoice10ConsoleSkin.ArcadeCab;
    public NesmakerConsoleSkin NesmakerConsoleSkin { get; set; } = NesmakerConsoleSkin.DevKit;
    public bool SkinNightDimming { get; set; } = false;

    // Independent Per-System Overlay Profiles across all 7 platforms
    public SystemOverlayProfile NesOverlayProfile { get; set; } = new()
    {
        OverlayLayout = OverlayBezelStyle.ClassicBezel,
        ButtonStyle = OverlayButtonStyle.NesClassic,
        LcdFilter = StormVideoFilter.Nearest,
    };

    public SystemOverlayProfile FamicomOverlayProfile { get; set; } = new()
    {
        OverlayLayout = OverlayBezelStyle.GlassDeck,
        ButtonStyle = OverlayButtonStyle.FamicomCrimson,
        LcdFilter = StormVideoFilter.Nearest,
    };

    public SystemOverlayProfile FdsOverlayProfile { get; set; } = new()
    {
        OverlayLayout = OverlayBezelStyle.RetroPlastic,
        ButtonStyle = OverlayButtonStyle.FdsRuby,
        LcdFilter = StormVideoFilter.Nearest,
    };

    public SystemOverlayProfile DendyOverlayProfile { get; set; } = new()
    {
        OverlayLayout = OverlayBezelStyle.ClassicBezel,
        ButtonStyle = OverlayButtonStyle.DendyRetro,
        LcdFilter = StormVideoFilter.Nearest,
    };

    public SystemOverlayProfile VsSystemOverlayProfile { get; set; } = new()
    {
        OverlayLayout = OverlayBezelStyle.ArcadeMarquee,
        ButtonStyle = OverlayButtonStyle.ArcadeRedTent,
        LcdFilter = StormVideoFilter.Nearest,
    };

    public SystemOverlayProfile PlayChoice10OverlayProfile { get; set; } = new()
    {
        OverlayLayout = OverlayBezelStyle.CyberGrid,
        ButtonStyle = OverlayButtonStyle.ArcadeNeonBlue,
        LcdFilter = StormVideoFilter.Nearest,
    };

    public SystemOverlayProfile NesmakerOverlayProfile { get; set; } = new()
    {
        OverlayLayout = OverlayBezelStyle.StormNeonDeck,
        ButtonStyle = OverlayButtonStyle.StormNeon,
        LcdFilter = StormVideoFilter.Nearest,
    };

    // Peripherals, Turbo & Right Stick
    public int TurboRateHz { get; set; } = 15;
    public bool XInputXYAsTurbo { get; set; } = true;
    public bool Player2XInputXYAsTurbo { get; set; } = true;
    public int Player1DeadzonePercent { get; set; } = 25;
    public int Player2DeadzonePercent { get; set; } = 25;
    public string RightStickLeftAction { get; set; } = "FastForward";
    public string RightStickRightAction { get; set; } = "Rewind";
    public string RightStickUpAction { get; set; } = "None";
    public string RightStickDownAction { get; set; } = "None";

    public Dictionary<string, string> XInputHotkeyBindings { get; set; } = CreateDefaultXInputHotkeyBindings();

    public static Dictionary<string, string> CreateDefaultXInputHotkeyBindings() => new()
    {
        ["OpenMenu"] = "",
        ["FastForward"] = "RS_LEFT",
        ["HoldFastForward"] = "",
        ["Rewind"] = "RS_RIGHT",
        ["QuickSave"] = "",
        ["QuickLoad"] = "",
        ["SlotPrev"] = "",
        ["SlotNext"] = "",
        ["Screenshot"] = "",
        ["Reset"] = "",
        ["Mute"] = "",
        ["VolumeUp"] = "",
        ["VolumeDown"] = "",
        ["ToggleTouchControls"] = "",
        ["LockScreenView"] = "",
    };

    public Dictionary<string, string> KeyBindings { get; set; } = new()
    {
        ["Up"] = "Up",
        ["Down"] = "Down",
        ["Left"] = "Left",
        ["Right"] = "Right",
        ["A"] = "X",
        ["B"] = "Z",
        ["TurboA"] = "V",
        ["TurboB"] = "B",
        ["Start"] = "Return",
        ["Select"] = "Back",
        ["DiskFlip"] = "Q",
        ["DiskEject"] = "E",
        ["Mic"] = "M",
        ["Coin"] = "C",
        ["Power"] = "Enter",
        ["FastForward"] = "Space",
        ["HoldFastForward"] = "Tab",
        ["OpenMenu"] = "F1",
        ["ToggleTouchControls"] = "F2",
        ["LockScreenView"] = "F3",
        ["Rewind"] = "R",
        ["QuickSave"] = "F5",
        ["QuickLoad"] = "F8",
    };

    // RetroAchievements
    public string RetroAchievementsUsername { get; set; } = string.Empty;
    public string RetroAchievementsToken { get; set; } = string.Empty;
    public bool RetroAchievementsHardcoreMode { get; set; } = false;
    public bool RetroAchievementsEnabled { get; set; } = true;
    public bool RetroAchievementsRichPresence { get; set; } = true;
    public bool RetroAchievementsEncoreMode { get; set; } = false;
    public bool RetroAchievementsUnofficial { get; set; } = false;
    public bool RetroAchievementsNotifications { get; set; } = true;
    public bool RetroAchievementsLeaderboards { get; set; } = true;
    public bool RetroAchievementsShowLeaderboardPopups { get; set; } = true;
    public bool RetroAchievementsProgressIndicators { get; set; } = true;
    public bool RetroAchievementsChallengeIndicators { get; set; } = true;
    public int RetroAchievementsPoints { get; set; } = 0;
    public int RetroAchievementsSoftcorePoints { get; set; } = 0;
    public int RetroAchievementsRank { get; set; } = 0;

    // Library
    public List<string> RomDirectories { get; set; } = [];
    public List<string> FavoriteRoms { get; set; } = [];
    public List<string> RecentRoms { get; set; } = [];
    public bool SgwDirectPlayEnabled { get; set; } = false;
    public List<string> CloudFavoriteKeys { get; set; } = [];

    public SystemOverlayProfile GetOverlayProfileForPlatform(StormPlatform platform) => platform switch
    {
        StormPlatform.Famicom => FamicomOverlayProfile,
        StormPlatform.Fds => FdsOverlayProfile,
        StormPlatform.Dendy => DendyOverlayProfile,
        StormPlatform.VsSystem => VsSystemOverlayProfile,
        StormPlatform.PlayChoice10 => PlayChoice10OverlayProfile,
        StormPlatform.Nesmaker => NesmakerOverlayProfile,
        _ => NesOverlayProfile,
    };

    public string GetActiveSkinName(StormPlatform platform) => platform switch
    {
        StormPlatform.Famicom => FamicomConsoleSkin.ToString(),
        StormPlatform.Fds => FdsConsoleSkin.ToString(),
        StormPlatform.Dendy => DendyConsoleSkin.ToString(),
        StormPlatform.VsSystem => VsSystemConsoleSkin.ToString(),
        StormPlatform.PlayChoice10 => PlayChoice10ConsoleSkin.ToString(),
        StormPlatform.Nesmaker => NesmakerConsoleSkin.ToString(),
        _ => NesConsoleSkin.ToString(),
    };
}

public sealed class NesRomRecord
{
    public string FilePath { get; set; } = string.Empty;
    public string FileName { get; set; } = string.Empty;
    public StormPlatform Platform { get; set; } = StormPlatform.Nes;
    public string Title { get; set; } = string.Empty;
    public string GameCode { get; set; } = string.Empty;
    public string Maker { get; set; } = string.Empty;
    public string Region { get; set; } = "WW";
    public uint Crc32 { get; set; }
    public string Md5 { get; set; } = string.Empty;
    public uint RomSize { get; set; }
    public StormHwFlags HardwareFlags { get; set; } = StormHwFlags.None;
    public int Mapper { get; set; }
    public int PrgKb { get; set; }
    public int ChrKb { get; set; }
    public string ActiveCoreHint { get; set; } = string.Empty;
    public string RaHash { get; set; } = string.Empty;
    public int RaGameId { get; set; }
    public string? CoverLocalPath { get; set; }
    public bool IsFavorite { get; set; }
    public int PlayCount { get; set; }
    public long PlayTimeSeconds { get; set; }
    public DateTime? LastPlayedUtc { get; set; }

    public StormVideoFilter? OverrideVideoFilter { get; set; }
    public NesScaleMode? OverrideScaleMode { get; set; }
    public float? OverrideFastForwardMultiplier { get; set; }
    public bool? OverrideRewindEnabled { get; set; }
    public float? OverrideRewindSpeedMultiplier { get; set; }

    [JsonIgnore]
    public bool IsCloudSgw { get; set; }

    [JsonIgnore]
    public int SgwGameId { get; set; }

    [JsonIgnore]
    public int SgwReleaseId { get; set; }

    [JsonIgnore]
    public string SgwDownloadUrl { get; set; } = string.Empty;

    [JsonIgnore]
    public List<string> SgwFallbackUrls { get; set; } = [];

    [JsonIgnore]
    public string SgwCoverUrl { get; set; } = string.Empty;

    [JsonIgnore]
    public string SgwVersion { get; set; } = string.Empty;

    [JsonIgnore]
    public bool SgwIsStormTeam { get; set; }

    [JsonIgnore]
    public string SgwTranslator { get; set; } = string.Empty;

    [JsonIgnore]
    public string StorageKey => IsCloudSgw && SgwGameId > 0
        ? $"sgw_{(int)Platform}_{SgwGameId}"
        : (!string.IsNullOrWhiteSpace(FileName) ? FileName : GameCode);

    [JsonIgnore]
    public string Crc32Hex => $"{Crc32:X8}";

    [JsonIgnore]
    public string PlatformShortName => Platform.GetDisplayName();

    [JsonIgnore]
    public string RegionBadgeCode => (Region ?? string.Empty).Trim().ToUpperInvariant() switch
    {
        "USA" or "US" or "U" => "USA",
        "EUROPE" or "EUR" or "EU" or "E" => "EUR",
        "JAPAN" or "JPN" or "JP" or "J" => "JPN",
        "RUSSIA" or "RUS" or "RU" or "R" => "RUS",
        "KOREA" or "KOR" or "KR" => "KOR",
        "CHINA" or "CHN" or "CN" => "CHN",
        "GERMANY" or "GER" or "DE" => "GER",
        "FRANCE" or "FRA" or "FR" => "FRA",
        "ITALY" or "ITA" or "IT" => "ITA",
        "SPAIN" or "SPA" or "ES" => "SPA",
        "AUSTRALIA" or "AUS" or "AU" => "AUS",
        "TAIWAN" or "TWN" or "TW" => "TWN",
        _ => "WW",
    };

    private static readonly Regex s_yearTagRegex = new(@"\s*[\(\[]\s*(?:19|20)\d{2}\b.*", RegexOptions.Compiled);
    private static readonly Regex s_metaTagRegex = new(@"\s*[\(\[].*", RegexOptions.Compiled);

    public string GetDisplayTitle()
    {
        string? arcadeTitle = ArcadeTitleResolver.ResolveOrNull(FileName);
        if (!string.IsNullOrWhiteSpace(arcadeTitle)) return arcadeTitle;
        string fileTitle = Path.GetFileNameWithoutExtension(FileName);
        if (!string.IsNullOrWhiteSpace(fileTitle)) return fileTitle;
        return !string.IsNullOrWhiteSpace(Title) ? Title : GameCode;
    }

    public string GetCleanTitleBeforeYear()
    {
        string raw = GetDisplayTitle();
        if (string.IsNullOrWhiteSpace(raw)) return raw;
        string cleaned = s_yearTagRegex.IsMatch(raw)
            ? s_yearTagRegex.Replace(raw, string.Empty)
            : s_metaTagRegex.Replace(raw, string.Empty);
        cleaned = cleaned.Trim().TrimEnd('-', '_').Trim();
        return string.IsNullOrWhiteSpace(cleaned) ? raw : cleaned;
    }
}

public sealed class NesCheatEntry
{
    public string Name { get; set; } = string.Empty;
    public string Code { get; set; } = string.Empty;
    public bool Enabled { get; set; } = true;
}

public sealed class RetroAchievementsQueueItem
{
    public string ItemType { get; set; } = "achievement";
    public int AchievementId { get; set; }
    public int LeaderboardId { get; set; }
    public int Score { get; set; }
    public bool Hardcore { get; set; }
    public string GameHash { get; set; } = string.Empty;
    public string Username { get; set; } = string.Empty;
    public DateTime TimestampUtc { get; set; } = DateTime.UtcNow;
}

[JsonSourceGenerationOptions(WriteIndented = true)]
[JsonSerializable(typeof(NesAppSettings))]
[JsonSerializable(typeof(SystemOverlayProfile))]
[JsonSerializable(typeof(ScreenRectSettings))]
[JsonSerializable(typeof(NesConsoleSkin))]
[JsonSerializable(typeof(FamicomConsoleSkin))]
[JsonSerializable(typeof(FdsConsoleSkin))]
[JsonSerializable(typeof(DendyConsoleSkin))]
[JsonSerializable(typeof(VsSystemConsoleSkin))]
[JsonSerializable(typeof(PlayChoice10ConsoleSkin))]
[JsonSerializable(typeof(NesmakerConsoleSkin))]
[JsonSerializable(typeof(OverlayButtonStyle))]
[JsonSerializable(typeof(List<NesRomRecord>))]
[JsonSerializable(typeof(List<NesCheatEntry>))]
[JsonSerializable(typeof(List<RetroAchievementsQueueItem>))]
internal partial class NesJsonContext : JsonSerializerContext
{
}

public static class NesSettingsStore
{
    public static NesAppSettings Load()
    {
        StormNesPaths.EnsureDirectories();
        string path = StormNesPaths.SettingsFilePath;
        if (File.Exists(path))
        {
            try
            {
                string json = File.ReadAllText(path);
                var loaded = JsonSerializer.Deserialize(json, NesJsonContext.Default.NesAppSettings);
                if (loaded != null)
                {
                    Normalize(loaded);
                    bool changed = AutoWireDefaultBiosPaths(loaded);
                    MigrateBadgeDefaultsIfNeeded(loaded);
                    if (changed) Save(loaded);
                    return loaded;
                }
            }
            catch (Exception ex)
            {
                Console.Error.WriteLine($"[NesSettingsStore] Notice: Failed reading settings.json: {ex.Message}");
            }
        }

        var fresh = new NesAppSettings();
        Normalize(fresh);
        AutoWireDefaultBiosPaths(fresh);
        MigrateBadgeDefaultsIfNeeded(fresh);
        return fresh;
    }

    private static bool AutoWireDefaultBiosPaths(NesAppSettings settings)
    {
        if (string.IsNullOrWhiteSpace(settings.BiosFdsPath) || !File.Exists(settings.BiosFdsPath))
        {
            string resolved = StormNesPaths.ResolveDefaultFdsBiosPath();
            if (!string.IsNullOrWhiteSpace(resolved) &&
                !string.Equals(settings.BiosFdsPath, resolved, StringComparison.OrdinalIgnoreCase))
            {
                settings.BiosFdsPath = resolved;
                return true;
            }
        }
        return false;
    }

    private static void MigrateBadgeDefaultsIfNeeded(NesAppSettings settings)
    {
        if (settings.UiBadgeDefaultsVersion < 1)
        {
            settings.ShowPlatformBadge = false;
            settings.ShowRegionBadge = true;
            settings.ShowHardwareBadges = true;
            settings.ShowRaBadge = true;
            settings.UiBadgeDefaultsVersion = 2;
            Save(settings);
        }
        else if (settings.UiBadgeDefaultsVersion < 2)
        {
            settings.ShowPlatformBadge = false;
            settings.UiBadgeDefaultsVersion = 2;
            Save(settings);
        }
    }

    public static string SerializeToJson(NesAppSettings settings)
        => JsonSerializer.Serialize(settings, NesJsonContext.Default.NesAppSettings);

    public static NesAppSettings? DeserializeFromJson(string json)
        => JsonSerializer.Deserialize(json, NesJsonContext.Default.NesAppSettings);

    public static void CopyInto(NesAppSettings source, NesAppSettings target)
    {
        foreach (var prop in typeof(NesAppSettings).GetProperties(System.Reflection.BindingFlags.Public | System.Reflection.BindingFlags.Instance))
        {
            if (prop.CanRead && prop.CanWrite)
            {
                try { prop.SetValue(target, prop.GetValue(source)); } catch { }
            }
        }
    }

    public static void Save(NesAppSettings settings)
    {
        try
        {
            Normalize(settings);
            StormNesPaths.EnsureDirectories();
            string json = JsonSerializer.Serialize(settings, NesJsonContext.Default.NesAppSettings);
            File.WriteAllText(StormNesPaths.SettingsFilePath, json);
        }
        catch (Exception ex)
        {
            Console.Error.WriteLine($"[NesSettingsStore] Warning: Failed saving settings.json: {ex.Message}");
        }
    }

    public static void SyncRightStickAndXInputHotkeys(NesAppSettings s, bool fromRightStickCombos = false)
    {
        s.XInputHotkeyBindings ??= new Dictionary<string, string>();
        var defaults = NesAppSettings.CreateDefaultXInputHotkeyBindings();
        foreach (var kv in defaults)
        {
            s.XInputHotkeyBindings.TryAdd(kv.Key, kv.Value);
        }

        string[] hotkeyRsActions = ["Rewind", "FastForward", "HoldFastForward", "QuickSave", "QuickLoad"];
        string ApplyRsDirection(string dirToken, string dirAction)
        {
            bool isHotkeyRsAction = Array.Exists(hotkeyRsActions, a => string.Equals(a, dirAction, StringComparison.OrdinalIgnoreCase));
            if (fromRightStickCombos)
            {
                foreach (var kv in s.XInputHotkeyBindings.ToList())
                {
                    if (string.Equals(kv.Value, dirToken, StringComparison.OrdinalIgnoreCase))
                        s.XInputHotkeyBindings[kv.Key] = string.Empty;
                }
                if (isHotkeyRsAction)
                {
                    s.XInputHotkeyBindings[dirAction] = dirToken;
                }
                return dirAction;
            }

            string? boundAct = null;
            foreach (var kv in s.XInputHotkeyBindings)
            {
                if (string.Equals(kv.Value, dirToken, StringComparison.OrdinalIgnoreCase))
                {
                    boundAct = kv.Key;
                    break;
                }
            }
            if (!string.IsNullOrWhiteSpace(boundAct))
            {
                return boundAct;
            }
            if (isHotkeyRsAction)
            {
                if (!s.XInputHotkeyBindings.TryGetValue(dirAction, out string? existing) ||
                    string.IsNullOrWhiteSpace(existing) ||
                    !string.Equals(existing, dirToken, StringComparison.OrdinalIgnoreCase))
                {
                    return "None";
                }
            }
            return dirAction;
        }

        s.RightStickLeftAction = ApplyRsDirection("RS_LEFT", s.RightStickLeftAction);
        s.RightStickRightAction = ApplyRsDirection("RS_RIGHT", s.RightStickRightAction);
        s.RightStickUpAction = ApplyRsDirection("RS_UP", s.RightStickUpAction);
        s.RightStickDownAction = ApplyRsDirection("RS_DOWN", s.RightStickDownAction);
    }

    private static void Normalize(NesAppSettings s)
    {
        if (s.ChannelVolumes == null || s.ChannelVolumes.Length != 6)
        {
            s.ChannelVolumes = [1.0f, 1.0f, 1.0f, 1.0f, 1.0f, 1.0f];
        }
        s.NesOverlayProfile ??= new SystemOverlayProfile { ButtonStyle = OverlayButtonStyle.NesClassic };
        s.FamicomOverlayProfile ??= new SystemOverlayProfile { ButtonStyle = OverlayButtonStyle.FamicomCrimson };
        s.FdsOverlayProfile ??= new SystemOverlayProfile { ButtonStyle = OverlayButtonStyle.FdsRuby };
        s.DendyOverlayProfile ??= new SystemOverlayProfile { ButtonStyle = OverlayButtonStyle.DendyRetro };
        s.VsSystemOverlayProfile ??= new SystemOverlayProfile { ButtonStyle = OverlayButtonStyle.ArcadeRedTent };
        s.PlayChoice10OverlayProfile ??= new SystemOverlayProfile { ButtonStyle = OverlayButtonStyle.ArcadeNeonBlue };
        s.NesmakerOverlayProfile ??= new SystemOverlayProfile { ButtonStyle = OverlayButtonStyle.StormNeon };
        foreach (var plat in new[]
        {
            StormPlatform.Nes, StormPlatform.Famicom, StormPlatform.Fds,
            StormPlatform.Dendy, StormPlatform.VsSystem, StormPlatform.PlayChoice10, StormPlatform.Nesmaker
        })
        {
            s.GetOverlayProfileForPlatform(plat).ScreenRect ??= new ScreenRectSettings();
        }
        s.GraphicsBackend = Math.Clamp(s.GraphicsBackend, 0, 1);
        s.ResolutionScale = Math.Clamp(s.ResolutionScale, 1, 4);
        s.FsrSharpness = Math.Clamp(s.FsrSharpness, 0, 100);
        s.FsrQualityMode = Math.Clamp(s.FsrQualityMode, 0, 5);
        s.Depth3dMode = Math.Clamp(s.Depth3dMode, 0, 3);
        s.Depth3dStrength = s.Depth3dStrength <= 37 ? 25 : s.Depth3dStrength <= 62 ? 50 : s.Depth3dStrength <= 87 ? 75 : 100;
        s.CpuOverclockPct = Math.Clamp(s.CpuOverclockPct, 50, 400);
        s.FrameSkip = Math.Clamp(s.FrameSkip, 0, 4);
        s.StormCompilerMode = s.EnableStormCompiler ? Math.Clamp(s.StormCompilerMode, 0, 5) : (int)StormCompilerMode.Accuracy;
        s.ExpAudioVrc6 = Math.Clamp(s.ExpAudioVrc6, 0, 100);
        s.ExpAudioVrc7 = Math.Clamp(s.ExpAudioVrc7, 0, 100);
        s.ExpAudioFds = Math.Clamp(s.ExpAudioFds, 0, 100);
        s.ExpAudioMmc5 = Math.Clamp(s.ExpAudioMmc5, 0, 100);
        s.ExpAudioN163 = Math.Clamp(s.ExpAudioN163, 0, 100);
        s.FourScoreMode = Math.Clamp(s.FourScoreMode, 0, 2);
        s.ZapperMode = Math.Clamp(s.ZapperMode, 0, 2);
        s.OverclockMode = Math.Clamp(s.OverclockMode, 0, 2);
        s.KeyBindings ??= new Dictionary<string, string>();
        s.KeyBindings.TryAdd("DiskFlip", "Q");
        s.KeyBindings.TryAdd("DiskEject", "E");
        s.KeyBindings.TryAdd("Mic", "M");
        s.KeyBindings.TryAdd("Coin", "C");
        s.KeyBindings.TryAdd("Power", "Enter");
        s.KeyBindings.TryAdd("TurboA", "V");
        s.KeyBindings.TryAdd("TurboB", "B");
        s.TurboRateHz = Math.Clamp(s.TurboRateHz, 5, 30);
        if (string.IsNullOrWhiteSpace(s.RightStickLeftAction)) s.RightStickLeftAction = "FastForward";
        if (string.IsNullOrWhiteSpace(s.RightStickRightAction)) s.RightStickRightAction = "Rewind";
        if (string.IsNullOrWhiteSpace(s.RightStickUpAction)) s.RightStickUpAction = "None";
        if (string.IsNullOrWhiteSpace(s.RightStickDownAction)) s.RightStickDownAction = "None";
        NesSettingsStore.SyncRightStickAndXInputHotkeys(s, fromRightStickCombos: false);
        s.RomDirectories ??= [];
        s.FavoriteRoms ??= [];
        s.RecentRoms ??= [];
        s.StereoPanoramaLevel = Math.Clamp(s.StereoPanoramaLevel, 0, 12);
        s.TvCalibrationMode = string.IsNullOrWhiteSpace(s.TvCalibrationMode) ? "off" : s.TvCalibrationMode.Trim().ToLowerInvariant();
        if (double.IsNaN(s.TvCalibrationOpacity) || double.IsInfinity(s.TvCalibrationOpacity))
            s.TvCalibrationOpacity = -1.0;
        else if (s.TvCalibrationOpacity >= 0.0)
            s.TvCalibrationOpacity = Math.Clamp(s.TvCalibrationOpacity, 0.05, 1.0);
        s.DefaultUpdateSource = string.Equals(s.DefaultUpdateSource, "github", StringComparison.OrdinalIgnoreCase)
            ? "github"
            : (string.Equals(s.DefaultUpdateSource, "ask", StringComparison.OrdinalIgnoreCase) ? "ask" : "storm");
    }
}
