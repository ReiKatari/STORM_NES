# STORM NES 1.3.0

## Русский (RU)
- **Единые оверлеи, 3D-анимации и 8-осевой аркадный рычаг:** обновлена анимация утапливания крестовины во всех эмуляторах, добавлен анимированный 8-осевой рычаг для аркадных платформ, горячие клавиши скрываются по умолчанию в аккуратную 2-рядную панель с быстрой заменой и переменой местами стика и крестовины.
- **Стабильный Vulkan 1.0 и поворот экрана:** устранен ложный откат Vulkan на OpenGL при повороте в ландшафтный режим и добавлены безопасные фоллбэки Vulkan 1.0 для старых устройств.
- **Ядро, производительность и исправления:** добавлен 8-осевой аркадный рычаг для Nintendo Vs. System и PlayChoice-10, полные английские названия аркадных игр и исправление Vulkan 1.0 при повороте в ландшафт.

## English (EN)
- **Unified Overlays, 3D Press Animations & 8-Way Arcade Lever:** upgraded inward-depress D-Pad animations across all emulators, added an animated 8-way arcade lever for arcade systems, and unified hotkeys into a hidden-by-default 2-row drawer with 1-tap D-Pad/Stick toggle and position swap.
- **Stable Vulkan 1.0 & Landscape Rotation:** eliminated false Vulkan-to-OpenGL fallbacks during landscape rotation and added safe Vulkan 1.0 fallbacks for older devices.
- **Core, Performance & Fixes:** added animated 8-way arcade lever for Nintendo Vs. System and PlayChoice-10, full English arcade titles, and fixed Vulkan 1.0 landscape rotation fallback.

## Español (ES)
- **STORM NES 1.3.0:** Animaciones unificadas de cruceta hundida, palanca arcade de 8 direcciones, panel desplegable de 2 filas para teclas rapidas con intercambio de cruceta y stick, correccion de Vulkan 1.0 en horizontal y mejoras de rendimiento y estabilidad.

## Français (FR)
- **STORM NES 1.3.0:** Animations unifiees de croix directionnelle, levier arcade 8 directions, tiroir de raccourcis sur 2 lignes masque par defaut avec permutation croix/stick, correctif Vulkan 1.0 en mode paysage et optimisations de performances.

## Deutsch (DE)
- **STORM NES 1.3.0:** Einheitliche 3D-Steuerkreuz-Animationen, animierter 8-Wege-Arcade-Hebel, standardmaessig ausgeblendete 2-zeilige Hotkey-Leiste mit D-Pad/Stick-Tausch, Vulkan-1.0-Querformat-Fix sowie Leistungs- und Stabilitaetsverbesserungen.

## Italiano (IT)
- **STORM NES 1.3.0:** Animazioni unificate del D-Pad, leva arcade a 8 direzioni, pannello tasti rapidi su 2 righe nascosto di default con scambio D-Pad/Stick, correzione Vulkan 1.0 in orizzontale e miglioramenti di prestazioni e stabilita.

## Português (PT-BR)
- **STORM NES 1.3.0:** Animacoes unificadas do D-Pad, alavanca arcade de 8 direcoes, painel recolhivel de atalhos em 2 linhas com troca de posicao D-Pad/Stick, correcao do Vulkan 1.0 no modo paisagem e melhorias de desempenho e estabilidade.

## Bahasa Indonesia (ID)
- **STORM NES 1.3.0:** Animasi D-Pad terpadu, tuas arkade 8 arah, panel tombol pintas 2 baris tersembunyi secara default dengan penukaran posisi D-Pad/Stick, perbaikan Vulkan 1.0 mode lanskap, serta peningkatan performa dan stabilitas.

## 日本語 (JA)
- **STORM NES 1.3.0:** 全エミュレータ共通の十字キー押し込みアニメーション、8方向アーケードレバー、標準非表示の2段ホットキーパネル(十字キー/スティック切替・位置入替対応)、横画面Vulkan 1.0修正、パフォーマンスと安定性の向上を実施しました。

## 한국어 (KO)
- **STORM NES 1.3.0:** 통합 십자키 눌림 애니메이션, 8방향 아케이드 레버, 기본 숨김 2줄 단축키 패널(십자키/스틱 전환 및 위치 교환 지원), 가로 화면 Vulkan 1.0 수정 및 성능/안정성 개선을 적용했습니다.

