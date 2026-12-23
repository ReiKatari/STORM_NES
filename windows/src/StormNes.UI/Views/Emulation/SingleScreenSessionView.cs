// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Controls;
using Avalonia.Input;
using Avalonia.Interactivity;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Media.Imaging;
using Avalonia.Platform;
using Avalonia.Threading;
using Storm.AuroraFluid.Kit.Icons;
using Storm.AuroraFluid.Kit.Services;
using StormNes.Core.Configuration;
using StormNes.Core.Engine;
using StormNes.Core.Localization;
using StormNes.Core.Native;
using StormNes.Core.Paths;
using StormNes.Core.Subsystems;
using StormNes.UI.Common;

namespace StormNes.UI.Views.Emulation;

/// <summary>
/// Single-screen NES / Famicom / FDS / Dendy / Arcade / NESmaker emulation viewport with WriteableBitmap rendering,
/// SkiaSharp 3D console skin frame, per-system interactive button overlay, Zapper lightgun, FDS disk controls,
/// keyboard + XInput + touch/pointer merging, and quick-action HUD bar.
/// </summary>
public class SingleScreenSessionView : Grid
{
    private readonly Border _hudBar;
    private readonly TextBlock _statsText;
    private readonly TextBlock _ffText;
    private readonly Button _ffBtn;
    private readonly TextBlock _skinLabel;
    private readonly Button _skinBtn;
    private readonly TextBlock _ovLabel;
    private readonly Button _ovBtn;
    private readonly TextBlock _rwLabel;
    private readonly Button _rwBtn;
    private readonly TextBlock _fsLabel;
    private readonly Button _fsBtn;
    private readonly TextBlock _svLabel;
    private readonly Button _svBtn;
    private readonly TextBlock _ldLabel;
    private readonly Button _ldBtn;
    private readonly TextBlock _ssLabel;
    private readonly Button _ssBtn;
    private readonly TextBlock _psLabel;
    private readonly Button _psBtn;
    private readonly TextBlock _exLabel;
    private readonly Button _exBtn;
    private readonly TextBlock _shakeLabel;
    private readonly Button _shakeBtn;
    private readonly Button _trBtn;
    private readonly List<TextBlock> _collapsibleHudLabels = [];
    private readonly Grid _stageHost;
    private readonly Image _chassisImage;
    private readonly SkiaLcdViewportControl _lcdViewport;
    private readonly Image _overlayImage;
    private readonly Border _fpsHudOverlay;
    private readonly TextBlock _fpsHudText;
    private readonly Border _fsExitBanner;
    private readonly TextBlock _fsExitBannerLabel;
    private readonly Nes3DBootOverlay _bootSplash;
    private readonly EmulationPauseOverlay _pauseOverlay;
    private readonly DispatcherTimer _uiTimer;
    private readonly DispatcherTimer _shakePulseTimer;
    private bool _fgLoopActive;
    private bool _fgLoopScheduled;

    // Live RetroAchievements HUD overlays
    private readonly Border _raBannerCard;
    private readonly TextBlock _raBannerTitle;
    private readonly TextBlock _raBannerSub;
    private readonly DispatcherTimer _raBannerTimer;

    private readonly Border _raToastCard;
    private readonly TextBlock _raToastBadge;
    private readonly TextBlock _raToastTitle;
    private readonly TextBlock _raToastDesc;
    private readonly DispatcherTimer _raToastTimer;

    private readonly Border _raChallengePill;
    private readonly TextBlock _raChallengeText;
    private readonly Border _raMeasuredPill;
    private readonly TextBlock _raMeasuredText;
    private readonly DispatcherTimer _raMeasuredTimer;
    private readonly Border _raLeaderboardPill;
    private readonly TextBlock _raLeaderboardText;
    private readonly DispatcherTimer _raLeaderboardTimer;

    private int _lcdW;
    private int _lcdH;
    private Rect _lastViewportRect;

    private StormPlatform _lastSkinPlatform = StormPlatform.None;
    private string _lastSkinKey = string.Empty;
    private uint _lastOverlayMask = uint.MaxValue;
    private string _lastOverlayKey = string.Empty;
    private List<OverlayHitbox> _hitboxes = [];
    private uint _keyboardMask;
    private uint _pointerOverlayMask;
    private uint _keyboardTurboMask;
    private uint _pointerOverlayTurboMask;
    private uint _hudShakeMask;
    private int _activeSlot;
    private bool _isPointerDownOnOverlay;

