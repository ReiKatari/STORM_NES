#include "storm_nes_core_internal.hpp"

#include <algorithm>
#include <cstdio>
#include <cstring>
#include <string>
#include <vector>

namespace storm_core {

void record_dip_variable(StormNesContext* ctx, const char* key, const char* desc, const char* value_str) {
    if (!ctx || !key || !key[0]) return;
    std::string k(key);
    // Track Vs. System / core DIP options (and explicit core options declared by libretro)
    std::string d_str = desc ? desc : "";
    std::string def_val = (value_str && value_str[0]) ? std::string(value_str) : std::string();
    std::vector<std::string> choices;
    if (!d_str.empty()) {
        auto semi = d_str.find(';');
        if (semi != std::string::npos) {
            std::string rest = d_str.substr(semi + 1);
            d_str = d_str.substr(0, semi);
            size_t start = 0;
            while (start < rest.size() && rest[start] == ' ') ++start;
            while (start <= rest.size()) {
                size_t bar = rest.find('|', start);
                std::string tok = (bar == std::string::npos) ? rest.substr(start) : rest.substr(start, bar - start);
                if (!tok.empty()) choices.push_back(tok);
                if (bar == std::string::npos) break;
                start = bar + 1;
            }
            if (def_val.empty() && !choices.empty()) def_val = choices[0];
        }
    }
    for (auto& opt : ctx->dip_options) {
        if (opt.key == k) {
            if (!d_str.empty()) opt.desc = d_str;
            if (!choices.empty()) opt.choices = choices;
            if (!def_val.empty()) opt.default_val = def_val;
            if (!opt.user_overridden) opt.value = opt.default_val;
            return;
        }
    }
    CoreDipOption item;
    item.key = std::move(k);
    item.desc = std::move(d_str);
    item.default_val = def_val;
    item.value = def_val;
    item.choices = std::move(choices);
    ctx->dip_options.push_back(std::move(item));
}

void RETRO_CALLCONV storm_input_poll_cb(void) {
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
        // PlayChoice-10 special keys (NES-054); FDS disk swap/eject is driven directly via timed hooks, never JOYPAD_L/R.
        if (k & STORM_KEY_PC10_CH_SEL) mask |= (1u << RETRO_DEVICE_ID_JOYPAD_R);
        if (k & STORM_KEY_PC10_ENTER)  mask |= (1u << RETRO_DEVICE_ID_JOYPAD_START);
        if (k & STORM_KEY_PC10_RESET)  mask |= (1u << RETRO_DEVICE_ID_JOYPAD_SELECT);
        if (ctx->use_nestopia) {
            // Nestopia: L2 = Coin 1, R2 = Coin 2, L3 = Famicom Mic (direct hook also active)
            if ((k & STORM_KEY_COIN) || (ctx->coin_frames > 0 && ctx->coin_slot_last == 0))  mask |= (1u << RETRO_DEVICE_ID_JOYPAD_L2);
            if ((k & STORM_KEY_COIN2) || (ctx->coin_frames > 0 && ctx->coin_slot_last == 1)) mask |= (1u << RETRO_DEVICE_ID_JOYPAD_R2);
            if ((k & STORM_KEY_MIC) || ctx->mic_pressed) mask |= (1u << RETRO_DEVICE_ID_JOYPAD_L3);
        }
        // FCEUmm: NEVER map Mic to L3 (triggers Turbo A+B!) and NEVER map Coin2 to L2 (palette switcher!).
        // FCEUmm Mic/Coin1/Coin2/Service are driven directly via fceumm_storm_set_mic / fceumm_storm_vs_coin / fceumm_storm_vs_service.
    }
    return mask;
}

