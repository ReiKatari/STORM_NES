// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System.Runtime.InteropServices;
using StormNes.Core.Native;

namespace StormNes.Core.Input;

public readonly record struct GamepadPollResult(
    uint ButtonMask,
    uint TurboMask,
    float LeftThumbX,
    float LeftThumbY,
    float RightThumbX,
    float RightThumbY,
    ushort RawButtons = 0,
    byte LeftTrigger = 0,
    byte RightTrigger = 0);

/// <summary>
/// NativeAOT-compatible XInput gamepad reader and force-feedback driver mapping Xbox / XInput
/// controller 0 to STORM NES button masks and cartridge rumble motors.
/// </summary>
public sealed unsafe class XInputGamepadService
{
    private const int Deadzone = 8000;

    private const ushort XINPUT_GAMEPAD_DPAD_UP = 0x0001;
    private const ushort XINPUT_GAMEPAD_DPAD_DOWN = 0x0002;
    private const ushort XINPUT_GAMEPAD_DPAD_LEFT = 0x0004;
    private const ushort XINPUT_GAMEPAD_DPAD_RIGHT = 0x0008;
    private const ushort XINPUT_GAMEPAD_START = 0x0010;
    private const ushort XINPUT_GAMEPAD_BACK = 0x0020;
    private const ushort XINPUT_GAMEPAD_LEFT_THUMB = 0x0040;
    private const ushort XINPUT_GAMEPAD_RIGHT_THUMB = 0x0080;
    private const ushort XINPUT_GAMEPAD_LEFT_SHOULDER = 0x0100;
    private const ushort XINPUT_GAMEPAD_RIGHT_SHOULDER = 0x0200;
    private const ushort XINPUT_GAMEPAD_A = 0x1000;
    private const ushort XINPUT_GAMEPAD_B = 0x2000;
    private const ushort XINPUT_GAMEPAD_X = 0x4000;
    private const ushort XINPUT_GAMEPAD_Y = 0x8000;

    [StructLayout(LayoutKind.Sequential)]
    private struct XINPUT_GAMEPAD
    {
        public ushort wButtons;
        public byte bLeftTrigger;
        public byte bRightTrigger;
        public short sThumbLX;
        public short sThumbLY;
        public short sThumbRX;
        public short sThumbRY;
    }

    [StructLayout(LayoutKind.Sequential)]
    private struct XINPUT_STATE
    {
        public uint dwPacketNumber;
        public XINPUT_GAMEPAD Gamepad;
    }

    [StructLayout(LayoutKind.Sequential)]
    private struct XINPUT_VIBRATION
    {
        public ushort wLeftMotorSpeed;
        public ushort wRightMotorSpeed;
    }

    private readonly delegate* unmanaged[Stdcall]<uint, XINPUT_STATE*, uint> _xInputGetState;
    private readonly delegate* unmanaged[Stdcall]<uint, XINPUT_VIBRATION*, uint> _xInputSetState;
    private ushort _lastMotor;

    public bool IsSupported => _xInputGetState != null;
    public bool IsConnected { get; private set; }
    public StormPlatform CurrentPlatform { get; set; } = StormPlatform.None;

    public XInputGamepadService()
    {
        if (!OperatingSystem.IsWindows()) return;

        nint lib = nint.Zero;
        if (!NativeLibrary.TryLoad("xinput1_4.dll", out lib) &&
            !NativeLibrary.TryLoad("xinput9_1_0.dll", out lib) &&
            !NativeLibrary.TryLoad("xinput1_3.dll", out lib))
        {
            return;
        }

        if (NativeLibrary.TryGetExport(lib, "XInputGetState", out nint getProc))
        {
            _xInputGetState = (delegate* unmanaged[Stdcall]<uint, XINPUT_STATE*, uint>)getProc;
        }

        if (NativeLibrary.TryGetExport(lib, "XInputSetState", out nint setProc))
        {
            _xInputSetState = (delegate* unmanaged[Stdcall]<uint, XINPUT_VIBRATION*, uint>)setProc;
        }
    }