    public SingleScreenSessionView()
    {
        Background = Brushes.Black;
        Focusable = true;
        RowDefinitions = new RowDefinitions("Auto,*");

        // Top HUD Bar (responsive WrapPanel + collapsible labels below 1060px)
        _hudBar = new Border
        {
            MinHeight = 38,
            Background = new SolidColorBrush(Color.FromArgb(230, 12, 16, 28)),
            BorderBrush = new SolidColorBrush(Color.FromArgb(55, 255, 255, 255)),
            BorderThickness = new Thickness(0, 0, 0, 1),
            Padding = new Thickness(10, 4)
        };
        var hudGrid = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto"), ColumnSpacing = 10 };

        var actionsWrap = new WrapPanel { Orientation = Orientation.Horizontal, VerticalAlignment = VerticalAlignment.Center };
        var skinBtn = CreateHudPill(AuroraIconKind.ShaderPrism, NesLoc.T("HudSkinBtn"), Color.Parse("#8BAC0F"), CyclePlatformSkin);
        _skinBtn = skinBtn.Btn;
        _skinLabel = skinBtn.Label;
        actionsWrap.Children.Add(skinBtn.Btn);

        var ovBtn = CreateHudPill(AuroraIconKind.DualScreenLayout, NesLoc.T("HudOverlayBtn"), Color.Parse("#7B42F6"), ToggleControlsDeck);
        _ovBtn = ovBtn.Btn;
        _ovLabel = ovBtn.Label;
        _collapsibleHudLabels.Add(ovBtn.Label);
        actionsWrap.Children.Add(ovBtn.Btn);

        var rwBtn = CreateHudPill(AuroraIconKind.RewindVortex, NesLoc.T("HudRewindBtn"), Color.Parse("#38BDF8"), PerformRewind);
        _rwBtn = rwBtn.Btn;
        _rwLabel = rwBtn.Label;
        _collapsibleHudLabels.Add(rwBtn.Label);
        SpeedHotkeyGestureController.AttachToButton(
            _rwBtn,
            isActive: () => StormNesUiState.Instance.Emulator.IsRewinding,
            onSetActive: SetRewindActiveFromHud,
            onOpenSpeedMenu: OpenRewindSpeedMenu);
        actionsWrap.Children.Add(rwBtn.Btn);

        var ffPair = CreateHudPill(AuroraIconKind.FastForwardBolt, NesLoc.Format("HudFastForwardFmt", 1.0f), Color.Parse("#F59E0B"), ToggleFastForward);
        _ffBtn = ffPair.Btn;
        _ffText = ffPair.Label;
        SpeedHotkeyGestureController.AttachToButton(
            _ffBtn,
            isActive: () => StormNesUiState.Instance.Emulator.IsFastForward,
            onSetActive: SetFastForwardActiveFromHud,
            onOpenSpeedMenu: OpenFastForwardSpeedMenu);
        actionsWrap.Children.Add(ffPair.Btn);

        var fdsBtn = CreateHudPill(AuroraIconKind.SaveSlotRibbon, NesLoc.T("HudFdsFlipBtn"), Color.Parse("#D97706"), TriggerFdsFlipSide);
        _shakeBtn = fdsBtn.Btn;
        _shakeLabel = fdsBtn.Label;
        _shakeBtn.IsVisible = false;
        _collapsibleHudLabels.Add(fdsBtn.Label);
        actionsWrap.Children.Add(fdsBtn.Btn);

        var fsBtn = CreateHudPill(AuroraIconKind.FullScreenExpand, NesLoc.T("HudFullscreenBtn"), Color.Parse("#06B6D4"), () => StormNesUiState.Instance.RequestToggleFullscreen());
        _fsBtn = fsBtn.Btn;
        _fsLabel = fsBtn.Label;
        _collapsibleHudLabels.Add(fsBtn.Label);
        actionsWrap.Children.Add(fsBtn.Btn);

        var svBtn = CreateHudPill(AuroraIconKind.SaveSlotRibbon, NesLoc.T("HudSaveStateBtn"), Color.Parse("#10B981"), () => PerformQuickSave(_activeSlot));
        _svBtn = svBtn.Btn;
        _svLabel = svBtn.Label;
        _collapsibleHudLabels.Add(svBtn.Label);
        actionsWrap.Children.Add(svBtn.Btn);

        var ldBtn = CreateHudPill(AuroraIconKind.LoadSlotArrow, NesLoc.T("HudLoadStateBtn"), Color.Parse("#38BDF8"), () => PerformQuickLoad(_activeSlot));
        _ldBtn = ldBtn.Btn;
        _ldLabel = ldBtn.Label;
        _collapsibleHudLabels.Add(ldBtn.Label);
        actionsWrap.Children.Add(ldBtn.Btn);

        var ssBtn = CreateHudPill(AuroraIconKind.ScreenshotCamera, NesLoc.T("HudScreenshotBtn"), Color.Parse("#EC4899"), TakeScreenshot);
        _ssBtn = ssBtn.Btn;
        _ssLabel = ssBtn.Label;
        _collapsibleHudLabels.Add(ssBtn.Label);
        actionsWrap.Children.Add(ssBtn.Btn);

        var psBtn = CreateHudPill(AuroraIconKind.PauseTwin, NesLoc.T("HudPauseBtn"), Color.Parse("#F59E0B"), TogglePauseMenu);
        _psBtn = psBtn.Btn;
        _psLabel = psBtn.Label;
        _collapsibleHudLabels.Add(psBtn.Label);
        actionsWrap.Children.Add(psBtn.Btn);

        var trBtn = CreateHudPill(AuroraIconKind.AiTranslatorSpark, NesLoc.T("HudTranslateBtn"), Color.Parse("#A855F7"), () =>
            StormNesUiState.Instance.NotifyStatus(NesLoc.T("HudTranslateReady")));
        _trBtn = trBtn.Btn;
        _trBtn.IsVisible = StormNesUiState.Instance.Settings.ShowTranslateButton;
        _collapsibleHudLabels.Add(trBtn.Label);
        actionsWrap.Children.Add(trBtn.Btn);

        var exBtn = CreateHudPill(AuroraIconKind.StopOctagon, NesLoc.T("HudExitBtn"), Color.Parse("#EF4444"), () => StormNesUiState.Instance.StopEmulation());
        _exBtn = exBtn.Btn;
        _exLabel = exBtn.Label;
        _collapsibleHudLabels.Add(exBtn.Label);
        actionsWrap.Children.Add(exBtn.Btn);

        hudGrid.Children.Add(actionsWrap);

        _statsText = new TextBlock
        {
            Text = "--.- FPS",
            FontSize = 11,
            FontWeight = FontWeight.SemiBold,
            Foreground = new SolidColorBrush(Color.Parse("#CBD5E1")),
            HorizontalAlignment = HorizontalAlignment.Right,
            VerticalAlignment = VerticalAlignment.Center
        };
        hudGrid.Children.Add(_statsText);
        Grid.SetColumn(_statsText, 1);

        _hudBar.Child = hudGrid;
        Children.Add(_hudBar);

        PropertyChanged += (_, ch) =>
        {
            if (ch.Property == BoundsProperty && Bounds.Width > 0)
            {
                bool compact = Bounds.Width < 1060;
                foreach (var lbl in _collapsibleHudLabels) lbl.IsVisible = !compact;
            }
        };

        // Stage Viewport
        _stageHost = new Grid { ClipToBounds = true, Background = new SolidColorBrush(Color.Parse("#070911")) };
        _chassisImage = new Image { Stretch = Stretch.Fill, IsHitTestVisible = false };
        _lcdViewport = new SkiaLcdViewportControl
        {
            HorizontalAlignment = HorizontalAlignment.Left,
            VerticalAlignment = VerticalAlignment.Top,
            IsHitTestVisible = false
        };
        _overlayImage = new Image { Stretch = Stretch.Fill, Cursor = new Cursor(StandardCursorType.Hand) };

        _overlayImage.PointerPressed += OnOverlayPointerPressed;
        _overlayImage.PointerMoved += OnOverlayPointerMoved;
        _overlayImage.PointerReleased += OnOverlayPointerReleased;
        _overlayImage.PointerCaptureLost += (_, _) => ReleaseOverlayButtons();

        _stageHost.Children.Add(_chassisImage);
        _stageHost.Children.Add(_lcdViewport);
        _stageHost.Children.Add(_overlayImage);

        // Toggleable FPS / Frame-Time HUD Overlay (F3 + Settings.ShowFpsOverlay)
        _fpsHudText = new TextBlock
        {
            Text = "--.- FPS  |  --.- ms",
            FontSize = 11.5,
            FontWeight = FontWeight.Bold,
            FontFamily = new FontFamily("Consolas, Cascadia Mono, monospace"),
            Foreground = new SolidColorBrush(Color.Parse("#38BDF8"))
        };
        _fpsHudOverlay = new Border
        {
            IsVisible = StormNesUiState.Instance.Settings.ShowFpsOverlay,
            IsHitTestVisible = false,
            HorizontalAlignment = HorizontalAlignment.Left,
            VerticalAlignment = VerticalAlignment.Top,
            Margin = new Thickness(14, 14, 0, 0),
            Padding = new Thickness(10, 5),
            CornerRadius = new CornerRadius(8),
            Background = new SolidColorBrush(Color.FromArgb(205, 10, 14, 24)),
            BorderBrush = new SolidColorBrush(Color.FromArgb(95, 56, 189, 248)),
            BorderThickness = new Thickness(1),
            Child = _fpsHudText
        };
        _stageHost.Children.Add(_fpsHudOverlay);

        // Fullscreen Top-Center Hover-Reveal Exit Banner (STORM DS Parity #15)
        _fsExitBannerLabel = new TextBlock
        {
            Text = NesLoc.T("HudExitFullscreenBanner"),
            FontSize = 12,
            FontWeight = FontWeight.SemiBold,
            Foreground = Brushes.White,
            VerticalAlignment = VerticalAlignment.Center
        };
        var fsExitRow = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 8, VerticalAlignment = VerticalAlignment.Center };
        fsExitRow.Children.Add(new AuroraVectorIcon { Kind = AuroraIconKind.FullScreenExpand, Size = 14, VerticalAlignment = VerticalAlignment.Center });
        fsExitRow.Children.Add(_fsExitBannerLabel);
        _fsExitBanner = new Border
        {
            IsVisible = false,
            HorizontalAlignment = HorizontalAlignment.Center,
            VerticalAlignment = VerticalAlignment.Top,
            Margin = new Thickness(0, 12, 0, 0),
            Padding = new Thickness(16, 8),
            CornerRadius = new CornerRadius(10),
            Background = new SolidColorBrush(Color.FromArgb(232, 12, 16, 28)),
            BorderBrush = new SolidColorBrush(Color.FromArgb(140, 56, 189, 248)),
            BorderThickness = new Thickness(1),
            Cursor = new Cursor(StandardCursorType.Hand),
            Child = fsExitRow
        };
        _fsExitBanner.PointerPressed += (_, e) =>
        {
            e.Handled = true;
            AuroraTactileFeedbackService.Instance.PlayClick();
            _fsExitBanner.IsVisible = false;
            StormNesUiState.Instance.RequestToggleFullscreen();
        };
        _stageHost.Children.Add(_fsExitBanner);

        _stageHost.AddHandler(PointerMovedEvent, OnStagePointerMoved, RoutingStrategies.Tunnel);
        _stageHost.PointerExited += (_, _) => _fsExitBanner.IsVisible = false;

        // Live RetroAchievements HUD Layer
        var raHudLayer = new Grid { IsHitTestVisible = false, Margin = new Thickness(14) };

        _raBannerTitle = new TextBlock { FontSize = 13, FontWeight = FontWeight.Black, Foreground = Brushes.White, HorizontalAlignment = HorizontalAlignment.Center };
        _raBannerSub = new TextBlock { FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = new SolidColorBrush(Color.Parse("#E2E8F0")), HorizontalAlignment = HorizontalAlignment.Center };
        _raBannerCard = new Border
        {
            IsVisible = false,
            HorizontalAlignment = HorizontalAlignment.Center,
            VerticalAlignment = VerticalAlignment.Top,
            Padding = new Thickness(18, 9),
            CornerRadius = new CornerRadius(12),
            Background = new SolidColorBrush(Color.FromArgb(230, 11, 15, 25)),
            BorderThickness = new Thickness(1.5),
            Child = new StackPanel
            {
                Spacing = 2,
                Children = { _raBannerTitle, _raBannerSub }
            }
        };
        raHudLayer.Children.Add(_raBannerCard);

        _raToastBadge = new TextBlock { FontSize = 10, FontWeight = FontWeight.Black };
        _raToastTitle = new TextBlock { FontSize = 12.5, FontWeight = FontWeight.Bold, Foreground = Brushes.White, TextWrapping = TextWrapping.Wrap };
        _raToastDesc = new TextBlock { FontSize = 11, Foreground = new SolidColorBrush(Color.Parse("#CBD5E1")), TextWrapping = TextWrapping.Wrap };
        _raToastCard = new Border
        {
            IsVisible = false,
            MaxWidth = 340,
            HorizontalAlignment = HorizontalAlignment.Right,
            VerticalAlignment = VerticalAlignment.Top,
            Padding = new Thickness(14, 10),
            CornerRadius = new CornerRadius(12),
            Background = new SolidColorBrush(Color.FromArgb(236, 15, 23, 42)),
            BorderBrush = new SolidColorBrush(Color.Parse("#FACC15")),
            BorderThickness = new Thickness(1.5),
            Child = new StackPanel
            {
                Spacing = 3,
                Children =
                {
                    new StackPanel
                    {
                        Orientation = Orientation.Horizontal,
                        Spacing = 6,
                        Children =
                        {
                            new AuroraVectorIcon { Kind = AuroraIconKind.TrophyCrown, Size = 15, VerticalAlignment = VerticalAlignment.Center },
                            _raToastBadge
                        }
                    },
                    _raToastTitle,
                    _raToastDesc
                }
            }
        };
        raHudLayer.Children.Add(_raToastCard);

        var statusBottomStack = new StackPanel
        {
            Spacing = 6,
            HorizontalAlignment = HorizontalAlignment.Left,
            VerticalAlignment = VerticalAlignment.Bottom
        };

        _raChallengeText = new TextBlock { FontSize = 11, FontWeight = FontWeight.Bold, Foreground = new SolidColorBrush(Color.Parse("#FDE047")) };
        _raChallengePill = new Border
        {
            IsVisible = false,
            Padding = new Thickness(10, 5),
            CornerRadius = new CornerRadius(8),
            Background = new SolidColorBrush(Color.FromArgb(220, 30, 27, 15)),
            BorderBrush = new SolidColorBrush(Color.Parse("#FACC15")),
            BorderThickness = new Thickness(1),
            Child = _raChallengeText
        };
        statusBottomStack.Children.Add(_raChallengePill);

