// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System.Buffers.Binary;
using System.Diagnostics;
using System.IO.Compression;
using System.Net.Sockets;
using StormNes.Core.Audio;
using StormNes.Core.Configuration;
using StormNes.Core.Input;
using StormNes.Core.Library;
using StormNes.Core.Localization;
using StormNes.Core.Native;
using StormNes.Core.Paths;
using StormNes.Core.Subsystems;

namespace StormNes.Core.Engine;

public readonly record struct NesFrameMetrics(
    int Width,
    int Height,
    float TargetFps,
    double MeasuredFps,
    double FrameTimeMs,
    float RumbleIntensity,
    int RewindAvailableFrames,
    string ActiveCore
);

/// <summary>
/// Thread-safe emulation session driving storm_nes_core.dll at 60.0988 Hz NTSC / 50.007 Hz PAL with Stopwatch pacing,
/// WinMM 48kHz audio output, XInput gamepad forwarding, 10 savestate slots, auto-SRAM flush,
/// IPS/UPS/BPS soft patching, rewind, run-ahead, fast-forward 1x..8x, FDS disk & Zapper peripherals.
/// </summary>
public sealed unsafe class NesEmulatorSession : IDisposable
{
    public const double NominalGbaFps = 60.0988;
    public const int SavestateSlotCount = 10;

    private readonly object _coreLock = new();
    private readonly object _frameLock = new();
    private readonly WinMmAudioOutput _audioOut = new();
    private readonly XInputGamepadService _gamepad = new();
    private readonly short[] _audioScratch = new short[4096 * 2];

    private nint _ctx;
    private Thread? _runnerThread;
    private volatile bool _stopRequested;
    private volatile bool _isPaused;
    private volatile bool _isRunning;

    private uint _keyboardMask;
    private uint _overlayMask;
    private uint _keyboardTurboMask;
    private uint _overlayTurboMask;
    private int _turboRateHz = 15;
    private bool _xInputXyAsTurbo = true;
    private bool _p2XInputXyAsTurbo = true;
    private int _p1DeadzonePercent = 25;
    private int _p2DeadzonePercent = 25;
    private string _rsLeftAction = "FastForward";
    private string _rsRightAction = "Rewind";
    private string _rsUpAction = "None";
    private string _rsDownAction = "None";
    private string _fastForwardMode = "toggle";
    private Dictionary<string, string> _xInputHotkeys = new(StringComparer.OrdinalIgnoreCase);
    private readonly HashSet<string> _activeXInputHotkeys = new(StringComparer.OrdinalIgnoreCase);
    private volatile bool _keyboardRewindHeld;
    private volatile bool _latchedRewindActive;
    private bool _rsFastForwardActive;
    private bool _rsQuickSaveLatch;
    private bool _rsQuickLoadLatch;
    private float _fastForwardMult = 1.0f;
    private float _rewindSpeedMult = 1.0f;
    private float _rewindStepAccum;
    private int _rewindInterval = 1;
    private bool _fastForwardActive;
    private volatile bool _muteAudioOnFastForward;
    private volatile bool _swapP1P2Ports;

    private byte[] _frameBgra = new byte[240 * 160 * 4];
    private byte[] _prevFrameBgra = new byte[240 * 160 * 4];
    private int _frameWidth = 240;
    private int _frameHeight = 240;
    private float _targetFps = (float)NominalGbaFps;
    private long _frameCounter;
    private long _frameSeq;
    private long _lastFrameTicks;
    private long _framePeriodTicks = (long)Math.Round(Stopwatch.Frequency / NominalGbaFps);
    private double _measuredFps = NominalGbaFps;
    private double _lastFrameMs = 16.64;
    private float _lastRumble;
    private string _activeCoreName = "STORM CORE";
    private string _activeRomKey = string.Empty;
    private NesRomRecord? _activeRom;
    private string _activeSramPath = string.Empty;
    private bool _sramLoaded;

    private bool _hardcoreMode;
    private RetroAchievementsService? _raService;
    private RaGameSessionInfo? _activeRaSession;
    private string _activeGameHash = string.Empty;
    private string _currentRichPresence = string.Empty;
    private Timer? _raPingTimer;
    private readonly Dictionary<uint, (int Value, int Target, string Formatted)> _measuredProgress = new();
    private readonly HashSet<uint> _primedAchievements = [];
    private readonly object _raStateLock = new();

    public bool IsRunning => _isRunning;
    public bool IsPaused => _isPaused;
    public bool IsFastForward => _fastForwardActive;
    public bool IsRewinding => _latchedRewindActive || _keyboardRewindHeld;
    public bool IsHardcoreMode => _hardcoreMode;
    public float FastForwardMultiplier => _fastForwardMult;
    public float RewindSpeedMultiplier
    {
        get => _rewindSpeedMult;
        set => _rewindSpeedMult = float.IsFinite(value) ? Math.Clamp(value, 0.5f, 4.0f) : 1.0f;
    }
    public nint NativeContext => _ctx;
    public StormPlatform ActivePlatform { get; private set; } = StormPlatform.None;
    public StormHwFlags ActiveHardwareFlags { get; private set; } = StormHwFlags.None;
    public string ActiveRomKey => _activeRomKey;
    public NesRomRecord? ActiveRom => _activeRom;
    public string LoadedRaHash { get; private set; } = string.Empty;
    public string CurrentRichPresence => _currentRichPresence;
    public XInputGamepadService Gamepad => _gamepad;

    public event Action<NesFrameMetrics>? FrameCompleted;
    public event Action<string>? StatusMessage;
    public event Action<string>? HotkeyTriggered;

    public void SetRewindHeld(bool held) => SetRewindActive(held);

    public void SetRewindActive(bool enabled)
    {
        if (enabled && _hardcoreMode)
        {
            StatusMessage?.Invoke(NesLoc.T("CoreRewindHardcoreBlocked"));
            return;
        }
        if (enabled && _fastForwardActive)
        {
            SetFastForward(false, _fastForwardMult);
        }
        if (enabled && _ctx != nint.Zero)
        {
            int avail;
            lock (_coreLock)
            {
                avail = _ctx != nint.Zero ? NativeCoreBindings.storm_nes_rewind_available_frames(_ctx) : 0;
            }
            if (avail <= 0)
            {
                _latchedRewindActive = false;
                _keyboardRewindHeld = false;
                return;
            }
        }
        _latchedRewindActive = enabled;
        _keyboardRewindHeld = enabled;
    }
    public event Action<RaAchievementInfo, bool>? RaAchievementUnlocked;
    public event Action<uint, string, bool>? RaChallengePrimedChanged;
    public event Action<uint, string, int, int, string>? RaMeasuredProgressUpdated;
    public event Action<uint, string, int, string, StormRaEventType>? RaLeaderboardUpdated;
    public event Action<string>? RaRichPresenceUpdated;
    public event Action<RaGameSessionInfo, bool>? RaSessionActivated;

    public IReadOnlyDictionary<uint, (int Value, int Target, string Formatted)> GetMeasuredProgressSnapshot()
    {
        lock (_raStateLock) return new Dictionary<uint, (int, int, string)>(_measuredProgress);
    }

    public IReadOnlySet<uint> GetPrimedAchievementsSnapshot()
    {
        lock (_raStateLock) return new HashSet<uint>(_primedAchievements);
    }

    public NesEmulatorSession()
    {
        if (NativeCoreBindings.IsAvailable)
        {
            _ctx = NativeCoreBindings.storm_nes_create();
        }
    }

    public StormVideoFilter GetEffectiveVideoFilter(NesAppSettings settings)
        => _activeRom?.OverrideVideoFilter ?? settings.VideoFilter;

    public NesScaleMode GetEffectiveScaleMode(NesAppSettings settings)
        => _activeRom?.OverrideScaleMode ?? settings.ScaleMode;

    public bool GetEffectiveRewindEnabled(NesAppSettings settings)
        => _activeRom?.OverrideRewindEnabled ?? settings.RewindEnabled;

    public float GetEffectiveFastForwardMultiplier(NesAppSettings settings)
        => Math.Clamp(_activeRom?.OverrideFastForwardMultiplier ?? settings.FastForwardMultiplier, 1f, 8f);

    public float GetEffectiveRewindSpeedMultiplier(NesAppSettings settings)
    {
        float raw = _activeRom?.OverrideRewindSpeedMultiplier ?? settings.RewindSpeedMultiplier;
        return float.IsFinite(raw) ? Math.Clamp(raw, 0.5f, 4.0f) : 1.0f;
    }