int16_t RETRO_CALLCONV storm_input_state_cb(unsigned port, unsigned device, unsigned /*index*/, unsigned id) {
    StormNesContext* ctx = g_active_ctx;
    if (!ctx) return 0;
    if (device == RETRO_DEVICE_JOYPAD) {
        uint16_t m = map_storm_keys_to_retro_mask(ctx, port);
        if (id == RETRO_DEVICE_ID_JOYPAD_MASK) return static_cast<int16_t>(m);
        if (id < 16) return (m & (1u << id)) ? 1 : 0;
        return 0;
    }
    const bool offscr = ctx->zapper_offscreen.load(std::memory_order_relaxed);
    const bool trig = ctx->zapper_pressed.load(std::memory_order_relaxed);
    const float zx = std::clamp(ctx->zapper_x.load(std::memory_order_relaxed), 0.0f, 1.0f);
    const float zy = std::clamp(ctx->zapper_y.load(std::memory_order_relaxed), 0.0f, 1.0f);
    const int16_t sx = offscr ? static_cast<int16_t>(-32768) : static_cast<int16_t>((zx * 2.0f - 1.0f) * 32767.0f);
    const int16_t sy = offscr ? static_cast<int16_t>(-32768) : static_cast<int16_t>((zy * 2.0f - 1.0f) * 32767.0f);

    if (device == RETRO_DEVICE_LIGHTGUN) {
        if (id == RETRO_DEVICE_ID_LIGHTGUN_SCREEN_X)    return sx;
        if (id == RETRO_DEVICE_ID_LIGHTGUN_SCREEN_Y)    return sy;
        if (id == RETRO_DEVICE_ID_LIGHTGUN_IS_OFFSCREEN) return offscr ? 1 : 0;
        if (id == RETRO_DEVICE_ID_LIGHTGUN_TRIGGER)     return (trig && !offscr) ? 1 : 0;
        if (id == RETRO_DEVICE_ID_LIGHTGUN_RELOAD)      return (trig && offscr) ? 1 : 0;
        return 0;
    }
    if (device == RETRO_DEVICE_POINTER) {
        if (id == RETRO_DEVICE_ID_POINTER_X)       return sx;
        if (id == RETRO_DEVICE_ID_POINTER_Y)       return sy;
        if (id == RETRO_DEVICE_ID_POINTER_PRESSED) return trig ? 1 : 0;
        return 0;
    }
    if (device == RETRO_DEVICE_MOUSE) {
        if (id == RETRO_DEVICE_ID_MOUSE_LEFT)  return (trig && !offscr) ? 1 : 0;
        if (id == RETRO_DEVICE_ID_MOUSE_RIGHT) return (trig && offscr) ? 1 : 0;
        return 0;
    }
    return 0;
}

void apply_controller_ports(StormNesContext* ctx) {
    if (!ctx || !ctx->rom_loaded || !ctx->api) return;
    ctx->api->set_controller_port_device(0, RETRO_DEVICE_JOYPAD);
    const int exp = ctx->expansion_device;
    bool want_zapper = (exp == STORM_EXP_DEVICE_ZAPPER) || (ctx->cfg.zapper_mode == 1) ||
                       (exp == STORM_EXP_DEVICE_NONE && ctx->cfg.zapper_mode == 0 && (ctx->rom_info.hw_flags & STORM_HW_ZAPPER) != 0);
    if (want_zapper) {
        // FCEUmm Zapper = SUBCLASS(MOUSE, 0); Nestopia Zapper = SUBCLASS(POINTER, 0) (NES-053)
        unsigned zap_dev = ctx->use_nestopia
            ? RETRO_DEVICE_SUBCLASS(RETRO_DEVICE_POINTER, 0)
            : RETRO_DEVICE_SUBCLASS(RETRO_DEVICE_MOUSE, 0);
        ctx->api->set_controller_port_device(1, zap_dev);
    } else if (exp == STORM_EXP_DEVICE_ARKANOID) {
        unsigned ark_dev = ctx->use_nestopia
            ? RETRO_DEVICE_SUBCLASS(RETRO_DEVICE_MOUSE, 0)
            : RETRO_DEVICE_SUBCLASS(RETRO_DEVICE_MOUSE, 1);
        ctx->api->set_controller_port_device(1, ark_dev);
    } else if (exp == STORM_EXP_DEVICE_POWERPAD_A && !ctx->use_nestopia) {
        ctx->api->set_controller_port_device(1, RETRO_DEVICE_SUBCLASS(RETRO_DEVICE_KEYBOARD, 0));
    } else if (exp == STORM_EXP_DEVICE_POWERPAD_B && !ctx->use_nestopia) {
        ctx->api->set_controller_port_device(1, RETRO_DEVICE_SUBCLASS(RETRO_DEVICE_KEYBOARD, 1));
    } else {
        ctx->api->set_controller_port_device(1, RETRO_DEVICE_JOYPAD);
    }
    bool want_4p = (exp == STORM_EXP_DEVICE_FOUR_SCORE) || (ctx->cfg.four_score_mode == 1) ||
                   (ctx->cfg.four_score_mode == 0 && (ctx->rom_info.hw_flags & STORM_HW_FOUR_SCORE) != 0);
    if (want_4p) {
        ctx->api->set_controller_port_device(2, RETRO_DEVICE_JOYPAD);
        ctx->api->set_controller_port_device(3, RETRO_DEVICE_JOYPAD);
    } else {
        ctx->api->set_controller_port_device(2, RETRO_DEVICE_NONE);
        ctx->api->set_controller_port_device(3, RETRO_DEVICE_NONE);
    }
}

