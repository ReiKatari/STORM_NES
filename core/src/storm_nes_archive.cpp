#include "storm_nes_core_internal.hpp"

#include <algorithm>
#include <cctype>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <string>
#include <vector>

#ifdef _WIN32
#ifndef WIN32_LEAN_AND_MEAN
#define WIN32_LEAN_AND_MEAN
#endif
#include <io.h>
#include <sys/stat.h>
#include <windows.h>
#else
#include <sys/stat.h>
#include <unistd.h>
#endif

namespace storm_core {

#ifdef _WIN32
static std::wstring utf8_to_wide(const char* s) {
    if (!s) return {};
    int len = MultiByteToWideChar(CP_UTF8, 0, s, -1, nullptr, 0);
    if (len <= 0) return {};
    std::wstring w(static_cast<size_t>(len), L'\0');
    MultiByteToWideChar(CP_UTF8, 0, s, -1, &w[0], len);
    return w;
}
#endif

static FILE* storm_fopen_utf8(const char* path, const char* mode) {
    if (!path || !path[0] || !mode) return nullptr;
#ifdef _WIN32
    std::wstring wpath = utf8_to_wide(path);
    std::wstring wmode = utf8_to_wide(mode);
    if (!wpath.empty() && !wmode.empty()) {
        if (FILE* f = _wfopen(wpath.c_str(), wmode.c_str())) return f;
    }
#endif
    return std::fopen(path, mode);
}

bool read_file_bytes(const char* path, std::vector<uint8_t>& out) {
    if (!path || !path[0]) return false;
    FILE* f = storm_fopen_utf8(path, "rb");
    if (!f) return false;
    std::fseek(f, 0, SEEK_END);
    long sz = std::ftell(f);
    if (sz <= 0) {
        std::fclose(f);
        return false;
    }
    std::fseek(f, 0, SEEK_SET);
    out.resize(static_cast<size_t>(sz));
    size_t got = std::fread(out.data(), 1, out.size(), f);
    std::fclose(f);
    out.resize(got);
    return got > 0;
}

bool write_file_bytes(const char* path, const void* data, size_t size) {
    if (!path || !path[0] || !data) return false;
    const std::string tmp_path = std::string(path) + ".tmp";
    FILE* f = storm_fopen_utf8(tmp_path.c_str(), "wb");
    if (!f) return false;
    size_t wrote = std::fwrite(data, 1, size, f);
    bool flushed = (wrote == size) && (std::fflush(f) == 0);
#ifdef _WIN32
    if (flushed) _commit(_fileno(f));
#else
    if (flushed) fsync(fileno(f));
#endif
    std::fclose(f);
    if (!flushed) {
        std::remove(tmp_path.c_str());
        return false;
    }
#ifdef _WIN32
    std::wstring wtmp = utf8_to_wide(tmp_path.c_str());
    std::wstring wdst = utf8_to_wide(path);
    if (!wtmp.empty() && !wdst.empty() &&
        MoveFileExW(wtmp.c_str(), wdst.c_str(), MOVEFILE_REPLACE_EXISTING | MOVEFILE_WRITE_THROUGH)) {
        return true;
    }
#endif
    if (std::rename(tmp_path.c_str(), path) == 0) return true;
    std::remove(path);
    if (std::rename(tmp_path.c_str(), path) == 0) return true;
    std::remove(tmp_path.c_str());
    return false;
}

std::string to_lower_str(const char* s) {
    if (!s) return {};
    std::string out(s);
    for (char& c : out) c = static_cast<char>(std::tolower(static_cast<unsigned char>(c)));
    return out;
}

std::string to_lower_ext(const char* path) {
    if (!path) return {};
    std::string s(path);
    auto dot = s.rfind('.');
    if (dot == std::string::npos) return {};
    return to_lower_str(s.substr(dot).c_str());
}

std::string dirname_of(const char* path) {
    if (!path || !path[0]) return ".";
    std::string s(path);
    auto pos = s.find_last_of("/\\");
    if (pos == std::string::npos) return ".";
    if (pos == 0) return s.substr(0, 1);
    return s.substr(0, pos);
}

std::string basename_no_ext(const char* path) {
    if (!path || !path[0]) return "NES";
    std::string s(path);
    auto slash = s.find_last_of("/\\");
    if (slash != std::string::npos) s = s.substr(slash + 1);
    auto dot = s.rfind('.');
    if (dot != std::string::npos) s = s.substr(0, dot);
    return s.empty() ? std::string("NES") : s;
}

static bool is_nes_rom_ext(const std::string& ext) {
    return ext == ".nes" || ext == ".fds" || ext == ".unif" || ext == ".unf" || ext == ".dendy";
}

// ZIP extractor supporting both standard Local File Headers and Data Descriptors (bit 3) via EOCD + Central Directory
bool extract_nes_from_zip(const std::vector<uint8_t>& zip_bytes,
                                 std::vector<uint8_t>& out_rom,
                                 std::string& out_name) {
    const uint8_t* p = zip_bytes.data();
    const size_t n = zip_bytes.size();
    auto rd16 = [](const uint8_t* d) -> uint16_t {
        return static_cast<uint16_t>(d[0]) | (static_cast<uint16_t>(d[1]) << 8);
    };
    auto rd32 = [](const uint8_t* d) -> uint32_t {
        return static_cast<uint32_t>(d[0]) | (static_cast<uint32_t>(d[1]) << 8) |
               (static_cast<uint32_t>(d[2]) << 16) | (static_cast<uint32_t>(d[3]) << 24);
    };
    auto decompress_entry = [&](uint16_t method, uint32_t comp_sz, uint32_t uncomp_sz,
                                const uint8_t* src, const std::string& ename) -> bool {
        if (uncomp_sz == 0 || uncomp_sz > 16u * 1024u * 1024u) return false;
        if (src < p || static_cast<size_t>(src - p) + comp_sz > n) return false;
        if (method == 0) {
            out_rom.assign(src, src + comp_sz);
            out_name = ename;
            return !out_rom.empty();
        }
        if (method == 8) {
            const struct trans_stream_backend* inflate = trans_stream_get_zlib_inflate_backend();
            if (!inflate) return false;
            void* st = inflate->stream_new();
            if (!st) return false;
            if (inflate->define) inflate->define(st, "window_bits", static_cast<uint32_t>(-15));
            out_rom.resize(uncomp_sz);
            inflate->set_in(st, src, comp_sz);
            inflate->set_out(st, out_rom.data(), uncomp_sz);
            uint32_t rd = 0, wr = 0;
            enum trans_stream_error err = TRANS_STREAM_ERROR_NONE;
            bool ok = inflate->trans(st, false, &rd, &wr, &err);
            inflate->stream_free(st);
            if (ok || wr == uncomp_sz) {
                out_rom.resize(wr);
                out_name = ename;
                return !out_rom.empty();
            }
        }
        return false;
    };

    // 1. Parse End of Central Directory (0x06054b50) -> Central Directory (handles Data Descriptor bit 3)
    if (n >= 22) {
        const size_t min_eocd = (n > 65557u) ? (n - 65557u) : 0u;
        size_t eocd_off = n;
        for (size_t pos = n - 22;; --pos) {
            if (p[pos] == 0x50 && p[pos + 1] == 0x4B && p[pos + 2] == 0x05 && p[pos + 3] == 0x06) {
                uint16_t comment_len = rd16(p + pos + 20);
                if (pos + 22 + comment_len <= n) {
                    eocd_off = pos;
                    break;
                }
            }
            if (pos == min_eocd) break;
        }
        if (eocd_off < n) {
            uint16_t cd_entries = rd16(p + eocd_off + 10);
            uint32_t cd_size = rd32(p + eocd_off + 12);
            uint32_t cd_off = rd32(p + eocd_off + 16);
            if (static_cast<size_t>(cd_off) <= n && static_cast<size_t>(cd_off) + cd_size <= n) {
                size_t cur = cd_off;
                for (uint16_t idx = 0; idx < cd_entries && cur + 46 <= n; ++idx) {
                    if (p[cur] != 0x50 || p[cur + 1] != 0x4B || p[cur + 2] != 0x01 || p[cur + 3] != 0x02) break;
                    uint16_t method = rd16(p + cur + 10);
                    uint32_t comp_sz = rd32(p + cur + 20);
                    uint32_t uncomp_sz = rd32(p + cur + 24);
                    uint16_t name_len = rd16(p + cur + 28);
                    uint16_t extra_len = rd16(p + cur + 30);
                    uint16_t comm_len = rd16(p + cur + 32);
                    uint32_t lfh_off = rd32(p + cur + 42);
                    if (cur + 46 + name_len + extra_len + comm_len > n) break;
                    std::string ename(reinterpret_cast<const char*>(p + cur + 46), name_len);
                    std::string eext = to_lower_ext(ename.c_str());
                    if (is_nes_rom_ext(eext) && static_cast<size_t>(lfh_off) + 30 <= n) {
                        if (p[lfh_off] == 0x50 && p[lfh_off + 1] == 0x4B && p[lfh_off + 2] == 0x03 && p[lfh_off + 3] == 0x04) {
                            uint16_t l_name = rd16(p + lfh_off + 26);
                            uint16_t l_extra = rd16(p + lfh_off + 28);
                            size_t data_off = static_cast<size_t>(lfh_off) + 30u + l_name + l_extra;
                            if (data_off <= n && decompress_entry(method, comp_sz, uncomp_sz, p + data_off, ename)) {
                                return true;
                            }
                        }
                    }
                    cur += 46u + name_len + extra_len + comm_len;
                }
            }
        }
    }

    // 2. Fallback: sequential Local File Header scan (no Data Descriptor)
    size_t off = 0;
    while (off + 30 <= n) {
        if (p[off] != 0x50 || p[off + 1] != 0x4B || p[off + 2] != 0x03 || p[off + 3] != 0x04) {
            break;
        }
        uint16_t flags = rd16(p + off + 6);
        uint16_t method = rd16(p + off + 8);
        uint32_t comp_sz = rd32(p + off + 18);
        uint32_t uncomp_sz = rd32(p + off + 22);
        uint16_t name_len = rd16(p + off + 26);
        uint16_t extra_len = rd16(p + off + 28);
        size_t hdr_end = off + 30 + name_len + extra_len;
        if ((flags & 0x08u) != 0 || hdr_end > n || hdr_end + comp_sz > n) break;

        std::string ename(reinterpret_cast<const char*>(p + off + 30), name_len);
        std::string eext = to_lower_ext(ename.c_str());
        if (is_nes_rom_ext(eext)) {
            if (decompress_entry(method, comp_sz, uncomp_sz, p + hdr_end, ename)) {
                return true;
            }
        }
        off = hdr_end + comp_sz;
    }
    return false;
}

bool load_rom_from_path(const char* path, std::vector<uint8_t>& out, std::string& out_name) {
    std::vector<uint8_t> raw;
    if (!read_file_bytes(path, raw)) return false;
    std::string ext = to_lower_ext(path);
    if (ext == ".zip") {
        return extract_nes_from_zip(raw, out, out_name);
    }
    out = std::move(raw);
    out_name = path;
    return true;
}

static bool is_fds_buffer(const uint8_t* data, size_t size, const std::string& lower_hint) {
    if (to_lower_ext(lower_hint.c_str()) == ".fds") return true;
    if (size >= 4 && data[0] == 'F' && data[1] == 'D' && data[2] == 'S' && data[3] == 0x1A) return true;
    if (size >= 16 && std::memcmp(data + 1, "*NINTENDO-HVC*", 14) == 0) return true;
    return false;
}

static int detect_nes_platform(const uint8_t* data, size_t size, const char* name_hint) {
    std::string lower = to_lower_str(name_hint);
    std::string ext = to_lower_ext(name_hint);

    if (is_fds_buffer(data, size, lower)) {
        return STORM_PLATFORM_FDS;
    }
    if (ext == ".dendy" || lower.find("dendy") != std::string::npos || lower.find("(russia)") != std::string::npos || lower.find("[dendy]") != std::string::npos) {
        return STORM_PLATFORM_DENDY;
    }

    // Check iNES / NES 2.0 header for Vs. System, PlayChoice-10, and NESmaker Mapper 30 (UNROM 512)
    if (size >= 16 && data[0] == 'N' && data[1] == 'E' && data[2] == 'S' && data[3] == 0x1A) {
        uint8_t flags6 = data[6];
        uint8_t flags7 = data[7];
        bool is_nes2 = ((flags7 & 0x0Cu) == 0x08u);
        uint8_t console_type = flags7 & 0x03u;
        if (console_type == 1) return STORM_PLATFORM_VS_SYSTEM;
        if (console_type == 2 || (!is_nes2 && (flags7 & 0x02u) != 0)) return STORM_PLATFORM_PLAYCHOICE10;
        if (is_nes2 && console_type == 3) {
            uint8_t ext_console = data[13] & 0x0Fu;
            if (ext_console == 1) return STORM_PLATFORM_VS_SYSTEM;
            if (ext_console == 2) return STORM_PLATFORM_PLAYCHOICE10;
        }
        int mapper = ((flags6 >> 4) & 0x0F) | (flags7 & 0xF0);
        if (is_nes2) {
            mapper |= (static_cast<int>(data[8] & 0x0F) << 8);
        }
        int prg_kb = static_cast<int>(data[4]) * 16;
        int chr_kb = static_cast<int>(data[5]) * 8;
        if (mapper == 30 && prg_kb == 512 && chr_kb == 0) {
            return STORM_PLATFORM_NESMAKER;
        }
    }

    if (lower.find("playchoice") != std::string::npos || lower.find("pc10") != std::string::npos || lower.find("play choice") != std::string::npos) {
        return STORM_PLATFORM_PLAYCHOICE10;
    }
    if (lower.find("vs.") != std::string::npos || lower.find("vs_") != std::string::npos ||
        lower.find("vssystem") != std::string::npos || lower.find("vs system") != std::string::npos ||
        lower.find("(vs)") != std::string::npos) {
        return STORM_PLATFORM_VS_SYSTEM;
    }
    if (lower.find("nesmaker") != std::string::npos || lower.find("nes maker") != std::string::npos) {
        return STORM_PLATFORM_NESMAKER;
    }
    if (lower.find("famicom") != std::string::npos || lower.find("(japan)") != std::string::npos ||
        lower.find("(j)") != std::string::npos || lower.find("[j]") != std::string::npos) {
        return STORM_PLATFORM_FAMICOM;
    }
    return STORM_PLATFORM_NES;
}

static void compute_md5_hex(const uint8_t* data, size_t size, char out_hex[33]) {
    // Simple portable MD5 for ROM metadata display
    // Reuse rcheevos hash or standard RFC1321 digest
    static const uint32_t kS[64] = {
        7,12,17,22,7,12,17,22,7,12,17,22,7,12,17,22,
        5,9,14,20,5,9,14,20,5,9,14,20,5,9,14,20,
        4,11,16,23,4,11,16,23,4,11,16,23,4,11,16,23,
        6,10,15,21,6,10,15,21,6,10,15,21,6,10,15,21
    };
    static const uint32_t kK[64] = {
        0xd76aa478u,0xe8c7b756u,0x242070dbu,0xc1bdceeeu,0xf57c0fafu,0x4787c62au,0xa8304613u,0xfd469501u,
        0x698098d8u,0x8b44f7afu,0xffff5bb1u,0x895cd7beu,0x6b901122u,0xfd987193u,0xa679438eu,0x49b40821u,
        0xf61e2562u,0xc040b340u,0x265e5a51u,0xe9b6c7aau,0xd62f105du,0x02441453u,0xd8a1e681u,0xe7d3fbc8u,
        0x21e1cde6u,0xc33707d6u,0xf4d50d87u,0x455a14edu,0xa9e3e905u,0xfcefa3f8u,0x676f02d9u,0x8d2a4c8au,
        0xfffa3942u,0x8771f681u,0x6d9d6122u,0xfde5380cu,0xa4beea44u,0x4bdecfa9u,0xf6bb4b60u,0xbebfbc70u,
        0x289b7ec6u,0xeaa127fau,0xd4ef3085u,0x04881d05u,0xd9d4d039u,0xe6db99e5u,0x1fa27cf8u,0xc4ac5665u,
        0xf4292244u,0x432aff97u,0xab9423a7u,0xfc93a039u,0x655b59c3u,0x8f0ccc92u,0xffeff47du,0x85845dd1u,
        0x6fa87e4fu,0xfe2ce6e0u,0xa3014314u,0x4e0811a1u,0xf7537e82u,0xbd3af235u,0x2ad7d2bbu,0xeb86d391u
    };
    uint32_t a0 = 0x67452301u, b0 = 0xefcdab89u, c0 = 0x98badcfeu, d0 = 0x10325476u;
    uint64_t bit_len = static_cast<uint64_t>(size) * 8ULL;
    size_t padded = ((size + 8) / 64 + 1) * 64;
    std::vector<uint8_t> msg(padded, 0);
    if (size > 0) std::memcpy(msg.data(), data, size);
    msg[size] = 0x80;
    for (int i = 0; i < 8; ++i) {
        msg[padded - 8 + i] = static_cast<uint8_t>((bit_len >> (i * 8)) & 0xFFu);
    }
    for (size_t off = 0; off < padded; off += 64) {
        uint32_t M[16];
        for (int i = 0; i < 16; ++i) {
            const uint8_t* q = msg.data() + off + i * 4;
            M[i] = static_cast<uint32_t>(q[0]) | (static_cast<uint32_t>(q[1]) << 8) |
                   (static_cast<uint32_t>(q[2]) << 16) | (static_cast<uint32_t>(q[3]) << 24);
        }
        uint32_t A = a0, B = b0, C = c0, D = d0;
        for (uint32_t i = 0; i < 64; ++i) {
            uint32_t F = 0, g = 0;
            if (i < 16) { F = (B & C) | ((~B) & D); g = i; }
            else if (i < 32) { F = (D & B) | ((~D) & C); g = (5 * i + 1) % 16; }
            else if (i < 48) { F = B ^ C ^ D; g = (3 * i + 5) % 16; }
            else { F = C ^ (B | (~D)); g = (7 * i) % 16; }
            F = F + A + kK[i] + M[g];
            A = D; D = C; C = B;
            B = B + ((F << kS[i]) | (F >> (32 - kS[i])));
        }
        a0 += A; b0 += B; c0 += C; d0 += D;
    }
    uint32_t digest[4] = {a0, b0, c0, d0};
    for (int i = 0; i < 16; ++i) {
        uint8_t b = static_cast<uint8_t>((digest[i / 4] >> ((i % 4) * 8)) & 0xFFu);
        std::snprintf(out_hex + i * 2, 3, "%02x", b);
    }
    out_hex[32] = '\0';
}

void fill_rom_info(const uint8_t* data, size_t size, const char* name_hint, StormNesRomInfo* out) {
    std::memset(out, 0, sizeof(*out));
    if (!data || size == 0) return;

    int plat = detect_nes_platform(data, size, name_hint);
    out->platform = plat;
    out->rom_size = static_cast<uint32_t>(size);
    out->crc32 = storm::calc_crc32(data, size);
    compute_md5_hex(data, size, out->md5);
    std::snprintf(out->active_core, sizeof(out->active_core), "%s", STORM_CORE_BRAND_NAME);

    std::string title = basename_no_ext(name_hint);
    std::snprintf(out->title, sizeof(out->title), "%s", title.c_str());

    std::string lower = to_lower_str(name_hint);
    if (plat == STORM_PLATFORM_DENDY) {
        std::snprintf(out->region, sizeof(out->region), "PAL-D");
        out->hw_flags |= STORM_HW_PAL_TIMING;
    } else if (plat == STORM_PLATFORM_FAMICOM || plat == STORM_PLATFORM_FDS ||
               lower.find("(japan)") != std::string::npos || lower.find("(j)") != std::string::npos) {
        std::snprintf(out->region, sizeof(out->region), "JPN");
    } else if (lower.find("(europe)") != std::string::npos || lower.find("(pal)") != std::string::npos ||
               lower.find("(e)") != std::string::npos) {
        std::snprintf(out->region, sizeof(out->region), "EUR");
        out->hw_flags |= STORM_HW_PAL_TIMING;
    } else {
        std::snprintf(out->region, sizeof(out->region), "USA");
    }

    if (plat == STORM_PLATFORM_FDS) {
        out->hw_flags |= STORM_HW_FDS | STORM_HW_BATTERY | STORM_HW_EXP_AUDIO;
    } else if (plat == STORM_PLATFORM_VS_SYSTEM) {
        out->hw_flags |= STORM_HW_VS_SYSTEM;
    } else if (plat == STORM_PLATFORM_PLAYCHOICE10) {
        out->hw_flags |= STORM_HW_PLAYCHOICE;
    }

    if (size >= 16 && data[0] == 'N' && data[1] == 'E' && data[2] == 'S' && data[3] == 0x1A) {
        uint8_t prg_lo = data[4];
        uint8_t chr_lo = data[5];
        uint8_t f6 = data[6];
        uint8_t f7 = data[7];
        bool is_nes2 = ((f7 & 0x0Cu) == 0x08u);
        int mapper = ((f6 >> 4) & 0x0F) | (f7 & 0xF0);
        if (is_nes2) {
            mapper |= (static_cast<int>(data[8] & 0x0F) << 8);
        }
        out->mapper = mapper;
        out->prg_kb = static_cast<int>(prg_lo) * 16;
        out->chr_kb = static_cast<int>(chr_lo) * 8;
        if (f6 & 0x02) out->hw_flags |= STORM_HW_BATTERY;
        if (mapper == 5 || mapper == 19 || mapper == 24 || mapper == 26 || mapper == 69 || mapper == 85) {
            out->hw_flags |= STORM_HW_EXP_AUDIO;
        }
        std::snprintf(out->game_code, sizeof(out->game_code), "M%03d", mapper);
    } else if (plat == STORM_PLATFORM_FDS) {
        std::snprintf(out->game_code, sizeof(out->game_code), "FDS");
    } else {
        std::snprintf(out->game_code, sizeof(out->game_code), "NES");
    }

    if (lower.find("duck hunt") != std::string::npos || lower.find("hogan") != std::string::npos ||
        lower.find("wild gunman") != std::string::npos || lower.find("operation wolf") != std::string::npos ||
        lower.find("gumshoe") != std::string::npos) {
        out->hw_flags |= STORM_HW_ZAPPER;
    }
    if (lower.find("four score") != std::string::npos || lower.find("gauntlet ii") != std::string::npos ||
        lower.find("super spike") != std::string::npos || lower.find("nightmare on elm") != std::string::npos ||
        lower.find("micro mages") != std::string::npos || lower.find("bomberman ii") != std::string::npos) {
        out->hw_flags |= STORM_HW_FOUR_SCORE;
    }
}

bool unwrap_zip_buffer_if_needed(const uint8_t* data, size_t size, const char* virtual_name,
                                        std::vector<uint8_t>& out_bytes, std::string& out_vname) {
    out_vname = (virtual_name && virtual_name[0]) ? virtual_name : "game.nes";
    std::vector<uint8_t> raw(data, data + size);
    if (to_lower_ext(out_vname.c_str()) == ".zip" ||
        (raw.size() >= 4 && raw[0] == 0x50 && raw[1] == 0x4B && raw[2] == 0x03 && raw[3] == 0x04)) {
        std::vector<uint8_t> extracted;
        std::string inner;
        if (!extract_nes_from_zip(raw, extracted, inner)) return false;
        out_bytes = std::move(extracted);
        out_vname = std::move(inner);
    } else {
        out_bytes = std::move(raw);
    }
    return true;
}

} // namespace storm_core

