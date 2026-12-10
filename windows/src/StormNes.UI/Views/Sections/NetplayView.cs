// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Controls;
using Avalonia.Input;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Threading;
using Storm.AuroraFluid.Kit.Controls;
using Storm.AuroraFluid.Kit.Icons;
using Storm.AuroraFluid.Kit.Services;
using StormNes.Core.Localization;
using StormNes.Core.Native;
using StormNes.UI.Common;

namespace StormNes.UI.Views.Sections;

/// <summary>
/// NES Peripherals & Local Co-Op panel: Four Score 4-player adapter, Zapper Lightgun Port 2,
/// Famicom Disk System auto-insert / side flip / eject, Famicom microphone, and Arcade Coin slots.
/// </summary>
public class NetplayView : ScrollViewer
{
    private readonly TextBlock _titleBlock;
    private readonly TextBlock _linkStatusText;
    private readonly TextBlock _modeSummaryText;
    private readonly TextBlock _actionNoteText;
    private readonly ComboBox _fourScoreCombo;
    private readonly ComboBox _zapperCombo;
    private readonly AuroraNeonCheckBox _fdsAutoCheck;

    public NetplayView()
    {
        Margin = new Thickness(16, 8, 16, 8);
        Padding = new Thickness(0, 0, 14, 0);

        var rootStack = new StackPanel { Spacing = 14 };
        rootStack.Children.Add(new UnifiedNetplay4ModeCard());

        var card = new AuroraGlassCard { Padding = new Thickness(18), SpotlightEnabled = true };
        var stack = new StackPanel { Spacing = 10 };

        var titleRow = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 8, VerticalAlignment = VerticalAlignment.Center };
        titleRow.Children.Add(new AuroraVectorIcon { Kind = AuroraIconKind.GamepadController, Size = 22, VerticalAlignment = VerticalAlignment.Center });
        _titleBlock = new TextBlock { Text = GbcaLoc.T("MpSectionTitle"), FontSize = 15, FontWeight = FontWeight.Bold, TextWrapping = TextWrapping.Wrap };
        titleRow.Children.Add(_titleBlock);
        stack.Children.Add(titleRow);

        _linkStatusText = new TextBlock { FontSize = 12.5, FontWeight = FontWeight.SemiBold, TextWrapping = TextWrapping.Wrap };
        _modeSummaryText = new TextBlock { Text = GbcaLoc.T("MpUiBannerDesc"), FontSize = 11.5, TextWrapping = TextWrapping.Wrap };
        _actionNoteText = new TextBlock { FontSize = 11.5, TextWrapping = TextWrapping.Wrap };
        stack.Children.Add(_linkStatusText);
        stack.Children.Add(_modeSummaryText);

        var s = StormNesUiState.Instance.Settings;

        _fourScoreCombo = new ComboBox
        {
            HorizontalAlignment = HorizontalAlignment.Right,
            MinWidth = 220,
            MaxWidth = 340,
            Width = 300,
            ItemsSource = new[] { GbcaLoc.T("MpFourScoreAuto"), GbcaLoc.T("MpFourScoreOn"), GbcaLoc.T("MpFourScoreOff") },
            SelectedIndex = Math.Clamp(s.FourScoreMode, 0, 2)
        };
        _fourScoreCombo.SelectionChanged += (_, _) =>
        {
            if (_fourScoreCombo.SelectedIndex < 0) return;
            StormNesUiState.Instance.Settings.FourScoreMode = Math.Clamp(_fourScoreCombo.SelectedIndex, 0, 2);
            StormNesUiState.Instance.Emulator.ApplySettings(StormNesUiState.Instance.Settings);
            StormNesUiState.Instance.SaveSettings();
            RefreshData();
        };
        stack.Children.Add(CreateInputRow(GbcaLoc.T("MpFourScoreLabel"), _fourScoreCombo));

        _zapperCombo = new ComboBox
        {
            HorizontalAlignment = HorizontalAlignment.Right,
            MinWidth = 220,
            MaxWidth = 340,
            Width = 300,
            ItemsSource = new[] { GbcaLoc.T("MpZapperAuto"), GbcaLoc.T("MpZapperPort2"), GbcaLoc.T("MpZapperOff") },
            SelectedIndex = Math.Clamp(s.ZapperMode, 0, 2)
        };
        _zapperCombo.SelectionChanged += (_, _) =>
        {
            if (_zapperCombo.SelectedIndex < 0) return;
            StormNesUiState.Instance.Settings.ZapperMode = Math.Clamp(_zapperCombo.SelectedIndex, 0, 2);
            StormNesUiState.Instance.Emulator.ApplySettings(StormNesUiState.Instance.Settings);
            StormNesUiState.Instance.SaveSettings();
            RefreshData();
        };
        stack.Children.Add(CreateInputRow(GbcaLoc.T("MpZapperLabel"), _zapperCombo));

