// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Controls;
using Avalonia.Controls.Primitives;
using Avalonia.Input;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Platform.Storage;
using Avalonia.Threading;
using Storm.AuroraFluid.Kit.Controls;
using Storm.AuroraFluid.Kit.Icons;
using Storm.AuroraFluid.Kit.Services;
using StormNes.Core.Configuration;
using StormNes.Core.Localization;
using StormNes.Core.Native;
using StormNes.UI.Common;
using StormNes.UI.Views.Emulation;

namespace StormNes.UI.Views.Skins;

/// <summary>
/// Dedicated per-system [GB] / [GBC] / [GBA] 3D Skin and Overlay customization studio
/// with live SkiaSharp mini-renders for every chassis skin and button/bezel overlay profile.
/// </summary>
public class NesSkinAndOverlayViews : Grid
{
    private readonly ComboBox _systemDropdown;
    private readonly StackPanel _bodyStack;
    private readonly TextBlock _titleText;
    private readonly TextBlock _subtitleText;
    private Image? _overlayLivePreview;
    private Grid? _ovGrid;
    private Border? _previewFrame;
    private int _selectedSystemTab; // 0 = NES, 1 = Famicom, 2 = FDS, 3 = Dendy, 4 = Vs. System, 5 = PlayChoice-10, 6 = NESmaker
    private bool _suppressSystemDropdown;

    public NesSkinAndOverlayViews()
    {
        Margin = new Thickness(16, 8, 16, 12);
        RowDefinitions = new RowDefinitions("Auto,*");

        var headerCard = new AuroraGlassCard { Padding = new Thickness(16, 12), Margin = new Thickness(0, 0, 0, 10), SpotlightEnabled = true };
        var hGrid = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto"), ColumnSpacing = 12, RowSpacing = 8 };
        var titleCol = new StackPanel { Spacing = 3 };
        _titleText = new TextBlock { Text = NesLoc.T("StudioTitle"), FontSize = 14.5, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.Accent, TextWrapping = TextWrapping.Wrap };
        _subtitleText = new TextBlock { Text = NesLoc.T("StudioSubtitle"), FontSize = 11.5, Foreground = StormThemeBrushes.SecondaryText, TextWrapping = TextWrapping.Wrap };
        titleCol.Children.Add(_titleText);
        titleCol.Children.Add(_subtitleText);
        hGrid.Children.Add(titleCol);

        _systemDropdown = new ComboBox
        {
            ItemTemplate = StormDropdownIcons.ItemTemplate,
            MinWidth = 250,
            MaxWidth = 310,
            Height = 36,
            CornerRadius = new CornerRadius(10),
            VerticalAlignment = VerticalAlignment.Center,
            ItemsSource = new DropdownOptionItem[]
            {
                new("Nintendo Entertainment System", "ic_plat_nes.png"),
                new("Nintendo Family Computer", "ic_plat_famicom.png"),
                new("Nintendo Famicom Disk System", "ic_plat_fds.png"),
                new("Steepler Dendy", "ic_plat_dendy.png"),
                new("Nintendo Vs. System", "ic_plat_vs_system.png"),
                new("Nintendo PlayChoice-10", "ic_plat_playchoice10.png"),
                new("NESmaker", "ic_plat_nesmaker.png"),
            },
            SelectedIndex = 0
        };
        _systemDropdown.SelectionChanged += (_, _) =>
        {
            if (_suppressSystemDropdown || _systemDropdown.SelectedIndex < 0) return;
            AuroraTactileFeedbackService.Instance.PlayClick();
            _selectedSystemTab = Math.Clamp(_systemDropdown.SelectedIndex, 0, 6);
            RefreshBody();
        };
        hGrid.Children.Add(_systemDropdown);
        Grid.SetColumn(_systemDropdown, 1);

        headerCard.Content = hGrid;
        Children.Add(headerCard);

        var scroll = new ScrollViewer
        {
            Padding = new Thickness(0, 0, 14, 0),
            HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled
        };
        _bodyStack = new StackPanel { Spacing = 14 };
        scroll.Content = _bodyStack;
        Children.Add(scroll);
        Grid.SetRow(scroll, 1);

        PropertyChanged += (_, ch) =>
        {
            if (ch.Property == BoundsProperty && Bounds.Width > 0)
            {
                bool narrowHeader = Bounds.Width < 700;
                if (narrowHeader)
                {
                    hGrid.ColumnDefinitions = new ColumnDefinitions("*");
                    hGrid.RowDefinitions = new RowDefinitions("Auto,Auto");
                    Grid.SetColumn(_systemDropdown, 0);
                    Grid.SetRow(_systemDropdown, 1);
                }
                else
                {
                    hGrid.ColumnDefinitions = new ColumnDefinitions("*,Auto");
                    hGrid.RowDefinitions = new RowDefinitions("Auto");
                    Grid.SetColumn(_systemDropdown, 1);
                    Grid.SetRow(_systemDropdown, 0);
                }
                ApplyOvGridLayout();
            }
        };

        NesLoc.LanguageChanged += _ => Dispatcher.UIThread.Post(() =>
        {
            _titleText.Text = NesLoc.T("StudioTitle");
            _subtitleText.Text = NesLoc.T("StudioSubtitle");
            RefreshBody();
        });
        StormThemeBrushes.BindTheme(this, RefreshBody);
        RefreshBody();
    }

