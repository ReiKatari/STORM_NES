#include "storm_nes_core_internal.hpp"

#include <algorithm>
#include <cmath>
#include <cstdio>
#include <cstring>
#include <string>
#include <vector>

namespace storm_core {

void publish_front_frame(StormNesContext* ctx) {
    if (!ctx) return;
    std::lock_guard<std::mutex> flk(ctx->frame_mu);
    ctx->raw_rgba_front = ctx->raw_rgba_back;
    ctx->front_w = ctx->video_w;
    ctx->front_h = ctx->video_h;
}

void apply_core_channel_volumes_and_overclock(StormNesContext* ctx) {
    if (!ctx || !ctx->rom_loaded) return;
    if (ctx->use_nestopia) {
        nestopia_storm_set_channel_volumes(ctx->audio_cfg.channel_volumes);
        nestopia_storm_set_overclock(ctx->cfg.overclock_mode);
    } else {
        fceumm_storm_set_channel_volumes(ctx->audio_cfg.channel_volumes);
    }
}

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

    // User-overridden DIP / core option values (NES-057)
    for (const auto& opt : ctx->dip_options) {
        if (opt.user_overridden && opt.key == k && !opt.value.empty()) {
            return set_val(opt.value.c_str());
        }
    }

    const int opt_prof = ctx->optimization_profile;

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
        if ((ctx->compiler.mode() == STORM_COMPILER_PERFORMANCE || opt_prof == STORM_OPT_PERFORMANCE) && ctx->cpu_overclock_pct > 100) {
            return set_val("2x-Postrender");
        }
        return set_val("disabled");
    }
    if (std::strcmp(k, "fceumm_sndquality") == 0) {
        // REQ-F1: Band-limited High audio synthesis prevents harsh APU aliasing on all profiles except Lite.
        return set_val(opt_prof == STORM_OPT_LITE ? "Low" : "High");
    }
    if (std::strcmp(k, "fceumm_sndlowpass") == 0) {
        // E243: Never force FCEUmm's 955 Hz SexyFilter2 low-pass mud filter (preserves crystal-clear 1.3.0 audio).
        return set_val("disabled");
    }
    if (std::strcmp(k, "fceumm_apu_vrc6") == 0) return set_int((ctx->cfg.expansion_audio_vrc6 / 5) * 5);
    if (std::strcmp(k, "fceumm_apu_vrc7") == 0) return set_int((ctx->cfg.expansion_audio_vrc7 / 5) * 5);
    if (std::strcmp(k, "fceumm_apu_fds") == 0)  return set_int((ctx->cfg.expansion_audio_fds / 5) * 5);
    if (std::strcmp(k, "fceumm_apu_mmc5") == 0) return set_int((ctx->cfg.expansion_audio_mmc5 / 5) * 5);
    if (std::strcmp(k, "fceumm_apu_n163") == 0) return set_int((ctx->cfg.expansion_audio_n163 / 5) * 5);
    if (std::strcmp(k, "fceumm_zapper_mode") == 0) return set_val("pointer");
    if (std::strcmp(k, "fceumm_show_crosshair") == 0) {
        bool show = (ctx->cfg.zapper_mode == 1) || (ctx->expansion_device == STORM_EXP_DEVICE_ZAPPER) ||
                    ((ctx->rom_info.hw_flags & STORM_HW_ZAPPER) != 0 && ctx->cfg.zapper_mode == 0);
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
    if (std::strcmp(k, "nestopia_overclock") == 0) {
        if (ctx->cfg.overclock_mode == 1) return set_val("2x-Postrender");
        if (ctx->cfg.overclock_mode == 2) return set_val("2x-VBlank");
        return set_val("disabled");
    }
    if (std::strcmp(k, "nestopia_audio_filter") == 0) {
        // E243: Keep Nestopia audio crisp without forced muffled low-pass filter.
        return set_val("disabled");
    }
    if (std::strcmp(k, "nestopia_dmc_pop_reducer") == 0) {
        return set_val(opt_prof == STORM_OPT_HIGH_ACCURACY ? "enabled" : "disabled");
    }
    if (std::strcmp(k, "nestopia_overscan_v_top") == 0 || std::strcmp(k, "nestopia_overscan_v_bottom") == 0 ||
        std::strcmp(k, "nestopia_overscan_h_left") == 0 || std::strcmp(k, "nestopia_overscan_h_right") == 0) {
        return set_val(ctx->cfg.overscan_crop ? "8" : "0");
    }
    if (std::strcmp(k, "nestopia_fds_auto_insert") == 0) {
        return set_val(ctx->cfg.fds_auto_insert ? "enabled" : "disabled");
    }
    if (std::strcmp(k, "nestopia_zapper_device") == 0) return set_val("pointer");
    if (std::strcmp(k, "nestopia_show_crosshair") == 0) {
        bool show = (ctx->cfg.zapper_mode == 1) || (ctx->expansion_device == STORM_EXP_DEVICE_ZAPPER) ||
                    ((ctx->rom_info.hw_flags & STORM_HW_ZAPPER) != 0 && ctx->cfg.zapper_mode == 0);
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
        if (ctx->cfg.four_score_mode == 1 || ctx->expansion_device == STORM_EXP_DEVICE_FOUR_SCORE ||
            (ctx->rom_info.hw_flags & STORM_HW_FOUR_SCORE)) return set_val("nes");
        if (ctx->rom_info.platform == STORM_PLATFORM_FAMICOM) return set_val("famicom");
        return set_val("auto");
    }
    return false;
}