## 简体中文 (ZH-Hans)
- **STORM NES 1.3.0:** 统一十字键下沉按压动画与8方向街机摇杆，新增默认隐藏的双行快捷键抽屉(支持十字键与摇杆切换及位置互换)，修复横屏 Vulkan 1.0 回退问题并全面优化核心性能与稳定性。

## हिन्दी (HI)
- **STORM NES 1.3.0:** एकीकृत D-Pad एनिमेशन, 8-दिशा आर्केड लीवर, डिफॉल्ट रूप से छिपा हुआ 2-पंक्ति हॉटकी पैनल (D-Pad/स्टिक स्विच और स्थान अदला-बदली सहित), लैंडस्केप Vulkan 1.0 सुधार तथा प्रदर्शन और स्थिरता अनुकूलन शामिल हैं।

---

# STORM NES 1.2.0

## Русский (RU)
- **Vulkan 1.0 и поддержка драйвера MaliSX2 0.7.0:** снижено минимальное требование Vulkan с 1.1 до 1.0 для старых устройств и внедрена полная поддержка драйвера `bmdhacks/malisx2` 0.7.0 (включая GPU Mali 5-го поколения и Android 9+).
- **Гибкая настройка управления и оверлеев:** расширены настройки оверлея (иконки, цветовые акценты, стили стиков и кнопок) и исправлено срабатывание анимации левого стика при нажатии на крестовину.
- **Оптимизация и исправления платформы:** исправлено автоизвлечение BIOS `disksys.rom` для Famicom Disk System на обновленных установках, переработан портретный безел и 3D-скин без перекрытия экрана и оверлея, добавлено автообнаружение Vs. System и PlayChoice-10.

## English (EN)
- **Vulkan 1.0 & MaliSX2 0.7.0 Driver Support:** lowered minimum Vulkan requirement from 1.1 to 1.0 for older devices and integrated full `bmdhacks/malisx2` 0.7.0 driver support (including 5th-gen Mali GPUs and Android 9+).
- **Flexible Controls & Overlay Customization:** expanded touch overlay customization (icons, accent colors, stick and button styles) and fixed D-Pad presses triggering left stick animation.
- **Platform Optimizations & Fixes:** fixed automatic Famicom Disk System `disksys.rom` BIOS seeding on upgraded installs, reworked portrait bezel and 3D skin without screen or overlay overlap, and expanded Vs. System and PlayChoice-10 auto-discovery.

## Español (ES)
- **STORM NES 1.2.0:** Soporte completo de Vulkan 1.0 y controlador `bmdhacks/malisx2` 0.7.0, personalizacion flexible de controles y superposiciones, ademas de mejoras de rendimiento y estabilidad de plataforma.

## Français (FR)
- **STORM NES 1.2.0:** Prise en charge de Vulkan 1.0 et du pilote `bmdhacks/malisx2` 0.7.0, personnalisation avancee des commandes tactiles, ainsi que des optimisations de performances et correctifs de plateforme.

## Deutsch (DE)
- **STORM NES 1.2.0:** Volle Vulkan-1.0-Unterstuetzung und `bmdhacks/malisx2` 0.7.0 Treiberintegration, flexible Overlay- und Steuerungsanpassung sowie Plattform-Optimierungen und Fehlerbehebungen.

## Italiano (IT)
- **STORM NES 1.2.0:** Supporto completo Vulkan 1.0 e driver `bmdhacks/malisx2` 0.7.0, personalizzazione avanzata dei controlli e degli overlay, insieme a miglioramenti di prestazioni e stabilita.

## Português (PT-BR)
- **STORM NES 1.2.0:** Suporte a Vulkan 1.0 e driver `bmdhacks/malisx2` 0.7.0, personalizacao flexivel de controles e overlays, alem de otimizacoes de desempenho e correcoes de plataforma.

## Bahasa Indonesia (ID)
- **STORM NES 1.2.0:** Dukungan penuh Vulkan 1.0 dan driver `bmdhacks/malisx2` 0.7.0, kustomisasi kontrol dan overlay yang fleksibel, serta optimasi performa dan perbaikan platform.

## 日本語 (JA)
- **STORM NES 1.2.0:** Vulkan 1.0対応および `bmdhacks/malisx2` 0.7.0 ドライバー統合、柔軟なオーバーレイ・操作カスタマイズ、プラットフォーム最適化と不具合修正を実施しました。

