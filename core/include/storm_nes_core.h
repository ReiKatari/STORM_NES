#ifndef STORM_NES_CORE_H
#define STORM_NES_CORE_H

#include <stddef.h>
#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

#if defined(_WIN32)
  #if defined(STORM_NES_STATIC)
    #define STORM_NES_API
  #elif defined(STORM_NES_EXPORTS)
    #define STORM_NES_API __declspec(dllexport)
  #else
    #define STORM_NES_API __declspec(dllimport)
  #endif
#else
  #define STORM_NES_API __attribute__((visibility("default")))
#endif

#define STORM_NES_VERSION_STRING "1.4.23"
#define STORM_CORE_BRAND_NAME     "STORM CORE"
#define STORM_COMPILER_BRAND_NAME "STORM COMPILER"

/* Key bitmask */
enum {
    STORM_KEY_A           = 1u << 0,
    STORM_KEY_B           = 1u << 1,
    STORM_KEY_SELECT      = 1u << 2,
    STORM_KEY_START       = 1u << 3,
    STORM_KEY_RIGHT       = 1u << 4,
    STORM_KEY_LEFT        = 1u << 5,
    STORM_KEY_UP          = 1u << 6,
    STORM_KEY_DOWN        = 1u << 7,
    STORM_KEY_DISK_FLIP   = 1u << 8,   /* FDS Side A/B flip */
    STORM_KEY_DISK_EJECT  = 1u << 9,   /* FDS Insert/Eject disk */
    STORM_KEY_MIC         = 1u << 10,  /* Famicom Controller 2 Mic */
    STORM_KEY_COIN        = 1u << 11,  /* Vs. System / PlayChoice-10 Insert Coin 1 */
    STORM_KEY_COIN2       = 1u << 12,  /* Vs. System Insert Coin 2 */
    STORM_KEY_POWER       = 1u << 13,  /* Power / Reset */
    STORM_KEY_SERVICE     = 1u << 14,  /* Vs. System Service Button */
    STORM_KEY_PC10_CH_SEL = 1u << 15,  /* PlayChoice-10 Channel Select */
    STORM_KEY_PC10_ENTER  = 1u << 16,  /* PlayChoice-10 Enter */
    STORM_KEY_PC10_RESET  = 1u << 17,  /* PlayChoice-10 Reset */
};

/* Expansion port devices (NES-058) */
enum {
    STORM_EXP_DEVICE_NONE       = 0,
    STORM_EXP_DEVICE_ZAPPER     = 1,
    STORM_EXP_DEVICE_ARKANOID   = 2,
    STORM_EXP_DEVICE_POWERPAD_A = 3,
    STORM_EXP_DEVICE_POWERPAD_B = 4,
    STORM_EXP_DEVICE_FOUR_SCORE = 5,
};

/* 7 NES / Famicom / Arcade / Homebrew Platform identifiers */
enum {
    STORM_PLATFORM_NONE         = 0,
    STORM_PLATFORM_NES          = 1, /* Nintendo Entertainment System */
    STORM_PLATFORM_FAMICOM      = 2, /* Nintendo Family Computer */
    STORM_PLATFORM_FDS          = 3, /* Nintendo Famicom Disk System */
    STORM_PLATFORM_DENDY        = 4, /* Steepler Dendy (PAL-D 50Hz) */
    STORM_PLATFORM_VS_SYSTEM    = 5, /* Nintendo Vs. System */
    STORM_PLATFORM_PLAYCHOICE10 = 6, /* Nintendo PlayChoice-10 */
    STORM_PLATFORM_NESMAKER     = 7, /* NESmaker */
    STORM_PLATFORM_NSF          = 8, /* NES Sound Format (.nsf / .nsfe) */
};

/* Internal engine routing (reported publicly as STORM CORE) */
enum {
    STORM_CORE_AUTO     = 0,
    STORM_CORE_FCEUMM   = 1,
    STORM_CORE_NESTOPIA = 2,
};

/* 5-profile STORM COMPILER execution modes */
enum {
    STORM_COMPILER_LOW_LATENCY = 0, /* Tuned fast pipeline + run-ahead + minimal audio lag */
    STORM_COMPILER_BALANCED    = 1, /* Default balanced pipeline + SIMD */
    STORM_COMPILER_PERFORMANCE = 2, /* Maximum speed + optional overclock + SIMD */
    STORM_COMPILER_MAXIMUM     = 3, /* Full quality expansion audio + zero-copy + SIMD */
    STORM_COMPILER_ACCURACY    = 4, /* Cycle-accurate PPU/APU/mapper pipeline */
    STORM_COMPILER_AUTO        = 5, /* Adaptive device/platform selection */
    STORM_COMPILER_OFF         = 0,
    STORM_COMPILER_COMPATIBILITY = 0,
    STORM_COMPILER_ULTRA       = 3,
};