    private void ApplyOvGridLayout()
    {
        if (_ovGrid == null || _previewFrame == null) return;
        bool stackVert = Bounds.Width > 0 && Bounds.Width < 860;
        if (stackVert)
        {
            _ovGrid.ColumnDefinitions = new ColumnDefinitions("*");
            _ovGrid.RowDefinitions = new RowDefinitions("Auto,Auto");
            Grid.SetColumn(_previewFrame, 0);
            Grid.SetRow(_previewFrame, 1);
        }
        else
        {
            _ovGrid.ColumnDefinitions = new ColumnDefinitions("*,300");
            _ovGrid.RowDefinitions = new RowDefinitions("Auto");
            Grid.SetColumn(_previewFrame, 1);
            Grid.SetRow(_previewFrame, 0);
        }
    }

    public void RefreshBody()
    {
        _titleText.Foreground = StormThemeBrushes.Accent;
        _subtitleText.Foreground = StormThemeBrushes.SecondaryText;
        _suppressSystemDropdown = true;
        _systemDropdown.SelectedIndex = Math.Clamp(_selectedSystemTab, 0, 6);
        _suppressSystemDropdown = false;

        _bodyStack.Children.Clear();
        var s = StormNesUiState.Instance.Settings;
        StormPlatform plat = _selectedSystemTab switch
        {
            0 => StormPlatform.Nes,
            1 => StormPlatform.Famicom,
            2 => StormPlatform.Fds,
            3 => StormPlatform.Dendy,
            4 => StormPlatform.VsSystem,
            5 => StormPlatform.PlayChoice10,
            _ => StormPlatform.Nesmaker,
        };

        // 1. 3D Console Skins Catalog with Live SkiaSharp Mini-Renders
        var skinCard = new AuroraGlassCard { Padding = new Thickness(16), SpotlightEnabled = true };
        var skinStack = new StackPanel { Spacing = 10 };
        skinStack.Children.Add(new TextBlock
        {
            Text = NesLoc.Format("StudioPickSkinFmt", plat),
            FontSize = 11.5,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.Accent
        });

        var enable3dCheck = new AuroraNeonCheckBox { Label = NesLoc.T("SetSkinEnable3d"), IsChecked = s.ConsoleSkinEnabled };
        enable3dCheck.IsCheckedChanged += (_, v) =>
        {
            s.ConsoleSkinEnabled = v;
            StormNesUiState.Instance.NotifySkinOrOverlayChanged();
            RefreshBody();
        };
        skinStack.Children.Add(enable3dCheck);

        var skinsWrap = new WrapPanel { Orientation = Orientation.Horizontal };
        if (_selectedSystemTab == 0)
        {
            foreach (var skin in Enum.GetValues<NesConsoleSkin>())
            {
                var pal = NesConsoleSkinRenderer.GetNesPalette(skin);
                bool active = skin == NesConsoleSkin.None ? !s.ConsoleSkinEnabled : (s.ConsoleSkinEnabled && s.NesConsoleSkin == skin);
                skinsWrap.Children.Add(CreateSkinTile(plat, pal, active, () =>
                {
                    s.NesConsoleSkin = skin;
                    s.ConsoleSkinEnabled = skin != NesConsoleSkin.None;
                    StormNesUiState.Instance.NotifySkinOrOverlayChanged();
                    RefreshBody();
                }));
            }
        }
        else if (_selectedSystemTab == 1)
        {
            foreach (var skin in Enum.GetValues<FamicomConsoleSkin>())
            {
                var pal = NesConsoleSkinRenderer.GetFamicomPalette(skin);
                bool active = skin == FamicomConsoleSkin.None ? !s.ConsoleSkinEnabled : (s.ConsoleSkinEnabled && s.FamicomConsoleSkin == skin);
                skinsWrap.Children.Add(CreateSkinTile(plat, pal, active, () =>
                {
                    s.FamicomConsoleSkin = skin;
                    s.ConsoleSkinEnabled = skin != FamicomConsoleSkin.None;
                    StormNesUiState.Instance.NotifySkinOrOverlayChanged();
                    RefreshBody();
                }));
            }
        }
        else if (_selectedSystemTab == 2)
        {
            foreach (var skin in Enum.GetValues<FdsConsoleSkin>())
            {
                var pal = NesConsoleSkinRenderer.GetFdsPalette(skin);
                bool active = skin == FdsConsoleSkin.None ? !s.ConsoleSkinEnabled : (s.ConsoleSkinEnabled && s.FdsConsoleSkin == skin);
                skinsWrap.Children.Add(CreateSkinTile(plat, pal, active, () =>
                {
                    s.FdsConsoleSkin = skin;
                    s.ConsoleSkinEnabled = skin != FdsConsoleSkin.None;
                    StormNesUiState.Instance.NotifySkinOrOverlayChanged();
                    RefreshBody();
                }));
            }
        }
        else if (_selectedSystemTab == 3)
        {
            foreach (var skin in Enum.GetValues<DendyConsoleSkin>())
            {
                var pal = NesConsoleSkinRenderer.GetDendyPalette(skin);
                bool active = skin == DendyConsoleSkin.None ? !s.ConsoleSkinEnabled : (s.ConsoleSkinEnabled && s.DendyConsoleSkin == skin);
                skinsWrap.Children.Add(CreateSkinTile(plat, pal, active, () =>
                {
                    s.DendyConsoleSkin = skin;
                    s.ConsoleSkinEnabled = skin != DendyConsoleSkin.None;
                    StormNesUiState.Instance.NotifySkinOrOverlayChanged();
                    RefreshBody();
                }));
            }
        }
        else if (_selectedSystemTab == 4)
        {
            foreach (var skin in Enum.GetValues<VsSystemConsoleSkin>())
            {
                var pal = NesConsoleSkinRenderer.GetVsSystemPalette(skin);
                bool active = skin == VsSystemConsoleSkin.None ? !s.ConsoleSkinEnabled : (s.ConsoleSkinEnabled && s.VsSystemConsoleSkin == skin);
                skinsWrap.Children.Add(CreateSkinTile(plat, pal, active, () =>
                {
                    s.VsSystemConsoleSkin = skin;
                    s.ConsoleSkinEnabled = skin != VsSystemConsoleSkin.None;
                    StormNesUiState.Instance.NotifySkinOrOverlayChanged();
                    RefreshBody();
                }));
            }
        }
        else if (_selectedSystemTab == 5)
        {
            foreach (var skin in Enum.GetValues<PlayChoice10ConsoleSkin>())
            {
                var pal = NesConsoleSkinRenderer.GetPlayChoice10Palette(skin);
                bool active = skin == PlayChoice10ConsoleSkin.None ? !s.ConsoleSkinEnabled : (s.ConsoleSkinEnabled && s.PlayChoice10ConsoleSkin == skin);
                skinsWrap.Children.Add(CreateSkinTile(plat, pal, active, () =>
                {
                    s.PlayChoice10ConsoleSkin = skin;
                    s.ConsoleSkinEnabled = skin != PlayChoice10ConsoleSkin.None;
                    StormNesUiState.Instance.NotifySkinOrOverlayChanged();
                    RefreshBody();
                }));
            }
        }
        else
        {
            foreach (var skin in Enum.GetValues<NesmakerConsoleSkin>())
            {
                var pal = NesConsoleSkinRenderer.GetNesmakerPalette(skin);
                bool active = skin == NesmakerConsoleSkin.None ? !s.ConsoleSkinEnabled : (s.ConsoleSkinEnabled && s.NesmakerConsoleSkin == skin);
                skinsWrap.Children.Add(CreateSkinTile(plat, pal, active, () =>
                {
                    s.NesmakerConsoleSkin = skin;
                    s.ConsoleSkinEnabled = skin != NesmakerConsoleSkin.None;
                    StormNesUiState.Instance.NotifySkinOrOverlayChanged();
                    RefreshBody();
                }));
            }
        }
        skinStack.Children.Add(skinsWrap);

        var nightCheck = new AuroraNeonCheckBox { Label = NesLoc.T("StudioSkinDimmingLong"), IsChecked = s.SkinNightDimming };
        nightCheck.IsCheckedChanged += (_, v) =>
        {
            s.SkinNightDimming = v;
            StormNesUiState.Instance.NotifySkinOrOverlayChanged();
        };
        skinStack.Children.Add(nightCheck);
        skinCard.Content = skinStack;
        _bodyStack.Children.Add(skinCard);

        // 1b. Per-System Auto-Adapting Bezels & Custom PNG Import
        var prof = s.GetOverlayProfileForPlatform(plat);
        var bezelCard = new AuroraGlassCard { Padding = new Thickness(16), SpotlightEnabled = true };
        var bezelStack = new StackPanel { Spacing = 10 };
        var bezelHeader = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto") };
        bezelHeader.Children.Add(new TextBlock
        {
            Text = NesLoc.Format("StudioPickBezelFmt", plat),
            FontSize = 11.5,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.Accent,
            VerticalAlignment = VerticalAlignment.Center
        });
        var importBezelBtn = new AuroraVolumetricButton { Height = 30, Padding = new Thickness(12, 0) };
        importBezelBtn.Content = new TextBlock { Text = NesLoc.T("BezelImportPngBtn"), FontSize = 11, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.PrimaryText };
        importBezelBtn.Click += async (_, _) =>
        {
            var top = TopLevel.GetTopLevel(this);
            if (top?.StorageProvider == null) return;
            var picked = await top.StorageProvider.OpenFilePickerAsync(new Avalonia.Platform.Storage.FilePickerOpenOptions
            {
                AllowMultiple = false,
                Title = NesLoc.T("BezelImportPngBtn"),
                FileTypeFilter = [new Avalonia.Platform.Storage.FilePickerFileType("PNG / Image") { Patterns = ["*.png", "*.jpg", "*.jpeg", "*.webp"] }]
            });
            if (picked.Count > 0)
            {
                string? localPath = picked[0].TryGetLocalPath();
                string? imported = localPath != null ? NesBezelRenderer.ImportCustomBezelPng(localPath, plat) : null;
                if (imported != null)
                {
                    prof.CustomBezelPath = imported;
                    prof.BezelTheme = SystemBezelTheme.CustomPng;
                    StormNesUiState.Instance.NotifySkinOrOverlayChanged();
                    RefreshBody();
                }
            }
        };
        bezelHeader.Children.Add(importBezelBtn);
        Grid.SetColumn(importBezelBtn, 1);
        bezelStack.Children.Add(bezelHeader);

        var bezelWrap = new WrapPanel { Orientation = Orientation.Horizontal };
        foreach (var bTheme in Enum.GetValues<SystemBezelTheme>())
        {
            if (bTheme == SystemBezelTheme.CustomPng && string.IsNullOrWhiteSpace(prof.CustomBezelPath)) continue;
            bool bActive = prof.BezelTheme == bTheme;
            bezelWrap.Children.Add(CreateBezelTile(plat, bTheme, prof.CustomBezelPath, bActive, () =>
            {
                prof.BezelTheme = bTheme;
                StormNesUiState.Instance.NotifySkinOrOverlayChanged();
                RefreshBody();
            }));
        }
        bezelStack.Children.Add(bezelWrap);
        bezelStack.Children.Add(CreateSlider(NesLoc.T("BezelDimmingSlider"), 30, 100, prof.BezelDimmingPercent, "%", v =>
        {
            prof.BezelDimmingPercent = (int)Math.Round(v);
            StormNesUiState.Instance.NotifySkinOrOverlayChanged();
        }));
        bezelCard.Content = bezelStack;
        _bodyStack.Children.Add(bezelCard);

        // 2. Per-System Overlay Profile & Live SkiaSharp Preview
        var overlayCard = new AuroraGlassCard { Padding = new Thickness(16), SpotlightEnabled = true };
        _ovGrid = new Grid { ColumnDefinitions = new ColumnDefinitions("*,300"), ColumnSpacing = 16, RowSpacing = 12 };

        var controlsCol = new StackPanel { Spacing = 8 };
        controlsCol.Children.Add(new TextBlock
        {
            Text = NesLoc.Format("StudioOverlayProfileFmt", plat),
            FontSize = 11.5,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.Accent
        });

        controlsCol.Children.Add(CreateCombo(NesLoc.T("StudioOverlayLayoutLabel"), NesOverlayRenderer.GetOverlayLayoutDisplayNames(), (int)prof.OverlayLayout, idx =>
        {
            prof.OverlayLayout = (OverlayBezelStyle)idx;
            StormNesUiState.Instance.NotifySkinOrOverlayChanged();
            UpdateOverlayPreview(plat, prof);
        }));

        controlsCol.Children.Add(CreateCombo(NesLoc.T("StudioBtnStyleLabel"), NesOverlayRenderer.GetButtonStyleDisplayNames(), (int)prof.ButtonStyle, idx =>
        {
            prof.ButtonStyle = (OverlayButtonStyle)idx;
            StormNesUiState.Instance.NotifySkinOrOverlayChanged();
            UpdateOverlayPreview(plat, prof);
        }));

        controlsCol.Children.Add(CreateCombo(NesLoc.T("SystemLcdFilterLabel"),
        [
            NesLoc.T("FilterNearest"),
            NesLoc.T("FilterBilinear"),
            NesLoc.T("FilterLcdGrid"),
            NesLoc.T("FilterRgbSubpixel"),
            NesLoc.T("FilterXbrzLite"),
            NesLoc.T("FilterCrtScanlines"),
            NesLoc.T("FilterSharpBilinear"),
            NesLoc.T("FilterFsr1"),
            NesLoc.T("FilterFsr3")
        ], (int)prof.LcdFilter, idx =>
        {
            prof.LcdFilter = (StormVideoFilter)idx;
            s.VideoFilter = prof.LcdFilter;
            StormNesUiState.Instance.NotifySkinOrOverlayChanged();
        }));

        controlsCol.Children.Add(CreateSlider(NesLoc.T("StudioOverlayOpacityLabel"), 0.15, 1.0, prof.Opacity, "", v =>
        {
            prof.Opacity = (float)v;
            StormNesUiState.Instance.NotifySkinOrOverlayChanged();
            UpdateOverlayPreview(plat, prof);
        }));

        controlsCol.Children.Add(CreateSlider(NesLoc.T("StudioOverlayScaleLabel"), 0.6, 1.6, prof.Scale, "x", v =>
        {
            prof.Scale = (float)v;
            StormNesUiState.Instance.NotifySkinOrOverlayChanged();
            UpdateOverlayPreview(plat, prof);
        }));

        var deckCheck = new AuroraNeonCheckBox { Label = NesLoc.T("StudioShowButtonsChk"), IsChecked = prof.ShowControlsDeck };
        deckCheck.IsCheckedChanged += (_, v) =>
        {
            prof.ShowControlsDeck = v;
            StormNesUiState.Instance.NotifySkinOrOverlayChanged();
            UpdateOverlayPreview(plat, prof);
        };
        controlsCol.Children.Add(deckCheck);

        var lrCheck = new AuroraNeonCheckBox { Label = NesLoc.T("StudioShowShouldersChk"), IsChecked = prof.ShowPlatformActions };
        lrCheck.IsCheckedChanged += (_, v) =>
        {
            prof.ShowPlatformActions = v;
            StormNesUiState.Instance.NotifySkinOrOverlayChanged();
            UpdateOverlayPreview(plat, prof);
        };
        controlsCol.Children.Add(lrCheck);

        var turboCheck = new AuroraNeonCheckBox { Label = NesLoc.T("StudioShowTurboChk"), IsChecked = prof.ShowTurboButtons };
        turboCheck.IsCheckedChanged += (_, v) =>
        {
            prof.ShowTurboButtons = v;
            StormNesUiState.Instance.NotifySkinOrOverlayChanged();
            UpdateOverlayPreview(plat, prof);
        };
        controlsCol.Children.Add(turboCheck);

        var sepAbCheck = new AuroraNeonCheckBox { Label = NesLoc.T("StudioSeparateABChk"), IsChecked = prof.SeparateABButtons };
        sepAbCheck.IsCheckedChanged += (_, v) =>
        {
            prof.SeparateABButtons = v;
            StormNesUiState.Instance.NotifySkinOrOverlayChanged();
            UpdateOverlayPreview(plat, prof);
        };
        controlsCol.Children.Add(sepAbCheck);

        controlsCol.Children.Add(CreateSlider(NesLoc.T("StudioAbSpacingLabel"), 95, 200, prof.AbSpacingPercent, "%", v =>
        {
            prof.AbSpacingPercent = (int)Math.Round(v);
            StormNesUiState.Instance.NotifySkinOrOverlayChanged();
            UpdateOverlayPreview(plat, prof);
        }));

        _ovGrid.Children.Add(controlsCol);

        _overlayLivePreview = new Image { Width = 280, Height = 165, Stretch = Stretch.Uniform };
        _previewFrame = new Border
        {
            CornerRadius = new CornerRadius(12),
            Background = StormThemeBrushes.RowSurface,
            BorderBrush = StormThemeBrushes.StrongBorder,
            BorderThickness = new Thickness(1),
            Padding = new Thickness(10),
            VerticalAlignment = VerticalAlignment.Center,
            Child = new StackPanel
            {
                Spacing = 8,
                HorizontalAlignment = HorizontalAlignment.Center,
                Children =
                {
                    new TextBlock { Text = NesLoc.T("StudioOverlayPreviewHdr"), FontSize = 10, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.SecondaryText, HorizontalAlignment = HorizontalAlignment.Center },
                    _overlayLivePreview
                }
            }
        };
        _ovGrid.Children.Add(_previewFrame);
        Grid.SetColumn(_previewFrame, 1);
        ApplyOvGridLayout();

        overlayCard.Content = _ovGrid;
        _bodyStack.Children.Add(overlayCard);
        UpdateOverlayPreview(plat, prof);

        // 3. Per-System Screen Size, Position, Rotation & RetroArch Shader Preset
        var scr = prof.ScreenRect ?? new ScreenRectSettings();
        prof.ScreenRect = scr;

        var screenCard = new AuroraGlassCard { Padding = new Thickness(16), SpotlightEnabled = true };
        var screenStack = new StackPanel { Spacing = 8 };
        screenStack.Children.Add(new TextBlock
        {
            Text = NesLoc.Format("StudioScreenShaderHdrFmt", plat),
            FontSize = 11.5,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.Accent
        });

        var presetRow = new WrapPanel { Orientation = Orientation.Horizontal, Margin = new Thickness(0, 2, 0, 4) };
        (int Id, string Label)[] screenPresets =
        [
            (0, NesLoc.T("StudioPresetInsideSkin")),
            (1, NesLoc.T("StudioPresetMaxAspect")),
            (2, NesLoc.T("StudioPresetFullscreen")),
            (3, NesLoc.T("StudioPresetPixelPerfect"))
        ];
        foreach (var pr in screenPresets)
        {
            bool activePreset = !scr.UseCustom && scr.ScreenPreset == pr.Id;
            var pBtn = new AuroraVolumetricButton { IsHero = activePreset, Height = 30, Margin = new Thickness(0, 0, 8, 6), Padding = new Thickness(12, 0) };
            pBtn.Content = new TextBlock
            {
                Text = pr.Label,
                FontSize = 11,
                FontWeight = activePreset ? FontWeight.Bold : FontWeight.SemiBold,
                Foreground = activePreset ? Brushes.White : StormThemeBrushes.PrimaryText,
                VerticalAlignment = VerticalAlignment.Center
            };
            pBtn.Click += (_, _) =>
            {
                scr.UseCustom = false;
                scr.ScreenPreset = pr.Id;
                StormNesUiState.Instance.NotifySkinOrOverlayChanged();
                RefreshBody();
            };
            presetRow.Children.Add(pBtn);
        }
        screenStack.Children.Add(presetRow);

        var hideSkinFs = new AuroraNeonCheckBox { Label = NesLoc.T("StudioAutoHideSkinFs"), IsChecked = scr.HideSkinInFullscreen };
        hideSkinFs.IsCheckedChanged += (_, v) =>
        {
            scr.HideSkinInFullscreen = v;
            StormNesUiState.Instance.NotifySkinOrOverlayChanged();
        };
        screenStack.Children.Add(hideSkinFs);

        var customCheck = new AuroraNeonCheckBox { Label = NesLoc.T("StudioCustomRectChk"), IsChecked = scr.UseCustom };
        customCheck.IsCheckedChanged += (_, v) =>
        {
            scr.UseCustom = v;
            if (v) scr.ScreenPreset = 4;
            StormNesUiState.Instance.NotifySkinOrOverlayChanged();
        };
        screenStack.Children.Add(customCheck);

        screenStack.Children.Add(CreateSlider(NesLoc.T("StudioScreenW"), 25, 100, Math.Round(scr.WidthFraction * 100), "%", v =>
        {
            scr.UseCustom = true;
            scr.WidthFraction = (float)(v / 100.0);
            StormNesUiState.Instance.NotifySkinOrOverlayChanged();
        }));
        screenStack.Children.Add(CreateSlider(NesLoc.T("StudioScreenH"), 20, 100, Math.Round(scr.HeightFraction * 100), "%", v =>
        {
            scr.UseCustom = true;
            scr.HeightFraction = (float)(v / 100.0);
            StormNesUiState.Instance.NotifySkinOrOverlayChanged();
        }));
        screenStack.Children.Add(CreateSlider(NesLoc.T("StudioScreenPosX"), 10, 90, Math.Round(scr.CenterX * 100), "%", v =>
        {
            scr.UseCustom = true;
            scr.CenterX = (float)(v / 100.0);
            StormNesUiState.Instance.NotifySkinOrOverlayChanged();
        }));
        screenStack.Children.Add(CreateSlider(NesLoc.T("StudioScreenPosY"), 10, 90, Math.Round(scr.CenterY * 100), "%", v =>
        {
            scr.UseCustom = true;
            scr.CenterY = (float)(v / 100.0);
            StormNesUiState.Instance.NotifySkinOrOverlayChanged();
        }));

        int[] rotAngles = [0, 90, 180, 270];
        int rotIdx = Math.Max(0, Array.IndexOf(rotAngles, scr.RotationDeg));
        screenStack.Children.Add(CreateCombo(NesLoc.T("StudioScreenRotLabel"), [NesLoc.T("StudioDeg0"), NesLoc.T("StudioDeg90"), NesLoc.T("StudioDeg180"), NesLoc.T("StudioDeg270")], rotIdx, idx =>
        {
            scr.RotationDeg = rotAngles[Math.Clamp(idx, 0, rotAngles.Length - 1)];
            StormNesUiState.Instance.NotifySkinOrOverlayChanged();
        }));

        // RetroArch shaders (.slangp / .glslp / .slang / .glsl + dot.glsl + custom packs)
        var shaderFiles = DiscoverRetroArchShaders();
        var shaderLabels = new List<string> { NesLoc.T("StudioShaderOffBuiltin") };
        shaderLabels.AddRange(shaderFiles.Select(f =>
        {
            string fn = Path.GetFileName(f);
            return fn.Equals("dot.slangp", StringComparison.OrdinalIgnoreCase)
                ? "dot.glsl (Dot Matrix LCD)"
                : Path.GetFileNameWithoutExtension(f);
        }));
        int shaderIdx = 0;
        if (!string.IsNullOrWhiteSpace(prof.RetroArchShaderPath))
        {
            int found = shaderFiles.FindIndex(f => string.Equals(f, prof.RetroArchShaderPath, StringComparison.OrdinalIgnoreCase)
                || string.Equals(Path.GetFileName(f), Path.GetFileName(prof.RetroArchShaderPath), StringComparison.OrdinalIgnoreCase));
            if (found >= 0) shaderIdx = found + 1;
        }
        screenStack.Children.Add(CreateCombo(NesLoc.T("StudioShaderLabel"), shaderLabels.ToArray(), shaderIdx, idx =>
        {
            prof.RetroArchShaderPath = idx == 0 ? string.Empty : shaderFiles[idx - 1];
            StormNesUiState.Instance.NotifySkinOrOverlayChanged();
        }));

        var importShaderBtn = new AuroraVolumetricButton { Height = 32, Padding = new Thickness(14, 0), HorizontalAlignment = HorizontalAlignment.Left };
        importShaderBtn.Content = new TextBlock { Text = NesLoc.T("StudioImportShaderBtn"), FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
        importShaderBtn.Click += async (_, _) =>
        {
            var top = TopLevel.GetTopLevel(this);
            if (top?.StorageProvider == null) return;
            var picked = await top.StorageProvider.OpenFilePickerAsync(new FilePickerOpenOptions
            {
                AllowMultiple = false,
                Title = NesLoc.T("StudioImportShaderBtn"),
                FileTypeFilter = [new FilePickerFileType("RetroArch Shader") { Patterns = ["*.glsl", "*.glslp", "*.slang", "*.slangp", "*.zip"] }]
            });
            if (picked.Count > 0)
            {
                string? localPath = picked[0].TryGetLocalPath();
                string? imported = localPath != null ? RetroArchSkslShaderEngine.ImportCustomShader(localPath) : null;
                if (imported != null)
                {
                    prof.RetroArchShaderPath = imported;
                    StormNesUiState.Instance.NotifySkinOrOverlayChanged();
                    RefreshBody();
                }
            }
        };
        screenStack.Children.Add(importShaderBtn);

        var resetBtn = new AuroraVolumetricButton { Height = 32, Width = 240, HorizontalAlignment = HorizontalAlignment.Left };
        resetBtn.Content = new TextBlock { Text = NesLoc.T("StudioResetGeoBtn"), FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
        resetBtn.Click += (_, _) =>
        {
            prof.ScreenRect = new ScreenRectSettings();
            StormNesUiState.Instance.NotifySkinOrOverlayChanged();
            RefreshBody();
        };
        screenStack.Children.Add(resetBtn);

        screenCard.Content = screenStack;
        _bodyStack.Children.Add(screenCard);
    }

    private static List<string> DiscoverRetroArchShaders() => RetroArchSkslShaderEngine.DiscoverAllShaders();

    private void UpdateOverlayPreview(StormPlatform plat, SystemOverlayProfile prof)
    {
        if (_overlayLivePreview != null)
        {
            _overlayLivePreview.Source = NesOverlayRenderer.RenderPreviewBitmap(280, 165, plat, prof);
        }
    }

    private static Border CreateSkinTile(StormPlatform plat, ConsoleSkinPalette pal, bool isSelected, Action onSelect)
    {
        var accent = StormThemeBrushes.AccentPrimaryColor;
        var tile = new Border
        {
            Width = 176,
            Margin = new Thickness(0, 0, 10, 10),
            Padding = new Thickness(8),
            CornerRadius = new CornerRadius(12),
            Background = isSelected ? StormThemeBrushes.HoverSurface : StormThemeBrushes.RowSurface,
            BorderBrush = isSelected ? new SolidColorBrush(accent) : StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(isSelected ? 2 : 1),
            Cursor = new Cursor(StandardCursorType.Hand)
        };

        var stack = new StackPanel { Spacing = 6 };
        var imgBorder = new Border
        {
            Width = 158,
            Height = 108,
            CornerRadius = new CornerRadius(8),
            ClipToBounds = true,
            Child = new Image
            {
                Width = 158,
                Height = 108,
                Stretch = Stretch.UniformToFill,
                Source = NesConsoleSkinRenderer.RenderPreviewBitmap(158, 108, plat, pal)
            }
        };
        stack.Children.Add(imgBorder);
        stack.Children.Add(new TextBlock
        {
            Text = pal.DisplayName == "None" ? NesLoc.T("SkinNoneLabel") : pal.DisplayName,
            FontSize = 11.5,
            FontWeight = isSelected ? FontWeight.Bold : FontWeight.SemiBold,
            Foreground = StormThemeBrushes.PrimaryText,
            HorizontalAlignment = HorizontalAlignment.Center,
            TextTrimming = TextTrimming.CharacterEllipsis
        });

        tile.Child = stack;
        tile.PointerPressed += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            onSelect();
        };
        return tile;
    }

    private static Border CreateBezelTile(StormPlatform plat, SystemBezelTheme bTheme, string customPath, bool isSelected, Action onSelect)
    {
        var accent = StormThemeBrushes.AccentPrimaryColor;
        var tile = new Border
        {
            Width = 176,
            Margin = new Thickness(0, 0, 10, 10),
            Padding = new Thickness(8),
            CornerRadius = new CornerRadius(12),
            Background = isSelected ? StormThemeBrushes.HoverSurface : StormThemeBrushes.RowSurface,
            BorderBrush = isSelected ? new SolidColorBrush(accent) : StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(isSelected ? 2 : 1),
            Cursor = new Cursor(StandardCursorType.Hand)
        };
        var stack = new StackPanel { Spacing = 6 };
        stack.Children.Add(new Border
        {
            Width = 158,
            Height = 96,
            CornerRadius = new CornerRadius(8),
            ClipToBounds = true,
            Child = new Image
            {
                Width = 158,
                Height = 96,
                Stretch = Stretch.UniformToFill,
                Source = NesBezelRenderer.RenderPreviewBitmap(158, 96, plat, bTheme, customPath)
            }
        });
        string bLabel = bTheme switch
        {
            SystemBezelTheme.None => NesLoc.T("BezelStyleNone"),
            SystemBezelTheme.HardwareArt => NesLoc.T("BezelStyleHardwareArt"),
            SystemBezelTheme.ClassicCartridge => NesLoc.T("BezelStyleCartridge"),
            SystemBezelTheme.SuperBorder => NesLoc.T("BezelStyleSuperBorder"),
            SystemBezelTheme.CyberArcade => NesLoc.T("BezelStyleCyberArcade"),
            SystemBezelTheme.MuseumDark => NesLoc.T("BezelStyleMuseumDark"),
            SystemBezelTheme.RetroMagazine => NesLoc.T("BezelStyleRetroMagazine"),
            _ => NesLoc.T("BezelStyleCustom"),
        };
        stack.Children.Add(new TextBlock
        {
            Text = bLabel,
            FontSize = 11.5,
            FontWeight = isSelected ? FontWeight.Bold : FontWeight.SemiBold,
            Foreground = StormThemeBrushes.PrimaryText,
            HorizontalAlignment = HorizontalAlignment.Center,
            TextTrimming = TextTrimming.CharacterEllipsis
        });
        tile.Child = stack;
        tile.PointerPressed += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            onSelect();
        };
        return tile;
    }

