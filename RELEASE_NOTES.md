# STORM NES 1.4.3

## Русский (RU)
- **Иконки платформ в STORM GAMES WORLD (Android и Windows):** добавлены фирменные иконки платформ для всех 7 систем (NES, Famicom, FDS, Dendy, Vs. System, PlayChoice-10, NESmaker) и вкладки переводов в фильтрах каталога STORM GAMES WORLD.
- **Безопасное удаление игр с подтверждением:** добавлен пункт удаления игры в контекстное меню (долгое нажатие, кнопка меню и правый клик на Windows) с диалогом подтверждения, проверкой прав записи SAF и защитой облачных записей SGW от удаления.
- **Полная поддержка MicroSD и USB OTG:** исправлено обнаружение накопителей без UUID, добавлено динамическое обновление подключенных томов, сохранение прав чтения и записи SAF, сохранение библиотеки при отключении съемного носителя и безопасное сканирование корней дисков на Windows (`IgnoreInaccessible`), при полном сохранении запуска через `nativeLoadRomFd`.
- **Прямой запуск игр из STORM GAMES WORLD:** добавлена опциональная настройка показа игр каталога в главной библиотеке с мгновенным запуском через временный LRU-кэш `sgw_stream_cache` без ручной загрузки в папку ROM.

## English (EN)
- **Platform Icons in STORM GAMES WORLD (Android & Windows):** added bespoke platform icons across all 7 systems (NES, Famicom, FDS, Dendy, Vs. System, PlayChoice-10, NESmaker) and translations filters in the STORM GAMES WORLD catalog.
- **Safe Game Deletion with Confirmation:** added Delete Game to long-press, 3-dot, and Windows right-click context menus with confirmation modal, SAF write-permission checks, and read-only protection for cloud SGW entries.
- **100% MicroSD & USB OTG Storage Support:** fixed null-UUID removable volume detection, added dynamic hot-plug refresh, persistable SAF READ+WRITE grants, unreachable-folder library preservation, and safe Windows drive-root scanning (`IgnoreInaccessible`) while preserving `nativeLoadRomFd` launch.
- **Opt-In Direct Launch from STORM GAMES WORLD:** added a reactive Settings toggle to merge SGW catalog games into the main library and launch them via a temporary LRU `sgw_stream_cache` without manual download.

## Español (ES)
- **STORM NES 1.4.3:** Iconos de plataforma en STORM GAMES WORLD para los 7 sistemas NES/Famicom/FDS/Dendy/Vs./PlayChoice-10/NESmaker, eliminación segura de juegos con confirmación y protección para entradas en la nube, soporte completo de MicroSD y USB OTG con conservación de carpetas desconectadas y escaneo seguro en Windows, además de inicio directo opcional desde STORM GAMES WORLD mediante caché LRU temporal.

## Français (FR)
- **STORM NES 1.4.3:** Icônes de plateforme dans STORM GAMES WORLD pour les 7 systèmes NES/Famicom/FDS/Dendy/Vs./PlayChoice-10/NESmaker, suppression sécurisée des jeux avec confirmation et blocage des entrées cloud, prise en charge complète MicroSD et USB OTG avec préservation des dossiers déconnectés et analyse sécurisée sous Windows, ainsi que lancement direct optionnel depuis STORM GAMES WORLD via le cache LRU temporaire.

## Deutsch (DE)
- **STORM NES 1.4.3:** Plattformsymbole in STORM GAMES WORLD für alle 7 Systeme (NES, Famicom, FDS, Dendy, Vs. System, PlayChoice-10, NESmaker), sicheres Löschen von Spielen mit Bestätigung und Schreibschutz für Cloud-Einträge, vollständige MicroSD- und USB-OTG-Unterstützung mit Erhalt getrennter Ordner und sicherem Windows-Scan sowie optionaler Direktstart aus STORM GAMES WORLD über den temporären LRU-Cache.

## Italiano (IT)
- **STORM NES 1.4.3:** Icone delle piattaforme in STORM GAMES WORLD per tutti i 7 sistemi (NES, Famicom, FDS, Dendy, Vs. System, PlayChoice-10, NESmaker), eliminazione sicura dei giochi con conferma e protezione per i titoli cloud, supporto completo MicroSD e USB OTG con conservazione delle cartelle scollegate e scansione sicura su Windows, più avvio diretto opzionale da STORM GAMES WORLD tramite cache LRU temporanea.

## Português (PT-BR)
- **STORM NES 1.4.3:** Ícones de plataforma no STORM GAMES WORLD para todos os 7 sistemas (NES, Famicom, FDS, Dendy, Vs. System, PlayChoice-10, NESmaker), exclusão segura de jogos com confirmação e proteção para jogos na nuvem, suporte completo a MicroSD e USB OTG com preservação de pastas desconectadas e varredura segura no Windows, além de inicialização direta opcional pelo STORM GAMES WORLD via cache LRU temporário.

