package com.stormnes.emulator.data

import com.stormnes.emulator.model.ConsoleSystem
import com.stormnes.emulator.model.CustomControlPos
import com.stormnes.emulator.model.DEFAULT_HOTKEY_ORDER
import com.stormnes.emulator.model.NesCoreConfig
import com.stormnes.emulator.model.OrientationControlsLayout
import com.stormnes.emulator.model.OverlayLayoutPreset
import com.stormnes.emulator.model.SystemOverlayProfile
import kotlinx.serialization.encodeToString
import ru.stormgames.nes.NativeCore

internal object NesOverlayConfigHelper {
    fun defaultSkinFor(system: ConsoleSystem): String = when (system) {
        ConsoleSystem.NES -> "nes_front_loader"
        ConsoleSystem.FAMICOM -> "fc_hvc001"
        ConsoleSystem.FDS -> "fds_red_twin"
        ConsoleSystem.DENDY -> "dendy_classic"
        ConsoleSystem.VS_SYSTEM -> "vs_red_tent"
        ConsoleSystem.PLAYCHOICE10 -> "pc10_arcade_cab"
        ConsoleSystem.NESMAKER -> "nesmaker_devkit"
    }

    fun defaultOverlayFor(system: ConsoleSystem): SystemOverlayProfile {
        val isArcade = system == ConsoleSystem.VS_SYSTEM || system == ConsoleSystem.PLAYCHOICE10
        val style = when (system) {
            ConsoleSystem.NES -> "nes_classic"
            ConsoleSystem.FAMICOM -> "famicom_crimson"
            ConsoleSystem.FDS -> "fds_ruby"
            ConsoleSystem.DENDY -> "dendy_retro"
            ConsoleSystem.VS_SYSTEM -> "arcade_red_tent"
            ConsoleSystem.PLAYCHOICE10 -> "arcade_neon_blue"
            ConsoleSystem.NESMAKER -> "matrix"
        }
        val showPlat = system == ConsoleSystem.FAMICOM ||
            system == ConsoleSystem.FDS ||
            isArcade
        return SystemOverlayProfile(
            layoutVersion = 13,
            buttonStyle = style,
            shaderOverlay = NativeCore.FILTER_NEAREST,
            hotkeyDisplayMode = "docked",
            hotkeyPlacement = "pinned_bar",
            hotkeyOrder = DEFAULT_HOTKEY_ORDER,
            hotkeyScale = 1.0f,
            dpadStyle = "sculpted",
            leftControlMode = if (isArcade) 1 else 0,
            useAnalogStick = isArcade,
            showTurboButtons = true,
            showPlatformActions = showPlat,
            portraitControls = OrientationControlsLayout.defaultPortrait(system),
            landscapeControls = OrientationControlsLayout.defaultLandscape(system),
        )
    }


    fun sanitizeCoreConfig(cfg: NesCoreConfig): NesCoreConfig {
        val allowedStrength = when {
            cfg.depth3dStrength <= 37 -> 25
            cfg.depth3dStrength <= 62 -> 50
            cfg.depth3dStrength <= 87 -> 75
            else -> 100
        }
        val cleanFfMult = when {
            !cfg.fastForwardMultiplier.isFinite() -> 3.0f
            cfg.fastForwardMultiplier <= 0f || cfg.fastForwardMultiplier >= 10f -> 16.0f
            else -> cfg.fastForwardMultiplier.coerceIn(1.5f, 8.0f)
        }
        val cleanRwMult = if (!cfg.rewindSpeedMultiplier.isFinite()) {
            1.0f
        } else {
            cfg.rewindSpeedMultiplier.coerceIn(0.5f, 4.0f)
        }
        return cfg.copy(
            masterVolume = if (cfg.masterVolume.isFinite()) cfg.masterVolume.coerceIn(0f, 2.0f) else 1.0f,
            fastForwardMultiplier = cleanFfMult,
            rewindSpeedMultiplier = cleanRwMult,
            fsrQualityMode = cfg.fsrQualityMode.coerceIn(0, 5),
            depth3dMode = cfg.depth3dMode.coerceIn(0, 3),
            depth3dStrength = allowedStrength,
            turboRateHz = cfg.turboRateHz.coerceIn(5, 30),
            audioLatencyMs = cfg.audioLatencyMs.coerceIn(6, 250),
            audioStereoPanorama = cfg.audioStereoPanorama.coerceIn(0, 12),
            expAudioVrc6 = cfg.expAudioVrc6.coerceIn(0, 100),
            expAudioVrc7 = cfg.expAudioVrc7.coerceIn(0, 100),
            expAudioFds = cfg.expAudioFds.coerceIn(0, 100),
            expAudioMmc5 = cfg.expAudioMmc5.coerceIn(0, 100),
            expAudioN163 = cfg.expAudioN163.coerceIn(0, 100),
            stormCompilerMode = if (cfg.enableStormCompiler) {
                cfg.stormCompilerMode.coerceIn(NativeCore.COMPILER_LOW_LATENCY, NativeCore.COMPILER_AUTO)
            } else {
                NativeCore.COMPILER_LOW_LATENCY
            },
            updateChannel = if (cfg.updateChannel.equals("beta", ignoreCase = true) || cfg.updateChannel.isBlank()) {
                "stable"
            } else {
                cfg.updateChannel
            },
            player1DeadzonePercent = cfg.player1DeadzonePercent.coerceIn(10, 70),
            player2DeadzonePercent = cfg.player2DeadzonePercent.coerceIn(10, 70),
        )
    }