        _fdsAutoCheck = new AuroraNeonCheckBox { Label = GbcaLoc.T("MpFdsAutoInsert"), IsChecked = s.FdsAutoInsert };
        _fdsAutoCheck.IsCheckedChanged += (_, v) =>
        {
            StormNesUiState.Instance.Settings.FdsAutoInsert = v;
            StormNesUiState.Instance.Emulator.ApplySettings(StormNesUiState.Instance.Settings);
            StormNesUiState.Instance.SaveSettings();
        };
        stack.Children.Add(_fdsAutoCheck);

        var btnRow = new WrapPanel { Orientation = Orientation.Horizontal, Margin = new Thickness(0, 6, 0, 0) };
        btnRow.Children.Add(CreateBtn(AuroraIconKind.SaveSlotRibbon, GbcaLoc.T("HudFdsFlipBtn"), () =>
        {
            StormNesUiState.Instance.Emulator.FdsFlipSide();
            _actionNoteText.Text = GbcaLoc.T("HudFdsFlipDone");
        }, isHero: true));

        btnRow.Children.Add(CreateBtn(AuroraIconKind.LoadSlotArrow, GbcaLoc.T("HudFdsEjectBtn"), () =>
        {
            StormNesUiState.Instance.Emulator.FdsEjectInsert();
            _actionNoteText.Text = GbcaLoc.T("HudFdsEjectDone");
        }));

        btnRow.Children.Add(CreateBtn(AuroraIconKind.SpeedGauge, GbcaLoc.T("HudInsertCoinBtn"), () =>
        {
            StormNesUiState.Instance.Emulator.InsertCoin(0);
            _actionNoteText.Text = GbcaLoc.T("HudInsertCoinDone");
        }));

        btnRow.Children.Add(CreateBtn(AuroraIconKind.SettingsCore, GbcaLoc.T("NavSettings"), () =>
            StormNesUiState.Instance.SetNavSection(NavSectionKind.Settings)));
        stack.Children.Add(btnRow);
        stack.Children.Add(_actionNoteText);

        card.Content = stack;
        rootStack.Children.Add(card);
        Content = rootStack;

        StormThemeBrushes.BindTheme(this, RefreshData);
        GbcaLoc.LanguageChanged += _ => Dispatcher.UIThread.Post(RefreshData);
        RefreshData();
    }

    public void RefreshData()
    {
        if (!Dispatcher.UIThread.CheckAccess())
        {
            Dispatcher.UIThread.Post(RefreshData);
            return;
        }
        var s = StormNesUiState.Instance.Settings;
        _titleBlock.Text = GbcaLoc.T("MpSectionTitle");
        _modeSummaryText.Text = GbcaLoc.T("MpUiBannerDesc");
        _linkStatusText.Text = s.FourScoreMode == 1
            ? GbcaLoc.T("MpStatusFourScore")
            : (s.ZapperMode == 1 ? GbcaLoc.T("MpStatusZapper") : GbcaLoc.T("MpStatusStandard"));
        _linkStatusText.Foreground = StormThemeBrushes.Accent;
    }

    private static Grid CreateInputRow(string labelText, Control inputCtrl)
    {
        var g = new Grid
        {
            ColumnDefinitions = new ColumnDefinitions("*,Auto"),
            ColumnSpacing = 12
        };
        g.Children.Add(new TextBlock
        {
            Text = labelText,
            FontSize = 11.5,
            Foreground = StormThemeBrushes.BodyText,
            VerticalAlignment = VerticalAlignment.Center,
            TextWrapping = TextWrapping.Wrap
        });
        g.Children.Add(inputCtrl);
        Grid.SetColumn(inputCtrl, 1);
        return g;
    }

    private AuroraVolumetricButton CreateBtn(AuroraIconKind icon, string text, Action onClick, bool isHero = false)
    {
        var btn = new AuroraVolumetricButton
        {
            IsHero = isHero,
            Height = 32,
            Padding = new Thickness(12, 2),
            Margin = new Thickness(0, 0, 8, 6)
        };
        var sp = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 6, VerticalAlignment = VerticalAlignment.Center };
        sp.Children.Add(new AuroraVectorIcon { Kind = icon, Size = 14, VerticalAlignment = VerticalAlignment.Center });
        sp.Children.Add(new TextBlock
        {
            Text = text,
            FontSize = 11.5,
            FontWeight = FontWeight.SemiBold,
            Foreground = isHero ? Brushes.White : StormThemeBrushes.PrimaryText,
            VerticalAlignment = VerticalAlignment.Center
        });
        btn.Content = sp;
        btn.Click += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            onClick();
        };
        return btn;
    }
}