/* Device Optimization Profiles */
enum {
    STORM_OPT_LITE          = 0,
    STORM_OPT_BALANCED      = 1,
    STORM_OPT_PERFORMANCE   = 2,
    STORM_OPT_HIGH_ACCURACY = 3,
};

/* Region timing override */
enum {
    STORM_REGION_AUTO  = 0,
    STORM_REGION_NTSC  = 1, /* 60.0988 Hz */
    STORM_REGION_PAL   = 2, /* 50.0070 Hz */
    STORM_REGION_DENDY = 3, /* PAL-D 50.0070 Hz with NTSC-like vblank timing */
};

/* NES Color Palette presets */
enum {
    STORM_NES_PALETTE_DEFAULT         = 0,
    STORM_NES_PALETTE_SONY_CXA2025AS  = 1,
    STORM_NES_PALETTE_CANONICAL       = 2,
    STORM_NES_PALETTE_RGB_PPU         = 3,
    STORM_NES_PALETTE_UNSATURATED     = 4,
    STORM_NES_PALETTE_WAVEBEAM        = 5,
    STORM_NES_PALETTE_SMOOTH_FBX      = 6,
    STORM_NES_PALETTE_COMPOSITE       = 7,
};

/* Pixel output formats */
enum {
    STORM_PIXEL_FORMAT_RGBA8888 = 0,
    STORM_PIXEL_FORMAT_BGRA8888 = 1,
};

/* Color correction modes */
enum {
    STORM_COLOR_CORRECTION_DISABLED        = 0,
    STORM_COLOR_CORRECTION_CORRECT_CURVES  = 1,
    STORM_COLOR_CORRECTION_MODERN_BALANCED = 2,
    STORM_COLOR_CORRECTION_MODERN_BOOST    = 3,
    STORM_COLOR_CORRECTION_REDUCE_CONTRAST = 4,
    STORM_COLOR_CORRECTION_LOW_CONTRAST    = 5,
    STORM_COLOR_CORRECTION_MODERN_ACCURATE = 6,
    STORM_COLOR_CORRECTION_GBA_AGB_AGS     = 7,
};

/* Video filter modes */
enum {
    STORM_VIDEO_FILTER_NEAREST        = 0,
    STORM_VIDEO_FILTER_BILINEAR       = 1,
    STORM_VIDEO_FILTER_LCD_GRID       = 2,
    STORM_VIDEO_FILTER_RGB_SUBPIXEL   = 3,
    STORM_VIDEO_FILTER_XBRZ_LITE      = 4,
    STORM_VIDEO_FILTER_CRT_SCANLINES  = 5,
    STORM_VIDEO_FILTER_SHARP_BILINEAR = 6,
    STORM_VIDEO_FILTER_FSR1           = 7,
    STORM_VIDEO_FILTER_FSR3           = 8,
};

/* Audio high-pass filter modes */
enum {
    STORM_AUDIO_HIGHPASS_OFF       = 0,
    STORM_AUDIO_HIGHPASS_ACCURATE  = 1,
    STORM_AUDIO_HIGHPASS_REMOVE_DC = 2,
};

/* Audio interpolation modes */
enum {
    STORM_AUDIO_INTERP_NEAREST = 0,
    STORM_AUDIO_INTERP_LINEAR  = 1,
    STORM_AUDIO_INTERP_HERMITE = 2,
};

/* Hardware capability flags */
enum {
    STORM_HW_BATTERY     = 1u << 0,
    STORM_HW_FDS         = 1u << 1,
    STORM_HW_ZAPPER      = 1u << 2,
    STORM_HW_FOUR_SCORE  = 1u << 3,
    STORM_HW_EXP_AUDIO   = 1u << 4,
    STORM_HW_VS_SYSTEM   = 1u << 5,
    STORM_HW_PLAYCHOICE  = 1u << 6,
    STORM_HW_PAL_TIMING  = 1u << 7,
    STORM_HW_NSF         = 1u << 8,
};