    /// <summary>
    /// Returns true if the given XInput controller index (0..3) is currently connected.
    /// </summary>
    public bool IsPlayerConnected(int controllerIndex)
    {
        if (_xInputGetState == null || controllerIndex < 0 || controllerIndex > 3) return false;
        XINPUT_STATE state = default;
        return _xInputGetState((uint)controllerIndex, &state) == 0;
    }

    /// <summary>
    /// Reads XInput controller state for controller 0..3 including turbo buttons, custom deadzone, and both analog sticks.
    /// </summary>
    public GamepadPollResult PollFullState(int controllerIndex, bool xyAsTurbo, out bool isConnected, int deadzonePercent = 25)
    {
        if (_xInputGetState == null || controllerIndex < 0 || controllerIndex > 3)
        {
            isConnected = false;
            return default;
        }

        XINPUT_STATE state = default;
        if (_xInputGetState((uint)controllerIndex, &state) != 0)
        {
            isConnected = false;
            return default;
        }

        isConnected = true;
        int dz = Math.Clamp((int)Math.Round(Math.Clamp(deadzonePercent, 10, 70) / 100.0 * 32767.0), 1000, 28000);
        float lx = Math.Clamp(state.Gamepad.sThumbLX / 32767f, -1f, 1f);
        float ly = Math.Clamp(state.Gamepad.sThumbLY / 32767f, -1f, 1f);
        float rx = Math.Clamp(state.Gamepad.sThumbRX / 32767f, -1f, 1f);
        float ry = Math.Clamp(state.Gamepad.sThumbRY / 32767f, -1f, 1f);

        ushort b = state.Gamepad.wButtons;
        uint mask = 0;
        uint turboMask = 0;

        // Nintendo layout: Xbox B -> A, Xbox A -> B; X/Y -> Turbo A/B (or alt A/B if xyAsTurbo == false)
        if ((b & XINPUT_GAMEPAD_B) != 0) mask |= (uint)StormKeyMask.A;
        if ((b & XINPUT_GAMEPAD_A) != 0) mask |= (uint)StormKeyMask.B;
        if ((b & XINPUT_GAMEPAD_X) != 0)
        {
            if (xyAsTurbo) turboMask |= (uint)StormKeyMask.A;
            else mask |= (uint)StormKeyMask.A;
        }
        if ((b & XINPUT_GAMEPAD_Y) != 0)
        {
            if (xyAsTurbo) turboMask |= (uint)StormKeyMask.B;
            else mask |= (uint)StormKeyMask.B;
        }
        if ((b & XINPUT_GAMEPAD_BACK) != 0) mask |= (uint)StormKeyMask.Select;

        if ((b & XINPUT_GAMEPAD_DPAD_RIGHT) != 0 || state.Gamepad.sThumbLX > dz) mask |= (uint)StormKeyMask.Right;
        if ((b & XINPUT_GAMEPAD_DPAD_LEFT) != 0 || state.Gamepad.sThumbLX < -dz) mask |= (uint)StormKeyMask.Left;
        if ((b & XINPUT_GAMEPAD_DPAD_UP) != 0 || state.Gamepad.sThumbLY > dz) mask |= (uint)StormKeyMask.Up;
        if ((b & XINPUT_GAMEPAD_DPAD_DOWN) != 0 || state.Gamepad.sThumbLY < -dz) mask |= (uint)StormKeyMask.Down;

        if ((b & XINPUT_GAMEPAD_START) != 0) mask |= (uint)StormKeyMask.Start;
        if (CurrentPlatform == StormPlatform.Fds)
        {
            if ((b & XINPUT_GAMEPAD_RIGHT_SHOULDER) != 0 || state.Gamepad.bRightTrigger > 80) mask |= (uint)StormKeyMask.DiskFlip;
            if ((b & XINPUT_GAMEPAD_LEFT_SHOULDER) != 0 || state.Gamepad.bLeftTrigger > 80) mask |= (uint)StormKeyMask.DiskEject;
        }
        else if (CurrentPlatform == StormPlatform.Famicom)
        {
            if ((b & XINPUT_GAMEPAD_LEFT_SHOULDER) != 0 || state.Gamepad.bLeftTrigger > 80) mask |= (uint)StormKeyMask.Mic;
        }
        else if (CurrentPlatform is StormPlatform.VsSystem or StormPlatform.PlayChoice10)
        {
            if ((b & XINPUT_GAMEPAD_RIGHT_SHOULDER) != 0 || state.Gamepad.bRightTrigger > 80) mask |= (uint)StormKeyMask.Coin;
        }

        return new GamepadPollResult(
            mask, turboMask, lx, ly, rx, ry,
            b, state.Gamepad.bLeftTrigger, state.Gamepad.bRightTrigger);
    }

