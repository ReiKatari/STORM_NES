#ifndef STORM_NES_CORE_INTERNAL_HPP
#define STORM_NES_CORE_INTERNAL_HPP

#include "storm_nes_core.h"
#include "storm_internal.hpp"
#include "storm_pc10_hint.hpp"

extern "C" {
#include "libretro.h"
#include "streams/trans_stream.h"
#include "rc_hash.h"
#include "rc_consoles.h"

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

void fceumm_storm_set_channel_volumes(const float vols[6]);
void fceumm_storm_set_mic(int pressed);
void fceumm_storm_vs_coin(int slot);
void fceumm_storm_vs_service(int pressed);
void fceumm_storm_fds_eject(void);
int  fceumm_storm_fds_toggle_insert(void);
void fceumm_storm_fds_get_status(int* out_disk, int* out_side, int* out_num_disks, int* out_inserted);
int  fceumm_storm_fds_set_disk_side(int disk, int side);

void nestopia_storm_set_channel_volumes(const float vols[6]);
void nestopia_storm_set_mic(int pressed);
void nestopia_storm_vs_coin(int slot);
void nestopia_storm_set_overclock(int mode);
void nestopia_storm_fds_eject(void);
int  nestopia_storm_fds_toggle_insert(void);
int  nestopia_storm_fds_get_status(int* out_disk, int* out_side, int* out_num_disks, int* out_inserted);
int  nestopia_storm_fds_set_disk_side(int disk, int side);
}

#include <atomic>
#include <cstddef>
#include <cstdint>
#include <deque>
#include <map>
#include <mutex>
#include <string>
#include <vector>

namespace storm_core {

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

struct ActiveCheat {
    std::string name;
    std::string code;
    bool enabled = true;
};

struct CoreDipOption {
    std::string key;
    std::string desc;
    std::string default_val;
    std::string value;
    std::vector<std::string> choices;
    bool user_overridden = false;
};

struct NetplayFrameSnapshot {
    uint32_t frame = 0;
    uint32_t p0_mask = 0;
    uint32_t p1_mask = 0;
    std::vector<uint8_t> state;
};

extern const LibretroApi kFceummApi;
extern const LibretroApi kNestopiaApi;
extern std::recursive_mutex g_libretro_mu;
extern StormNesContext* g_active_ctx;
extern StormNesContext* g_loaded_ctx;

} // namespace storm_core

struct StormNesContext {
    std::recursive_mutex core_mu;
    mutable std::mutex frame_mu;
    StormNesConfig cfg{};
    StormNesAudioConfig audio_cfg{};
    StormNesRomInfo rom_info{};

    bool rom_loaded = false;
    bool use_nestopia = false;
    const storm_core::LibretroApi* api = &storm_core::kFceummApi;
    std::vector<uint8_t> rom_data;
    std::string rom_virtual_name;
    std::string ext_dir;
    std::string ext_name;
    std::string ext_ext;
    retro_game_info_ext game_info_ext{};
    std::string system_dir = ".";
    std::string save_dir = ".";
    bool vars_dirty = true;
    bool suppress_audio = false;

    int video_w = 256;
    int video_h = 240;
    int front_w = 256;
    int front_h = 240;
    float fps = 60.0988f;
    double src_sample_rate = 48000.0;
    unsigned libretro_pixfmt = RETRO_PIXEL_FORMAT_XRGB8888;
    std::vector<uint32_t> raw_rgba_back;
    std::vector<uint32_t> raw_rgba_front;
    std::vector<uint32_t> runahead_rgba_buf;
    std::vector<uint32_t> pp_rgba_buf;
    std::vector<uint32_t> upscaled_rgba_buf;
    storm::VideoPostProcessor video_pp;

    storm::AudioDsp audio_dsp;
    std::atomic<float> fast_forward{1.0f};
    int upscale_scale = 1;
    int upscale_mode = STORM_UPSCALE_NONE;
    int cpu_overclock_pct = 100;
    int frame_skip = 0;
    int frame_skip_counter = 0;
    int optimization_profile = STORM_OPT_BALANCED;
    bool user_rewind_custom = false;

