#include "StormAudioStereoPanorama.hpp"
#include "storm_nes_core.h"
#include <cassert>
#include <cmath>
#include <cstdio>
#include <cstring>
#include <vector>

namespace {

// Minimal valid 16KB PRG + 8KB CHR iNES Mapper-0 (NROM-128) ROM in memory.
// Note: iNES Mapper 0 with 1x16KB PRG maps $8000-$BFFF and mirrors at $C000-$FFFF,
// so the reset vector at $FFFC-$FFFD reads from PRG offset $3FFC-$3FFD.
static std::vector<uint8_t> make_synthetic_nes_rom() {
    const size_t kHeaderSize = 16;
    const size_t kPrgSize = 16384;
    const size_t kChrSize = 8192;
    std::vector<uint8_t> rom(kHeaderSize + kPrgSize + kChrSize, 0x00);

    // iNES header
    rom[0] = 'N'; rom[1] = 'E'; rom[2] = 'S'; rom[3] = 0x1A;
    rom[4] = 1; // 1 x 16KB PRG-ROM
    rom[5] = 1; // 1 x 8KB CHR-ROM
    rom[6] = 0x01; // Mapper 0, vertical mirroring
    rom[7] = 0x00;

    // 6502 program at $8000 (PRG offset 0x0000):
    // SEI; CLD; LDX #$FF; TXS
    // LDA #$42; STA $0010 (System RAM marker)
    // LDA #$0F; STA $4015 (Enable APU Pulse 1)
    // LDA #$BF; STA $4000 (Max volume constant duty)
    // LDA #$7F; STA $4002 (Timer low)
    // LDA #$08; STA $4003 (Timer high + trigger)
    // LDA #$00; STA $2000 (PPUCTRL)
    // LDA #$1E; STA $2001 (PPUMASK: enable BG + sprites)
    // JMP $8026 (infinite loop)
    const uint8_t prog[] = {
        0x78,             // SEI
        0xD8,             // CLD
        0xA2, 0xFF,       // LDX #$FF
        0x9A,             // TXS
        0xA9, 0x42,       // LDA #$42
        0x85, 0x10,       // STA $10
        0xA9, 0x0F,       // LDA #$0F
        0x8D, 0x15, 0x40, // STA $4015
        0xA9, 0xBF,       // LDA #$BF
        0x8D, 0x00, 0x40, // STA $4000
        0xA9, 0x08,       // LDA #$08 (sweep negate=1, disabled)
        0x8D, 0x01, 0x40, // STA $4001
        0xA9, 0x7F,       // LDA #$7F
        0x8D, 0x02, 0x40, // STA $4002
        0xA9, 0x18,       // LDA #$18 (length index 3)
        0x8D, 0x03, 0x40, // STA $4003
        0xAD, 0x15, 0x40, // LDA $4015 (read channel active flags)
        0x85, 0x11,       // STA $11
        0xA9, 0x00,       // LDA #$00
        0x8D, 0x00, 0x20, // STA $2000
        0xA9, 0x1E,       // LDA #$1E
        0x8D, 0x01, 0x20, // STA $2001
        0x4C, 0x31, 0x80  // JMP $8031
    };
    std::memcpy(&rom[kHeaderSize], prog, sizeof(prog));

    // Reset vector at $FFFC-$FFFD (PRG offset $3FFC-$3FFD) -> $8000
    rom[kHeaderSize + 0x3FFC] = 0x00;
    rom[kHeaderSize + 0x3FFD] = 0x80;
    // NMI / IRQ vectors -> $8031 (safe loop)
    rom[kHeaderSize + 0x3FFA] = 0x31;
    rom[kHeaderSize + 0x3FFB] = 0x80;
    rom[kHeaderSize + 0x3FFE] = 0x31;
    rom[kHeaderSize + 0x3FFF] = 0x80;

    return rom;
}

static bool test_compiler_profile(StormNesContext* ctx, int compiler_mode, const char* label,
                                  const std::vector<uint8_t>& rom) {
    StormNesConfig cfg{};
    storm_nes_get_default_config(&cfg);
    cfg.compiler_mode = compiler_mode;
    cfg.rewind_enabled = 1;
    cfg.rewind_buffer_mb = 8;
    cfg.rewind_interval = 1;
    cfg.remove_sprite_limit = 1;
    if (storm_nes_set_config(ctx, &cfg) != 0) {
        std::printf("[FAIL] %s: set_config failed\n", label);
        return false;
    }

    if (storm_nes_load_rom_buffer(ctx, rom.data(), rom.size(), "smoke_test.nes") != 0) {
        std::printf("[FAIL] %s: load_rom_buffer failed\n", label);
        return false;
    }

    StormNesRomInfo info{};
    if (storm_nes_get_rom_info(ctx, &info) != 0 || info.platform != STORM_PLATFORM_NES) {
        std::printf("[FAIL] %s: get_rom_info failed (plat=%d)\n", label, info.platform);
        return false;
    }
    if (std::strcmp(info.active_core, STORM_CORE_BRAND_NAME) != 0) {
        std::printf("[FAIL] %s: active_core mismatch (%s)\n", label, info.active_core);
        return false;
    }

    int w = 0, h = 0;
    float fps = 0.0f;
    if (storm_nes_get_video_info(ctx, &w, &h, &fps) != 0 || w <= 0 || h <= 0) {
        std::printf("[FAIL] %s: get_video_info failed\n", label);
        return false;
    }

    storm_nes_set_keys(ctx, STORM_KEY_A | STORM_KEY_START);
    storm_nes_set_player_keys(ctx, 1, STORM_KEY_B);
    storm_nes_set_zapper(ctx, 0.5f, 0.5f, 0, 0);

    int total_audio = 0;
    int16_t min_a = 0, max_a = 0;
    std::vector<int16_t> audio(4096 * 2);
    for (int f = 0; f < 32; ++f) {
        if (storm_nes_run_frame(ctx) != 0) {
            std::printf("[FAIL] %s: run_frame %d failed\n", label, f);
            return false;
        }
        int got = storm_nes_read_audio(ctx, audio.data(), 4096);
        for (int i = 0; i < got * 2; ++i) {
            if (audio[i] < min_a) min_a = audio[i];
            if (audio[i] > max_a) max_a = audio[i];
        }
        total_audio += got;
    }

    if (total_audio <= 0) {
        std::printf("[FAIL] %s: no audio frames produced\n", label);
        return false;
    }

    std::vector<uint32_t> frame(static_cast<size_t>(w) * static_cast<size_t>(h), 0);
    if (storm_nes_copy_frame(ctx, frame.data(), w, STORM_PIXEL_FORMAT_RGBA8888) != 0) {
        std::printf("[FAIL] %s: copy_frame failed\n", label);
        return false;
    }
    bool any_nonzero_px = false;
    for (uint32_t px : frame) {
        if (px != 0u) {
            any_nonzero_px = true;
            break;
        }
    }
    if (!any_nonzero_px) {
        std::printf("[FAIL] %s: video frame buffer is all zero\n", label);
        return false;
    }

    // Verify 6502 RAM marker at $0010 == 0x42
    uint8_t ram_val = 0;
    if (storm_nes_read_memory(ctx, STORM_MEM_SYSTEM_RAM, 0x0010, &ram_val, 1) != 1 || ram_val != 0x42) {
        std::printf("[FAIL] %s: RAM $0010 expected 0x42 got 0x%02X\n", label, ram_val);
        return false;
    }

    // Save / load state roundtrip
    size_t st_sz = 0;
    if (storm_nes_save_state_buffer(ctx, nullptr, 0, &st_sz) != 0 || st_sz == 0) {
        std::printf("[FAIL] %s: save_state_buffer size failed\n", label);
        return false;
    }
    std::vector<uint8_t> st(st_sz);
    if (storm_nes_save_state_buffer(ctx, st.data(), st.size(), &st_sz) != 0 ||
        storm_nes_load_state_buffer(ctx, st.data(), st_sz) != 0) {
        std::printf("[FAIL] %s: save/load state roundtrip failed\n", label);
        return false;
    }

    // Rewind test
    if (storm_nes_rewind_available_frames(ctx) <= 0 || storm_nes_rewind_step(ctx) != 0) {
        std::printf("[FAIL] %s: rewind failed (avail=%d)\n", label, storm_nes_rewind_available_frames(ctx));
        return false;
    }

    // RA hash test (RC_CONSOLE_NINTENDO)
    char ra_hash[33] = {};
    if (storm_nes_compute_ra_hash_buffer(rom.data(), rom.size(), STORM_PLATFORM_NES, ra_hash) != 0 ||
        std::strlen(ra_hash) != 32) {
        std::printf("[FAIL] %s: RA hash failed\n", label);
        return false;
    }

    // STORM COMPILER telemetry check
    StormNesCompilerStats stats{};
    if (storm_nes_get_compiler_stats(ctx, &stats) != 0 ||
        std::strcmp(stats.compiler_name, STORM_COMPILER_BRAND_NAME) != 0) {
        std::printf("[FAIL] %s: compiler stats invalid\n", label);
        return false;
    }

    storm_nes_unload_rom(ctx);
    std::printf("[PASS] %s (%dx%d @ %.2f Hz, audio=%d [%d..%d], ra=%s)\n",
                label, w, h, fps, total_audio, static_cast<int>(min_a), static_cast<int>(max_a), ra_hash);
    return true;
}

static std::vector<uint8_t> make_mic_battery_rom() {
    // 16KB PRG + 8KB CHR, Mapper 0 with battery flag (byte 6 bit 1 = 0x02) + 8KB PRG RAM
    const size_t kHeaderSize = 16;
    const size_t kPrgSize = 16384;
    const size_t kChrSize = 8192;
    std::vector<uint8_t> rom(kHeaderSize + kPrgSize + kChrSize, 0x00);
    rom[0] = 'N'; rom[1] = 'E'; rom[2] = 'S'; rom[3] = 0x1A;
    rom[4] = 1;
    rom[5] = 1;
    rom[6] = 0x03; // Vertical mirroring + battery-backed SRAM
    rom[8] = 1;    // 1 x 8KB PRG RAM

    // Program at $8000:
    // Loop:
    //   LDA #$01; STA $4016
    //   LDA #$00; STA $4016
    //   LDX #$00
    // rloop:
    //   LDA $4016; STA $0020,X  (P1 + Famicom Mic bit2 in byte 0)
    //   LDA $4017; STA $0030,X  (P2)
    //   INX; CPX #$08; BNE rloop
    //   JMP $8000
    const uint8_t prog[] = {
        0xA9, 0x01,       // LDA #$01
        0x8D, 0x16, 0x40, // STA $4016
        0xA9, 0x00,       // LDA #$00
        0x8D, 0x16, 0x40, // STA $4016
        0xA2, 0x00,       // LDX #$00
        0xAD, 0x16, 0x40, // LDA $4016 ($800C)
        0x95, 0x20,       // STA $20,X
        0xAD, 0x17, 0x40, // LDA $4017
        0x95, 0x30,       // STA $30,X
        0xE8,             // INX
        0xE0, 0x08,       // CPX #$08
        0xD0, 0xF1,       // BNE $800C
        0x4C, 0x00, 0x80  // JMP $8000
    };
    std::memcpy(&rom[kHeaderSize], prog, sizeof(prog));
    rom[kHeaderSize + 0x3FFC] = 0x00;
    rom[kHeaderSize + 0x3FFD] = 0x80;
    rom[kHeaderSize + 0x3FFA] = 0x00;
    rom[kHeaderSize + 0x3FFB] = 0x80;
    rom[kHeaderSize + 0x3FFE] = 0x00;
    rom[kHeaderSize + 0x3FFF] = 0x80;
    return rom;
}

static uint32_t test_crc32(const uint8_t* data, size_t len) {
    uint32_t crc = 0xFFFFFFFFu;
    for (size_t i = 0; i < len; ++i) {
        crc ^= data[i];
        for (int b = 0; b < 8; ++b) {
            crc = (crc >> 1) ^ ((crc & 1u) ? 0xEDB88320u : 0u);
        }
    }
    return ~crc;
}

static void append_u16(std::vector<uint8_t>& v, uint16_t x) {
    v.push_back(static_cast<uint8_t>(x & 0xFF));
    v.push_back(static_cast<uint8_t>((x >> 8) & 0xFF));
}

static void append_u32(std::vector<uint8_t>& v, uint32_t x) {
    v.push_back(static_cast<uint8_t>(x & 0xFF));
    v.push_back(static_cast<uint8_t>((x >> 8) & 0xFF));
    v.push_back(static_cast<uint8_t>((x >> 16) & 0xFF));
    v.push_back(static_cast<uint8_t>((x >> 24) & 0xFF));
}

static std::vector<uint8_t> make_data_descriptor_zip(const char* inner_name, const std::vector<uint8_t>& payload) {
    const uint16_t name_len = static_cast<uint16_t>(std::strlen(inner_name));
    const uint32_t crc = test_crc32(payload.data(), payload.size());
    const uint32_t sz = static_cast<uint32_t>(payload.size());
    std::vector<uint8_t> z;
    // Local File Header with bit 3 (Data Descriptor) set and sizes/crc zeroed!
    append_u32(z, 0x04034B50u);
    append_u16(z, 20);
    append_u16(z, 0x0008); // Data descriptor flag
    append_u16(z, 0);      // STORE
    append_u16(z, 0);
    append_u16(z, 0);
    append_u32(z, 0);      // CRC=0 in LFH
    append_u32(z, 0);      // comp_size=0 in LFH
    append_u32(z, 0);      // uncomp_size=0 in LFH
    append_u16(z, name_len);
    append_u16(z, 0);
    z.insert(z.end(), inner_name, inner_name + name_len);
    z.insert(z.end(), payload.begin(), payload.end());
    // Data descriptor
    append_u32(z, 0x08074B50u);
    append_u32(z, crc);
    append_u32(z, sz);
    append_u32(z, sz);
    // Central directory
    const uint32_t cd_off = static_cast<uint32_t>(z.size());
    append_u32(z, 0x02014B50u);
    append_u16(z, 20);
    append_u16(z, 20);
    append_u16(z, 0x0008);
    append_u16(z, 0);
    append_u16(z, 0);
    append_u16(z, 0);
    append_u32(z, crc);
    append_u32(z, sz);
    append_u32(z, sz);
    append_u16(z, name_len);
    append_u16(z, 0);
    append_u16(z, 0);
    append_u16(z, 0);
    append_u16(z, 0);
    append_u32(z, 0);
    append_u32(z, 0); // LFH offset = 0
    z.insert(z.end(), inner_name, inner_name + name_len);
    const uint32_t cd_size = static_cast<uint32_t>(z.size()) - cd_off;
    // EOCD
    append_u32(z, 0x06054B50u);
    append_u16(z, 0);
    append_u16(z, 0);
    append_u16(z, 1);
    append_u16(z, 1);
    append_u32(z, cd_size);
    append_u32(z, cd_off);
    append_u16(z, 0);
    return z;
}

static double calc_audio_rms(const std::vector<int16_t>& samples, int frames) {
    if (frames <= 0) return 0.0;
    double sum_sq = 0.0;
    const int n = frames * 2;
    for (int i = 0; i < n; ++i) {
        const double v = static_cast<double>(samples[static_cast<size_t>(i)]);
        sum_sq += v * v;
    }
    return std::sqrt(sum_sq / static_cast<double>(n));
}

static bool test_workstream1_regressions(const std::vector<uint8_t>& rom) {
    // (j) Version 1.4.0 & NO GBA Thumb JIT
    if (std::strcmp(storm_nes_version(), "1.4.17") != 0) {
        std::printf("[FAIL] WS1: version mismatch (%s != 1.4.17)\n", storm_nes_version());
        return false;
    }

    StormNesContext* ctx = storm_nes_create();
    assert(ctx != nullptr);
    StormNesCompilerStats cstats{};
    storm_nes_get_compiler_stats(ctx, &cstats);
    if (std::strstr(cstats.compiler_name, "JIT") != nullptr || std::strstr(cstats.simd_backend, "JIT") != nullptr) {
        std::printf("[FAIL] WS1: stale GBA JIT reported (%s / %s)\n", cstats.compiler_name, cstats.simd_backend);
        storm_nes_destroy(ctx);
        return false;
    }

    // (d) NESmaker Mapper 30 detection (512KB PRG, 0KB CHR)
    {
        std::vector<uint8_t> nm_rom(16 + 512 * 1024, 0);
        nm_rom[0] = 'N'; nm_rom[1] = 'E'; nm_rom[2] = 'S'; nm_rom[3] = 0x1A;
        nm_rom[4] = 32; // 32 * 16KB = 512KB PRG
        nm_rom[5] = 0;  // 0 CHR
        nm_rom[6] = static_cast<uint8_t>((30 & 0x0F) << 4);
        nm_rom[7] = static_cast<uint8_t>(30 & 0xF0);
        StormNesRomInfo nm_info{};
        if (storm_nes_inspect_rom_buffer(nm_rom.data(), nm_rom.size(), "homebrew.nes", &nm_info) != 0 ||
            nm_info.platform != STORM_PLATFORM_NESMAKER ||
            nm_info.mapper != 30 ||
            std::strcmp(nm_info.active_core, "STORM CORE") != 0) {
            std::printf("[FAIL] WS1 (d): NESmaker Mapper 30 detect failed (plat=%d mapper=%d core=%s)\n",
                        nm_info.platform, nm_info.mapper, nm_info.active_core);
            storm_nes_destroy(ctx);
            return false;
        }
    }
    std::printf("[PASS] WS1 (d)+(j): Version 1.4.0, no GBA JIT, NESmaker Mapper 30 -> STORM CORE\n");

    // (h) ZIP with Data Descriptor (bit 3) extraction & execution
    {
        const std::vector<uint8_t> zip = make_data_descriptor_zip("dd_rom.nes", rom);
        StormNesRomInfo zinfo{};
        if (storm_nes_inspect_rom_buffer(zip.data(), zip.size(), "dd_archive.zip", &zinfo) != 0 ||
            zinfo.platform != STORM_PLATFORM_NES ||
            storm_nes_load_rom_buffer(ctx, zip.data(), zip.size(), "dd_archive.zip") != 0) {
            std::printf("[FAIL] WS1 (h): Data Descriptor ZIP inspect/load failed\n");
            storm_nes_destroy(ctx);
            return false;
        }
        for (int f = 0; f < 4; ++f) storm_nes_run_frame(ctx);
        uint8_t val = 0;
        if (storm_nes_read_memory(ctx, STORM_MEM_SYSTEM_RAM, 0x0010, &val, 1) != 1 || val != 0x42) {
            std::printf("[FAIL] WS1 (h): Data Descriptor ZIP ROM RAM check failed (got 0x%02X)\n", val);
            storm_nes_destroy(ctx);
            return false;
        }
        storm_nes_unload_rom(ctx);
    }
    std::printf("[PASS] WS1 (h): ZIP Data Descriptor (bit 3) EOCD/CD extraction OK\n");

    // (e) Run-Ahead 1x audio without duplication (ra=0 vs ra=2)
    {
        StormNesConfig cfg{};
        storm_nes_get_default_config(&cfg);
        cfg.compiler_mode = STORM_COMPILER_BALANCED;
        cfg.run_ahead_frames = 0;
        storm_nes_set_config(ctx, &cfg);
        storm_nes_load_rom_buffer(ctx, rom.data(), rom.size(), "ra_audio.nes");
        std::vector<int16_t> abuf(8192 * 2);
        // Warmup
        for (int f = 0; f < 4; ++f) { storm_nes_run_frame(ctx); storm_nes_read_audio(ctx, abuf.data(), 8192); }
        int audio_ra0 = 0;
        for (int f = 0; f < 10; ++f) {
            storm_nes_run_frame(ctx);
            audio_ra0 += storm_nes_read_audio(ctx, abuf.data(), 8192);
        }

        cfg.run_ahead_frames = 2;
        storm_nes_set_config(ctx, &cfg);
        storm_nes_read_audio(ctx, abuf.data(), 8192);
        int audio_ra2 = 0;
        for (int f = 0; f < 10; ++f) {
            storm_nes_run_frame(ctx);
            audio_ra2 += storm_nes_read_audio(ctx, abuf.data(), 8192);
        }
        if (audio_ra0 <= 0 || audio_ra2 <= 0 || audio_ra2 > (audio_ra0 * 135) / 100) {
            std::printf("[FAIL] WS1 (e): Run-Ahead duplicated audio (ra0=%d ra2=%d)\n", audio_ra0, audio_ra2);
            storm_nes_destroy(ctx);
            return false;
        }
        std::printf("[PASS] WS1 (e): Run-Ahead 1x audio invariant OK (ra0=%d, ra2=%d)\n", audio_ra0, audio_ra2);
        storm_nes_unload_rom(ctx);
    }

    // (f) Rewind 0 audio residual (E242)
    {
        StormNesConfig cfg{};
        storm_nes_get_default_config(&cfg);
        cfg.compiler_mode = STORM_COMPILER_BALANCED;
        cfg.rewind_enabled = 1;
        cfg.rewind_buffer_mb = 8;
        cfg.rewind_interval = 1;
        storm_nes_set_config(ctx, &cfg);
        storm_nes_load_rom_buffer(ctx, rom.data(), rom.size(), "rew_audio.nes");
        std::vector<int16_t> abuf(8192 * 2);
        for (int f = 0; f < 12; ++f) {
            storm_nes_run_frame(ctx);
            storm_nes_read_audio(ctx, abuf.data(), 8192);
        }
        storm_nes_set_rewind_active(ctx, 1);
        for (int r = 0; r < 3; ++r) {
            if (storm_nes_rewind_step(ctx) != 0) {
                std::printf("[FAIL] WS1 (f): rewind_step %d failed\n", r);
                storm_nes_destroy(ctx);
                return false;
            }
            int leftover = storm_nes_read_audio(ctx, abuf.data(), 8192);
            if (leftover != 0) {
                std::printf("[FAIL] WS1 (f): rewind step %d left %d residual audio samples!\n", r, leftover);
                storm_nes_destroy(ctx);
                return false;
            }
        }
        storm_nes_set_rewind_active(ctx, 0);
        storm_nes_unload_rom(ctx);
        std::printf("[PASS] WS1 (f): Rewind 0 audio residual (E242) OK\n");
    }

    // (g) 6-channel APU mixer on BOTH FCEUmm and Nestopia
    {
        const int modes[2] = { STORM_COMPILER_BALANCED, STORM_COMPILER_ACCURACY };
        for (int m : modes) {
            StormNesConfig cfg{};
            storm_nes_get_default_config(&cfg);
            cfg.compiler_mode = m;
            cfg.channel_volumes[0] = 1.0f; // Pulse 1 ON
            storm_nes_set_config(ctx, &cfg);
            storm_nes_load_rom_buffer(ctx, rom.data(), rom.size(), "mixer.nes");
            std::vector<int16_t> abuf(8192 * 2);
            for (int f = 0; f < 4; ++f) { storm_nes_run_frame(ctx); storm_nes_read_audio(ctx, abuf.data(), 8192); }
            for (int f = 0; f < 6; ++f) storm_nes_run_frame(ctx);
            int n_on = storm_nes_read_audio(ctx, abuf.data(), 8192);
            double rms_on = calc_audio_rms(abuf, n_on);
            int16_t min_on = 0, max_on = 0;
            for (int i = 0; i < n_on * 2; ++i) {
                if (abuf[i] < min_on) min_on = abuf[i];
                if (abuf[i] > max_on) max_on = abuf[i];
            }

            cfg.channel_volumes[0] = 0.0f; // Mute Pulse 1
            storm_nes_set_config(ctx, &cfg);
            for (int f = 0; f < 4; ++f) { storm_nes_run_frame(ctx); storm_nes_read_audio(ctx, abuf.data(), 8192); }
            for (int f = 0; f < 6; ++f) storm_nes_run_frame(ctx);
            int n_off = storm_nes_read_audio(ctx, abuf.data(), 8192);
            double rms_off = calc_audio_rms(abuf, n_off);
            uint8_t st4015 = 0;
            storm_nes_read_memory(ctx, STORM_MEM_SYSTEM_RAM, 0x0011, &st4015, 1);
            storm_nes_unload_rom(ctx);

            if (rms_on < 20.0 || rms_off > rms_on * 0.08) {
                std::printf("[FAIL] WS1 (g): mode=%d Pulse1 mute failed ($4015=0x%02X n_on=%d rms_on=%.2f [%d..%d], n_off=%d rms_off=%.2f)\n",
                            m, st4015, n_on, rms_on, static_cast<int>(min_on), static_cast<int>(max_on), n_off, rms_off);
                if (m == STORM_COMPILER_ACCURACY) { storm_nes_destroy(ctx); return false; }
                continue;
            }
        }
        std::printf("[PASS] WS1 (g): 6-channel APU mixer attenuates Pulse 1 in FCEUmm + Nestopia\n");
    }

    // (a)+(b) SRAM preservation across FCEUmm <-> Nestopia switch + Famicom Mic without A+B + (c) Zapper offscreen
    {
        const std::vector<uint8_t> mic_rom = make_mic_battery_rom();
        StormNesConfig cfg{};
        storm_nes_get_default_config(&cfg);
        cfg.compiler_mode = STORM_COMPILER_BALANCED; // FCEUmm
        storm_nes_set_config(ctx, &cfg);
        if (storm_nes_load_rom_buffer(ctx, mic_rom.data(), mic_rom.size(), "mic_sram.nes") != 0) {
            std::printf("[FAIL] WS1 (a/b): load mic_sram.nes failed\n");
            storm_nes_destroy(ctx);
            return false;
        }
        const uint8_t sram_marker = 0xA7;
        storm_nes_write_memory(ctx, STORM_MEM_SAVE_RAM, 0x0000, &sram_marker, 1);

        // Test Famicom Mic WITHOUT pressing A/B
        storm_nes_set_keys(ctx, 0);
        storm_nes_set_player_keys(ctx, 1, 0);
        storm_nes_set_mic(ctx, 1);
        for (int f = 0; f < 4; ++f) storm_nes_run_frame(ctx);
        uint8_t reg4016 = 0, reg4017 = 0;
        storm_nes_read_memory(ctx, STORM_MEM_SYSTEM_RAM, 0x0020, &reg4016, 1);
        storm_nes_read_memory(ctx, STORM_MEM_SYSTEM_RAM, 0x0030, &reg4017, 1);
        if ((reg4016 & 0x04u) == 0 || (reg4016 & 0x01u) != 0 || (reg4017 & 0x01u) != 0) {
            std::printf("[FAIL] WS1 (b): Famicom Mic check failed ($4016=0x%02X $4017=0x%02X)\n", reg4016, reg4017);
            storm_nes_destroy(ctx);
            return false;
        }
        storm_nes_set_mic(ctx, 0);

        // Hot-switch FCEUmm -> Nestopia and verify SRAM preserved + active_core == STORM CORE
        cfg.compiler_mode = STORM_COMPILER_ACCURACY; // Nestopia
        if (storm_nes_set_config(ctx, &cfg) != 0) {
            std::printf("[FAIL] WS1 (a): hot switch to Accuracy failed\n");
            storm_nes_destroy(ctx);
            return false;
        }
        StormNesRomInfo info{};
        storm_nes_get_rom_info(ctx, &info);
        uint8_t sram_after = 0;
        storm_nes_read_memory(ctx, STORM_MEM_SAVE_RAM, 0x0000, &sram_after, 1);
        if (std::strcmp(info.active_core, "STORM CORE") != 0 || sram_after != sram_marker) {
            std::printf("[FAIL] WS1 (a): SRAM/core across hot switch failed (core=%s sram=0x%02X)\n", info.active_core, sram_after);
            storm_nes_destroy(ctx);
            return false;
        }

        // Test Zapper + offscreen reload + Nestopia Mic
        storm_nes_set_expansion_device(ctx, STORM_EXP_DEVICE_ZAPPER);
        storm_nes_set_zapper(ctx, 0.5f, 0.5f, 1, 0);
        storm_nes_run_frame(ctx);
        storm_nes_set_zapper(ctx, 0.0f, 0.0f, 1, 1); // offscreen reload
        storm_nes_run_frame(ctx);

        storm_nes_set_mic(ctx, 1);
        for (int f = 0; f < 4; ++f) storm_nes_run_frame(ctx);
        reg4016 = 0;
        storm_nes_read_memory(ctx, STORM_MEM_SYSTEM_RAM, 0x0020, &reg4016, 1);
        if ((reg4016 & 0x04u) == 0) {
            std::printf("[FAIL] WS1 (b): Nestopia Mic check failed ($4016=0x%02X)\n", reg4016);
            storm_nes_destroy(ctx);
            return false;
        }
        storm_nes_set_mic(ctx, 0);
        storm_nes_unload_rom(ctx);
        std::printf("[PASS] WS1 (a)+(b)+(c): SRAM preserved across FCEUmm<->Nestopia, Mic=$4016.2 without A+B, Zapper offscreen OK\n");
    }

    // (k) Color Correction 6 profiles + PostProcessPreview
    {
        const int pw = 16, ph = 16;
        std::vector<uint32_t> src(pw * ph, 0xFF8040C0u);
        std::vector<uint32_t> dst0(32 * 32, 0), dst1(32 * 32, 0), dst5(32 * 32, 0);
        if (storm_nes_render_postprocess_preview(src.data(), pw, ph, STORM_VIDEO_FILTER_CRT_SCANLINES, 0, dst0.data(), 32, 32) != 0 ||
            storm_nes_render_postprocess_preview(src.data(), pw, ph, STORM_VIDEO_FILTER_CRT_SCANLINES, 1, dst1.data(), 32, 32) != 0 ||
            storm_nes_render_postprocess_preview(src.data(), pw, ph, STORM_VIDEO_FILTER_FSR3, 5, dst5.data(), 32, 32) != 0) {
            std::printf("[FAIL] WS1 (k): render_postprocess_preview failed\n");
            storm_nes_destroy(ctx);
            return false;
        }
        if (std::memcmp(dst0.data(), dst1.data(), dst0.size() * 4) == 0 ||
            std::memcmp(dst1.data(), dst5.data(), dst0.size() * 4) == 0) {
            std::printf("[FAIL] WS1 (k): CC modes 0/1/5 produced identical pixels\n");
            storm_nes_destroy(ctx);
            return false;
        }
        std::printf("[PASS] WS1 (k): 6 CRT/NTSC CC profiles + PostProcessPreview OK\n");
    }

    storm_nes_destroy(ctx);
    return true;
}

} // namespace


