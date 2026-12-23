// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia.Controls;
using StormNes.Core.Localization;

namespace StormNes.UI.Common;

public static class StormTooltipHelper
{
    public const int DefaultShowDelayMs = 350;

    public static void SetTooltip(Control? control, string? text, PlacementMode placement = PlacementMode.Top)
    {
        if (control == null) return;
        if (string.IsNullOrWhiteSpace(text))
        {
            ToolTip.SetTip(control, null);
            return;
        }
        ToolTip.SetTip(control, text.Trim());
        ToolTip.SetShowDelay(control, DefaultShowDelayMs);
        ToolTip.SetPlacement(control, placement);
    }

    public static void SetLocTooltip(Control? control, string locKey, PlacementMode placement = PlacementMode.Top)
    {
        if (control == null || string.IsNullOrWhiteSpace(locKey)) return;
        SetTooltip(control, NesLoc.T(locKey), placement);
    }

    public static T WithTooltip<T>(this T control, string? text, PlacementMode placement = PlacementMode.Top) where T : Control
    {
        SetTooltip(control, text, placement);
        return control;
    }
}