        _raMeasuredText = new TextBlock { FontSize = 11, FontWeight = FontWeight.SemiBold, Foreground = new SolidColorBrush(Color.Parse("#BAE6FD")) };
        _raMeasuredPill = new Border
        {
            IsVisible = false,
            Padding = new Thickness(10, 5),
            CornerRadius = new CornerRadius(8),
            Background = new SolidColorBrush(Color.FromArgb(220, 12, 24, 38)),
            BorderBrush = new SolidColorBrush(Color.Parse("#38BDF8")),
            BorderThickness = new Thickness(1),
            Child = _raMeasuredText
        };
        statusBottomStack.Children.Add(_raMeasuredPill);

        _raLeaderboardText = new TextBlock { FontSize = 11, FontWeight = FontWeight.SemiBold, Foreground = new SolidColorBrush(Color.Parse("#DDD6FE")) };
        _raLeaderboardPill = new Border
        {
            IsVisible = false,
            Padding = new Thickness(10, 5),
            CornerRadius = new CornerRadius(8),
            Background = new SolidColorBrush(Color.FromArgb(220, 24, 16, 42)),
            BorderBrush = new SolidColorBrush(Color.Parse("#A855F7")),
            BorderThickness = new Thickness(1),
            Child = _raLeaderboardText
        };
        statusBottomStack.Children.Add(_raLeaderboardPill);

        raHudLayer.Children.Add(statusBottomStack);
        _stageHost.Children.Add(raHudLayer);

        _raBannerTimer = new DispatcherTimer { Interval = TimeSpan.FromSeconds(4) };
        _raBannerTimer.Tick += (_, _) => { _raBannerTimer.Stop(); _raBannerCard.IsVisible = false; };

        _raToastTimer = new DispatcherTimer { Interval = TimeSpan.FromSeconds(4.5) };
        _raToastTimer.Tick += (_, _) => { _raToastTimer.Stop(); _raToastCard.IsVisible = false; };

        _raMeasuredTimer = new DispatcherTimer { Interval = TimeSpan.FromSeconds(4) };
        _raMeasuredTimer.Tick += (_, _) => { _raMeasuredTimer.Stop(); _raMeasuredPill.IsVisible = false; };

        _raLeaderboardTimer = new DispatcherTimer { Interval = TimeSpan.FromSeconds(4) };
        _raLeaderboardTimer.Tick += (_, _) => { _raLeaderboardTimer.Stop(); _raLeaderboardPill.IsVisible = false; };

        _stageHost.PropertyChanged += (_, ch) =>
        {
            if (ch.Property == BoundsProperty) InvalidateStageVisuals(force: true);
        };
        Children.Add(_stageHost);
        Grid.SetRow(_stageHost, 1);

        // 3D Boot Splash
        _bootSplash = new Nes3DBootOverlay();
        Children.Add(_bootSplash);
        Grid.SetRowSpan(_bootSplash, 2);

        // Pause Overlay
        _pauseOverlay = new EmulationPauseOverlay { IsVisible = false };
        _pauseOverlay.ResumeRequested += () => SetPauseOverlay(false);
        _pauseOverlay.StopRequested += () => StormNesUiState.Instance.StopEmulation();
        _pauseOverlay.SaveSlotRequested += PerformQuickSave;
        _pauseOverlay.LoadSlotRequested += PerformQuickLoad;
        _pauseOverlay.RewindRequested += PerformRewind;
        _pauseOverlay.ResetRequested += () =>
        {
            StormNesUiState.Instance.Emulator.Reset();
            SetPauseOverlay(false);
        };
        Children.Add(_pauseOverlay);
        Grid.SetRowSpan(_pauseOverlay, 2);

        _uiTimer = new DispatcherTimer { Interval = TimeSpan.FromMilliseconds(16) };
        _uiTimer.Tick += OnUiTick;

        _shakePulseTimer = new DispatcherTimer { Interval = TimeSpan.FromMilliseconds(220) };
        _shakePulseTimer.Tick += (_, _) =>
        {
            _shakePulseTimer.Stop();
            _hudShakeMask = 0;
            PushMasks();
        };

        StormNesUiState.Instance.EmulationStarted += OnEmulationStarted;
        StormNesUiState.Instance.EmulationStopped += OnEmulationStopped;
        NesLoc.LanguageChanged += _ => Dispatcher.UIThread.Post(RefreshLocalization);
        StormNesUiState.Instance.SettingsSaved += () => Dispatcher.UIThread.Post(() =>
        {
            _fpsHudOverlay.IsVisible = StormNesUiState.Instance.Settings.ShowFpsOverlay;
            _trBtn.IsVisible = StormNesUiState.Instance.Settings.ShowTranslateButton;
            UpdateHardcoreHudButtons();
            EnsureFrameGenLoop();
        });
        StormNesUiState.Instance.SkinOrOverlayChanged += () =>
        {
            _trBtn.IsVisible = StormNesUiState.Instance.Settings.ShowTranslateButton;
            InvalidateStageVisuals(force: true);
            EnsureFrameGenLoop();
        };
        StormNesUiState.Instance.FullscreenChanged += fs =>
        {
            _hudBar.IsVisible = !fs;
            if (!fs) _fsExitBanner.IsVisible = false;
            InvalidateStageVisuals(force: true);
        };

        var emu = StormNesUiState.Instance.Emulator;
        emu.RaSessionActivated += (session, hardcore) => Dispatcher.UIThread.Post(() =>
        {
            UpdateHardcoreHudButtons();
            ShowStartupBanner(session, hardcore);
        });
        emu.RaAchievementUnlocked += (ach, hardcore) => Dispatcher.UIThread.Post(() => ShowUnlockToast(ach, hardcore));
        emu.RaChallengePrimedChanged += (_, title, isPrimed) => Dispatcher.UIThread.Post(() => UpdateChallengePill(title, isPrimed));
        emu.RaMeasuredProgressUpdated += (_, title, val, target, fmt) => Dispatcher.UIThread.Post(() => ShowMeasuredPill(title, val, target, fmt));
        emu.RaLeaderboardUpdated += (_, title, score, fmt, type) => Dispatcher.UIThread.Post(() => UpdateLeaderboardPill(title, score, fmt, type));
        emu.HotkeyTriggered += action => Dispatcher.UIThread.Post(() => ExecuteHotkeyAction(action));