    public void SetStereoPanoramaLevel(int level)
    {
        _audioOut.StereoPanoramaLevel = Math.Clamp(level, 0, 12);
    }

    public void ApplySettings(NesAppSettings settings, bool hardcoreActive = false)
    {
        if (_ctx == nint.Zero || !NativeCoreBindings.IsAvailable) return;

        StormNesConfig cfg = default;
        NativeCoreBindings.storm_nes_get_default_config(&cfg);

        cfg.compiler_mode = settings.EnableStormCompiler
            ? Math.Clamp(settings.StormCompilerMode, 0, 5)
            : (int)StormCompilerMode.Accuracy;
        cfg.region_mode = (int)settings.RegionMode;
        cfg.nes_palette = (int)settings.NesPalette;
        cfg.remove_sprite_limit = settings.RemoveSpriteLimit ? 1 : 0;
        cfg.overclock_mode = Math.Clamp(settings.OverclockMode, 0, 2);
        cfg.expansion_audio_vrc6 = Math.Clamp(settings.ExpAudioVrc6, 0, 100);
        cfg.expansion_audio_vrc7 = Math.Clamp(settings.ExpAudioVrc7, 0, 100);
        cfg.expansion_audio_fds = Math.Clamp(settings.ExpAudioFds, 0, 100);
        cfg.expansion_audio_mmc5 = Math.Clamp(settings.ExpAudioMmc5, 0, 100);
        cfg.expansion_audio_n163 = Math.Clamp(settings.ExpAudioN163, 0, 100);
        cfg.four_score_mode = Math.Clamp(settings.FourScoreMode, 0, 2);
        cfg.zapper_mode = Math.Clamp(settings.ZapperMode, 0, 2);
        cfg.fds_auto_insert = settings.FdsAutoInsert ? 1 : 0;
        StormNesPaths.EnsureBundledBiosExtracted();
        string effectiveFdsBios = !string.IsNullOrWhiteSpace(settings.BiosFdsPath) && File.Exists(settings.BiosFdsPath)
            ? settings.BiosFdsPath
            : StormNesPaths.ResolveDefaultFdsBiosPath();
        if (!string.IsNullOrWhiteSpace(effectiveFdsBios) && File.Exists(effectiveFdsBios))
        {
            if (string.IsNullOrWhiteSpace(settings.BiosFdsPath))
            {
                settings.BiosFdsPath = effectiveFdsBios;
            }
            cfg.SetBiosFdsPath(effectiveFdsBios);
        }
        var effectiveVideoFilter = _activeRom?.OverrideVideoFilter ?? settings.VideoFilter;
        bool effectiveRewindEnabled = _activeRom?.OverrideRewindEnabled ?? settings.RewindEnabled;
        float effectiveFfMult = _activeRom?.OverrideFastForwardMultiplier ?? settings.FastForwardMultiplier;
        float effectiveRewindSpeed = _activeRom?.OverrideRewindSpeedMultiplier ?? settings.RewindSpeedMultiplier;

        cfg.overscan_crop = settings.OverscanCrop ? 1 : 0;
        cfg.color_correction_mode = (int)settings.ColorCorrectionMode;
        cfg.video_filter = (int)effectiveVideoFilter;
        cfg.audio_highpass_mode = (int)settings.AudioHighpassMode;
        cfg.audio_interp_mode = (int)settings.AudioInterpMode;
        for (int i = 0; i < 6; i++)
        {
            cfg.channel_volumes[i] = Math.Clamp(settings.ChannelVolumes[i], 0f, 1.5f);
        }
        cfg.master_volume = Math.Clamp(settings.MasterVolume, 0f, 2.0f);
        bool effHardcore = hardcoreActive || _hardcoreMode;
        cfg.run_ahead_frames = Math.Clamp(settings.RunAheadFrames, 0, 2);
        cfg.rewind_enabled = (effectiveRewindEnabled && !effHardcore) ? 1 : 0;
        cfg.rewind_buffer_mb = Math.Clamp(settings.RewindBufferMb, 4, 128);
        cfg.rewind_interval = Math.Clamp(settings.RewindInterval, 1, 10);
        _rewindInterval = cfg.rewind_interval;
        cfg.dynamic_rate_control = settings.DynamicRateControl ? 1 : 0;
        cfg.drc_max_skew = Math.Clamp(settings.DrcMaxSkew, 0.001f, 0.05f);
        cfg.optimization_profile = (int)settings.OptimizationProfile;

        int effectiveOverclock = effHardcore ? 100 : Math.Clamp(settings.CpuOverclockPct, 50, 400);

        lock (_coreLock)
        {
            NativeCoreBindings.storm_nes_set_config(_ctx, &cfg);
            NativeCoreBindings.storm_nes_set_upscale(_ctx, Math.Clamp(settings.ResolutionScale, 1, 4), (int)settings.UpscaleMode);
            NativeCoreBindings.storm_nes_set_performance(_ctx, effectiveOverclock, Math.Clamp(settings.FrameSkip, 0, 4));
            RefreshVideoInfoLocked();
        }

        _muteAudioOnFastForward = settings.MuteAudioOnFastForward;
        _audioOut.IsMuted = settings.AudioMuted;
        _audioOut.Volume = 1.0f;
        _audioOut.StereoPanoramaLevel = Math.Clamp(settings.StereoPanoramaLevel, 0, 12);
        _turboRateHz = Math.Clamp(settings.TurboRateHz, 5, 30);
        _xInputXyAsTurbo = settings.XInputXYAsTurbo;
        _p2XInputXyAsTurbo = settings.Player2XInputXYAsTurbo;
        _p1DeadzonePercent = Math.Clamp(settings.Player1DeadzonePercent, 10, 70);
        _p2DeadzonePercent = Math.Clamp(settings.Player2DeadzonePercent, 10, 70);
        NesSettingsStore.SyncRightStickAndXInputHotkeys(settings, fromRightStickCombos: false);
        _fastForwardMode = string.IsNullOrWhiteSpace(settings.FastForwardMode) ? "toggle" : settings.FastForwardMode;
        _rsLeftAction = string.IsNullOrWhiteSpace(settings.RightStickLeftAction) ? "None" : settings.RightStickLeftAction;
        _rsRightAction = string.IsNullOrWhiteSpace(settings.RightStickRightAction) ? "None" : settings.RightStickRightAction;
        _rsUpAction = string.IsNullOrWhiteSpace(settings.RightStickUpAction) ? "None" : settings.RightStickUpAction;
        _rsDownAction = string.IsNullOrWhiteSpace(settings.RightStickDownAction) ? "None" : settings.RightStickDownAction;
        var nextHotkeys = new Dictionary<string, string>(StringComparer.OrdinalIgnoreCase);
        if (settings.XInputHotkeyBindings != null)
        {
            foreach (var kv in settings.XInputHotkeyBindings)
            {
                if (!string.IsNullOrWhiteSpace(kv.Value))
                    nextHotkeys[kv.Key] = kv.Value.Trim();
            }
        }
        _xInputHotkeys = nextHotkeys;
        _fastForwardMult = effHardcore
            ? Math.Clamp(effectiveFfMult, 1f, 8f)
            : Math.Clamp(effectiveFfMult, 1f, 8f);
        _rewindSpeedMult = float.IsFinite(effectiveRewindSpeed)
            ? Math.Clamp(effectiveRewindSpeed, 0.5f, 4.0f)
            : 1.0f;
        _swapP1P2Ports = settings.SwapPlayer1And2Ports;
    }