void reapply_cheats(StormNesContext* ctx) {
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

} // namespace storm_core

using namespace storm_core;

extern "C" {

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
    ctx->zapper_x.store(std::clamp(norm_x, 0.0f, 1.0f), std::memory_order_relaxed);
    ctx->zapper_y.store(std::clamp(norm_y, 0.0f, 1.0f), std::memory_order_relaxed);
    ctx->zapper_pressed.store(trigger_pressed != 0, std::memory_order_relaxed);
    ctx->zapper_offscreen.store(offscreen != 0, std::memory_order_relaxed);
}

static int query_fds_total_sides(const StormNesContext* ctx, int num_disks) {
    int total_sides = std::max(1, num_disks * 2);
    if (ctx && !ctx->rom_data.empty()) {
        if (ctx->rom_data.size() >= 16 &&
            ctx->rom_data[0] == 'F' && ctx->rom_data[1] == 'D' &&
            ctx->rom_data[2] == 'S' && ctx->rom_data[3] == 0x1A) {
            const int hdr_sides = static_cast<int>(ctx->rom_data[4]);
            if (hdr_sides > 0) total_sides = std::min(total_sides, hdr_sides);
        } else if (ctx->rom_data.size() >= 65500u) {
            const int raw_sides = static_cast<int>(ctx->rom_data.size() / 65500u);
            if (raw_sides > 0) total_sides = std::min(total_sides, raw_sides);
        }
    }
    return std::max(1, total_sides);
}

STORM_NES_API void storm_nes_fds_flip_side(StormNesContext* ctx) {
    if (!ctx || ctx->rom_info.platform != STORM_PLATFORM_FDS) return;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    std::lock_guard<std::recursive_mutex> lib_lock(g_libretro_mu);
    if (!ctx->rom_loaded) return;

    int cur_disk = 0, cur_side = 0, num_disks = 1, inserted = 1;
    if (ctx->use_nestopia) {
        if (!nestopia_storm_fds_get_status(&cur_disk, &cur_side, &num_disks, &inserted)) return;
    } else {
        fceumm_storm_fds_get_status(&cur_disk, &cur_side, &num_disks, &inserted);
    }

    const int total_sides = query_fds_total_sides(ctx, num_disks);
    const int cur_linear = (ctx->fds_swap_target_side >= 0)
        ? ctx->fds_swap_target_side
        : (cur_disk * 2 + (cur_side & 1));
    const int next_linear = (cur_linear + 1) % total_sides;
    storm_nes_fds_set_disk_side(ctx, next_linear >> 1, next_linear & 1);
}

STORM_NES_API void storm_nes_fds_eject_insert(StormNesContext* ctx) {
    if (!ctx || ctx->rom_info.platform != STORM_PLATFORM_FDS) return;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    std::lock_guard<std::recursive_mutex> lib_lock(g_libretro_mu);
    if (!ctx->rom_loaded) return;

    ctx->fds_swap_countdown = 0;
    ctx->fds_swap_target_side = -1;
    const int now_inserted = ctx->use_nestopia
        ? nestopia_storm_fds_toggle_insert()
        : fceumm_storm_fds_toggle_insert();
    ctx->fds_inserted = now_inserted ? 1 : 0;

    int cur_disk = 0, cur_side = 0, num_disks = 1, inserted = ctx->fds_inserted;
    if (ctx->use_nestopia) {
        nestopia_storm_fds_get_status(&cur_disk, &cur_side, &num_disks, &inserted);
    } else {
        fceumm_storm_fds_get_status(&cur_disk, &cur_side, &num_disks, &inserted);
    }
    ctx->fds_cur_disk = cur_disk;
    ctx->fds_cur_side = cur_side & 1;
    ctx->fds_inserted = inserted;
}