## Bahasa Indonesia (ID)
- **STORM NES 1.4.3:** Ikon platform di STORM GAMES WORLD untuk semua 7 sistem (NES, Famicom, FDS, Dendy, Vs. System, PlayChoice-10, NESmaker), penghapusan game aman dengan konfirmasi dan perlindungan entri cloud, dukungan penuh MicroSD dan USB OTG dengan pelestarian folder terputus serta pemindaian drive Windows yang aman, dan peluncuran langsung opsional dari STORM GAMES WORLD melalui cache LRU sementara.

## 日本語 (JA)
- **STORM NES 1.4.3:** STORM GAMES WORLD に全7機種 (NES、Famicom、FDS、Dendy、Vs. System、PlayChoice-10、NESmaker) の専用プラットフォームアイコンを追加。確認ダイアログとクラウド保護付きの安全なゲーム削除、UUID未設定ドライブ対応と切断フォルダ保持を含む MicroSD / USB OTG 完全対応、さらに一時 LRU キャッシュ経由で STORM GAMES WORLD から直接起動できる設定を追加しました。

## 한국어 (KO)
- **STORM NES 1.4.3:** STORM GAMES WORLD에 7개 플랫폼 아이콘을 추가하고, 확인 창과 클라우드 보호 기능이 포함된 안전한 게임 삭제, null-UUID 감지 및 분리된 폴더 보존을 포함한 MicroSD/USB OTG 완전 지원, 임시 LRU 캐시를 통한 STORM GAMES WORLD 바로 실행 옵션을 추가했습니다.

## 简体中文 (ZH-Hans)
- **STORM NES 1.4.3:** 为 STORM GAMES WORLD 全部 7 款 NES 家族平台添加专属图标；新增带确认弹窗与云端保护的安全删除游戏功能；完善 MicroSD 与 USB OTG 支持（兼容无 UUID 设备、动态刷新、保留离线文件夹及 Windows 根目录安全扫描）；新增 STORM GAMES WORLD 临时 LRU 缓存直启开关。

## हिन्दी (HI)
- **STORM NES 1.4.3:** STORM GAMES WORLD में सभी 7 NES परिवार प्लेटफ़ॉर्म के लिए विशेष आइकन जोड़े गए; पुष्टि संवाद और क्लाउड सुरक्षा के साथ सुरक्षित गेम हटाने की सुविधा; MicroSD और USB OTG का पूर्ण समर्थन (null-UUID, हॉट-प्लग रीफ़्रेश, ऑफ़लाइन फ़ोल्डर संरक्षण और सुरक्षित Windows स्कैन); तथा अस्थायी LRU कैश के माध्यम से STORM GAMES WORLD से सीधे लॉन्च करने का विकल्प जोड़ा गया।

---

# STORM NES 1.4.2

## Русский (RU)
- **Уникальные безели по платформам (Android и Windows):** добавлено приоритетное разрешение фирменных безелей для каждой из 7 систем (`nes`, `famicom`, `fds`, `dendy`, `vs_system`, `playchoice10`, `nesmaker`) в альбомной и портретной ориентациях с поддержкой вырезов из манифеста и плавным фоллбэком.
- **Полноэкранные диалоги безелей и оверлеев:** переработаны экраны выбора безелей и студии оверлеев на полный экран, выровнены ряды кнопок по единой высоте с переносом до 2 строк без обрезки текста, а заголовок и элементы управления безелями прокручиваются вместе с сеткой.
- **100% локализация значений настроек:** переведены названия портов расширения (Zapper, Arkanoid Vaus, Power Pad, Four Score), частоты регионов (NTSC/PAL/Dendy), 3D-скины, макеты оверлеев и стили кнопок на Android и Windows без сырых системных ключей.
- **Чистый интерфейс STORM CORE:** удалены упоминания сторонних ядер из текстов настроек (сохранены только в разделе О программе / Лицензии) и очищены описания встроенных безелей.

## English (EN)
- **Unique Per-Platform Bezels (Android & Windows):** wired platform-specific bezel resolution across all 7 systems (`nes`, `famicom`, `fds`, `dendy`, `vs_system`, `playchoice10`, `nesmaker`) for both landscape and portrait orientations with manifest cutout support and seamless fallback.
- **Full-Screen, Zero-Truncation Bezel & Overlay Dialogs:** upgraded bezel picker and overlay studio dialogs to true full-screen layouts with uniform-height button rows, 2-line wrapping without ellipsis clipping, and scrollable bezel header controls.
- **100% Localized Settings Values:** localized expansion port peripherals (Zapper, Arkanoid Vaus, Power Pad, Four Score), region timing labels (NTSC/PAL/Dendy), 3D console skin names, overlay layouts, and button style names across Android and Windows.
- **Clean STORM CORE Settings UI:** scrubbed third-party core names from settings hints (keeping credits strictly in About / Licenses) and cleaned built-in bezel descriptions.

