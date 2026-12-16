// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia.Media;
using StormNes.Core.Configuration;
using StormNes.Core.Engine;
using StormNes.Core.Library;
using StormNes.Core.Localization;
using StormNes.Core.Native;
using StormNes.Core.Subsystems;

namespace StormNes.UI.Common;

public enum NavSectionKind
{
    Library = 0,
    Favorites = 1,
    Recent = 2,
    SkinsAndOverlays = 3,
    Achievements = 4,
    Settings = 5,
    Catalog = 6,
    Netplay = 7,
    Stats = 8,
}

public enum NesViewMode
{
    BentoCards = 0,
    CollectorTable = 1,
}

public sealed class StormNesUiState
{
    private static readonly Lazy<StormNesUiState> s_instance = new(() => new StormNesUiState());
    public static StormNesUiState Instance => s_instance.Value;

    public NesAppSettings Settings { get; }
    public NesRomLibrary Library { get; }
    public NesEmulatorSession Emulator { get; }
    public NesCheatService Cheats { get; }
    public RetroAchievementsService RetroAchievements { get; }
    public SgwCatalogService CatalogService { get; }

    public IReadOnlyList<SgwCatalogGame> CatalogGames { get; private set; } = [];
    public IReadOnlyDictionary<string, SgwGameUpdateInfo> AvailableRomUpdates { get; private set; } =
        new Dictionary<string, SgwGameUpdateInfo>(StringComparer.OrdinalIgnoreCase);

    public NavSectionKind ActiveNavSection { get; private set; } = NavSectionKind.Library;
    public NesPlatformFilter ActiveFilter { get; private set; } = NesPlatformFilter.All;
    public string? ActiveModFilter { get; private set; }
    public NesSortMode ActiveSort { get; private set; } = NesSortMode.Title;
    public NesViewMode ActiveViewMode { get; private set; } = NesViewMode.BentoCards;
    public string SearchQuery { get; private set; } = string.Empty;

    private readonly object _metricsLock = new();
    private NesFrameMetrics _lastMetrics;

    public NesRomRecord? SelectedRom { get; private set; }
    public bool IsEmulationActive { get; private set; }
    public bool IsPaused { get; private set; }
    public bool IsHiddenToTray { get; private set; }
    public bool IsFullscreen { get; private set; }
    public NesFrameMetrics LastMetrics
    {
        get { lock (_metricsLock) return _lastMetrics; }
        set { lock (_metricsLock) _lastMetrics = value; }
    }

    public event Action? StateChanged;
    public event Action<NesRomRecord?>? RomSelected;
    public event Action<NesRomRecord>? EmulationStarted;
    public event Action? EmulationStopped;
    public event Action<NavSectionKind>? NavSectionChanged;
    public event Action? FilterChanged;
    public event Action? SkinOrOverlayChanged;
    public event Action? UiScaleChanged;
    public event Action? FullscreenToggled;
    public event Action<bool>? FullscreenChanged;
    public event Action<bool>? UpdateCheckRequested;
    public event Action<NesRomRecord, int>? RomModalRequested;
    public event Action<NesRomRecord>? CoverViewerRequested;
    public event Action<bool>? HiddenToTrayChanged;
    public event Action? SettingsSaved;
    public event Action<string>? StatusNotification;
    public event Action? RomUpdatesChanged;
    public event Action<int>? SettingsTabRequested;
    public event Action<int?>? OpenSettingsWindowRequested;
    public void RequestOpenSettingsWindow(int? tabIndex = null) => OpenSettingsWindowRequested?.Invoke(tabIndex);
    public event Action? CatalogUpdatesRequested;
    public event Action<NesRomRecord>? DeleteRomRequested;
    public event Action<NesRomRecord>? CloudLaunchRequested;

    public void RequestDeleteRom(NesRomRecord rom) => DeleteRomRequested?.Invoke(rom);
    public void RequestCloudLaunch(NesRomRecord rom) => CloudLaunchRequested?.Invoke(rom);