    public bool LoadAndStartRom(
        NesRomRecord rom,
        NesAppSettings settings,
        NesCheatService cheatService,
        RetroAchievementsService raService,
        string? overrideRomPath = null)
    {
        Stop();
        string effectivePath = !string.IsNullOrWhiteSpace(overrideRomPath) ? overrideRomPath : rom.FilePath;
        if (_ctx == nint.Zero || string.IsNullOrWhiteSpace(effectivePath) || !File.Exists(effectivePath)) return false;

        _activeRom = rom;
        _raService = raService;
        _hardcoreMode = raService.IsEnabled && raService.IsHardcoreMode;
        LoadedRaHash = string.Empty;
        ApplySettings(settings, _hardcoreMode);

        int rc = -1;
        StormNesRomInfo info = default;
        bool is7z = string.Equals(Path.GetExtension(effectivePath), ".7z", StringComparison.OrdinalIgnoreCase);
        bool isZip = is7z || string.Equals(Path.GetExtension(effectivePath), ".zip", StringComparison.OrdinalIgnoreCase);

        lock (_coreLock)
        {
            NativeCoreBindings.storm_nes_ra_clear_all(_ctx);
            NativeCoreBindings.storm_nes_set_hardcore_mode(_ctx, 0);

            if (isZip)
            {
                bool okArch = is7z ? NesRomLibrary.TryExtractRomFrom7z(effectivePath, out byte[] zipRomBytes, out string innerEntryName) : NesRomLibrary.TryExtractRomFromZip(effectivePath, out zipRomBytes, out innerEntryName);
                if (!okArch)
                {
                    return false;
                }
                fixed (byte* p = zipRomBytes)
                {
                    rc = NativeCoreBindings.storm_nes_load_rom_buffer(_ctx, p, (nuint)zipRomBytes.Length, $"{effectivePath}/{innerEntryName}");
                }
            }
            else
            {
                rc = NativeCoreBindings.storm_nes_load_rom_file(_ctx, effectivePath);
                if (rc != 0)
                {
                    byte[] raw = File.ReadAllBytes(effectivePath);
                    fixed (byte* p = raw)
                    {
                        rc = NativeCoreBindings.storm_nes_load_rom_buffer(_ctx, p, (nuint)raw.Length, effectivePath);
                    }
                }
            }
            if (rc != 0) return false;

            // Auto-apply matching .ips / .ups / .bps soft patch if present alongside ROM (pre-boot only, before Hardcore lock)
            TryAutoApplyAdjacentPatchLocked(effectivePath);

            NativeCoreBindings.storm_nes_set_hardcore_mode(_ctx, _hardcoreMode ? 1 : 0);

            NativeCoreBindings.storm_nes_get_rom_info(_ctx, &info);
            ActivePlatform = (StormPlatform)info.platform;
            ActiveHardwareFlags = (StormHwFlags)info.hw_flags;
            _gamepad.CurrentPlatform = ActivePlatform;
            string activeCore = info.GetActiveCore();
            _activeCoreName = string.IsNullOrWhiteSpace(activeCore) ? "STORM NES" : activeCore;
            _raService.SetActiveCore(_activeCoreName);

            string? loadedHash = NativeCoreBindings.GetLoadedRaHash(_ctx);
            LoadedRaHash = !string.IsNullOrWhiteSpace(loadedHash)
                ? loadedHash
                : raService.ComputeRomHash(effectivePath, ActivePlatform);
            _activeRomKey = rom.StorageKey;
            _activeSramPath = StormNesPaths.GetSaveFilePath(_activeRomKey);

            if (File.Exists(_activeSramPath))
            {
                _sramLoaded = NativeCoreBindings.storm_nes_load_sram_file(_ctx, _activeSramPath) == 0;
            }
            else
            {
                _sramLoaded = false;
            }

            RefreshVideoInfoLocked();

            bool cheatsAllowed = !_hardcoreMode && raService.IsFeatureAllowedInCurrentMode("cheats");
            cheatService.LoadCheatsForRom(_activeRomKey);
            cheatService.ApplyToNative(_ctx, cheatsAllowed);
        }

        _frameCounter = 0;
        _isPaused = false;
        _fastForwardActive = false;
        _stopRequested = false;
        _isRunning = true;
        _audioOut.BeginHighResTimer();

        _runnerThread = new Thread(EmulationLoop)
        {
            IsBackground = true,
            Name = "STORM_NES_EmuLoop",
            Priority = ThreadPriority.AboveNormal
        };
        _runnerThread.Start();
        return true;
    }

    public bool LoadRomBufferForTest(byte[] romBytes, string virtualName, StormCompilerMode compilerMode = StormCompilerMode.Auto)
    {
        if (_ctx == nint.Zero || romBytes.Length == 0) return false;
        lock (_coreLock)
        {
            StormNesConfig cfg = default;
            NativeCoreBindings.storm_nes_get_default_config(&cfg);
            cfg.compiler_mode = (int)compilerMode;
            cfg.rewind_enabled = 1;
            NativeCoreBindings.storm_nes_set_config(_ctx, &cfg);

            int rc;
            fixed (byte* p = romBytes)
            {
                rc = NativeCoreBindings.storm_nes_load_rom_buffer(_ctx, p, (nuint)romBytes.Length, virtualName);
            }
            if (rc != 0) return false;

            StormNesRomInfo info = default;
            NativeCoreBindings.storm_nes_get_rom_info(_ctx, &info);
            ActivePlatform = (StormPlatform)info.platform;
            _gamepad.CurrentPlatform = ActivePlatform;
            _activeCoreName = info.GetActiveCore();
            RefreshVideoInfoLocked();
            return true;
        }
    }

    public bool RunSingleFrameForTest(out int width, out int height)
    {
        width = _frameWidth;
        height = _frameHeight;
        if (_ctx == nint.Zero) return false;

        lock (_coreLock)
        {
            if (NativeCoreBindings.storm_nes_run_frame(_ctx) != 0) return false;
            RefreshVideoInfoLocked();
            CopyFrameLocked();
            width = _frameWidth;
            height = _frameHeight;
            return true;
        }
    }

    public void Stop()
    {
        StopRaPingTimer();
        _stopRequested = true;
        _isRunning = false;
        if (_runnerThread != null && _runnerThread.IsAlive)
        {
            _runnerThread.Join(1500);
        }
        _runnerThread = null;
        _gamepad.CurrentPlatform = StormPlatform.None;
        _gamepad.StopRumble();
        StormNes.Core.Netplay.StormInternetRelayClient.Shared.StopRelayLoop();
        _audioOut.ResetQueue();
        _audioOut.EndHighResTimer();

        lock (_raStateLock)
        {
            _activeRaSession = null;
            _activeGameHash = string.Empty;
            _currentRichPresence = string.Empty;
            _measuredProgress.Clear();
            _primedAchievements.Clear();
        }
        LoadedRaHash = string.Empty;
        _activeRom = null;

        lock (_coreLock)
        {
            FlushSramLocked();
            if (_ctx != nint.Zero)
            {
                NativeCoreBindings.storm_nes_ra_clear_all(_ctx);
                NativeCoreBindings.storm_nes_unload_rom(_ctx);
            }
        }
    }

    public void SetPaused(bool paused)
    {
        _isPaused = paused;
        if (paused)
        {
            _latchedRewindActive = false;
            _keyboardRewindHeld = false;
            _gamepad.StopRumble();
            _audioOut.ResetQueue();
            lock (_coreLock)
            {
                FlushSramLocked();
            }
        }
    }

    public void Reset()
    {
        lock (_coreLock)
        {
            if (_ctx != nint.Zero && _isRunning)
            {
                FlushSramLocked();
                NativeCoreBindings.storm_nes_reset(_ctx);
                NativeCoreBindings.storm_nes_ra_reset(_ctx);
            }
        }
        lock (_raStateLock)
        {
            _measuredProgress.Clear();
            _primedAchievements.Clear();
        }
        StatusMessage?.Invoke(NesLoc.T("CoreConsoleReset"));
    }

    public void SetKeyboardMask(uint mask) => _keyboardMask = mask;
    public void SetOverlayMask(uint mask) => _overlayMask = mask;
    public void SetKeyboardTurboMask(uint mask) => _keyboardTurboMask = mask;
    public void SetOverlayTurboMask(uint mask) => _overlayTurboMask = mask;

    public void SetFastForward(bool enabled, float multiplier = 3.0f)
    {
        if (_hardcoreMode && enabled && multiplier < 1.0f)
        {
            StatusMessage?.Invoke(NesLoc.T("CoreSlowdownHardcoreBlocked"));
            multiplier = 1.0f;
            enabled = false;
        }
        if (enabled)
        {
            _latchedRewindActive = false;
            _keyboardRewindHeld = false;
        }
        _fastForwardActive = enabled;
        _fastForwardMult = _hardcoreMode
            ? Math.Clamp(multiplier, 1.0f, 8.0f)
            : Math.Clamp(multiplier, 0.25f, 8.0f);
        lock (_coreLock)
        {
            if (_ctx != nint.Zero)
            {
                NativeCoreBindings.storm_nes_set_fast_forward(_ctx, enabled ? _fastForwardMult : 1.0f);
            }
        }
    }

    public bool StepFrame()
    {
        if (_hardcoreMode)
        {
            StatusMessage?.Invoke(NesLoc.T("CoreStepHardcoreBlocked"));
            return false;
        }
        lock (_coreLock)
        {
            if (_ctx == nint.Zero || !_isRunning) return false;
            int rc = NativeCoreBindings.storm_nes_run_frame(_ctx);
            if (rc == 0)
            {
                CopyFrameLocked();
                return true;
            }
            return false;
        }
    }