## 한국어 (KO)
- **STORM NES 1.2.0:** Vulkan 1.0 지원 및 `bmdhacks/malisx2` 0.7.0 드라이버 통합, 유연한 오버레이 및 컨트롤 사용자 지정, 플랫폼 성능 최적화와 오류 수정을 적용했습니다.

## 简体中文 (ZH-Hans)
- **STORM NES 1.2.0:** 完整支持 Vulkan 1.0 与 `bmdhacks/malisx2` 0.7.0 驱动，新增灵活的触控覆盖层与按键定制，并进行平台性能优化与问题修复。

## हिन्दी (HI)
- **STORM NES 1.2.0:** Vulkan 1.0 और `bmdhacks/malisx2` 0.7.0 ड्राइवर समर्थन, लचीला कंट्रोल व ओवरले कस्टमाइजेशन, तथा प्लेटफॉर्म प्रदर्शन अनुकूलन और बग सुधार शामिल किए गए हैं।

---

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

# STORM NES 1.1.0

## Русский (RU)
- **Кристально четкое изображение без размытия и сдвига цвета:** по умолчанию включен режим пиксельной резкости, сохранение оригинальной цветопередачи во всех шейдерах/бэкендах и 100% заполнение экрана по высоте в горизонтальной ориентации с сохранением исходных пропорций.
- **Студийные рамки и защита от конфликтов:** добавлены высокодетализированные безелы (альбомный и портретный режимы в стиле Mega Bezel / Duimon) и автоматическая взаимная блокировка конфликтующих опций (3D-скины и рамки, шейдеры и встроенные фильтры, FSR 3.1, соотношение сторон).
- **AMD FSR 3.1 (6 профилей):** добавлен полный 6-уровневый масштабатор AMD FSR 3.1 с режимом «Супер качество (80%)» по умолчанию.
- **STORM GAMES WORLD и платформы:** устранено дублирование карточек обновлений, добавлено мгновенное обновление статуса при установке, обновлении и удалении игр, возвращены полные названия платформ, связанные вкладки фильтров, а также встроенные BIOS-файлы и оптимизации STORM CORE / STORM COMPILER (AVX2/NEON + Lock-Free Triple Buffer).
- **Мультиплеер (4 режима):** полная поддержка локальной игры, локальной сети (LAN), игры через интернет по коду комнаты и режима «Локальный через интернет».

## English (EN)
- **Crisp Zero-Blur Video & Color Fidelity:** pixel-sharp default filtering, color-neutral swapchains/shaders, and full top-to-bottom height scaling in landscape while preserving original aspect ratio.
- **Studio Bezels & Setting Interlocks:** high-resolution landscape and portrait Mega Bezel / Duimon studio bezels plus automatic mutual exclusion for conflicting video/netplay options (including 3D Skin vs Bezel).
- **AMD FSR 3.1 (6 Tiers):** full 6-tier AMD FidelityFX FSR 3.1 pipeline defaulting to Super Quality (80%).
- **STORM GAMES WORLD, Platforms & Core Speed:** canonical update card deduplication, live install/update/delete status sync, full official platform names with linked tabs, embedded BIOS assets, and AVX2/NEON + lock-free Triple Buffer core optimizations.
- **4-Mode Multiplayer:** Local, LAN Discovery/TCP, Internet Room Code Relay, and Local-over-Internet tunneling.

## Español (ES)
- **STORM NES 1.1.0:** Video nitido sin desenfoque ni alteracion de color, altura completa en horizontal con proporcion original, biseles HD en vertical y horizontal, AMD FSR 3.1 (Super Quality 80%), bloqueo automatico de ajustes conflictivos, BIOS integrados, mejoras AVX2/NEON y multijugador Local, LAN, Internet y Local por Internet.

## Français (FR)
- **STORM NES 1.1.0:** Image nette sans flou ni derive de couleur, hauteur 100% en paysage avec ratio original, bordures HD portrait/paysage, AMD FSR 3.1 (Super Quality 80%), verrouillage mutuel des options conflictuelles, BIOS integres, optimisations AVX2/NEON et multijoueur Local, LAN, Internet et Local sur Internet.