STORM_NES_API int storm_nes_fds_get_status(const StormNesContext* ctx, int* out_disk, int* out_side, int* out_num_disks, int* out_inserted) {
    if (!ctx || ctx->rom_info.platform != STORM_PLATFORM_FDS) return -1;
    std::lock_guard<std::recursive_mutex> lock(const_cast<StormNesContext*>(ctx)->core_mu);
    if (ctx->rom_loaded) {
        std::lock_guard<std::recursive_mutex> lib_lock(g_libretro_mu);
        if (ctx->use_nestopia) {
            if (nestopia_storm_fds_get_status(out_disk, out_side, out_num_disks, out_inserted)) return 0;
        } else {
            fceumm_storm_fds_get_status(out_disk, out_side, out_num_disks, out_inserted);
            return 0;
        }
    }
    int fallback_disks = 1;
    if (ctx->rom_data.size() >= 16) {
        size_t payload = (ctx->rom_data[0] == 'F' && ctx->rom_data[1] == 'D' && ctx->rom_data[2] == 'S')
            ? ((ctx->rom_data.size() - 16) / 65500u)
            : (ctx->rom_data.size() / 65500u);
        if (payload >= 1) fallback_disks = static_cast<int>((payload + 1) / 2);
    }
    if (out_disk) *out_disk = ctx->fds_cur_disk;
    if (out_side) *out_side = ctx->fds_cur_side;
    if (out_num_disks) *out_num_disks = fallback_disks;
    if (out_inserted) *out_inserted = ctx->fds_inserted;
    return 0;
}

STORM_NES_API int storm_nes_fds_set_disk_side(StormNesContext* ctx, int disk, int side) {
    if (!ctx || ctx->rom_info.platform != STORM_PLATFORM_FDS) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    std::lock_guard<std::recursive_mutex> lib_lock(g_libretro_mu);
    if (!ctx->rom_loaded) return -1;

    int cur_disk = 0, cur_side = 0, num_disks = 1, inserted = 1;
    if (ctx->use_nestopia) {
        if (!nestopia_storm_fds_get_status(&cur_disk, &cur_side, &num_disks, &inserted)) return -1;
    } else {
        fceumm_storm_fds_get_status(&cur_disk, &cur_side, &num_disks, &inserted);
    }

    const int total_sides = query_fds_total_sides(ctx, num_disks);
    const int raw_target = (disk < 0 ? 0 : disk) * 2 + (side & 1);
    const int target = std::clamp(raw_target, 0, total_sides - 1);

    // Physically eject first so FDS BIOS $4032 transitions 0 -> 1 (Ejected) -> 0 (Inserted)
    if (ctx->use_nestopia) {
        nestopia_storm_fds_eject();
    } else {
        fceumm_storm_fds_eject();
    }

    ctx->fds_swap_target_side = target;
    ctx->fds_swap_countdown = 50;
    ctx->fds_cur_disk = target >> 1;
    ctx->fds_cur_side = target & 1;
    ctx->fds_inserted = 0;
    return 0;
}

STORM_NES_API void storm_nes_set_expansion_device(StormNesContext* ctx, int device_type) {
    if (!ctx) return;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    ctx->expansion_device = std::clamp<int>(device_type, STORM_EXP_DEVICE_NONE, STORM_EXP_DEVICE_FOUR_SCORE);
    if (ctx->rom_loaded) {
        std::lock_guard<std::recursive_mutex> lib_lock(g_libretro_mu);
        g_active_ctx = ctx;
        apply_controller_ports(ctx);
    }
}

STORM_NES_API int storm_nes_get_dip_options_json(const StormNesContext* ctx, char* out_buf, int buf_size) {
    if (!ctx || !out_buf || buf_size <= 2) return -1;
    std::lock_guard<std::recursive_mutex> lock(const_cast<StormNesContext*>(ctx)->core_mu);
    std::string json = "[";
    bool first = true;
    auto esc = [](const std::string& s) {
        std::string r;
        r.reserve(s.size());
        for (char c : s) {
            if (c == '"' || c == '\\') r.push_back('\\');
            r.push_back((c == '\n' || c == '\r') ? ' ' : c);
        }
        return r;
    };
    for (const auto& o : ctx->dip_options) {
        std::string lk = to_lower_str(o.key.c_str());
        if (lk.find("dip") == std::string::npos && lk.find("vs_") == std::string::npos &&
            lk.find("coin") == std::string::npos) {
            continue;
        }
        if (!first) json += ",";
        first = false;
        json += "{\"key\":\"" + esc(o.key) + "\",\"desc\":\"" + esc(o.desc) +
                "\",\"value\":\"" + esc(o.value) + "\",\"choices\":[";
        for (size_t i = 0; i < o.choices.size(); ++i) {
            if (i > 0) json += ",";
            json += "\"" + esc(o.choices[i]) + "\"";
        }
        json += "]}";
    }
    json += "]";
    std::snprintf(out_buf, static_cast<size_t>(buf_size), "%s", json.c_str());
    return 0;
}

