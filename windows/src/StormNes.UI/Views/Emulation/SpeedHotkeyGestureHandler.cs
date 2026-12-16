// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Controls;
using Avalonia.Controls.Primitives;
using Avalonia.Input;
using Avalonia.Interactivity;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Threading;

namespace StormNes.UI.Views.Emulation;

/// <summary>
/// Unified 3-gesture controller for Windows HUD Fast Forward &amp; Rewind buttons:
/// - Short tap (&lt; 260ms) -> Toggle ON / OFF
/// - Hold (&gt;= 260ms) -> Momentary active while held, OFF on release
/// - Double-tap (&lt;= 280ms) -> Restore pre-tap state &amp; open circular-style speed radial popup
/// </summary>
public sealed class SpeedHotkeyGestureController
{
    public const long HoldThresholdMs = 260;
    public const long DoubleTapWindowMs = 280;

    private readonly Func<bool> _isActive;
    private readonly Action<bool> _onSetActive;
    private readonly Action _onOpenSpeedMenu;

    private bool _isPressed;
    private long _downTimeMs;
    private long _lastShortTapUpMs;
    private bool _preTapActiveState;
    private bool _holdTriggered;
    private bool _doubleTapOpened;

    public SpeedHotkeyGestureController(
        Func<bool> isActive,
        Action<bool> onSetActive,
        Action onOpenSpeedMenu)
    {
        _isActive = isActive;
        _onSetActive = onSetActive;
        _onOpenSpeedMenu = onOpenSpeedMenu;
    }

    public bool OnPointerDown(long nowMs)
    {
        long dt = nowMs - _lastShortTapUpMs;
        if (_lastShortTapUpMs > 0 && dt >= 0 && dt <= DoubleTapWindowMs)
        {
            _lastShortTapUpMs = 0;
            _isPressed = true;
            _holdTriggered = false;
            _doubleTapOpened = true;
            _onSetActive(_preTapActiveState);
            _onOpenSpeedMenu();
            return true;
        }
        _isPressed = true;
        _downTimeMs = nowMs;
        _preTapActiveState = _isActive();
        _holdTriggered = false;
        _doubleTapOpened = false;
        return false;
    }

    public bool OnHoldThresholdElapsed()
    {
        if (!_isPressed || _doubleTapOpened || _holdTriggered) return false;
        _holdTriggered = true;
        _lastShortTapUpMs = 0;
        _onSetActive(true);
        return true;
    }

    public void OnPointerUp(long nowMs)
    {
        if (!_isPressed) return;
        _isPressed = false;
        if (_doubleTapOpened)
        {
            _doubleTapOpened = false;
            return;
        }
        if (_holdTriggered)
        {
            _holdTriggered = false;
            _lastShortTapUpMs = 0;
            _onSetActive(false);
            return;
        }
        long elapsed = Math.Max(0, nowMs - _downTimeMs);
        if (elapsed < HoldThresholdMs)
        {
            _onSetActive(!_preTapActiveState);
            _lastShortTapUpMs = nowMs;
        }
        else
        {
            _lastShortTapUpMs = 0;
            _onSetActive(false);
        }
    }

    public void OnPointerCancel()
    {
        if (!_isPressed) return;
        _isPressed = false;
        if (_holdTriggered)
        {
            _onSetActive(false);
        }
        _holdTriggered = false;
        _doubleTapOpened = false;
    }

    public static void AttachToButton(
        Button btn,
        Func<bool> isActive,
        Action<bool> onSetActive,
        Action<Control> onOpenSpeedMenu)
    {
        var holdTimer = new DispatcherTimer { Interval = TimeSpan.FromMilliseconds(HoldThresholdMs) };
        var ctrl = new SpeedHotkeyGestureController(
            isActive,
            onSetActive,
            () => onOpenSpeedMenu(btn));

        holdTimer.Tick += (_, _) =>
        {
            holdTimer.Stop();
            ctrl.OnHoldThresholdElapsed();
        };

        btn.AddHandler(InputElement.PointerPressedEvent, (_, e) =>
        {
            if (!e.GetCurrentPoint(btn).Properties.IsLeftButtonPressed) return;
            holdTimer.Stop();
            bool opened = ctrl.OnPointerDown(Environment.TickCount64);
            if (!opened)
            {
                holdTimer.Start();
            }
            e.Handled = true;
        }, RoutingStrategies.Tunnel);

        btn.AddHandler(InputElement.PointerReleasedEvent, (_, e) =>
        {
            holdTimer.Stop();
            ctrl.OnPointerUp(Environment.TickCount64);
            e.Handled = true;
        }, RoutingStrategies.Tunnel);

        btn.AddHandler(InputElement.PointerCaptureLostEvent, (_, _) =>
        {
            holdTimer.Stop();
            ctrl.OnPointerCancel();
        }, RoutingStrategies.Tunnel);
    }

    public static void ShowSpeedWheelFlyout(
        Control anchor,
        string title,
        (float Mult, string Label)[] options,
        float currentMult,
        Color accent,
        Action<float> onSelect)
    {
        var flyout = new Flyout { Placement = PlacementMode.Bottom };
        var wrap = new WrapPanel
        {
            Orientation = Orientation.Horizontal,
            MaxWidth = 220,
            HorizontalAlignment = HorizontalAlignment.Center
        };
        foreach (var (mult, label) in options)
        {
            bool selected = Math.Abs(currentMult - mult) < 0.08f;
            var chip = new Border
            {
                Width = 60,
                Height = 32,
                Margin = new Thickness(4),
                CornerRadius = new CornerRadius(16),
                Cursor = new Cursor(StandardCursorType.Hand),
                Background = selected
                    ? new SolidColorBrush(Color.FromArgb(210, accent.R, accent.G, accent.B))
                    : new SolidColorBrush(Color.FromArgb(220, 21, 29, 46)),
                BorderBrush = new SolidColorBrush(selected ? accent : Color.FromArgb(120, accent.R, accent.G, accent.B)),
                BorderThickness = new Thickness(selected ? 1.8 : 1.1),
                Child = new TextBlock
                {
                    Text = label,
                    FontSize = 11.5,
                    FontWeight = FontWeight.Bold,
                    Foreground = selected ? Brushes.Black : Brushes.White,
                    HorizontalAlignment = HorizontalAlignment.Center,
                    VerticalAlignment = VerticalAlignment.Center
                }
            };
            chip.PointerPressed += (_, e) =>
            {
                e.Handled = true;
                flyout.Hide();
                onSelect(mult);
            };
            wrap.Children.Add(chip);
        }

        var panel = new StackPanel
        {
            Spacing = 6,
            Children =
            {
                new TextBlock
                {
                    Text = title,
                    FontSize = 11,
                    FontWeight = FontWeight.Bold,
                    Foreground = new SolidColorBrush(accent),
                    HorizontalAlignment = HorizontalAlignment.Center
                },
                wrap
            }
        };
        flyout.Content = new Border
        {
            Padding = new Thickness(10),
            CornerRadius = new CornerRadius(14),
            Background = new SolidColorBrush(Color.FromArgb(245, 11, 16, 30)),
            BorderBrush = new SolidColorBrush(accent),
            BorderThickness = new Thickness(1.4),
            Child = panel
        };
        flyout.ShowAt(anchor);
    }
}