/* Memory regions for storm_nes_read_memory / storm_nes_write_memory */
enum {
    STORM_MEM_SYSTEM_RAM = 0, /* 2 KiB NES CPU RAM ($0000-$07FF) */
    STORM_MEM_SAVE_RAM   = 1, /* Cartridge WRAM/SRAM ($6000-$7FFF) */
    STORM_MEM_CART_ROM   = 2, /* Loaded ROM image */
    STORM_MEM_SYSTEM_BUS = 3, /* 64 KiB CPU address space */
};

/* Resolution upscale algorithms (1x..4x internal upscaling) */
enum {
    STORM_UPSCALE_NONE      = 0,
    STORM_UPSCALE_XBRZ      = 1,
    STORM_UPSCALE_SCALE_EPX = 2,
    STORM_UPSCALE_MMPX      = 3,
    STORM_UPSCALE_LCD_HD    = 4,
    STORM_UPSCALE_CRT_HD    = 5,
};

/* RAM Cheat Finder comparison operators */
enum {
    STORM_SEARCH_EQ        = 0,
    STORM_SEARCH_NEQ       = 1,
    STORM_SEARCH_GT        = 2,
    STORM_SEARCH_LT        = 3,
    STORM_SEARCH_CHANGED   = 4,
    STORM_SEARCH_UNCHANGED = 5,
    STORM_SEARCH_INCREASED = 6,
    STORM_SEARCH_DECREASED = 7,
};

typedef struct StormNesContext StormNesContext;

typedef struct StormNesRomInfo {
    int      platform;
    char     title[64];
    char     game_code[16];
    char     maker[8];
    char     region[16];
    uint32_t crc32;
    char     md5[33];
    uint32_t rom_size;
    uint32_t hw_flags;
    int      mapper;
    int      prg_kb;
    int      chr_kb;
    char     active_core[16];
} StormNesRomInfo;

typedef struct StormNesAudioConfig {
    int   highpass_mode;
    int   interp_mode;
    float channel_volumes[6]; /* Pulse1, Pulse2, Triangle, Noise, DPCM, Expansion */
    float master_volume;
    int   dynamic_rate_control;
    float drc_max_skew;
    int   target_sample_rate; /* default 48000 */
} StormNesAudioConfig;

typedef struct StormNesConfig {
    int      compiler_mode;          /* STORM_COMPILER_* */
    int      region_mode;            /* STORM_REGION_* */
    int      nes_palette;            /* STORM_NES_PALETTE_* */
    int      remove_sprite_limit;    /* 0 or 1 */
    int      overclock_mode;         /* 0=Off, 1=2x Postrender, 2=2x VBlank */
    int      expansion_audio_vrc6;   /* 0..100 */
    int      expansion_audio_vrc7;   /* 0..100 */
    int      expansion_audio_fds;    /* 0..100 */
    int      expansion_audio_mmc5;   /* 0..100 */
    int      expansion_audio_n163;   /* 0..100 */
    int      four_score_mode;        /* 0=Auto, 1=On, 2=Off */
    int      zapper_mode;            /* 0=Auto, 1=Port2 Zapper, 2=Off */
    int      fds_auto_insert;        /* 0 or 1 */
    char     bios_fds_path[512];     /* Optional disksys.rom path */
    int      overscan_crop;          /* 0 or 1 */
    int      color_correction_mode;  /* STORM_COLOR_CORRECTION_* */
    int      video_filter;           /* STORM_VIDEO_FILTER_* */
    int      audio_highpass_mode;    /* 0..2 */
    int      audio_interp_mode;      /* 0..2 */
    float    channel_volumes[6];
    float    master_volume;          /* 0.0..2.0 */
    int      run_ahead_frames;       /* 0..2 */
    int      rewind_enabled;         /* 0 or 1 */
    int      rewind_buffer_mb;       /* default 16 */
    int      rewind_interval;        /* frames between snapshots (default 1) */
    int      dynamic_rate_control;   /* 0 or 1 */
    float    drc_max_skew;           /* default 0.005f */
    int      optimization_profile;   /* STORM_OPT_* */
    char     system_dir[512];        /* Directory containing disksys.rom and NstDatabase.xml */
} StormNesConfig;

