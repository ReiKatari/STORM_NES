# STORM NES 1.1.1

## Русский (RU)
- **STORM GAMES WORLD - фильтр «Все» по умолчанию:** вкладка «Все» закреплена первой и открывается по умолчанию в каталоге на Android и Windows.
- **Обложки игр без пропусков:** на Android добавлен резервный поиск через онлайн-индекс Libretro (GitHub Trees / jsDelivr / raw.githubusercontent / thumbnails.libretro.com) и обложки STORM GAMES WORLD для локальных ROM; на Windows сохраняется резервная загрузка обложки STORM GAMES WORLD даже при несовпадении региона в имени файла, а индекс `boxart_index` и BIOS-файлы корректно копируются в сборку.
- **Автоизвлечение BIOS на Windows:** при запуске `disksys.rom` и `NstDatabase.xml` автоматически копируются в рабочий каталог `bios` и привязываются к `BiosFdsPath`, если путь еще не задан.
- **Унификация интерфейса и брендинг:** компактный бейдж `RA` вместо длинной подписи на карточках и в инспекторе, унифицированные подписи `STORM LCD` и единые заголовки галереи шейдеров.

## English (EN)
- **STORM GAMES WORLD "All" Filter First & Default:** the "All" filter tab/chip is now first and selected by default when opening the catalog on Android and Windows.
- **Resilient Cover Art Loading:** Android now falls back to online Libretro thumbnails (GitHub Trees, jsDelivr, raw.githubusercontent, thumbnails.libretro.com) and STORM GAMES WORLD `coverUrl` for local ROMs; Windows retains SGW `CoverUrl` as a final fallback even when cover region tags conflict and bundles `boxart_index` and `bios` assets cleanly.
- **Windows BIOS Auto-Extraction:** bundled `disksys.rom` and `NstDatabase.xml` are automatically copied to the runtime `bios` directory on startup and auto-wired to `BiosFdsPath` when unset.
- **UI Unification:** compact `RA` badge across Android and Windows game cards/inspector, `STORM LCD` branding in shader descriptions, and unified shader gallery labels.

## Español (ES)
- **STORM NES 1.1.1:** Filtro "Todos" primero y predeterminado en STORM GAMES WORLD, carga de portadas reforzada con Libretro en linea y respaldo de STORM GAMES WORLD, extraccion automatica de BIOS FDS en Windows, insignia compacta `RA` y marca unificada `STORM LCD`.

## Français (FR)
- **STORM NES 1.1.1 :** Filtre "Tous" en premier et par defaut dans STORM GAMES WORLD, chargement des jaquettes renforce via Libretro en ligne et repli STORM GAMES WORLD, extraction automatique du BIOS FDS sous Windows, badge compact `RA` et libelle `STORM LCD` unifie.

## Deutsch (DE)
- **STORM NES 1.1.1:** Filter "Alle" in STORM GAMES WORLD als erster Standard-Tab, erweiterte Cover-Suche ueber Online-Libretro und STORM GAMES WORLD Fallback, automatische BIOS-Extraktion unter Windows, kompaktes `RA`-Abzeichen und einheitliche `STORM LCD`-Beschriftung.

## Italiano (IT)
- **STORM NES 1.1.1:** Filtro "Tutti" per primo e predefinito in STORM GAMES WORLD, recupero copertine potenziato con Libretro online e fallback STORM GAMES WORLD, estrazione automatica BIOS FDS su Windows, badge compatto `RA` e dicitura `STORM LCD` unificata.

## Português (PT-BR)
- **STORM NES 1.1.1:** Filtro "Todos" em primeiro e como padrao no STORM GAMES WORLD, carregamento de capas aprimorado com Libretro online e fallback STORM GAMES WORLD, extracao automatica de BIOS FDS no Windows, selo compacto `RA` e rotulo `STORM LCD` unificado.

## Bahasa Indonesia (ID)
- **STORM NES 1.1.1:** Filter "Semua" di urutan pertama dan aktif bawaan di STORM GAMES WORLD, pemuatan sampul diperkuat dengan indeks Libretro daring dan cadangan STORM GAMES WORLD, ekstraksi otomatis BIOS FDS di Windows, lencana ringkas `RA`, serta label `STORM LCD` terpadu.

## 日本語 (JA)
- **STORM NES 1.1.1:** STORM GAMES WORLDで「すべて」フィルターを先頭・初期選択に統一し、ローカルROM向けオンラインLibretroおよびSGWカバーフォールバック、Windows起動時のBIOS自動展開・設定、コンパクトな`RA`バッジと`STORM LCD`表記統一を実装しました。

## 한국어 (KO)
- **STORM NES 1.1.1:** STORM GAMES WORLD에서 "전체" 필터를 첫 번째 기본 탭으로 배치하고, 온라인 Libretro 및 SGW 커버 폴백 강화, Windows 시작 시 BIOS 자동 복사 및 경로 연결, 간결한 `RA` 배지, `STORM LCD` 표기 통일을 적용했습니다.

## 简体中文 (ZH-Hans)
- **STORM NES 1.1.1:** 将 STORM GAMES WORLD 的“全部”筛选设为首位并默认选中，增强在线 Libretro 与 SGW 封面兜底加载，修复 Windows 启动时 BIOS 自动解压与路径绑定，统一紧凑 `RA` 徽章与 `STORM LCD` 标识。

## हिन्दी (HI)
- **STORM NES 1.1.1:** STORM GAMES WORLD में "सभी" फ़िल्टर को पहले और डिफ़ॉल्ट रूप में सेट किया गया, ऑनलाइन Libretro व SGW कवर फ़ॉलबैक जोड़ा गया, Windows पर BIOS ऑटो-एक्सट्रैक्शन व पथ वायरिंग ठीक की गई, और कॉम्पैक्ट `RA` बैज व `STORM LCD` नाम एकीकृत किए गए।

---