STORM_NES_API int storm_nes_set_dip_option(StormNesContext* ctx, const char* key, const char* value) {
    if (!ctx || !key || !value) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    for (auto& o : ctx->dip_options) {
        if (o.key == key) {
            o.value = value;
            o.user_overridden = true;
            ctx->vars_dirty = true;
            return 0;
        }
    }
    CoreDipOption o;
    o.key = key;
    o.value = value;
    o.user_overridden = true;
    ctx->dip_options.push_back(std::move(o));
    ctx->vars_dirty = true;
    return 0;
}

STORM_NES_API void storm_nes_insert_coin(StormNesContext* ctx, int slot) {
    if (!ctx) return;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    ctx->coin_slot_last = (slot == 1) ? 1 : 0;
    ctx->coin_frames = 4;
    ctx->pc10_hint.on_coin_insert();
    if (ctx->rom_loaded) {
        std::lock_guard<std::recursive_mutex> lib_lock(g_libretro_mu);
        if (ctx->use_nestopia) {
            nestopia_storm_vs_coin(ctx->coin_slot_last);
        } else {
            fceumm_storm_vs_coin(ctx->coin_slot_last);
        }
    }
}

STORM_NES_API void storm_nes_set_mic(StormNesContext* ctx, int pressed) {
    if (!ctx) return;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    ctx->mic_pressed = (pressed != 0);
}


STORM_NES_API int storm_nes_pc10_is_active(const StormNesContext* ctx) {
    if (!ctx || !ctx->rom_loaded) return 0;
    std::lock_guard<std::recursive_mutex> lock(const_cast<StormNesContext*>(ctx)->core_mu);
    return ctx->pc10_hint.active ? 1 : 0;
}

STORM_NES_API int storm_nes_pc10_get_hint_json(const StormNesContext* ctx, char* out_buf, int buf_size) {
    if (!out_buf || buf_size <= 2) return -1;
    if (!ctx || !ctx->rom_loaded) {
        std::snprintf(out_buf, static_cast<size_t>(buf_size), "{\"active\":false}");
        return 0;
    }
    std::lock_guard<std::recursive_mutex> lock(const_cast<StormNesContext*>(ctx)->core_mu);
    const std::string json = ctx->pc10_hint.to_json();
    std::snprintf(out_buf, static_cast<size_t>(buf_size), "%s", json.c_str());
    return 0;
}

