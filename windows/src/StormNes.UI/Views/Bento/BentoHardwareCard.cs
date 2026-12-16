// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Controls;
using Avalonia.Controls.Primitives;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Threading;
using Storm.AuroraFluid.Kit.Controls;
using Storm.AuroraFluid.Kit.Icons;
using StormNes.Core.Configuration;
using StormNes.Core.Localization;
using StormNes.Core.Native;
using StormNes.UI.Common;
using StormNes.UI.Views.Emulation;

namespace StormNes.UI.Views.Bento;

public class BentoHardwareCard : AuroraGlassCard
{
    private readonly TextBlock _gbSkinVal;
    private readonly TextBlock _gbcSkinVal;
    private readonly TextBlock _gbaSkinVal;
    private readonly TextBlock _coreVal;
    private readonly TextBlock _headerTitle;
    private readonly TextBlock _verLine;
    private readonly TextBlock _skinsBtnText;
    private readonly List<TextBlock> _statLabels = [];

    public BentoHardwareCard()
    {
        Height = 175;
        Margin = new Thickness(0, 0, 0, 8);
        SpotlightEnabled = true;

        var stack = new StackPanel { Margin = new Thickness(14), Spacing = 8 };

        var headerRow = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 8, VerticalAlignment = VerticalAlignment.Center };
        headerRow.Children.Add(new AuroraVectorIcon { Kind = AuroraIconKind.ShaderPrism, Size = 18, VerticalAlignment = VerticalAlignment.Center });
        _headerTitle = new TextBlock
        {
            Text = NesLoc.T("BentoHardwareHeader"),
            FontSize = 10.5,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.Accent,
            VerticalAlignment = VerticalAlignment.Center
        };
        headerRow.Children.Add(_headerTitle);
        stack.Children.Add(headerRow);

        _verLine = new TextBlock
        {
            Text = NativeCoreBindings.IsAvailable
                ? $"STORM CORE {NativeCoreBindings.GetVersionString()}"
                : NesLoc.T("BentoCoreNotLoaded"),
            FontSize = 12.5,
            FontWeight = FontWeight.SemiBold,
            Foreground = StormThemeBrushes.PrimaryText,
            TextTrimming = TextTrimming.CharacterEllipsis
        };
        stack.Children.Add(_verLine);

        var grid = new UniformGrid { Columns = 2, Rows = 2 };
        grid.Children.Add(CreateStat(NesLoc.T("BentoCompilerPrefix"), out _coreVal, "#10B981"));
        grid.Children.Add(CreateStat("NES:", out _gbSkinVal, "#DC2626"));
        grid.Children.Add(CreateStat("Famicom:", out _gbcSkinVal, "#B91C1C"));
        grid.Children.Add(CreateStat("FDS:", out _gbaSkinVal, "#D97706"));
        stack.Children.Add(grid);

        var skinsBtn = new AuroraVolumetricButton { Height = 32, HorizontalAlignment = HorizontalAlignment.Stretch, Padding = new Thickness(8, 2) };
        var bStack = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 6, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
        bStack.Children.Add(new AuroraVectorIcon { Kind = AuroraIconKind.ThemePalette, Size = 14, VerticalAlignment = VerticalAlignment.Center });
        _skinsBtnText = new TextBlock { Text = NesLoc.T("BentoConfigureSkinsBtn"), FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, VerticalAlignment = VerticalAlignment.Center };
        bStack.Children.Add(_skinsBtnText);
        skinsBtn.Content = bStack;
        skinsBtn.Click += (_, _) => StormNesUiState.Instance.SetNavSection(NavSectionKind.SkinsAndOverlays);
        stack.Children.Add(skinsBtn);

        Content = stack;

        void OnLanguageChanged(string _) => ApplyLocalization();
        AttachedToVisualTree += (_, _) =>
        {
            NesLoc.LanguageChanged -= OnLanguageChanged;
            NesLoc.LanguageChanged += OnLanguageChanged;
            ApplyLocalization();
        };
        DetachedFromVisualTree += (_, _) => NesLoc.LanguageChanged -= OnLanguageChanged;