    public void SetSgwDirectPlayEnabled(bool enabled)
    {
        Settings.SgwDirectPlayEnabled = enabled;
        NesSettingsStore.Save(Settings);
        if (enabled && CatalogGames.Count == 0)
        {
            _ = RefreshCatalogAndUpdatesAsync(forceRefresh: false);
        }
        FilterChanged?.Invoke();
        SettingsSaved?.Invoke();
        StateChanged?.Invoke();
    }

    private StormNesUiState()
    {
        Settings = NesSettingsStore.Load();
        Library = new NesRomLibrary();
        Emulator = new NesEmulatorSession();
        Cheats = new NesCheatService();
        RetroAchievements = new RetroAchievementsService();
        CatalogService = new SgwCatalogService();

        Library.SyncFavoritesAndRecents(Settings);
        SyncServicesFromSettings();

        Library.LibraryChanged += () =>
        {
            Library.SyncFavoritesAndRecents(Settings);
            if (Settings.ShowLibretroCovers)
            {
                _ = Library.PreloadAllMissingCoversAsync();
            }
            void NotifyOnUi()
            {
                if (SelectedRom == null && Library.AllRoms.Count > 0)
                {
                    SelectRom(Library.AllRoms[0]);
                }
                RecomputeLibraryUpdates();
                StateChanged?.Invoke();
            }
            if (Avalonia.Threading.Dispatcher.UIThread.CheckAccess())
            {
                NotifyOnUi();
            }
            else
            {
                Avalonia.Threading.Dispatcher.UIThread.Post(NotifyOnUi);
            }
        };

        Emulator.FrameCompleted += metrics => LastMetrics = metrics;
        Emulator.StatusMessage += msg => NotifyStatus(msg);
    }

    public void SyncServicesFromSettings()
    {
        RetroAchievements.Username = Settings.RetroAchievementsUsername;
        RetroAchievements.Token = Settings.RetroAchievementsToken;
        RetroAchievements.IsHardcoreMode = Settings.RetroAchievementsHardcoreMode;
        RetroAchievements.IsRichPresenceEnabled = Settings.RetroAchievementsRichPresence;
        RetroAchievements.Points = Settings.RetroAchievementsPoints;
        RetroAchievements.SoftcorePoints = Settings.RetroAchievementsSoftcorePoints;
        RetroAchievements.Rank = Settings.RetroAchievementsRank;
        RetroAchievements.IsEnabled = Settings.RetroAchievementsEnabled;
        RetroAchievements.IsEncoreMode = Settings.RetroAchievementsEncoreMode;
        RetroAchievements.IsUnofficialEnabled = Settings.RetroAchievementsUnofficial;
        RetroAchievements.NotificationsEnabled = Settings.RetroAchievementsNotifications;
        RetroAchievements.LeaderboardsEnabled = Settings.RetroAchievementsLeaderboards;
        RetroAchievements.ShowLeaderboardPopups = Settings.RetroAchievementsShowLeaderboardPopups;
    }

    public void SetHardcoreModeFromUi(bool enabled)
    {
        Settings.RetroAchievementsHardcoreMode = enabled;
        if (enabled)
        {
            Settings.RetroAchievementsRichPresence = true;
            Settings.RetroAchievementsLeaderboards = true;
            Settings.RetroAchievementsUnofficial = false;
        }
        SyncServicesFromSettings();
        NesSettingsStore.Save(Settings);
        if (IsEmulationActive)
        {
            Emulator.SetHardcoreMode(enabled, Settings, Cheats, RetroAchievements);
        }
        SettingsSaved?.Invoke();
        StateChanged?.Invoke();
    }

