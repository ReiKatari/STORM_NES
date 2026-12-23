<p align="center"><img src="logo.png" width="220" alt="STORM NES Logo" /></p>
<h1 align="center">STORM NES</h1>

<img src="https://img.shields.io/badge/Platform-NES%20%7C%20Famicom%20%7C%20FDS%20%7C%20Dendy%20%7C%20Vs.%20%7C%20PC10-00E5FF?style=flat-square" alt="Platforms" />
<img src="https://img.shields.io/badge/Core-FCEUmm%20%7C%20Nestopia%20UE-3B82F6?style=flat-square" alt="Core" />
<img src="https://img.shields.io/badge/Android-API%2026%2B%20%7C%20Kotlin%20Compose-10B981?style=flat-square" alt="Android" />
<img src="https://img.shields.io/badge/Desktop-Windows%20x64%20%7C%20Avalonia%20.NET-6366F1?style=flat-square" alt="Desktop" />
<img src="https://img.shields.io/badge/Graphics-Vulkan%201.1%20%7C%20GLES%203.0%20%7C%20librashader-F59E0B?style=flat-square" alt="Graphics" />
<img src="https://img.shields.io/badge/License-MPL--2.0-8B5CF6?style=flat-square" alt="License MPL-2.0" />

> Бесплатный кроссплатформенный эмулятор NES, Famicom, Famicom Disk System, Dendy, Vs. System, PlayChoice-10 и NESmaker для Android и Windows x64 с ядрами FCEUmm и Nestopia UE.

