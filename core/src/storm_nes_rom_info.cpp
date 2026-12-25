#include "storm_nes_core_internal.hpp"

#include <algorithm>
#include <cstdio>
#include <cstring>
#include <string>
#include <vector>

namespace storm_core {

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
    if (ext == ".nsf" || ext == ".nsfe" || is_nsf_magic(data, size) || is_nsfe_magic(data, size)) {
        return STORM_PLATFORM_NSF;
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
    } else if (plat == STORM_PLATFORM_NSF) {
        out->hw_flags |= STORM_HW_NSF;
        std::snprintf(out->game_code, sizeof(out->game_code), "NSF");
        if (is_nsf_magic(data, size) && size >= 0x80) {
            char name_buf[33] = {};
            char artist_buf[33] = {};
            std::memcpy(name_buf, data + 0x0E, 32);
            std::memcpy(artist_buf, data + 0x2E, 32);
            if (name_buf[0] && std::strcmp(name_buf, "<?>") != 0) {
                std::snprintf(out->title, sizeof(out->title), "%s", name_buf);
            }
            if (artist_buf[0] && std::strcmp(artist_buf, "<?>") != 0) {
                std::snprintf(out->maker, sizeof(out->maker), "%s", artist_buf);
            }
            if (data[0x7B] != 0) out->hw_flags |= STORM_HW_EXP_AUDIO;
            if ((data[0x7A] & 0x03u) == 1u) {
                std::snprintf(out->region, sizeof(out->region), "EUR");
                out->hw_flags |= STORM_HW_PAL_TIMING;
            }
        } else if (is_nsfe_magic(data, size)) {
            std::string nsfe_title, nsfe_artist;
            uint8_t nsfe_region = 0, nsfe_chips = 0;
            parse_nsfe_metadata(data, size, nsfe_title, nsfe_artist, nsfe_region, nsfe_chips);
            if (!nsfe_title.empty()) std::snprintf(out->title, sizeof(out->title), "%s", nsfe_title.c_str());
            if (!nsfe_artist.empty()) std::snprintf(out->maker, sizeof(out->maker), "%s", nsfe_artist.c_str());
            if (nsfe_chips != 0) out->hw_flags |= STORM_HW_EXP_AUDIO;
            if (nsfe_region == 1u) {
                std::snprintf(out->region, sizeof(out->region), "EUR");
                out->hw_flags |= STORM_HW_PAL_TIMING;
            }
        }
        return;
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

} // namespace storm_core