## Deutsch (DE)
- **STORM NES 1.1.0:** Gestochen scharfes Bild ohne Unschaerfe oder Farbverschiebung, volle Hoehe im Querformat bei Original-Seitenverhaeltnis, HD-Bezels im Hoch- und Querformat, AMD FSR 3.1 (Super Quality 80%), automatische Konfliktsperre, integrierte BIOS-Dateien, AVX2/NEON-Optimierungen und Mehrspieler (Lokal, LAN, Internet, Lokal ueber Internet).

## Italiano (IT)
- **STORM NES 1.1.0:** Video nitido pixel-perfetto senza alterazioni di colore, schermo a tutta altezza in orizzontale con proporzioni originali, cornici HD verticali e orizzontali, AMD FSR 3.1 (Super Quality 80%), blocco automatico delle impostazioni in conflitto, BIOS integrati, ottimizzazioni AVX2/NEON e multigiocatore Locale, LAN, Internet e Locale via Internet.

## Português (PT-BR)
- **STORM NES 1.1.0:** Imagem nitida sem desfoque ou desvio de cor, altura total na horizontal mantendo proporcao original, molduras HD em retrato e paisagem, AMD FSR 3.1 (Super Quality 80%), bloqueio mutuo de opcoes conflitantes, BIOS embutidos, otimizacoes AVX2/NEON e multiplayer Local, LAN, Internet e Local pela Internet.

## Bahasa Indonesia (ID)
- **STORM NES 1.1.0:** Tampilan tajam tanpa blur atau pergeseran warna, tinggi layar penuh di lanskap dengan rasio asli, bezel HD potret & lanskap, AMD FSR 3.1 (Super Quality 80%), penguncian otomatis pengaturan bentrok, BIOS terintegrasi, optimasi AVX2/NEON, serta multipemain Lokal, LAN, Internet, dan Lokal via Internet.

## 日本語 (JA)
- **STORM NES 1.1.0:** 滲み・色ずれゼロの鮮明映像、横向きフルハイト表示 (元アスペクト比維持)、縦横高精細スタジオベゼル、AMD FSR 3.1 (Super Quality 80%)、競合設定の相互ロック、BIOS内蔵、AVX2/NEON最適化、ローカル・LAN・インターネット・インターネット経由ローカルマルチプレイに対応しました。

## 한국어 (KO)
- **STORM NES 1.1.0:** 흐림 및 색상 왜곡 없는 선명한 화질, 원본 비율 유지 가로 전체 높이, 가로/세로 고해상도 베젤, AMD FSR 3.1 (Super Quality 80%), 충돌 설정 상호 잠금, BIOS 내장, AVX2/NEON 최적화, 로컬/LAN/인터넷/인터넷 경유 로컬 멀티플레이를 지원합니다.

## 简体中文 (ZH-Hans)
- **STORM NES 1.1.0:** 清晰无模糊、无偏色画面输出，横屏全高保持原始比例，横竖屏高分辨率边框，AMD FSR 3.1（80% 超级质量），冲突设置自动互斥锁定，内置 BIOS，AVX2/NEON 性能优化，以及本地、局域网、互联网与互联网联机隧道多人模式。

## हिन्दी (HI)
- **STORM NES 1.1.0:** बिना धुंधलापन व रंग बदलाव के स्पष्ट वीडियो, मूल अनुपात में पूर्ण ऊंचाई लैंडस्केप, पोर्ट्रेट/लैंडस्केप HD बेज़ेल, AMD FSR 3.1 (Super Quality 80%), परस्पर विरोधी सेटिंग लॉक, एम्बेडेड BIOS, AVX2/NEON सुधार और लोकल, LAN, इंटरनेट व इंटरनेट-द्वारा-लोकल मल्टीप्लेयर।

---

# STORM NES 1.0.2

## Русский (RU)
- **Исправление видеопотока:** добавлен инкремент счётчика кадров в JNI (`pp_bump_frame_seq`), устранено зависание на сером/чёрном экране после первого кадра.
- **Оверлей геймпада:** добавлено плавное затухание виртуальных кнопок при подключении геймпада с сохранением горячих клавиш.

## English (EN)
- **Live Video Refresh Fix:** incremented frame sequence in JNI (`pp_bump_frame_seq`), eliminating frozen grey/black screen after frame 1.
- **Smooth Gamepad Overlay:** added smooth fade transition when hiding touch controls with physical gamepads while preserving hotkeys.