    public void SaveSettings(bool notify = false)
    {
        NesSettingsStore.Save(Settings);
        SyncServicesFromSettings();
        if (IsEmulationActive)
        {
            Emulator.ApplySettings(Settings, RetroAchievements.IsHardcoreMode);
        }
        SettingsSaved?.Invoke();
        SkinOrOverlayChanged?.Invoke();
        if (notify) NotifyStatus(NesLoc.T("UiConfigSaved"));
    }

    public void NotifyStatus(string message) => StatusNotification?.Invoke(message ?? string.Empty);

    public void SelectRom(NesRomRecord? rom)
    {
        SelectedRom = rom;
        if (Avalonia.Threading.Dispatcher.UIThread.CheckAccess())
        {
            RomSelected?.Invoke(rom);
        }
        else
        {
            Avalonia.Threading.Dispatcher.UIThread.Post(() => RomSelected?.Invoke(rom));
        }
        if (rom != null && Settings.ShowLibretroCovers && string.IsNullOrWhiteSpace(rom.CoverLocalPath))
        {
            _ = Library.EnsureCoverArtAsync(rom);
        }
    }

    public void RequestSettingsTab(int tabIndex)
    {
        if (Avalonia.Threading.Dispatcher.UIThread.CheckAccess())
        {
            SettingsTabRequested?.Invoke(tabIndex);
        }
        else
        {
            Avalonia.Threading.Dispatcher.UIThread.Post(() => SettingsTabRequested?.Invoke(tabIndex));
        }
    }

    public void SetNavSection(NavSectionKind section)
    {
        ActiveNavSection = section;
        if (section == NavSectionKind.Favorites)
        {
            ActiveFilter = NesPlatformFilter.Favorites;
            FilterChanged?.Invoke();
        }
        else if (section is NavSectionKind.Library or NavSectionKind.Recent && ActiveFilter == NesPlatformFilter.Favorites)
        {
            ActiveFilter = NesPlatformFilter.All;
            FilterChanged?.Invoke();
        }
        NavSectionChanged?.Invoke(section);
        StateChanged?.Invoke();
    }

    public void SetFilter(NesPlatformFilter filter)
    {
        ActiveFilter = filter;
        if (filter == NesPlatformFilter.All)
        {
            ActiveModFilter = null;
        }
        FilterChanged?.Invoke();
        StateChanged?.Invoke();
    }

    public void SetModFilter(string? modFilter)
    {
        ActiveModFilter = string.Equals(ActiveModFilter, modFilter, StringComparison.OrdinalIgnoreCase)
            ? null
            : (string.IsNullOrWhiteSpace(modFilter) ? null : modFilter);
        FilterChanged?.Invoke();
        StateChanged?.Invoke();
    }

    public void SetSort(NesSortMode sort)
    {
        ActiveSort = sort;
        FilterChanged?.Invoke();
        StateChanged?.Invoke();
    }

    public void SetViewMode(NesViewMode mode)
    {
        ActiveViewMode = mode;
        StateChanged?.Invoke();
    }

    public void SetSearchQuery(string query)
    {
        SearchQuery = query ?? string.Empty;
        FilterChanged?.Invoke();
        StateChanged?.Invoke();
    }

    public void ToggleFavorite(NesRomRecord rom)
    {
        if (rom.IsCloudSgw)
        {
            bool next = !rom.IsFavorite;
            rom.IsFavorite = next;
            Settings.CloudFavoriteKeys.RemoveAll(k => string.Equals(k, rom.FilePath, StringComparison.OrdinalIgnoreCase));
            if (next) Settings.CloudFavoriteKeys.Add(rom.FilePath);
            NesSettingsStore.Save(Settings);
            StateChanged?.Invoke();
            return;
        }
        Library.ToggleFavorite(rom, Settings);
        NesSettingsStore.Save(Settings);
        StateChanged?.Invoke();
    }