bool RETRO_CALLCONV storm_environ_cb(unsigned cmd, void* data) {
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
        case RETRO_ENVIRONMENT_SET_VARIABLES: {
            if (!data || !ctx) return false;
            const auto* vars = static_cast<const struct retro_variable*>(data);
            for (const auto* v = vars; v && v->key; ++v) {
                record_dip_variable(ctx, v->key, v->value, nullptr);
            }
            return true;
        }
        case RETRO_ENVIRONMENT_GET_CORE_OPTIONS_VERSION: {
            if (data) *static_cast<unsigned*>(data) = 2u;
            return true;
        }
        case RETRO_ENVIRONMENT_SET_CORE_OPTIONS: {
            if (!data || !ctx) return false;
            const auto* opts = static_cast<const struct retro_core_option_definition*>(data);
            for (const auto* o = opts; o && o->key; ++o) {
                std::string desc = o->desc ? o->desc : o->key;
                desc += "; ";
                for (int vi = 0; vi < RETRO_NUM_CORE_OPTION_VALUES_MAX && o->values[vi].value; ++vi) {
                    if (vi > 0) desc += "|";
                    desc += o->values[vi].value;
                }
                record_dip_variable(ctx, o->key, desc.c_str(), o->default_value);
            }
            return true;
        }
        case RETRO_ENVIRONMENT_SET_CORE_OPTIONS_INTL: {
            if (!data || !ctx) return false;
            const auto* intl = static_cast<const struct retro_core_options_intl*>(data);
            const auto* opts = intl ? (intl->local ? intl->local : intl->us) : nullptr;
            for (const auto* o = opts; o && o->key; ++o) {
                std::string desc = o->desc ? o->desc : o->key;
                desc += "; ";
                for (int vi = 0; vi < RETRO_NUM_CORE_OPTION_VALUES_MAX && o->values[vi].value; ++vi) {
                    if (vi > 0) desc += "|";
                    desc += o->values[vi].value;
                }
                record_dip_variable(ctx, o->key, desc.c_str(), o->default_value);
            }
            return true;
        }
        case RETRO_ENVIRONMENT_SET_CORE_OPTIONS_V2: {
            if (!data || !ctx) return false;
            const auto* v2 = static_cast<const struct retro_core_options_v2*>(data);
            for (const auto* o = (v2 ? v2->definitions : nullptr); o && o->key; ++o) {
                std::string desc = o->desc ? o->desc : o->key;
                desc += "; ";
                for (int vi = 0; vi < RETRO_NUM_CORE_OPTION_VALUES_MAX && o->values[vi].value; ++vi) {
                    if (vi > 0) desc += "|";
                    desc += o->values[vi].value;
                }
                record_dip_variable(ctx, o->key, desc.c_str(), o->default_value);
            }
            return true;
        }
        case RETRO_ENVIRONMENT_SET_CORE_OPTIONS_V2_INTL: {
            if (!data || !ctx) return false;
            const auto* v2 = static_cast<const struct retro_core_options_v2_intl*>(data);
            const auto* opts = v2 ? (v2->local ? v2->local->definitions : (v2->us ? v2->us->definitions : nullptr)) : nullptr;
            for (const auto* o = opts; o && o->key; ++o) {
                std::string desc = o->desc ? o->desc : o->key;
                desc += "; ";
                for (int vi = 0; vi < RETRO_NUM_CORE_OPTION_VALUES_MAX && o->values[vi].value; ++vi) {
                    if (vi > 0) desc += "|";
                    desc += o->values[vi].value;
                }
                record_dip_variable(ctx, o->key, desc.c_str(), o->default_value);
            }
            return true;
        }
        case RETRO_ENVIRONMENT_SET_CORE_OPTIONS_UPDATE_DISPLAY_CALLBACK:
        case RETRO_ENVIRONMENT_SET_CORE_OPTIONS_DISPLAY:
        case RETRO_ENVIRONMENT_SET_DISK_CONTROL_INTERFACE:
        case RETRO_ENVIRONMENT_SET_DISK_CONTROL_EXT_INTERFACE:
        case RETRO_ENVIRONMENT_SET_CONTENT_INFO_OVERRIDE:
            return true;
        default:
            return false;
    }
}