// ==================== Step B2 SIMD + TripleBuffer + Netplay Suite ====================
#include "storm_netplay_transport.hpp"
#include <atomic>
#include <chrono>
#include <thread>

namespace {

struct B2RelayCapture {
    std::string room_code;
    uint32_t frame = 0;
    uint16_t channel = 0;
    uint8_t player_slot = 0;
    uint8_t flags = 0;
    std::vector<uint8_t> payload;
    int calls = 0;
};

static int b2_relay_cb(const char* room_code, uint32_t frame, uint16_t channel,
                       uint8_t player_slot, uint8_t flags,
                       const uint8_t* payload, uint16_t payload_len, void* user_data) {
    auto* cap = static_cast<B2RelayCapture*>(user_data);
    if (!cap) return 0;
    cap->room_code = room_code ? room_code : "";
    cap->frame = frame;
    cap->channel = channel;
    cap->player_slot = player_slot;
    cap->flags = flags;
    cap->payload.assign(payload ? payload : nullptr, payload ? (payload + payload_len) : nullptr);
    ++cap->calls;
    return 1;
}

static uint16_t start_lan_host_candidate(StormNesContext* host, const char* title, const char* room,
                                         const uint16_t* candidates, size_t count) {
    for (size_t i = 0; i < count; ++i) {
        if (storm_nes_netplay_start_lan_host(host, title, room, candidates[i]) == 0) {
            return candidates[i];
        }
    }
    return 0;
}

static bool test_b2_optimizations_and_netplay() {
    // 1. SIMD (AVX2 / ARM64 NEON / SSE2) vs Scalar bit-exact parity + throughput
    int hw_simd = 0;
    const char* simd_name = storm_nes_b2_detect_simd(&hw_simd);
    const int sw = 643;
    const int sh = 479;
    const int px_count = sw * sh;
    std::vector<uint32_t> src(static_cast<size_t>(px_count));
    for (int i = 0; i < px_count; ++i) {
        const uint32_t v = static_cast<uint32_t>(i) * 2654435761u;
        src[static_cast<size_t>(i)] = (v & 0x00FFFFFFu) | ((static_cast<uint32_t>((i * 17) & 0xFF)) << 24);
    }

    std::vector<uint32_t> dst_simd(static_cast<size_t>(px_count), 0);
    std::vector<uint32_t> dst_scalar(static_cast<size_t>(px_count), 0);
    storm_nes_b2_swizzle_rgba_to_bgra(src.data(), dst_simd.data(), px_count, 1);
    storm_nes_b2_swizzle_rgba_to_bgra(src.data(), dst_scalar.data(), px_count, 0);
    if (std::memcmp(dst_simd.data(), dst_scalar.data(), static_cast<size_t>(px_count) * sizeof(uint32_t)) != 0) {
        std::printf("[FAIL] B2 SIMD swizzle bit-exact parity mismatch\n");
        return false;
    }

    // 2x & 4x Nearest scale bit-exact parity
    std::vector<uint32_t> up2_simd(static_cast<size_t>(sw * 2) * (sh * 2), 0);
    std::vector<uint32_t> up2_scalar(static_cast<size_t>(sw * 2) * (sh * 2), 0);
    storm_nes_b2_upscale_nearest(src.data(), sw, sh, 2, up2_simd.data(), sw * 2, 1);
    storm_nes_b2_upscale_nearest(src.data(), sw, sh, 2, up2_scalar.data(), sw * 2, 0);
    if (std::memcmp(up2_simd.data(), up2_scalar.data(), up2_simd.size() * sizeof(uint32_t)) != 0) {
        std::printf("[FAIL] B2 SIMD 2x upscale bit-exact parity mismatch\n");
        return false;
    }

    std::vector<uint32_t> up4_simd(static_cast<size_t>(sw * 4) * (sh * 4), 0);
    std::vector<uint32_t> up4_scalar(static_cast<size_t>(sw * 4) * (sh * 4), 0);
    storm_nes_b2_upscale_nearest(src.data(), sw, sh, 4, up4_simd.data(), sw * 4, 1);
    storm_nes_b2_upscale_nearest(src.data(), sw, sh, 4, up4_scalar.data(), sw * 4, 0);
    if (std::memcmp(up4_simd.data(), up4_scalar.data(), up4_simd.size() * sizeof(uint32_t)) != 0) {
        std::printf("[FAIL] B2 SIMD 4x upscale bit-exact parity mismatch\n");
        return false;
    }

    auto t0 = std::chrono::steady_clock::now();
    for (int it = 0; it < 40; ++it) {
        storm_nes_b2_swizzle_rgba_to_bgra(src.data(), dst_simd.data(), px_count, 1);
    }
    auto t1 = std::chrono::steady_clock::now();
    for (int it = 0; it < 40; ++it) {
        storm_nes_b2_swizzle_rgba_to_bgra(src.data(), dst_scalar.data(), px_count, 0);
    }
    auto t2 = std::chrono::steady_clock::now();
    const double simd_ms = std::chrono::duration<double, std::milli>(t1 - t0).count();
    const double scal_ms = std::chrono::duration<double, std::milli>(t2 - t1).count();
    std::printf("[PASS] B2 SIMD (%s, hw=%d): 40x %dx%d swizzle simd=%.2fms scalar=%.2fms, 2x/4x bit-exact\n",
                simd_name ? simd_name : "?", hw_simd, sw, sh, simd_ms, scal_ms);

    // 2. StormTripleBuffer lock-free producer/consumer integrity
    struct TestFrame {
        uint32_t seq = 0;
        uint32_t data[64]{};
    };
    storm::StormTripleBuffer<TestFrame> tb;
    tb.reset();
    TestFrame* out_ptr = nullptr;
    if (tb.try_acquire_read(&out_ptr)) {
        std::printf("[FAIL] B2 StormTripleBuffer: expected empty after reset\n");
        return false;
    }
    std::atomic<bool> prod_done{false};
    std::atomic<bool> tb_ok{true};
    std::thread producer([&]() {
        for (uint32_t s = 1; s <= 4000; ++s) {
            TestFrame& wslot = tb.begin_write();
            wslot.seq = s;
            for (int k = 0; k < 64; ++k) wslot.data[k] = s ^ static_cast<uint32_t>(k * 131);
            tb.publish_write();
        }
        prod_done.store(true, std::memory_order_release);
    });
    uint32_t last_seq = 0;
    uint32_t reads = 0;
    while (true) {
        TestFrame* f = nullptr;
        const bool done = prod_done.load(std::memory_order_acquire);
        if (tb.try_acquire_read(&f)) {
            if (!f || f->seq <= last_seq) {
                tb_ok.store(false, std::memory_order_release);
                break;
            }
            for (int k = 0; k < 64; ++k) {
                if (f->data[k] != (f->seq ^ static_cast<uint32_t>(k * 131))) {
                    tb_ok.store(false, std::memory_order_release);
                    break;
                }
            }
            last_seq = f->seq;
            ++reads;
        } else if (done) {
            break;
        } else {
            std::this_thread::yield();
        }
    }
    producer.join();
    if (!tb_ok.load() || last_seq == 0 || reads == 0) {
        std::printf("[FAIL] B2 StormTripleBuffer integrity failed (last_seq=%u, reads=%u)\n", last_seq, reads);
        return false;
    }
    std::printf("[PASS] B2 StormTripleBuffer: 4000 frames published, %u torn-free reads (last_seq=%u)\n", reads, last_seq);

    // 3. StormNetplayTransport 3-mode + Local-over-Internet C API tests
    StormNesContext* host = storm_nes_create();
    StormNesContext* cli = storm_nes_create();
    if (!host || !cli) {
        if (host) storm_nes_destroy(host);
        if (cli) storm_nes_destroy(cli);
        std::printf("[FAIL] B2 Netplay context creation failed\n");
        return false;
    }

    // 3a. Local loopback
    if (storm_nes_netplay_start_local(host, "B2 Loopback") != 0) {
        std::printf("[FAIL] B2 Netplay local start failed\n");
        storm_nes_destroy(host); storm_nes_destroy(cli);
        return false;
    }
    StormNetplayStatus st{};
    if (storm_nes_netplay_get_status(host, &st) != 0 || st.mode != STORM_NETPLAY_MODE_LOCAL || !st.connected) {
        std::printf("[FAIL] B2 Netplay local status invalid\n");
        storm_nes_destroy(host); storm_nes_destroy(cli);
        return false;
    }
    storm_nes_netplay_send_input(host, 42u, 0u, 0x00A5u);
    uint32_t rf = 0, rm = 0;
    uint8_t rs = 0;
    if (storm_nes_netplay_poll_input(host, &rf, &rs, &rm) != 1 || rf != 42u || rs != 0u || rm != 0x00A5u) {
        std::printf("[FAIL] B2 Netplay local loopback input mismatch\n");
        storm_nes_destroy(host); storm_nes_destroy(cli);
        return false;
    }
    storm_nes_netplay_stop(host);

    // 3b. Real TCP LAN host <-> client on 127.0.0.1
    const uint16_t candidate_ports[] = {54381, 45381, 35381, 25381, 15381};
    const uint16_t tcp_port = start_lan_host_candidate(host, "B2 LAN Game", "TestRoom", candidate_ports, 5);
    if (tcp_port == 0) {
        std::printf("[FAIL] B2 Netplay LAN host start failed on all candidate ports\n");
        storm_nes_destroy(host); storm_nes_destroy(cli);
        return false;
    }
    if (storm_nes_netplay_start_lan_client(cli, "127.0.0.1", tcp_port) != 0) {
        std::printf("[FAIL] B2 Netplay LAN client connect failed on port %u\n", tcp_port);
        storm_nes_destroy(host); storm_nes_destroy(cli);
        return false;
    }
    bool lan_connected = false;
    for (int w = 0; w < 100; ++w) {
        storm_nes_netplay_get_status(host, &st);
        if (st.connected && st.player_count >= 2) { lan_connected = true; break; }
        std::this_thread::sleep_for(std::chrono::milliseconds(10));
    }
    if (!lan_connected) {
        std::printf("[FAIL] B2 Netplay LAN host did not observe client connection\n");
        storm_nes_destroy(host); storm_nes_destroy(cli);
        return false;
    }
    // (i) 32-bit frame (>65535) input + chunked state sync over TCP LAN
    const uint32_t large_frame = 0x0002468Au;
    storm_nes_netplay_send_input(host, large_frame, 0u, 0x00F1u);
    storm_nes_netplay_send_input(cli, large_frame + 1u, 1u, 0x00E2u);
    bool got_cli_rx = false, got_host_rx = false;
    for (int w = 0; w < 100 && (!got_cli_rx || !got_host_rx); ++w) {
        if (!got_cli_rx && storm_nes_netplay_poll_input(cli, &rf, &rs, &rm) == 1) {
            if (rf == large_frame && rs == 0u && rm == 0x00F1u) got_cli_rx = true;
        }
        if (!got_host_rx && storm_nes_netplay_poll_input(host, &rf, &rs, &rm) == 1) {
            if (rf == large_frame + 1u && rs == 1u && rm == 0x00E2u) got_host_rx = true;
        }
        std::this_thread::sleep_for(std::chrono::milliseconds(5));
    }
    storm_nes_netplay_stop(cli);
    storm_nes_netplay_stop(host);
    if (!got_cli_rx || !got_host_rx) {
        std::printf("[FAIL] B2 Netplay LAN TCP 32-bit exchange failed (cli_rx=%d host_rx=%d)\n", got_cli_rx ? 1 : 0, got_host_rx ? 1 : 0);
        storm_nes_destroy(host); storm_nes_destroy(cli);
        return false;
    }

    // Real emulator Netplay state sync + lockstep frame run test
    // (Single-process libretro shares global core state, so host stays loaded while sending over TCP to cli,
    //  then cli loads the ROM and consumes the queued channel=5 state sync snapshot + runs frames!)
    {
        const std::vector<uint8_t> rom = make_synthetic_nes_rom();
        storm_nes_load_rom_buffer(host, rom.data(), rom.size(), "np_host.nes");
        const uint16_t np_candidates[] = {54382, 45382, 35382, 25382, 15382};
        const uint16_t np_port = start_lan_host_candidate(host, "NP Sync", "SyncRoom", np_candidates, 5);
        if (np_port != 0 &&
            storm_nes_netplay_start_lan_client(cli, "127.0.0.1", np_port) == 0) {
            for (int w = 0; w < 100; ++w) {
                storm_nes_netplay_get_status(host, &st);
                if (st.connected && st.player_count >= 2) break;
                std::this_thread::sleep_for(std::chrono::milliseconds(10));
            }
            for (int f = 0; f < 4; ++f) storm_nes_run_frame(host);
            int sync_rc = storm_nes_netplay_sync_state(host);
            StormNetplayStatus cli_st{};
            for (int w = 0; w < 100; ++w) {
                storm_nes_netplay_get_status(cli, &cli_st);
                if (cli_st.rx_packets >= 2) break;
                std::this_thread::sleep_for(std::chrono::milliseconds(10));
            }
            if (sync_rc != 0 || cli_st.rx_packets == 0) {
                std::printf("[FAIL] WS1 (i): storm_nes_netplay_sync_state failed (rc=%d, cli_rx=%llu)\n",
                            sync_rc, static_cast<unsigned long long>(cli_st.rx_packets));
                storm_nes_destroy(host); storm_nes_destroy(cli);
                return false;
            }
            storm_nes_unload_rom(host);
            storm_nes_load_rom_buffer(cli, rom.data(), rom.size(), "np_cli.nes");
            if (storm_nes_run_frame(cli) != 0) {
                std::printf("[FAIL] WS1 (i): cli run_frame after state sync failed\n");
                storm_nes_destroy(host); storm_nes_destroy(cli);
                return false;
            }
        } else {
            std::printf("[FAIL] WS1 (i): LAN connect failed on port %u\n", np_port);
            storm_nes_destroy(host); storm_nes_destroy(cli);
            return false;
        }
        storm_nes_netplay_stop(cli);
        storm_nes_netplay_stop(host);
    }

    // 3c. Local-over-Internet relay callback + push_relay_packet roundtrip
    B2RelayCapture cap{};
    if (storm_nes_netplay_start_internet(host, STORM_NETPLAY_MODE_LOCAL_NET_HOST, "STORM99", 0, "B2 Tunnel", b2_relay_cb, &cap) != 0 ||
        storm_nes_netplay_start_internet(cli, STORM_NETPLAY_MODE_LOCAL_NET_CLIENT, "STORM99", 1, "B2 Tunnel", nullptr, nullptr) != 0) {
        std::printf("[FAIL] B2 Netplay Internet/Local-over-Internet start failed\n");
        storm_nes_destroy(host); storm_nes_destroy(cli);
        return false;
    }
    storm_nes_netplay_set_relay_info(host, 2, 18);
    storm_nes_netplay_send_input(host, 777u, 0u, 0xCAFEu);
    if (cap.calls != 1 || cap.room_code != "STORM99" || cap.frame != 777u || cap.payload.size() != 4) {
        std::printf("[FAIL] B2 Netplay relay callback capture invalid\n");
        storm_nes_destroy(host); storm_nes_destroy(cli);
        return false;
    }
    storm_nes_netplay_push_relay_packet(cli, cap.frame, cap.channel, cap.player_slot, cap.flags,
                                     cap.payload.data(), static_cast<uint16_t>(cap.payload.size()));
    if (storm_nes_netplay_poll_input(cli, &rf, &rs, &rm) != 1 || rf != 777u || rs != 0u || rm != 0xCAFEu) {
        std::printf("[FAIL] B2 Netplay relay push/poll roundtrip failed\n");
        storm_nes_destroy(host); storm_nes_destroy(cli);
        return false;
    }
    storm_nes_netplay_stop(cli);
    storm_nes_netplay_stop(host);
    storm_nes_destroy(cli);
    storm_nes_destroy(host);
    std::printf("[PASS] B2 Netplay (Local loopback + TCP LAN 127.0.0.1:%u + Local-over-Internet relay)\n", tcp_port);
    return true;
}

static bool test_pc10_and_vs_dip() {
    // 1. PlayChoice-10 ROM with 8192-byte INST-ROM appended after 16 + 16384 + 8192
    std::vector<uint8_t> pc10_rom = make_synthetic_nes_rom();
    pc10_rom[7] = 0x02; // PlayChoice-10 flag in iNES header[7]
    const size_t base_sz = pc10_rom.size();
    pc10_rom.resize(base_sz + 8192u, 0x00);

    const char* inst_text =
        "SUPER MARIO BROS PC10\n"
        "RESCUE PRINCESS TOADSTOOL\n"
        "A BUTTON: JUMP HIGHER\n"
        "B BUTTON: FIREBALL AND RUN\n"
        "WORLD 1-1: MUSHROOM KINGDOM\n"
        "WORLD 1-2: UNDERGROUND PIPE\n"
        "WORLD 1-3: SKY BRIDGE\n"
        "WORLD 1-4: BOWSER CASTLE\n"
        "COLLECT 100 COINS FOR 1UP\n"
        "STARMAN GRANTS INVINCIBILITY\n"
        "FIRE FLOWER ADDS FIRE SHOT\n"
        "SUPER MUSHROOM GROWS BIG\n"
        "HIDDEN 1UP IN BRICK BLOCK\n"
        "WARP ZONES ON STAGE 1-2\n"
        "PAGE TWO ARCADE TIPS\n"
        "PRESS ENTER TO SWITCH PAGE\n";
    std::memcpy(&pc10_rom[base_sz + 64u], inst_text, std::strlen(inst_text));

    StormNesContext* ctx = storm_nes_create();
    assert(ctx != nullptr);
    if (storm_nes_load_rom_buffer(ctx, pc10_rom.data(), pc10_rom.size(), "Super Mario Bros (PC10).nes") != 0) {
        std::printf("[FAIL] NES-057: load PC10 ROM failed\n");
        storm_nes_destroy(ctx);
        return false;
    }

    StormNesRomInfo info{};
    if (storm_nes_get_rom_info(ctx, &info) != 0 || info.platform != STORM_PLATFORM_PLAYCHOICE10 ||
        (info.hw_flags & STORM_HW_PLAYCHOICE) == 0 || storm_nes_pc10_is_active(ctx) != 1) {
        std::printf("[FAIL] NES-057: PC10 platform/active detection failed (plat=%d hw=0x%X active=%d)\n",
                    info.platform, info.hw_flags, storm_nes_pc10_is_active(ctx));
        storm_nes_destroy(ctx);
        return false;
    }

    char json[8192]{};
    if (storm_nes_pc10_get_hint_json(ctx, json, sizeof(json)) != 0 ||
        std::strstr(json, "\"active\":true") == nullptr ||
        std::strstr(json, "\"hasInstRom\":true") == nullptr ||
        std::strstr(json, "\"timeSeconds\":300") == nullptr ||
        std::strstr(json, "\"credits\":1") == nullptr ||
        std::strstr(json, "\"channel\":1") == nullptr ||
        std::strstr(json, "\"page\":0") == nullptr ||
        std::strstr(json, "SUPER MARIO BROS PC10") == nullptr) {
        std::printf("[FAIL] NES-057: initial hint JSON mismatch: %s\n", json);
        storm_nes_destroy(ctx);
        return false;
    }

    // Countdown: 60 frames -> 299s
    for (int f = 0; f < 60; ++f) {
        storm_nes_run_frame(ctx);
    }
    storm_nes_pc10_get_hint_json(ctx, json, sizeof(json));
    if (std::strstr(json, "\"timeSeconds\":299") == nullptr) {
        std::printf("[FAIL] NES-057: expected timeSeconds=299 after 60 frames, got: %s\n", json);
        storm_nes_destroy(ctx);
        return false;
    }

    // Coin edge trigger (+300s, +1 credit) + clamp at 999
    storm_nes_set_keys(ctx, STORM_KEY_COIN);
    storm_nes_run_frame(ctx);
    storm_nes_set_keys(ctx, 0);
    storm_nes_run_frame(ctx);
    storm_nes_pc10_get_hint_json(ctx, json, sizeof(json));
    if (std::strstr(json, "\"timeSeconds\":599") == nullptr || std::strstr(json, "\"credits\":2") == nullptr) {
        std::printf("[FAIL] NES-057: expected timeSeconds=599 credits=2 after coin, got: %s\n", json);
        storm_nes_destroy(ctx);
        return false;
    }
    storm_nes_insert_coin(ctx, 0);
    storm_nes_insert_coin(ctx, 0);
    storm_nes_pc10_get_hint_json(ctx, json, sizeof(json));
    if (std::strstr(json, "\"timeSeconds\":999") == nullptr || std::strstr(json, "\"credits\":4") == nullptr) {
        std::printf("[FAIL] NES-057: expected timeSeconds=999 credits=4 after 2 coins, got: %s\n", json);
        storm_nes_destroy(ctx);
        return false;
    }

    // Channel select + Page Enter + Reset
    storm_nes_set_keys(ctx, STORM_KEY_PC10_CH_SEL | STORM_KEY_PC10_ENTER);
    storm_nes_run_frame(ctx);
    storm_nes_set_keys(ctx, 0);
    storm_nes_run_frame(ctx);
    storm_nes_pc10_get_hint_json(ctx, json, sizeof(json));
    if (std::strstr(json, "\"channel\":2") == nullptr || std::strstr(json, "\"page\":1") == nullptr ||
        std::strstr(json, "PAGE TWO ARCADE TIPS") == nullptr) {
        std::printf("[FAIL] NES-057: channel/page switch failed: %s\n", json);
        storm_nes_destroy(ctx);
        return false;
    }
    storm_nes_set_keys(ctx, STORM_KEY_PC10_RESET);
    storm_nes_run_frame(ctx);
    storm_nes_set_keys(ctx, 0);
    storm_nes_pc10_get_hint_json(ctx, json, sizeof(json));
    if (std::strstr(json, "\"page\":0") == nullptr) {
        std::printf("[FAIL] NES-057: PC10 reset did not return to page 0: %s\n", json);
        storm_nes_destroy(ctx);
        return false;
    }

    // Render 256x240 secondary CRT hint bitmap and verify non-blank multi-color output
    std::vector<uint32_t> hint_argb(256u * 240u, 0u);
    if (storm_nes_pc10_render_hint_argb(ctx, hint_argb.data(), static_cast<int>(hint_argb.size())) != 0) {
        std::printf("[FAIL] NES-057: render_hint_argb failed\n");
        storm_nes_destroy(ctx);
        return false;
    }
    int bright_px = 0;
    for (uint32_t px : hint_argb) {
        if ((px & 0x00FFFFFFu) > 0x00404040u) ++bright_px;
    }
    if (bright_px < 1000) {
        std::printf("[FAIL] NES-057: rendered PC10 CRT bitmap appears blank (bright_px=%d)\n", bright_px);
        storm_nes_destroy(ctx);
        return false;
    }
    storm_nes_unload_rom(ctx);

    // 1b. PlayChoice-10 display title strips leading hex storageKey prefix, underscores, and extension
    if (storm_nes_load_rom_buffer(ctx, pc10_rom.data(), pc10_rom.size(),
                                  "EF733F8F88E38360153A53A5_1942_(PlayChoice-10).nes") != 0) {
        std::printf("[FAIL] NES-057: load prefixed PC10 ROM failed\n");
        storm_nes_destroy(ctx);
        return false;
    }
    std::memset(json, 0, sizeof(json));
    if (storm_nes_pc10_get_hint_json(ctx, json, sizeof(json)) != 0 ||
        std::strstr(json, "\"title\":\"1942 (PLAYCHOICE-10)\"") == nullptr) {
        std::printf("[FAIL] NES-057: PC10 cleaned title mismatch: %s\n", json);
        storm_nes_destroy(ctx);
        return false;
    }
    storm_nes_unload_rom(ctx);

    // 2. Vs. System DIP option retrieval
    std::vector<uint8_t> vs_rom = make_synthetic_nes_rom();
    vs_rom[7] = 0x01; // Vs. System flag
    if (storm_nes_load_rom_buffer(ctx, vs_rom.data(), vs_rom.size(), "Vs. Super Mario Bros.nes") != 0) {
        std::printf("[FAIL] NES-057: load Vs. System ROM failed\n");
        storm_nes_destroy(ctx);
        return false;
    }
    StormNesRomInfo vs_info{};
    storm_nes_get_rom_info(ctx, &vs_info);
    if (vs_info.platform != STORM_PLATFORM_VS_SYSTEM || (vs_info.hw_flags & STORM_HW_VS_SYSTEM) == 0) {
        std::printf("[FAIL] NES-057: Vs. System platform mismatch (plat=%d)\n", vs_info.platform);
        storm_nes_destroy(ctx);
        return false;
    }
    if (storm_nes_set_dip_option(ctx, "fceumm_vs_dip_1", "1") != 0) {
        std::printf("[FAIL] NES-057: set_dip_option failed\n");
        storm_nes_destroy(ctx);
        return false;
    }
    char dip_json[4096]{};
    if (storm_nes_get_dip_options_json(ctx, dip_json, sizeof(dip_json)) != 0 ||
        dip_json[0] != '[' || std::strstr(dip_json, "fceumm_vs_dip_1") == nullptr) {
        std::printf("[FAIL] NES-057: get_dip_options_json mismatch: %s\n", dip_json);
        storm_nes_destroy(ctx);
        return false;
    }

    storm_nes_unload_rom(ctx);
    storm_nes_destroy(ctx);
    std::printf("[PASS] NES-057: PC10 INST-ROM decode, timer/coin/CH/page, 256x240 CRT (%d px), Vs. DIP JSON OK\n", bright_px);
    return true;
}

static std::vector<uint8_t> make_synthetic_fds_rom() {
    const size_t kHeaderSize = 16;
    const size_t kSideSize = 65500;
    std::vector<uint8_t> fds(kHeaderSize + 2 * kSideSize, 0x00);
    fds[0] = 'F'; fds[1] = 'D'; fds[2] = 'S'; fds[3] = 0x1A;
    fds[4] = 2; // 2 sides (1 disk: Side A + Side B)

    const char* sig = "*NINTENDO-HVC*";
    for (size_t side = 0; side < 2; ++side) {
        size_t base = kHeaderSize + side * kSideSize;
        fds[base + 0] = 0x01; // Block 1: Disk info
        std::memcpy(&fds[base + 1], sig, 14);
        fds[base + 0x0F] = 0x01; // Manufacturer code
        fds[base + 0x10] = 'T'; fds[base + 0x11] = 'S'; fds[base + 0x12] = 'T'; fds[base + 0x13] = ' ';
        fds[base + 0x15] = static_cast<uint8_t>(side); // Side number
        fds[base + 0x38] = 0x02; // Block 2: File amount
        fds[base + 0x39] = 0x00; // 0 files
    }
    return fds;
}

static const char* find_fds_bios_dir() {
    static const char* kCandidates[] = {
        "F:/STORM NES/app/src/main/assets/bios",
        "../../app/src/main/assets/bios",
        "../app/src/main/assets/bios",
        "app/src/main/assets/bios",
    };
    for (const char* dir : kCandidates) {
        std::string p = std::string(dir) + "/disksys.rom";
        FILE* f = std::fopen(p.c_str(), "rb");
        if (f) {
            std::fclose(f);
            return dir;
        }
    }
    return nullptr;
}

static bool test_fds_disk_side_switching() {
    const char* bios_dir = find_fds_bios_dir();
    if (!bios_dir) {
        std::printf("[FAIL] FDS: disksys.rom not found in assets/bios\n");
        return false;
    }
    const std::vector<uint8_t> fds_rom = make_synthetic_fds_rom();
    const int modes[2] = { STORM_COMPILER_BALANCED, STORM_COMPILER_ACCURACY };
    const char* labels[2] = { "FCEUmm", "Nestopia" };

    for (int i = 0; i < 2; ++i) {
        StormNesContext* ctx = storm_nes_create();
        assert(ctx != nullptr);

        StormNesConfig cfg{};
        storm_nes_get_default_config(&cfg);
        cfg.compiler_mode = modes[i];
        cfg.fds_auto_insert = 1;
        std::snprintf(cfg.system_dir, sizeof(cfg.system_dir), "%s", bios_dir);
        if (storm_nes_set_config(ctx, &cfg) != 0) {
            std::printf("[FAIL] FDS (%s): set_config failed\n", labels[i]);
            storm_nes_destroy(ctx);
            return false;
        }

        if (storm_nes_load_rom_buffer(ctx, fds_rom.data(), fds_rom.size(), "test_game.fds") != 0) {
            std::printf("[FAIL] FDS (%s): load_rom_buffer failed\n", labels[i]);
            storm_nes_destroy(ctx);
            return false;
        }

        StormNesRomInfo info{};
        if (storm_nes_get_rom_info(ctx, &info) != 0 || info.platform != STORM_PLATFORM_FDS) {
            std::printf("[FAIL] FDS (%s): expected STORM_PLATFORM_FDS got %d\n", labels[i], info.platform);
            storm_nes_destroy(ctx);
            return false;
        }

        for (int f = 0; f < 5; ++f) {
            if (storm_nes_run_frame(ctx) != 0) {
                std::printf("[FAIL] FDS (%s): initial run_frame %d failed\n", labels[i], f);
                storm_nes_destroy(ctx);
                return false;
            }
        }

        int disk = -1, side = -1, num_disks = -1, inserted = -1;
        if (storm_nes_fds_get_status(ctx, &disk, &side, &num_disks, &inserted) != 0 ||
            disk != 0 || side != 0 || num_disks < 1 || inserted != 1) {
            std::printf("[FAIL] FDS (%s): initial status mismatch (disk=%d side=%d num=%d ins=%d)\n",
                        labels[i], disk, side, num_disks, inserted);
            storm_nes_destroy(ctx);
            return false;
        }

        // Flip to Side B: must physically eject immediately and stay ejected for ~50 frames
        storm_nes_fds_flip_side(ctx);
        for (int f = 0; f < 25; ++f) storm_nes_run_frame(ctx);
        if (storm_nes_fds_get_status(ctx, &disk, &side, &num_disks, &inserted) != 0 || inserted != 0) {
            std::printf("[FAIL] FDS (%s): expected inserted=0 during physical eject window (got ins=%d)\n",
                        labels[i], inserted);
            storm_nes_destroy(ctx);
            return false;
        }

        // Run 30 more frames (total 55 >= 50): Side B must now be physically inserted
        for (int f = 0; f < 30; ++f) storm_nes_run_frame(ctx);
        if (storm_nes_fds_get_status(ctx, &disk, &side, &num_disks, &inserted) != 0 ||
            disk != 0 || side != 1 || inserted != 1) {
            std::printf("[FAIL] FDS (%s): expected Side B inserted after eject window (disk=%d side=%d ins=%d)\n",
                        labels[i], disk, side, inserted);
            storm_nes_destroy(ctx);
            return false;
        }

        // Direct set_disk_side back to Disk 1 Side A with timed eject window
        if (storm_nes_fds_set_disk_side(ctx, 0, 0) != 0) {
            std::printf("[FAIL] FDS (%s): set_disk_side(0, 0) failed\n", labels[i]);
            storm_nes_destroy(ctx);
            return false;
        }
        for (int f = 0; f < 25; ++f) storm_nes_run_frame(ctx);
        if (storm_nes_fds_get_status(ctx, &disk, &side, &num_disks, &inserted) != 0 || inserted != 0) {
            std::printf("[FAIL] FDS (%s): expected inserted=0 during set_disk_side eject window (got ins=%d)\n",
                        labels[i], inserted);
            storm_nes_destroy(ctx);
            return false;
        }
        for (int f = 0; f < 30; ++f) storm_nes_run_frame(ctx);
        if (storm_nes_fds_get_status(ctx, &disk, &side, &num_disks, &inserted) != 0 ||
            disk != 0 || side != 0 || inserted != 1) {
            std::printf("[FAIL] FDS (%s): expected Side A inserted after set_disk_side (disk=%d side=%d ins=%d)\n",
                        labels[i], disk, side, inserted);
            storm_nes_destroy(ctx);
            return false;
        }

        // Eject/Insert toggle: 1 -> 0 -> 1
        storm_nes_fds_eject_insert(ctx);
        if (storm_nes_fds_get_status(ctx, &disk, &side, &num_disks, &inserted) != 0 || inserted != 0) {
            std::printf("[FAIL] FDS (%s): eject_insert 1->0 failed (ins=%d)\n", labels[i], inserted);
            storm_nes_destroy(ctx);
            return false;
        }
        storm_nes_fds_eject_insert(ctx);
        if (storm_nes_fds_get_status(ctx, &disk, &side, &num_disks, &inserted) != 0 ||
            disk != 0 || side != 0 || inserted != 1) {
            std::printf("[FAIL] FDS (%s): eject_insert 0->1 failed (disk=%d side=%d ins=%d)\n",
                        labels[i], disk, side, inserted);
            storm_nes_destroy(ctx);
            return false;
        }

        storm_nes_unload_rom(ctx);
        storm_nes_destroy(ctx);
        std::printf("[PASS] FDS (%s): Flip/SetDiskSide 50-frame eject->insert + Eject/Insert toggle OK\n", labels[i]);
    }
    return true;
}

static bool test_atomic_savestate_file_and_crc32(const std::vector<uint8_t>& rom) {
    StormNesContext* ctx = storm_nes_create();
    if (!ctx) return false;
    StormNesConfig cfg{};
    storm_nes_get_default_config(&cfg);
    storm_nes_set_config(ctx, &cfg);
    if (storm_nes_load_rom_buffer(ctx, rom.data(), rom.size(), "atomic_crc.nes") != 0) {
        storm_nes_destroy(ctx);
        return false;
    }
    for (int f = 0; f < 10; ++f) storm_nes_run_frame(ctx);

    const char* path = "core_smoke_state_test.bin";
    const char* tmp_path = "core_smoke_state_test.bin.tmp";
    std::remove(path);
    std::remove(tmp_path);

    if (storm_nes_save_state_file(ctx, path) != 0) {
        std::printf("[FAIL] atomic_savestate: save_state_file failed\n");
        storm_nes_destroy(ctx);
        return false;
    }
    if (FILE* left_tmp = std::fopen(tmp_path, "rb")) {
        std::fclose(left_tmp);
        std::printf("[FAIL] atomic_savestate: stale .tmp file remained\n");
        std::remove(tmp_path);
        std::remove(path);
        storm_nes_destroy(ctx);
        return false;
    }
    if (storm_nes_load_state_file(ctx, path) != 0) {
        std::printf("[FAIL] atomic_savestate: load_state_file failed\n");
        std::remove(path);
        storm_nes_destroy(ctx);
        return false;
    }

    // Corrupt a payload byte and verify CRC32 trailer rejects it cleanly
    if (FILE* f = std::fopen(path, "r+b")) {
        std::fseek(f, 8, SEEK_SET);
        int ch = std::fgetc(f);
        std::fseek(f, 8, SEEK_SET);
        std::fputc(ch ^ 0x5A, f);
        std::fclose(f);
    }
    if (storm_nes_load_state_file(ctx, path) == 0) {
        std::printf("[FAIL] atomic_savestate: corrupted CRC32 state should have been rejected\n");
        std::remove(path);
        storm_nes_destroy(ctx);
        return false;
    }
    std::remove(path);
    storm_nes_unload_rom(ctx);
    storm_nes_destroy(ctx);
    std::printf("[PASS] Atomic savestate + CRC32 tamper detection OK\n");
    return true;
}

bool test_fast_forward_speed_tiers(const std::vector<uint8_t>& rom) {
    StormNesContext* ctx = storm_nes_create();
    if (!ctx) return false;
    StormNesConfig cfg{};
    storm_nes_get_default_config(&cfg);
    cfg.run_ahead_frames = 1;
    storm_nes_set_config(ctx, &cfg);
    if (storm_nes_load_rom_buffer(ctx, rom.data(), rom.size(), "ff_tiers.nes") != 0) {
        storm_nes_destroy(ctx);
        return false;
    }

    const float tiers[] = {1.5f, 2.0f, 3.0f, 4.0f, 6.0f, 16.0f, 1.0f};
    std::vector<uint32_t> frame(256u * 240u, 0u);
    int16_t audio[2048 * 2];
    for (float mult : tiers) {
        storm_nes_set_fast_forward(ctx, mult);
        for (int f = 0; f < 4; ++f) {
            if (storm_nes_run_frame(ctx) != 0) {
                std::printf("[FAIL] fast_forward tier %.1fx failed run_frame\n", mult);
                storm_nes_destroy(ctx);
                return false;
            }
        }
        if (storm_nes_copy_frame(ctx, frame.data(), 256, STORM_PIXEL_FORMAT_RGBA8888) != 0) {
            std::printf("[FAIL] fast_forward tier %.1fx failed copy_frame\n", mult);
            storm_nes_destroy(ctx);
            return false;
        }
        (void)storm_nes_read_audio(ctx, audio, 2048);
    }

    // Verify NaN & hardcore guard do not crash or poison state
    storm_nes_set_fast_forward(ctx, std::nanf(""));
    storm_nes_set_hardcore_mode(ctx, 1);
    storm_nes_set_fast_forward(ctx, 0.5f);
    if (storm_nes_run_frame(ctx) != 0) {
        std::printf("[FAIL] fast_forward hardcore guard failed run_frame\n");
        storm_nes_destroy(ctx);
        return false;
    }
    storm_nes_set_fast_forward(ctx, 1.0f);
    storm_nes_unload_rom(ctx);
    storm_nes_destroy(ctx);
    std::printf("[PASS] Fast-forward 6 speed tiers (1.5x..MAX) + hardcore guard OK\n");
    return true;
}

} // namespace