typedef struct StormNesCompilerStats {
    int      enabled;
    int      mode;
    int      idle_opt_active;
    int      simd_enabled;
    uint64_t fastmem_hits;
    uint64_t fastmem_misses;
    uint64_t simd_frames_processed;
    uint64_t simd_rewind_blocks_scanned;
    uint64_t zero_copy_frames;
    double   avg_frame_time_us;
    char     compiler_name[32];
    char     core_name[32];
    char     simd_backend[32];
} StormNesCompilerStats;

/* Lifecycle */
STORM_NES_API const char* storm_nes_version(void);
STORM_NES_API StormNesContext* storm_nes_create(void);
STORM_NES_API void storm_nes_destroy(StormNesContext* ctx);
STORM_NES_API void storm_nes_reset(StormNesContext* ctx);

/* Configuration */
STORM_NES_API void storm_nes_get_default_config(StormNesConfig* out_cfg);
STORM_NES_API int storm_nes_set_config(StormNesContext* ctx, const StormNesConfig* cfg);
STORM_NES_API int storm_nes_set_audio_config(StormNesContext* ctx, const StormNesAudioConfig* cfg);
STORM_NES_API void storm_nes_set_system_dir(StormNesContext* ctx, const char* dir);

/* ROM loading & inspection */
STORM_NES_API int storm_nes_load_rom_file(StormNesContext* ctx, const char* rom_path);
STORM_NES_API int storm_nes_load_rom_fd(StormNesContext* ctx, int fd, const char* virtual_name);
STORM_NES_API int storm_nes_load_rom_buffer(StormNesContext* ctx, const void* data, size_t size, const char* virtual_name);
STORM_NES_API void storm_nes_unload_rom(StormNesContext* ctx);
STORM_NES_API int storm_nes_inspect_rom_file(const char* rom_path, StormNesRomInfo* out_info);
STORM_NES_API int storm_nes_inspect_rom_buffer(const void* data, size_t size, const char* virtual_name, StormNesRomInfo* out_info);
STORM_NES_API int storm_nes_get_rom_info(const StormNesContext* ctx, StormNesRomInfo* out_info);

/* IPS/UPS/BPS soft patching */
STORM_NES_API int storm_nes_apply_patch_file(StormNesContext* ctx, const char* patch_path);
STORM_NES_API int storm_nes_apply_patch_buffer(const void* rom_data, size_t rom_size,
                                                const void* patch_data, size_t patch_size,
                                                uint8_t** out_patched, size_t* out_size);
STORM_NES_API void storm_nes_free_buffer(void* ptr);

/* Execution & Peripherals */
STORM_NES_API void storm_nes_set_keys(StormNesContext* ctx, uint32_t mask);
STORM_NES_API void storm_nes_set_player_keys(StormNesContext* ctx, int player_0_to_3, uint32_t mask);
STORM_NES_API void storm_nes_set_zapper(StormNesContext* ctx, float norm_x, float norm_y, int trigger_pressed, int offscreen);
STORM_NES_API void storm_nes_fds_flip_side(StormNesContext* ctx);
STORM_NES_API void storm_nes_fds_eject_insert(StormNesContext* ctx);
STORM_NES_API int storm_nes_fds_get_status(const StormNesContext* ctx, int* out_disk, int* out_side, int* out_num_disks, int* out_inserted);
STORM_NES_API int storm_nes_fds_set_disk_side(StormNesContext* ctx, int disk, int side);
STORM_NES_API void storm_nes_set_expansion_device(StormNesContext* ctx, int device_type);
STORM_NES_API int storm_nes_get_dip_options_json(const StormNesContext* ctx, char* out_buf, int buf_size);
STORM_NES_API int storm_nes_set_dip_option(StormNesContext* ctx, const char* key, const char* value);
STORM_NES_API void storm_nes_insert_coin(StormNesContext* ctx, int slot);
STORM_NES_API void storm_nes_set_mic(StormNesContext* ctx, int pressed);
STORM_NES_API int storm_nes_pc10_is_active(const StormNesContext* ctx);
STORM_NES_API int storm_nes_pc10_get_hint_json(const StormNesContext* ctx, char* out_buf, int buf_size);
STORM_NES_API int storm_nes_pc10_render_hint_argb(const StormNesContext* ctx, uint32_t* dst_argb, int dst_cap_px);
STORM_NES_API int storm_nes_run_frame(StormNesContext* ctx);
STORM_NES_API void storm_nes_set_fast_forward(StormNesContext* ctx, float mult);

