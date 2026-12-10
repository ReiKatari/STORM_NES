#include "storm_nes_core.h"
#include "storm_internal.hpp"

extern "C" {
#include "libretro.h"
#include "streams/trans_stream.h"
#include "rc_hash.h"
#include "rc_consoles.h"
}

#include <algorithm>
#include <array>
#include <atomic>
#include <cctype>
#include <chrono>
#include <cmath>
#include <cstdarg>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <mutex>
#include <string>
#include <vector>

#ifdef _WIN32
#ifndef WIN32_LEAN_AND_MEAN
#define WIN32_LEAN_AND_MEAN
#endif
#include <windows.h>
#endif

// Prefixed libretro entrypoints from fceumm_core and nestopia_core
extern "C" {
void fceumm_retro_init(void);
void fceumm_retro_deinit(void);
unsigned fceumm_retro_api_version(void);
void fceumm_retro_get_system_info(struct retro_system_info* info);
void fceumm_retro_get_system_av_info(struct retro_system_av_info* info);
void fceumm_retro_set_environment(retro_environment_t cb);
void fceumm_retro_set_video_refresh(retro_video_refresh_t cb);
void fceumm_retro_set_audio_sample(retro_audio_sample_t cb);
void fceumm_retro_set_audio_sample_batch(retro_audio_sample_batch_t cb);
void fceumm_retro_set_input_poll(retro_input_poll_t cb);
void fceumm_retro_set_input_state(retro_input_state_t cb);
void fceumm_retro_set_controller_port_device(unsigned port, unsigned device);
void fceumm_retro_reset(void);
void fceumm_retro_run(void);
size_t fceumm_retro_serialize_size(void);
bool fceumm_retro_serialize(void* data, size_t size);
bool fceumm_retro_unserialize(const void* data, size_t size);
void fceumm_retro_cheat_reset(void);
void fceumm_retro_cheat_set(unsigned index, bool enabled, const char* code);
bool fceumm_retro_load_game(const struct retro_game_info* game);
bool fceumm_retro_load_game_special(unsigned game_type, const struct retro_game_info* info, size_t num_info);
void fceumm_retro_unload_game(void);
unsigned fceumm_retro_get_region(void);
void* fceumm_retro_get_memory_data(unsigned id);
size_t fceumm_retro_get_memory_size(unsigned id);

void nestopia_retro_init(void);
void nestopia_retro_deinit(void);
unsigned nestopia_retro_api_version(void);
void nestopia_retro_get_system_info(struct retro_system_info* info);
void nestopia_retro_get_system_av_info(struct retro_system_av_info* info);
void nestopia_retro_set_environment(retro_environment_t cb);
void nestopia_retro_set_video_refresh(retro_video_refresh_t cb);
void nestopia_retro_set_audio_sample(retro_audio_sample_t cb);
void nestopia_retro_set_audio_sample_batch(retro_audio_sample_batch_t cb);
void nestopia_retro_set_input_poll(retro_input_poll_t cb);
void nestopia_retro_set_input_state(retro_input_state_t cb);
void nestopia_retro_set_controller_port_device(unsigned port, unsigned device);
void nestopia_retro_reset(void);
void nestopia_retro_run(void);
size_t nestopia_retro_serialize_size(void);
bool nestopia_retro_serialize(void* data, size_t size);
bool nestopia_retro_unserialize(const void* data, size_t size);
void nestopia_retro_cheat_reset(void);
void nestopia_retro_cheat_set(unsigned index, bool enabled, const char* code);
bool nestopia_retro_load_game(const struct retro_game_info* game);
bool nestopia_retro_load_game_special(unsigned game_type, const struct retro_game_info* info, size_t num_info);
void nestopia_retro_unload_game(void);
unsigned nestopia_retro_get_region(void);
void* nestopia_retro_get_memory_data(unsigned id);
size_t nestopia_retro_get_memory_size(unsigned id);
}