using namespace storm_core;

extern "C" {

STORM_NES_API int storm_nes_load_rom_file(StormNesContext* ctx, const char* rom_path) {
    if (!ctx || !rom_path) return -1;
    std::vector<uint8_t> bytes;
    std::string vname;
    if (!load_rom_from_path(rom_path, bytes, vname)) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    ctx->save_dir = dirname_of(rom_path);
    ctx->rom_data = std::move(bytes);
    ctx->rom_virtual_name = std::move(vname);
    return init_backend_with_rom_locked(ctx);
}

STORM_NES_API int storm_nes_load_rom_fd(StormNesContext* ctx, int fd, const char* virtual_name) {
    if (!ctx || fd < 0) return -1;
    std::vector<uint8_t> raw;
#ifdef _WIN32
    struct _stat st{};
    if (_fstat(fd, &st) != 0 || st.st_size <= 0) return -1;
    raw.resize(static_cast<size_t>(st.st_size));
    _lseek(fd, 0, SEEK_SET);
    size_t got = 0;
    while (got < raw.size()) {
        int r = _read(fd, raw.data() + got, static_cast<unsigned int>(std::min<size_t>(raw.size() - got, 1u << 20)));
        if (r <= 0) break;
        got += static_cast<size_t>(r);
    }
#else
    struct stat st{};
    if (fstat(fd, &st) != 0 || st.st_size <= 0) return -1;
    raw.resize(static_cast<size_t>(st.st_size));
    size_t got = 0;
    while (got < raw.size()) {
        ssize_t r = pread(fd, raw.data() + got, raw.size() - got, static_cast<off_t>(got));
        if (r <= 0) break;
        got += static_cast<size_t>(r);
    }
#endif
    if (got == 0) return -1;
    raw.resize(got);
    std::string vname = (virtual_name && virtual_name[0]) ? virtual_name : "game.nes";
    std::vector<uint8_t> final_bytes;
    if (to_lower_ext(vname.c_str()) == ".zip") {
        std::string inner;
        if (!extract_nes_from_zip(raw, final_bytes, inner)) return -1;
        vname = std::move(inner);
    } else {
        final_bytes = std::move(raw);
    }
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    ctx->rom_data = std::move(final_bytes);
    ctx->rom_virtual_name = std::move(vname);
    return init_backend_with_rom_locked(ctx);
}

STORM_NES_API int storm_nes_load_rom_buffer(StormNesContext* ctx, const void* data, size_t size, const char* virtual_name) {
    if (!ctx || !data || size == 0) return -1;
    std::vector<uint8_t> final_bytes;
    std::string vname;
    if (!unwrap_zip_buffer_if_needed(static_cast<const uint8_t*>(data), size, virtual_name, final_bytes, vname)) {
        return -1;
    }
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    ctx->rom_data = std::move(final_bytes);
    ctx->rom_virtual_name = std::move(vname);
    return init_backend_with_rom_locked(ctx);
}

STORM_NES_API void storm_nes_unload_rom(StormNesContext* ctx) {
    if (!ctx) return;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    std::lock_guard<std::recursive_mutex> lib_lock(g_libretro_mu);
    unload_backend_locked(ctx);
    ctx->rom_data.clear();
    ctx->rom_virtual_name.clear();
}

STORM_NES_API int storm_nes_inspect_rom_file(const char* rom_path, StormNesRomInfo* out_info) {
    if (!rom_path || !out_info) return -1;
    std::vector<uint8_t> bytes;
    std::string vname;
    if (!load_rom_from_path(rom_path, bytes, vname)) return -1;
    fill_rom_info(bytes.data(), bytes.size(), vname.c_str(), out_info);
    return 0;
}

STORM_NES_API int storm_nes_inspect_rom_buffer(const void* data, size_t size, const char* virtual_name, StormNesRomInfo* out_info) {
    if (!data || size == 0 || !out_info) return -1;
    std::vector<uint8_t> final_bytes;
    std::string vname;
    if (!unwrap_zip_buffer_if_needed(static_cast<const uint8_t*>(data), size, virtual_name, final_bytes, vname)) {
        return -1;
    }
    fill_rom_info(final_bytes.data(), final_bytes.size(), vname.c_str(), out_info);
    return 0;
}

STORM_NES_API int storm_nes_get_rom_info(const StormNesContext* ctx, StormNesRomInfo* out_info) {
    if (!ctx || !out_info || !ctx->rom_loaded) return -1;
    *out_info = ctx->rom_info;
    return 0;
}

STORM_NES_API int storm_nes_apply_patch_file(StormNesContext* ctx, const char* patch_path) {
    if (!ctx || !patch_path || ctx->rom_data.empty()) return -1;
    std::vector<uint8_t> patch;
    if (!read_file_bytes(patch_path, patch)) return -1;
    std::vector<uint8_t> patched;
    if (!storm::apply_soft_patch(ctx->rom_data.data(), ctx->rom_data.size(), patch.data(), patch.size(), patched)) {
        return -1;
    }
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    ctx->rom_data = std::move(patched);
    return init_backend_with_rom_locked(ctx);
}

STORM_NES_API int storm_nes_apply_patch_buffer(const void* rom_data, size_t rom_size,
                                                const void* patch_data, size_t patch_size,
                                                uint8_t** out_patched, size_t* out_size) {
    if (!rom_data || rom_size == 0 || !patch_data || patch_size == 0 || !out_patched || !out_size) return -1;
    std::vector<uint8_t> patched;
    if (!storm::apply_soft_patch(static_cast<const uint8_t*>(rom_data), rom_size,
                                 static_cast<const uint8_t*>(patch_data), patch_size, patched)) {
        return -1;
    }
    auto* buf = static_cast<uint8_t*>(std::malloc(patched.size()));
    if (!buf) return -1;
    std::memcpy(buf, patched.data(), patched.size());
    *out_patched = buf;
    *out_size = patched.size();
    return 0;
}

STORM_NES_API void storm_nes_free_buffer(void* ptr) {
    std::free(ptr);
}

STORM_NES_API int storm_nes_save_state_file(StormNesContext* ctx, const char* path) {
    if (!ctx || !path) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    std::lock_guard<std::recursive_mutex> lib_lock(g_libretro_mu);
    if (!ctx->rom_loaded || !ctx->api) return -1;
    g_active_ctx = ctx;
    size_t sz = ctx->api->serialize_size();
    if (sz == 0) return -1;
    std::vector<uint8_t> buf(sz + 12u);
    if (!ctx->api->serialize(buf.data(), sz)) return -1;
    const uint32_t meta[2] = {static_cast<uint32_t>(sz), storm::calc_crc32(buf.data(), sz)};
    std::memcpy(&buf[sz], "STMC", 4u);
    std::memcpy(&buf[sz + 4u], meta, 8u);
    return write_file_bytes(path, buf.data(), buf.size()) ? 0 : -1;
}

STORM_NES_API int storm_nes_load_state_file(StormNesContext* ctx, const char* path) {
    if (!ctx || !path) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    if (ctx->hardcore_mode) return STORM_ERR_HARDCORE_BLOCKED;
    std::vector<uint8_t> buf;
    if (!read_file_bytes(path, buf)) return -1;
    size_t payload_sz = buf.size();
    if (buf.size() > 12u && std::memcmp(&buf[buf.size() - 12u], "STMC", 4u) == 0) {
        const size_t t = buf.size() - 12u;
        uint32_t meta[2] = {};
        std::memcpy(meta, &buf[t + 4u], 8u);
        if (static_cast<size_t>(meta[0]) != t || storm::calc_crc32(buf.data(), t) != meta[1]) return -1;
        payload_sz = t;
    }
    std::lock_guard<std::recursive_mutex> lib_lock(g_libretro_mu);
    if (!ctx->rom_loaded || !ctx->api) return -1;
    g_active_ctx = ctx;
    const bool ok = ctx->api->unserialize(buf.data(), payload_sz);
    if (ok) ctx->audio_dsp.flush_rewind_audio();
    return ok ? 0 : -1;
}

STORM_NES_API int storm_nes_save_state_buffer(StormNesContext* ctx, void* dst, size_t capacity, size_t* out_size) {
    if (!ctx || !out_size) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    std::lock_guard<std::recursive_mutex> lib_lock(g_libretro_mu);
    if (!ctx->rom_loaded || !ctx->api) return -1;
    g_active_ctx = ctx;
    size_t sz = ctx->api->serialize_size();
    *out_size = sz;
    if (!dst) return (sz > 0) ? 0 : -1;
    if (capacity < sz || sz == 0) return -1;
    return ctx->api->serialize(dst, sz) ? 0 : -1;
}

STORM_NES_API int storm_nes_load_state_buffer(StormNesContext* ctx, const void* src, size_t size) {
    if (!ctx || !src || size == 0) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    if (ctx->hardcore_mode) return STORM_ERR_HARDCORE_BLOCKED;
    std::lock_guard<std::recursive_mutex> lib_lock(g_libretro_mu);
    if (!ctx->rom_loaded || !ctx->api) return -1;
    g_active_ctx = ctx;
    return ctx->api->unserialize(src, size) ? 0 : -1;
}

STORM_NES_API int storm_nes_save_sram_file(StormNesContext* ctx, const char* path) {
    if (!ctx || !path) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    std::lock_guard<std::recursive_mutex> lib_lock(g_libretro_mu);
    if (!ctx->rom_loaded || !ctx->api) return -1;
    g_active_ctx = ctx;
    void* sram = ctx->api->get_memory_data(RETRO_MEMORY_SAVE_RAM);
    size_t sram_sz = ctx->api->get_memory_size(RETRO_MEMORY_SAVE_RAM);
    if (!sram || sram_sz == 0) return 0;
    if (!write_file_bytes(path, sram, sram_sz)) return -1;
    const auto* sp = static_cast<const uint8_t*>(sram);
    ctx->last_sram_snapshot.assign(sp, sp + sram_sz);
    ctx->sram_dirty = false;
    return 0;
}

STORM_NES_API int storm_nes_load_sram_file(StormNesContext* ctx, const char* path) {
    if (!ctx || !path) return -1;
    std::vector<uint8_t> buf;
    if (!read_file_bytes(path, buf)) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    std::lock_guard<std::recursive_mutex> lib_lock(g_libretro_mu);
    if (!ctx->rom_loaded || !ctx->api) return -1;
    g_active_ctx = ctx;
    void* sram = ctx->api->get_memory_data(RETRO_MEMORY_SAVE_RAM);
    size_t sram_sz = ctx->api->get_memory_size(RETRO_MEMORY_SAVE_RAM);
    if (!sram || sram_sz == 0) return -1;
    size_t to_copy = std::min(buf.size(), sram_sz);
    std::memcpy(sram, buf.data(), to_copy);
    ctx->last_sram_snapshot.assign(static_cast<const uint8_t*>(sram), static_cast<const uint8_t*>(sram) + sram_sz);
    ctx->sram_dirty = false;
    return 0;
}

STORM_NES_API int storm_nes_is_sram_dirty(const StormNesContext* ctx) {
    return (ctx && ctx->sram_dirty) ? 1 : 0;
}

STORM_NES_API int storm_nes_compute_ra_hash(const char* rom_path, int platform, char* out_hash_33) {
    if (!rom_path || !out_hash_33) return -1;
    std::vector<uint8_t> bytes;
    std::string vname;
    if (!load_rom_from_path(rom_path, bytes, vname)) return -1;
    return storm_nes_compute_ra_hash_buffer(bytes.data(), bytes.size(), platform, out_hash_33);
}

STORM_NES_API int storm_nes_compute_ra_hash_buffer(const void* data, size_t size, int platform, char* out_hash_33) {
    if (!data || size == 0 || !out_hash_33) return -1;
    uint32_t console_id = (platform == STORM_PLATFORM_FDS) ? RC_CONSOLE_FAMICOM_DISK_SYSTEM : RC_CONSOLE_NINTENDO;
    char hash[33] = {};
    if (rc_hash_generate_from_buffer(hash, console_id, static_cast<const uint8_t*>(data), size) != 0) {
        std::snprintf(out_hash_33, 33, "%s", hash);
        return 0;
    }
    out_hash_33[0] = '\0';
    return -1;
}

STORM_NES_API int storm_nes_get_loaded_ra_hash(const StormNesContext* ctx, char* out_hash_33) {
    if (!ctx || !out_hash_33 || !ctx->rom_loaded) return -1;
    std::snprintf(out_hash_33, 33, "%s", ctx->loaded_ra_hash);
    return ctx->loaded_ra_hash[0] ? 0 : -1;
}

} // extern "C"