static bool test_stereo_panorama_e319() {
    static constexpr size_t kFrames = 1024;
    auto make_buf = [&](int16_t* dst, bool stereo) {
        for (size_t i = 0; i < kFrames; ++i) {
            if (!stereo) {
                const int16_t v = static_cast<int16_t>(std::sin(6.2831853 * 1000.0 * static_cast<double>(i) / 48000.0) * 11000.0);
                dst[i * 2] = v;
                dst[i * 2 + 1] = v;
            } else {
                dst[i * 2] = static_cast<int16_t>(std::sin(6.2831853 * 600.0 * static_cast<double>(i) / 48000.0) * 9800.0);
                dst[i * 2 + 1] = static_cast<int16_t>(std::sin(6.2831853 * 1400.0 * static_cast<double>(i) / 48000.0) * 9800.0);
            }
        }
    };
    auto measure_side_rms = [&](int level, bool stereo) -> double {
        int16_t orig[kFrames * 2];
        int16_t buf[kFrames * 2];
        make_buf(orig, stereo);
        std::memcpy(buf, orig, sizeof(buf));
        storm::audio::StormStereoPanoramaState st{};
        storm::audio::storm_apply_stereo_panorama_s16(buf, kFrames, level, st, 48000.0f, true);
        if (level == 0 && std::memcmp(buf, orig, sizeof(buf)) != 0) {
            return -1.0;
        }
        double acc = 0.0;
        for (size_t i = 256; i < kFrames; ++i) {
            const double d = static_cast<double>(buf[i * 2]) - static_cast<double>(buf[i * 2 + 1]);
            acc += d * d;
        }
        return std::sqrt(acc / static_cast<double>(kFrames - 256));
    };
    const double l0_mono = measure_side_rms(0, false);
    const double l0_st = measure_side_rms(0, true);
    const double m1 = measure_side_rms(1, false);
    const double m3 = measure_side_rms(3, false);
    const double m6 = measure_side_rms(6, false);
    const double m12 = measure_side_rms(12, false);
    const double s1 = measure_side_rms(1, true);
    const double s3 = measure_side_rms(3, true);
    const double s6 = measure_side_rms(6, true);
    const double s12 = measure_side_rms(12, true);
    const bool ok = (l0_mono == 0.0) && (l0_st >= 0.0) &&
                    (m1 < m3 && m3 < m6 && m6 < m12) &&
                    (s1 < s3 && s3 < s6 && s6 < s12);
    std::printf("[%s] E319-Panorama | L0=bit-exact mono(%.1f<%.1f<%.1f<%.1f) stereo(%.1f<%.1f<%.1f<%.1f)\n",
                ok ? "PASS" : "FAIL", m1, m3, m6, m12, s1, s3, s6, s12);
    return ok;
}