    public void SetZapper(float normX, float normY, bool pressed, bool offscreen)
    {
        lock (_coreLock)
        {
            if (_ctx != nint.Zero) NativeCoreBindings.storm_nes_set_zapper(_ctx, normX, normY, pressed ? 1 : 0, offscreen ? 1 : 0);
        }
    }

    public void FdsFlipSide()
    {
        lock (_coreLock)
        {
            if (_ctx != nint.Zero) NativeCoreBindings.storm_nes_fds_flip_side(_ctx);
        }
    }

    public void FdsEjectInsert()
    {
        lock (_coreLock)
        {
            if (_ctx != nint.Zero) NativeCoreBindings.storm_nes_fds_eject_insert(_ctx);
        }
    }

    public bool TryGetFdsStatus(out int disk, out int side, out int numDisks, out int inserted)
    {
        disk = 0;
        side = 0;
        numDisks = 0;
        inserted = 0;
        lock (_coreLock)
        {
            if (_ctx == nint.Zero) return false;
            int d = 0, s = 0, n = 0, ins = 0;
            int rc = NativeCoreBindings.storm_nes_fds_get_status(_ctx, &d, &s, &n, &ins);
            if (rc != 0) return false;
            disk = d;
            side = s;
            numDisks = n;
            inserted = ins;
            return true;
        }
    }

    public void InsertCoin(int slot = 0)
    {
        lock (_coreLock)
        {
            if (_ctx != nint.Zero) NativeCoreBindings.storm_nes_insert_coin(_ctx, slot);
        }
    }

    public void SetMic(bool pressed)
    {
        lock (_coreLock)
        {
            if (_ctx != nint.Zero) NativeCoreBindings.storm_nes_set_mic(_ctx, pressed ? 1 : 0);
        }
    }

    public bool ApplyPatchFile(string patchPath)
    {
        if (_hardcoreMode)
        {
            StatusMessage?.Invoke(NesLoc.T("CorePatchHardcoreBlocked"));
            return false;
        }
        if (string.IsNullOrWhiteSpace(patchPath) || !File.Exists(patchPath)) return false;
        lock (_coreLock)
        {
            if (_ctx == nint.Zero || !_isRunning) return false;
            int rc = NativeCoreBindings.storm_nes_apply_patch_file(_ctx, patchPath);
            if (rc == 0)
            {
                RefreshVideoInfoLocked();
                StatusMessage?.Invoke(NesLoc.Format("CorePatchAppliedFmt", Path.GetFileName(patchPath)));
                return true;
            }
            return false;
        }
    }

    public bool SaveState(int slot)
    {
        if (slot < 0 || slot >= SavestateSlotCount || string.IsNullOrWhiteSpace(_activeRomKey)) return false;
        Directory.CreateDirectory(StormNesPaths.StatesDirectory);
        string path = StormNesPaths.GetSaveStateFilePath(_activeRomKey, slot);
        bool ok;
        byte[]? raProg = null;
        lock (_coreLock)
        {
            if (_ctx == nint.Zero || !_isRunning) return false;
            ok = NativeCoreBindings.storm_nes_save_state_file(_ctx, path) == 0;
            FlushSramLocked();
            if (ok)
            {
                if (!_hardcoreMode)
                {
                    raProg = NativeCoreBindings.SerializeRaProgress(_ctx);
                }
                CopyFrameLocked();
                try
                {
                    string thumbPath = StormNesPaths.GetSaveStateThumbnailPath(_activeRomKey, slot);
                    lock (_frameLock)
                    {
                        if (_frameBgra.Length >= _frameWidth * _frameHeight * 4 && _frameWidth > 0 && _frameHeight > 0)
                        {
                            WriteBgraPng(thumbPath, _frameBgra, _frameWidth, _frameHeight);
                        }
                    }
                }
                catch
                {
                }
            }
        }
        if (ok && !_hardcoreMode && raProg is { Length: > 0 })
        {
            try { File.WriteAllBytes(path + ".raprog", raProg); } catch { }
        }
        if (ok) StatusMessage?.Invoke(NesLoc.Format("CoreStateSavedFmt", slot + 1));
        return ok;
    }

    public bool LoadState(int slot)
    {
        if (_hardcoreMode)
        {
            StatusMessage?.Invoke(NesLoc.T("CoreLoadHardcoreBlocked"));
            return false;
        }
        if (slot < 0 || slot >= SavestateSlotCount || string.IsNullOrWhiteSpace(_activeRomKey)) return false;
        string path = StormNesPaths.GetSaveStateFilePath(_activeRomKey, slot);
        if (!File.Exists(path)) return false;
        lock (_coreLock)
        {
            if (_ctx == nint.Zero || !_isRunning) return false;
            bool ok = NativeCoreBindings.storm_nes_load_state_file(_ctx, path) == 0;
            if (ok)
            {
                string progPath = path + ".raprog";
                if (File.Exists(progPath))
                {
                    try
                    {
                        byte[] progBytes = File.ReadAllBytes(progPath);
                        NativeCoreBindings.DeserializeRaProgress(_ctx, progBytes);
                    }
                    catch { }
                }
                CopyFrameLocked();
                StatusMessage?.Invoke(NesLoc.Format("CoreStateLoadedFmt", slot + 1));
            }
            return ok;
        }
    }

    public bool RewindStep()
    {
        if (_hardcoreMode)
        {
            StatusMessage?.Invoke(NesLoc.T("CoreRewindHardcoreBlocked"));
            return false;
        }
        lock (_coreLock)
        {
            if (_ctx == nint.Zero || !_isRunning) return false;
            NativeCoreBindings.storm_nes_flush_rewind_audio(_ctx);
            _audioOut.ResetQueue();
            if (NativeCoreBindings.storm_nes_rewind_step(_ctx) == 0)
            {
                CopyFrameLocked();
                return true;
            }
            return false;
        }
    }

    public int GetRewindAvailableFrames()
    {
        lock (_coreLock)
        {
            return _ctx != nint.Zero ? NativeCoreBindings.storm_nes_rewind_available_frames(_ctx) : 0;
        }
    }

    public int CopyCurrentFrameBgra(ref byte[] dst, out int width, out int height)
    {
        lock (_frameLock)
        {
            width = _frameWidth;
            height = _frameHeight;
            int need = width * height * 4;
            if (dst.Length != need) dst = new byte[need];
            Buffer.BlockCopy(_frameBgra, 0, dst, 0, Math.Min(need, _frameBgra.Length));
            return need;
        }
    }

    public bool CopyFramePairBgra(ref byte[] prevDst, ref byte[] currDst, out int width, out int height, out long seq, out float progress)
    {
        lock (_frameLock)
        {
            width = _frameWidth;
            height = _frameHeight;
            seq = _frameSeq;
            int need = width * height * 4;
            if (need <= 0 || _frameBgra.Length < need || _frameSeq <= 0)
            {
                progress = 0f;
                return false;
            }

            if (currDst.Length != need) currDst = new byte[need];
            if (prevDst.Length != need) prevDst = new byte[need];

            Buffer.BlockCopy(_frameBgra, 0, currDst, 0, need);
            if (_prevFrameBgra.Length >= need)
            {
                Buffer.BlockCopy(_prevFrameBgra, 0, prevDst, 0, need);
            }
            else
            {
                Buffer.BlockCopy(_frameBgra, 0, prevDst, 0, need);
            }

            if (_isPaused || _fastForwardActive || !_isRunning)
            {
                progress = 0f;
            }
            else
            {
                long now = Stopwatch.GetTimestamp();
                long period = Math.Max(1L, _framePeriodTicks);
                progress = Math.Clamp((float)((now - _lastFrameTicks) / (double)period), 0f, 1f);
            }
            return true;
        }
    }