## Deutsch (DE)
- **Plattformspezifische Bezels (Android & Windows):** plattformspezifische Bezel-Auflösung für alle 7 Systeme (`nes`, `famicom`, `fds`, `dendy`, `vs_system`, `playchoice10`, `nesmaker`) im Quer- und Hochformat mit Manifest-Ausschnitten und nahtlosem Fallback integriert.
- **Vollbild-Dialoge ohne Textabschneidung:** Bezel-Auswahl und Overlay-Studio auf echtes Vollbild umgestellt, mit einheitlicher Button-Höhe, zweizeiligem Umbruch ohne Abschneidung und scrollbaren Kopfzeilen-Steuerelementen.
- **100% lokalisierte Einstellungswerte:** Erweiterungsport-Geräte (Zapper, Arkanoid Vaus, Power Pad, Four Score), Regionsfrequenzen (NTSC/PAL/Dendy), 3D-Gehäusenamen, Overlay-Layouts und Tastenstile unter Android und Windows vollständig lokalisiert.
- **Aufgeräumte STORM CORE Oberfläche:** Drittanbieter-Core-Namen aus den Einstellungshinweisen entfernt (Verbleib nur unter Über / Lizenzen) und integrierte Bezel-Beschreibungen bereinigt.

## Español (ES)
- **Marcos únicos por plataforma (Android y Windows):** resolución de marcos específicos para los 7 sistemas (`nes`, `famicom`, `fds`, `dendy`, `vs_system`, `playchoice10`, `nesmaker`) en horizontal y vertical con soporte de recortes de manifiesto y respaldo fluido.
- **Diálogos a pantalla completa sin recortes:** selector de marcos y estudio de superposiciones ampliados a pantalla completa, con filas de botones de altura uniforme, ajuste de 2 líneas sin puntos suspensivos y controles superiores desplazables.
- **Valores de ajustes 100% localizados:** periféricos de expansión (Zapper, Arkanoid Vaus, Power Pad, Four Score), frecuencias regionales (NTSC/PAL/Dendy), nombres de carcasas 3D, diseños de superposición y estilos de botones localizados en Android y Windows.
- **Interfaz limpia de STORM CORE:** eliminadas las menciones a núcleos de terceros en los textos de ajustes (manteniendo créditos solo en Acerca de / Licencias) y limpiadas las descripciones de marcos integrados.

## Français (FR)
- **Bezels uniques par plateforme (Android & Windows) :** résolution des bezels propres à chacun des 7 systèmes (`nes`, `famicom`, `fds`, `dendy`, `vs_system`, `playchoice10`, `nesmaker`) en mode paysage et portrait avec découpes du manifeste et repli fluide.
- **Boîtes de dialogue plein écran sans troncature :** sélecteur de bezels et studio d'overlay en plein écran avec rangées de boutons à hauteur uniforme, retour sur 2 lignes sans coupure et en-tête défilant.
- **Valeurs des paramètres 100% localisées :** périphériques d'extension (Zapper, Arkanoid Vaus, Power Pad, Four Score), fréquences régionales (NTSC/PAL/Dendy), noms des coques 3D, dispositions d'overlay et styles de boutons traduits sur Android et Windows.
- **Interface STORM CORE épurée :** suppression des mentions de coeurs tiers dans les paramètres (crédits conservés uniquement dans À propos / Licences) et nettoyage des descriptions de bezels intégrés.

## Italiano (IT)
- **Bezel unici per piattaforma (Android e Windows):** risoluzione dedicata dei bezel per tutti e 7 i sistemi (`nes`, `famicom`, `fds`, `dendy`, `vs_system`, `playchoice10`, `nesmaker`) in orizzontale e verticale con ritagli da manifest e fallback fluido.
- **Finestre a schermo intero senza troncamenti:** selettore bezel e studio overlay portati a schermo intero con righe di pulsanti ad altezza uniforme, testo su 2 righe senza ellissi e controlli superiori scorrevoli.
- **Valori delle impostazioni 100% localizzati:** periferiche di espansione (Zapper, Arkanoid Vaus, Power Pad, Four Score), frequenze regionali (NTSC/PAL/Dendy), nomi scocche 3D, layout overlay e stili pulsanti localizzati su Android e Windows.
- **Interfaccia STORM CORE pulita:** rimossi i nomi di core di terze parti dalle note delle impostazioni (crediti mantenuti solo in Informazioni / Licenze) e ripulite le descrizioni dei bezel integrati.

## Português (PT-BR)
- **Bezels exclusivos por plataforma (Android e Windows):** resolução dedicada de bezels para todas as 7 plataformas (`nes`, `famicom`, `fds`, `dendy`, `vs_system`, `playchoice10`, `nesmaker`) nos modos paisagem e retrato com recortes do manifesto e fallback contínuo.
- **Diálogos em tela cheia sem cortes:** seletor de bezels e estúdio de overlay em tela cheia com linhas de botões de altura uniforme, quebra em 2 linhas sem reticências e cabeçalho rolável.
- **Valores de configurações 100% localizados:** periféricos de expansão (Zapper, Arkanoid Vaus, Power Pad, Four Score), frequências regionais (NTSC/PAL/Dendy), nomes das carcaças 3D, layouts de overlay e estilos de botões traduzidos no Android e Windows.
- **Interface limpa do STORM CORE:** removidas menções a núcleos de terceiros nas dicas de configurações (mantendo créditos apenas em Sobre / Licenças) e descrições dos bezels integrados limpas.