namespace {

struct LibretroApi {
    void (*init)(void);
    void (*deinit)(void);
    unsigned (*api_version)(void);
    void (*get_system_info)(struct retro_system_info*);
    void (*get_system_av_info)(struct retro_system_av_info*);
    void (*set_environment)(retro_environment_t);
    void (*set_video_refresh)(retro_video_refresh_t);
    void (*set_audio_sample)(retro_audio_sample_t);
    void (*set_audio_sample_batch)(retro_audio_sample_batch_t);
    void (*set_input_poll)(retro_input_poll_t);
    void (*set_input_state)(retro_input_state_t);
    void (*set_controller_port_device)(unsigned, unsigned);
    void (*reset)(void);
    void (*run)(void);
    size_t (*serialize_size)(void);
    bool (*serialize)(void*, size_t);
    bool (*unserialize)(const void*, size_t);
    void (*cheat_reset)(void);
    void (*cheat_set)(unsigned, bool, const char*);
    bool (*load_game)(const struct retro_game_info*);
    void (*unload_game)(void);
    unsigned (*get_region)(void);
    void* (*get_memory_data)(unsigned);
    size_t (*get_memory_size)(unsigned);
};

static const LibretroApi kFceummApi = {
    fceumm_retro_init,
    fceumm_retro_deinit,
    fceumm_retro_api_version,
    fceumm_retro_get_system_info,
    fceumm_retro_get_system_av_info,
    fceumm_retro_set_environment,
    fceumm_retro_set_video_refresh,
    fceumm_retro_set_audio_sample,
    fceumm_retro_set_audio_sample_batch,
    fceumm_retro_set_input_poll,
    fceumm_retro_set_input_state,
    fceumm_retro_set_controller_port_device,
    fceumm_retro_reset,
    fceumm_retro_run,
    fceumm_retro_serialize_size,
    fceumm_retro_serialize,
    fceumm_retro_unserialize,
    fceumm_retro_cheat_reset,
    fceumm_retro_cheat_set,
    fceumm_retro_load_game,
    fceumm_retro_unload_game,
    fceumm_retro_get_region,
    fceumm_retro_get_memory_data,
    fceumm_retro_get_memory_size,
};

static const LibretroApi kNestopiaApi = {
    nestopia_retro_init,
    nestopia_retro_deinit,
    nestopia_retro_api_version,
    nestopia_retro_get_system_info,
    nestopia_retro_get_system_av_info,
    nestopia_retro_set_environment,
    nestopia_retro_set_video_refresh,
    nestopia_retro_set_audio_sample,
    nestopia_retro_set_audio_sample_batch,
    nestopia_retro_set_input_poll,
    nestopia_retro_set_input_state,
    nestopia_retro_set_controller_port_device,
    nestopia_retro_reset,
    nestopia_retro_run,
    nestopia_retro_serialize_size,
    nestopia_retro_serialize,
    nestopia_retro_unserialize,
    nestopia_retro_cheat_reset,
    nestopia_retro_cheat_set,
    nestopia_retro_load_game,
    nestopia_retro_unload_game,
    nestopia_retro_get_region,
    nestopia_retro_get_memory_data,
    nestopia_retro_get_memory_size,
};

static FILE* storm_fopen_utf8(const char* path, const char* mode) {
    if (!path || !path[0] || !mode) return nullptr;
#ifdef _WIN32
    int wlen = MultiByteToWideChar(CP_UTF8, 0, path, -1, nullptr, 0);
    int mlen = MultiByteToWideChar(CP_UTF8, 0, mode, -1, nullptr, 0);
    if (wlen > 0 && mlen > 0) {
        std::wstring wpath(static_cast<size_t>(wlen), L'\0');
        std::wstring wmode(static_cast<size_t>(mlen), L'\0');
        MultiByteToWideChar(CP_UTF8, 0, path, -1, &wpath[0], wlen);
        MultiByteToWideChar(CP_UTF8, 0, mode, -1, &wmode[0], mlen);
        FILE* f = _wfopen(wpath.c_str(), wmode.c_str());
        if (f) return f;
    }
#endif
    return std::fopen(path, mode);
}

static bool read_file_bytes(const char* path, std::vector<uint8_t>& out) {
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

static bool write_file_bytes(const char* path, const void* data, size_t size) {
    if (!path || !path[0] || !data) return false;
    FILE* f = storm_fopen_utf8(path, "wb");
    if (!f) return false;
    size_t wrote = std::fwrite(data, 1, size, f);
    std::fclose(f);
    return wrote == size;
}

static std::string to_lower_str(const char* s) {
    if (!s) return {};
    std::string out(s);
    for (char& c : out) c = static_cast<char>(std::tolower(static_cast<unsigned char>(c)));
    return out;
}

static std::string to_lower_ext(const char* path) {
    if (!path) return {};
    std::string s(path);
    auto dot = s.rfind('.');
    if (dot == std::string::npos) return {};
    return to_lower_str(s.substr(dot).c_str());
}

static std::string dirname_of(const char* path) {
    if (!path || !path[0]) return ".";
    std::string s(path);
    auto pos = s.find_last_of("/\\");
    if (pos == std::string::npos) return ".";
    if (pos == 0) return s.substr(0, 1);
    return s.substr(0, pos);
}

static std::string basename_no_ext(const char* path) {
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

// Lightweight ZIP extractor using libretro-common deflate backend
static bool extract_nes_from_zip(const std::vector<uint8_t>& zip_bytes,
                                 std::vector<uint8_t>& out_rom,
                                 std::string& out_name) {
    const uint8_t* p = zip_bytes.data();
    const size_t n = zip_bytes.size();
    size_t off = 0;
    auto rd16 = [](const uint8_t* d) -> uint16_t {
        return static_cast<uint16_t>(d[0]) | (static_cast<uint16_t>(d[1]) << 8);
    };
    auto rd32 = [](const uint8_t* d) -> uint32_t {
        return static_cast<uint32_t>(d[0]) | (static_cast<uint32_t>(d[1]) << 8) |
               (static_cast<uint32_t>(d[2]) << 16) | (static_cast<uint32_t>(d[3]) << 24);
    };

    while (off + 30 <= n) {
        if (p[off] != 0x50 || p[off + 1] != 0x4B || p[off + 2] != 0x03 || p[off + 3] != 0x04) {
            break;
        }
        uint16_t method = rd16(p + off + 8);
        uint32_t comp_sz = rd32(p + off + 18);
        uint32_t uncomp_sz = rd32(p + off + 22);
        uint16_t name_len = rd16(p + off + 26);
        uint16_t extra_len = rd16(p + off + 28);
        size_t hdr_end = off + 30 + name_len + extra_len;
        if (hdr_end > n || hdr_end + comp_sz > n) break;

        std::string ename(reinterpret_cast<const char*>(p + off + 30), name_len);
        std::string eext = to_lower_ext(ename.c_str());
        if (is_nes_rom_ext(eext) && uncomp_sz > 0 && uncomp_sz <= 16u * 1024u * 1024u) {
            const uint8_t* src = p + hdr_end;
            if (method == 0) {
                out_rom.assign(src, src + comp_sz);
                out_name = ename;
                return true;
            } else if (method == 8) {
                const struct trans_stream_backend* inflate = trans_stream_get_zlib_inflate_backend();
                if (inflate) {
                    void* st = inflate->stream_new();
                    if (st) {
                        struct Options { const char* k; const char* v; };
                        // Raw deflate (windowBits = -15) -> zlib trans_stream_deflate handles raw with "raw" or default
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
                }
            }
        }
        off = hdr_end + comp_sz;
    }
    return false;
}

static bool load_rom_from_path(const char* path, std::vector<uint8_t>& out, std::string& out_name) {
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

    // Check iNES / NES 2.0 header for Vs. System and PlayChoice-10
    if (size >= 16 && data[0] == 'N' && data[1] == 'E' && data[2] == 'S' && data[3] == 0x1A) {
        uint8_t flags7 = data[7];
        bool is_nes2 = ((flags7 & 0x0Cu) == 0x08u);
        uint8_t console_type = flags7 & 0x03u;
        if (console_type == 1) return STORM_PLATFORM_VS_SYSTEM;
        if (console_type == 2) return STORM_PLATFORM_PLAYCHOICE10;
        if (is_nes2 && console_type == 3) {
            uint8_t ext_console = data[13] & 0x0Fu;
            if (ext_console == 1) return STORM_PLATFORM_VS_SYSTEM;
            if (ext_console == 2) return STORM_PLATFORM_PLAYCHOICE10;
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

static void fill_rom_info(const uint8_t* data, size_t size, const char* name_hint, StormNesRomInfo* out) {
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

struct ActiveCheat {
    std::string name;
    std::string code;
    bool enabled = true;
};

} // namespace

struct StormNesContext {
    std::recursive_mutex core_mu;
    StormNesConfig cfg{};
    StormNesAudioConfig audio_cfg{};
    StormNesRomInfo rom_info{};

    bool rom_loaded = false;
    bool use_nestopia = false;
    const LibretroApi* api = &kFceummApi;
    std::vector<uint8_t> rom_data;
    std::string rom_virtual_name;
    std::string ext_dir;
    std::string ext_name;
    std::string ext_ext;
    retro_game_info_ext game_info_ext{};
    std::string system_dir = ".";
    std::string save_dir = ".";
    bool vars_dirty = true;

    // Video state
    int video_w = 256;
    int video_h = 240;
    float fps = 60.0988f;
    double src_sample_rate = 48000.0;
    unsigned libretro_pixfmt = RETRO_PIXEL_FORMAT_XRGB8888;
    std::vector<uint32_t> raw_rgba_buf;
    std::vector<uint32_t> pp_rgba_buf;
    std::vector<uint32_t> upscaled_rgba_buf;
    storm::VideoPostProcessor video_pp;

    // Audio & timing
    storm::AudioDsp audio_dsp;
    std::atomic<float> fast_forward{1.0f};
    int upscale_scale = 1;
    int upscale_mode = STORM_UPSCALE_NONE;
    int cpu_overclock_pct = 100;
    int frame_skip = 0;
    int frame_skip_counter = 0;
    int optimization_profile = STORM_OPT_BALANCED;
    bool user_rewind_custom = false;

    // Input state (4 players + Zapper + FDS + Mic + Coin)
    uint32_t player_keys[4] = {0, 0, 0, 0};
    float zapper_x = 0.5f;
    float zapper_y = 0.5f;
    bool zapper_pressed = false;
    bool zapper_offscreen = false;
    int fds_flip_frames = 0;
    int fds_eject_frames = 0;
    int fds_cur_disk = 0;
    int fds_cur_side = 0;
    int fds_inserted = 1;
    int coin_frames = 0;
    bool mic_pressed = false;

    // Memory map descriptors from libretro core
    std::vector<retro_memory_descriptor> mem_descs;

    // Rewind, Run-Ahead, Cheats, Search, Compiler, RA
    storm::RewindRingBuffer rewind;
    std::vector<uint8_t> scratch_state;
    std::vector<uint8_t> runahead_state;
    std::vector<ActiveCheat> cheats;
    storm::MemSearchSession mem_search;
    storm::StormCompiler compiler;
    storm::StormRaState* ra_state = nullptr;
    bool hardcore_mode = false;
    bool sram_dirty = false;
    std::vector<uint8_t> last_sram_snapshot;
    char loaded_ra_hash[33] = {};
    storm::StormNetplayTransport netplay{};
    storm::StormTripleBuffer<std::vector<uint32_t>> b2_triple_buf{};
};

namespace {

static std::recursive_mutex g_libretro_mu;
static StormNesContext* g_active_ctx = nullptr;
static StormNesContext* g_loaded_ctx = nullptr;

static void retro_log_cb(enum retro_log_level /*level*/, const char* /*fmt*/, ...) {
}

static bool get_core_variable(StormNesContext* ctx, struct retro_variable* var) {
    if (!ctx || !var || !var->key) return false;
    const char* k = var->key;
    static thread_local char val_buf[64];

    auto set_val = [&](const char* v) -> bool {
        std::snprintf(val_buf, sizeof(val_buf), "%s", v);
        var->value = val_buf;
        return true;
    };
    auto set_int = [&](int v) -> bool {
        std::snprintf(val_buf, sizeof(val_buf), "%d", std::clamp(v, 0, 100));
        var->value = val_buf;
        return true;
    };

    const bool is_dendy = (ctx->cfg.region_mode == STORM_REGION_DENDY) ||
                          (ctx->cfg.region_mode == STORM_REGION_AUTO && ctx->rom_info.platform == STORM_PLATFORM_DENDY);
    const bool is_pal = (ctx->cfg.region_mode == STORM_REGION_PAL) ||
                        (ctx->cfg.region_mode == STORM_REGION_AUTO && (ctx->rom_info.hw_flags & STORM_HW_PAL_TIMING) != 0 && !is_dendy);

    // FCEUmm variables
    if (std::strcmp(k, "fceumm_region") == 0) {
        if (is_dendy) return set_val("Dendy");
        if (is_pal) return set_val("PAL");
        if (ctx->cfg.region_mode == STORM_REGION_NTSC) return set_val("NTSC");
        return set_val("Auto");
    }
    if (std::strcmp(k, "fceumm_nospritelimit") == 0) {
        bool on = (ctx->cfg.remove_sprite_limit != 0) || (ctx->compiler.mode() == STORM_COMPILER_MAXIMUM);
        return set_val(on ? "enabled" : "disabled");
    }
    if (std::strcmp(k, "fceumm_overclocking") == 0) {
        if (ctx->cfg.overclock_mode == 1) return set_val("2x-Postrender");
        if (ctx->cfg.overclock_mode == 2) return set_val("2x-VBlank");
        if (ctx->compiler.mode() == STORM_COMPILER_PERFORMANCE && ctx->cpu_overclock_pct > 100) return set_val("2x-Postrender");
        return set_val("disabled");
    }
    if (std::strcmp(k, "fceumm_sndquality") == 0) {
        if (ctx->compiler.mode() == STORM_COMPILER_MAXIMUM) return set_val("High");
        return set_val("Low");
    }
    if (std::strcmp(k, "fceumm_apu_vrc6") == 0) return set_int((ctx->cfg.expansion_audio_vrc6 / 5) * 5);
    if (std::strcmp(k, "fceumm_apu_vrc7") == 0) return set_int((ctx->cfg.expansion_audio_vrc7 / 5) * 5);
    if (std::strcmp(k, "fceumm_apu_fds") == 0)  return set_int((ctx->cfg.expansion_audio_fds / 5) * 5);
    if (std::strcmp(k, "fceumm_apu_mmc5") == 0) return set_int((ctx->cfg.expansion_audio_mmc5 / 5) * 5);
    if (std::strcmp(k, "fceumm_apu_n163") == 0) return set_int((ctx->cfg.expansion_audio_n163 / 5) * 5);
    if (std::strcmp(k, "fceumm_zapper_mode") == 0) return set_val("touchscreen");
    if (std::strcmp(k, "fceumm_show_crosshair") == 0) {
        bool show = (ctx->cfg.zapper_mode == 1) || ((ctx->rom_info.hw_flags & STORM_HW_ZAPPER) != 0 && ctx->cfg.zapper_mode == 0);
        return set_val(show ? "enabled" : "disabled");
    }
    if (std::strcmp(k, "fceumm_overscan_v_top") == 0 || std::strcmp(k, "fceumm_overscan_v_bottom") == 0) {
        return set_val(ctx->cfg.overscan_crop ? "8" : "0");
    }
    if (std::strcmp(k, "fceumm_overscan_h_left") == 0 || std::strcmp(k, "fceumm_overscan_h_right") == 0) {
        return set_val(ctx->cfg.overscan_crop ? "8" : "0");
    }
    if (std::strcmp(k, "fceumm_palette") == 0) {
        switch (ctx->cfg.nes_palette) {
            case STORM_NES_PALETTE_SONY_CXA2025AS: return set_val("sony-cxa2025as-us");
            case STORM_NES_PALETTE_CANONICAL:      return set_val("restored-wii-vc");
            case STORM_NES_PALETTE_RGB_PPU:        return set_val("rgb");
            case STORM_NES_PALETTE_UNSATURATED:    return set_val("unsaturated-final");
            case STORM_NES_PALETTE_WAVEBEAM:       return set_val("wavebeam");
            case STORM_NES_PALETTE_SMOOTH_FBX:     return set_val("smooth-fbx");
            case STORM_NES_PALETTE_COMPOSITE:      return set_val("composite-direct-fbx");
            default:                               return set_val("default");
        }
    }

    // Nestopia variables
    if (std::strcmp(k, "nestopia_favored_system") == 0) {
        if (is_dendy) return set_val("dendy");
        if (is_pal) return set_val("pal");
        if (ctx->rom_info.platform == STORM_PLATFORM_FAMICOM || ctx->rom_info.platform == STORM_PLATFORM_FDS) return set_val("famicom");
        return set_val("ntsc");
    }
    if (std::strcmp(k, "nestopia_force_system") == 0) {
        if (ctx->cfg.region_mode == STORM_REGION_DENDY || is_dendy) return set_val("dendy");
        if (ctx->cfg.region_mode == STORM_REGION_PAL) return set_val("pal");
        if (ctx->cfg.region_mode == STORM_REGION_NTSC) return set_val("ntsc");
        return set_val("auto");
    }
    if (std::strcmp(k, "nestopia_nospritelimit") == 0) {
        return set_val(ctx->cfg.remove_sprite_limit ? "enabled" : "disabled");
    }
    if (std::strcmp(k, "nestopia_fds_auto_insert") == 0) {
        return set_val(ctx->cfg.fds_auto_insert ? "enabled" : "disabled");
    }
    if (std::strcmp(k, "nestopia_zapper_device") == 0) return set_val("pointer");
    if (std::strcmp(k, "nestopia_show_crosshair") == 0) {
        bool show = (ctx->cfg.zapper_mode == 1) || ((ctx->rom_info.hw_flags & STORM_HW_ZAPPER) != 0 && ctx->cfg.zapper_mode == 0);
        return set_val(show ? "enabled" : "disabled");
    }
    if (std::strcmp(k, "nestopia_audio_vol_vrc6") == 0) return set_int((ctx->cfg.expansion_audio_vrc6 / 10) * 10);
    if (std::strcmp(k, "nestopia_audio_vol_vrc7") == 0) return set_int((ctx->cfg.expansion_audio_vrc7 / 10) * 10);
    if (std::strcmp(k, "nestopia_audio_vol_fds") == 0)  return set_int((ctx->cfg.expansion_audio_fds / 10) * 10);
    if (std::strcmp(k, "nestopia_audio_vol_mmc5") == 0) return set_int((ctx->cfg.expansion_audio_mmc5 / 10) * 10);
    if (std::strcmp(k, "nestopia_audio_vol_n163") == 0) return set_int((ctx->cfg.expansion_audio_n163 / 10) * 10);
    if (std::strcmp(k, "nestopia_palette") == 0) {
        switch (ctx->cfg.nes_palette) {
            case STORM_NES_PALETTE_SONY_CXA2025AS: return set_val("cxa2025as");
            case STORM_NES_PALETTE_CANONICAL:      return set_val("canonical");
            case STORM_NES_PALETTE_RGB_PPU:        return set_val("rgb");
            case STORM_NES_PALETTE_UNSATURATED:    return set_val("unsaturated-v6");
            case STORM_NES_PALETTE_WAVEBEAM:       return set_val("wavebeam");
            case STORM_NES_PALETTE_SMOOTH_FBX:     return set_val("smooth-fbx");
            case STORM_NES_PALETTE_COMPOSITE:      return set_val("composite-direct-fbx");
            default:                               return set_val("consumer");
        }
    }
    if (std::strcmp(k, "nestopia_select_adapter") == 0) {
        if (ctx->cfg.four_score_mode == 1 || (ctx->rom_info.hw_flags & STORM_HW_FOUR_SCORE)) return set_val("nes");
        if (ctx->rom_info.platform == STORM_PLATFORM_FAMICOM) return set_val("famicom");
        return set_val("auto");
    }
    return false;
}

static bool RETRO_CALLCONV storm_environ_cb(unsigned cmd, void* data) {
    StormNesContext* ctx = g_active_ctx;
    switch (cmd) {
        case RETRO_ENVIRONMENT_SET_PIXEL_FORMAT: {
            if (!data) return false;
            auto fmt = *static_cast<const enum retro_pixel_format*>(data);
            if (fmt == RETRO_PIXEL_FORMAT_XRGB8888 || fmt == RETRO_PIXEL_FORMAT_RGB565 || fmt == RETRO_PIXEL_FORMAT_0RGB1555) {
                if (ctx) ctx->libretro_pixfmt = fmt;
                return true;
            }
            return false;
        }
        case RETRO_ENVIRONMENT_GET_SYSTEM_DIRECTORY: {
            if (!data) return false;
            *static_cast<const char**>(data) = ctx ? ctx->system_dir.c_str() : ".";
            return true;
        }
        case RETRO_ENVIRONMENT_GET_SAVE_DIRECTORY: {
            if (!data) return false;
            *static_cast<const char**>(data) = ctx ? ctx->save_dir.c_str() : ".";
            return true;
        }
        case RETRO_ENVIRONMENT_GET_VARIABLE: {
            if (!data) return false;
            return get_core_variable(ctx, static_cast<struct retro_variable*>(data));
        }
        case RETRO_ENVIRONMENT_GET_VARIABLE_UPDATE: {
            if (!data) return false;
            bool dirty = ctx ? ctx->vars_dirty : false;
            if (ctx) ctx->vars_dirty = false;
            *static_cast<bool*>(data) = dirty;
            return true;
        }
        case RETRO_ENVIRONMENT_GET_INPUT_BITMASKS:
            return true;
        case RETRO_ENVIRONMENT_GET_CAN_DUPE:
            if (data) *static_cast<bool*>(data) = true;
            return true;
        case RETRO_ENVIRONMENT_GET_LOG_INTERFACE:
            if (data) {
                static_cast<struct retro_log_callback*>(data)->log = retro_log_cb;
                return true;
            }
            return false;
        case RETRO_ENVIRONMENT_SET_SYSTEM_AV_INFO:
        case RETRO_ENVIRONMENT_SET_GEOMETRY: {
            if (!data || !ctx) return false;
            const auto* av = static_cast<const struct retro_system_av_info*>(data);
            if (av->geometry.base_width > 0 && av->geometry.base_height > 0) {
                ctx->video_w = static_cast<int>(av->geometry.base_width);
                ctx->video_h = static_cast<int>(av->geometry.base_height);
            }
            if (cmd == RETRO_ENVIRONMENT_SET_SYSTEM_AV_INFO) {
                if (av->timing.fps > 1.0) ctx->fps = static_cast<float>(av->timing.fps);
                if (av->timing.sample_rate > 1000.0) ctx->src_sample_rate = av->timing.sample_rate;
            }
            return true;
        }
        case RETRO_ENVIRONMENT_SET_MEMORY_MAPS: {
            if (!data || !ctx) return false;
            const auto* map = static_cast<const struct retro_memory_map*>(data);
            if (map->descriptors && map->num_descriptors > 0) {
                ctx->mem_descs.assign(map->descriptors, map->descriptors + map->num_descriptors);
            }
            return true;
        }
        case RETRO_ENVIRONMENT_GET_GAME_INFO_EXT: {
            if (!data || !ctx) return false;
            *static_cast<const struct retro_game_info_ext**>(data) = &ctx->game_info_ext;
            return true;
        }
        case RETRO_ENVIRONMENT_SET_CONTENT_INFO_OVERRIDE:
            return true;
        default:
            return false;
    }
}

static void RETRO_CALLCONV storm_video_refresh_cb(const void* data, unsigned width, unsigned height, size_t pitch) {
    StormNesContext* ctx = g_active_ctx;
    if (!ctx || !data || width == 0 || height == 0) return;
    ctx->video_w = static_cast<int>(width);
    ctx->video_h = static_cast<int>(height);
    const size_t total = static_cast<size_t>(width) * static_cast<size_t>(height);
    ctx->raw_rgba_buf.resize(total);
    uint32_t* dst = ctx->raw_rgba_buf.data();

    if (ctx->libretro_pixfmt == RETRO_PIXEL_FORMAT_XRGB8888) {
        const auto* src = static_cast<const uint8_t*>(data);
        for (unsigned y = 0; y < height; ++y) {
            const auto* srow = reinterpret_cast<const uint32_t*>(src + static_cast<size_t>(y) * pitch);
            uint32_t* drow = dst + static_cast<size_t>(y) * width;
            for (unsigned x = 0; x < width; ++x) {
                uint32_t p = srow[x]; // 0x00RRGGBB -> RGBA8888 (0xAABBGGRR in LE)
                uint32_t r = (p >> 16) & 0xFFu;
                uint32_t g = (p >> 8) & 0xFFu;
                uint32_t b = p & 0xFFu;
                drow[x] = 0xFF000000u | (b << 16) | (g << 8) | r;
            }
        }
    } else if (ctx->libretro_pixfmt == RETRO_PIXEL_FORMAT_RGB565) {
        const auto* src = static_cast<const uint8_t*>(data);
        for (unsigned y = 0; y < height; ++y) {
            const auto* srow = reinterpret_cast<const uint16_t*>(src + static_cast<size_t>(y) * pitch);
            uint32_t* drow = dst + static_cast<size_t>(y) * width;
            for (unsigned x = 0; x < width; ++x) {
                uint16_t p = srow[x];
                uint32_t r = ((p >> 11) & 0x1Fu) * 255u / 31u;
                uint32_t g = ((p >> 5) & 0x3Fu) * 255u / 63u;
                uint32_t b = (p & 0x1Fu) * 255u / 31u;
                drow[x] = 0xFF000000u | (b << 16) | (g << 8) | r;
            }
        }
    } else {
        const auto* src = static_cast<const uint8_t*>(data);
        for (unsigned y = 0; y < height; ++y) {
            const auto* srow = reinterpret_cast<const uint16_t*>(src + static_cast<size_t>(y) * pitch);
            uint32_t* drow = dst + static_cast<size_t>(y) * width;
            for (unsigned x = 0; x < width; ++x) {
                uint16_t p = srow[x];
                uint32_t r = ((p >> 10) & 0x1Fu) * 255u / 31u;
                uint32_t g = ((p >> 5) & 0x1Fu) * 255u / 31u;
                uint32_t b = (p & 0x1Fu) * 255u / 31u;
                drow[x] = 0xFF000000u | (b << 16) | (g << 8) | r;
            }
        }
    }
}

static size_t RETRO_CALLCONV storm_audio_sample_batch_cb(const int16_t* data, size_t frames) {
    StormNesContext* ctx = g_active_ctx;
    if (ctx && data && frames > 0) {
        ctx->audio_dsp.push_source_frames(data, static_cast<int>(frames), ctx->src_sample_rate, ctx->audio_cfg);
    }
    return frames;
}

static void RETRO_CALLCONV storm_audio_sample_cb(int16_t left, int16_t right) {
    int16_t buf[2] = {left, right};
    storm_audio_sample_batch_cb(buf, 1);
}

static void RETRO_CALLCONV storm_input_poll_cb(void) {
}

static uint16_t map_storm_keys_to_retro_mask(const StormNesContext* ctx, unsigned port) {
    if (!ctx || port >= 4) return 0;
    uint32_t k = ctx->player_keys[port];
    uint16_t mask = 0;
    if (k & STORM_KEY_A)      mask |= (1u << RETRO_DEVICE_ID_JOYPAD_A);
    if (k & STORM_KEY_B)      mask |= (1u << RETRO_DEVICE_ID_JOYPAD_B);
    if (k & STORM_KEY_SELECT) mask |= (1u << RETRO_DEVICE_ID_JOYPAD_SELECT);
    if (k & STORM_KEY_START)  mask |= (1u << RETRO_DEVICE_ID_JOYPAD_START);
    if (k & STORM_KEY_UP)     mask |= (1u << RETRO_DEVICE_ID_JOYPAD_UP);
    if (k & STORM_KEY_DOWN)   mask |= (1u << RETRO_DEVICE_ID_JOYPAD_DOWN);
    if (k & STORM_KEY_LEFT)   mask |= (1u << RETRO_DEVICE_ID_JOYPAD_LEFT);
    if (k & STORM_KEY_RIGHT)  mask |= (1u << RETRO_DEVICE_ID_JOYPAD_RIGHT);
    if (port == 0) {
        if ((k & STORM_KEY_DISK_FLIP) || ctx->fds_flip_frames > 0)   mask |= (1u << RETRO_DEVICE_ID_JOYPAD_L);
        if ((k & STORM_KEY_DISK_EJECT) || ctx->fds_eject_frames > 0) mask |= (1u << RETRO_DEVICE_ID_JOYPAD_R);
        if ((k & STORM_KEY_MIC) || ctx->mic_pressed)                 mask |= (1u << RETRO_DEVICE_ID_JOYPAD_L3);
        if ((k & STORM_KEY_COIN) || ctx->coin_frames > 0)            mask |= (1u << RETRO_DEVICE_ID_JOYPAD_R2);
        if (k & STORM_KEY_COIN2)                                     mask |= (1u << RETRO_DEVICE_ID_JOYPAD_L2);
    }
    return mask;
}

static int16_t RETRO_CALLCONV storm_input_state_cb(unsigned port, unsigned device, unsigned /*index*/, unsigned id) {
    StormNesContext* ctx = g_active_ctx;
    if (!ctx) return 0;
    if (device == RETRO_DEVICE_JOYPAD) {
        uint16_t m = map_storm_keys_to_retro_mask(ctx, port);
        if (id == RETRO_DEVICE_ID_JOYPAD_MASK) return static_cast<int16_t>(m);
        if (id < 16) return (m & (1u << id)) ? 1 : 0;
        return 0;
    }
    if (device == RETRO_DEVICE_POINTER) {
        float nx = std::clamp(ctx->zapper_x, 0.0f, 1.0f) * 2.0f - 1.0f;
        float ny = std::clamp(ctx->zapper_y, 0.0f, 1.0f) * 2.0f - 1.0f;
        if (id == RETRO_DEVICE_ID_POINTER_X) return static_cast<int16_t>(nx * 32767.0f);
        if (id == RETRO_DEVICE_ID_POINTER_Y) return static_cast<int16_t>(ny * 32767.0f);
        if (id == RETRO_DEVICE_ID_POINTER_PRESSED) return ctx->zapper_pressed ? 1 : 0;
        return 0;
    }
    return 0;
}

static void bind_fastmem_regions(StormNesContext* ctx) {
    ctx->compiler.fastmem().invalidate();
    if (!ctx->rom_loaded || !ctx->api) return;
    void* ram = ctx->api->get_memory_data(RETRO_MEMORY_SYSTEM_RAM);
    size_t ram_sz = ctx->api->get_memory_size(RETRO_MEMORY_SYSTEM_RAM);
    if (ram && ram_sz > 0) ctx->compiler.fastmem().bind(storm::FASTMEM_SLOT_0, ram, ram_sz);
    void* sram = ctx->api->get_memory_data(RETRO_MEMORY_SAVE_RAM);
    size_t sram_sz = ctx->api->get_memory_size(RETRO_MEMORY_SAVE_RAM);
    if (sram && sram_sz > 0) ctx->compiler.fastmem().bind(storm::FASTMEM_SLOT_1, sram, sram_sz);
    if (!ctx->rom_data.empty()) ctx->compiler.fastmem().bind(storm::FASTMEM_SLOT_5, ctx->rom_data.data(), ctx->rom_data.size());
}

static void apply_controller_ports(StormNesContext* ctx) {
    if (!ctx || !ctx->rom_loaded || !ctx->api) return;
    ctx->api->set_controller_port_device(0, RETRO_DEVICE_JOYPAD);
    bool want_zapper = (ctx->cfg.zapper_mode == 1) ||
                       (ctx->cfg.zapper_mode == 0 && (ctx->rom_info.hw_flags & STORM_HW_ZAPPER) != 0);
    if (want_zapper) {
        ctx->api->set_controller_port_device(1, RETRO_DEVICE_SUBCLASS(RETRO_DEVICE_POINTER, 0));
    } else {
        ctx->api->set_controller_port_device(1, RETRO_DEVICE_JOYPAD);
    }
    bool want_4p = (ctx->cfg.four_score_mode == 1) ||
                   (ctx->cfg.four_score_mode == 0 && (ctx->rom_info.hw_flags & STORM_HW_FOUR_SCORE) != 0);
    if (want_4p) {
        ctx->api->set_controller_port_device(2, RETRO_DEVICE_JOYPAD);
        ctx->api->set_controller_port_device(3, RETRO_DEVICE_JOYPAD);
    } else {
        ctx->api->set_controller_port_device(2, RETRO_DEVICE_NONE);
        ctx->api->set_controller_port_device(3, RETRO_DEVICE_NONE);
    }
}

static void reapply_cheats(StormNesContext* ctx) {
    if (!ctx || !ctx->rom_loaded || !ctx->api) return;
    ctx->api->cheat_reset();
    if (ctx->hardcore_mode) return;
    unsigned idx = 0;
    for (const auto& ch : ctx->cheats) {
        if (!ch.enabled) continue;
        auto lines = storm::parse_and_normalize_cheat_lines(ch.code.c_str(), ctx->rom_info.platform);
        for (const auto& line : lines) {
            ctx->api->cheat_set(idx++, true, line.code.c_str());
        }
    }
}

static void unload_backend_locked(StormNesContext* ctx) {
    if (!ctx) return;
    if (ctx->rom_loaded && ctx->api) {
        g_active_ctx = ctx;
        ctx->api->unload_game();
        ctx->api->deinit();
        if (g_loaded_ctx == ctx) g_loaded_ctx = nullptr;
    }
    ctx->rom_loaded = false;
    ctx->mem_descs.clear();
    ctx->compiler.fastmem().invalidate();
    ctx->rewind.reset();
    ctx->video_pp.reset();
    ctx->audio_dsp.reset();
    ctx->runahead_state.clear();
    ctx->last_sram_snapshot.clear();
    ctx->sram_dirty = false;
    ctx->loaded_ra_hash[0] = '\0';
}

static int init_backend_with_rom_locked(StormNesContext* ctx) {
    if (!ctx || ctx->rom_data.empty()) return -1;

    std::lock_guard<std::recursive_mutex> lib_lock(g_libretro_mu);
    if (g_loaded_ctx && g_loaded_ctx != ctx) {
        unload_backend_locked(g_loaded_ctx);
    }
    if (ctx->rom_loaded) {
        unload_backend_locked(ctx);
    }

    int mode = storm_nes_resolve_compiler_mode(ctx->cfg.compiler_mode);
    ctx->compiler.configure(true, mode);
    ctx->use_nestopia = (mode == STORM_COMPILER_ACCURACY);
    ctx->api = ctx->use_nestopia ? &kNestopiaApi : &kFceummApi;

    fill_rom_info(ctx->rom_data.data(), ctx->rom_data.size(), ctx->rom_virtual_name.c_str(), &ctx->rom_info);
    if (ctx->cfg.bios_fds_path[0]) {
        ctx->system_dir = dirname_of(ctx->cfg.bios_fds_path);
    } else if (!ctx->rom_virtual_name.empty() && ctx->rom_virtual_name.find_first_of("/\\") != std::string::npos) {
        ctx->system_dir = dirname_of(ctx->rom_virtual_name.c_str());
    }

    g_active_ctx = ctx;
    ctx->vars_dirty = true;
    ctx->libretro_pixfmt = RETRO_PIXEL_FORMAT_XRGB8888;
    ctx->api->set_environment(storm_environ_cb);
    ctx->api->set_video_refresh(storm_video_refresh_cb);
    ctx->api->set_audio_sample(storm_audio_sample_cb);
    ctx->api->set_audio_sample_batch(storm_audio_sample_batch_cb);
    ctx->api->set_input_poll(storm_input_poll_cb);
    ctx->api->set_input_state(storm_input_state_cb);
    ctx->api->init();

    ctx->ext_dir = dirname_of(ctx->rom_virtual_name.c_str());
    ctx->ext_name = basename_no_ext(ctx->rom_virtual_name.c_str());
    {
        std::string e = to_lower_ext(ctx->rom_virtual_name.c_str());
        if (!e.empty() && e[0] == '.') e = e.substr(1);
        ctx->ext_ext = e.empty() ? std::string("nes") : e;
    }
    std::memset(&ctx->game_info_ext, 0, sizeof(ctx->game_info_ext));
    ctx->game_info_ext.full_path = ctx->rom_virtual_name.c_str();
    ctx->game_info_ext.dir = ctx->ext_dir.c_str();
    ctx->game_info_ext.name = ctx->ext_name.c_str();
    ctx->game_info_ext.ext = ctx->ext_ext.c_str();
    ctx->game_info_ext.data = ctx->rom_data.data();
    ctx->game_info_ext.size = ctx->rom_data.size();
    ctx->game_info_ext.file_in_archive = false;
    ctx->game_info_ext.persistent_data = false;

    struct retro_game_info ginfo{};
    ginfo.path = ctx->rom_virtual_name.c_str();
    ginfo.data = ctx->rom_data.data();
    ginfo.size = ctx->rom_data.size();
    ginfo.meta = nullptr;

    if (!ctx->api->load_game(&ginfo)) {
        // If Nestopia failed (e.g. missing disksys.rom for FDS or unsupported mapper), fallback cleanly to FCEUmm
        if (ctx->use_nestopia) {
            ctx->api->deinit();
            ctx->use_nestopia = false;
            ctx->api = &kFceummApi;
            ctx->vars_dirty = true;
            ctx->api->set_environment(storm_environ_cb);
            ctx->api->set_video_refresh(storm_video_refresh_cb);
            ctx->api->set_audio_sample(storm_audio_sample_cb);
            ctx->api->set_audio_sample_batch(storm_audio_sample_batch_cb);
            ctx->api->set_input_poll(storm_input_poll_cb);
            ctx->api->set_input_state(storm_input_state_cb);
            ctx->api->init();
            if (!ctx->api->load_game(&ginfo)) {
                ctx->api->deinit();
                return -1;
            }
        } else {
            ctx->api->deinit();
            return -1;
        }
    }

    struct retro_system_av_info av{};
    ctx->api->get_system_av_info(&av);
    ctx->video_w = av.geometry.base_width > 0 ? static_cast<int>(av.geometry.base_width) : 256;
    ctx->video_h = av.geometry.base_height > 0 ? static_cast<int>(av.geometry.base_height) : 240;
    ctx->fps = av.timing.fps > 1.0 ? static_cast<float>(av.timing.fps) : 60.0988f;
    ctx->src_sample_rate = av.timing.sample_rate > 1000.0 ? av.timing.sample_rate : 48000.0;
    ctx->raw_rgba_buf.assign(static_cast<size_t>(ctx->video_w) * static_cast<size_t>(ctx->video_h), 0xFF000000u);

    ctx->rom_loaded = true;
    g_loaded_ctx = ctx;

    apply_controller_ports(ctx);
    bind_fastmem_regions(ctx);
    reapply_cheats(ctx);

    storm_nes_compute_ra_hash_buffer(ctx->rom_data.data(), ctx->rom_data.size(), ctx->rom_info.platform, ctx->loaded_ra_hash);

    void* sram = ctx->api->get_memory_data(RETRO_MEMORY_SAVE_RAM);
    size_t sram_sz = ctx->api->get_memory_size(RETRO_MEMORY_SAVE_RAM);
    if (sram && sram_sz > 0) {
        const auto* sp = static_cast<const uint8_t*>(sram);
        ctx->last_sram_snapshot.assign(sp, sp + sram_sz);
    }

    ctx->rewind.configure(ctx->cfg.rewind_enabled != 0 && !ctx->hardcore_mode,
                          ctx->cfg.rewind_buffer_mb, ctx->cfg.rewind_interval);
    ctx->compiler.reset_session_stats();
    return 0;
}

} // namespace

extern "C" {

STORM_NES_API const char* storm_nes_version(void) {
    return STORM_NES_VERSION_STRING;
}

STORM_NES_API StormNesContext* storm_nes_create(void) {
    auto* ctx = new StormNesContext();
    storm_nes_get_default_config(&ctx->cfg);
    ctx->ra_state = storm::ra_create();
    storm_nes_set_config(ctx, &ctx->cfg);
    return ctx;
}

STORM_NES_API void storm_nes_destroy(StormNesContext* ctx) {
    if (!ctx) return;
    ctx->netplay.stop();
    {
        std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
        std::lock_guard<std::recursive_mutex> lib_lock(g_libretro_mu);
        unload_backend_locked(ctx);
        if (ctx->ra_state) {
            storm::ra_destroy(ctx->ra_state);
            ctx->ra_state = nullptr;
        }
    }
    delete ctx;
}

STORM_NES_API void storm_nes_reset(StormNesContext* ctx) {
    if (!ctx) return;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    std::lock_guard<std::recursive_mutex> lib_lock(g_libretro_mu);
    if (ctx->rom_loaded && ctx->api) {
        g_active_ctx = ctx;
        ctx->api->reset();
        ctx->rewind.reset();
        ctx->audio_dsp.clear_ring();
        if (ctx->ra_state) storm_nes_ra_reset(ctx);
    }
}

STORM_NES_API void storm_nes_get_default_config(StormNesConfig* out_cfg) {
    if (!out_cfg) return;
    std::memset(out_cfg, 0, sizeof(*out_cfg));
    out_cfg->compiler_mode = STORM_COMPILER_BALANCED;
    out_cfg->region_mode = STORM_REGION_AUTO;
    out_cfg->nes_palette = STORM_NES_PALETTE_DEFAULT;
    out_cfg->remove_sprite_limit = 0;
    out_cfg->overclock_mode = 0;
    out_cfg->expansion_audio_vrc6 = 100;
    out_cfg->expansion_audio_vrc7 = 100;
    out_cfg->expansion_audio_fds = 100;
    out_cfg->expansion_audio_mmc5 = 100;
    out_cfg->expansion_audio_n163 = 100;
    out_cfg->four_score_mode = 0;
    out_cfg->zapper_mode = 0;
    out_cfg->fds_auto_insert = 1;
    out_cfg->overscan_crop = 0;
    out_cfg->color_correction_mode = STORM_COLOR_CORRECTION_DISABLED;
    out_cfg->video_filter = STORM_VIDEO_FILTER_NEAREST;
    out_cfg->audio_highpass_mode = STORM_AUDIO_HIGHPASS_ACCURATE;
    out_cfg->audio_interp_mode = STORM_AUDIO_INTERP_HERMITE;
    for (int i = 0; i < 6; ++i) out_cfg->channel_volumes[i] = 1.0f;
    out_cfg->master_volume = 1.0f;
    out_cfg->run_ahead_frames = 0;
    out_cfg->rewind_enabled = 1;
    out_cfg->rewind_buffer_mb = 16;
    out_cfg->rewind_interval = 1;
    out_cfg->dynamic_rate_control = 1;
    out_cfg->drc_max_skew = 0.005f;
    out_cfg->optimization_profile = STORM_OPT_BALANCED;
}

STORM_NES_API int storm_nes_set_config(StormNesContext* ctx, const StormNesConfig* cfg) {
    if (!ctx || !cfg) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);

    const int prev_mode = storm_nes_resolve_compiler_mode(ctx->cfg.compiler_mode);
    const int next_mode = storm_nes_resolve_compiler_mode(cfg->compiler_mode);
    const bool prev_nestopia = (prev_mode == STORM_COMPILER_ACCURACY);
    const bool next_nestopia = (next_mode == STORM_COMPILER_ACCURACY);

    ctx->cfg = *cfg;
    ctx->cfg.run_ahead_frames = std::clamp(ctx->cfg.run_ahead_frames, 0, 2);
    if (next_mode == STORM_COMPILER_LOW_LATENCY && ctx->cfg.run_ahead_frames == 0) {
        ctx->cfg.run_ahead_frames = 1;
    }
    ctx->cfg.rewind_buffer_mb = std::clamp(ctx->cfg.rewind_buffer_mb, 1, 128);
    ctx->cfg.rewind_interval = std::clamp(ctx->cfg.rewind_interval, 1, 60);
    ctx->cfg.master_volume = std::clamp(ctx->cfg.master_volume, 0.0f, 2.0f);
    ctx->vars_dirty = true;

    ctx->audio_cfg.highpass_mode = ctx->cfg.audio_highpass_mode;
    ctx->audio_cfg.interp_mode = ctx->cfg.audio_interp_mode;
    for (int i = 0; i < 6; ++i) ctx->audio_cfg.channel_volumes[i] = ctx->cfg.channel_volumes[i];
    ctx->audio_cfg.master_volume = ctx->cfg.master_volume;
    ctx->audio_cfg.dynamic_rate_control = ctx->cfg.dynamic_rate_control;
    ctx->audio_cfg.drc_max_skew = ctx->cfg.drc_max_skew > 0.0f ? ctx->cfg.drc_max_skew : 0.005f;
    ctx->audio_cfg.target_sample_rate = 48000;

    ctx->compiler.configure(true, next_mode);
    ctx->rewind.configure(ctx->cfg.rewind_enabled != 0 && !ctx->hardcore_mode,
                          ctx->cfg.rewind_buffer_mb, ctx->cfg.rewind_interval);

    if (ctx->rom_loaded) {
        if (prev_nestopia != next_nestopia) {
            std::vector<uint8_t> state_backup;
            size_t ssz = 0;
            if (storm_nes_save_state_buffer(ctx, nullptr, 0, &ssz) == 0 && ssz > 0) {
                state_backup.resize(ssz);
                if (storm_nes_save_state_buffer(ctx, state_backup.data(), ssz, &ssz) != 0) {
                    state_backup.clear();
                }
            }
            if (init_backend_with_rom_locked(ctx) != 0) return -1;
            // Note: FCEUmm <-> Nestopia savestates are not binary-compatible; preserve SRAM across hot switch
            (void)state_backup;
        } else {
            apply_controller_ports(ctx);
        }
    }
    return 0;
}

STORM_NES_API int storm_nes_set_audio_config(StormNesContext* ctx, const StormNesAudioConfig* cfg) {
    if (!ctx || !cfg) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    ctx->audio_cfg = *cfg;
    if (ctx->audio_cfg.target_sample_rate <= 0) ctx->audio_cfg.target_sample_rate = 48000;
    ctx->audio_dsp.set_muted(ctx->audio_cfg.master_volume <= 0.0001f);
    return 0;
}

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

STORM_NES_API int storm_nes_load_rom_buffer(StormNesContext* ctx, const void* data, size_t size, const char* virtual_name) {
    if (!ctx || !data || size == 0) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    const auto* p = static_cast<const uint8_t*>(data);
    ctx->rom_data.assign(p, p + size);
    ctx->rom_virtual_name = (virtual_name && virtual_name[0]) ? virtual_name : "game.nes";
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
    fill_rom_info(static_cast<const uint8_t*>(data), size, virtual_name ? virtual_name : "game.nes", out_info);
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

STORM_NES_API void storm_nes_set_keys(StormNesContext* ctx, uint32_t mask) {
    if (!ctx) return;
    ctx->player_keys[0] = mask;
}

STORM_NES_API void storm_nes_set_player_keys(StormNesContext* ctx, int player_0_to_3, uint32_t mask) {
    if (!ctx || player_0_to_3 < 0 || player_0_to_3 > 3) return;
    ctx->player_keys[player_0_to_3] = mask;
}

STORM_NES_API void storm_nes_set_zapper(StormNesContext* ctx, float norm_x, float norm_y, int trigger_pressed, int offscreen) {
    if (!ctx) return;
    ctx->zapper_x = std::clamp(norm_x, 0.0f, 1.0f);
    ctx->zapper_y = std::clamp(norm_y, 0.0f, 1.0f);
    ctx->zapper_pressed = (trigger_pressed != 0);
    ctx->zapper_offscreen = (offscreen != 0);
}

STORM_NES_API void storm_nes_fds_flip_side(StormNesContext* ctx) {
    if (!ctx) return;
    ctx->fds_flip_frames = 3;
    ctx->fds_cur_side ^= 1;
}

STORM_NES_API void storm_nes_fds_eject_insert(StormNesContext* ctx) {
    if (!ctx) return;
    ctx->fds_eject_frames = 3;
    ctx->fds_inserted ^= 1;
}

STORM_NES_API int storm_nes_fds_get_status(const StormNesContext* ctx, int* out_disk, int* out_side, int* out_num_disks, int* out_inserted) {
    if (!ctx || ctx->rom_info.platform != STORM_PLATFORM_FDS) return -1;
    if (out_disk) *out_disk = ctx->fds_cur_disk;
    if (out_side) *out_side = ctx->fds_cur_side;
    if (out_num_disks) *out_num_disks = 1;
    if (out_inserted) *out_inserted = ctx->fds_inserted;
    return 0;
}

STORM_NES_API void storm_nes_insert_coin(StormNesContext* ctx, int /*slot*/) {
    if (!ctx) return;
    ctx->coin_frames = 4;
}

STORM_NES_API void storm_nes_set_mic(StormNesContext* ctx, int pressed) {
    if (!ctx) return;
    ctx->mic_pressed = (pressed != 0);
}

STORM_NES_API int storm_nes_run_frame(StormNesContext* ctx) {
    if (!ctx) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    std::lock_guard<std::recursive_mutex> lib_lock(g_libretro_mu);
    if (!ctx->rom_loaded || !ctx->api) return -1;

    g_active_ctx = ctx;
    const auto t0 = std::chrono::steady_clock::now();

    if (ctx->frame_skip > 0 && (++ctx->frame_skip_counter <= ctx->frame_skip)) {
        // Still run CPU/APU frame; libretro core outputs video anyway unless skipped
    } else {
        ctx->frame_skip_counter = 0;
    }

    int ra_frames = ctx->hardcore_mode ? 0 : std::clamp(ctx->cfg.run_ahead_frames, 0, 2);
    if (ra_frames > 0) {
        size_t ssz = ctx->api->serialize_size();
        if (ssz > 0) {
            ctx->runahead_state.resize(ssz);
            if (ctx->api->serialize(ctx->runahead_state.data(), ssz)) {
                for (int i = 0; i < ra_frames; ++i) {
                    ctx->api->run();
                }
                // Keep speculative audio/video from the final run-ahead frame, then roll back state
                // and step 1 clean frame for deterministic next-frame progression
                std::vector<uint32_t> final_frame_rgba = ctx->raw_rgba_buf;
                ctx->api->unserialize(ctx->runahead_state.data(), ssz);
                ctx->api->run();
                if (final_frame_rgba.size() == ctx->raw_rgba_buf.size()) {
                    ctx->raw_rgba_buf = std::move(final_frame_rgba);
                }
            } else {
                ctx->api->run();
            }
        } else {
            ctx->api->run();
        }
    } else {
        ctx->api->run();
    }

    if (ctx->fds_flip_frames > 0) --ctx->fds_flip_frames;
    if (ctx->fds_eject_frames > 0) --ctx->fds_eject_frames;
    if (ctx->coin_frames > 0) --ctx->coin_frames;

    if (ctx->rewind.should_capture_frame()) {
        size_t ssz = ctx->api->serialize_size();
        if (ssz > 0) {
            ctx->scratch_state.resize(ssz);
            if (ctx->api->serialize(ctx->scratch_state.data(), ssz)) {
                uint64_t blocks = 0;
                ctx->rewind.push_state(ctx->scratch_state.data(), ssz, ctx->compiler.simd_active(), &blocks);
                ctx->compiler.record_rewind_blocks(blocks);
            }
        }
    }

    if (ctx->ra_state) {
        storm::ra_do_frame(ctx->ra_state, ctx);
    }

    // Track SRAM dirtiness
    void* sram = ctx->api->get_memory_data(RETRO_MEMORY_SAVE_RAM);
    size_t sram_sz = ctx->api->get_memory_size(RETRO_MEMORY_SAVE_RAM);
    if (sram && sram_sz > 0 && !ctx->sram_dirty) {
        if (ctx->last_sram_snapshot.size() != sram_sz ||
            std::memcmp(sram, ctx->last_sram_snapshot.data(), sram_sz) != 0) {
            ctx->sram_dirty = true;
        }
    }

    const auto t1 = std::chrono::steady_clock::now();
    const double us = std::chrono::duration<double, std::micro>(t1 - t0).count();
    ctx->compiler.record_frame_time_us(us);
    return 0;
}

STORM_NES_API void storm_nes_set_fast_forward(StormNesContext* ctx, float mult) {
    if (!ctx) return;
    float clamped = std::clamp(mult, 1.0f, 8.0f);
    ctx->fast_forward.store(clamped, std::memory_order_release);
    ctx->audio_dsp.set_fast_forward_mult(clamped);
}

STORM_NES_API int storm_nes_get_video_info(const StormNesContext* ctx, int* out_w, int* out_h, float* out_fps) {
    if (!ctx || !ctx->rom_loaded) return -1;
    if (out_w) *out_w = ctx->video_w;
    if (out_h) *out_h = ctx->video_h;
    if (out_fps) *out_fps = ctx->fps;
    return 0;
}

STORM_NES_API int storm_nes_copy_frame(StormNesContext* ctx, uint32_t* dst, int dst_stride_px, int pixel_format) {
    if (!ctx || !dst) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    if (!ctx->rom_loaded || ctx->raw_rgba_buf.empty()) return -1;
    const bool use_simd = ctx->compiler.simd_active();
    ctx->video_pp.process_frame(ctx->raw_rgba_buf.data(), ctx->video_w, ctx->video_h,
                                ctx->cfg.color_correction_mode, 0, ctx->cfg.video_filter,
                                false, dst, dst_stride_px, pixel_format, use_simd);
    if (use_simd) ctx->compiler.record_simd_frame();
    return 0;
}

STORM_NES_API int storm_nes_get_raw_frame_rgba(const StormNesContext* ctx, const uint32_t** out_ptr, int* out_w, int* out_h) {
    if (!ctx || !out_ptr || !ctx->rom_loaded || ctx->raw_rgba_buf.empty()) return -1;
    *out_ptr = ctx->raw_rgba_buf.data();
    if (out_w) *out_w = ctx->video_w;
    if (out_h) *out_h = ctx->video_h;
    return 0;
}

STORM_NES_API int storm_nes_read_audio(StormNesContext* ctx, int16_t* dst_interleaved, int max_frames) {
    if (!ctx || !dst_interleaved || max_frames <= 0) return 0;
    return ctx->audio_dsp.read_frames(dst_interleaved, max_frames);
}

STORM_NES_API void storm_nes_set_audio_buffer_level(StormNesContext* ctx, float fill_ratio) {
    if (!ctx) return;
    ctx->audio_dsp.set_external_fill_ratio(fill_ratio);
}

STORM_NES_API void storm_nes_set_rewind_active(StormNesContext* ctx, int active) {
    if (!ctx) return;
    ctx->audio_dsp.set_rewind_active(active != 0);
}

STORM_NES_API void storm_nes_flush_rewind_audio(StormNesContext* ctx) {
    if (!ctx) return;
    ctx->audio_dsp.flush_rewind_audio();
}

STORM_NES_API int storm_nes_save_state_file(StormNesContext* ctx, const char* path) {
    if (!ctx || !path) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    std::lock_guard<std::recursive_mutex> lib_lock(g_libretro_mu);
    if (!ctx->rom_loaded || !ctx->api) return -1;
    g_active_ctx = ctx;
    size_t sz = ctx->api->serialize_size();
    if (sz == 0) return -1;
    std::vector<uint8_t> buf(sz);
    if (!ctx->api->serialize(buf.data(), sz)) return -1;
    return write_file_bytes(path, buf.data(), sz) ? 0 : -1;
}

STORM_NES_API int storm_nes_load_state_file(StormNesContext* ctx, const char* path) {
    if (!ctx || !path) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    if (ctx->hardcore_mode) return STORM_ERR_HARDCORE_BLOCKED;
    std::vector<uint8_t> buf;
    if (!read_file_bytes(path, buf)) return -1;
    std::lock_guard<std::recursive_mutex> lib_lock(g_libretro_mu);
    if (!ctx->rom_loaded || !ctx->api) return -1;
    g_active_ctx = ctx;
    return ctx->api->unserialize(buf.data(), buf.size()) ? 0 : -1;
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

STORM_NES_API int storm_nes_rewind_step(StormNesContext* ctx) {
    if (!ctx) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    if (ctx->hardcore_mode) return STORM_ERR_HARDCORE_BLOCKED;
    std::lock_guard<std::recursive_mutex> lib_lock(g_libretro_mu);
    if (!ctx->rom_loaded || !ctx->api) return -1;
    std::vector<uint8_t> state;
    if (!ctx->rewind.pop_state(state, ctx->compiler.simd_active())) return -1;
    g_active_ctx = ctx;
    size_t expected = ctx->api->serialize_size();
    if (expected == 0 || state.size() < expected) return -1;
    if (!ctx->api->unserialize(state.data(), expected)) return -1;
    ctx->api->run();
    return 0;
}

STORM_NES_API int storm_nes_rewind_available_frames(const StormNesContext* ctx) {
    return ctx ? ctx->rewind.available_frames() : 0;
}

STORM_NES_API void storm_nes_cheats_clear(StormNesContext* ctx) {
    if (!ctx) return;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    ctx->cheats.clear();
    std::lock_guard<std::recursive_mutex> lib_lock(g_libretro_mu);
    if (ctx->rom_loaded && ctx->api) {
        g_active_ctx = ctx;
        ctx->api->cheat_reset();
    }
}

STORM_NES_API int storm_nes_cheat_add(StormNesContext* ctx, const char* name, const char* code, int enabled) {
    if (!ctx || !code || !code[0]) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    if (ctx->hardcore_mode) return STORM_ERR_HARDCORE_BLOCKED;
    ActiveCheat item;
    item.name = name ? name : "";
    item.code = code;
    item.enabled = (enabled != 0);
    ctx->cheats.push_back(std::move(item));
    std::lock_guard<std::recursive_mutex> lib_lock(g_libretro_mu);
    reapply_cheats(ctx);
    return 0;
}

STORM_NES_API size_t storm_nes_read_memory(const StormNesContext* ctx, int region, uint32_t addr, uint8_t* dst, size_t len) {
    if (!ctx || !dst || len == 0 || !ctx->rom_loaded || !ctx->api) return 0;
    const uint8_t* ptr = nullptr;
    size_t sz = 0;
    if (region == STORM_MEM_CART_ROM) {
        ptr = ctx->rom_data.data();
        sz = ctx->rom_data.size();
    } else if (region == STORM_MEM_SAVE_RAM) {
        ptr = static_cast<const uint8_t*>(ctx->api->get_memory_data(RETRO_MEMORY_SAVE_RAM));
        sz = ctx->api->get_memory_size(RETRO_MEMORY_SAVE_RAM);
    } else {
        ptr = static_cast<const uint8_t*>(ctx->api->get_memory_data(RETRO_MEMORY_SYSTEM_RAM));
        sz = ctx->api->get_memory_size(RETRO_MEMORY_SYSTEM_RAM);
    }
    if (!ptr || addr >= sz) return 0;
    size_t n = std::min(len, sz - addr);
    std::memcpy(dst, ptr + addr, n);
    return n;
}

STORM_NES_API int storm_nes_write_memory(StormNesContext* ctx, int region, uint32_t addr, const uint8_t* src, size_t len) {
    if (!ctx || !src || len == 0 || !ctx->rom_loaded || !ctx->api) return -1;
    if (ctx->hardcore_mode) return STORM_ERR_HARDCORE_BLOCKED;
    uint8_t* ptr = nullptr;
    size_t sz = 0;
    if (region == STORM_MEM_SAVE_RAM) {
        ptr = static_cast<uint8_t*>(ctx->api->get_memory_data(RETRO_MEMORY_SAVE_RAM));
        sz = ctx->api->get_memory_size(RETRO_MEMORY_SAVE_RAM);
    } else if (region == STORM_MEM_SYSTEM_RAM || region == STORM_MEM_SYSTEM_BUS) {
        ptr = static_cast<uint8_t*>(ctx->api->get_memory_data(RETRO_MEMORY_SYSTEM_RAM));
        sz = ctx->api->get_memory_size(RETRO_MEMORY_SYSTEM_RAM);
    }
    if (!ptr || addr >= sz) return -1;
    size_t n = std::min(len, sz - addr);
    std::memcpy(ptr + addr, src, n);
    return 0;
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

STORM_NES_API void storm_nes_set_upscale(StormNesContext* ctx, int scale_1_to_4, int upscale_mode) {
    if (!ctx) return;
    ctx->upscale_scale = std::clamp(scale_1_to_4, 1, 4);
    ctx->upscale_mode = std::clamp<int>(upscale_mode, STORM_UPSCALE_NONE, STORM_UPSCALE_CRT_HD);
}

STORM_NES_API int storm_nes_get_upscaled_size(const StormNesContext* ctx, int* out_w, int* out_h) {
    if (!ctx || !ctx->rom_loaded) return -1;
    int s = std::clamp(ctx->upscale_scale, 1, 4);
    if (out_w) *out_w = ctx->video_w * s;
    if (out_h) *out_h = ctx->video_h * s;
    return 0;
}

STORM_NES_API int storm_nes_copy_upscaled_frame(StormNesContext* ctx, uint32_t* dst, int dst_stride_px, int pixel_format, int* out_w, int* out_h) {
    if (!ctx || !dst || !ctx->rom_loaded || ctx->raw_rgba_buf.empty()) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    const int scale = std::clamp(ctx->upscale_scale, 1, 4);
    const int w = ctx->video_w;
    const int h = ctx->video_h;
    const bool use_simd = ctx->compiler.simd_active();
    if (scale <= 1) {
        if (out_w) *out_w = w;
        if (out_h) *out_h = h;
        return storm_nes_copy_frame(ctx, dst, dst_stride_px, pixel_format);
    }
    if (out_w) *out_w = w * scale;
    if (out_h) *out_h = h * scale;
    storm::upscale_rgba_frame_to(ctx->raw_rgba_buf.data(), w, h, scale, ctx->upscale_mode,
                                 dst, dst_stride_px, pixel_format, use_simd, ctx->upscaled_rgba_buf);
    if (use_simd) ctx->compiler.record_simd_frame();
    return 0;
}

STORM_NES_API void storm_nes_set_performance(StormNesContext* ctx, int cpu_overclock_pct, int frame_skip) {
    if (!ctx) return;
    if (ctx->hardcore_mode) cpu_overclock_pct = 100;
    ctx->cpu_overclock_pct = std::clamp(cpu_overclock_pct, 50, 400);
    ctx->frame_skip = std::clamp(frame_skip, 0, 4);
    ctx->vars_dirty = true;
}

STORM_NES_API int storm_nes_mem_search_reset(StormNesContext* ctx, int region, int value_size_bytes) {
    if (!ctx || !ctx->rom_loaded) return -1;
    if (ctx->hardcore_mode) return STORM_ERR_HARDCORE_BLOCKED;
    size_t expected = (region == STORM_MEM_SAVE_RAM) ? 0x2000u : 0x0800u;
    std::vector<uint8_t> snap(expected, 0);
    size_t got = storm_nes_read_memory(ctx, region, 0, snap.data(), snap.size());
    if (got == 0) return 0;
    snap.resize(got);
    ctx->mem_search.reset(region, value_size_bytes, snap.data(), snap.size());
    return ctx->mem_search.count();
}

STORM_NES_API int storm_nes_mem_search_filter(StormNesContext* ctx, int cmp_op, uint32_t target_value) {
    if (!ctx || !ctx->rom_loaded || !ctx->mem_search.initialized()) return -1;
    if (ctx->hardcore_mode) return STORM_ERR_HARDCORE_BLOCKED;
    size_t expected = (ctx->mem_search.region() == STORM_MEM_SAVE_RAM) ? 0x2000u : 0x0800u;
    std::vector<uint8_t> snap(expected, 0);
    size_t got = storm_nes_read_memory(ctx, ctx->mem_search.region(), 0, snap.data(), snap.size());
    if (got == 0) return 0;
    snap.resize(got);
    return ctx->mem_search.filter(cmp_op, target_value, snap.data(), snap.size());
}

STORM_NES_API int storm_nes_mem_search_get_results(const StormNesContext* ctx, uint32_t* out_addrs, uint32_t* out_vals, int max_count) {
    if (!ctx || !out_addrs || !out_vals || max_count <= 0 || !ctx->mem_search.initialized()) return 0;
    size_t expected = (ctx->mem_search.region() == STORM_MEM_SAVE_RAM) ? 0x2000u : 0x0800u;
    std::vector<uint8_t> snap(expected, 0);
    size_t got = storm_nes_read_memory(ctx, ctx->mem_search.region(), 0, snap.data(), snap.size());
    snap.resize(got);
    return ctx->mem_search.get_results(out_addrs, out_vals, max_count, snap.data(), snap.size());
}

STORM_NES_API void storm_nes_set_optimization_profile(StormNesContext* ctx, int profile) {
    if (!ctx) return;
    ctx->optimization_profile = std::clamp<int>(profile, STORM_OPT_LITE, STORM_OPT_HIGH_ACCURACY);
}

STORM_NES_API void storm_nes_set_compiler_config(StormNesContext* ctx, int enabled, int mode) {
    if (!ctx) return;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    StormNesConfig next = ctx->cfg;
    next.compiler_mode = enabled ? mode : STORM_COMPILER_LOW_LATENCY;
    storm_nes_set_config(ctx, &next);
}

STORM_NES_API int storm_nes_resolve_compiler_mode(int mode) {
    if (mode == STORM_COMPILER_AUTO) {
        bool hw_simd = false;
        storm::StormCompiler::detect_simd_backend(&hw_simd);
        return hw_simd ? STORM_COMPILER_MAXIMUM : STORM_COMPILER_BALANCED;
    }
    return std::clamp<int>(mode, STORM_COMPILER_LOW_LATENCY, STORM_COMPILER_ACCURACY);
}

STORM_NES_API int storm_nes_get_compiler_stats(const StormNesContext* ctx, StormNesCompilerStats* out_stats) {
    if (!out_stats) return -1;
    if (!ctx) {
        storm::StormCompiler::fill_static_capabilities(out_stats);
        return 0;
    }
    ctx->compiler.fill_stats(out_stats, ctx->compiler.enabled());
    return 0;
}

STORM_NES_API int storm_nes_set_hardcore_mode(StormNesContext* ctx, int enabled) {
    if (!ctx) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    bool want = (enabled != 0);
    bool was = ctx->hardcore_mode;
    ctx->hardcore_mode = want;
    if (want) {
        storm_nes_cheats_clear(ctx);
        ctx->rewind.configure(false, ctx->cfg.rewind_buffer_mb, ctx->cfg.rewind_interval);
        ctx->rewind.reset();
        ctx->cpu_overclock_pct = 100;
        ctx->mem_search = storm::MemSearchSession{};
        if (!was && ctx->rom_loaded) {
            if (init_backend_with_rom_locked(ctx) != 0) return -1;
            storm_nes_ra_reset(ctx);
            return 1;
        }
    } else {
        ctx->rewind.configure(ctx->cfg.rewind_enabled != 0, ctx->cfg.rewind_buffer_mb, ctx->cfg.rewind_interval);
    }
    return 0;
}

STORM_NES_API int storm_nes_get_hardcore_mode(const StormNesContext* ctx) {
    return (ctx && ctx->hardcore_mode) ? 1 : 0;
}


/* ==================== Step B2 Netplay & SIMD C API ==================== */

STORM_NES_API int storm_nes_netplay_start_local(StormNesContext* ctx, const char* game_title) {
    if (!ctx) return -1;
    return ctx->netplay.start_local_loopback("STORM NES", game_title ? game_title : "") ? 0 : -1;
}

STORM_NES_API int storm_nes_netplay_start_lan_host(StormNesContext* ctx, const char* game_title, const char* room_name, uint16_t tcp_port) {
    if (!ctx) return -1;
    const uint16_t port = (tcp_port == 0) ? 54325 : tcp_port;
    return ctx->netplay.start_lan_host("STORM NES", game_title ? game_title : "", room_name ? room_name : "", port) ? 0 : -1;
}

STORM_NES_API int storm_nes_netplay_start_lan_client(StormNesContext* ctx, const char* host_ip, uint16_t tcp_port) {
    if (!ctx) return -1;
    const uint16_t port = (tcp_port == 0) ? 54325 : tcp_port;
    return ctx->netplay.start_lan_client(host_ip ? host_ip : "127.0.0.1", port) ? 0 : -1;
}

STORM_NES_API int storm_nes_netplay_start_internet(StormNesContext* ctx, int mode, const char* room_code, int player_slot,
                                        const char* game_title, StormNetplayRelaySendCallback relay_cb, void* user_data) {
    if (!ctx) return -1;
    storm::StormNetplayTransport::RelaySendFn fn = nullptr;
    if (relay_cb) {
        fn = [relay_cb, user_data](const std::string& code, const storm::StormMpPacket& pkt) -> bool {
            const uint8_t* ptr = pkt.payload.empty() ? nullptr : pkt.payload.data();
            const uint16_t len = static_cast<uint16_t>(std::min<size_t>(pkt.payload.size(), 60000u));
            return relay_cb(code.c_str(), pkt.frame, pkt.channel, pkt.player_slot, pkt.flags, ptr, len, user_data) != 0;
        };
    }
    return ctx->netplay.start_internet_room(mode, room_code ? room_code : "", player_slot,
                                            "STORM NES", game_title ? game_title : "", std::move(fn)) ? 0 : -1;
}

STORM_NES_API int storm_nes_netplay_discover_lan(StormNetplayLanRoom* out_rooms, int max_rooms, int timeout_ms) {
    if (!out_rooms || max_rooms <= 0) return 0;
    auto rooms = storm::StormNetplayTransport::discover_lan_rooms(timeout_ms);
    const int n = static_cast<int>(std::min<size_t>(rooms.size(), static_cast<size_t>(max_rooms)));
    for (int i = 0; i < n; ++i) {
        std::memset(&out_rooms[i], 0, sizeof(StormNetplayLanRoom));
        std::snprintf(out_rooms[i].host_ip, sizeof(out_rooms[i].host_ip), "%s", rooms[i].host_ip.c_str());
        out_rooms[i].port = rooms[i].port;
        std::snprintf(out_rooms[i].room_name, sizeof(out_rooms[i].room_name), "%s", rooms[i].room_name.c_str());
        std::snprintf(out_rooms[i].emulator, sizeof(out_rooms[i].emulator), "%s", rooms[i].emulator.c_str());
        std::snprintf(out_rooms[i].game_title, sizeof(out_rooms[i].game_title), "%s", rooms[i].game_title.c_str());
        out_rooms[i].player_count = rooms[i].player_count;
    }
    return n;
}

STORM_NES_API int storm_nes_netplay_push_relay_packet(StormNesContext* ctx, uint32_t frame, uint16_t channel, uint8_t player_slot,
                                           uint8_t flags, const uint8_t* payload, uint16_t payload_len) {
    if (!ctx) return -1;
    storm::StormMpPacket pkt{};
    pkt.frame = frame;
    pkt.channel = channel;
    pkt.player_slot = player_slot;
    pkt.flags = flags;
    if (payload && payload_len > 0) {
        pkt.payload.assign(payload, payload + payload_len);
    }
    ctx->netplay.push_incoming_relay_packet(pkt);
    return 0;
}

STORM_NES_API int storm_nes_netplay_get_status(const StormNesContext* ctx, StormNetplayStatus* out_status) {
    if (!ctx || !out_status) return -1;
    storm::StormMpStatus st = ctx->netplay.get_status();
    std::memset(out_status, 0, sizeof(StormNetplayStatus));
    out_status->mode = st.mode;
    out_status->active = st.active ? 1 : 0;
    out_status->connected = st.connected ? 1 : 0;
    out_status->player_slot = st.player_slot;
    out_status->player_count = st.player_count;
    out_status->ping_ms = st.ping_ms;
    out_status->tx_packets = st.tx_packets;
    out_status->rx_packets = st.rx_packets;
    std::snprintf(out_status->room_code, sizeof(out_status->room_code), "%s", st.room_code.c_str());
    std::snprintf(out_status->status_text, sizeof(out_status->status_text), "%s", st.status_text.c_str());
    return 0;
}

STORM_NES_API void storm_nes_netplay_stop(StormNesContext* ctx) {
    if (!ctx) return;
    ctx->netplay.stop();
}

STORM_NES_API int storm_nes_netplay_send_input(StormNesContext* ctx, uint32_t frame, uint8_t player_slot, uint32_t pad_mask) {
    if (!ctx) return -1;
    return ctx->netplay.send_input_state(frame, player_slot, pad_mask) ? 0 : -1;
}

STORM_NES_API int storm_nes_netplay_poll_input(StormNesContext* ctx, uint32_t* out_frame, uint8_t* out_player_slot, uint32_t* out_pad_mask) {
    if (!ctx) return 0;
    uint32_t f = 0;
    uint8_t s = 0;
    uint32_t m = 0;
    if (!ctx->netplay.poll_remote_input(f, s, m)) return 0;
    if (out_frame) *out_frame = f;
    if (out_player_slot) *out_player_slot = s;
    if (out_pad_mask) *out_pad_mask = m;
    return 1;
}

STORM_NES_API int storm_nes_netplay_set_relay_info(StormNesContext* ctx, int player_count, int ping_ms) {
    if (!ctx) return -1;
    ctx->netplay.set_relay_player_count(player_count, ping_ms);
    return 0;
}

STORM_NES_API const char* storm_nes_b2_detect_simd(int* out_hw_simd) {
    bool hw = false;
    const char* name = storm::StormCompiler::detect_simd_backend(&hw);
    if (out_hw_simd) *out_hw_simd = hw ? 1 : 0;
    return name;
}

STORM_NES_API void storm_nes_b2_swizzle_rgba_to_bgra(const uint32_t* src, uint32_t* dst, int count, int use_simd) {
    storm::StormCompiler::swizzle_rgba_to_bgra(src, dst, count, use_simd != 0);
}

STORM_NES_API void storm_nes_b2_upscale_nearest(const uint32_t* src, int sw, int sh, int scale, uint32_t* dst, int dst_stride_px, int use_simd) {
    std::vector<uint32_t> scratch;
    storm::upscale_rgba_frame_to(src, sw, sh, scale, STORM_UPSCALE_NONE, dst, dst_stride_px,
                                 STORM_PIXEL_FORMAT_RGBA8888, use_simd != 0, scratch);
}

} // extern "C"

namespace storm {

StormRaState* ra_state_from_ctx(const StormNesContext* ctx) {
    return ctx ? ctx->ra_state : nullptr;
}

std::recursive_mutex& core_mutex_from_ctx(const StormNesContext* ctx) {
    return const_cast<StormNesContext*>(ctx)->core_mu;
}

bool is_hardcore_from_ctx(const StormNesContext* ctx) {
    return ctx ? ctx->hardcore_mode : false;
}

uint32_t ra_peek_core_memory(const StormNesContext* ctx, uint32_t address, uint8_t* buffer, uint32_t num_bytes) {
    if (!ctx || !ctx->rom_loaded || !ctx->api || !buffer || num_bytes == 0) return 0;
    std::memset(buffer, 0, num_bytes);

    const uint8_t* ram = static_cast<const uint8_t*>(ctx->api->get_memory_data(RETRO_MEMORY_SYSTEM_RAM));
    const size_t ram_sz = ctx->api->get_memory_size(RETRO_MEMORY_SYSTEM_RAM);
    const uint8_t* sram = static_cast<const uint8_t*>(ctx->api->get_memory_data(RETRO_MEMORY_SAVE_RAM));
    const size_t sram_sz = ctx->api->get_memory_size(RETRO_MEMORY_SAVE_RAM);

    for (uint32_t i = 0; i < num_bytes; ++i) {
        uint32_t addr = address + i;
        if (addr <= 0x1FFFu) {
            uint32_t off = addr & 0x07FFu;
            if (ram && off < ram_sz) buffer[i] = ram[off];
        } else if (addr >= 0x6000u && addr <= 0x7FFFu) {
            uint32_t off = addr - 0x6000u;
            if (sram && off < sram_sz) buffer[i] = sram[off];
        } else if (!ctx->mem_descs.empty()) {
            for (const auto& d : ctx->mem_descs) {
                if (d.ptr && addr >= d.start && addr < d.start + d.len) {
                    size_t off = d.offset + (addr - d.start);
                    buffer[i] = static_cast<const uint8_t*>(d.ptr)[off];
                    break;
                }
            }
        }
    }
    return num_bytes;
}

} // namespace storm