    private static void ApplyRightStickAction(
        string action,
        ref bool rsRewind,
        ref bool rsFf,
        ref bool rsQuickSave,
        ref bool rsQuickLoad,
        ref uint rsKeyMask,
        ref uint rsTurboMask)
    {
        switch (action)
        {
            case "Rewind": rsRewind = true; break;
            case "FastForward": rsFf = true; break;
            case "QuickSave": rsQuickSave = true; break;
            case "QuickLoad": rsQuickLoad = true; break;
            case "TurboA": rsTurboMask |= (uint)StormKeyMask.A; break;
            case "TurboB": rsTurboMask |= (uint)StormKeyMask.B; break;
            case "TurboL": rsTurboMask |= (uint)StormKeyMask.DiskFlip; break;
            case "TurboR": rsTurboMask |= (uint)StormKeyMask.DiskEject; break;
            case "A": rsKeyMask |= (uint)StormKeyMask.A; break;
            case "B": rsKeyMask |= (uint)StormKeyMask.B; break;
            case "L":
            case "DiskFlip": rsKeyMask |= (uint)StormKeyMask.DiskFlip; break;
            case "R":
            case "DiskEject": rsKeyMask |= (uint)StormKeyMask.DiskEject; break;
            case "Mic": rsKeyMask |= (uint)StormKeyMask.Mic; break;
            case "Coin": rsKeyMask |= (uint)StormKeyMask.Coin; break;
            case "Start": rsKeyMask |= (uint)StormKeyMask.Start; break;
            case "Select": rsKeyMask |= (uint)StormKeyMask.Select; break;
        }
    }

    private void EmulationLoop()
    {
        var sw = Stopwatch.StartNew();
        double nextFrameDueSec = sw.Elapsed.TotalSeconds;
        long fpsSampleStartTicks = sw.ElapsedTicks;
        int fpsSampleFrames = 0;
        int sramFlushTick = 0;
        bool wasRewinding = false;

        while (!_stopRequested)
        {
            if (_isPaused)
            {
                var gpPaused = _gamepad.PollFullState(_xInputXyAsTurbo);
                if (_gamepad.IsConnected && _xInputHotkeys.TryGetValue("OpenMenu", out string? menuTok) && !string.IsNullOrWhiteSpace(menuTok))
                {
                    bool menuNow = XInputGamepadService.IsTokenActive(menuTok, gpPaused);
                    bool menuWas = _activeXInputHotkeys.Contains("OpenMenu");
                    if (menuNow && !menuWas)
                    {
                        _activeXInputHotkeys.Add("OpenMenu");
                        HotkeyTriggered?.Invoke("OpenMenu");
                    }
                    else if (!menuNow && menuWas)
                    {
                        _activeXInputHotkeys.Remove("OpenMenu");
                    }
                }
                Thread.Sleep(16);
                nextFrameDueSec = sw.Elapsed.TotalSeconds;
                continue;
            }

            double frameStartMs = sw.Elapsed.TotalMilliseconds;
            bool swapPorts = _swapP1P2Ports;
            bool raw0Xy = swapPorts ? _p2XInputXyAsTurbo : _xInputXyAsTurbo;
            bool raw1Xy = swapPorts ? _xInputXyAsTurbo : _p2XInputXyAsTurbo;
            int raw0Dz = swapPorts ? _p2DeadzonePercent : _p1DeadzonePercent;
            int raw1Dz = swapPorts ? _p1DeadzonePercent : _p2DeadzonePercent;
            var rawGp0 = _gamepad.PollFullState(0, raw0Xy, out bool gp0Connected, raw0Dz);
            var rawGp1 = _gamepad.PollFullState(1, raw1Xy, out bool gp1Connected, raw1Dz);
            var gp = swapPorts ? rawGp1 : rawGp0;
            bool p1GpConnected = swapPorts ? gp1Connected : gp0Connected;
            var gp2 = swapPorts ? rawGp0 : rawGp1;
            bool p2GpConnected = swapPorts ? gp0Connected : gp1Connected;
            float stickX = gp.LeftThumbX;
            float stickY = gp.LeftThumbY;

            bool rsRewind = false;
            bool rsFf = false;
            bool rsQuickSave = false;
            bool rsQuickLoad = false;
            uint rsKeyMask = 0;
            uint rsTurboMask = 0;

            bool gpRewindHeld = false;
            bool gpFfHold = false;
            if (p1GpConnected)
            {
                if (Math.Abs(gp.RightThumbX) > 0.45f || Math.Abs(gp.RightThumbY) > 0.45f)
                {
                    if (gp.RightThumbX < -0.45f) ApplyRightStickAction(_rsLeftAction, ref rsRewind, ref rsFf, ref rsQuickSave, ref rsQuickLoad, ref rsKeyMask, ref rsTurboMask);
                    if (gp.RightThumbX > 0.45f) ApplyRightStickAction(_rsRightAction, ref rsRewind, ref rsFf, ref rsQuickSave, ref rsQuickLoad, ref rsKeyMask, ref rsTurboMask);
                    if (gp.RightThumbY > 0.45f) ApplyRightStickAction(_rsUpAction, ref rsRewind, ref rsFf, ref rsQuickSave, ref rsQuickLoad, ref rsKeyMask, ref rsTurboMask);
                    if (gp.RightThumbY < -0.45f) ApplyRightStickAction(_rsDownAction, ref rsRewind, ref rsFf, ref rsQuickSave, ref rsQuickLoad, ref rsKeyMask, ref rsTurboMask);
                }

                var hotkeysSnapshot = _xInputHotkeys;
                foreach (var kv in hotkeysSnapshot)
                {
                    string actionName = kv.Key;
                    string token = kv.Value;
                    bool isHoldFf = string.Equals(actionName, "HoldFastForward", StringComparison.OrdinalIgnoreCase) ||
                        (string.Equals(actionName, "FastForward", StringComparison.OrdinalIgnoreCase) &&
                         string.Equals(_fastForwardMode, "hold", StringComparison.OrdinalIgnoreCase));
                    bool active = XInputGamepadService.IsTokenActive(token, gp);
                    if (string.Equals(actionName, "Rewind", StringComparison.OrdinalIgnoreCase))
                    {
                        if (active) gpRewindHeld = true;
                        continue;
                    }
                    if (isHoldFf)
                    {
                        if (active) gpFfHold = true;
                        continue;
                    }

                    bool was = _activeXInputHotkeys.Contains(actionName);
                    if (active && !was)
                    {
                        _activeXInputHotkeys.Add(actionName);
                        HotkeyTriggered?.Invoke(actionName);
                    }
                    else if (!active && was)
                    {
                        _activeXInputHotkeys.Remove(actionName);
                    }
                }
            }
            else if (_activeXInputHotkeys.Count > 0)
            {
                _activeXInputHotkeys.Clear();
            }

            if (_xInputHotkeys.ContainsKey("QuickSave")) rsQuickSave = false;
            if (_xInputHotkeys.ContainsKey("QuickLoad")) rsQuickLoad = false;
            if (_xInputHotkeys.ContainsKey("FastForward") || _xInputHotkeys.ContainsKey("HoldFastForward")) rsFf = false;
            if (_xInputHotkeys.ContainsKey("Rewind")) rsRewind = false;
            rsFf |= gpFfHold;
            bool effectiveRewind = (rsRewind || gpRewindHeld || _keyboardRewindHeld || _latchedRewindActive) && !_hardcoreMode;

            if (rsQuickSave && !_rsQuickSaveLatch) SaveState(0);
            _rsQuickSaveLatch = rsQuickSave;

            if (rsQuickLoad && !_rsQuickLoadLatch) LoadState(0);
            _rsQuickLoadLatch = rsQuickLoad;

            if (rsFf && !_rsFastForwardActive)
            {
                SetFastForward(true, Math.Max(_fastForwardMult, 2.0f));
                _rsFastForwardActive = true;
            }
            else if (!rsFf && _rsFastForwardActive)
            {
                SetFastForward(false, _fastForwardMult);
                _rsFastForwardActive = false;
            }

            int steps = _fastForwardActive ? Math.Clamp((int)Math.Round(_fastForwardMult), 2, 8) : 1;
            uint turboSources = _keyboardTurboMask | _overlayTurboMask | gp.TurboMask | rsTurboMask;
            double turboPeriodMs = 1000.0 / Math.Clamp(_turboRateHz, 5, 30);
            bool turboOn = turboSources != 0 && ((sw.Elapsed.TotalMilliseconds % turboPeriodMs) < (turboPeriodMs * 0.5));
            uint combinedMask = _keyboardMask | _overlayMask | gp.ButtonMask | rsKeyMask | (turboOn ? turboSources : 0u);
            uint p2TurboSources = p2GpConnected ? gp2.TurboMask : 0u;
            bool p2TurboOn = p2TurboSources != 0 && ((sw.Elapsed.TotalMilliseconds % turboPeriodMs) < (turboPeriodMs * 0.5));
            uint p2CombinedMask = p2GpConnected ? (gp2.ButtonMask | (p2TurboOn ? p2TurboSources : 0u)) : 0u;

            int rwAvail = 0;
            float rumble = 0f;

            lock (_coreLock)
            {
                if (_ctx == nint.Zero || _stopRequested) break;

                if (effectiveRewind)
                {
                    if (!wasRewinding)
                    {
                        wasRewinding = true;
                        _rewindStepAccum = 0f;
                        NativeCoreBindings.storm_nes_set_rewind_active(_ctx, 1);
                        NativeCoreBindings.storm_nes_flush_rewind_audio(_ctx);
                        _audioOut.ResetQueue();
                    }
                    _rewindStepAccum += _rewindSpeedMult / Math.Max(1, _rewindInterval);
                    bool didRewind = false;
                    bool stepFailed = false;
                    while (_rewindStepAccum >= 1f)
                    {
                        _rewindStepAccum -= 1f;
                        if (NativeCoreBindings.storm_nes_rewind_step(_ctx) == 0)
                        {
                            didRewind = true;
                        }
                        else
                        {
                            _rewindStepAccum = 0f;
                            stepFailed = true;
                            break;
                        }
                    }
                    if (didRewind)
                    {
                        CopyFrameLocked();
                    }
                    rumble = 0f;
                    _lastRumble = 0f;
                    rwAvail = NativeCoreBindings.storm_nes_rewind_available_frames(_ctx);
                    if (stepFailed || rwAvail <= 0)
                    {
                        _latchedRewindActive = false;
                        _keyboardRewindHeld = false;
                    }
                }
                else
                {
                    if (wasRewinding)
                    {
                        wasRewinding = false;
                        _rewindStepAccum = 0f;
                        NativeCoreBindings.storm_nes_set_rewind_active(_ctx, 0);
                    }
                    if (NativeCoreBindings.NetplayGetStatus(_ctx, out var npSt) &&
                        npSt.Active &&
                        npSt.Connected &&
                        npSt.Mode != StormNetplayMode.Local)
                    {
                        int localSlot = Math.Clamp(npSt.PlayerSlot, 0, 1);
                        NativeCoreBindings.storm_nes_set_player_keys(_ctx, localSlot, combinedMask);
                    }
                    else
                    {
                        NativeCoreBindings.storm_nes_set_keys(_ctx, combinedMask);
                        NativeCoreBindings.storm_nes_set_player_keys(_ctx, 1, p2CombinedMask);
                    }

                    for (int s = 0; s < steps; s++)
                    {
                        NativeCoreBindings.storm_nes_run_frame(_ctx);
                    }

                    NativeCoreBindings.storm_nes_set_audio_buffer_level(_ctx, _audioOut.GetQueueFillRatio());
                    fixed (short* aPtr = _audioScratch)
                    {
                        bool submitAudio = !_fastForwardActive || (!_muteAudioOnFastForward && steps <= 4);
                        while (true)
                        {
                            int gotFrames = NativeCoreBindings.storm_nes_read_audio(_ctx, aPtr, 4096);
                            if (gotFrames <= 0) break;
                            if (submitAudio)
                            {
                                _audioOut.SubmitSamples(_audioScratch.AsSpan(0, gotFrames * 2), gotFrames);
                            }
                            if (gotFrames < 4096) break;
                        }
                    }

                    CopyFrameLocked();
                    rumble = 0f;
                    _lastRumble = 0f;

                    rwAvail = NativeCoreBindings.storm_nes_rewind_available_frames(_ctx);

                    sramFlushTick++;
                    if (sramFlushTick >= 180)
                    {
                        sramFlushTick = 0;
                        FlushSramLocked();
                    }
                }
            }

            _frameCounter++;
            fpsSampleFrames++;
            _lastFrameMs = sw.Elapsed.TotalMilliseconds - frameStartMs;

            double elapsedFpsWindow = (double)(sw.ElapsedTicks - fpsSampleStartTicks) / Stopwatch.Frequency;
            if (elapsedFpsWindow >= 0.5)
            {
                _measuredFps = fpsSampleFrames / elapsedFpsWindow;
                fpsSampleFrames = 0;
                fpsSampleStartTicks = sw.ElapsedTicks;
            }

            FrameCompleted?.Invoke(new NesFrameMetrics(
                _frameWidth,
                _frameHeight,
                _targetFps,
                _measuredFps,
                _lastFrameMs,
                rumble,
                rwAvail,
                _activeCoreName));

            // High-precision Stopwatch 59.7275 Hz frame pacing
            double stepPeriod = 1.0 / Math.Max(30.0, _targetFps);
            nextFrameDueSec += stepPeriod;
            double now = sw.Elapsed.TotalSeconds;
            if (now - nextFrameDueSec > 0.1)
            {
                nextFrameDueSec = now;
            }

            while (true)
            {
                double rem = nextFrameDueSec - sw.Elapsed.TotalSeconds;
                if (rem <= 0 || _stopRequested) break;
                if (rem > 0.0025)
                {
                    Thread.Sleep(1);
                }
                else
                {
                    Thread.SpinWait(64);
                }
            }
        }
    }