        StormNesUiState.Instance.SkinOrOverlayChanged += RefreshStats;
        StormNesUiState.Instance.SettingsSaved += RefreshStats;
        StormThemeBrushes.BindTheme(this, () =>
        {
            _headerTitle.Foreground = StormThemeBrushes.Accent;
            _verLine.Foreground = StormThemeBrushes.PrimaryText;
            _skinsBtnText.Foreground = StormThemeBrushes.PrimaryText;
            foreach (var lbl in _statLabels) lbl.Foreground = StormThemeBrushes.SecondaryText;
            RefreshStats();
        });
        RefreshStats();
    }

    public void ApplyLocalization()
    {
        if (!Dispatcher.UIThread.CheckAccess())
        {
            Dispatcher.UIThread.Post(ApplyLocalization);
            return;
        }
        _headerTitle.Text = NesLoc.T("BentoHardwareHeader");
        _verLine.Text = NativeCoreBindings.IsAvailable
            ? $"STORM CORE {NativeCoreBindings.GetVersionString()}"
            : NesLoc.T("BentoCoreNotLoaded");
        if (_statLabels.Count > 0)
        {
            _statLabels[0].Text = NesLoc.T("BentoCompilerPrefix");
        }
        _skinsBtnText.Text = NesLoc.T("BentoConfigureSkinsBtn");
        RefreshStats();
    }

    private void RefreshStats()
    {
        var s = StormNesUiState.Instance.Settings;
        _coreVal.Text = !s.EnableStormCompiler
            ? NesLoc.T("StormCompilerModeCompatibility")
            : Math.Clamp(s.StormCompilerMode, 0, 5) switch
            {
                0 or 4 => NesLoc.T("StormCompilerModeAuto"),
                1 => NesLoc.T("StormCompilerModeCompatibility"),
                2 => NesLoc.T("StormCompilerModeBalanced"),
                3 => NesLoc.T("StormCompilerModePerformance"),
                _ => NesLoc.T("StormCompilerModeUltra"),
            };
        _gbSkinVal.Text = s.NesConsoleSkin == NesConsoleSkin.None ? NesLoc.T("SkinNoneLabel") : NesConsoleSkinRenderer.GetNesPalette(s.NesConsoleSkin).DisplayName;
        _gbcSkinVal.Text = s.FamicomConsoleSkin == FamicomConsoleSkin.None ? NesLoc.T("SkinNoneLabel") : NesConsoleSkinRenderer.GetFamicomPalette(s.FamicomConsoleSkin).DisplayName;
        _gbaSkinVal.Text = s.FdsConsoleSkin == FdsConsoleSkin.None ? NesLoc.T("SkinNoneLabel") : NesConsoleSkinRenderer.GetFdsPalette(s.FdsConsoleSkin).DisplayName;
    }

    private Grid CreateStat(string label, out TextBlock valBlock, string hexColor)
    {
        var row = new Grid
        {
            ColumnDefinitions = new ColumnDefinitions("Auto,*"),
            ColumnSpacing = 4,
            Margin = new Thickness(0, 2, 6, 2)
        };
        var lbl = new TextBlock { Text = label, FontSize = 10.5, Foreground = StormThemeBrushes.SecondaryText, VerticalAlignment = VerticalAlignment.Center };
        _statLabels.Add(lbl);
        row.Children.Add(lbl);

        valBlock = new TextBlock
        {
            Text = "-",
            FontSize = 10.5,
            FontWeight = FontWeight.SemiBold,
            Foreground = new SolidColorBrush(Color.Parse(hexColor)),
            TextTrimming = TextTrimming.CharacterEllipsis,
            VerticalAlignment = VerticalAlignment.Center
        };
        row.Children.Add(valBlock);
        Grid.SetColumn(valBlock, 1);
        return row;
    }
}