## Español (ES)
- **STORM NES 1.0.2:** Actualizacion de estabilidad, ocultacion suave de controles con gamepad y escalado de resolucion real.

## Français (FR)
- **STORM NES 1.0.2:** Mise a jour de stabilite, masquage fluide de l'overlay avec manette et mise a l'echelle de resolution.

## Deutsch (DE)
- **STORM NES 1.0.2:** Stabilitaetsupdate mit sanftem Controller-Overlay-Fade und echter Aufloesungsskalierung.

## Italiano (IT)
- **STORM NES 1.0.2:** Aggiornamento stabilita con dissolvenza fluida dell'overlay con gamepad e scaling reale della risoluzione.

## Português (PT)
- **STORM NES 1.0.2:** Atualizacao de estabilidade com ocultacao suave do overlay com controle e escala de resolucao real.

## Bahasa Indonesia (ID)
- **STORM NES 1.0.2:** Pembaruan stabilitas dengan transisi sembunyi kontrol halus saat gamepad terhubung dan skala resolusi penuh.

## 日本語 (JA)
- **STORM NES 1.0.2:** 映像描画の安定化、ゲームパッド接続時のオーバーレイ滑らかフェード、解像度スケーリング動作を改善しました。

## 한국어 (KO)
- **STORM NES 1.0.2:** 영상 갱신 안정화, 게임패드 연결 시 오버레이 부드러운 페이드 및 해상도 스케일링 동작을 개선했습니다.

## 简体中文 (ZH)
- **STORM NES 1.0.2:** 修复画面刷新与渲染问题，新增手柄连接平滑淡出并完善全平台分辨率缩放功能。

## हिन्दी (HI)
- **STORM NES 1.0.2:** वीडियो रेंडरिंग स्थिरता, गेमपैड कनेक्ट होने पर स्मूद ओवरले फेड और पूर्ण रिज़ॉल्यूशन स्केलिंग में सुधार।
# STORM NES 1.0.1

## Русский (RU)
- **Обложки STORM GAMES WORLD и полные названия платформ:** исправлены идентификаторы платформ (186..848), добавлено динамическое определение через /api/platforms и резервный поиск по локальному индексу Libretro для отображения всех обложек и полных названий систем.
- **Поворот экрана и управление:** устранено усечение Vulkan/GLES-вьюпорта при смене ориентации, ускорена отрисовка 3D-скинов и безелов в фоне и увеличены размеры кнопок и крестовины под палец.

## English (EN)
- **STORM GAMES WORLD Covers & Full Platform Names:** fixed canonical platform IDs (186..848), added dynamic /api/platforms resolution, bundled full Libretro boxart index fallbacks, and unified full platform names across filters.
- **Rotation Viewport & Controls:** fixed Vulkan/GLES viewport synchronization on orientation changes, moved 3D skin and bezel composition off the UI thread, and enlarged touch D-Pad/buttons in dp.

## Español (ES)
- **STORM NES 1.0.1:** Actualizacion de rendimiento, portadas de STORM GAMES WORLD, rotacion de pantalla, botones comodos y nombres completos de plataformas.

## Français (FR)
- **STORM NES 1.0.1:** Mise a jour des performances, jaquettes STORM GAMES WORLD, rotation de l'ecran, boutons tactiles agrandis et noms complets des plateformes.

## Deutsch (DE)
- **STORM NES 1.0.1:** Leistungsverbesserungen, STORM GAMES WORLD Cover, stabiler Bildschirm-Drehungs-Viewport, groessere Tasten und vollstaendige Plattformnamen.

## Italiano (IT)
- **STORM NES 1.0.1:** Miglioramenti delle prestazioni, copertine STORM GAMES WORLD, rotazione schermo stabile, tasti piu comodi e nomi completi delle piattaforme.

## Português (PT)
- **STORM NES 1.0.1:** Melhorias de desempenho, capas STORM GAMES WORLD, rotacao de tela estavel, botoes maiores e nomes completos das plataformas.

## Bahasa Indonesia (ID)
- **STORM NES 1.0.1:** Pembaruan performa, sampul STORM GAMES WORLD, rotasi layar stabil, ukuran tombol nyaman, dan nama platform lengkap.

## 日本語 (JA)
- **STORM NES 1.0.1:** パフォーマンス改善、STORM GAMES WORLDカバー表示修正、画面回転時のビューポート安定化、ボタンサイズ最適化、プラットフォーム正式名称統一。