    public void SetPlayerKeys(int player0To3, uint mask)
    {
        lock (_coreLock)
        {
            if (_ctx != nint.Zero) NativeCoreBindings.storm_nes_set_player_keys(_ctx, player0To3, mask);
        }
    }

    private static void WriteRgbaPng(string path, uint[] rgbaPixels, int w, int h)
    {
        WritePngCore(path, w, h, (raw, y) =>
        {
            int rowOff = y * (1 + w * 4);
            raw[rowOff] = 0; // filter None
            for (int x = 0; x < w; x++)
            {
                uint px = rgbaPixels[y * w + x];
                int o = rowOff + 1 + x * 4;
                raw[o] = (byte)(px & 0xFF);
                raw[o + 1] = (byte)((px >> 8) & 0xFF);
                raw[o + 2] = (byte)((px >> 16) & 0xFF);
                raw[o + 3] = (byte)((px >> 24) & 0xFF);
            }
        });
    }

    private static void WriteBgraPng(string path, byte[] bgraPixels, int w, int h)
    {
        WritePngCore(path, w, h, (raw, y) =>
        {
            int rowOff = y * (1 + w * 4);
            raw[rowOff] = 0;
            for (int x = 0; x < w; x++)
            {
                int srcOff = (y * w + x) * 4;
                int o = rowOff + 1 + x * 4;
                raw[o] = bgraPixels[srcOff + 2];     // R
                raw[o + 1] = bgraPixels[srcOff + 1]; // G
                raw[o + 2] = bgraPixels[srcOff];     // B
                raw[o + 3] = bgraPixels[srcOff + 3]; // A
            }
        });
    }

    private static void WritePngCore(string path, int w, int h, Action<byte[], int> fillRow)
    {
        using var fs = File.Create(path);
        fs.Write([0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A]);

        byte[] ihdr = new byte[13];
        BinaryPrimitives.WriteInt32BigEndian(ihdr.AsSpan(0, 4), w);
        BinaryPrimitives.WriteInt32BigEndian(ihdr.AsSpan(4, 4), h);
        ihdr[8] = 8; // bit depth
        ihdr[9] = 6; // RGBA
        WritePngChunk(fs, "IHDR", ihdr);

        byte[] raw = new byte[h * (1 + w * 4)];
        for (int y = 0; y < h; y++)
        {
            fillRow(raw, y);
        }
        using var compMs = new MemoryStream();
        using (var zs = new ZLibStream(compMs, CompressionLevel.Fastest, leaveOpen: true))
        {
            zs.Write(raw, 0, raw.Length);
        }
        WritePngChunk(fs, "IDAT", compMs.ToArray());
        WritePngChunk(fs, "IEND", []);
    }

    private static void WritePngChunk(Stream s, string type, byte[] data)
    {
        Span<byte> len = stackalloc byte[4];
        BinaryPrimitives.WriteInt32BigEndian(len, data.Length);
        s.Write(len);
        byte[] t = System.Text.Encoding.ASCII.GetBytes(type);
        s.Write(t);
        if (data.Length > 0) s.Write(data);
        uint crc = 0xFFFFFFFFu;
        crc = UpdateCrc32(crc, t);
        crc = UpdateCrc32(crc, data);
        crc ^= 0xFFFFFFFFu;
        Span<byte> cb = stackalloc byte[4];
        BinaryPrimitives.WriteUInt32BigEndian(cb, crc);
        s.Write(cb);
    }

    private static uint UpdateCrc32(uint crc, ReadOnlySpan<byte> buf)
    {
        foreach (byte b in buf)
        {
            crc ^= b;
            for (int k = 0; k < 8; k++)
            {
                crc = (crc & 1) != 0 ? (crc >> 1) ^ 0xEDB88320u : (crc >> 1);
            }
        }
        return crc;
    }