**Версия:** `1.4.20` | **GitHub:** [ReiKatari/STORM_NES](https://github.com/ReiKatari/STORM_NES) | **Релизы:** [GitHub Releases](https://github.com/ReiKatari/STORM_NES/releases/tag/1.4.20) | **STORM GAMES WORLD:** [Страница каталога](https://stormgamesworld.ru/programs?repo=STORM_NEW) | **Конфиденциальность:** [PRIVACY_POLICY.md](PRIVACY_POLICY.md) | **Лицензии:** [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md)

## О проекте

**STORM NES** - бесплатный эмулятор с открытым исходным кодом (MPL-2.0, без рекламы, без платных подписок и без телеметрии) для семейства 8-битных систем **Nintendo Entertainment System (NES)**, **Family Computer (Famicom)**, **Famicom Disk System (FDS)**, **Steepler Dendy**, **Nintendo Vs. System**, **PlayChoice-10** и **NESmaker** на **Android 8.0+ (API 26+)** и **Windows 10/11 (x64)**.

Два проверенных нативных ядра (`FCEUmm` и `Nestopia UE`) работают внутри оптимизированной среды **STORM CORE** с ускорителем **STORM COMPILER** (`alignas(64)`, выбор SIMD AVX2/SSSE3/SSE2 через CPUID, ARM64 NEON `vmaxvq_u32` и быстрые неатомарные счетчики `FastMemCache`).

## Технологический стек

- **Языки и рантаймы**: C11, C++17, Kotlin, C# (.NET)
- **Ядра эмуляции**: FCEUmm (GPL-2.0), Nestopia UE (GPL-2.0), rcheevos (MIT)
- **Android UI**: Jetpack Compose, Material UI, Coil, AndroidX
- **Windows UI**: Avalonia UI, SkiaSharp
- **Графика и шейдеры**: Vulkan 1.1, OpenGL ES 3.0, librashader, AMD FidelityFX FSR 1.0
- **Звук**: Google Oboe (AAudio / OpenSL ES), двухступенчатая стереопанорама DSP
- **Оптимизации и сборка**: CMake, Ninja, MSVC x64, LLVM Clang, libadrenotools

## Поддерживаемые платформы и форматы

| Платформа | Форматы образов | BIOS / Примечания |
| --- | --- | --- |
| **NES / Famicom / Dendy / NESmaker** | `.nes`, `.unf`, `.unif`, `.zip`, `.7z` | Поддержка iNES/NES 2.0, Four Score 4P, светового пистолета Zapper |
| **Famicom Disk System (FDS)** | `.fds`, `.zip`, `.7z` | Переключение сторон диска A/B, опционально `disksys.rom` в `bios/` |
| **Nintendo Vs. System / PlayChoice-10** | `.nes`, `.zip` | Аркадные палитры и DIP-переключатели |

### Пакеты релиза `1.4.20`

| Платформа | Файл | Описание |
| --- | --- | --- |
| Android (arm64-v8a, armeabi-v7a, x86_64) | `STORM_NES_1.4.20.apk` | Подписанный установочный APK (Android 8.0+, API 26+) |
| Windows x64 (Установщик) | `STORM_NES_1.4.20_Setup.exe` | Подписанный установщик Windows 10/11 (x64) |
| Windows x64 (Portable) | `STORM_NES_1.4.20_Windows.zip` | Портативный архив с нативным ядром DLL |

## Ключевые возможности

- **Два ядра и STORM COMPILER:** мгновенное переключение между `FCEUmm` и `Nestopia UE`, SIMD-ускорение с runtime-выбором CPUID на x86_64 и NEON на ARM64, оптимизированные флаги компоновщика Release (`/Gy`, `/OPT:REF`, `/OPT:ICF`, `--gc-sections`, выравнивание 16 КБ на Android).
- **Графика, драйверы и скины:** Vulkan 1.1 / GLES 3.0, шейдеры RetroArch `.slang`/`.slangp`, калибровка ТВ, 70 аутентичных 3D-скинов, безели и поддержка пользовательских драйверов Vulkan / Turnip (`libadrenotools`).
- **Звук:** низколатентный Oboe и двухступенчатая стереопанорама DSP с кэшированием коэффициентов по частоте дискретизации.
- **Игровой процесс:** быстрые сохранения и загрузка (слот 0, `F5`/`F8`), перемотка (Rewind), ускорение, читы, поиск по памяти RAM, RetroAchievements и мультиплеер до 4 игроков.
- **Единое хранилище на Android:** все пользовательские данные автоматически организуются в `/storage/emulated/0/STORM NES/` с 13 стандартными подпапками (`bios`, `saves`, `states`, `cheats`, `covers`, `screenshots`, `shaders`, `bezels`, `roms`, `logs`, `settings`, `drivers`, `cache`) и безопасным резервным режимом Scoped Storage.
- **Полная унификация интерфейса на 12 языках:** темные модальные диалоги, адаптивные панели `FlowRow` и `WrapPanel` без горизонтальной прокрутки списков, отсутствие сокращений и автоматические проверки геометрии оверлея на 6 разрешениях.
- **Интеграция с каталогом и обновлениями:** встроенный просмотр совместимых игр и переводов, автоматическая проверка свежих версий с зеркал GitHub и `stormgamesworld.ru`.

## Инструкция по использованию и горячие клавиши

### Быстрый старт (Android и Windows)

1. Установите `STORM_NES_1.4.20.apk` (Android 8.0+) или `STORM_NES_1.4.20_Setup.exe` / распакуйте `STORM_NES_1.4.20_Windows.zip` (Windows 10/11 x64).
2. При первом запуске на Android разрешите доступ к хранилищу, чтобы приложение создало каталог `/storage/emulated/0/STORM NES/` (при отказе автоматически используется защищенное хранилище приложения).
3. Укажите папку с играми `.nes`, `.fds`, `.unf`, `.zip` или `.7z` (либо поместите файлы в `/storage/emulated/0/STORM NES/roms/`).
4. Запустите игру из библиотеки, настройте шейдеры, 3D-скин или безел и используйте слоты быстрого сохранения.

### Горячие клавиши (Windows)

| Клавиша | Действие |
| --- | --- |
| `F1` | Меню паузы и настройки |
| `F5` | Быстрое сохранение (Quick Save, слот 0) |
| `F8` | Быстрая загрузка (Quick Load, слот 0) |
| `Tab` | Ускорение (Fast-Forward) |
| `Backspace` | Перемотка назад (Rewind) |
| `F11` | Полноэкранный режим |
| `Esc` | Закрытие диалогов и возврат в меню |

## Сборка из исходного кода

### Требования

- Android Studio / JDK 17, Android SDK (API 35+), Android NDK (r27+) и CMake 3.22+.
- Windows x64: Visual Studio 2022 Build Tools (MSVC x64), .NET 8/9 SDK, CMake 3.22+ и Ninja.

### Команды сборки

```powershell
# Android (щадящий фоновый режим Low-CPU)
.\gradlew.bat :app:assembleRelease --max-workers=2

# Windows x64 (нативное ядро + установщик, MSVC /MP2)
cmake -S core -B core/build_win -G Ninja -DCMAKE_BUILD_TYPE=Release
cmake --build core/build_win --parallel 4
powershell -ExecutionPolicy Bypass -File windows/Build_Installer.ps1
```

## Благодарности и открытые проекты (Credits)

- **FCEUmm (`libretro/libretro-fceumm`):** Xodnizel, команда FCEUX и участники libretro (https://github.com/libretro/libretro-fceumm, GPL-2.0).
- **Nestopia UE (`libretro/nestopia`):** Martin Freij, R. Danbrook и участники libretro (https://github.com/libretro/nestopia, GPL-2.0).
- **libretro-common:** сообщество RetroArch / libretro (https://github.com/libretro/libretro-common, MIT).
- **AMD FidelityFX FSR 1.0 (EASU / RCAS):** Advanced Micro Devices, Inc. (MIT).
- **Особая благодарность за тестирование:** `master1274` (4PDA - https://4pda.to/forum/index.php?showuser=5042804).
- **RetroAchievements (`rcheevos`):** Jamiras и участники сообщества RetroAchievements (https://github.com/RetroAchievements/rcheevos, MIT).
- **librashader:** Ronny Chan / SnowflakePowered (https://github.com/SnowflakePowered/librashader, MPL-2.0 / MIT) - многопроходной конвейер шейдеров RetroArch `.slang` / `.slangp`.
- **Google Oboe:** Google LLC (https://github.com/google/oboe, Apache-2.0) - низколатентный вывод звука AAudio / OpenSL ES на Android.
- **libadrenotools:** Billy Laws / bylaw и участники (https://github.com/bylaws/libadrenotools, BSD-2-Clause) - загрузка пользовательских драйверов Vulkan / Turnip на arm64-v8a.
- **WatermelonDS:** `SapphireRhodonite` и участники (дизайн-система интерфейса и вдохновение для эргономики Watermelon UI).
- **Avalonia UI и SkiaSharp:** Avalonia Team и Microsoft / Mono (MIT) - кроссплатформенный интерфейс и рендеринг Windows x64.
- **Jetpack Compose, AndroidX и Coil:** Google LLC и Coil Contributors (Apache-2.0) - декларативный UI Android и асинхронная загрузка обложек.
- **Libretro Thumbnails & slang-shaders:** сообщество libretro (MIT / GPL-3.0 / Public Domain) - обложки и шейдерные пресеты.

## Лицензия, конфиденциальность и информация о бесплатности

- **STORM NES** - это на **100% бесплатное приложение с открытым исходным кодом** под лицензией [MPL-2.0](LICENSE).
- В приложении **нет** рекламы, рекламных SDK, платных подписок, скрытых покупок и телеметрии.
- **Политика конфиденциальности:** [PRIVACY_POLICY.md](PRIVACY_POLICY.md)
- **Сторонние лицензии и исходный код компонентов:** [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md)
- **Официальная страница проекта:** [stormgamesworld.ru](https://stormgamesworld.ru/programs?repo=STORM_NEW)