    /// <summary>
    /// Reads XInput player 0 full state including turbo buttons and both analog sticks.
    /// </summary>
    public GamepadPollResult PollFullState(bool xyAsTurbo)
    {
        var res = PollFullState(0, xyAsTurbo, out bool connected);
        IsConnected = connected;
        return res;
    }

    /// <summary>
    /// Reads XInput player 0 state and returns active-high STORM_KEY_* button bits.
    /// </summary>
    public uint PollButtonMask(out float thumbX, out float thumbY)
    {
        var full = PollFullState(xyAsTurbo: false);
        thumbX = full.LeftThumbX;
        thumbY = full.LeftThumbY;
        return full.ButtonMask;
    }

    public void SetRumble(float intensity0To1)
    {
        if (_xInputSetState == null) return;
        ushort motor = (ushort)Math.Clamp((int)(Math.Clamp(intensity0To1, 0f, 1f) * 65535f), 0, 65535);
        if (motor == _lastMotor) return;
        _lastMotor = motor;

        var vib = new XINPUT_VIBRATION
        {
            wLeftMotorSpeed = motor,
            wRightMotorSpeed = (ushort)(motor * 3 / 4)
        };
        _xInputSetState(0, &vib);
    }

    public void StopRumble() => SetRumble(0f);

    public string? DetectActiveToken(float stickThreshold = 0.55f, byte triggerThreshold = 110)
    {
        var gp = PollFullState(xyAsTurbo: false);
        if (!IsConnected) return null;
        if (gp.RightThumbX > stickThreshold) return "RS_RIGHT";
        if (gp.RightThumbX < -stickThreshold) return "RS_LEFT";
        if (gp.RightThumbY > stickThreshold) return "RS_UP";
        if (gp.RightThumbY < -stickThreshold) return "RS_DOWN";
        if (gp.LeftThumbX > stickThreshold) return "LS_RIGHT";
        if (gp.LeftThumbX < -stickThreshold) return "LS_LEFT";
        if (gp.LeftThumbY > stickThreshold) return "LS_UP";
        if (gp.LeftThumbY < -stickThreshold) return "LS_DOWN";
        if (gp.LeftTrigger >= triggerThreshold) return "LT";
        if (gp.RightTrigger >= triggerThreshold) return "RT";
        ushort b = gp.RawButtons;
        if ((b & XINPUT_GAMEPAD_LEFT_SHOULDER) != 0) return "LB";
        if ((b & XINPUT_GAMEPAD_RIGHT_SHOULDER) != 0) return "RB";
        if ((b & XINPUT_GAMEPAD_LEFT_THUMB) != 0) return "L3";
        if ((b & XINPUT_GAMEPAD_RIGHT_THUMB) != 0) return "R3";
        if ((b & XINPUT_GAMEPAD_BACK) != 0) return "BACK";
        if ((b & XINPUT_GAMEPAD_START) != 0) return "START";
        if ((b & XINPUT_GAMEPAD_A) != 0) return "A";
        if ((b & XINPUT_GAMEPAD_B) != 0) return "B";
        if ((b & XINPUT_GAMEPAD_X) != 0) return "X";
        if ((b & XINPUT_GAMEPAD_Y) != 0) return "Y";
        if ((b & XINPUT_GAMEPAD_DPAD_UP) != 0) return "DPAD_UP";
        if ((b & XINPUT_GAMEPAD_DPAD_DOWN) != 0) return "DPAD_DOWN";
        if ((b & XINPUT_GAMEPAD_DPAD_LEFT) != 0) return "DPAD_LEFT";
        if ((b & XINPUT_GAMEPAD_DPAD_RIGHT) != 0) return "DPAD_RIGHT";
        return null;
    }

