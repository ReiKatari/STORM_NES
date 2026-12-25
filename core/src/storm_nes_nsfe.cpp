#include "storm_nes_core_internal.hpp"

#include <algorithm>
#include <cstring>

namespace storm_core {

bool is_nsfe_magic(const uint8_t* data, size_t size) {
    return data && size >= 4 &&
           data[0] == 'N' && data[1] == 'S' && data[2] == 'F' && data[3] == 'E';
}

bool is_nsf_magic(const uint8_t* data, size_t size) {
    return data && size >= 5 &&
           data[0] == 'N' && data[1] == 'E' && data[2] == 'S' && data[3] == 'M' && data[4] == 0x1Au;
}

static uint16_t read_le16_u(const uint8_t* p) {
    return static_cast<uint16_t>(p[0]) | (static_cast<uint16_t>(p[1]) << 8);
}

static uint32_t read_le32_u(const uint8_t* p) {
    return static_cast<uint32_t>(p[0]) | (static_cast<uint32_t>(p[1]) << 8) |
           (static_cast<uint32_t>(p[2]) << 16) | (static_cast<uint32_t>(p[3]) << 24);
}

static void copy_cstr_padded32(uint8_t dst[32], const char* src, size_t avail) {
    std::memset(dst, 0, 32);
    if (!src || avail == 0) return;
    const size_t n = std::min<size_t>(31u, strnlen(src, avail));
    std::memcpy(dst, src, n);
}

// Converts an NSFE chunked container into a standard 0x80-byte NESM\x1a NSF image
// so both FCEUmm (src/nsf.c) and Nestopia (NstNsf.cpp) play .nsfe natively.
bool convert_nsfe_to_nsf(const uint8_t* data, size_t size,
                                std::vector<uint8_t>& out_nsf,
                                std::string* out_title,
                                std::string* out_artist) {
    if (!is_nsfe_magic(data, size)) return false;

    uint8_t header[0x80];
    std::memset(header, 0, sizeof(header));
    std::memcpy(header, "NESM\x1a", 5);
    header[0x05] = 0x01; // Version 1
    header[0x06] = 0x01; // Default total songs
    header[0x07] = 0x01; // Default starting song (1-based)
    // Default NTSC / PAL frame speeds (microseconds)
    header[0x6E] = 0x1A; header[0x6F] = 0x41; // 16666 us (60 Hz)
    header[0x78] = 0x20; header[0x79] = 0x4E; // 20000 us (50 Hz)

    bool has_info = false;
    bool has_data = false;
    const uint8_t* music_data = nullptr;
    size_t music_size = 0;

    size_t pos = 4;
    while (pos + 8 <= size) {
        const uint32_t clen = read_le32_u(data + pos);
        const uint8_t* cid = data + pos + 4;
        pos += 8;
        if (clen > size - pos) break;
        const uint8_t* cdata = data + pos;

        if (std::memcmp(cid, "INFO", 4) == 0 && clen >= 8) {
            const uint16_t load_addr = read_le16_u(cdata + 0);
            const uint16_t init_addr = read_le16_u(cdata + 2);
            const uint16_t play_addr = read_le16_u(cdata + 4);
            const uint8_t region_flags = cdata[6];
            const uint8_t chip_flags = cdata[7];
            const uint8_t total_songs = (clen >= 9 && cdata[8] > 0) ? cdata[8] : 1u;
            const uint8_t start_song_0 = (clen >= 10) ? cdata[9] : 0u;

            header[0x06] = total_songs;
            header[0x07] = static_cast<uint8_t>(std::min<unsigned>(total_songs, start_song_0 + 1u));
            header[0x08] = static_cast<uint8_t>(load_addr & 0xFFu);
            header[0x09] = static_cast<uint8_t>((load_addr >> 8) & 0xFFu);
            header[0x0A] = static_cast<uint8_t>(init_addr & 0xFFu);
            header[0x0B] = static_cast<uint8_t>((init_addr >> 8) & 0xFFu);
            header[0x0C] = static_cast<uint8_t>(play_addr & 0xFFu);
            header[0x0D] = static_cast<uint8_t>((play_addr >> 8) & 0xFFu);
            header[0x7A] = region_flags & 0x03u;
            header[0x7B] = chip_flags & 0x3Fu;
            has_info = true;
        } else if (std::memcmp(cid, "BANK", 4) == 0 && clen > 0) {
            const size_t nbank = std::min<size_t>(8u, clen);
            std::memcpy(header + 0x70, cdata, nbank);
        } else if (std::memcmp(cid, "DATA", 4) == 0) {
            music_data = cdata;
            music_size = clen;
            has_data = (clen > 0);
        } else if (std::memcmp(cid, "auth", 4) == 0 && clen > 0) {
            size_t off = 0;
            int field = 0;
            while (off < clen && field < 3) {
                const char* s = reinterpret_cast<const char*>(cdata + off);
                const size_t slen = strnlen(s, clen - off);
                if (field == 0) {
                    copy_cstr_padded32(header + 0x0E, s, slen);
                    if (out_title && slen > 0) out_title->assign(s, slen);
                } else if (field == 1) {
                    copy_cstr_padded32(header + 0x2E, s, slen);
                    if (out_artist && slen > 0) out_artist->assign(s, slen);
                } else if (field == 2) {
                    copy_cstr_padded32(header + 0x4E, s, slen);
                }
                off += slen + 1;
                ++field;
            }
        } else if (std::memcmp(cid, "NEND", 4) == 0) {
            break;
        }
        pos += clen;
    }

    if (!has_info || !has_data || !music_data || music_size == 0) return false;
    out_nsf.resize(sizeof(header) + music_size);
    std::memcpy(out_nsf.data(), header, sizeof(header));
    std::memcpy(out_nsf.data() + sizeof(header), music_data, music_size);
    return true;
}

void parse_nsfe_metadata(const uint8_t* data, size_t size,
                                std::string& out_title, std::string& out_artist,
                                uint8_t& out_region, uint8_t& out_chips) {
    out_title.clear();
    out_artist.clear();
    out_region = 0;
    out_chips = 0;
    if (!is_nsfe_magic(data, size)) return;
    size_t pos = 4;
    while (pos + 8 <= size) {
        const uint32_t clen = read_le32_u(data + pos);
        const uint8_t* cid = data + pos + 4;
        pos += 8;
        if (clen > size - pos) break;
        const uint8_t* cdata = data + pos;
        if (std::memcmp(cid, "INFO", 4) == 0 && clen >= 8) {
            out_region = cdata[6] & 0x03u;
            out_chips = cdata[7] & 0x3Fu;
        } else if (std::memcmp(cid, "auth", 4) == 0 && clen > 0) {
            size_t off = 0;
            int field = 0;
            while (off < clen && field < 2) {
                const char* s = reinterpret_cast<const char*>(cdata + off);
                const size_t slen = strnlen(s, clen - off);
                if (field == 0) out_title.assign(s, slen);
                else if (field == 1) out_artist.assign(s, slen);
                off += slen + 1;
                ++field;
            }
        } else if (std::memcmp(cid, "NEND", 4) == 0) {
            break;
        }
        pos += clen;
    }
}

} // namespace storm_core