    public bool DeleteLocalRom(NesRomRecord rom)
    {
        if (rom.IsCloudSgw || rom.FilePath.StartsWith("sgw://", StringComparison.OrdinalIgnoreCase))
        {
            NotifyStatus(NesLoc.T("ErrDeleteCloudBlocked"));
            return false;
        }
        if (IsEmulationActive && string.Equals(Emulator.ActiveRomKey, rom.StorageKey, StringComparison.OrdinalIgnoreCase))
        {
            StopEmulation();
        }
        string title = rom.GetDisplayTitle();
        bool wasSelected = SelectedRom != null && string.Equals(SelectedRom.FilePath, rom.FilePath, StringComparison.OrdinalIgnoreCase);
        if (!Library.DeleteLocalRom(rom, Settings, out var err))
        {
            NotifyStatus(string.IsNullOrWhiteSpace(err) ? NesLoc.T("ErrDeleteCloudBlocked") : err);
            return false;
        }
        if (wasSelected)
        {
            SelectRom(Library.AllRoms.FirstOrDefault());
        }
        RecomputeLibraryUpdates();
        NotifyStatus(NesLoc.Format("ToastGameDeletedFmt", title));
        StateChanged?.Invoke();
        return true;
    }

    public bool StartEmulation(NesRomRecord? rom = null)
    {
        var target = rom ?? SelectedRom;
        if (target == null)
        {
            NotifyStatus(NesLoc.T("UiSelectOrDropRom"));
            return false;
        }

        if (target.IsCloudSgw || target.FilePath.StartsWith("sgw://", StringComparison.OrdinalIgnoreCase))
        {
            SelectRom(target);
            if (CloudLaunchRequested != null)
            {
                CloudLaunchRequested.Invoke(target);
                return true;
            }
            return false;
        }

        return StartEmulationInternal(target, overrideRomPath: null);
    }

    public bool StartStreamedEmulation(NesRomRecord cloudRom, string streamedLocalPath)
    {
        SelectRom(cloudRom);
        return StartEmulationInternal(cloudRom, overrideRomPath: streamedLocalPath);
    }

    private bool StartEmulationInternal(NesRomRecord target, string? overrideRomPath)
    {
        SelectRom(target);
        bool ok = Emulator.LoadAndStartRom(target, Settings, Cheats, RetroAchievements, overrideRomPath);
        if (!ok)
        {
            NotifyStatus(NesLoc.Format("UiLaunchFailedFmt", target.FileName));
            return false;
        }

        if (!target.IsCloudSgw)
        {
            Library.RecordPlay(target, Settings);
        }
        string hashPath = !string.IsNullOrWhiteSpace(overrideRomPath) ? overrideRomPath : target.FilePath;
        string raHash = !string.IsNullOrWhiteSpace(Emulator.LoadedRaHash)
            ? Emulator.LoadedRaHash
            : target.RaHash;
        if (string.IsNullOrWhiteSpace(raHash) && File.Exists(hashPath))
        {
            raHash = RetroAchievements.ComputeRomHash(hashPath, target.Platform);
        }
        if (!string.IsNullOrWhiteSpace(raHash))
        {
            target.RaHash = raHash;
        }
        if (RetroAchievements.IsEnabled && RetroAchievements.IsLoggedIn && !string.IsNullOrWhiteSpace(raHash))
        {
            _ = Task.Run(async () =>
            {
                var session = await RetroAchievements.FetchGameSessionAsync(raHash).ConfigureAwait(false);
                if (session != null && IsEmulationActive)
                {
                    await Emulator.ActivateRaSessionAsync(session, raHash).ConfigureAwait(false);
                    NotifyStatus(NesLoc.Format("UiRaSummaryFmt", session.GameTitle, session.UnlockedCount, session.TotalCount, session.EarnedPoints));
                }
            });
        }

        NesSettingsStore.Save(Settings);
        IsEmulationActive = true;
        IsPaused = false;
        EmulationStarted?.Invoke(target);
        StateChanged?.Invoke();
        return true;
    }