    private static Grid CreateCombo(string label, string[] options, int selectedIdx, Action<int> onChanged)
    {
        var g = new Grid { ColumnDefinitions = new ColumnDefinitions("*,220"), Margin = new Thickness(0, 2) };
        g.Children.Add(new TextBlock { Text = label, FontSize = 11.5, Foreground = StormThemeBrushes.BodyText, VerticalAlignment = VerticalAlignment.Center });
        var combo = new ComboBox { ItemsSource = options, SelectedIndex = Math.Clamp(selectedIdx, 0, Math.Max(0, options.Length - 1)), HorizontalAlignment = HorizontalAlignment.Stretch };
        combo.SelectionChanged += (_, _) =>
        {
            if (combo.SelectedIndex >= 0) onChanged(combo.SelectedIndex);
        };
        g.Children.Add(combo);
        Grid.SetColumn(combo, 1);
        return g;
    }

    private static Grid CreateSlider(string label, double min, double max, double val, string unit, Action<double> onChanged)
    {
        var g = new Grid { RowDefinitions = new RowDefinitions("Auto,Auto"), Margin = new Thickness(0, 2) };
        var lbl = new TextBlock { Text = $"{label} {val:0.00} {unit}".Trim(), FontSize = 11, Foreground = StormThemeBrushes.BodyText };
        g.Children.Add(lbl);
        var sld = new AuroraVolumetricSlider { Minimum = min, Maximum = max, Value = Math.Clamp(val, min, max), Height = 22 };
        sld.ValueChanged += (_, v) =>
        {
            lbl.Text = $"{label} {v:0.00} {unit}".Trim();
            onChanged(v);
        };
        g.Children.Add(sld);
        Grid.SetRow(sld, 1);
        return g;
    }
}