/* Video */
STORM_NES_API int storm_nes_get_video_info(const StormNesContext* ctx, int* out_w, int* out_h, float* out_fps);
STORM_NES_API int storm_nes_copy_frame(StormNesContext* ctx, uint32_t* dst, int dst_stride_px, int pixel_format);
STORM_NES_API int storm_nes_get_raw_frame_rgba(const StormNesContext* ctx, const uint32_t** out_ptr, int* out_w, int* out_h);
STORM_NES_API int storm_nes_copy_raw_frame_rgba(const StormNesContext* ctx, uint32_t* dst, int dst_cap_px, int* out_w, int* out_h);
STORM_NES_API int storm_nes_get_color_correction_mode(const StormNesContext* ctx);
STORM_NES_API int storm_nes_render_postprocess_preview(const uint32_t* src_rgba, int w, int h,
                                                       int filter_mode, int cc_mode,
                                                       uint32_t* dst_rgba, int dst_w, int dst_h);

/* Audio */
STORM_NES_API int storm_nes_read_audio(StormNesContext* ctx, int16_t* dst_interleaved, int max_frames);
STORM_NES_API void storm_nes_set_audio_buffer_level(StormNesContext* ctx, float fill_ratio);
STORM_NES_API void storm_nes_set_rewind_active(StormNesContext* ctx, int active);
STORM_NES_API void storm_nes_set_audio_latency_ms(StormNesContext* ctx, int latency_ms);
STORM_NES_API void storm_nes_set_audio_stereo_panorama(StormNesContext* ctx, int level_0_to_12);
STORM_NES_API void storm_nes_flush_rewind_audio(StormNesContext* ctx);

/* Savestates & SRAM */
STORM_NES_API int storm_nes_save_state_file(StormNesContext* ctx, const char* path);
STORM_NES_API int storm_nes_load_state_file(StormNesContext* ctx, const char* path);
STORM_NES_API int storm_nes_save_state_buffer(StormNesContext* ctx, void* dst, size_t capacity, size_t* out_size);
STORM_NES_API int storm_nes_load_state_buffer(StormNesContext* ctx, const void* src, size_t size);
STORM_NES_API int storm_nes_save_sram_file(StormNesContext* ctx, const char* path);
STORM_NES_API int storm_nes_load_sram_file(StormNesContext* ctx, const char* path);
STORM_NES_API int storm_nes_is_sram_dirty(const StormNesContext* ctx);

/* Rewind */
STORM_NES_API int storm_nes_rewind_step(StormNesContext* ctx);
STORM_NES_API int storm_nes_rewind_available_frames(const StormNesContext* ctx);

/* Cheats */
STORM_NES_API void storm_nes_cheats_clear(StormNesContext* ctx);
STORM_NES_API int storm_nes_cheat_add(StormNesContext* ctx, const char* name, const char* code, int enabled);

/* Memory & RetroAchievements */
STORM_NES_API size_t storm_nes_read_memory(const StormNesContext* ctx, int region, uint32_t addr, uint8_t* dst, size_t len);
STORM_NES_API int storm_nes_write_memory(StormNesContext* ctx, int region, uint32_t addr, const uint8_t* src, size_t len);
STORM_NES_API int storm_nes_compute_ra_hash(const char* rom_path, int platform, char* out_hash_33);
STORM_NES_API int storm_nes_compute_ra_hash_buffer(const void* data, size_t size, int platform, char* out_hash_33);
STORM_NES_API int storm_nes_get_loaded_ra_hash(const StormNesContext* ctx, char* out_hash_33);

/* Resolution Upscaling & Performance */
STORM_NES_API void storm_nes_set_upscale(StormNesContext* ctx, int scale_1_to_4, int upscale_mode);
STORM_NES_API int storm_nes_get_upscaled_size(const StormNesContext* ctx, int* out_w, int* out_h);
STORM_NES_API int storm_nes_copy_upscaled_frame(StormNesContext* ctx, uint32_t* dst, int dst_stride_px, int pixel_format, int* out_w, int* out_h);
STORM_NES_API void storm_nes_set_performance(StormNesContext* ctx, int cpu_overclock_pct, int frame_skip);

/* RAM Cheat Finder */
STORM_NES_API int storm_nes_mem_search_reset(StormNesContext* ctx, int region, int value_size_bytes);
STORM_NES_API int storm_nes_mem_search_filter(StormNesContext* ctx, int cmp_op, uint32_t target_value);
STORM_NES_API int storm_nes_mem_search_get_results(const StormNesContext* ctx, uint32_t* out_addrs, uint32_t* out_vals, int max_count);