## 한국어 (KO)
- **STORM NES 1.0.1:** 성능 최적화, STORM GAMES WORLD 커버 표시 수정, 화면 회전 뷰포트 안정화, 버튼 크기 개선 및 정식 플랫폼 명칭 적용.

## 简体中文 (ZH)
- **STORM NES 1.0.1:** 性能优化、STORM GAMES WORLD封面加载修复、横竖屏旋转视口同步修复、触控按键尺寸优化以及完整平台名称统一。

## हिन्दी (HI)
- **STORM NES 1.0.1:** प्रदर्शन सुधार, STORM GAMES WORLD कवर लोडिंग, स्क्रीन रोटेशन व्यूपोर्ट फिक्स, बड़े टच बटन और पूर्ण प्लेटफ़ॉर्म नाम।
# STORM NES 1.0.0

## Русский (RU)
- **Первый официальный релиз STORM NES 1.0.0 (Android и Windows x64):** единое нативное ядро STORM CORE с 5-профильным ускорителем STORM COMPILER (Low-Latency, Balanced, Performance, Maximum, Accuracy).
- **Все 7 платформ:** Nintendo Entertainment System, Nintendo Family Computer, Nintendo Famicom Disk System (переключение сторон диска A/B и извлечение), Steepler Dendy (50 Гц PAL-D), Nintendo Vs. System, Nintendo PlayChoice-10 и NESmaker.
- **70 уникальных 3D-скинов (по 10 на каждую платформу) и сенсорные оверлеи:** точные корпуса консолей и неперекрывающиеся раскладки управления для портретного и ландшафтного режимов с панелью быстрых действий, пистолетом Zapper и адаптером Four Score 4P.
- **Графика, звук и достижения:** Vulkan / OpenGL, шейдеры RetroArch, палитры PPU, WSOLA-ускорение звука без хрипов, читы Game Genie / PAR и RetroAchievements (Hardcore / Softcore) на 12 языках.

## English (EN)
- **Initial Release of STORM NES 1.0.0 (Android and Windows x64):** unified native STORM CORE with the 5-profile STORM COMPILER (Low-Latency, Balanced, Performance, Maximum, Accuracy).
- **All 7 Supported Platforms:** Nintendo Entertainment System, Nintendo Family Computer, Nintendo Famicom Disk System (Side A/B flip and eject), Steepler Dendy (50Hz PAL-D), Nintendo Vs. System, Nintendo PlayChoice-10, and NESmaker.
- **70 Unique 3D Console Skins (10 per Platform) & Adaptive Overlays:** authentic hardware chassis renders and non-overlapping portrait/landscape touch controls with unified hotkeys, Zapper lightgun, and Four Score 4-player support.
- **Graphics, Audio & Achievements:** Vulkan / OpenGL, RetroArch shaders, PPU palettes, smooth WSOLA fast-forward audio, Game Genie / PAR cheats, and full RetroAchievements across 12 languages.

## Español (ES)
- **Lanzamiento inicial de STORM NES 1.0.0 (Android y Windows x64):** nucleo nativo unificado STORM CORE con STORM COMPILER de 5 perfiles (Low-Latency, Balanced, Performance, Maximum, Accuracy).
- **Las 7 plataformas:** Nintendo Entertainment System, Nintendo Family Computer, Nintendo Famicom Disk System (cambio de cara A/B), Steepler Dendy (50Hz PAL-D), Nintendo Vs. System, Nintendo PlayChoice-10 y NESmaker.
- **70 skins 3D unicos (10 por plataforma) y controles tactiles:** carcasas clasicas y superposiciones verticales y horizontales sin solapamientos, pistola Zapper y adaptador Four Score 4P.
- **Graficos, audio y logros:** Vulkan / OpenGL, shaders RetroArch, paletas PPU, audio WSOLA fluido, trucos Game Genie / PAR y RetroAchievements en 12 idiomas.