    public void StartRomFromPath(string romPath)
    {
        var rec = Library.ImportSingleFile(romPath);
        if (rec != null)
        {
            StartEmulation(rec);
        }
        else
        {
            NotifyStatus(NesLoc.Format("UiUnsupportedFileFmt", Path.GetFileName(romPath)));
        }
    }

    public void StopEmulation()
    {
        Emulator.Stop();
        IsEmulationActive = false;
        IsPaused = false;
        EmulationStopped?.Invoke();
        StateChanged?.Invoke();
    }

    public void TogglePause()
    {
        if (!IsEmulationActive) return;
        IsPaused = !IsPaused;
        Emulator.SetPaused(IsPaused);
        StateChanged?.Invoke();
    }

    public void SetPaused(bool paused)
    {
        if (!IsEmulationActive) return;
        IsPaused = paused;
        Emulator.SetPaused(paused);
        StateChanged?.Invoke();
    }

    public void SetHiddenToTray(bool hidden)
    {
        if (IsHiddenToTray == hidden) return;
        IsHiddenToTray = hidden;
        if (IsEmulationActive)
        {
            Emulator.SetPaused(hidden || IsPaused);
        }
        HiddenToTrayChanged?.Invoke(hidden);
        StateChanged?.Invoke();
    }

    public void ApplyLiveCheats()
    {
        if (!IsEmulationActive || Emulator.NativeContext == nint.Zero) return;
        bool allowed = !Emulator.IsHardcoreMode && RetroAchievements.IsFeatureAllowedInCurrentMode("cheats");
        Cheats.ApplyToNative(Emulator.NativeContext, allowed);
    }

    public void NotifySkinOrOverlayChanged()
    {
        NesSettingsStore.Save(Settings);
        if (IsEmulationActive)
        {
            Emulator.ApplySettings(Settings, RetroAchievements.IsHardcoreMode);
        }
        SkinOrOverlayChanged?.Invoke();
        StateChanged?.Invoke();
    }

    public void NotifyUiScaleChanged() => UiScaleChanged?.Invoke();
    public void RequestToggleFullscreen() => FullscreenToggled?.Invoke();

    public void SetFullscreen(bool active)
    {
        IsFullscreen = active;
        FullscreenChanged?.Invoke(active);
    }

    public void RequestUpdateCheck(bool manual = true) => UpdateCheckRequested?.Invoke(manual);
    public void RequestCatalogUpdates()
    {
        SetNavSection(NavSectionKind.Catalog);
        CatalogUpdatesRequested?.Invoke();
    }
    public void RequestRomModal(NesRomRecord rom, int tabIndex = 0) => RomModalRequested?.Invoke(rom, tabIndex);
    public void RequestCoverViewer(NesRomRecord rom) => CoverViewerRequested?.Invoke(rom);

    public SgwGameUpdateInfo? GetUpdateForRom(NesRomRecord? rom)
    {
        if (rom == null || rom.IsCloudSgw || string.IsNullOrWhiteSpace(rom.FilePath)) return null;
        return AvailableRomUpdates.TryGetValue(rom.FilePath, out var info) ? info : null;
    }

    public void RecomputeLibraryUpdates()
    {
        if (CatalogGames.Count == 0)
        {
            AvailableRomUpdates = new Dictionary<string, SgwGameUpdateInfo>(StringComparer.OrdinalIgnoreCase);
            RomUpdatesChanged?.Invoke();
            return;
        }
        AvailableRomUpdates = CatalogService.FindUpdatesForLibrary(Library.AllRoms, CatalogGames);
        RomUpdatesChanged?.Invoke();
    }

    public async Task RefreshCatalogAndUpdatesAsync(bool forceRefresh = false, CancellationToken ct = default)
    {
        var games = await CatalogService.GetCatalogAsync(forceRefresh, ct).ConfigureAwait(false);
        CatalogGames = games;
        var updates = CatalogService.FindUpdatesForLibrary(Library.AllRoms, games);
        AvailableRomUpdates = updates;
        await Avalonia.Threading.Dispatcher.UIThread.InvokeAsync(() =>
        {
            RomUpdatesChanged?.Invoke();
            StateChanged?.Invoke();
        });
    }

