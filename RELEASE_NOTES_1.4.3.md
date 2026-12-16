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
