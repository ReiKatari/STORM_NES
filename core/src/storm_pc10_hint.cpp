#include "storm_pc10_hint.hpp"
#include "storm_nes_core.h"

#include <algorithm>
#include <cctype>
#include <cstdio>
#include <cstring>

namespace storm {

namespace {

// Compact 8x8 monochrome bitmap font covering ASCII 0x20..0x7E (95 glyphs, 8 bytes/glyph, MSB left)
// Lowercase letters share uppercase glyph shapes for crisp PlayChoice-10 Z80 CRT readability.
static const uint8_t kFont8x8Upper[64][8] = {
    // 0x20 ' ' .. 0x2F '/'
    {0x00,0x00,0x00,0x00,0x00,0x00,0x00,0x00}, // ' '
    {0x18,0x18,0x18,0x18,0x18,0x00,0x18,0x00}, // '!'
    {0x6C,0x6C,0x24,0x00,0x00,0x00,0x00,0x00}, // '"'
    {0x24,0x7E,0x24,0x24,0x7E,0x24,0x00,0x00}, // '#'
    {0x18,0x3E,0x58,0x3C,0x1A,0x7C,0x18,0x00}, // '$'
    {0x62,0x64,0x08,0x10,0x26,0x46,0x00,0x00}, // '%'
    {0x30,0x48,0x30,0x4A,0x44,0x3A,0x00,0x00}, // '&'
    {0x18,0x18,0x30,0x00,0x00,0x00,0x00,0x00}, // '\''
    {0x0C,0x18,0x30,0x30,0x30,0x18,0x0C,0x00}, // '('
    {0x30,0x18,0x0C,0x0C,0x0C,0x18,0x30,0x00}, // ')'
    {0x00,0x66,0x3C,0xFF,0x3C,0x66,0x00,0x00}, // '*'
    {0x00,0x18,0x18,0x7E,0x18,0x18,0x00,0x00}, // '+'
    {0x00,0x00,0x00,0x00,0x00,0x18,0x18,0x30}, // ','
    {0x00,0x00,0x00,0x7E,0x00,0x00,0x00,0x00}, // '-'
    {0x00,0x00,0x00,0x00,0x00,0x18,0x18,0x00}, // '.'
    {0x02,0x04,0x08,0x10,0x20,0x40,0x00,0x00}, // '/'
    // 0x30 '0' .. 0x3F '?'
    {0x3C,0x66,0x6E,0x76,0x66,0x66,0x3C,0x00}, // '0'
    {0x18,0x38,0x18,0x18,0x18,0x18,0x7E,0x00}, // '1'
    {0x3C,0x66,0x06,0x1C,0x30,0x60,0x7E,0x00}, // '2'
    {0x3C,0x66,0x06,0x1C,0x06,0x66,0x3C,0x00}, // '3'
    {0x0C,0x1C,0x3C,0x6C,0x7E,0x0C,0x0C,0x00}, // '4'
    {0x7E,0x60,0x7C,0x06,0x06,0x66,0x3C,0x00}, // '5'
    {0x3C,0x60,0x7C,0x66,0x66,0x66,0x3C,0x00}, // '6'
    {0x7E,0x66,0x0C,0x18,0x18,0x18,0x18,0x00}, // '7'
    {0x3C,0x66,0x66,0x3C,0x66,0x66,0x3C,0x00}, // '8'
    {0x3C,0x66,0x66,0x3E,0x06,0x0C,0x38,0x00}, // '9'
    {0x00,0x18,0x18,0x00,0x18,0x18,0x00,0x00}, // ':'
    {0x00,0x18,0x18,0x00,0x18,0x18,0x30,0x00}, // ';'
    {0x06,0x0C,0x18,0x30,0x18,0x0C,0x06,0x00}, // '<'
    {0x00,0x00,0x7E,0x00,0x7E,0x00,0x00,0x00}, // '='
    {0x60,0x30,0x18,0x0C,0x18,0x30,0x60,0x00}, // '>'
    {0x3C,0x66,0x0C,0x18,0x18,0x00,0x18,0x00}, // '?'
    // 0x40 '@' .. 0x4F 'O'
    {0x3C,0x66,0x6E,0x6E,0x60,0x62,0x3C,0x00}, // '@'
    {0x18,0x3C,0x66,0x66,0x7E,0x66,0x66,0x00}, // 'A'
    {0x7C,0x66,0x66,0x7C,0x66,0x66,0x7C,0x00}, // 'B'
    {0x3C,0x66,0x60,0x60,0x60,0x66,0x3C,0x00}, // 'C'
    {0x78,0x6C,0x66,0x66,0x66,0x6C,0x78,0x00}, // 'D'
    {0x7E,0x60,0x60,0x7C,0x60,0x60,0x7E,0x00}, // 'E'
    {0x7E,0x60,0x60,0x7C,0x60,0x60,0x60,0x00}, // 'F'
    {0x3C,0x66,0x60,0x6E,0x66,0x66,0x3E,0x00}, // 'G'
    {0x66,0x66,0x66,0x7E,0x66,0x66,0x66,0x00}, // 'H'
    {0x3C,0x18,0x18,0x18,0x18,0x18,0x3C,0x00}, // 'I'
    {0x06,0x06,0x06,0x06,0x66,0x66,0x3C,0x00}, // 'J'
    {0x66,0x6C,0x78,0x70,0x78,0x6C,0x66,0x00}, // 'K'
    {0x60,0x60,0x60,0x60,0x60,0x60,0x7E,0x00}, // 'L'
    {0x63,0x77,0x7F,0x6B,0x63,0x63,0x63,0x00}, // 'M'
    {0x66,0x76,0x7E,0x7E,0x6E,0x66,0x66,0x00}, // 'N'
    {0x3C,0x66,0x66,0x66,0x66,0x66,0x3C,0x00}, // 'O'
    // 0x50 'P' .. 0x5F '_'
    {0x7C,0x66,0x66,0x7C,0x60,0x60,0x60,0x00}, // 'P'
    {0x3C,0x66,0x66,0x66,0x6A,0x6C,0x36,0x00}, // 'Q'
    {0x7C,0x66,0x66,0x7C,0x6C,0x66,0x66,0x00}, // 'R'
    {0x3C,0x66,0x60,0x3C,0x06,0x66,0x3C,0x00}, // 'S'
    {0x7E,0x18,0x18,0x18,0x18,0x18,0x18,0x00}, // 'T'
    {0x66,0x66,0x66,0x66,0x66,0x66,0x3C,0x00}, // 'U'
    {0x66,0x66,0x66,0x66,0x66,0x3C,0x18,0x00}, // 'V'
    {0x63,0x63,0x63,0x6B,0x7F,0x77,0x63,0x00}, // 'W'
    {0x66,0x66,0x3C,0x18,0x3C,0x66,0x66,0x00}, // 'X'
    {0x66,0x66,0x66,0x3C,0x18,0x18,0x18,0x00}, // 'Y'
    {0x7E,0x06,0x0C,0x18,0x30,0x60,0x7E,0x00}, // 'Z'
    {0x3C,0x30,0x30,0x30,0x30,0x30,0x3C,0x00}, // '['
    {0x40,0x20,0x10,0x08,0x04,0x02,0x00,0x00}, // '\'
    {0x3C,0x0C,0x0C,0x0C,0x0C,0x0C,0x3C,0x00}, // ']'
    {0x18,0x3C,0x66,0x00,0x00,0x00,0x00,0x00}, // '^'
    {0x00,0x00,0x00,0x00,0x00,0x00,0xFF,0x00}, // '_'
};

static const uint8_t* glyph_for_char(char ch) {
    unsigned char uc = static_cast<unsigned char>(ch);
    if (uc >= 'a' && uc <= 'z') uc = static_cast<unsigned char>(uc - 'a' + 'A');
    if (uc < 0x20u || uc > 0x5Fu) uc = ' ';
    return kFont8x8Upper[uc - 0x20u];
}

static std::string clean_upper_title(const char* raw_title) {
    if (!raw_title || !raw_title[0]) return "PLAYCHOICE-10 GAME";
    std::string s(raw_title);
    auto slash = s.find_last_of("/\\");
    if (slash != std::string::npos) s = s.substr(slash + 1);

    // Strip leading hex storageKey_ cache prefix (^[0-9A-Fa-f]{16,}_)
    auto first_us = s.find('_');
    if (first_us != std::string::npos && first_us >= 16) {
        bool all_hex = true;
        for (size_t i = 0; i < first_us; ++i) {
            if (!std::isxdigit(static_cast<unsigned char>(s[i]))) {
                all_hex = false;
                break;
            }
        }
        if (all_hex) {
            s = s.substr(first_us + 1);
        }
    }

    // Strip known ROM / archive extension
    auto dot = s.rfind('.');
    if (dot != std::string::npos) {
        std::string ext;
        for (size_t i = dot; i < s.size(); ++i) {
            ext.push_back(static_cast<char>(std::tolower(static_cast<unsigned char>(s[i]))));
        }
        if (ext == ".nes" || ext == ".unf" || ext == ".unif" || ext == ".fds" ||
            ext == ".nsf" || ext == ".zip" || ext == ".7z" || ext == ".rom" || ext == ".bin") {
            s = s.substr(0, dot);
        }
    }

    std::string out;
    out.reserve(s.size());
    bool prev_space = true;
    for (unsigned char c : s) {
        if (c == '_' || c == '\t' || c == ' ') {
            if (!prev_space) {
                out.push_back(' ');
                prev_space = true;
            }
        } else if (c >= 0x21u && c <= 0x7Eu) {
            out.push_back(static_cast<char>(std::toupper(c)));
            prev_space = false;
        }
    }
    while (!out.empty() && out.back() == ' ') out.pop_back();
    if (out.empty()) return "PLAYCHOICE-10 GAME";
    if (out.size() > 30) out.resize(30);
    while (!out.empty() && out.back() == ' ') out.pop_back();
    return out;
}

static void push_wrapped_line(std::vector<std::string>& dst, const std::string& raw_line) {
    std::string s;
    s.reserve(raw_line.size());
    bool last_space = true;
    for (unsigned char c : raw_line) {
        char up = static_cast<char>(std::toupper(c));
        if (up == ' ' || up == '\t') {
            if (!last_space) {
                s.push_back(' ');
                last_space = true;
            }
        } else if (up >= 0x21 && up <= 0x7E) {
            s.push_back(up);
            last_space = false;
        }
    }
    while (!s.empty() && s.back() == ' ') s.pop_back();
    if (s.empty()) return;

    size_t pos = 0;
    while (pos < s.size()) {
        size_t rem = s.size() - pos;
        if (rem <= static_cast<size_t>(PlayChoiceHintState::kMaxLineChars)) {
            dst.push_back(s.substr(pos));
            break;
        }
        size_t split = pos + static_cast<size_t>(PlayChoiceHintState::kMaxLineChars);
        size_t sp = s.rfind(' ', split);
        if (sp != std::string::npos && sp > pos) {
            dst.push_back(s.substr(pos, sp - pos));
            pos = sp + 1;
        } else {
            dst.push_back(s.substr(pos, static_cast<size_t>(PlayChoiceHintState::kMaxLineChars)));
            pos += static_cast<size_t>(PlayChoiceHintState::kMaxLineChars);
        }
    }
}

static std::vector<std::string> decode_inst_rom_lines(const uint8_t* inst, size_t len) {
    if (!inst || len == 0) return {};

    auto score_mode = [&](int mode) -> int {
        int score = 0;
        int cur_run = 0;
        int alpha_in_run = 0;
        for (size_t i = 0; i < len; ++i) {
            uint8_t b = inst[i];
            if (mode == 1) b ^= 0xFFu;
            else if (mode == 2) b &= 0x7Fu;
            else if (mode == 3) b = (b ^ 0xFFu) & 0x7Fu;
            if ((b >= 'A' && b <= 'Z') || (b >= 'a' && b <= 'z') || (b >= '0' && b <= '9') ||
                b == ' ' || b == '-' || b == ':' || b == '.' || b == '!' || b == '/' || b == ',') {
                ++cur_run;
                if ((b >= 'A' && b <= 'Z') || (b >= 'a' && b <= 'z')) ++alpha_in_run;
            } else {
                if (cur_run >= 4 && alpha_in_run >= 2) score += cur_run * 2 + alpha_in_run;
                cur_run = 0;
                alpha_in_run = 0;
            }
        }
        if (cur_run >= 4 && alpha_in_run >= 2) score += cur_run * 2 + alpha_in_run;
        return score;
    };

    int best_mode = 0;
    int best_score = score_mode(0);
    for (int m = 1; m <= 3; ++m) {
        int sc = score_mode(m);
        if (sc > best_score + 8) {
            best_score = sc;
            best_mode = m;
        }
    }
    if (best_score < 16) return {};

    std::vector<std::string> lines;
    std::string cur;
    auto flush_run = [&]() {
        int alnum = 0;
        for (char c : cur) {
            if (std::isalnum(static_cast<unsigned char>(c))) ++alnum;
        }
        if (alnum >= 2 && cur.size() >= 3) {
            push_wrapped_line(lines, cur);
        }
        cur.clear();
    };

    for (size_t i = 0; i < len; ++i) {
        uint8_t b = inst[i];
        if (best_mode == 1) b ^= 0xFFu;
        else if (best_mode == 2) b &= 0x7Fu;
        else if (best_mode == 3) b = (b ^ 0xFFu) & 0x7Fu;

        if (b == '\r' || b == '\n' || b == 0x00u || b == 0xFFu) {
            flush_run();
        } else if (b >= 0x20u && b <= 0x7Eu) {
            cur.push_back(static_cast<char>(b));
        } else {
            flush_run();
        }
    }
    flush_run();
    if (lines.size() > 140) lines.resize(140);
    return lines;
}

static std::vector<std::vector<std::string>> paginate_lines(const std::vector<std::string>& lines) {
    std::vector<std::vector<std::string>> out;
    if (lines.empty()) return out;
    for (size_t i = 0; i < lines.size(); i += static_cast<size_t>(PlayChoiceHintState::kLinesPerPage)) {
        size_t end = std::min(lines.size(), i + static_cast<size_t>(PlayChoiceHintState::kLinesPerPage));
        out.emplace_back(lines.begin() + static_cast<ptrdiff_t>(i),
                         lines.begin() + static_cast<ptrdiff_t>(end));
    }
    return out;
}

static std::vector<std::vector<std::string>> build_synthetic_pages(const std::string& title) {
    std::vector<std::string> p1 = {
        "NINTENDO PLAYCHOICE-10 ARCADE",
        "DUAL-MONITOR Z80 HINT DISPLAY",
        "",
        "TITLE: " + title.substr(0, 23),
        "",
        "ARCADE CONTROLS:",
        "  D-PAD / STICK : MOVE / AIM",
        "  BUTTON A      : PRIMARY ACT",
        "  BUTTON B      : JUMP / SUB",
        "  START         : START GAME",
        "  SELECT        : MODE / OPT",
        "",
        "PRESS ENTER FOR NEXT PAGE",
        "INSERT COIN TO ADD 300 SEC"
    };
    std::vector<std::string> p2 = {
        "PLAYCHOICE-10 CABINET GUIDE",
        "",
        "CHANNEL SELECT:",
        "  SWITCHES GAME CHANNEL 1-10",
        "ENTER BUTTON:",
        "  CYCLES INSTRUCTION PAGES",
        "RESET BUTTON:",
        "  RETURNS TO PAGE 1 / RESET",
        "COIN / SERVICE:",
        "  ADDS +300 SECONDS (MAX 999)",
        "",
        "TIMER COUNTS DOWN 1 SEC",
        "EVERY 60 FRAMES IN GAMEPLAY.",
        "GOOD LUCK PLAYER 1!"
    };
    return { p1, p2 };
}

static void draw_char_argb(uint32_t* buf, int stride, int x0, int y0, char ch, uint32_t fg) {
    const uint8_t* g = glyph_for_char(ch);
    for (int r = 0; r < 8; ++r) {
        int py = y0 + r;
        if (py < 0 || py >= PlayChoiceHintState::kScreenH) continue;
        uint8_t bits = g[r];
        for (int c = 0; c < 8; ++c) {
            if (bits & (0x80u >> c)) {
                int px = x0 + c;
                if (px >= 0 && px < PlayChoiceHintState::kScreenW) {
                    buf[static_cast<size_t>(py) * static_cast<size_t>(stride) + static_cast<size_t>(px)] = fg;
                }
            }
        }
    }
}

static void draw_text_argb(uint32_t* buf, int stride, int x0, int y0, const std::string& text, uint32_t fg, int max_chars = 30) {
    int n = std::min<int>(static_cast<int>(text.size()), max_chars);
    for (int i = 0; i < n; ++i) {
        draw_char_argb(buf, stride, x0 + i * 8, y0, text[static_cast<size_t>(i)], fg);
    }
}

static std::string escape_json(const std::string& s) {
    std::string out;
    out.reserve(s.size());
    for (char c : s) {
        if (c == '"' || c == '\\') out.push_back('\\');
        out.push_back((c == '\n' || c == '\r') ? ' ' : c);
    }
    return out;
}

} // namespace

void PlayChoiceHintState::reset_all() {
    active = false;
    has_inst_rom = false;
    title.clear();
    time_seconds = 300;
    credits = 1;
    channel = 1;
    page = 0;
    frame_counter = 0;
    pages.clear();
}

void PlayChoiceHintState::reset_soft() {
    if (!active) return;
    page = 0;
    frame_counter = 0;
}

void PlayChoiceHintState::init_from_rom(const uint8_t* rom_data, size_t rom_size,
                                        const char* title_hint, int detected_platform) {
    reset_all();
    if (!rom_data || rom_size < 16) return;

    const bool is_ines = (rom_data[0] == 'N' && rom_data[1] == 'E' && rom_data[2] == 'S' && rom_data[3] == 0x1Au);
    bool pc10_flag = false;
    size_t inst_offset = 0;

    if (is_ines) {
        const uint8_t f6 = rom_data[6];
        const uint8_t f7 = rom_data[7];
        const bool is_nes2 = ((f7 & 0x0Cu) == 0x08u);
        pc10_flag = ((f7 & 0x02u) != 0);
        if (is_nes2 && (f7 & 0x03u) == 0x03u) {
            pc10_flag = ((rom_data[13] & 0x0Fu) == 2u);
        }
        size_t prg_banks = rom_data[4];
        size_t chr_banks = rom_data[5];
        if (is_nes2) {
            prg_banks |= static_cast<size_t>(rom_data[9] & 0x0Fu) << 8;
            chr_banks |= static_cast<size_t>((rom_data[9] >> 4) & 0x0Fu) << 8;
        }
        const size_t trainer = (f6 & 0x04u) ? 512u : 0u;
        const size_t prg_bytes = prg_banks * 16384u;
        const size_t chr_bytes = chr_banks * 8192u;
        inst_offset = 16u + trainer + prg_bytes + chr_bytes;
    }

    if (!pc10_flag && detected_platform != STORM_PLATFORM_PLAYCHOICE10) {
        return;
    }

    active = true;
    title = clean_upper_title(title_hint);
    time_seconds = 300;
    credits = 1;
    channel = 1;
    page = 0;
    frame_counter = 0;

    if (is_ines && inst_offset > 0 && rom_size >= inst_offset + 128u) {
        const size_t avail = std::min(kInstRomSize, rom_size - inst_offset);
        if (avail >= kInstRomSize) {
            has_inst_rom = true;
        }
        auto decoded = decode_inst_rom_lines(rom_data + inst_offset, avail);
        if (!decoded.empty()) {
            has_inst_rom = true;
            pages = paginate_lines(decoded);
        }
    }

    if (pages.empty()) {
        pages = build_synthetic_pages(title);
    }
}

void PlayChoiceHintState::on_coin_insert() {
    if (!active) return;
    time_seconds = std::min(999, time_seconds + 300);
    credits = std::min(99, credits + 1);
}

void PlayChoiceHintState::on_channel_select() {
    if (!active) return;
    channel = (channel % 10) + 1;
}

void PlayChoiceHintState::on_enter() {
    if (!active) return;
    const int cnt = page_count();
    if (cnt > 0) page = (page + 1) % cnt;
}

void PlayChoiceHintState::on_reset_button() {
    if (!active) return;
    page = 0;
}

void PlayChoiceHintState::tick_frame() {
    if (!active) return;
    ++frame_counter;
    if (frame_counter >= 60) {
        frame_counter = 0;
        if (time_seconds > 0) --time_seconds;
    }
}

int PlayChoiceHintState::page_count() const {
    return std::max(1, static_cast<int>(pages.size()));
}

std::vector<std::string> PlayChoiceHintState::current_lines() const {
    if (pages.empty()) return {};
    int idx = std::clamp(page, 0, static_cast<int>(pages.size()) - 1);
    return pages[static_cast<size_t>(idx)];
}

std::string PlayChoiceHintState::to_json() const {
    if (!active) {
        return "{\"active\":false}";
    }
    std::string json = "{";
    json += "\"active\":true,";
    json += "\"title\":\"" + escape_json(title) + "\",";
    json += "\"timeSeconds\":" + std::to_string(time_seconds) + ",";
    json += "\"credits\":" + std::to_string(credits) + ",";
    json += "\"channel\":" + std::to_string(channel) + ",";
    json += "\"page\":" + std::to_string(page) + ",";
    json += "\"pageCount\":" + std::to_string(page_count()) + ",";
    json += "\"hasInstRom\":" + std::string(has_inst_rom ? "true" : "false") + ",";
    json += "\"lines\":[";
    auto lines = current_lines();
    for (size_t i = 0; i < lines.size(); ++i) {
        if (i > 0) json += ",";
        json += "\"" + escape_json(lines[i]) + "\"";
    }
    json += "]}";
    return json;
}

bool PlayChoiceHintState::render_argb8888(uint32_t* dst_argb, int dst_cap_px) const {
    if (!active || !dst_argb || dst_cap_px < kScreenW * kScreenH) return false;

    // Classic PlayChoice-10 Z80 secondary CRT deep blue/black backdrop
    constexpr uint32_t kBgColor     = 0xFF04091Cu;
    constexpr uint32_t kOuterFrame  = 0xFF1E4898u;
    constexpr uint32_t kInnerFrame  = 0xFF0C2050u;
    constexpr uint32_t kHeaderGold  = 0xFFFFE040u;
    constexpr uint32_t kHudCyan     = 0xFF40E8FFu;
    constexpr uint32_t kHudGreen    = 0xFF70FF98u;
    constexpr uint32_t kTitleWhite  = 0xFFFFFFFFu;
    constexpr uint32_t kTextColor   = 0xFFE6F0FFu;
    constexpr uint32_t kFooterColor = 0xFF68B8E8u;

    std::fill_n(dst_argb, kScreenW * kScreenH, kBgColor);

    // CRT bezel frame
    for (int y = 0; y < kScreenH; ++y) {
        for (int x = 0; x < kScreenW; ++x) {
            if (x <= 1 || x >= kScreenW - 2 || y <= 1 || y >= kScreenH - 2) {
                dst_argb[static_cast<size_t>(y) * kScreenW + x] = kOuterFrame;
            } else if (x == 3 || x == kScreenW - 4 || y == 3 || y == kScreenH - 4) {
                dst_argb[static_cast<size_t>(y) * kScreenW + x] = kInnerFrame;
            }
        }
    }

    char line_buf[64]{};
    draw_text_argb(dst_argb, kScreenW, 8, 8, "PLAYCHOICE-10 SYSTEM", kHeaderGold, kMaxLineChars);

    std::snprintf(line_buf, sizeof(line_buf), "TIME: %03d   CREDITS: %02d",
                  std::clamp(time_seconds, 0, 999), std::clamp(credits, 0, 99));
    draw_text_argb(dst_argb, kScreenW, 8, 18, line_buf, kHudCyan, kMaxLineChars);

    std::snprintf(line_buf, sizeof(line_buf), "CH %02d       PAGE %d/%d",
                  std::clamp(channel, 1, 10), page + 1, page_count());
    draw_text_argb(dst_argb, kScreenW, 8, 28, line_buf, kHudGreen, kMaxLineChars);

    draw_text_argb(dst_argb, kScreenW, 8, 38, title, kTitleWhite, kMaxLineChars);

    // Separator bar
    for (int x = 8; x < kScreenW - 8; ++x) {
        dst_argb[static_cast<size_t>(48) * kScreenW + x] = kOuterFrame;
        dst_argb[static_cast<size_t>(49) * kScreenW + x] = kInnerFrame;
    }

    // 14 instruction lines
    const auto lines = current_lines();
    const int n_lines = std::min<int>(static_cast<int>(lines.size()), kLinesPerPage);
    for (int i = 0; i < n_lines; ++i) {
        draw_text_argb(dst_argb, kScreenW, 8, 54 + i * 12, lines[static_cast<size_t>(i)], kTextColor, kMaxLineChars);
    }

    // Footer bar
    for (int x = 8; x < kScreenW - 8; ++x) {
        dst_argb[static_cast<size_t>(221) * kScreenW + x] = kInnerFrame;
    }
    draw_text_argb(dst_argb, kScreenW, 8, 225, "CH SEL  ENTER:PAGE  COIN:+TIME", kFooterColor, kMaxLineChars);

    // Subtle CRT scanline tint on odd rows
    for (int y = 1; y < kScreenH; y += 2) {
        uint32_t* row = dst_argb + static_cast<size_t>(y) * kScreenW;
        for (int x = 0; x < kScreenW; ++x) {
            uint32_t p = row[x];
            uint32_t r = ((p >> 16) & 0xFFu) * 224u >> 8;
            uint32_t g = ((p >> 8) & 0xFFu) * 224u >> 8;
            uint32_t b = (p & 0xFFu) * 224u >> 8;
            row[x] = 0xFF000000u | (r << 16) | (g << 8) | b;
        }
    }
    return true;
}

} // namespace storm
