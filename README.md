<p align="center">
  <img src="logo.png" width="220" alt="STORM NES Logo" />
</p>

<h1 align="center">STORM NES</h1>

<p align="center">
  <strong>Cross-platform emulator for Nintendo Entertainment System, Nintendo Family Computer, Nintendo Famicom Disk System, Steepler Dendy, Nintendo Vs. System, Nintendo PlayChoice-10, and NESmaker on Android and Windows x64 (unified STORM CORE + 5-profile STORM COMPILER + Vulkan 1.0/1.1 + RetroArch shaders + 70 3D console skins + Four Score 4P / Zapper / FDS / Vs. DIP / PlayChoice-10 / 32-bit Netplay + Watermelon / AuroraFluid UI)</strong><br />
  Version <code>1.4.3</code> | Platforms: <code>Android (arm64-v8a, armeabi-v7a, x86_64)</code> and <code>Windows x64</code>
</p>

<p align="center">
  <a href="https://github.com/ReiKatari/STORM_NES">GitHub Repository</a> -
  <a href="https://github.com/ReiKatari/STORM_NES/releases/tag/1.4.3">STORM NES 1.4.3 Release</a> -
  <a href="https://stormgamesworld.ru/programs?repo=STORM_NEW">STORM GAMES WORLD Portal</a> -
  <a href="PRIVACY_POLICY.md">Privacy Policy</a> -
  <a href="THIRD_PARTY_LICENSES.md">Third-Party Licenses</a>
</p>

---

## Supported Platforms (7 Systems)

1. **Nintendo Entertainment System (NES)** - `.nes`, `.unif`, `.unf` (60.10 Hz NTSC / 50.01 Hz PAL, 8 PPU palettes, Four Score 4-player, Zapper lightgun)
2. **Nintendo Family Computer (Famicom)** - `.nes`, `.unif` (HVC-001 / AV Famicom, Controller II Microphone, expansion audio VRC6 / VRC7 / MMC5 / N163)
3. **Nintendo Famicom Disk System (FDS)** - `.fds` (Side A/B disk flip, eject/insert, auto-insert, expansion FM audio, optional `disksys.rom` BIOS)
4. **Steepler Dendy (Dendy)** - `.nes`, `.dendy` (authentic 50 Hz PAL-D Dendy timing and duty-cycle tuning)
5. **Nintendo Vs. System (Vs. System)** - `.nes` (VS Unisystem / DualSystem arcade PPU palettes, Coin 1 / Coin 2, Zapper support)
6. **Nintendo PlayChoice-10 (PlayChoice-10)** - `.nes` (PlayChoice-10 RGB PPU palette and arcade coin controls)
7. **NESmaker (NESmaker)** - `.nes` (modern homebrew mapper-30 / UNROM-512 support)

---

## Key Features (1.4.3)

- **Unified STORM CORE & 5-Profile STORM COMPILER:** Automatic hardware routing between high-speed low-latency mode (`Low-Latency`, `Balanced`, `Performance`, `Maximum`) and cycle-accurate execution (`Accuracy`) with live SRAM preservation, 6-channel APU mixer, sprite-limit removal, overclocking, and expansion audio mixers.
- **70 Unique 3D Console Skins (10+ per Platform) & Adaptive Bezels:** Authentic hardware chassis renders with `bezel_manifest.json` cutout precision and async decoding across Android and Windows.
- **Zero-Overlap Touch Overlays & Authentic Hardware Controllers:** `PlayfieldLayoutSolver` guarantees 0 px overlap between the active viewport and hotkeys/controls in portrait and landscape; authentic layouts for NES (horizontal B/A), Famicom (1P/2P Mic), FDS (multi-disk status), Steepler Dendy (2x2 B/A/TB/TA), Nintendo Vs. System (8-way arcade lever, Coin 1/2, Service, DIP switches), PlayChoice-10 (8-way lever, Channel Select, Enter, Reset), and Zapper offscreen reload.
- **Graphics & Audio Pipeline:** OpenGL ES 3 / Vulkan 1.0/1.1 renderer with `adrenotools`/`malisx2`, persistent shader & pipeline caches, real 6-mode CRT/NTSC color correction, full-resolution RCAS & AMD FidelityFX FSR 3.1 (6 tiers 0..5, Super Quality 80%), Choreographer VSync + ADPF + big-core pinning, WSOLA pitch-preserving fast-forward audio, and clean rewind audio flush (`E242`).
- **Multiplayer Netplay, RetroAchievements (`RC_CONSOLE_NES`), Cheats & RAM Search:** Real 32-bit frame input/state sync Netplay (Local, LAN, Internet, Local-over-Internet), 4-player physical gamepad routing, Hardcore/Softcore trophies, Rich Presence, Game Genie / Pro Action Replay cheats, 10 savestate slots with thumbnails, and live RAM finder.
- **100% Free & Open-Source (MPL-2.0 / GPL-2.0):** Zero ads, zero telemetry, zero subscriptions.

---

## Localization (12 Languages)

Full UI parity across Android and Windows in 12 languages:
`en`, `ru`, `es`, `fr`, `de`, `it`, `pt`, `id`, `ja`, `ko`, `zh`, `hi`.

---

## Credits & Third-Party Acknowledgements

- **Duimon-Mega-Bezel** (Duimon, **GPL-3.0**) - Official 4K console, broadcast monitor, CRT TV, and arcade cabinet bezel artwork: https://github.com/Duimon/Duimon-Mega-Bezel
- **HSM Mega Bezel** (HyperspaceMadness, **GPL-3.0**) - Mega Bezel CRT frame reflection and surround architecture: https://github.com/HyperspaceMadness/Mega_Bezel
- **FCEUmm** & **Nestopia UE** (**GPL-2.0**), **rcheevos** (**MIT**), **librashader** (**MPL-2.0 / MIT**), **Google Oboe** (**Apache-2.0**), **AMD FidelityFX FSR** (**MIT**) - See [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md) for full license attributions.