## Français (FR)
- **Sortie initiale de STORM NES 1.0.0 (Android et Windows x64) :** moteur natif unifie STORM CORE avec STORM COMPILER a 5 profils (Low-Latency, Balanced, Performance, Maximum, Accuracy).
- **Les 7 plateformes :** Nintendo Entertainment System, Nintendo Family Computer, Nintendo Famicom Disk System (face A/B et ejection), Steepler Dendy (50 Hz PAL-D), Nintendo Vs. System, Nintendo PlayChoice-10 et NESmaker.
- **70 skins 3D uniques (10 par plateforme) et overlays :** boitiers authentiques et commandes tactiles portrait/paysage sans chevauchement avec pistolet Zapper et Four Score 4 joueurs.
- **Graphismes, audio et succes :** Vulkan / OpenGL, shaders RetroArch, palettes PPU, audio WSOLA fluide, codes Game Genie / PAR et RetroAchievements en 12 langues.

## Deutsch (DE)
- **Erste Veroffentlichung von STORM NES 1.0.0 (Android und Windows x64):** einheitlicher nativer STORM CORE mit 5-Profil STORM COMPILER (Low-Latency, Balanced, Performance, Maximum, Accuracy).
- **Alle 7 Plattformen:** Nintendo Entertainment System, Nintendo Family Computer, Nintendo Famicom Disk System (Seite A/B), Steepler Dendy (50Hz PAL-D), Nintendo Vs. System, Nintendo PlayChoice-10 und NESmaker.
- **70 einzigartige 3D-Konsolen-Skins (10 pro Plattform) & Overlays:** detailgetreue Gehause und uberlappungsfreie Touch-Layouts im Hoch- und Querformat mit Zapper und Four Score 4P.
- **Grafik, Audio & Erfolge:** Vulkan / OpenGL, RetroArch-Shader, PPU-Paletten, weiches WSOLA-Audio, Game Genie / PAR Cheats und RetroAchievements in 12 Sprachen.

## Italiano (IT)
- **Rilascio iniziale di STORM NES 1.0.0 (Android e Windows x64):** core nativo unificato STORM CORE con STORM COMPILER a 5 profili (Low-Latency, Balanced, Performance, Maximum, Accuracy).
- **Tutte e 7 le piattaforme:** Nintendo Entertainment System, Nintendo Family Computer, Nintendo Famicom Disk System (cambio lato A/B), Steepler Dendy (50Hz PAL-D), Nintendo Vs. System, Nintendo PlayChoice-10 e NESmaker.
- **70 skin 3D uniche (10 per piattaforma) e overlay:** scocche autentiche e controlli touch senza sovrapposizioni in verticale e orizzontale con pistola Zapper e Four Score 4P.
- **Grafica, audio e trofei:** Vulkan / OpenGL, shader RetroArch, palette PPU, audio WSOLA fluido, trucchi Game Genie / PAR e RetroAchievements in 12 lingue.

## Português (PT)
- **Lancamento inicial do STORM NES 1.0.0 (Android e Windows x64):** nucleo nativo unificado STORM CORE com STORM COMPILER de 5 perfis (Low-Latency, Balanced, Performance, Maximum, Accuracy).
- **Todas as 7 plataformas:** Nintendo Entertainment System, Nintendo Family Computer, Nintendo Famicom Disk System (troca lado A/B), Steepler Dendy (50Hz PAL-D), Nintendo Vs. System, Nintendo PlayChoice-10 e NESmaker.
- **70 skins 3D unicas (10 por plataforma) e controles:** visuais autenticos e sobreposicoes sem sobreposicao em retrato e paisagem com pistola Zapper e Four Score 4 jogadores.
- **Graficos, audio e conquistas:** Vulkan / OpenGL, shaders RetroArch, paletas PPU, audio WSOLA suave, cheats Game Genie / PAR e RetroAchievements em 12 idiomas.

## Bahasa Indonesia (ID)
- **Rilis awal STORM NES 1.0.0 (Android dan Windows x64):** inti native terpadu STORM CORE dengan 5 profil STORM COMPILER (Low-Latency, Balanced, Performance, Maximum, Accuracy).
- **Semua 7 Platform:** Nintendo Entertainment System, Nintendo Family Computer, Nintendo Famicom Disk System (balik sisi A/B), Steepler Dendy (50Hz PAL-D), Nintendo Vs. System, Nintendo PlayChoice-10, dan NESmaker.
- **70 Skin 3D Unik (10 per Platform) & Overlay Adaptif:** desain konsol autentik dan kontrol sentuh tanpa tumpang tindih di mode potret dan lanskap dengan dukungan Zapper dan Four Score 4P.
- **Grafis, Audio & Pencapaian:** Vulkan / OpenGL, shader RetroArch, palet PPU, audio WSOLA halus, cheat Game Genie / PAR, dan RetroAchievements dalam 12 bahasa.