/* Optimization & STORM COMPILER Telemetry */
STORM_NES_API void storm_nes_set_optimization_profile(StormNesContext* ctx, int profile);
STORM_NES_API void storm_nes_set_compiler_config(StormNesContext* ctx, int enabled, int mode);
STORM_NES_API int storm_nes_get_compiler_stats(const StormNesContext* ctx, StormNesCompilerStats* out_stats);
STORM_NES_API int storm_nes_resolve_compiler_mode(int mode);

/* RetroAchievements Hardcore Gatekeeper & Live Runtime */
#define STORM_ERR_HARDCORE_BLOCKED (-10)

enum {
    STORM_RA_EVENT_NONE              = 0,
    STORM_RA_EVENT_ACH_TRIGGERED     = 1,
    STORM_RA_EVENT_ACH_PRIMED        = 2,
    STORM_RA_EVENT_ACH_UNPRIMED      = 3,
    STORM_RA_EVENT_ACH_MEASURED      = 4,
    STORM_RA_EVENT_LBOARD_STARTED    = 5,
    STORM_RA_EVENT_LBOARD_UPDATED    = 6,
    STORM_RA_EVENT_LBOARD_CANCELED   = 7,
    STORM_RA_EVENT_LBOARD_TRIGGERED  = 8,
    STORM_RA_EVENT_ACH_RESET         = 9,
};

typedef struct StormNesRaEvent {
    int      type;
    uint32_t id;
    int32_t  value;
    int32_t  target;
    char     formatted[64];
} StormNesRaEvent;

STORM_NES_API int storm_nes_set_hardcore_mode(StormNesContext* ctx, int enabled);
STORM_NES_API int storm_nes_get_hardcore_mode(const StormNesContext* ctx);

STORM_NES_API void storm_nes_ra_reset(StormNesContext* ctx);
STORM_NES_API void storm_nes_ra_clear_all(StormNesContext* ctx);
STORM_NES_API int  storm_nes_ra_activate_achievement(StormNesContext* ctx, uint32_t id, const char* memaddr);
STORM_NES_API void storm_nes_ra_deactivate_achievement(StormNesContext* ctx, uint32_t id);
STORM_NES_API int  storm_nes_ra_activate_leaderboard(StormNesContext* ctx, uint32_t id, const char* memaddr, const char* format);
STORM_NES_API void storm_nes_ra_deactivate_leaderboard(StormNesContext* ctx, uint32_t id);
STORM_NES_API int  storm_nes_ra_activate_rich_presence(StormNesContext* ctx, const char* script);
STORM_NES_API int  storm_nes_ra_poll_event(StormNesContext* ctx, StormNesRaEvent* out_event);
STORM_NES_API int  storm_nes_ra_get_rich_presence(StormNesContext* ctx, char* out_buf, int buf_size);
STORM_NES_API int  storm_nes_ra_get_achievement_measured(const StormNesContext* ctx, uint32_t id, uint32_t* out_val, uint32_t* out_target);
STORM_NES_API int  storm_nes_ra_get_achievement_state(const StormNesContext* ctx, uint32_t id);

STORM_NES_API int  storm_nes_ra_serialize_progress(const StormNesContext* ctx, uint8_t* dst, int capacity);
STORM_NES_API int  storm_nes_ra_deserialize_progress(StormNesContext* ctx, const uint8_t* src, int size);

STORM_NES_API int  storm_nes_ra_build_login_request(const char* username, const char* password, const char* api_token,
                                                      char* out_url, int url_cap, char* out_post, int post_cap);
STORM_NES_API int  storm_nes_ra_build_start_session_request(const char* username, const char* api_token, uint32_t game_id,
                                                              const char* game_hash, int hardcore,
                                                              char* out_url, int url_cap, char* out_post, int post_cap);
STORM_NES_API int  storm_nes_ra_build_award_request(const char* username, const char* api_token, uint32_t achievement_id,
                                                      int hardcore, const char* game_hash,
                                                      char* out_url, int url_cap, char* out_post, int post_cap);
STORM_NES_API int  storm_nes_ra_build_lboard_request(const char* username, const char* api_token, uint32_t lboard_id,
                                                       int32_t score, const char* game_hash,
                                                       char* out_url, int url_cap, char* out_post, int post_cap);
