# Multi-License Architecture & Core Separation - STORM NES

**Version:** 1.4.26
**Original Wrapper & UI License:** MPL-2.0 (Mozilla Public License Version 2.0)
**Bundled Emulation Cores:** GPL-2.0 (FCEUmm, Nestopia UE)

---

## 1. License Separation Notice

STORM NES is structured with explicit separation between original STORM TEAM application/wrapper code and third-party emulation cores:

1. **Original STORM TEAM Code (`app/`, `core/src/`, `core/include/`, `windows/`)**:
   - Android Jetpack Compose UI, Kotlin runtime bridges, native C++ JNI/audio/shader wrapper layers, and the Rust/WebView2 Windows desktop client are original works licensed under **MPL-2.0** (see [LICENSE](LICENSE)).
2. **Third-Party Emulation Cores (`core/third_party/`)**:
   - Upstream emulation cores remain governed by their respective upstream licenses listed below.
3. **Combined Binary Distributions**:
   - Combined binary distributions that link against the GPL-2.0 emulation cores honor GPL-2.0 terms as a whole, while original STORM NES wrapper, Kotlin/Compose UI, and Rust desktop host source files remain available under MPL-2.0.

---

## 2. Emulation Cores in This Repository

| Core / Engine | Upstream License | Source Directory | Upstream Repository |
| --- | --- | --- | --- |
| FCEUmm (`libretro-fceumm`) | **GPL-2.0** | `core/third_party/fceumm` | https://github.com/libretro/libretro-fceumm |
| Nestopia UE (`libretro-nestopia`) | **GPL-2.0** | `core/third_party/nestopia` | https://github.com/libretro/nestopia |

---

## 3. Additional Components & Assets

- Hardware bezel packs and RetroArch shader presets are documented in [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md).
- Complete source code for all copyleft and third-party cores is shipped intact under `core/third_party/`.
- STORM NES is 100% free software with zero advertisements, zero subscriptions, and zero telemetry.