    public int MemSearchReset(StormMemoryRegion region, int valueSizeBytes)
    {
        if (_hardcoreMode)
        {
            StatusMessage?.Invoke(NesLoc.T("CoreRamHardcoreBlocked"));
            return 0;
        }
        lock (_coreLock)
        {
            return _ctx != nint.Zero ? NativeCoreBindings.storm_nes_mem_search_reset(_ctx, (int)region, valueSizeBytes) : 0;
        }
    }

    public int MemSearchFilter(StormSearchCmp cmpOp, uint targetValue)
    {
        if (_hardcoreMode) return 0;
        lock (_coreLock)
        {
            return _ctx != nint.Zero ? NativeCoreBindings.storm_nes_mem_search_filter(_ctx, (int)cmpOp, targetValue) : 0;
        }
    }

    public List<(uint Offset, uint Value)> MemSearchGetResults(int maxResults = 64)
    {
        var list = new List<(uint, uint)>();
        if (_hardcoreMode) return list;
        lock (_coreLock)
        {
            if (_ctx == nint.Zero) return list;
            int cap = Math.Clamp(maxResults, 1, 256);
            uint* addrs = stackalloc uint[cap];
            uint* vals = stackalloc uint[cap];
            int count = NativeCoreBindings.storm_nes_mem_search_get_results(_ctx, addrs, vals, cap);
            for (int i = 0; i < count; i++) list.Add((addrs[i], vals[i]));
        }
        return list;
    }

    public bool WriteMemoryValue(StormMemoryRegion region, uint offset, uint value, int sizeBytes)
    {
        if (_hardcoreMode)
        {
            StatusMessage?.Invoke(NesLoc.T("CoreWriteRamHardcoreBlocked"));
            return false;
        }
        lock (_coreLock)
        {
            if (_ctx == nint.Zero) return false;
            int sz = Math.Clamp(sizeBytes, 1, 4);
            byte* buf = stackalloc byte[4];
            buf[0] = (byte)(value & 0xFF);
            buf[1] = (byte)((value >> 8) & 0xFF);
            buf[2] = (byte)((value >> 16) & 0xFF);
            buf[3] = (byte)((value >> 24) & 0xFF);
            return NativeCoreBindings.storm_nes_write_memory(_ctx, (int)region, offset, buf, (nuint)sz) == 0;
        }
    }

    public void SetHardcoreMode(bool enabled, NesAppSettings settings, NesCheatService cheatService, RetroAchievementsService raService)
    {
        _raService = raService;
        bool wasHardcore = _hardcoreMode;
        _hardcoreMode = enabled && raService.IsEnabled;
        raService.IsHardcoreMode = enabled;
        settings.RetroAchievementsHardcoreMode = enabled;

        if (_ctx == nint.Zero || !NativeCoreBindings.IsAvailable)
        {
            return;
        }

        if (_hardcoreMode)
        {
            bool needsReset = false;
            lock (_coreLock)
            {
                if (_isRunning)
                {
                    NativeCoreBindings.storm_nes_cheats_clear(_ctx);
                    if (_fastForwardActive && _fastForwardMult < 1.0f)
                    {
                        _fastForwardActive = false;
                        _fastForwardMult = 1.0f;
                        NativeCoreBindings.storm_nes_set_fast_forward(_ctx, 1.0f);
                    }
                }
                int rc = NativeCoreBindings.storm_nes_set_hardcore_mode(_ctx, 1);
                needsReset = _isRunning && (rc == 1 || !wasHardcore);
                if (needsReset)
                {
                    FlushSramLocked();
                    NativeCoreBindings.storm_nes_reset(_ctx);
                    NativeCoreBindings.storm_nes_ra_reset(_ctx);
                }
            }
            ApplySettings(settings, hardcoreActive: true);
            if (needsReset)
            {
                lock (_raStateLock)
                {
                    _measuredProgress.Clear();
                    _primedAchievements.Clear();
                }
                if (_activeRaSession != null && !string.IsNullOrWhiteSpace(_activeGameHash))
                {
                    _ = ActivateRaSessionAsync(_activeRaSession, _activeGameHash);
                }
                StatusMessage?.Invoke(NesLoc.T("CoreHardcoreActivated"));
            }
        }
        else
        {
            lock (_coreLock)
            {
                NativeCoreBindings.storm_nes_set_hardcore_mode(_ctx, 0);
                if (_isRunning)
                {
                    cheatService.ApplyToNative(_ctx, cheatsAllowed: true);
                }
            }
            ApplySettings(settings, hardcoreActive: false);
            if (_activeRaSession != null && !string.IsNullOrWhiteSpace(_activeGameHash))
            {
                _ = ActivateRaSessionAsync(_activeRaSession, _activeGameHash);
            }
            if (wasHardcore && _isRunning)
            {
                StatusMessage?.Invoke(NesLoc.T("CoreSwitchedCasual"));
            }
        }
    }

    public Task ActivateRaSessionAsync(RaGameSessionInfo session, string gameHash, CancellationToken ct = default)
    {
        var raService = _raService;
        if (_ctx == nint.Zero || !_isRunning || raService == null || !raService.IsEnabled)
        {
            return Task.CompletedTask;
        }

        bool hardcore = _hardcoreMode;
        lock (_raStateLock)
        {
            _activeRaSession = session;
            _activeGameHash = gameHash;
            _measuredProgress.Clear();
            _primedAchievements.Clear();
            _currentRichPresence = string.Empty;
        }

        lock (_coreLock)
        {
            if (_ctx == nint.Zero || !_isRunning) return Task.CompletedTask;
            NativeCoreBindings.storm_nes_ra_clear_all(_ctx);
            NativeCoreBindings.storm_nes_set_hardcore_mode(_ctx, hardcore ? 1 : 0);

            foreach (var ach in session.Achievements)
            {
                bool isCore = ach.Flags == 3 || ach.Flags == 0;
                if (!isCore && (hardcore || !raService.IsUnofficialEnabled)) continue;

                bool alreadyEarned = hardcore ? ach.UnlockedHardcore : (ach.Unlocked || ach.UnlockedHardcore);
                if (alreadyEarned && !raService.IsEncoreMode) continue;
                if (string.IsNullOrWhiteSpace(ach.MemAddr)) continue;

                NativeCoreBindings.storm_nes_ra_activate_achievement(_ctx, (uint)ach.Id, ach.MemAddr);
            }

            if (hardcore || raService.LeaderboardsEnabled)
            {
                foreach (var lb in session.Leaderboards)
                {
                    if (string.IsNullOrWhiteSpace(lb.Mem)) continue;
                    NativeCoreBindings.storm_nes_ra_activate_leaderboard(_ctx, (uint)lb.Id, lb.Mem, lb.Format);
                }
            }

            if ((hardcore || raService.IsRichPresenceEnabled) && !string.IsNullOrWhiteSpace(session.RichPresencePatch))
            {
                NativeCoreBindings.storm_nes_ra_activate_rich_presence(_ctx, session.RichPresencePatch);
            }
        }

        return raService.StartSessionAsync(session.GameId, gameHash, hardcore, ct).ContinueWith(_ =>
        {
            RaSessionActivated?.Invoke(session, hardcore);
            StartRaPingTimer();
        }, TaskScheduler.Default);
    }