STORM_NES_API int  storm_nes_ra_build_ping_request(const char* username, const char* api_token, uint32_t game_id,
                                                     const char* rich_presence, const char* game_hash, int hardcore,
                                                     char* out_url, int url_cap, char* out_post, int post_cap);


/* Step B2 Unified Netplay (Local / LAN / Internet / Local-over-Internet) & SIMD */
enum {
    STORM_NETPLAY_MODE_NONE             = 0,
    STORM_NETPLAY_MODE_LOCAL            = 1,
    STORM_NETPLAY_MODE_LAN_HOST         = 2,
    STORM_NETPLAY_MODE_LAN_CLIENT       = 3,
    STORM_NETPLAY_MODE_INTERNET_HOST    = 4,
    STORM_NETPLAY_MODE_INTERNET_CLIENT  = 5,
    STORM_NETPLAY_MODE_LOCAL_NET_HOST   = 6,
    STORM_NETPLAY_MODE_LOCAL_NET_CLIENT = 7,
};

typedef struct StormNetplayStatus {
    int32_t  mode;
    int32_t  active;
    int32_t  connected;
    int32_t  player_slot;
    int32_t  player_count;
    int32_t  ping_ms;
    uint64_t tx_packets;
    uint64_t rx_packets;
    char     room_code[64];
    char     status_text[64];
} StormNetplayStatus;

typedef struct StormNetplayLanRoom {
    char     host_ip[64];
    uint16_t port;
    char     room_name[64];
    char     emulator[32];
    char     game_title[128];
    int32_t  player_count;
} StormNetplayLanRoom;

typedef int (*StormNetplayRelaySendCallback)(const char* room_code,
                                             uint32_t frame,
                                             uint16_t channel,
                                             uint8_t player_slot,
                                             uint8_t flags,
                                             const uint8_t* payload,
                                             uint16_t payload_len,
                                             void* user_data);

STORM_NES_API int  storm_nes_netplay_start_local(StormNesContext* ctx, const char* game_title);
STORM_NES_API int  storm_nes_netplay_start_lan_host(StormNesContext* ctx, const char* game_title, const char* room_name, uint16_t tcp_port);
STORM_NES_API int  storm_nes_netplay_start_lan_client(StormNesContext* ctx, const char* host_ip, uint16_t tcp_port);
STORM_NES_API int  storm_nes_netplay_start_internet(StormNesContext* ctx, int mode, const char* room_code, int player_slot,
                                        const char* game_title, StormNetplayRelaySendCallback relay_cb, void* user_data);
STORM_NES_API int  storm_nes_netplay_discover_lan(StormNetplayLanRoom* out_rooms, int max_rooms, int timeout_ms);
STORM_NES_API int  storm_nes_netplay_push_relay_packet(StormNesContext* ctx, uint32_t frame, uint16_t channel, uint8_t player_slot,
                                           uint8_t flags, const uint8_t* payload, uint16_t payload_len);
STORM_NES_API int  storm_nes_netplay_get_status(const StormNesContext* ctx, StormNetplayStatus* out_status);
STORM_NES_API void storm_nes_netplay_stop(StormNesContext* ctx);
STORM_NES_API int  storm_nes_netplay_send_input(StormNesContext* ctx, uint32_t frame, uint8_t player_slot, uint32_t pad_mask);
STORM_NES_API int  storm_nes_netplay_poll_input(StormNesContext* ctx, uint32_t* out_frame, uint8_t* out_player_slot, uint32_t* out_pad_mask);
STORM_NES_API int  storm_nes_netplay_sync_state(StormNesContext* ctx);
STORM_NES_API int  storm_nes_netplay_set_relay_info(StormNesContext* ctx, int player_count, int ping_ms);
STORM_NES_API int  storm_nes_netplay_poll_outbound_relay(StormNesContext* ctx, uint32_t* out_frame, uint16_t* out_channel,
                                                    uint8_t* out_player_slot, uint8_t* out_flags,
                                                    uint8_t* out_payload, int max_payload_len);

STORM_NES_API const char* storm_nes_b2_detect_simd(int* out_hw_simd);
STORM_NES_API void storm_nes_b2_swizzle_rgba_to_bgra(const uint32_t* src, uint32_t* dst, int count, int use_simd);
STORM_NES_API void storm_nes_b2_upscale_nearest(const uint32_t* src, int sw, int sh, int scale, uint32_t* dst, int dst_stride_px, int use_simd);

#ifdef __cplusplus
}
#endif

#endif /* STORM_NES_CORE_H */