## Bahasa Indonesia (ID)
- **Bezel Unik per Platform (Android & Windows):** dukungan resolusi bezel khusus untuk seluruh 7 sistem (`nes`, `famicom`, `fds`, `dendy`, `vs_system`, `playchoice10`, `nesmaker`) pada orientasi lanskap dan potret lengkap dengan pemotongan manifes dan fallback mulus.
- **Dialog Layar Penuh Tanpa Pemotongan Teks:** pemilih bezel dan studio overlay kini tampil layar penuh dengan tinggi tombol seragam, pembungkus 2 baris tanpa elipsis, dan header yang dapat digulir.
- **Nilai Pengaturan 100% Terlokalisasi:** periferal ekspansi (Zapper, Arkanoid Vaus, Power Pad, Four Score), frekuensi wilayah (NTSC/PAL/Dendy), nama skin konsol 3D, tata letak overlay, dan gaya tombol diterjemahkan di Android dan Windows.
- **Antarmuka STORM CORE Bersih:** menghapus penyebutan core pihak ketiga dari petunjuk pengaturan (kredit tetap di Tentang / Lisensi) serta membersihkan deskripsi bezel bawaan.

## हिन्दी (HI)
- **प्रत्येक प्लेटफॉर्म के लिए अद्वितीय बेज़ेल (Android और Windows):** सभी 7 सिस्टम (`nes`, `famicom`, `fds`, `dendy`, `vs_system`, `playchoice10`, `nesmaker`) के लिए लैंडस्केप और पोर्ट्रेट दोनों में मैनिफेस्ट कटआउट समर्थन के साथ प्लेटफॉर्म-विशिष्ट बेज़ेल लोडिंग जोड़ी गई।
- **बिना कटाव वाले फुल-स्क्रीन संवाद:** बेज़ेल पिकर और ओवरले स्टूडियो को समान ऊंचाई वाली बटन पंक्तियों, 2-लाइन टेक्स्ट रैपिंग और स्क्रॉल करने योग्य हेडर नियंत्रणों के साथ फुल-स्क्रीन बनाया गया।
- **100% स्थानीयकृत सेटिंग मान:** विस्तार पोर्ट उपकरण (Zapper, Arkanoid Vaus, Power Pad, Four Score), क्षेत्रीय आवृत्तियां (NTSC/PAL/Dendy), 3D स्किन नाम, ओवरले लेआउट और बटन शैलियां Android और Windows में पूरी तरह अनुवादित की गईं।
- **स्वच्छ STORM CORE सेटिंग्स UI:** सेटिंग्स संकेतों से तृतीय-पक्ष कोर नाम हटाए गए (क्रेडिट केवल परिचय / लाइसेंस में रखे गए) और अंतर्निर्मित बेज़ेल विवरण साफ़ किए गए।

## 日本語 (JA)
- **プラットフォーム別専用ベゼル (Android / Windows):** 全7機種 (`nes` / `famicom` / `fds` / `dendy` / `vs_system` / `playchoice10` / `nesmaker`) の横画面・縦画面向けベゼル解決とマニフェスト切り抜き対応・自動フォールバックを実装しました。
- **文字切れゼロの全画面ベゼル＆オーバーレイ画面:** ベゼル選択とオーバーレイスタジオを全画面表示化し、ボタン行の高さを統一、2行折り返し対応、ヘッダー操作部のスクロールに対応しました。
- **設定値の100%ローカライズ:** 拡張ポート周辺機器 (Zapper / Arkanoid Vaus / Power Pad / Four Score)、リージョン周波数 (NTSC/PAL/Dendy)、3D本体スキン名、オーバーレイ配置、ボタンスタイルを Android と Windows で統一翻訳しました。
- **クリーンな STORM CORE 設定UI:** 設定ヒントから外部コア表記を除外し (クレジットは情報/ライセンス欄にのみ保持)、内蔵ベゼルの説明文を整理しました。

## 한국어 (KO)
- **플랫폼별 고유 베젤 (Android 및 Windows):** 7개 모든 시스템 (`nes`, `famicom`, `fds`, `dendy`, `vs_system`, `playchoice10`, `nesmaker`)의 가로/세로 전용 베젤 로딩, 매니페스트 컷아웃 지원 및 폴백 처리를 연결했습니다.
- **잘림 없는 전체 화면 베젤 및 오버레이 대화상자:** 베젤 선택기와 오버레이 스튜디오를 전체 화면으로 전환하고 버튼 행 높이 통일, 2줄 줄바꿈, 스크롤 가능한 상단 헤더 컨트롤을 적용했습니다.
- **설정 값 100% 현지화:** 확장 포트 주변기기 (Zapper, Arkanoid Vaus, Power Pad, Four Score), 지역 주파수 (NTSC/PAL/Dendy), 3D 콘솔 스킨 이름, 오버레이 레이아웃 및 버튼 스타일을 Android와 Windows 전반에 현지화했습니다.
- **깔끔한 STORM CORE 설정 UI:** 설정 안내에서 외부 코어 언급을 제거하고 (크레딧은 정보 / 라이선스에만 유지) 내장 베젤 설명을 정리했습니다.

