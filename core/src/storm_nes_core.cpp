#include "storm_nes_core_internal.hpp"

#include <algorithm>
#include <chrono>
#include <cmath>
#include <cstdio>
#include <cstring>
#include <string>
#include <vector>

namespace storm_core {

const LibretroApi kFceummApi = {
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

const LibretroApi kNestopiaApi = {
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

std::recursive_mutex g_libretro_mu;
StormNesContext* g_active_ctx = nullptr;
StormNesContext* g_loaded_ctx = nullptr;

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

void unload_backend_locked(StormNesContext* ctx) {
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
    ctx->pc10_hint.reset_all();
    ctx->fds_swap_target_side = -1;
    ctx->fds_swap_countdown = 0;
    ctx->fds_cur_disk = 0;
    ctx->fds_cur_side = 0;
    ctx->fds_inserted = 1;
}

int init_backend_with_rom_locked(StormNesContext* ctx) {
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
    ctx->pc10_hint.init_from_rom(ctx->rom_data.data(), ctx->rom_data.size(), ctx->rom_virtual_name.c_str(), ctx->rom_info.platform);
    if (ctx->cfg.system_dir[0]) {
        ctx->system_dir = ctx->cfg.system_dir;
    } else if (ctx->cfg.bios_fds_path[0]) {
        ctx->system_dir = dirname_of(ctx->cfg.bios_fds_path);
    } else if (!ctx->rom_virtual_name.empty() && ctx->rom_virtual_name.find_first_of("/\\") != std::string::npos) {
        ctx->system_dir = dirname_of(ctx->rom_virtual_name.c_str());
    }
    ctx->dip_options.clear();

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
        if (ctx->rom_info.platform == STORM_PLATFORM_NSF) {
            ctx->ext_ext = "nsf";
        } else {
            ctx->ext_ext = e.empty() ? std::string("nes") : e;
        }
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
    ctx->raw_rgba_back.assign(static_cast<size_t>(ctx->video_w) * static_cast<size_t>(ctx->video_h), 0xFF000000u);
    publish_front_frame(ctx);

    ctx->rom_loaded = true;
    g_loaded_ctx = ctx;
    ctx->fds_swap_target_side = -1;
    ctx->fds_swap_countdown = 0;
    ctx->fds_cur_disk = 0;
    ctx->fds_cur_side = 0;
    ctx->fds_inserted = 1;

    apply_controller_ports(ctx);
    apply_core_channel_volumes_and_overclock(ctx);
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

} // namespace storm_core

using namespace storm_core;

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
        ctx->pc10_hint.reset_soft();
        ctx->fds_swap_target_side = -1;
        ctx->fds_swap_countdown = 0;
        ctx->fds_cur_disk = 0;
        ctx->fds_cur_side = 0;
        ctx->fds_inserted = 1;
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
    constexpr int kMaxRewindMb = (sizeof(void*) == 4) ? 16 : 128;
    ctx->cfg.rewind_buffer_mb = std::clamp(ctx->cfg.rewind_buffer_mb, 1, kMaxRewindMb);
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
            std::vector<uint8_t> sram_backup;
            {
                std::lock_guard<std::recursive_mutex> lib_lock(g_libretro_mu);
                g_active_ctx = ctx;
                void* sram_ptr = ctx->api ? ctx->api->get_memory_data(RETRO_MEMORY_SAVE_RAM) : nullptr;
                size_t sram_sz = ctx->api ? ctx->api->get_memory_size(RETRO_MEMORY_SAVE_RAM) : 0;
                if (sram_ptr && sram_sz > 0) {
                    const auto* sp = static_cast<const uint8_t*>(sram_ptr);
                    sram_backup.assign(sp, sp + sram_sz);
                }
            }
            if (init_backend_with_rom_locked(ctx) != 0) return -1;
            if (!sram_backup.empty()) {
                std::lock_guard<std::recursive_mutex> lib_lock(g_libretro_mu);
                g_active_ctx = ctx;
                void* dst_sram = ctx->api ? ctx->api->get_memory_data(RETRO_MEMORY_SAVE_RAM) : nullptr;
                size_t dst_sz = ctx->api ? ctx->api->get_memory_size(RETRO_MEMORY_SAVE_RAM) : 0;
                if (dst_sram && dst_sz > 0) {
                    const size_t ncopy = std::min(sram_backup.size(), dst_sz);
                    std::memcpy(dst_sram, sram_backup.data(), ncopy);
                    const auto* sp = static_cast<const uint8_t*>(dst_sram);
                    ctx->last_sram_snapshot.assign(sp, sp + dst_sz);
                }
            }
        } else {
            apply_controller_ports(ctx);
            apply_core_channel_volumes_and_overclock(ctx);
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
    if (ctx->rom_loaded) {
        std::lock_guard<std::recursive_mutex> lib_lock(g_libretro_mu);
        g_active_ctx = ctx;
        apply_core_channel_volumes_and_overclock(ctx);
    }
    return 0;
}

STORM_NES_API void storm_nes_set_system_dir(StormNesContext* ctx, const char* dir) {
    if (!ctx || !dir || !dir[0]) return;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    std::snprintf(ctx->cfg.system_dir, sizeof(ctx->cfg.system_dir), "%s", dir);
    ctx->system_dir = dir;
}

STORM_NES_API int storm_nes_run_frame(StormNesContext* ctx) {
    if (!ctx) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    std::lock_guard<std::recursive_mutex> lib_lock(g_libretro_mu);
    if (!ctx->rom_loaded || !ctx->api) return -1;

    g_active_ctx = ctx;
    const auto t0 = std::chrono::steady_clock::now();

    // Direct peripheral hooks (Mic / Vs. Coin / Vs. Service) cleanly separated per backend (NES-054)
    const uint32_t k0 = ctx->player_keys[0];
    const bool mic_active = ((k0 & STORM_KEY_MIC) != 0) || ctx->mic_pressed;
    const uint32_t rising_keys = k0 & ~ctx->prev_arcade_keys;
    ctx->prev_arcade_keys = k0;
    if (rising_keys & (STORM_KEY_COIN | STORM_KEY_COIN2)) ctx->pc10_hint.on_coin_insert();
    if (rising_keys & STORM_KEY_PC10_CH_SEL) ctx->pc10_hint.on_channel_select();
    if (rising_keys & STORM_KEY_PC10_ENTER)  ctx->pc10_hint.on_enter();
    if (rising_keys & STORM_KEY_PC10_RESET)  ctx->pc10_hint.on_reset_button();
    if (ctx->rom_info.platform == STORM_PLATFORM_FDS) {
        if (rising_keys & STORM_KEY_DISK_FLIP)  storm_nes_fds_flip_side(ctx);
        if (rising_keys & STORM_KEY_DISK_EJECT) storm_nes_fds_eject_insert(ctx);
    }
    if (!ctx->use_nestopia) {
        fceumm_storm_set_mic(mic_active ? 1 : 0);
        if (rising_keys & STORM_KEY_COIN)  fceumm_storm_vs_coin(0);
        if (rising_keys & STORM_KEY_COIN2) fceumm_storm_vs_coin(1);
        fceumm_storm_vs_service((k0 & STORM_KEY_SERVICE) != 0 ? 1 : 0);
    } else {
        nestopia_storm_set_mic(mic_active ? 1 : 0);
        if (rising_keys & STORM_KEY_COIN)  nestopia_storm_vs_coin(0);
        if (rising_keys & STORM_KEY_COIN2) nestopia_storm_vs_coin(1);
    }

    // Active Netplay frame input + state sync integration (NES-052); Local Same-Device 2P drives player_keys directly
    storm::StormMpStatus np_st = ctx->netplay.get_status();
    if (np_st.active && np_st.mode != STORM_NETPLAY_MODE_LOCAL) {
        const bool is_host = (np_st.mode == STORM_NETPLAY_MODE_LOCAL ||
                              np_st.mode == STORM_NETPLAY_MODE_LAN_HOST ||
                              np_st.mode == STORM_NETPLAY_MODE_INTERNET_HOST ||
                              np_st.mode == STORM_NETPLAY_MODE_LOCAL_NET_HOST);
        if (is_host && np_st.connected && !ctx->netplay_state_synced && np_st.mode != STORM_NETPLAY_MODE_LOCAL) {
            storm_nes_netplay_sync_state(ctx);
            ctx->netplay_state_synced = true;
        }
        // Check incoming state sync chunks (channel == 5)
        storm::StormMpPacket spkt{};
        while (ctx->netplay.poll_packet_channel(5, spkt)) {
            if (spkt.payload.size() >= 10 && spkt.payload[0] == 'S' && spkt.payload[1] == 'T') {
                const uint32_t total_sz = static_cast<uint32_t>(spkt.payload[2]) |
                                          (static_cast<uint32_t>(spkt.payload[3]) << 8) |
                                          (static_cast<uint32_t>(spkt.payload[4]) << 16) |
                                          (static_cast<uint32_t>(spkt.payload[5]) << 24);
                const uint32_t off = static_cast<uint32_t>(spkt.payload[6]) |
                                     (static_cast<uint32_t>(spkt.payload[7]) << 8) |
                                     (static_cast<uint32_t>(spkt.payload[8]) << 16) |
                                     (static_cast<uint32_t>(spkt.payload[9]) << 24);
                const size_t chunk_len = spkt.payload.size() - 10u;
                if (total_sz > 0 && total_sz <= 2u * 1024u * 1024u && off + chunk_len <= total_sz) {
                    if (ctx->netplay_rx_total != total_sz) {
                        ctx->netplay_rx_state_buf.assign(total_sz, 0);
                        ctx->netplay_rx_total = total_sz;
                        ctx->netplay_rx_got = 0;
                    }
                    std::memcpy(ctx->netplay_rx_state_buf.data() + off, spkt.payload.data() + 10, chunk_len);
                    ctx->netplay_rx_got += static_cast<uint32_t>(chunk_len);
                    if (ctx->netplay_rx_got >= total_sz) {
                        ctx->api->unserialize(ctx->netplay_rx_state_buf.data(), total_sz);
                        ctx->netplay_frame = spkt.frame;
                        ctx->netplay_snapshots.clear();
                        ctx->netplay_remote_inputs.clear();
                        ctx->netplay_rx_total = 0;
                        ctx->netplay_rx_got = 0;
                    }
                }
            }
        }

        const uint8_t my_slot = static_cast<uint8_t>(std::clamp(np_st.player_slot, 0, 1));
        const uint8_t peer_slot = (my_slot == 0) ? 1 : 0;
        const uint32_t local_pad = ctx->player_keys[my_slot];
        ctx->netplay.send_input_state(ctx->netplay_frame, my_slot, local_pad);

        uint32_t rf = 0, rmask = 0;
        uint8_t rslot = 0;
        uint32_t earliest_mismatch = UINT32_MAX;
        while (ctx->netplay.poll_remote_input(rf, rslot, rmask)) {
            if (rslot != my_slot || np_st.mode == STORM_NETPLAY_MODE_LOCAL) {
                ctx->netplay_remote_inputs[rf] = rmask;
                if (rf < ctx->netplay_frame && rf < earliest_mismatch) {
                    earliest_mismatch = rf;
                }
            }
        }
        // Rollback if peer packet arrived for an earlier frame whose predicted input differed
        if (earliest_mismatch != UINT32_MAX) {
            for (size_t idx = 0; idx < ctx->netplay_snapshots.size(); ++idx) {
                if (ctx->netplay_snapshots[idx].frame == earliest_mismatch) {
                    const uint32_t old_pred = (peer_slot == 0) ? ctx->netplay_snapshots[idx].p0_mask : ctx->netplay_snapshots[idx].p1_mask;
                    auto it_in = ctx->netplay_remote_inputs.find(earliest_mismatch);
                    if (it_in != ctx->netplay_remote_inputs.end() && it_in->second != old_pred) {
                        ctx->api->unserialize(ctx->netplay_snapshots[idx].state.data(), ctx->netplay_snapshots[idx].state.size());
                        ctx->suppress_audio = true;
                        const uint32_t end_f = ctx->netplay_frame;
                        for (uint32_t rf_i = earliest_mismatch; rf_i < end_f; ++rf_i) {
                            auto it_r = ctx->netplay_remote_inputs.find(rf_i);
                            if (it_r != ctx->netplay_remote_inputs.end()) {
                                ctx->player_keys[peer_slot] = it_r->second;
                            }
                            ctx->api->run();
                        }
                        ctx->suppress_audio = false;
                    }
                    break;
                }
            }
        }
        auto it_cur = ctx->netplay_remote_inputs.find(ctx->netplay_frame);
        if (it_cur != ctx->netplay_remote_inputs.end()) {
            ctx->player_keys[peer_slot] = it_cur->second;
        }
        // Capture pre-frame snapshot for future rollback (keep last 32 frames)
        if (np_st.mode != STORM_NETPLAY_MODE_LOCAL) {
            const size_t ssz = ctx->api->serialize_size();
            if (ssz > 0) {
                NetplayFrameSnapshot snap;
                snap.frame = ctx->netplay_frame;
                snap.p0_mask = ctx->player_keys[0];
                snap.p1_mask = ctx->player_keys[1];
                snap.state.resize(ssz);
                if (ctx->api->serialize(snap.state.data(), ssz)) {
                    if (ctx->netplay_snapshots.size() >= 32) ctx->netplay_snapshots.pop_front();
                    ctx->netplay_snapshots.push_back(std::move(snap));
                }
            }
        }
        ++ctx->netplay_frame;
    }

    bool skip_publish_frame = false;
    if (ctx->frame_skip > 0 && (++ctx->frame_skip_counter <= ctx->frame_skip)) {
        skip_publish_frame = true;
    } else {
        ctx->frame_skip_counter = 0;
    }

    // Hardware-accurate timed FDS disk swap: wait ~50 ejected frames before inserting target side
    if (ctx->fds_swap_countdown > 0) {
        --ctx->fds_swap_countdown;
        if (ctx->fds_swap_countdown == 0 && ctx->fds_swap_target_side >= 0) {
            const int t = ctx->fds_swap_target_side;
            const int ok = ctx->use_nestopia
                ? nestopia_storm_fds_set_disk_side(t >> 1, t & 1)
                : fceumm_storm_fds_set_disk_side(t >> 1, t & 1);
            if (ok) {
                ctx->fds_cur_disk = t >> 1;
                ctx->fds_cur_side = t & 1;
                ctx->fds_inserted = 1;
            }
            ctx->fds_swap_target_side = -1;
        }
    }

    const float ff = ctx->fast_forward.load(std::memory_order_acquire);
    int ra_frames = (ctx->hardcore_mode || ff > 1.05f) ? 0 : std::clamp(ctx->cfg.run_ahead_frames, 0, 2);
    if (ra_frames > 0) {
        size_t ssz = ctx->api->serialize_size();
        if (ssz > 0) {
            ctx->runahead_state.resize(ssz);
            if (ctx->api->serialize(ctx->runahead_state.data(), ssz)) {
                // Suppress speculative run-ahead audio so exactly 1x clean audio enters ring (NES-018)
                ctx->suppress_audio = true;
                for (int i = 0; i < ra_frames; ++i) {
                    ctx->api->run();
                }
                const int ra_w = ctx->video_w;
                const int ra_h = ctx->video_h;
                ctx->runahead_rgba_buf.swap(ctx->raw_rgba_back);
                ctx->api->unserialize(ctx->runahead_state.data(), ssz);
                ctx->suppress_audio = false;
                ctx->api->run();
                if (ctx->runahead_rgba_buf.size() == ctx->raw_rgba_back.size()) {
                    ctx->runahead_rgba_buf.swap(ctx->raw_rgba_back);
                    ctx->video_w = ra_w;
                    ctx->video_h = ra_h;
                }
            } else {
                ctx->suppress_audio = false;
                ctx->api->run();
            }
        } else {
            ctx->suppress_audio = false;
            ctx->api->run();
        }
    } else {
        ctx->suppress_audio = false;
        ctx->api->run();
    }

    if (!skip_publish_frame) publish_front_frame(ctx);
    ctx->pc10_hint.tick_frame();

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

STORM_NES_API void storm_nes_set_performance(StormNesContext* ctx, int cpu_overclock_pct, int frame_skip) {
    if (!ctx) return;
    if (ctx->hardcore_mode) cpu_overclock_pct = 100;
    ctx->cpu_overclock_pct = std::clamp(cpu_overclock_pct, 50, 400);
    ctx->frame_skip = std::clamp(frame_skip, 0, 4);
    ctx->vars_dirty = true;
}

STORM_NES_API void storm_nes_set_optimization_profile(StormNesContext* ctx, int profile) {
    if (!ctx) return;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    ctx->optimization_profile = std::clamp<int>(profile, STORM_OPT_LITE, STORM_OPT_HIGH_ACCURACY);
    ctx->cfg.optimization_profile = ctx->optimization_profile;
    ctx->vars_dirty = true;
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
        const float ff = ctx->fast_forward.load(std::memory_order_acquire);
        if (!std::isfinite(ff) || ff < 1.0f) {
            ctx->fast_forward.store(1.0f, std::memory_order_release);
            ctx->audio_dsp.set_fast_forward_mult(1.0f);
        }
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

} // extern "C"