STORM_NES_API int storm_nes_pc10_render_hint_argb(const StormNesContext* ctx, uint32_t* dst_argb, int dst_cap_px) {
    if (!ctx || !ctx->rom_loaded || !dst_argb || dst_cap_px < storm::PlayChoiceHintState::kScreenW * storm::PlayChoiceHintState::kScreenH) {
        return -1;
    }
    std::lock_guard<std::recursive_mutex> lock(const_cast<StormNesContext*>(ctx)->core_mu);
    return ctx->pc10_hint.render_argb8888(dst_argb, dst_cap_px) ? 0 : -1;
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
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    ctx->netplay_frame = 0;
    ctx->netplay_state_synced = false;
    ctx->netplay_rx_state_buf.clear();
    ctx->netplay_rx_total = 0;
    ctx->netplay_rx_got = 0;
    ctx->netplay_remote_inputs.clear();
    ctx->netplay_snapshots.clear();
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

STORM_NES_API int storm_nes_netplay_sync_state(StormNesContext* ctx) {
    if (!ctx) return -1;
    std::lock_guard<std::recursive_mutex> lock(ctx->core_mu);
    std::lock_guard<std::recursive_mutex> lib_lock(g_libretro_mu);
    if (!ctx->rom_loaded || !ctx->api) return -1;
    g_active_ctx = ctx;
    const size_t ssz = ctx->api->serialize_size();
    if (ssz == 0) return -1;
    std::vector<uint8_t> state_buf(ssz);
    if (!ctx->api->serialize(state_buf.data(), ssz)) return -1;
    const size_t kMaxChunk = 16384u;
    const uint32_t total_sz = static_cast<uint32_t>(ssz);
    for (size_t off = 0; off < ssz; off += kMaxChunk) {
        const size_t clen = std::min(kMaxChunk, ssz - off);
        const uint32_t uoff = static_cast<uint32_t>(off);
        storm::StormMpPacket pkt{};
        pkt.frame = ctx->netplay_frame;
        pkt.channel = 5;
        pkt.player_slot = static_cast<uint8_t>(std::clamp(ctx->netplay.get_status().player_slot, 0, 1));
        pkt.flags = 0x01;
        pkt.payload.resize(10u + clen);
        pkt.payload[0] = 'S';
        pkt.payload[1] = 'T';
        pkt.payload[2] = static_cast<uint8_t>(total_sz & 0xFFu);
        pkt.payload[3] = static_cast<uint8_t>((total_sz >> 8) & 0xFFu);
        pkt.payload[4] = static_cast<uint8_t>((total_sz >> 16) & 0xFFu);
        pkt.payload[5] = static_cast<uint8_t>((total_sz >> 24) & 0xFFu);
        pkt.payload[6] = static_cast<uint8_t>(uoff & 0xFFu);
        pkt.payload[7] = static_cast<uint8_t>((uoff >> 8) & 0xFFu);
        pkt.payload[8] = static_cast<uint8_t>((uoff >> 16) & 0xFFu);
        pkt.payload[9] = static_cast<uint8_t>((uoff >> 24) & 0xFFu);
        std::memcpy(pkt.payload.data() + 10, state_buf.data() + off, clen);
        if (!ctx->netplay.send_packet(pkt)) return -1;
    }
    ctx->netplay_state_synced = true;
    return 0;
}

STORM_NES_API int storm_nes_netplay_set_relay_info(StormNesContext* ctx, int player_count, int ping_ms) {
    if (!ctx) return -1;
    ctx->netplay.set_relay_player_count(player_count, ping_ms);
    return 0;
}

STORM_NES_API int storm_nes_netplay_poll_outbound_relay(StormNesContext* ctx, uint32_t* out_frame, uint16_t* out_channel,
                                                        uint8_t* out_player_slot, uint8_t* out_flags,
                                                        uint8_t* out_payload, int max_payload_len) {
    if (!ctx) return -1;
    storm::StormMpPacket pkt{};
    if (!ctx->netplay.poll_outbound_relay_packet(pkt)) return 0;
    if (out_frame) *out_frame = pkt.frame;
    if (out_channel) *out_channel = pkt.channel;
    if (out_player_slot) *out_player_slot = pkt.player_slot;
    if (out_flags) *out_flags = pkt.flags;
    const int n = static_cast<int>(std::min<size_t>(pkt.payload.size(), static_cast<size_t>(std::max(0, max_payload_len))));
    if (out_payload && n > 0) std::memcpy(out_payload, pkt.payload.data(), static_cast<size_t>(n));
    return n + 1; // >0 means packet popped; payload length = return - 1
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
        bool matched = false;
        // Prefer libretro memory descriptors first so FDS RAM ($6000-$DFFF) and multi-bank WRAM (>8KB) map accurately (NES-062)
        if (!ctx->mem_descs.empty() && addr >= 0x2000u) {
            for (const auto& d : ctx->mem_descs) {
                if (d.ptr && addr >= d.start && addr < d.start + d.len && (d.start & 0xFFFF0000u) == 0u) {
                    size_t off = d.offset + (addr - d.start);
                    buffer[i] = static_cast<const uint8_t*>(d.ptr)[off];
                    matched = true;
                    break;
                }
            }
        }
        if (matched) continue;
        if (addr <= 0x1FFFu) {
            uint32_t off = addr & 0x07FFu;
            if (ram && off < ram_sz) buffer[i] = ram[off];
        } else if (addr >= 0x6000u && addr <= 0xDFFFu) {
            uint32_t off = addr - 0x6000u;
            if (sram && off < sram_sz) buffer[i] = sram[off];
        }
    }
    return num_bytes;
}

} // namespace storm