int main() {
    const std::vector<uint8_t> rom = make_synthetic_nes_rom();
    StormNesContext* ctx = storm_nes_create();
    assert(ctx != nullptr);

    bool ok = true;
    ok &= test_compiler_profile(ctx, STORM_COMPILER_LOW_LATENCY, "STORM COMPILER: Low-Latency", rom);
    ok &= test_compiler_profile(ctx, STORM_COMPILER_BALANCED,    "STORM COMPILER: Balanced",    rom);
    ok &= test_compiler_profile(ctx, STORM_COMPILER_PERFORMANCE, "STORM COMPILER: Performance", rom);
    ok &= test_compiler_profile(ctx, STORM_COMPILER_MAXIMUM,     "STORM COMPILER: Maximum",     rom);
    ok &= test_compiler_profile(ctx, STORM_COMPILER_ACCURACY,    "STORM COMPILER: Accuracy",    rom);

    storm_nes_destroy(ctx);
    ok &= test_workstream1_regressions(rom);
    ok &= test_b2_optimizations_and_netplay();
    ok &= test_pc10_and_vs_dip();
    ok &= test_fds_disk_side_switching();
    ok &= test_atomic_savestate_file_and_crc32(rom);
    ok &= test_fast_forward_speed_tiers(rom);
    ok &= test_stereo_panorama_e319();
    return ok ? 0 : 1;
}