## 简体中文 (ZH-Hans)
- **全平台专属边框支持 (Android 与 Windows)：** 为全部 7 大平台 (`nes`、`famicom`、`fds`、`dendy`、`vs_system`、`playchoice10`、`nesmaker`) 接入横屏与竖屏专属边框解析、清单镂空区域适配与无缝回退机制。
- **全屏无截断的边框与触控设置界面：** 将边框选择器与触控布局工作室升级为全屏界面，统一多按钮行高并支持两行自动换行，顶部平台与亮度控件可随列表同步滚动。
- **100% 本地化设置选项：** 在 Android 与 Windows 中完整本地化扩展外设名称 (Zapper、Arkanoid Vaus、Power Pad、Four Score)、区域制式 (NTSC/PAL/Dendy)、3D 机身皮肤名、触控布局与按键风格名称。
- **纯净的 STORM CORE 设置界面：** 移除设置提示中的第三方核心名称（仅保留在关于与开源许可中），并清理内置边框说明文本。

---

# STORM NES 1.4.0

## Русский (RU)
- **Единое ядро STORM CORE:** унифицированный движок эмуляции для всех 7 платформ (NES, Famicom, Famicom Disk System, Steepler Dendy, Nintendo Vs. System, Nintendo PlayChoice-10 и NESmaker) с оптимизацией памяти и стабильным временем кадра 60 FPS.
- **Неперекрывающийся оверлей и аутентичные контроллеры:** переработанная геометрия экранного управления без перекрытия экрана во всех ориентациях, аутентичные раскладки контроллеров всех 7 систем и полная поддержка аппаратных органов управления Zapper (световой пистолет), микрофона Famicom, монетоприемника (Coin), смены сторон дискет FDS и аркадных DIP-переключателей.
- **Настоящий Netplay и мультиплеер:** стабильная сетевая синхронизация с низкой задержкой (Локальная игра, LAN, Интернет по коду комнаты и Локальный режим через интернет).
- **Графика, CRT/NTSC-цветокоррекция и AMD FSR 3.1:** точная палитра 2C02 PPU и коррекция гаммы CRT/NTSC, масштабирование AMD FidelityFX FSR 3.1 с RCAS, чистые описания шейдеров и фильтров для 256x240 без посторонних артефактов.
- **Ускорение холодного старта и Baseline Profile:** встроенный профиль Android Baseline Profile для мгновенного запуска, ускоренной компиляции AOT/JIT и снижения микрофризов интерфейса.
- **100% локализация на 12 языков:** полный и согласованный перевод интерфейса на английский, русский, немецкий, испанский, французский, итальянский, португальский (Бразилия), индонезийский, хинди, японский, корейский и упрощенный китайский языки.

## English (EN)
- **Unified STORM CORE:** consolidated emulation engine across all 7 platforms (NES, Famicom, Famicom Disk System, Steepler Dendy, Nintendo Vs. System, Nintendo PlayChoice-10, and NESmaker) with consistent 60 FPS frame pacing.
- **Non-Overlapping Overlay & Authentic 7-Platform Controllers:** redesigned touch overlay layout with zero viewport overlap in portrait and landscape, authentic controller layouts for all 7 platforms, and full support for Zapper light gun, Famicom microphone, arcade Coin insert, FDS disk side switching, and DIP switches.
- **True Netplay & Multiplayer:** real low-latency synchronized multiplayer across Local, LAN, Internet Room Relay, and Local-over-Internet modes.
- **CRT/NTSC Color Correction & AMD FSR 3.1:** accurate 2C02 PPU palette calibration, CRT/NTSC phosphor gamma profiles, AMD FidelityFX FSR 3.1 upscaling with RCAS sharpening, and clean 256x240 pixel-art filter and shader descriptions.
- **Faster Cold Start & Baseline Profile:** bundled Android Baseline Profile for faster cold launch, ahead-of-time UI/runtime optimization, and smoother frame delivery.
- **100% 12-Language Localization:** complete, consistent localization across English, Russian, German, Spanish, French, Italian, Portuguese (Brazil), Indonesian, Hindi, Japanese, Korean, and Simplified Chinese.