#if defined(__ARM_NEON)
#include <arm_neon.h>
#elif defined(__SSE2__) || defined(_M_X64) || defined(_M_IX86)
#include <emmintrin.h>
#endif

static inline void storm_convert_rgb565_row_simd(const uint16_t* p16, uint32_t* dst, unsigned width) {
    unsigned x = 0;
#if defined(__ARM_NEON)
    const uint16x8_t m5 = vdupq_n_u16(0x1Fu);
    const uint16x8_t m6 = vdupq_n_u16(0x3Fu);
    const uint8x8_t a8 = vdup_n_u8(0xFFu);
    for (; x + 8 <= width; x += 8) {
        uint16x8_t v = vld1q_u16(p16 + x);
        uint16x8_t r5 = vshrq_n_u16(v, 11);
        uint16x8_t g6 = vandq_u16(vshrq_n_u16(v, 5), m6);
        uint16x8_t b5 = vandq_u16(v, m5);
        uint8x8x4_t rgba;
        rgba.val[0] = vmovn_u16(vorrq_u16(vshlq_n_u16(r5, 3), vshrq_n_u16(r5, 2)));
        rgba.val[1] = vmovn_u16(vorrq_u16(vshlq_n_u16(g6, 2), vshrq_n_u16(g6, 4)));
        rgba.val[2] = vmovn_u16(vorrq_u16(vshlq_n_u16(b5, 3), vshrq_n_u16(b5, 2)));
        rgba.val[3] = a8;
        vst4_u8(reinterpret_cast<uint8_t*>(dst + x), rgba);
    }
#elif defined(__SSE2__) || defined(_M_X64) || defined(_M_IX86)
    const __m128i m5 = _mm_set1_epi32(0x1F);
    const __m128i m6 = _mm_set1_epi32(0x3F);
    const __m128i a_mask = _mm_set1_epi32(static_cast<int>(0xFF000000u));
    const __m128i zero = _mm_setzero_si128();
    for (; x + 4 <= width; x += 4) {
        __m128i v16 = _mm_loadl_epi64(reinterpret_cast<const __m128i*>(p16 + x));
        __m128i v = _mm_unpacklo_epi16(v16, zero);
        __m128i r5 = _mm_srli_epi32(v, 11);
        __m128i g6 = _mm_and_si128(_mm_srli_epi32(v, 5), m6);
        __m128i b5 = _mm_and_si128(v, m5);
        __m128i r = _mm_or_si128(_mm_slli_epi32(r5, 3), _mm_srli_epi32(r5, 2));
        __m128i g = _mm_or_si128(_mm_slli_epi32(g6, 2), _mm_srli_epi32(g6, 4));
        __m128i b = _mm_or_si128(_mm_slli_epi32(b5, 3), _mm_srli_epi32(b5, 2));
        __m128i out = _mm_or_si128(_mm_or_si128(a_mask, _mm_slli_epi32(b, 16)), _mm_or_si128(_mm_slli_epi32(g, 8), r));
        _mm_storeu_si128(reinterpret_cast<__m128i*>(dst + x), out);
    }
#endif
    for (; x < width; ++x) {
        const uint16_t v = p16[x];
        const uint32_t r5 = (v >> 11) & 0x1Fu;
        const uint32_t g6 = (v >> 5) & 0x3Fu;
        const uint32_t b5 = v & 0x1Fu;
        const uint32_t r = (r5 << 3) | (r5 >> 2);
        const uint32_t g = (g6 << 2) | (g6 >> 4);
        const uint32_t b = (b5 << 3) | (b5 >> 2);
        dst[x] = 0xFF000000u | (b << 16) | (g << 8) | r;
    }
}

