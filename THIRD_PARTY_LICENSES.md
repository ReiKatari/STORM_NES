# Third-Party Licenses & Open-Source Attributions

This project (version **1.4.26**) incorporates open-source emulation cores, libraries, and hardware bezel artwork distributed under permissive and copyleft OSI-approved licenses (**GPL-3.0**, **GPL-2.0**, **MPL-2.0**, **MIT**, **Apache-2.0**, **zlib**, and **0BSD**).

---

## Monetization & Freedom Disclosure

This application is 100% free and open-source software on both Android and Windows:

- NO paid tiers or pro versions
- NO in-app purchases (IAP)
- NO subscriptions
- NO advertisements or ad SDKs
- NO proprietary or non-commercial emulation cores

---

## 1. Native Emulation Cores & C/C++ Libraries (`core/third_party/`)

| Component | License | Copyright Holder | Upstream Repository |
| --- | --- | --- | --- |
| **FCEUmm (libretro-fceumm)** | **GPL-2.0** | Xodnizel, FCEUX & libretro contributors | https://github.com/libretro/libretro-fceumm |
| **Nestopia UE (libretro-nestopia)** | **GPL-2.0** | Martin Freij, R. Danbrook & libretro contributors | https://github.com/libretro/nestopia |
| **libretro-common** | **MIT** | The RetroArch / libretro team | https://github.com/libretro/libretro-common |
| **rcheevos** (12.5.0) | **MIT** | RetroAchievements.org (Jamiras & contributors) | https://github.com/RetroAchievements/rcheevos |
| **librashader** (0.8+) | **MPL-2.0 / MIT** | Ronny Chan (SnowflakePowered) | https://github.com/SnowflakePowered/librashader |
| **Google Oboe** (1.11.2) | **Apache-2.0** | Google LLC | https://github.com/google/oboe |
| **AMD FidelityFX FSR (EASU / RCAS)** (1.0) | **MIT** | Advanced Micro Devices, Inc. | https://github.com/GPUOpen-Effects/FidelityFX-FSR |

### GPL-2.0 & MPL-2.0 Source Availability Notice

In compliance with **GPL-2.0** and **MPL-2.0 Section 3.2**:
- The complete source code of **FCEUmm**, **Nestopia UE**, and the native C/C++ wrapper (`core/src/`, `core/include/`, `core/CMakeLists.txt`) is included directly in this repository under [`core/third_party/fceumm`](core/third_party/fceumm) and [`core/third_party/nestopia`](core/third_party/nestopia).
- The MIT headers for **librashader** (`librashader.h`, `librashader_ld.h`) are vendored in [`core/third_party/librashader`](core/third_party/librashader), with upstream source hosted at https://github.com/SnowflakePowered/librashader.

---

## 2. Windows Desktop Dependencies (`windows/`)

| Component | Version | License | Copyright Holder | Upstream Repository |
| --- | --- | --- | --- | --- |
| **Avalonia UI** (`Avalonia`, `Avalonia.Desktop`, `Avalonia.Skia`, `Avalonia.Themes.Fluent`) | 12.x | **MIT** | AvaloniaUI OU & contributors | https://github.com/AvaloniaUI/Avalonia |
| **SkiaSharp** | 3.119.x | **MIT** | Mono / Microsoft Corporation | https://github.com/mono/SkiaSharp |
| **Windows Multimedia Audio (`winmm.dll`)** | Windows OS API | System API | Microsoft Corporation | Built-in OS P/Invoke (`WinMmAudioOutput.cs`) |

---

## 3. Android Application Dependencies (`app/build.gradle.kts` & `gradle/libs.versions.toml`)

| Component | Version | License | Copyright Holder | Upstream Repository |
| --- | --- | --- | --- | --- |
| **Jetpack Compose BOM** (`compose-foundation`, `compose-material`, `compose-material-icons`, `compose-ui`, `compose-ui-tooling`) | 2026.05.00 | **Apache-2.0** | Google LLC (AOSP) | https://github.com/androidx/androidx |
| **AndroidX Activity & Activity Compose** | 1.13.0 | **Apache-2.0** | Google LLC (AOSP) | https://github.com/androidx/androidx |
| **AndroidX AppCompat** | 1.7.1 | **Apache-2.0** | Google LLC (AOSP) | https://github.com/androidx/androidx |
| **AndroidX Core KTX** | 1.18.0 | **Apache-2.0** | Google LLC (AOSP) | https://github.com/androidx/androidx |
| **AndroidX DocumentFile** | 1.1.0 | **Apache-2.0** | Google LLC (AOSP) | https://github.com/androidx/androidx |
| **AndroidX Lifecycle ViewModel & Compose** | 2.10.0 | **Apache-2.0** | Google LLC (AOSP) | https://github.com/androidx/androidx |
| **AndroidX Preference KTX** | 1.2.1 | **Apache-2.0** | Google LLC (AOSP) | https://github.com/androidx/androidx |
| **AndroidX Core SplashScreen** | 1.2.0 | **Apache-2.0** | Google LLC (AOSP) | https://github.com/androidx/androidx |
| **Material Components for Android** | 1.13.0 | **Apache-2.0** | Google LLC | https://github.com/material-components/material-components-android |
| **Kotlin Coroutines Core** | 1.10.2 | **Apache-2.0** | JetBrains s.r.o. | https://github.com/Kotlin/kotlinx.coroutines |
| **Kotlinx Serialization JSON** | 1.11.0 | **Apache-2.0** | JetBrains s.r.o. | https://github.com/Kotlin/kotlinx.serialization |
| **Coil Compose** | 2.7.0 | **Apache-2.0** | Coil Contributors | https://github.com/coil-kt/coil |
| **OkHttp** | 5.3.2 | **Apache-2.0** | Square, Inc. | https://github.com/square/okhttp |
| **Apache Commons Compress** | 1.27.1 | **Apache-2.0** | The Apache Software Foundation | https://github.com/apache/commons-compress |
| **XZ for Java** | 1.11 | **0BSD (Public Domain)** | Lasse Collin | https://tukaani.org/xz/java.html |
| **Markwon** | 4.6.2 | **Apache-2.0** | Dimitry Ivanov | https://github.com/noties/Markwon |

---

## 4. Hardware Bezel Artwork & Shader Frame Assets (`app/src/main/assets/bezels/`)

| Component | License | Copyright Holder | Upstream Repository |
| --- | --- | --- | --- |
| **Duimon-Mega-Bezel** | **GPL-3.0** | Duimon | https://github.com/Duimon/Duimon-Mega-Bezel |
| **HSM Mega Bezel** | **GPL-3.0** | HyperspaceMadness | https://github.com/HyperspaceMadness/Mega_Bezel |

---

## 5. Reference & Public Standards

- **RetroArch GLSL/SLANG Shaders** - Public community display shaders and CRT/LCD presets.
- **Libretro Thumbnails** (https://github.com/libretro-thumbnails) - Optional public boxart and title snapshot index (`Nintendo - Nintendo Entertainment System` and `Nintendo - Family Computer Disk System`).
- **Standard NES / Famicom / Vs. System / PlayChoice-10 Public PPU Palettes** - Public NTSC, Sony CXA2025AS, RGB 2C03/2C04, and Dendy composite color tables.
