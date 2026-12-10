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
    while (!prod_done.load(std::memory_order_acquire) || tb.try_acquire_read(&out_ptr)) {
        TestFrame* f = nullptr;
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
    const uint16_t tcp_port = 54381;
    if (storm_nes_netplay_start_lan_host(host, "B2 LAN Game", "TestRoom", tcp_port) != 0) {
        std::printf("[FAIL] B2 Netplay LAN host start failed on port %u\n", tcp_port);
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
    storm_nes_netplay_send_input(host, 100u, 0u, 0x1234u);
    storm_nes_netplay_send_input(cli, 101u, 1u, 0x5678u);
    bool got_cli_rx = false, got_host_rx = false;
    for (int w = 0; w < 100 && (!got_cli_rx || !got_host_rx); ++w) {
        if (!got_cli_rx && storm_nes_netplay_poll_input(cli, &rf, &rs, &rm) == 1) {
            if (rf == 100u && rs == 0u && rm == 0x1234u) got_cli_rx = true;
        }
        if (!got_host_rx && storm_nes_netplay_poll_input(host, &rf, &rs, &rm) == 1) {
            if (rf == 101u && rs == 1u && rm == 0x5678u) got_host_rx = true;
        }
        std::this_thread::sleep_for(std::chrono::milliseconds(5));
    }
    storm_nes_netplay_stop(cli);
    storm_nes_netplay_stop(host);
    if (!got_cli_rx || !got_host_rx) {
        std::printf("[FAIL] B2 Netplay LAN TCP exchange failed (cli_rx=%d host_rx=%d)\n", got_cli_rx ? 1 : 0, got_host_rx ? 1 : 0);
        storm_nes_destroy(host); storm_nes_destroy(cli);
        return false;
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
    ok &= test_b2_optimizations_and_netplay();
    return ok ? 0 : 1;
}