## 日本語 (JA)
- **STORM NES 1.0.0 初回リリース (Android / Windows x64):** 5プロファイル対応 STORM COMPILER (Low-Latency / Balanced / Performance / Maximum / Accuracy) 搭載の統合 STORM CORE を実装しました。
- **全7プラットフォーム対応:** Nintendo Entertainment System、ファミリーコンピュータ、ディスクシステム (A/B面切替・イジェクト)、Steepler Dendy (50Hz PAL-D)、Nintendo Vs. System、PlayChoice-10、NESmaker。
- **70種類の3D本体スキン (各機種10種) と最適化オーバーレイ:** 縦・横画面でボタンが重ならない専用レイアウト、光線銃ザッパー、4人用 Four Score に対応しています。
- **映像・音声・実績:** Vulkan / OpenGL、RetroArch シェーダー、PPU パレット、滑らかな WSOLA 早送り音声、Game Genie / PAR チート、RetroAchievements を12言語でサポート。

## 한국어 (KO)
- **STORM NES 1.0.0 첫 정식 출시 (Android 및 Windows x64):** 5단계 STORM COMPILER (Low-Latency, Balanced, Performance, Maximum, Accuracy)를 탑재한 통합 STORM CORE.
- **7개 플랫폼 완벽 지원:** Nintendo Entertainment System, 패미컴, 패미컴 디스크 시스템 (A/B면 전환), Steepler Dendy (50Hz PAL-D), Nintendo Vs. System, PlayChoice-10, NESmaker.
- **70종 고유 3D 콘솔 스킨 (플랫폼당 10종) 및 오버레이:** 가로/세로 화면에서 겹침 없는 터치 배치, 재퍼 광선총, 4인용 Four Score 지원.
- **그래픽, 사운드 및 도전과제:** Vulkan / OpenGL, RetroArch 셰이더, PPU 팔레트, 부드러운 WSOLA 배속 오디오, Game Genie / PAR 치트, 12개 언어 RetroAchievements 지원.

## 简体中文 (ZH)
- **STORM NES 1.0.0 正式发布 (Android 与 Windows x64):** 搭载统一原生 STORM CORE 及 5 档 STORM COMPILER (Low-Latency、Balanced、Performance、Maximum、Accuracy)。
- **完整支持 7 大平台:** Nintendo Entertainment System、Family Computer、FDS 磁碟机 (A/B 面翻转与弹出)、Steepler Dendy (50Hz PAL-D)、Vs. System、PlayChoice-10 以及 NESmaker。
- **70 款独立 3D 机身皮肤 (每平台 10 款) 与防遮挡触控布局:** 竖屏与横屏独立无重叠按键、光枪 Zapper 与 Four Score 四人模式支持。
- **画面、音频与成就:** Vulkan / OpenGL、RetroArch 着色器、PPU 调色板、平滑 WSOLA 快进音频、Game Genie / PAR 金手指以及支持 12 种语言的 RetroAchievements。

## हिन्दी (HI)
- **STORM NES 1.0.0 का पहला रिलीज़ (Android और Windows x64):** 5-प्रोफ़ाइल STORM COMPILER (Low-Latency, Balanced, Performance, Maximum, Accuracy) के साथ एकीकृत STORM CORE।
- **सभी 7 प्लेटफ़ॉर्म समर्थित:** Nintendo Entertainment System, Nintendo Family Computer, Nintendo Famicom Disk System (साइड A/B फ्लिप), Steepler Dendy (50Hz PAL-D), Vs. System, PlayChoice-10 और NESmaker।
- **70 अनोखे 3D कंसोल स्किन (प्रति प्लेटफ़ॉर्म 10) और ओवरले:** पोर्ट्रेट व लैंडस्केप में बिना ओवरलैप टच लेआउट, जैपर लाइटगन और Four Score 4-प्लेयर सपोर्ट।
- **ग्राफ़िक्स, ऑडियो और उपलब्धियाँ:** Vulkan / OpenGL, RetroArch शेडर, PPU पैलेट, स्मूथ WSOLA ऑडियो, Game Genie / PAR चीट्स और 12 भाषाओं में RetroAchievements।