## Deutsch (DE)
- **Einheitlicher STORM CORE:** vereinheitlichte Emulations-Engine für alle 7 Plattformen (NES, Famicom, Famicom Disk System, Steepler Dendy, Nintendo Vs. System, Nintendo PlayChoice-10 und NESmaker) mit stabiler 60-FPS-Bildausgabe.
- **Überlappungsfreies Overlay & authentische Controller:** neu gestaltete Touch-Steuerung ohne Bildschirmüberlappung, authentische Controller für alle 7 Plattformen sowie volle Unterstützung für Zapper, Famicom-Mikrofon, Münzeinwurf (Coin), FDS-Diskettenwechsel und Arcade-DIP-Schalter.
- **Echtes Netplay & Mehrspieler:** echte Netzwerksynchronisation mit geringer Latenz für Lokal, LAN, Internet-Raumcode und Lokal-über-Internet.
- **CRT/NTSC-Farbkorrektur & AMD FSR 3.1:** präzise 2C02-PPU-Farbkalibrierung, CRT/NTSC-Gamma-Profile, AMD FidelityFX FSR 3.1 mit RCAS-Schärfung und bereinigte 256x240-Filterbeschreibungen.
- **Schnellerer Kaltstart & Baseline Profile:** integriertes Android Baseline Profile für deutlich schnelleren Start und flüssigere UI-Leistung.
- **100% Lokalisierung in 12 Sprachen:** vollständige Übersetzung in Englisch, Russisch, Deutsch, Spanisch, Französisch, Italienisch, Portugiesisch (Brasilien), Indonesisch, Hindi, Japanisch, Koreanisch und Chinesisch (vereinfacht).

## Español (ES)
- **Núcleo unificado STORM CORE:** motor unificado para las 7 plataformas (NES, Famicom, Famicom Disk System, Steepler Dendy, Nintendo Vs. System, Nintendo PlayChoice-10 y NESmaker) con ritmo estable a 60 FPS.
- **Superposición sin solapamientos y mandos auténticos:** controles táctiles rediseñados sin tapar la pantalla en vertical ni horizontal, diseños auténticos para las 7 plataformas y soporte completo de pistola Zapper, micrófono Famicom, inserción de moneda (Coin), cambio de cara FDS e interruptores DIP.
- **Netplay real y multijugador:** sincronización en red real de baja latencia en modos Local, LAN, Internet por código de sala y Local sobre Internet.
- **Corrección de color CRT/NTSC y AMD FSR 3.1:** calibración precisa de paleta PPU 2C02, perfiles gamma CRT/NTSC, escalado AMD FidelityFX FSR 3.1 con nitidez RCAS y descripciones limpias para pixel art 256x240.
- **Inicio en frío más rápido y Baseline Profile:** Android Baseline Profile integrado para un arranque más rápido y menor latencia de interfaz.
- **Localización al 100% en 12 idiomas:** traducción completa al inglés, ruso, alemán, español, francés, italiano, portugués (Brasil), indonesio, hindi, japonés, coreano y chino simplificado.

## Français (FR)
- **Coeur unifié STORM CORE :** moteur unifié pour les 7 plateformes (NES, Famicom, Famicom Disk System, Steepler Dendy, Nintendo Vs. System, Nintendo PlayChoice-10 et NESmaker) avec cadence stable à 60 FPS.
- **Overlay sans chevauchement et manettes authentiques :** interface tactile repensée sans recouvrir l'écran, dispositions authentiques pour les 7 plateformes et prise en charge complète du pistolet Zapper, du micro Famicom, du monnayeur (Coin), du changement de face FDS et des commutateurs DIP.
- **Véritable Netplay et multijoueur :** synchronisation réseau à faible latence en mode Local, LAN, Internet par code de salon et Local sur Internet.
- **Correction colorimétrique CRT/NTSC et AMD FSR 3.1 :** calibration précise de la palette PPU 2C02, profils gamma CRT/NTSC, mise à l'échelle AMD FidelityFX FSR 3.1 avec netteté RCAS et descriptions adaptées au pixel art 256x240.
- **Démarrage à froid accéléré et Baseline Profile :** profil Android Baseline Profile intégré pour un lancement plus rapide et une réactivité fluide.
- **Localisation à 100% en 12 langues :** traduction complète en anglais, russe, allemand, espagnol, français, italien, portugais (Brésil), indonésien, hindi, japonais, coréen et chinois simplifié.

## Italiano (IT)
- **Motore unificato STORM CORE:** core di emulazione unificato per tutte le 7 piattaforme (NES, Famicom, Famicom Disk System, Steepler Dendy, Nintendo Vs. System, Nintendo PlayChoice-10 e NESmaker) con frame pacing stabile a 60 FPS.
- **Overlay senza sovrapposizioni e controller autentici:** controlli touch riprogettati senza coprire lo schermo, layout autentici per tutte le 7 piattaforme e supporto completo per pistola Zapper, microfono Famicom, gettoniera (Coin), cambio lato disco FDS e switch DIP.
- **Vero Netplay e multigiocatore:** sincronizzazione di rete reale a bassa latenza in modalità Locale, LAN, Internet con codice stanza e Locale via Internet.
- **Correzione colore CRT/NTSC e AMD FSR 3.1:** calibrazione accurata della tavolozza PPU 2C02, profili gamma CRT/NTSC, upscaling AMD FidelityFX FSR 3.1 con nitidezza RCAS e descrizioni pulite per pixel art 256x240.
- **Avvio a freddo più rapido e Baseline Profile:** Android Baseline Profile integrato per un lancio più veloce e maggiore fluidità dell'interfaccia.
- **Localizzazione al 100% in 12 lingue:** traduzione completa in inglese, russo, tedesco, spagnolo, francese, italiano, portoghese (Brasile), indonesiano, hindi, giapponese, coreano e cinese semplificato.