void RETRO_CALLCONV storm_video_refresh_cb(const void* data, unsigned width, unsigned height, size_t pitch) {
    StormNesContext* ctx = g_active_ctx;
    if (!ctx || !data || width == 0 || height == 0) return;
    ctx->video_w = static_cast<int>(width);
    ctx->video_h = static_cast<int>(height);
    const size_t total = static_cast<size_t>(width) * static_cast<size_t>(height);
    ctx->raw_rgba_back.resize(total);
    uint32_t* dst = ctx->raw_rgba_back.data();

    if (ctx->libretro_pixfmt == RETRO_PIXEL_FORMAT_XRGB8888) {
        const auto* src = static_cast<const uint8_t*>(data);
        const bool use_simd = ctx->compiler.simd_active();
        storm::StormCompiler::blit_xrgb8888_to_rgba(src, pitch, dst, static_cast<int>(width), static_cast<int>(height), use_simd);
        if (use_simd) ctx->compiler.record_simd_frame();
    } else if (ctx->libretro_pixfmt == RETRO_PIXEL_FORMAT_RGB565) {
        const auto* src = static_cast<const uint8_t*>(data);
        for (unsigned y = 0; y < height; ++y) {
            storm_convert_rgb565_row_simd(
                reinterpret_cast<const uint16_t*>(src + static_cast<size_t>(y) * pitch),
                dst + static_cast<size_t>(y) * width,
                width);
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

size_t RETRO_CALLCONV storm_audio_sample_batch_cb(const int16_t* data, size_t frames) {
    StormNesContext* ctx = g_active_ctx;
    if (ctx && !ctx->suppress_audio && data && frames > 0) {
        ctx->audio_dsp.push_source_frames(data, static_cast<int>(frames), ctx->src_sample_rate, ctx->audio_cfg);
    }
    return frames;
}

void RETRO_CALLCONV storm_audio_sample_cb(int16_t left, int16_t right) {
    int16_t buf[2] = {left, right};
    storm_audio_sample_batch_cb(buf, 1);
}

} // namespace storm_core

using namespace storm_core;

extern "C" {

STORM_NES_API void storm_nes_set_fast_forward(StormNesContext* ctx, float mult) {
    if (!ctx) return;
    if (!std::isfinite(mult)) mult = 1.0f;
    if (mult <= 0.0f) mult = 16.0f;
    if (ctx->hardcore_mode && mult < 1.0f) mult = 1.0f;
    float clamped = std::clamp(mult, 0.25f, 16.0f);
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
    std::lock_guard<std::mutex> flk(ctx->frame_mu);
    if (!ctx->rom_loaded || ctx->raw_rgba_front.empty()) return -1;
    const bool use_simd = ctx->compiler.simd_active();
    ctx->video_pp.process_frame(ctx->raw_rgba_front.data(), ctx->front_w, ctx->front_h,
                                ctx->cfg.color_correction_mode, 0, ctx->cfg.video_filter,
                                false, dst, dst_stride_px, pixel_format, use_simd);
    if (use_simd) ctx->compiler.record_simd_frame();
    return 0;
}

STORM_NES_API int storm_nes_get_raw_frame_rgba(const StormNesContext* ctx, const uint32_t** out_ptr, int* out_w, int* out_h) {
    if (!ctx || !out_ptr || !ctx->rom_loaded) return -1;
    std::lock_guard<std::mutex> flk(ctx->frame_mu);
    if (ctx->raw_rgba_front.empty()) return -1;
    *out_ptr = ctx->raw_rgba_front.data();
    if (out_w) *out_w = ctx->front_w;
    if (out_h) *out_h = ctx->front_h;
    return 0;
}

STORM_NES_API int storm_nes_copy_raw_frame_rgba(const StormNesContext* ctx, uint32_t* dst, int dst_cap_px, int* out_w, int* out_h) {
    if (!ctx || !dst || dst_cap_px <= 0 || !ctx->rom_loaded) return -1;
    std::lock_guard<std::mutex> flk(ctx->frame_mu);
    if (ctx->raw_rgba_front.empty()) return -1;
    const int n = std::min<int>(static_cast<int>(ctx->raw_rgba_front.size()), dst_cap_px);
    std::memcpy(dst, ctx->raw_rgba_front.data(), static_cast<size_t>(n) * sizeof(uint32_t));
    if (out_w) *out_w = ctx->front_w;
    if (out_h) *out_h = ctx->front_h;
    return 0;
}

STORM_NES_API int storm_nes_get_color_correction_mode(const StormNesContext* ctx) {
    return ctx ? ctx->cfg.color_correction_mode : STORM_COLOR_CORRECTION_DISABLED;
}

STORM_NES_API int storm_nes_render_postprocess_preview(const uint32_t* src_rgba, int w, int h,
                                                       int filter_mode, int cc_mode,
                                                       uint32_t* dst_rgba, int dst_w, int dst_h) {
    if (!src_rgba || !dst_rgba || w <= 0 || h <= 0 || dst_w <= 0 || dst_h <= 0) return -1;
    std::vector<uint32_t> corrected(static_cast<size_t>(w) * static_cast<size_t>(h));
    storm::VideoPostProcessor pp;
    pp.process_frame(src_rgba, w, h, cc_mode, 0, STORM_VIDEO_FILTER_NEAREST, false,
                     corrected.data(), w, STORM_PIXEL_FORMAT_RGBA8888, true);

    std::vector<uint32_t> scaled_buf;
    const uint32_t* up_src = corrected.data();
    int up_w = w;
    int up_h = h;
    if (filter_mode == STORM_VIDEO_FILTER_XBRZ_LITE || filter_mode == STORM_VIDEO_FILTER_LCD_GRID ||
        filter_mode == STORM_VIDEO_FILTER_CRT_SCANLINES) {
        int scale = std::clamp(std::max(dst_w / w, dst_h / h), 1, 3);
        if (scale >= 2) {
            int um = STORM_UPSCALE_NONE;
            if (filter_mode == STORM_VIDEO_FILTER_XBRZ_LITE) um = STORM_UPSCALE_XBRZ;
            else if (filter_mode == STORM_VIDEO_FILTER_LCD_GRID) um = STORM_UPSCALE_LCD_HD;
            else if (filter_mode == STORM_VIDEO_FILTER_CRT_SCANLINES) um = STORM_UPSCALE_CRT_HD;
            storm::upscale_rgba_frame(corrected.data(), w, h, scale, um, scaled_buf, up_w, up_h);
            if (!scaled_buf.empty()) up_src = scaled_buf.data();
        }
    }

    const bool linear = (filter_mode != STORM_VIDEO_FILTER_NEAREST);
    for (int y = 0; y < dst_h; ++y) {
        const float fy = (static_cast<float>(y) + 0.5f) * static_cast<float>(up_h) / static_cast<float>(dst_h) - 0.5f;
        const int y0 = std::clamp(static_cast<int>(std::floor(fy)), 0, up_h - 1);
        const int y1 = std::min(y0 + 1, up_h - 1);
        const float wy = linear ? std::clamp(fy - static_cast<float>(y0), 0.0f, 1.0f) : 0.0f;
        for (int x = 0; x < dst_w; ++x) {
            const float fx = (static_cast<float>(x) + 0.5f) * static_cast<float>(up_w) / static_cast<float>(dst_w) - 0.5f;
            const int x0 = std::clamp(static_cast<int>(std::floor(fx)), 0, up_w - 1);
            const int x1 = std::min(x0 + 1, up_w - 1);
            const float wx = linear ? std::clamp(fx - static_cast<float>(x0), 0.0f, 1.0f) : 0.0f;

            const uint32_t c00 = up_src[y0 * up_w + x0];
            const uint32_t c10 = up_src[y0 * up_w + x1];
            const uint32_t c01 = up_src[y1 * up_w + x0];
            const uint32_t c11 = up_src[y1 * up_w + x1];
            auto interp = [&](int shift) -> uint32_t {
                float p00 = static_cast<float>((c00 >> shift) & 0xFFu);
                float p10 = static_cast<float>((c10 >> shift) & 0xFFu);
                float p01 = static_cast<float>((c01 >> shift) & 0xFFu);
                float p11 = static_cast<float>((c11 >> shift) & 0xFFu);
                float v = (p00 * (1.0f - wx) + p10 * wx) * (1.0f - wy) +
                          (p01 * (1.0f - wx) + p11 * wx) * wy;
                return static_cast<uint32_t>(std::clamp(static_cast<int>(v + 0.5f), 0, 255));
            };
            uint32_t r = interp(0);
            uint32_t g = interp(8);
            uint32_t b = interp(16);
            if (filter_mode == STORM_VIDEO_FILTER_CRT_SCANLINES && (y % 2 == 1)) {
                r = (r * 78u) / 100u;
                g = (g * 78u) / 100u;
                b = (b * 78u) / 100u;
            } else if (filter_mode == STORM_VIDEO_FILTER_RGB_SUBPIXEL) {
                int sub = x % 3;
                if (sub == 0) { g = g * 85u / 100u; b = b * 85u / 100u; }
                else if (sub == 1) { r = r * 85u / 100u; b = b * 85u / 100u; }
                else { r = r * 85u / 100u; g = g * 85u / 100u; }
            }
            dst_rgba[y * dst_w + x] = 0xFF000000u | (b << 16) | (g << 8) | r;
        }
    }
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


STORM_NES_API void storm_nes_set_audio_latency_ms(StormNesContext* ctx, int latency_ms) {
    (void)ctx;
    (void)latency_ms;
}


STORM_NES_API void storm_nes_set_audio_stereo_panorama(StormNesContext* ctx, int level_0_to_12) {
    if (ctx) ctx->audio_dsp.set_stereo_panorama(level_0_to_12);
}

STORM_NES_API void storm_nes_flush_rewind_audio(StormNesContext* ctx) {
    if (!ctx) return;
    ctx->audio_dsp.flush_rewind_audio();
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
    // E242: suppress audio during rewind replay step and flush DSP afterwards
    ctx->suppress_audio = true;
    ctx->api->run();
    ctx->suppress_audio = false;
    ctx->audio_dsp.flush_rewind_audio();
    publish_front_frame(ctx);
    return 0;
}

STORM_NES_API int storm_nes_rewind_available_frames(const StormNesContext* ctx) {
    return ctx ? ctx->rewind.available_frames() : 0;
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
    if (!ctx || !dst || !ctx->rom_loaded) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    std::vector<uint32_t> src_copy;
    int w = 0, h = 0;
    {
        std::lock_guard<std::mutex> flk(ctx->frame_mu);
        if (ctx->raw_rgba_front.empty()) return -1;
        src_copy = ctx->raw_rgba_front;
        w = ctx->front_w;
        h = ctx->front_h;
    }
    const int scale = std::clamp(ctx->upscale_scale, 1, 4);
    const bool use_simd = ctx->compiler.simd_active();
    if (scale <= 1) {
        if (out_w) *out_w = w;
        if (out_h) *out_h = h;
        return storm_nes_copy_frame(ctx, dst, dst_stride_px, pixel_format);
    }
    if (out_w) *out_w = w * scale;
    if (out_h) *out_h = h * scale;
    storm::upscale_rgba_frame_to(src_copy.data(), w, h, scale, ctx->upscale_mode,
                                 dst, dst_stride_px, pixel_format, use_simd, ctx->upscaled_rgba_buf);
    if (use_simd) ctx->compiler.record_simd_frame();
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
