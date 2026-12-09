#include "storm_nes_core.h"
#include <cassert>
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
        0xA9, 0x7F,       // LDA #$7F
        0x8D, 0x02, 0x40, // STA $4002
        0xA9, 0x08,       // LDA #$08
        0x8D, 0x03, 0x40, // STA $4003
        0xA9, 0x00,       // LDA #$00
        0x8D, 0x00, 0x20, // STA $2000
        0xA9, 0x1E,       // LDA #$1E
        0x8D, 0x01, 0x20, // STA $2001
        0x4C, 0x26, 0x80  // JMP $8026
    };
    std::memcpy(&rom[kHeaderSize], prog, sizeof(prog));

    // Reset vector at $FFFC-$FFFD (PRG offset $3FFC-$3FFD) -> $8000
    rom[kHeaderSize + 0x3FFC] = 0x00;
    rom[kHeaderSize + 0x3FFD] = 0x80;
    // NMI / IRQ vectors -> $8026 (safe loop)
    rom[kHeaderSize + 0x3FFA] = 0x26;
    rom[kHeaderSize + 0x3FFB] = 0x80;
    rom[kHeaderSize + 0x3FFE] = 0x26;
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
    std::vector<int16_t> audio(4096 * 2);
    for (int f = 0; f < 32; ++f) {
        if (storm_nes_run_frame(ctx) != 0) {
            std::printf("[FAIL] %s: run_frame %d failed\n", label, f);
            return false;
        }
        total_audio += storm_nes_read_audio(ctx, audio.data(), 4096);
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
    std::printf("[PASS] %s (%dx%d @ %.2f Hz, audio=%d, ra=%s)\n", label, w, h, fps, total_audio, ra_hash);
    return true;
}

} // namespace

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
    return ok ? 0 : 1;
}