## Português (PT-BR)
- **Núcleo unificado STORM CORE:** motor unificado para todas as 7 plataformas (NES, Famicom, Famicom Disk System, Steepler Dendy, Nintendo Vs. System, Nintendo PlayChoice-10 e NESmaker) com ritmo estável em 60 FPS.
- **Overlay sem sobreposição e controles autênticos:** controles na tela redesenhados sem cobrir a área do jogo, layouts autênticos das 7 plataformas e suporte completo a pistola Zapper, microfone Famicom, ficha (Coin), troca de lado do disco FDS e chaves DIP.
- **Netplay real e multiplayer:** sincronização em rede real de baixa latência nos modos Local, LAN, Internet por código de sala e Local pela Internet.
- **Correção de cor CRT/NTSC e AMD FSR 3.1:** calibração precisa de paleta PPU 2C02, perfis gama CRT/NTSC, escala AMD FidelityFX FSR 3.1 com nitidez RCAS e descrições limpas para pixel art 256x240.
- **Inicialização a frio mais rápida e Baseline Profile:** Android Baseline Profile integrado para abertura mais rápida e interface mais fluida.
- **Localização 100% em 12 idiomas:** tradução completa para inglês, russo, alemão, espanhol, francês, italiano, português (Brasil), indonésio, hindi, japonês, coreano e chinês simplificado.

## Bahasa Indonesia (ID)
- **Inti Terpadu STORM CORE:** mesin emulasi terpadu untuk seluruh 7 platform (NES, Famicom, Famicom Disk System, Steepler Dendy, Nintendo Vs. System, Nintendo PlayChoice-10, dan NESmaker) dengan laju frame stabil 60 FPS.
- **Overlay Tanpa Tumpang Tindih & Kontroler Autentik:** tata letak sentuh dirancang ulang agar tidak menutupi layar di mode potret maupun lanskap, kontroler autentik untuk 7 platform, serta dukungan penuh pistol cahaya Zapper, mikrofon Famicom, koin arkade (Coin), ganti sisi disket FDS, dan sakelar DIP.
- **Netplay Nyata & Multipemain:** sinkronisasi jaringan berlatensi rendah di mode Lokal, LAN, Relai Internet kode ruang, dan Lokal via Internet.
- **Koreksi Warna CRT/NTSC & AMD FSR 3.1:** kalibrasi palet PPU 2C02 yang akurat, profil gamma fosfor CRT/NTSC, peningkatan skala AMD FidelityFX FSR 3.1 dengan penajaman RCAS, serta deskripsi filter dan shader 256x240 yang bersih.
- **Mulai Dingin Lebih Cepat & Baseline Profile:** profil Android Baseline Profile terintegrasi untuk peluncuran aplikasi yang lebih cepat dan UI yang lebih mulus.
- **Lokalisasi 100% dalam 12 Bahasa:** terjemahan lengkap ke bahasa Inggris, Rusia, Jerman, Spanyol, Prancis, Italia, Portugis (Brasil), Indonesia, Hindi, Jepang, Korea, dan Mandarin Sederhana.

## हिन्दी (HI)
- **एकीकृत STORM CORE:** सभी 7 प्लेटफॉर्म (NES, Famicom, Famicom Disk System, Steepler Dendy, Nintendo Vs. System, Nintendo PlayChoice-10 और NESmaker) के लिए स्थिर 60 FPS फ्रेम पेसिंग के साथ एकीकृत इम्यूलेशन इंजन।
- **बिना ओवरलैप वाला ओवरले और प्रामाणिक कंट्रोलर:** पोर्ट्रेट और लैंडस्केप दोनों मोड में स्क्रीन को बिना ढके टच ओवरले लेआउट, सभी 7 सिस्टम के प्रामाणिक कंट्रोलर और Zapper लाइट गन, Famicom माइक, आर्केड Coin, FDS डिस्क साइड बदलने तथा DIP स्विच का पूरा समर्थन।
- **असली Netplay और मल्टीप्लेयर:** लोकल, LAN, इंटरनेट रूम-कोड रिले और इंटरनेट-द्वारा-लोकल मोड में कम लेटेंसी वाला रीयल-टाइम सिंक मल्टीप्लेयर।
- **CRT/NTSC कलर करेक्शन और AMD FSR 3.1:** सटीक 2C02 PPU पैलेट कैलिब्रेशन, CRT/NTSC गामा प्रोफाइल, RCAS शार्पनिंग के साथ AMD FidelityFX FSR 3.1 और 256x240 पिक्सेल आर्ट के लिए साफ़ फ़िल्टर विवरण।
- **तेज़ कोल्ड स्टार्ट और Baseline Profile:** त्वरित ऐप लॉन्च और सुचारू UI प्रदर्शन के लिए अंतर्निर्मित Android Baseline Profile।
- **12 भाषाओं में 100% स्थानीयकरण:** अंग्रेज़ी, रूसी, जर्मन, स्पेनिश, फ्रेंच, इतालवी, पुर्तगाली (ब्राज़ील), इंडोनेशियाई, हिंदी, जापानी, कोरियाई और सरलीकृत चीनी में पूर्ण अनुवाद।

