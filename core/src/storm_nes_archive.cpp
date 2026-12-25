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
    return ext == ".nes" || ext == ".fds" || ext == ".unif" || ext == ".unf" ||
           ext == ".dendy" || ext == ".nsf" || ext == ".nsfe";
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
    if (is_nsfe_magic(out_bytes.data(), out_bytes.size())) {
        std::vector<uint8_t> nsf_bytes;
        if (!convert_nsfe_to_nsf(out_bytes.data(), out_bytes.size(), nsf_bytes)) return false;
        out_bytes = std::move(nsf_bytes);
        if (to_lower_ext(out_vname.c_str()) == ".nsfe") {
            out_vname.pop_back(); // ".nsfe" -> ".nsf"
        }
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
    if (is_nsfe_magic(bytes.data(), bytes.size())) {
        std::vector<uint8_t> nsf_bytes;
        if (!convert_nsfe_to_nsf(bytes.data(), bytes.size(), nsf_bytes)) return -1;
        bytes = std::move(nsf_bytes);
        if (to_lower_ext(vname.c_str()) == ".nsfe") vname.pop_back();
    }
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
    if (is_nsfe_magic(final_bytes.data(), final_bytes.size())) {
        std::vector<uint8_t> nsf_bytes;
        if (!convert_nsfe_to_nsf(final_bytes.data(), final_bytes.size(), nsf_bytes)) return -1;
        final_bytes = std::move(nsf_bytes);
        if (to_lower_ext(vname.c_str()) == ".nsfe") vname.pop_back();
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