    fun overlayPrefKey(system: ConsoleSystem): String =
        "nes_overlay_profile_v1_${system.name.lowercase()}"

    fun normalizeOverlayProfile(
        system: ConsoleSystem,
        raw: SystemOverlayProfile,
        prev: SystemOverlayProfile? = null,
    ): SystemOverlayProfile {
        val placement = when {
            prev != null && !raw.hotkeyPlacement.equals(prev.hotkeyPlacement, ignoreCase = true) ->
                raw.hotkeyPlacement.lowercase()
            prev != null && !raw.hotkeyDisplayMode.equals(prev.hotkeyDisplayMode, ignoreCase = true) ->
                if (raw.hotkeyDisplayMode.equals("floating", ignoreCase = true)) "floating" else "pinned_bar"
            else -> raw.effectiveHotkeyPlacement()
        }
        val normalizedPlacement = when (placement) {
            "floating" -> "floating"
            "minimal" -> "minimal"
            else -> "pinned_bar"
        }
        val syncedDisplayMode = if (normalizedPlacement == "floating") "floating" else "docked"
        val normalizedDpad = raw.effectiveDpadStyle(system)
        val rawLeftMode = when {
            prev != null && raw.leftControlMode != prev.leftControlMode -> raw.leftControlMode.coerceIn(0, 2)
            prev != null && raw.useAnalogStick != prev.useAnalogStick -> if (raw.useAnalogStick) 1 else 0
            else -> raw.effectiveLeftControlMode(system)
        }
        val normalizedLeftMode = if (system.isArcadeSystem && rawLeftMode == 0) 1 else rawLeftMode
        return raw.copy(
            layoutVersion = maxOf(raw.layoutVersion, 13),
            hotkeyPlacement = normalizedPlacement,
            hotkeyDisplayMode = syncedDisplayMode,
            hotkeyOrder = raw.normalizedHotkeyOrder(),
            hotkeyScale = raw.hotkeyScale.coerceIn(0.75f, 1.50f),
            dpadStyle = normalizedDpad,
            leftControlMode = normalizedLeftMode,
            useAnalogStick = system.isArcadeSystem || normalizedLeftMode != 0,
        )
    }

    fun loadOverlayProfile(system: ConsoleSystem): SystemOverlayProfile {
        val raw = NesPrefs.prefs.getString(overlayPrefKey(system), null)
        if (!raw.isNullOrBlank()) {
            val decoded = runCatching { NesPrefs.json.decodeFromString<SystemOverlayProfile>(raw) }.getOrNull()
            if (decoded != null) {
                var base = if (decoded.layoutVersion < 10) {
                    decoded.copy(
                        layoutVersion = 10,
                        portraitControls = OrientationControlsLayout.defaultPortrait(system),
                        landscapeControls = OrientationControlsLayout.defaultLandscape(system),
                    )
                } else {
                    decoded
                }
                if (base.layoutVersion < 13) {
                    base = base.copy(layoutVersion = 13, showTurboButtons = true)
                }
                val migrated = normalizeOverlayProfile(system, base)
                if (migrated != decoded) {
                    NesPrefs.prefs.edit().putString(overlayPrefKey(system), NesPrefs.json.encodeToString(migrated)).apply()
                }
                return migrated
            }
        }
        return defaultOverlayFor(system)
    }

}