    public async Task<SgwDownloadResult> DownloadCatalogGameAsync(
        SgwCatalogGame game,
        NesRomRecord? replacingRom = null,
        IProgress<SgwDownloadProgress>? progress = null,
        CancellationToken ct = default)
    {
        if (replacingRom != null && IsEmulationActive &&
            string.Equals(Emulator.ActiveRomKey, replacingRom.FileName, StringComparison.OrdinalIgnoreCase))
        {
            await Avalonia.Threading.Dispatcher.UIThread.InvokeAsync(StopEmulation);
        }

        bool wasSelected = replacingRom != null && SelectedRom != null &&
                           string.Equals(SelectedRom.FilePath, replacingRom.FilePath, StringComparison.OrdinalIgnoreCase);

        var res = await CatalogService.DownloadOrUpdateRomAsync(game, Settings, Library, replacingRom, progress, ct).ConfigureAwait(false);
        if (res.Success)
        {
            var refreshedUpdates = CatalogGames.Count > 0
                ? CatalogService.FindUpdatesForLibrary(Library.AllRoms, CatalogGames)
                : new Dictionary<string, SgwGameUpdateInfo>(StringComparer.OrdinalIgnoreCase);
            AvailableRomUpdates = refreshedUpdates;

            await Avalonia.Threading.Dispatcher.UIThread.InvokeAsync(() =>
            {
                if (wasSelected && res.NewRecord != null)
                {
                    SelectRom(res.NewRecord);
                }
                RomUpdatesChanged?.Invoke();
                StateChanged?.Invoke();
                NotifyStatus(string.Format(System.Globalization.CultureInfo.InvariantCulture,
                    StormNes.Core.Localization.NesLoc.T("CatalogDoneMsgFmt"),
                    res.NewRecord?.GetDisplayTitle() ?? game.Title));
            });
        }
        return res;
    }

    public (int TotalModCount, List<(string Tag, int Count)> Options) GetAvailableModOptions()
        => RomModTagExtractor.CollectAvailableModOptions(Library.AllRoms);

    public IReadOnlyList<NesRomRecord> GetFilteredRoms()
    {
        var source = SgwDirectPlayService.MergeCatalogWithLocalRoms(Library.AllRoms, CatalogGames, CatalogService, Settings);
        var list = NesRomLibrary.ApplyQuery(source, SearchQuery, ActiveFilter, ActiveSort);
        if (!string.IsNullOrWhiteSpace(ActiveModFilter))
        {
            list = list.Where(r => RomModTagExtractor.MatchesFilter(r.FileName, r.Title, ActiveModFilter)).ToList();
        }
        if (ActiveNavSection == NavSectionKind.Favorites)
        {
            return list.Where(r => r.IsFavorite).ToList();
        }
        if (ActiveNavSection == NavSectionKind.Recent)
        {
            return list.Where(r => r.PlayCount > 0).OrderByDescending(r => r.LastPlayedUtc).ToList();
        }
        return list;
    }

    public static Color GetPlatformBadgeColor(StormPlatform platform) => platform switch
    {
        StormPlatform.Nes => Color.Parse("#DC2626"),
        StormPlatform.Famicom => Color.Parse("#B91C1C"),
        StormPlatform.Fds => Color.Parse("#D97706"),
        StormPlatform.Dendy => Color.Parse("#2563EB"),
        StormPlatform.VsSystem => Color.Parse("#7C3AED"),
        StormPlatform.PlayChoice10 => Color.Parse("#0284C7"),
        StormPlatform.Nesmaker => Color.Parse("#059669"),
        _ => Color.Parse("#64748B"),
    };
}