    public void PollRaEvents()
    {
        if (_ctx == nint.Zero || !_isRunning || _isPaused || _raService == null || !_raService.IsEnabled) return;

        List<StormNesRaEvent>? events = null;
        string? rpSnapshot = null;

        lock (_coreLock)
        {
            if (_ctx == nint.Zero || !_isRunning) return;
            for (int i = 0; i < 32; i++)
            {
                if (!NativeCoreBindings.PollRaEvent(_ctx, out var ev)) break;
                events ??= [];
                events.Add(ev);
            }

            if ((_frameCounter % 120) == 0)
            {
                string rp = NativeCoreBindings.GetRichPresence(_ctx);
                if (!string.Equals(rp, _currentRichPresence, StringComparison.Ordinal))
                {
                    _currentRichPresence = rp;
                    rpSnapshot = rp;
                }
            }
        }

        if (rpSnapshot != null)
        {
            RaRichPresenceUpdated?.Invoke(rpSnapshot);
        }

        if (events == null) return;

        RaGameSessionInfo? session;
        string gameHash;
        lock (_raStateLock)
        {
            session = _activeRaSession;
            gameHash = _activeGameHash;
        }

        foreach (var ev in events)
        {
            var type = (StormRaEventType)ev.type;
            string fmt = ev.GetFormatted();
            switch (type)
            {
                case StormRaEventType.AchTriggered:
                {
                    var ach = session?.Achievements.FirstOrDefault(a => a.Id == (int)ev.id)
                        ?? new RaAchievementInfo((int)ev.id, NesLoc.Format("CoreAchFallbackFmt", ev.id), string.Empty, 0, string.Empty, string.Empty, false, false);
                    bool hc = _hardcoreMode;
                    if (hc && ach.Flags != 3 && ach.Flags != 0) break;
                    bool alreadyEarned = hc ? ach.UnlockedHardcore : (ach.Unlocked || ach.UnlockedHardcore);
                    lock (_raStateLock)
                    {
                        _primedAchievements.Remove(ev.id);
                    }
                    RaChallengePrimedChanged?.Invoke(ev.id, ach.Title, false);
                    RaAchievementUnlocked?.Invoke(ach, hc);
                    if (!alreadyEarned)
                    {
                        _ = Task.Run(() => _raService.AwardAchievementAsync((int)ev.id, hc, gameHash));
                    }
                    break;
                }
                case StormRaEventType.AchPrimed:
                {
                    string title = session?.Achievements.FirstOrDefault(a => a.Id == (int)ev.id)?.Title ?? NesLoc.Format("CoreChallengeFallbackFmt", ev.id);
                    lock (_raStateLock) _primedAchievements.Add(ev.id);
                    RaChallengePrimedChanged?.Invoke(ev.id, title, true);
                    break;
                }
                case StormRaEventType.AchUnprimed:
                case StormRaEventType.AchReset:
                {
                    string title = session?.Achievements.FirstOrDefault(a => a.Id == (int)ev.id)?.Title ?? NesLoc.Format("CoreChallengeFallbackFmt", ev.id);
                    lock (_raStateLock) _primedAchievements.Remove(ev.id);
                    RaChallengePrimedChanged?.Invoke(ev.id, title, false);
                    break;
                }
                case StormRaEventType.AchMeasured:
                {
                    string title = session?.Achievements.FirstOrDefault(a => a.Id == (int)ev.id)?.Title ?? NesLoc.Format("CoreAchFallbackFmt", ev.id);
                    lock (_raStateLock)
                    {
                        _measuredProgress[ev.id] = (ev.value, ev.target, fmt);
                    }
                    RaMeasuredProgressUpdated?.Invoke(ev.id, title, ev.value, ev.target, fmt);
                    break;
                }
                case StormRaEventType.LboardStarted:
                case StormRaEventType.LboardUpdated:
                case StormRaEventType.LboardCanceled:
                case StormRaEventType.LboardTriggered:
                {
                    string title = session?.Leaderboards.FirstOrDefault(l => l.Id == (int)ev.id)?.Title ?? NesLoc.Format("CoreLbFallbackFmt", ev.id);
                    RaLeaderboardUpdated?.Invoke(ev.id, title, ev.value, fmt, type);
                    if (type == StormRaEventType.LboardTriggered && _hardcoreMode)
                    {
                        int score = ev.value;
                        uint lbId = ev.id;
                        _ = Task.Run(() => _raService.SubmitLeaderboardAsync((int)lbId, score, gameHash, true));
                    }
                    break;
                }
            }
        }
    }

    private void StartRaPingTimer()
    {
        StopRaPingTimer();
        _raPingTimer = new Timer(_ => _ = SendRaPingTickAsync(), null, TimeSpan.FromSeconds(5), TimeSpan.FromMinutes(2));
    }

    private void StopRaPingTimer()
    {
        _raPingTimer?.Dispose();
        _raPingTimer = null;
    }

    private Task SendRaPingTickAsync()
    {
        var raService = _raService;
        if (!_isRunning || raService == null || !raService.IsLoggedIn) return Task.CompletedTask;
        RaGameSessionInfo? session;
        string gameHash;
        lock (_raStateLock)
        {
            session = _activeRaSession;
            gameHash = _activeGameHash;
        }
        if (session == null || session.GameId <= 0) return Task.CompletedTask;

        string rp = string.Empty;
        lock (_coreLock)
        {
            if (_ctx != nint.Zero && _isRunning)
            {
                rp = NativeCoreBindings.GetRichPresence(_ctx);
                _currentRichPresence = rp;
            }
        }
        if (!string.IsNullOrEmpty(rp)) RaRichPresenceUpdated?.Invoke(rp);
        return raService.SendPingAsync(session.GameId, gameHash, rp, _hardcoreMode);
    }

    private void RefreshVideoInfoLocked()
    {
        if (_ctx == nint.Zero) return;
        int w = 0, h = 0;
        float fps = 0f;
        if (NativeCoreBindings.storm_nes_get_video_info(_ctx, &w, &h, &fps) == 0 && w > 0 && h > 0)
        {
            int upW = w, upH = h;
            NativeCoreBindings.storm_nes_get_upscaled_size(_ctx, &upW, &upH);
            if (upW > 0 && upH > 0) { w = upW; h = upH; }
            lock (_frameLock)
            {
                _frameWidth = w;
                _frameHeight = h;
                _targetFps = fps > 10f ? fps : (float)NominalGbaFps;
                _framePeriodTicks = (long)Math.Round(Stopwatch.Frequency / Math.Max(30.0, _targetFps));
                int bytes = w * h * 4;
                if (_frameBgra.Length != bytes)
                {
                    _frameBgra = new byte[bytes];
                    _prevFrameBgra = new byte[bytes];
                    _frameSeq = 0;
                }
                else if (_prevFrameBgra.Length != bytes)
                {
                    _prevFrameBgra = new byte[bytes];
                }
            }
        }
    }

    private void CopyFrameLocked()
    {
        if (_ctx == nint.Zero) return;
        int upW = 0, upH = 0;
        NativeCoreBindings.storm_nes_get_upscaled_size(_ctx, &upW, &upH);
        lock (_frameLock)
        {
            int w = upW > 0 ? upW : _frameWidth;
            int h = upH > 0 ? upH : _frameHeight;
            _frameWidth = w;
            _frameHeight = h;
            int need = w * h * 4;
            if (_frameBgra.Length == need)
            {
                if (_prevFrameBgra.Length != need)
                {
                    _prevFrameBgra = new byte[need];
                }
                if (_frameSeq > 0)
                {
                    (_prevFrameBgra, _frameBgra) = (_frameBgra, _prevFrameBgra);
                }
            }
            else
            {
                _frameBgra = new byte[need];
                _prevFrameBgra = new byte[need];
                _frameSeq = 0;
            }
            fixed (byte* dst = _frameBgra)
            {
                int outW = w, outH = h;
                NativeCoreBindings.storm_nes_copy_upscaled_frame(_ctx, (uint*)dst, w, (int)StormPixelFormat.Bgra8888, &outW, &outH);
            }
            if (_frameSeq == 0)
            {
                Buffer.BlockCopy(_frameBgra, 0, _prevFrameBgra, 0, need);
            }
            _frameSeq++;
            _lastFrameTicks = Stopwatch.GetTimestamp();
        }
    }

    private void FlushSramLocked()
    {
        if (_ctx == nint.Zero || string.IsNullOrWhiteSpace(_activeSramPath)) return;
        if (NativeCoreBindings.storm_nes_is_sram_dirty(_ctx) != 0 || !_sramLoaded)
        {
            Directory.CreateDirectory(StormNesPaths.SavesDirectory);
            if (NativeCoreBindings.storm_nes_save_sram_file(_ctx, _activeSramPath) == 0)
            {
                _sramLoaded = true;
            }
        }
    }

    private void TryAutoApplyAdjacentPatchLocked(string romPath)
    {
        string dir = Path.GetDirectoryName(romPath) ?? string.Empty;
        string stem = Path.GetFileNameWithoutExtension(romPath);
        string[] exts = [".bps", ".ups", ".ips"];
        foreach (string ext in exts)
        {
            string candidate = Path.Combine(dir, stem + ext);
            if (File.Exists(candidate))
            {
                NativeCoreBindings.storm_nes_apply_patch_file(_ctx, candidate);
                return;
            }
        }
    }

    public void Dispose()
    {
        Stop();
        _audioOut.Dispose();
        lock (_coreLock)
        {
            if (_ctx != nint.Zero)
            {
                NativeCoreBindings.storm_nes_destroy(_ctx);
                _ctx = nint.Zero;
            }
        }
    }
}