    public static bool IsTokenActive(string? token, in GamepadPollResult gp, float stickThreshold = 0.45f, byte triggerThreshold = 110)
    {
        if (string.IsNullOrWhiteSpace(token)) return false;
        return token.Trim().ToUpperInvariant() switch
        {
            "RS_RIGHT" => gp.RightThumbX > stickThreshold,
            "RS_LEFT" => gp.RightThumbX < -stickThreshold,
            "RS_UP" => gp.RightThumbY > stickThreshold,
            "RS_DOWN" => gp.RightThumbY < -stickThreshold,
            "LS_RIGHT" => gp.LeftThumbX > stickThreshold,
            "LS_LEFT" => gp.LeftThumbX < -stickThreshold,
            "LS_UP" => gp.LeftThumbY > stickThreshold,
            "LS_DOWN" => gp.LeftThumbY < -stickThreshold,
            "LT" => gp.LeftTrigger >= triggerThreshold,
            "RT" => gp.RightTrigger >= triggerThreshold,
            "LB" => (gp.RawButtons & XINPUT_GAMEPAD_LEFT_SHOULDER) != 0,
            "RB" => (gp.RawButtons & XINPUT_GAMEPAD_RIGHT_SHOULDER) != 0,
            "L3" => (gp.RawButtons & XINPUT_GAMEPAD_LEFT_THUMB) != 0,
            "R3" => (gp.RawButtons & XINPUT_GAMEPAD_RIGHT_THUMB) != 0,
            "BACK" => (gp.RawButtons & XINPUT_GAMEPAD_BACK) != 0,
            "START" => (gp.RawButtons & XINPUT_GAMEPAD_START) != 0,
            "A" => (gp.RawButtons & XINPUT_GAMEPAD_A) != 0,
            "B" => (gp.RawButtons & XINPUT_GAMEPAD_B) != 0,
            "X" => (gp.RawButtons & XINPUT_GAMEPAD_X) != 0,
            "Y" => (gp.RawButtons & XINPUT_GAMEPAD_Y) != 0,
            "DPAD_UP" => (gp.RawButtons & XINPUT_GAMEPAD_DPAD_UP) != 0,
            "DPAD_DOWN" => (gp.RawButtons & XINPUT_GAMEPAD_DPAD_DOWN) != 0,
            "DPAD_LEFT" => (gp.RawButtons & XINPUT_GAMEPAD_DPAD_LEFT) != 0,
            "DPAD_RIGHT" => (gp.RawButtons & XINPUT_GAMEPAD_DPAD_RIGHT) != 0,
            _ => false,
        };
    }

    public static string FormatTokenLabel(string? token)
    {
        if (string.IsNullOrWhiteSpace(token)) return "-";
        return token.Trim().ToUpperInvariant() switch
        {
            "RS_RIGHT" => "RS ->",
            "RS_LEFT" => "RS <-",
            "RS_UP" => "RS ^",
            "RS_DOWN" => "RS v",
            "LS_RIGHT" => "LS ->",
            "LS_LEFT" => "LS <-",
            "LS_UP" => "LS ^",
            "LS_DOWN" => "LS v",
            "DPAD_UP" => "DPAD ^",
            "DPAD_DOWN" => "DPAD v",
            "DPAD_LEFT" => "DPAD <-",
            "DPAD_RIGHT" => "DPAD ->",
            var t => t,
        };
    }
}