    uint32_t player_keys[4] = {0, 0, 0, 0};
    std::atomic<float> zapper_x{0.5f};
    std::atomic<float> zapper_y{0.5f};
    std::atomic<bool> zapper_pressed{false};
    std::atomic<bool> zapper_offscreen{false};
    int fds_swap_target_side = -1;
    int fds_swap_countdown = 0;
    int fds_cur_disk = 0;
    int fds_cur_side = 0;
    int fds_inserted = 1;
    int coin_frames = 0;
    int coin_slot_last = 0;
    uint32_t prev_arcade_keys = 0;
    bool mic_pressed = false;
    int expansion_device = STORM_EXP_DEVICE_NONE;
    std::vector<storm_core::CoreDipOption> dip_options;
    storm::PlayChoiceHintState pc10_hint;

    std::vector<retro_memory_descriptor> mem_descs;

    storm::RewindRingBuffer rewind;
    std::vector<uint8_t> scratch_state;
    std::vector<uint8_t> runahead_state;
    std::vector<storm_core::ActiveCheat> cheats;
    storm::MemSearchSession mem_search;
    storm::StormCompiler compiler;
    storm::StormRaState* ra_state = nullptr;
    bool hardcore_mode = false;
    bool sram_dirty = false;
    std::vector<uint8_t> last_sram_snapshot;
    char loaded_ra_hash[33] = {};
    storm::StormNetplayTransport netplay{};
    uint32_t netplay_frame = 0;
    bool netplay_state_synced = false;
    std::vector<uint8_t> netplay_rx_state_buf;
    uint32_t netplay_rx_total = 0;
    uint32_t netplay_rx_got = 0;
    std::map<uint32_t, uint32_t> netplay_remote_inputs;
    std::deque<storm_core::NetplayFrameSnapshot> netplay_snapshots;
    storm::StormTripleBuffer<std::vector<uint32_t>> b2_triple_buf{};
};

namespace storm_core {

// Archive & ROM utilities (storm_nes_archive.cpp)
bool read_file_bytes(const char* path, std::vector<uint8_t>& out);
bool write_file_bytes(const char* path, const void* data, size_t size);
std::string to_lower_str(const char* s);
std::string to_lower_ext(const char* path);
std::string dirname_of(const char* path);
std::string basename_no_ext(const char* path);
bool extract_nes_from_zip(const std::vector<uint8_t>& zip_bytes,
                          std::vector<uint8_t>& out_rom,
                          std::string& out_name);
bool load_rom_from_path(const char* path, std::vector<uint8_t>& out, std::string& out_name);
bool unwrap_zip_buffer_if_needed(const uint8_t* data, size_t size, const char* virtual_name,
                                 std::vector<uint8_t>& out_bytes, std::string& out_vname);
void fill_rom_info(const uint8_t* data, size_t size, const char* name_hint, StormNesRomInfo* out);

// NSFE -> NSF container helpers (storm_nes_nsfe.cpp)
bool is_nsfe_magic(const uint8_t* data, size_t size);
bool is_nsf_magic(const uint8_t* data, size_t size);
bool convert_nsfe_to_nsf(const uint8_t* data, size_t size,
                         std::vector<uint8_t>& out_nsf,
                         std::string* out_title = nullptr,
                         std::string* out_artist = nullptr);
void parse_nsfe_metadata(const uint8_t* data, size_t size,
                         std::string& out_title, std::string& out_artist,
                         uint8_t& out_region, uint8_t& out_chips);

// Input & peripheral callbacks (storm_nes_input.cpp)
void record_dip_variable(StormNesContext* ctx, const char* key, const char* desc, const char* value_str);
void RETRO_CALLCONV storm_input_poll_cb(void);
int16_t RETRO_CALLCONV storm_input_state_cb(unsigned port, unsigned device, unsigned index, unsigned id);
void apply_controller_ports(StormNesContext* ctx);
void reapply_cheats(StormNesContext* ctx);

// Video, audio & environment callbacks (storm_nes_video_audio.cpp)
void publish_front_frame(StormNesContext* ctx);
void apply_core_channel_volumes_and_overclock(StormNesContext* ctx);
bool RETRO_CALLCONV storm_environ_cb(unsigned cmd, void* data);
void RETRO_CALLCONV storm_video_refresh_cb(const void* data, unsigned width, unsigned height, size_t pitch);
size_t RETRO_CALLCONV storm_audio_sample_batch_cb(const int16_t* data, size_t frames);
void RETRO_CALLCONV storm_audio_sample_cb(int16_t left, int16_t right);

// Core lifecycle helpers (storm_nes_core.cpp)
void unload_backend_locked(StormNesContext* ctx);
int init_backend_with_rom_locked(StormNesContext* ctx);

} // namespace storm_core

#endif // STORM_NES_CORE_INTERNAL_HPP