## 日本語 (JA)
- **統合コア STORM CORE:** 7つのプラットフォームすべて (NES、ファミコン、ディスクシステム、Steepler Dendy、任天堂 Vs.システム、PlayChoice-10、NESmaker) を統合エミュレーションエンジンで最適化し、安定した60 FPS描画を実現しました。
- **画面非重複オーバーレイと本格コントローラ:** 縦横どちらの向きでもゲーム画面と重ならないタッチ操作レイアウト、全7機種の専用コントローラ、さらに Zapper 光線銃、ファミコンマイク、コイン投入、FDSディスク面切替、アーケード DIP スイッチに完全対応しました。
- **本格ネットプレイ＆マルチプレイ:** ローカル、LAN、インターネットルームリレー、インターネット経由ローカルの各モードで低遅延同期マルチプレイが可能です。
- **CRT/NTSC色補正と AMD FSR 3.1:** 正確な 2C02 PPU パレット調整、CRT/NTSC蛍光体ガンマ補正、RCASシャープネス付き AMD FidelityFX FSR 3.1、および 256x240 ドット絵向けに整理されたフィルタ・シェーダー説明を搭載しました。
- **コールドスタート高速化と Baseline Profile:** Android Baseline Profile を組み込み、起動速度とUIの応答性を大幅に向上させました。
- **12言語への100%ローカライズ:** 英語、ロシア語、ドイツ語、スペイン語、フランス語、イタリア語、ポルトガル語 (ブラジル)、インドネシア語、ヒンディー語、日本語、韓国語、簡体字中国語の全12言語を完全に網羅しました。

## 한국어 (KO)
- **통합 코어 STORM CORE:** 7개 모든 플랫폼 (NES, 패미컴, 패미컴 디스크 시스템, Steepler Dendy, 닌텐도 Vs. 시스템, PlayChoice-10, NESmaker)을 단일 통합 엔진으로 최적화하여 안정적인 60 FPS 프레임 페이싱을 제공합니다.
- **화면 비겹침 오버레이 및 정통 컨트롤러:** 가로/세로 화면을 가리지 않는 터치 오버레이 배치, 7개 플랫폼 전용 정통 컨트롤러, Zapper 광선총, 패미컴 마이크, 코인 투입, FDS 디스크 면 전환 및 아케이드 DIP 스위치를 완벽하게 지원합니다.
- **실시간 넷플레이 및 멀티플레이:** 로컬, LAN, 인터넷 방 코드 릴레이, 인터넷 경유 로컬 모드에서 저지연 동기화 멀티플레이를 지원합니다.
- **CRT/NTSC 색상 보정 및 AMD FSR 3.1:** 정밀한 2C02 PPU 팔레트 보정, CRT/NTSC 형광체 감마 프로필, RCAS 선명화를 포함한 AMD FidelityFX FSR 3.1 및 256x240 픽셀 아트 전용 필터/셰이더 설명을 적용했습니다.
- **콜드 스타트 가속 및 Baseline Profile:** Android Baseline Profile을 내장하여 초기 실행 속도와 UI 반응성을 크게 향상시켰습니다.
- **12개 언어 100% 현지화:** 영어, 러시아어, 독일어, 스페인어, 프랑스어, 이탈리아어, 포르투갈어 (브라질), 인도네시아어, 힌디어, 일본어, 한국어, 중국어 간체까지 전 세계 12개 언어를 100% 지원합니다.

## 简体中文 (ZH-Hans)
- **统一核心 STORM CORE：** 全面统一 7 大平台（NES、红白机 Famicom、FC 磁碟机 FDS、Steepler Dendy、任天堂 Vs. 系统、PlayChoice-10 与 NESmaker）仿真引擎，带来稳定流畅的 60 FPS 帧率输出。
- **无遮挡触控布局与原汁原味手柄：** 重构横竖屏触控按键布局以彻底避免遮挡游戏画面，提供全 7 平台专属手柄外观，并完整支持 Zapper 光线枪、红白机麦克风、投币（Coin）、FDS 磁碟换面与街机 DIP 开关控制。
- **真正联机对战（Netplay）：** 支持本地双人、局域网（LAN）、互联网房间号中继与互联网穿透本地隧道的低延迟实时联机同步。
- **CRT/NTSC 色彩校准与 AMD FSR 3.1：** 精准 2C02 PPU 调色板校准、CRT/NTSC 荧光粉伽马配置文件、支持 RCAS 锐化的 AMD FidelityFX FSR 3.1 缩放，以及面向 256x240 像素画面的纯净滤镜与着色器说明。
- **冷启动加速与 Baseline Profile：** 内置 Android Baseline Profile，显著提升应用冷启动速度与界面流畅度。
- **12 种语言 100% 本地化：** 完整覆盖英语、俄语、德语、西班牙语、法语、意大利语、葡萄牙语（巴西）、印度尼西亚语、印地语、日语、韩语和简体中文。

---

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