        KeyDown += OnViewKeyDown;
        KeyUp += OnViewKeyUp;
        LostFocus += (_, _) =>
        {
            _keyboardMask = 0;
            _pointerOverlayMask = 0;
            _hudShakeMask = 0;
            _shakePulseTimer.Stop();
            StormNesUiState.Instance.Emulator.SetRewindHeld(false);
            PushMasks();
        };
    }

    private void OnEmulationStarted(NesRomRecord rom)
    {
        _pauseOverlay.IsVisible = false;
        _keyboardMask = 0;
        _pointerOverlayMask = 0;
        _hudShakeMask = 0;
        _shakePulseTimer.Stop();
        _shakeBtn.IsVisible = rom.Platform == StormPlatform.Fds;
        _trBtn.IsVisible = StormNesUiState.Instance.Settings.ShowTranslateButton;
        _fpsHudOverlay.IsVisible = StormNesUiState.Instance.Settings.ShowFpsOverlay;
        _fsExitBanner.IsVisible = false;
        UpdateFastForwardLabel();
        _raBannerCard.IsVisible = false;
        _raToastCard.IsVisible = false;
        _raChallengePill.IsVisible = false;
        _raMeasuredPill.IsVisible = false;
        _raLeaderboardPill.IsVisible = false;
        UpdateHardcoreHudButtons();
        InvalidateStageVisuals(force: true);
        if (StormNesUiState.Instance.Settings.Show3DBootSplash)
        {
            _bootSplash.PlayForPlatform(rom.Platform, "STORM CORE");
        }
        if (!_uiTimer.IsEnabled) _uiTimer.Start();
        EnsureFrameGenLoop();
        Focus();
    }

    private void OnEmulationStopped()
    {
        StormNesUiState.Instance.Emulator.SetRewindHeld(false);
        _fgLoopActive = false;
        _fgLoopScheduled = false;
        _uiTimer.Stop();
        _shakePulseTimer.Stop();
        _hudShakeMask = 0;
        _fsExitBanner.IsVisible = false;
        _fpsHudOverlay.IsVisible = false;
        _lcdViewport.ResetHistory();
        _raBannerTimer.Stop();
        _raToastTimer.Stop();
        _raMeasuredTimer.Stop();
        _raLeaderboardTimer.Stop();
        _raBannerCard.IsVisible = false;
        _raToastCard.IsVisible = false;
        _raChallengePill.IsVisible = false;
        _raMeasuredPill.IsVisible = false;
        _raLeaderboardPill.IsVisible = false;
        _bootSplash.Dismiss();
        _pauseOverlay.IsVisible = false;
    }

    private void RefreshLocalization()
    {
        ToolTip.SetTip(_skinBtn, NesLoc.T("HudSkinBtn"));
        if (!StormNesUiState.Instance.IsEmulationActive)
        {
            _skinLabel.Text = NesLoc.T("HudSkinBtn");
        }
        else
        {
            var plat = StormNesUiState.Instance.Emulator.ActivePlatform;
            if (plat == StormPlatform.None) plat = StormPlatform.Nes;
            var palette = NesConsoleSkinRenderer.ResolvePalette(plat, StormNesUiState.Instance.Settings);
            _skinLabel.Text = palette.DisplayName == "None" ? NesLoc.T("SkinNoneLabel") : palette.DisplayName;
        }

        _ovLabel.Text = NesLoc.T("HudOverlayBtn");
        ToolTip.SetTip(_ovBtn, _ovLabel.Text);
        _rwLabel.Text = NesLoc.T("HudRewindBtn");
        UpdateFastForwardLabel();
        _fsLabel.Text = NesLoc.T("HudFullscreenBtn");
        ToolTip.SetTip(_fsBtn, _fsLabel.Text);
        _svLabel.Text = NesLoc.T("HudSaveStateBtn");
        ToolTip.SetTip(_svBtn, _svLabel.Text);
        _ldLabel.Text = NesLoc.T("HudLoadStateBtn");
        _ssLabel.Text = NesLoc.T("HudScreenshotBtn");
        ToolTip.SetTip(_ssBtn, _ssLabel.Text);
        _psLabel.Text = NesLoc.T("HudPauseBtn");
        ToolTip.SetTip(_psBtn, _psLabel.Text);
        _exLabel.Text = NesLoc.T("HudExitBtn");
        ToolTip.SetTip(_exBtn, _exLabel.Text);
        _shakeLabel.Text = NesLoc.T("HudFdsFlipBtn");
        ToolTip.SetTip(_shakeBtn, _shakeLabel.Text);
        _fsExitBannerLabel.Text = NesLoc.T("HudExitFullscreenBanner");
        UpdateHardcoreHudButtons();
    }

    private void UpdateFastForwardLabel()
    {
        var emu = StormNesUiState.Instance.Emulator;
        string txt = NesLoc.Format("HudFastForwardFmt", emu.IsFastForward ? emu.FastForwardMultiplier : 1.0f);
        _ffText.Text = txt;
        ToolTip.SetTip(_ffBtn, txt);
        UpdateSpeedHudGlow();
    }

    private void UpdateSpeedHudGlow()
    {
        var emu = StormNesUiState.Instance.Emulator;
        bool ffOn = emu.IsFastForward;
        bool rwOn = emu.IsRewinding;
        var ffAccent = Color.Parse("#F59E0B");
        var rwAccent = Color.Parse("#38BDF8");
        _ffBtn.Background = new SolidColorBrush(Color.FromArgb(ffOn ? (byte)130 : (byte)40, ffAccent.R, ffAccent.G, ffAccent.B));
        _ffBtn.BorderBrush = new SolidColorBrush(Color.FromArgb(ffOn ? (byte)255 : (byte)100, ffAccent.R, ffAccent.G, ffAccent.B));
        _rwBtn.Background = new SolidColorBrush(Color.FromArgb(rwOn ? (byte)130 : (byte)40, rwAccent.R, rwAccent.G, rwAccent.B));
        _rwBtn.BorderBrush = new SolidColorBrush(Color.FromArgb(rwOn ? (byte)255 : (byte)100, rwAccent.R, rwAccent.G, rwAccent.B));
    }

    private void SetFastForwardActiveFromHud(bool enabled)
    {
        var emu = StormNesUiState.Instance.Emulator;
        float mult = emu.GetEffectiveFastForwardMultiplier(StormNesUiState.Instance.Settings);
        emu.SetFastForward(enabled, mult);
        UpdateFastForwardLabel();
        Focus();
    }

    private void SetRewindActiveFromHud(bool enabled)
    {
        var emu = StormNesUiState.Instance.Emulator;
        var settings = StormNesUiState.Instance.Settings;
        if (enabled && (emu.IsHardcoreMode || !StormNesUiState.Instance.RetroAchievements.IsFeatureAllowedInCurrentMode("rewind")))
        {
            StormNesUiState.Instance.NotifyStatus(NesLoc.T("CoreRewindHardcoreBlocked"));
            UpdateSpeedHudGlow();
            return;
        }
        if (enabled && !emu.GetEffectiveRewindEnabled(settings))
        {
            UpdateSpeedHudGlow();
            return;
        }
        emu.RewindSpeedMultiplier = emu.GetEffectiveRewindSpeedMultiplier(settings);
        emu.SetRewindActive(enabled);
        UpdateFastForwardLabel();
        Focus();
    }

    private void OpenFastForwardSpeedMenu(Control anchor)
    {
        var s = StormNesUiState.Instance.Settings;
        (float Mult, string Label)[] opts = [(1.5f, "1.5x"), (2f, "2x"), (3f, "3x"), (4f, "4x"), (6f, "6x"), (8f, "8x")];
        SpeedHotkeyGestureController.ShowSpeedWheelFlyout(
            anchor,
            NesLoc.T("SetFastForwardLabel"),
            opts,
            s.FastForwardMultiplier,
            Color.Parse("#F59E0B"),
            selected =>
            {
                s.FastForwardMultiplier = selected;
                StormNesUiState.Instance.SaveSettings();
                var emu = StormNesUiState.Instance.Emulator;
                if (emu.IsFastForward) emu.SetFastForward(true, selected);
                UpdateFastForwardLabel();
            });
    }

    private void OpenRewindSpeedMenu(Control anchor)
    {
        var s = StormNesUiState.Instance.Settings;
        (float Mult, string Label)[] opts = [(0.5f, "0.5x"), (1f, "1x"), (1.5f, "1.5x"), (2f, "2x"), (3f, "3x"), (4f, "4x")];
        SpeedHotkeyGestureController.ShowSpeedWheelFlyout(
            anchor,
            NesLoc.T("SetRewindSpeedLabel"),
            opts,
            s.RewindSpeedMultiplier,
            Color.Parse("#38BDF8"),
            selected =>
            {
                s.RewindSpeedMultiplier = selected;
                StormNesUiState.Instance.SaveSettings();
                StormNesUiState.Instance.Emulator.RewindSpeedMultiplier = selected;
                UpdateSpeedHudGlow();
            });
    }

    private void UpdateHardcoreHudButtons()
    {
        bool hc = StormNesUiState.Instance.Emulator.IsHardcoreMode;
        _rwBtn.IsEnabled = !hc;
        _rwBtn.Opacity = hc ? 0.42 : 1.0;
        ToolTip.SetTip(_rwBtn, hc ? NesLoc.T("CoreRewindHardcoreBlocked") : NesLoc.T("HudRewindBtn"));

        _ldBtn.IsEnabled = !hc;
        _ldBtn.Opacity = hc ? 0.42 : 1.0;
        ToolTip.SetTip(_ldBtn, hc ? NesLoc.T("CoreLoadHardcoreBlocked") : NesLoc.T("HudLoadStateBtn"));
    }

    private void ShowStartupBanner(RaGameSessionInfo session, bool hardcore)
    {
        Color accent = hardcore ? Color.Parse("#FACC15") : Color.Parse("#38BDF8");
        _raBannerCard.BorderBrush = new SolidColorBrush(accent);
        _raBannerTitle.Foreground = new SolidColorBrush(accent);
        _raBannerTitle.Text = hardcore ? NesLoc.T("RaBannerHardcore") : NesLoc.T("RaBannerCasual");
        _raBannerSub.Text = $"{session.GameTitle}  |  {session.UnlockedCount} / {session.TotalCount}";
        _raBannerCard.IsVisible = true;
        _raBannerTimer.Stop();
        _raBannerTimer.Start();
    }

    private void ShowUnlockToast(RaAchievementInfo ach, bool hardcore)
    {
        if (!StormNesUiState.Instance.Settings.RetroAchievementsNotifications) return;
        Color accent = hardcore ? Color.Parse("#FACC15") : Color.Parse("#38BDF8");
        _raToastCard.BorderBrush = new SolidColorBrush(accent);
        _raToastBadge.Foreground = new SolidColorBrush(accent);
        string modeTag = hardcore ? NesLoc.T("RaBadgeHardcore") : NesLoc.T("RaBadgeCasual");
        _raToastBadge.Text = NesLoc.Format("RaTrophyUnlockedFmt", modeTag, ach.Points);
        _raToastTitle.Text = ach.Title;
        _raToastDesc.Text = ach.Description;
        _raToastCard.IsVisible = true;
        _raToastTimer.Stop();
        _raToastTimer.Start();
        AuroraTactileFeedbackService.Instance.PlayAchievementChime();
    }

    private void UpdateChallengePill(string title, bool isPrimed)
    {
        if (!StormNesUiState.Instance.Settings.RetroAchievementsChallengeIndicators)
        {
            _raChallengePill.IsVisible = false;
            return;
        }
        var primed = StormNesUiState.Instance.Emulator.GetPrimedAchievementsSnapshot();
        if (primed.Count == 0 && !isPrimed)
        {
            _raChallengePill.IsVisible = false;
            return;
        }
        _raChallengeText.Text = primed.Count > 1
            ? NesLoc.Format("RaChallengeManyFmt", primed.Count, title)
            : NesLoc.Format("RaChallengeSingleFmt", title);
        _raChallengePill.IsVisible = true;
    }

    private void ShowMeasuredPill(string title, int val, int target, string fmt)
    {
        if (!StormNesUiState.Instance.Settings.RetroAchievementsProgressIndicators) return;
        string progress = !string.IsNullOrWhiteSpace(fmt) ? fmt : $"{val}/{target}";
        _raMeasuredText.Text = $"{title}: {progress}";
        _raMeasuredPill.IsVisible = true;
        _raMeasuredTimer.Stop();
        _raMeasuredTimer.Start();
    }

    private void UpdateLeaderboardPill(string title, int score, string fmt, StormRaEventType type)
    {
        if (!StormNesUiState.Instance.Settings.RetroAchievementsShowLeaderboardPopups) return;
        string valText = !string.IsNullOrWhiteSpace(fmt) ? fmt : score.ToString();
        _raLeaderboardText.Text = type switch
        {
            StormRaEventType.LboardStarted => NesLoc.Format("RaLbBannerFmt", title),
            StormRaEventType.LboardUpdated => $"{title}: {valText}",
            StormRaEventType.LboardTriggered => NesLoc.Format("RaLbSubmittedFmt", title, valText),
            StormRaEventType.LboardCanceled => NesLoc.Format("RaLbCanceledFmt", title),
            _ => $"{title}: {valText}",
        };
        _raLeaderboardPill.IsVisible = true;
        _raLeaderboardTimer.Stop();
        if (type is StormRaEventType.LboardTriggered or StormRaEventType.LboardCanceled)
        {
            _raLeaderboardTimer.Start();
        }
    }

    private void OnUiTick(object? sender, EventArgs e)
    {
        if (!StormNesUiState.Instance.IsEmulationActive || StormNesUiState.Instance.IsPaused) return;

        var emu = StormNesUiState.Instance.Emulator;
        emu.PollRaEvents();
        UpdateSpeedHudGlow();

        if (ShouldRunFgLoop())
        {
            EnsureFrameGenLoop();
        }
        else
        {
            _fgLoopActive = false;
        }

        if (!_fgLoopActive && !_fgLoopScheduled)
        {
            PushFrameToViewport();
        }

        uint gpMask = emu.Gamepad.PollButtonMask(out _, out _);
        uint visualMask = _keyboardMask | _pointerOverlayMask | _hudShakeMask | gpMask;
        if (visualMask != _lastOverlayMask)
        {
            _lastOverlayMask = visualMask;
            RefreshOverlayBitmapOnly(visualMask);
        }

        var metrics = StormNesUiState.Instance.LastMetrics;
        if (metrics.Width > 0)
        {
            string rumbleTxt = metrics.RumbleIntensity > 0.05f ? NesLoc.T("HudRumbleSuffix") : string.Empty;
            string fgTxt = StormNesUiState.Instance.Settings.FrameGeneration ? " | FG 120" : string.Empty;
            string fdsTxt = string.Empty;
            if (emu.ActivePlatform == StormPlatform.Fds &&
                emu.TryGetFdsStatus(out int fdsDisk, out int fdsSide, out int fdsTotal, out int fdsInserted) &&
                fdsTotal > 0)
            {
                char sideCh = fdsSide == 0 ? 'A' : 'B';
                string ejectTxt = fdsInserted == 0 ? " (Ejected)" : string.Empty;
                fdsTxt = $" | FDS {fdsDisk + 1}/{fdsTotal}{sideCh}{ejectTxt}";
            }
            _statsText.Text = $"{metrics.MeasuredFps:0.0} FPS{fgTxt} | {metrics.ActiveCore} ({metrics.Width}x{metrics.Height}){fdsTxt}{rumbleTxt}";
            if (_fpsHudOverlay.IsVisible)
            {
                _fpsHudText.Text = $"{metrics.MeasuredFps:0.0} FPS{fgTxt}  |  {metrics.FrameTimeMs:0.0} ms  |  {metrics.ActiveCore}";
            }
        }
    }

    private static bool ShouldRunFgLoop()
    {
        var st = StormNesUiState.Instance;
        return st.Settings.FrameGeneration &&
               st.IsEmulationActive &&
               !st.IsPaused &&
               st.Emulator.IsRunning &&
               !st.Emulator.IsPaused;
    }

    private void EnsureFrameGenLoop()
    {
        if (!ShouldRunFgLoop())
        {
            _fgLoopActive = false;
            return;
        }

        if (_fgLoopScheduled) return;
        if (TopLevel.GetTopLevel(this) == null) return;

        _fgLoopActive = true;
        ScheduleNextFgFrame();
    }

    private void ScheduleNextFgFrame()
    {
        if (_fgLoopScheduled) return;
        if (!ShouldRunFgLoop())
        {
            _fgLoopActive = false;
            return;
        }

        var top = TopLevel.GetTopLevel(this);
        if (top == null)
        {
            _fgLoopActive = false;
            return;
        }

        _fgLoopScheduled = true;
        top.RequestAnimationFrame(_ =>
        {
            _fgLoopScheduled = false;
            if (!ShouldRunFgLoop())
            {
                _fgLoopActive = false;
                return;
            }

            _fgLoopActive = true;
            PushFrameToViewport();
            ScheduleNextFgFrame();
        });
    }

    private void PushFrameToViewport()
    {
        var emu = StormNesUiState.Instance.Emulator;
        var settings = StormNesUiState.Instance.Settings;
        var effectiveFilter = emu.GetEffectiveVideoFilter(settings);

        var plat = emu.ActivePlatform == StormPlatform.None ? StormPlatform.Nes : emu.ActivePlatform;
        var activeProf = settings.GetOverlayProfileForPlatform(plat);
        _lcdViewport.UpdateFromSession(
            emu,
            effectiveFilter,
            settings.FsrSharpness,
            settings.FsrQualityMode,
            settings.FrameGeneration,
            settings.Depth3dMode,
            settings.Depth3dStrength,
            activeProf.RetroArchShaderPath);

        if (_lcdViewport.SourceWidth > 0 && _lcdViewport.SourceHeight > 0 &&
            (_lcdW != _lcdViewport.SourceWidth || _lcdH != _lcdViewport.SourceHeight))
        {
            _lcdW = _lcdViewport.SourceWidth;
            _lcdH = _lcdViewport.SourceHeight;
            InvalidateStageVisuals(force: true);
        }
    }

    protected override void OnDetachedFromVisualTree(VisualTreeAttachmentEventArgs e)
    {
        _fgLoopActive = false;
        _fgLoopScheduled = false;
        base.OnDetachedFromVisualTree(e);
    }

    private void InvalidateStageVisuals(bool force)
    {
        int w = (int)Math.Round(_stageHost.Bounds.Width);
        int h = (int)Math.Round(_stageHost.Bounds.Height);
        if (w < 64 || h < 64) return;

        var settings = StormNesUiState.Instance.Settings;
        var plat = StormNesUiState.Instance.Emulator.ActivePlatform;
        if (plat == StormPlatform.None) plat = StormPlatform.Nes;
        _shakeBtn.IsVisible = plat == StormPlatform.Fds;

        int natW = _lcdW > 0 ? _lcdW : 256;
        int natH = _lcdH > 0 ? _lcdH : 240;

        var palette = NesConsoleSkinRenderer.ResolvePalette(plat, settings);
        _skinLabel.Text = palette.DisplayName == "None" ? NesLoc.T("SkinNoneLabel") : palette.DisplayName;

        var scaleModeOverride = StormNesUiState.Instance.Emulator.GetEffectiveScaleMode(settings);
        var vp = NesConsoleSkinRenderer.ComputeScreenViewport(w, h, natW, natH, plat, settings, scaleModeOverride);
        _lastViewportRect = vp;
        var activeProf = settings.GetOverlayProfileForPlatform(plat);
        int rot = activeProf.ScreenRect?.RotationDeg ?? 0;
        bool rotSwap = rot == 90 || rot == 270;
        double imgW = rotSwap ? vp.Height : vp.Width;
        double imgH = rotSwap ? vp.Width : vp.Height;
        double imgX = vp.X + (vp.Width - imgW) * 0.5;
        double imgY = vp.Y + (vp.Height - imgH) * 0.5;

        _lcdViewport.Width = imgW;
        _lcdViewport.Height = imgH;
        _lcdViewport.Margin = new Thickness(imgX, imgY, 0, 0);
        _lcdViewport.RenderTransformOrigin = new RelativePoint(0.5, 0.5, RelativeUnit.Relative);
        _lcdViewport.RenderTransform = rot != 0 ? new RotateTransform(rot) : null;
        _lcdViewport.InvalidateVisual();

        var prof = settings.GetOverlayProfileForPlatform(plat);
        bool hideSkin = NesConsoleSkinRenderer.ShouldHideSkinForScreen(plat, settings);
        bool showBezel = hideSkin &&
                         prof.BezelTheme != SystemBezelTheme.None &&
                         (prof.ScreenRect?.ScreenPreset ?? 0) != 2 &&
                         !(StormNesUiState.Instance.IsFullscreen && (prof.ScreenRect?.HideSkinInFullscreen ?? true));

        _chassisImage.IsVisible = !hideSkin || showBezel;
        string skinKey = $"{w}x{h}|{plat}|{settings.ConsoleSkinEnabled}|{palette.DisplayName}|{settings.SkinNightDimming}|{hideSkin}|{showBezel}|{prof.BezelTheme}|{prof.CustomBezelPath}|{prof.BezelDimmingPercent}|{vp.X},{vp.Y},{vp.Width},{vp.Height}";
        if ((!hideSkin || showBezel) && (force || skinKey != _lastSkinKey || _lastSkinPlatform != plat))
        {
            _lastSkinKey = skinKey;
            _lastSkinPlatform = plat;
            _chassisImage.Source = !hideSkin
                ? NesConsoleSkinRenderer.RenderChassisBitmap(w, h, vp, plat, palette, settings.SkinNightDimming)
                : NesBezelRenderer.RenderBezelBitmap(w, h, vp, plat, prof);
        }

        string ovKey = $"{w}x{h}|{plat}|{prof.OverlayLayout}|{prof.ButtonStyle}|{prof.Opacity:0.00}|{prof.Scale:0.00}|{prof.ShowControlsDeck}|{prof.ShowPlatformActions}|{prof.ShowTurboButtons}|{prof.SeparateABButtons}|{prof.AbSpacingPercent}|{prof.BezelTheme}|{vp.X},{vp.Y}";
        if (force || ovKey != _lastOverlayKey)
        {
            _lastOverlayKey = ovKey;
            _hitboxes = NesOverlayRenderer.ComputeHitboxes(w, h, prof, plat);
            RefreshOverlayBitmapOnly(_lastOverlayMask == uint.MaxValue ? 0 : _lastOverlayMask);
        }
    }

    private void RefreshOverlayBitmapOnly(uint pressedMask)
    {
        int w = (int)Math.Round(_stageHost.Bounds.Width);
        int h = (int)Math.Round(_stageHost.Bounds.Height);
        if (w < 64 || h < 64) return;

        var settings = StormNesUiState.Instance.Settings;
        var plat = StormNesUiState.Instance.Emulator.ActivePlatform;
        if (plat == StormPlatform.None) plat = StormPlatform.Nes;
        var prof = settings.GetOverlayProfileForPlatform(plat);
        var vp = _lastViewportRect.Width > 0
            ? _lastViewportRect
            : new Rect(_lcdViewport.Margin.Left, _lcdViewport.Margin.Top, _lcdViewport.Width, _lcdViewport.Height);
        _overlayImage.Source = NesOverlayRenderer.RenderOverlayBitmap(w, h, vp, plat, prof, pressedMask, _pointerOverlayTurboMask, hideControlsDeck: !settings.ShowTouchControls);
    }

    private void OnOverlayPointerPressed(object? sender, PointerPressedEventArgs e)
    {
        Focus();
        _isPointerDownOnOverlay = true;
        e.Pointer.Capture(_overlayImage);
        Point pos = e.GetPosition(_overlayImage);
        UpdatePointerHit(pos);
        UpdateZapperPointer(pos, pressed: true);
    }

    private void OnOverlayPointerMoved(object? sender, PointerEventArgs e)
    {
        if (_isPointerDownOnOverlay)
        {
            Point pos = e.GetPosition(_overlayImage);
            UpdatePointerHit(pos);
            UpdateZapperPointer(pos, pressed: true);
        }
    }

    private void OnOverlayPointerReleased(object? sender, PointerReleasedEventArgs e)
    {
        if (e.Pointer.Captured == _overlayImage)
        {
            e.Pointer.Capture(null);
        }
        UpdateZapperPointer(e.GetPosition(_overlayImage), pressed: false);
        ReleaseOverlayButtons();
    }

    private void UpdateZapperPointer(Point p, bool pressed)
    {
        var emu = StormNesUiState.Instance.Emulator;
        var st = StormNesUiState.Instance.Settings;
        bool zapperActive = st.ZapperMode == 1 || (st.ZapperMode == 0 && emu.ActiveHardwareFlags.HasFlag(StormHwFlags.Zapper));
        if (!zapperActive || _hitboxes.Any(hb => hb.Bounds.Contains(p)))
        {
            return;
        }
        var vp = _lastViewportRect;
        if (vp.Width <= 1 || vp.Height <= 1) return;
        bool inside = vp.Contains(p);
        float nx = (float)Math.Clamp((p.X - vp.X) / vp.Width, 0.0, 1.0);
        float ny = (float)Math.Clamp((p.Y - vp.Y) / vp.Height, 0.0, 1.0);
        emu.SetZapper(nx, ny, pressed, !inside);
    }

    private void ReleaseOverlayButtons()
    {
        _isPointerDownOnOverlay = false;
        _pointerOverlayMask = 0;
        _pointerOverlayTurboMask = 0;
        PushMasks();
        RefreshOverlayBitmapOnly(_lastOverlayMask == uint.MaxValue ? 0 : _lastOverlayMask);
    }

    private void UpdatePointerHit(Point p)
    {
        uint mask = 0;
        uint turboMask = 0;
        foreach (var hb in _hitboxes)
        {
            if (hb.Bounds.Contains(p))
            {
                if (hb.IsTurbo) turboMask |= (uint)hb.Key;
                else mask |= (uint)hb.Key;
            }
        }
        if (mask != _pointerOverlayMask || turboMask != _pointerOverlayTurboMask)
        {
            _pointerOverlayMask = mask;
            _pointerOverlayTurboMask = turboMask;
            PushMasks();
            RefreshOverlayBitmapOnly(_lastOverlayMask == uint.MaxValue ? 0 : _lastOverlayMask);
        }
    }

    private void OnStagePointerMoved(object? sender, PointerEventArgs e)
    {
        if (!StormNesUiState.Instance.IsFullscreen)
        {
            if (_fsExitBanner.IsVisible) _fsExitBanner.IsVisible = false;
            return;
        }

        Point pos = e.GetPosition(_stageHost);
        if (pos.Y <= 54)
        {
            if (!_fsExitBanner.IsVisible) _fsExitBanner.IsVisible = true;
        }
        else if (pos.Y > 74 && _fsExitBanner.IsVisible)
        {
            _fsExitBanner.IsVisible = false;
        }
    }

    private void PushMasks()
    {
        var emu = StormNesUiState.Instance.Emulator;
        emu.SetKeyboardMask(_keyboardMask);
        emu.SetOverlayMask(_pointerOverlayMask | _hudShakeMask);
        emu.SetKeyboardTurboMask(_keyboardTurboMask);
        emu.SetOverlayTurboMask(_pointerOverlayTurboMask);
    }

    private void TriggerFdsFlipSide()
    {
        var emu = StormNesUiState.Instance.Emulator;
        emu.FdsFlipSide();
        string msg = NesLoc.T("HudFdsFlipDone");
        if (emu.TryGetFdsStatus(out int fdsDisk, out int fdsSide, out int fdsTotal, out _) && fdsTotal > 0)
        {
            char sideCh = fdsSide == 0 ? 'A' : 'B';
            msg = $"{msg} (Disk {fdsDisk + 1}/{fdsTotal} Side {sideCh})";
        }
        StormNesUiState.Instance.NotifyStatus(msg);
        Focus();
    }

    private void OnViewKeyDown(object? sender, KeyEventArgs e)
    {
        if (e.Source is TextBox || TopLevel.GetTopLevel(this)?.FocusManager?.GetFocusedElement() is TextBox)
        {
            return;
        }

        var settings = StormNesUiState.Instance.Settings;
        if (e.Key == Key.Escape || MatchesBindingOrDefault(e.Key, settings.KeyBindings, "Pause", Key.P))
        {
            TogglePauseMenu();
            e.Handled = true;
            return;
        }
        if (_pauseOverlay.IsVisible)
        {
            return;
        }

        if (MatchesBindingOrDefault(e.Key, settings.KeyBindings, "ShowFps", Key.F3))
        {
            settings.ShowFpsOverlay = !settings.ShowFpsOverlay;
            _fpsHudOverlay.IsVisible = settings.ShowFpsOverlay;
            StormNesUiState.Instance.SaveSettings();
            StormNesUiState.Instance.NotifyStatus(NesLoc.T(settings.ShowFpsOverlay ? "HudFpsOverlayOn" : "HudFpsOverlayOff"));
            e.Handled = true;
            return;
        }
        if (MatchesBindingOrDefault(e.Key, settings.KeyBindings, "QuickSave", Key.F5))
        {
            PerformQuickSave(_activeSlot);
            e.Handled = true;
            return;
        }
        if (MatchesBindingOrDefault(e.Key, settings.KeyBindings, "SlotPrev", Key.F6))
        {
            _activeSlot = (_activeSlot + NesEmulatorSession.SavestateSlotCount - 1) % NesEmulatorSession.SavestateSlotCount;
            StormNesUiState.Instance.NotifyStatus(NesLoc.Format("HudSlotSelectedFmt", _activeSlot + 1));
            e.Handled = true;
            return;
        }
        if (MatchesBindingOrDefault(e.Key, settings.KeyBindings, "SlotNext", Key.F7))
        {
            _activeSlot = (_activeSlot + 1) % NesEmulatorSession.SavestateSlotCount;
            StormNesUiState.Instance.NotifyStatus(NesLoc.Format("HudSlotSelectedFmt", _activeSlot + 1));
            e.Handled = true;
            return;
        }
        if (MatchesBindingOrDefault(e.Key, settings.KeyBindings, "QuickLoad", Key.F8))
        {
            PerformQuickLoad(_activeSlot);
            e.Handled = true;
            return;
        }
        if (MatchesBindingOrDefault(e.Key, settings.KeyBindings, "Reset", Key.F9))
        {
            StormNesUiState.Instance.Emulator.Reset();
            e.Handled = true;
            return;
        }
        if (MatchesBindingOrDefault(e.Key, settings.KeyBindings, "Screenshot", Key.F12))
        {
            TakeScreenshot();
            e.Handled = true;
            return;
        }
        if (MatchesBindingOrDefault(e.Key, settings.KeyBindings, "Mute", Key.M))
        {
            settings.AudioMuted = !settings.AudioMuted;
            StormNesUiState.Instance.SaveSettings();
            StormNesUiState.Instance.NotifyStatus(NesLoc.T(settings.AudioMuted ? "HudAudioMuted" : "HudAudioUnmuted"));
            e.Handled = true;
            return;
        }
        if (MatchesBinding(e.Key, settings.KeyBindings, "VolumeUp") ||
            ((e.KeyModifiers & KeyModifiers.Control) == 0 && e.Key is Key.VolumeUp or Key.OemPlus or Key.Add))
        {
            settings.MasterVolume = Math.Clamp((float)Math.Round(settings.MasterVolume + 0.1f, 2), 0.0f, 2.0f);
            settings.AudioMuted = false;
            StormNesUiState.Instance.SaveSettings();
            StormNesUiState.Instance.NotifyStatus(NesLoc.Format("HudVolumeFmt", (int)Math.Round(settings.MasterVolume * 100)));
            e.Handled = true;
            return;
        }
        if (MatchesBinding(e.Key, settings.KeyBindings, "VolumeDown") ||
            ((e.KeyModifiers & KeyModifiers.Control) == 0 && e.Key is Key.VolumeDown or Key.OemMinus or Key.Subtract))
        {
            settings.MasterVolume = Math.Clamp((float)Math.Round(settings.MasterVolume - 0.1f, 2), 0.0f, 2.0f);
            StormNesUiState.Instance.SaveSettings();
            StormNesUiState.Instance.NotifyStatus(NesLoc.Format("HudVolumeFmt", (int)Math.Round(settings.MasterVolume * 100)));
            e.Handled = true;
            return;
        }

        if (MatchesBinding(e.Key, settings.KeyBindings, "OpenMenu"))
        {
            TogglePauseMenu();
            e.Handled = true;
            return;
        }
        if (MatchesBinding(e.Key, settings.KeyBindings, "ToggleTouchControls"))
        {
            settings.ShowTouchControls = !settings.ShowTouchControls;
            RefreshOverlayBitmapOnly(0);
            e.Handled = true;
            return;
        }
        if (MatchesBinding(e.Key, settings.KeyBindings, "LockScreenView"))
        {
            settings.ScreenViewLocked = !settings.ScreenViewLocked;
            e.Handled = true;
            return;
        }
        if (MatchesBinding(e.Key, settings.KeyBindings, "HoldFastForward"))
        {
            var emu = StormNesUiState.Instance.Emulator;
            if (!emu.IsFastForward) { emu.SetFastForward(true, emu.GetEffectiveFastForwardMultiplier(settings)); UpdateFastForwardLabel(); }
            e.Handled = true;
            return;
        }
        if (MatchesBinding(e.Key, settings.KeyBindings, "FastForward"))
        {
            var emu = StormNesUiState.Instance.Emulator;
            if (string.Equals(settings.FastForwardMode, "hold", StringComparison.OrdinalIgnoreCase))
            {
                if (!emu.IsFastForward) { emu.SetFastForward(true, emu.GetEffectiveFastForwardMultiplier(settings)); UpdateFastForwardLabel(); }
            }
            else
            {
                ToggleFastForward();
            }
            e.Handled = true;
            return;
        }
        if (MatchesBinding(e.Key, settings.KeyBindings, "Rewind"))
        {
            var emu = StormNesUiState.Instance.Emulator;
            if (emu.IsHardcoreMode || !StormNesUiState.Instance.RetroAchievements.IsFeatureAllowedInCurrentMode("rewind"))
            {
                StormNesUiState.Instance.NotifyStatus(NesLoc.T("CoreRewindHardcoreBlocked"));
            }
            else if (emu.GetEffectiveRewindEnabled(settings))
            {
                emu.RewindSpeedMultiplier = emu.GetEffectiveRewindSpeedMultiplier(settings);
                emu.SetRewindHeld(true);
            }
            e.Handled = true;
            return;
        }

        uint bit = MapKeyToMask(e.Key, settings.KeyBindings);
        uint turboBit = MapKeyToTurboMask(e.Key, settings.KeyBindings);
        if (bit != 0 || turboBit != 0)
        {
            _keyboardMask |= bit;
            _keyboardTurboMask |= turboBit;
            PushMasks();
            e.Handled = true;
        }
    }

    private void OnViewKeyUp(object? sender, KeyEventArgs e)
    {
        if (_pauseOverlay.IsVisible || e.Source is TextBox || TopLevel.GetTopLevel(this)?.FocusManager?.GetFocusedElement() is TextBox)
        {
            return;
        }
        var settings = StormNesUiState.Instance.Settings;
        if (MatchesBinding(e.Key, settings.KeyBindings, "HoldFastForward"))
        {
            StormNesUiState.Instance.Emulator.SetFastForward(false, 1.0f);
            UpdateFastForwardLabel();
            e.Handled = true;
            return;
        }
        if (MatchesBinding(e.Key, settings.KeyBindings, "FastForward") &&
            string.Equals(settings.FastForwardMode, "hold", StringComparison.OrdinalIgnoreCase))
        {
            StormNesUiState.Instance.Emulator.SetFastForward(false, 1.0f);
            UpdateFastForwardLabel();
            e.Handled = true;
            return;
        }
        if (MatchesBinding(e.Key, settings.KeyBindings, "Rewind"))
        {
            StormNesUiState.Instance.Emulator.SetRewindHeld(false);
            e.Handled = true;
            return;
        }

        uint bit = MapKeyToMask(e.Key, settings.KeyBindings);
        uint turboBit = MapKeyToTurboMask(e.Key, settings.KeyBindings);
        if (bit != 0 || turboBit != 0)
        {
            _keyboardMask &= ~bit;
            _keyboardTurboMask &= ~turboBit;
            PushMasks();
            e.Handled = true;
        }
    }

    private static uint MapKeyToTurboMask(Key key, Dictionary<string, string> map)
    {
        if (MatchesBinding(key, map, "TurboA")) return (uint)StormKeyMask.A;
        if (MatchesBinding(key, map, "TurboB")) return (uint)StormKeyMask.B;
        return 0;
    }

    private static bool MatchesBinding(Key key, Dictionary<string, string> map, string action)
    {
        return map.TryGetValue(action, out string? name) &&
               Enum.TryParse<Key>(name, true, out var parsed) &&
               parsed == key;
    }

    private static bool MatchesBindingOrDefault(Key key, Dictionary<string, string> map, string action, Key fallback)
    {
        if (map.TryGetValue(action, out string? name) && Enum.TryParse<Key>(name, true, out var parsed))
        {
            return parsed == key;
        }
        return key == fallback;
    }

    private static uint MapKeyToMask(Key key, Dictionary<string, string> map)
    {
        if (MatchesBinding(key, map, "Up")) return (uint)StormKeyMask.Up;
        if (MatchesBinding(key, map, "Down")) return (uint)StormKeyMask.Down;
        if (MatchesBinding(key, map, "Left")) return (uint)StormKeyMask.Left;
        if (MatchesBinding(key, map, "Right")) return (uint)StormKeyMask.Right;
        if (MatchesBinding(key, map, "A")) return (uint)StormKeyMask.A;
        if (MatchesBinding(key, map, "B")) return (uint)StormKeyMask.B;
        if (MatchesBinding(key, map, "Start")) return (uint)StormKeyMask.Start;
        if (MatchesBinding(key, map, "Select")) return (uint)StormKeyMask.Select;
        if (MatchesBinding(key, map, "DiskFlip")) return (uint)StormKeyMask.DiskFlip;
        if (MatchesBinding(key, map, "DiskEject")) return (uint)StormKeyMask.DiskEject;
        if (MatchesBinding(key, map, "Mic")) return (uint)StormKeyMask.Mic;
        if (MatchesBinding(key, map, "Coin")) return (uint)StormKeyMask.Coin;
        if (MatchesBinding(key, map, "Power")) return (uint)StormKeyMask.Power;
        return 0;
    }

    private void CyclePlatformSkin()
    {
        var s = StormNesUiState.Instance.Settings;
        var plat = StormNesUiState.Instance.Emulator.ActivePlatform;
        if (!s.ConsoleSkinEnabled)
        {
            s.ConsoleSkinEnabled = true;
            if (plat == StormPlatform.Famicom && s.FamicomConsoleSkin == FamicomConsoleSkin.None) s.FamicomConsoleSkin = FamicomConsoleSkin.Hvc001;
            else if (plat == StormPlatform.Fds && s.FdsConsoleSkin == FdsConsoleSkin.None) s.FdsConsoleSkin = FdsConsoleSkin.RedTwin;
            else if (plat == StormPlatform.Dendy && s.DendyConsoleSkin == DendyConsoleSkin.None) s.DendyConsoleSkin = DendyConsoleSkin.Classic;
            else if (plat == StormPlatform.VsSystem && s.VsSystemConsoleSkin == VsSystemConsoleSkin.None) s.VsSystemConsoleSkin = VsSystemConsoleSkin.RedTent;
            else if (plat == StormPlatform.PlayChoice10 && s.PlayChoice10ConsoleSkin == PlayChoice10ConsoleSkin.None) s.PlayChoice10ConsoleSkin = PlayChoice10ConsoleSkin.ArcadeCab;
            else if (plat == StormPlatform.Nesmaker && s.NesmakerConsoleSkin == NesmakerConsoleSkin.None) s.NesmakerConsoleSkin = NesmakerConsoleSkin.DevKit;
            else if (s.NesConsoleSkin == NesConsoleSkin.None) s.NesConsoleSkin = NesConsoleSkin.FrontLoader;
            StormNesUiState.Instance.NotifySkinOrOverlayChanged();
            Focus();
            return;
        }

        bool turnedOff = false;
        switch (plat)
        {
            case StormPlatform.Famicom:
                s.FamicomConsoleSkin = (FamicomConsoleSkin)(((int)s.FamicomConsoleSkin + 1) % Enum.GetValues<FamicomConsoleSkin>().Length);
                turnedOff = s.FamicomConsoleSkin == FamicomConsoleSkin.None;
                break;
            case StormPlatform.Fds:
                s.FdsConsoleSkin = (FdsConsoleSkin)(((int)s.FdsConsoleSkin + 1) % Enum.GetValues<FdsConsoleSkin>().Length);
                turnedOff = s.FdsConsoleSkin == FdsConsoleSkin.None;
                break;
            case StormPlatform.Dendy:
                s.DendyConsoleSkin = (DendyConsoleSkin)(((int)s.DendyConsoleSkin + 1) % Enum.GetValues<DendyConsoleSkin>().Length);
                turnedOff = s.DendyConsoleSkin == DendyConsoleSkin.None;
                break;
            case StormPlatform.VsSystem:
                s.VsSystemConsoleSkin = (VsSystemConsoleSkin)(((int)s.VsSystemConsoleSkin + 1) % Enum.GetValues<VsSystemConsoleSkin>().Length);
                turnedOff = s.VsSystemConsoleSkin == VsSystemConsoleSkin.None;
                break;
            case StormPlatform.PlayChoice10:
                s.PlayChoice10ConsoleSkin = (PlayChoice10ConsoleSkin)(((int)s.PlayChoice10ConsoleSkin + 1) % Enum.GetValues<PlayChoice10ConsoleSkin>().Length);
                turnedOff = s.PlayChoice10ConsoleSkin == PlayChoice10ConsoleSkin.None;
                break;
            case StormPlatform.Nesmaker:
                s.NesmakerConsoleSkin = (NesmakerConsoleSkin)(((int)s.NesmakerConsoleSkin + 1) % Enum.GetValues<NesmakerConsoleSkin>().Length);
                turnedOff = s.NesmakerConsoleSkin == NesmakerConsoleSkin.None;
                break;
            default:
                s.NesConsoleSkin = (NesConsoleSkin)(((int)s.NesConsoleSkin + 1) % Enum.GetValues<NesConsoleSkin>().Length);
                turnedOff = s.NesConsoleSkin == NesConsoleSkin.None;
                break;
        }
        if (turnedOff) s.ConsoleSkinEnabled = false;
        StormNesUiState.Instance.NotifySkinOrOverlayChanged();
        Focus();
    }

    private void ToggleControlsDeck()
    {
        var plat = StormNesUiState.Instance.Emulator.ActivePlatform;
        if (plat == StormPlatform.None) plat = StormPlatform.Nes;
        var prof = StormNesUiState.Instance.Settings.GetOverlayProfileForPlatform(plat);
        prof.ShowControlsDeck = !prof.ShowControlsDeck;
        StormNesUiState.Instance.NotifySkinOrOverlayChanged();
        Focus();
    }

    private void ToggleFastForward()
    {
        var emu = StormNesUiState.Instance.Emulator;
        bool next = !emu.IsFastForward;
        float mult = emu.GetEffectiveFastForwardMultiplier(StormNesUiState.Instance.Settings);
        emu.SetFastForward(next, mult);
        UpdateFastForwardLabel();
        Focus();
    }

    private void TogglePauseMenu() => SetPauseOverlay(!_pauseOverlay.IsVisible);

    private void SetPauseOverlay(bool open)
    {
        _pauseOverlay.IsVisible = open;
        if (open)
        {
            _keyboardMask = 0;
            _pointerOverlayMask = 0;
            StormNesUiState.Instance.Emulator.SetRewindHeld(false);
            PushMasks();
        }
        StormNesUiState.Instance.SetPaused(open);
        if (open)
        {
            _fgLoopActive = false;
            _pauseOverlay.RefreshOnOpen();
        }
        else
        {
            EnsureFrameGenLoop();
            Focus();
        }
    }

    private void PerformQuickSave(int slot)
    {
        _activeSlot = slot;
        var emu = StormNesUiState.Instance.Emulator;
        if (emu.SaveState(slot))
        {
            byte[] snap = [];
            emu.CopyCurrentFrameBgra(ref snap, out int w, out int h);
            if (snap.Length > 0)
            {
                string thumbPath = StormNesPaths.GetSaveStateThumbnailPath(emu.ActiveRomKey, slot);
                BitmapHelper.SaveBgraPng(snap, w, h, thumbPath);
            }
            AuroraTactileFeedbackService.Instance.PlayAchievementChime();
        }
    }

    private void PerformQuickLoad(int slot)
    {
        if (StormNesUiState.Instance.Emulator.IsHardcoreMode ||
            !StormNesUiState.Instance.RetroAchievements.IsFeatureAllowedInCurrentMode("loadstate"))
        {
            StormNesUiState.Instance.NotifyStatus(NesLoc.T("CoreLoadHardcoreBlocked"));
            return;
        }
        _activeSlot = slot;
        if (StormNesUiState.Instance.Emulator.LoadState(slot))
        {
            PushFrameToViewport();
            if (_pauseOverlay.IsVisible)
            {
                SetPauseOverlay(false);
            }
            AuroraTactileFeedbackService.Instance.PlayClick();
        }
    }

    private void ExecuteHotkeyAction(string action)
    {
        if (string.Equals(action, "OpenMenu", StringComparison.OrdinalIgnoreCase))
        {
            TogglePauseMenu();
            return;
        }
        if (_pauseOverlay.IsVisible) return;

        var settings = StormNesUiState.Instance.Settings;
        var emu = StormNesUiState.Instance.Emulator;
        switch (action)
        {
            case "FastForward":
                ToggleFastForward();
                break;
            case "QuickSave":
                PerformQuickSave(_activeSlot);
                break;
            case "QuickLoad":
                PerformQuickLoad(_activeSlot);
                break;
            case "SlotPrev":
                _activeSlot = (_activeSlot + NesEmulatorSession.SavestateSlotCount - 1) % NesEmulatorSession.SavestateSlotCount;
                StormNesUiState.Instance.NotifyStatus(NesLoc.Format("HudSlotSelectedFmt", _activeSlot + 1));
                break;
            case "SlotNext":
                _activeSlot = (_activeSlot + 1) % NesEmulatorSession.SavestateSlotCount;
                StormNesUiState.Instance.NotifyStatus(NesLoc.Format("HudSlotSelectedFmt", _activeSlot + 1));
                break;
            case "Screenshot":
                TakeScreenshot();
                break;
            case "Reset":
                emu.Reset();
                break;
            case "Mute":
                settings.AudioMuted = !settings.AudioMuted;
                StormNesUiState.Instance.SaveSettings();
                StormNesUiState.Instance.NotifyStatus(NesLoc.T(settings.AudioMuted ? "HudAudioMuted" : "HudAudioUnmuted"));
                break;
            case "VolumeUp":
                settings.MasterVolume = Math.Clamp((float)Math.Round(settings.MasterVolume + 0.1f, 2), 0.0f, 2.0f);
                settings.AudioMuted = false;
                StormNesUiState.Instance.SaveSettings();
                StormNesUiState.Instance.NotifyStatus(NesLoc.Format("HudVolumeFmt", (int)Math.Round(settings.MasterVolume * 100)));
                break;
            case "VolumeDown":
                settings.MasterVolume = Math.Clamp((float)Math.Round(settings.MasterVolume - 0.1f, 2), 0.0f, 2.0f);
                StormNesUiState.Instance.SaveSettings();
                StormNesUiState.Instance.NotifyStatus(NesLoc.Format("HudVolumeFmt", (int)Math.Round(settings.MasterVolume * 100)));
                break;
            case "ToggleTouchControls":
                settings.ShowTouchControls = !settings.ShowTouchControls;
                RefreshOverlayBitmapOnly(0);
                break;
            case "LockScreenView":
                settings.ScreenViewLocked = !settings.ScreenViewLocked;
                break;
        }
    }

    private void PerformRewind()
    {
        var emu = StormNesUiState.Instance.Emulator;
        if (emu.IsHardcoreMode ||
            !StormNesUiState.Instance.RetroAchievements.IsFeatureAllowedInCurrentMode("rewind"))
        {
            StormNesUiState.Instance.NotifyStatus(NesLoc.T("CoreRewindHardcoreBlocked"));
            return;
        }
        if (!emu.GetEffectiveRewindEnabled(StormNesUiState.Instance.Settings))
        {
            return;
        }
        if (emu.RewindStep())
        {
            PushFrameToViewport();
            StormNesUiState.Instance.NotifyStatus(NesLoc.T("HudRewindDone"));
        }
    }

    private void TakeScreenshot()
    {
        try
        {
            byte[] snap = [];
            int bytes = StormNesUiState.Instance.Emulator.CopyCurrentFrameBgra(ref snap, out int w, out int h);
            if (bytes <= 0) return;
            string key = StormNesPaths.SanitizeFileKey(StormNesUiState.Instance.Emulator.ActiveRomKey);
            string file = Path.Combine(StormNesPaths.ScreenshotsDirectory, $"{key}_{DateTime.Now:yyyyMMdd_HHmmss}.png");
            BitmapHelper.SaveBgraPng(snap, w, h, file);
            AuroraTactileFeedbackService.Instance.PlayAchievementChime();
            StormNesUiState.Instance.NotifyStatus(NesLoc.Format("HudScreenshotSavedFmt", Path.GetFileName(file)));
        }
        catch (Exception ex)
        {
            StormNesUiState.Instance.NotifyStatus(NesLoc.Format("HudScreenshotErrFmt", ex.Message));
        }
    }

    private static (TextBlock Label, Button Btn) CreateHudPill(AuroraIconKind icon, string text, Color accent, Action onClick)
    {
        var btn = new Button
        {
            Height = 28,
            Margin = new Thickness(0, 2, 6, 2),
            Padding = new Thickness(8, 2),
            Background = new SolidColorBrush(Color.FromArgb(40, accent.R, accent.G, accent.B)),
            BorderBrush = new SolidColorBrush(Color.FromArgb(100, accent.R, accent.G, accent.B)),
            BorderThickness = new Thickness(1),
            CornerRadius = new CornerRadius(7),
            Cursor = new Cursor(StandardCursorType.Hand),
            VerticalAlignment = VerticalAlignment.Center
        };
        ToolTip.SetTip(btn, text);
        var s = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 5, VerticalAlignment = VerticalAlignment.Center };
        s.Children.Add(new AuroraVectorIcon { Kind = icon, Size = 13, VerticalAlignment = VerticalAlignment.Center });
        var tb = new TextBlock { Text = text, FontSize = 11, FontWeight = FontWeight.Medium, Foreground = Brushes.White, VerticalAlignment = VerticalAlignment.Center };
        s.Children.Add(tb);
        btn.Content = s;
        btn.Click += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            onClick();
        };
        return (tb, btn);
    }
}
