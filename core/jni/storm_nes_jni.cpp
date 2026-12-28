#ifdef ANDROID

#include "storm_nes_jni_internal.hpp"
#include <algorithm>
#include <cstdio>
#include <string>
#include <vector>

using storm::jni::format_rom_info;
using storm::jni::jstring_to_std;
using storm::jni::make_url_post_pair;
using storm::jni::safe_new_string_utf;
using storm::jni::sanitize_field;

extern "C" {

JNIEXPORT jstring JNICALL Java_ru_stormgames_nes_NativeCore_nativeVersion(JNIEnv* env, jclass) {
    return env->NewStringUTF(storm_nes_version());
}

JNIEXPORT jlong JNICALL Java_ru_stormgames_nes_NativeCore_nativeCreate(JNIEnv*, jclass) {
    return reinterpret_cast<jlong>(storm_nes_create());
}

JNIEXPORT void JNICALL Java_ru_stormgames_nes_NativeCore_nativeDestroy(JNIEnv*, jclass, jlong handle) {
    storm::android_audio_stop();
    storm_nes_destroy(reinterpret_cast<StormNesContext*>(handle));
}

JNIEXPORT void JNICALL Java_ru_stormgames_nes_NativeCore_nativeReset(JNIEnv*, jclass, jlong handle) {
    storm_nes_reset(reinterpret_cast<StormNesContext*>(handle));
    storm::pp_bump_frame_seq();
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_nes_NativeCore_nativeLoadRomFile(JNIEnv* env, jclass, jlong handle, jstring path) {
    auto* ctx = reinterpret_cast<StormNesContext*>(handle);
    if (!ctx || !path) return -1;
    std::string cpath = jstring_to_std(env, path);
    int rc = storm_nes_load_rom_file(ctx, cpath.c_str());
    if (rc == 0) storm::pp_bump_frame_seq();
    return rc;
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_nes_NativeCore_nativeLoadRomFd(JNIEnv* env, jclass, jlong handle, jint fd, jstring virtualName) {
    auto* ctx = reinterpret_cast<StormNesContext*>(handle);
    if (!ctx || fd < 0) return -1;
    std::string vname = jstring_to_std(env, virtualName);
    int rc = storm_nes_load_rom_fd(ctx, static_cast<int>(fd), vname.c_str());
    if (rc == 0) storm::pp_bump_frame_seq();
    return rc;
}

JNIEXPORT void JNICALL
Java_ru_stormgames_nes_NativeCore_nativeSetSystemDir(JNIEnv* env, jclass, jlong handle, jstring systemDir) {
    auto* ctx = reinterpret_cast<StormNesContext*>(handle);
    if (!ctx) return;
    std::string dir = jstring_to_std(env, systemDir);
    storm_nes_set_system_dir(ctx, dir.c_str());
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_nes_NativeCore_nativeLoadRomBuffer(JNIEnv* env, jclass, jlong handle, jbyteArray data, jstring virtualName) {
    auto* ctx = reinterpret_cast<StormNesContext*>(handle);
    if (!ctx || !data) return -1;
    jsize len = env->GetArrayLength(data);
    if (len <= 0) return -1;
    jbyte* bytes = env->GetByteArrayElements(data, nullptr);
    if (!bytes) return -1;
    std::string vname = jstring_to_std(env, virtualName);
    int rc = storm_nes_load_rom_buffer(ctx, bytes, static_cast<size_t>(len), vname.c_str());
    env->ReleaseByteArrayElements(data, bytes, JNI_ABORT);
    if (rc == 0) storm::pp_bump_frame_seq();
    return rc;
}

JNIEXPORT void JNICALL
Java_ru_stormgames_nes_NativeCore_nativeUnloadRom(JNIEnv*, jclass, jlong handle) {
    storm::android_audio_stop();
    storm_nes_unload_rom(reinterpret_cast<StormNesContext*>(handle));
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_nes_NativeCore_nativeInspectRomFile(JNIEnv* env, jclass, jstring path) {
    if (!path) return nullptr;
    std::string cpath = jstring_to_std(env, path);
    StormNesRomInfo info{};
    if (storm_nes_inspect_rom_file(cpath.c_str(), &info) != 0) return nullptr;
    return format_rom_info(env, info);
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_nes_NativeCore_nativeInspectRomBuffer(JNIEnv* env, jclass, jbyteArray data, jstring virtualName) {
    if (!data) return nullptr;
    jsize len = env->GetArrayLength(data);
    if (len <= 0) return nullptr;
    jbyte* bytes = env->GetByteArrayElements(data, nullptr);
    if (!bytes) return nullptr;
    std::string vname = jstring_to_std(env, virtualName);
    StormNesRomInfo info{};
    int rc = storm_nes_inspect_rom_buffer(bytes, static_cast<size_t>(len), vname.c_str(), &info);
    env->ReleaseByteArrayElements(data, bytes, JNI_ABORT);
    if (rc != 0) return nullptr;
    return format_rom_info(env, info);
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_nes_NativeCore_nativeGetRomInfo(JNIEnv* env, jclass, jlong handle) {
    auto* ctx = reinterpret_cast<StormNesContext*>(handle);
    if (!ctx) return nullptr;
    StormNesRomInfo info{};
    if (storm_nes_get_rom_info(ctx, &info) != 0) return nullptr;
    return format_rom_info(env, info);
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_nes_NativeCore_nativeApplyPatchFile(JNIEnv* env, jclass, jlong handle, jstring patchPath) {
    auto* ctx = reinterpret_cast<StormNesContext*>(handle);
    if (!ctx || !patchPath) return -1;
    std::string cpath = jstring_to_std(env, patchPath);
    return storm_nes_apply_patch_file(ctx, cpath.c_str());
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_nes_NativeCore_nativeSetConfig(
    JNIEnv* env, jclass, jlong handle,
    jint compilerMode, jint regionMode, jint nesPalette,
    jboolean removeSpriteLimit, jint overclockMode,
    jint expVrc6, jint expVrc7, jint expFds, jint expMmc5, jint expN163,
    jint fourScoreMode, jint zapperMode, jboolean fdsAutoInsert,
    jstring biosFdsPath, jboolean overscanCrop,
    jint colorCorrectionMode, jint videoFilter,
    jint audioHighpassMode, jint audioInterpMode,
    jfloatArray channelVolumes, jfloat masterVolume,
    jint runAheadFrames, jboolean rewindEnabled, jint rewindBufferMb, jint rewindInterval,
    jboolean dynamicRateControl, jfloat drcMaxSkew, jint optimizationProfile
) {
    auto* ctx = reinterpret_cast<StormNesContext*>(handle);
    if (!ctx) return -1;
    StormNesConfig cfg{};
    storm_nes_get_default_config(&cfg);
    cfg.compiler_mode = compilerMode;
    cfg.region_mode = regionMode;
    cfg.nes_palette = nesPalette;
    cfg.remove_sprite_limit = removeSpriteLimit == JNI_TRUE ? 1 : 0;
    cfg.overclock_mode = overclockMode;
    cfg.expansion_audio_vrc6 = expVrc6;
    cfg.expansion_audio_vrc7 = expVrc7;
    cfg.expansion_audio_fds = expFds;
    cfg.expansion_audio_mmc5 = expMmc5;
    cfg.expansion_audio_n163 = expN163;
    cfg.four_score_mode = fourScoreMode;
    cfg.zapper_mode = zapperMode;
    cfg.fds_auto_insert = fdsAutoInsert == JNI_TRUE ? 1 : 0;
    std::string fdsPath = jstring_to_std(env, biosFdsPath);
    std::snprintf(cfg.bios_fds_path, sizeof(cfg.bios_fds_path), "%s", fdsPath.c_str());
    cfg.overscan_crop = overscanCrop == JNI_TRUE ? 1 : 0;
    cfg.color_correction_mode = colorCorrectionMode;
    cfg.video_filter = videoFilter;
    cfg.audio_highpass_mode = audioHighpassMode;
    cfg.audio_interp_mode = audioInterpMode;
    if (channelVolumes) {
        jsize n = std::min<jsize>(6, env->GetArrayLength(channelVolumes));
        jfloat* cv = env->GetFloatArrayElements(channelVolumes, nullptr);
        if (cv) {
            for (jsize i = 0; i < n; ++i) cfg.channel_volumes[i] = cv[i];
            env->ReleaseFloatArrayElements(channelVolumes, cv, JNI_ABORT);
        }
    }
    cfg.master_volume = masterVolume;
    cfg.run_ahead_frames = runAheadFrames;
    cfg.rewind_enabled = rewindEnabled == JNI_TRUE ? 1 : 0;
    cfg.rewind_buffer_mb = rewindBufferMb;
    cfg.rewind_interval = rewindInterval;
    cfg.dynamic_rate_control = dynamicRateControl == JNI_TRUE ? 1 : 0;
    cfg.drc_max_skew = drcMaxSkew;
    cfg.optimization_profile = optimizationProfile;
    return storm_nes_set_config(ctx, &cfg);
}

JNIEXPORT void JNICALL Java_ru_stormgames_nes_NativeCore_nativeSetKeys(JNIEnv*, jclass, jlong handle, jint mask) {
    storm_nes_set_keys(reinterpret_cast<StormNesContext*>(handle), static_cast<uint32_t>(mask));
}

JNIEXPORT void JNICALL Java_ru_stormgames_nes_NativeCore_nativeSetPlayerKeys(JNIEnv*, jclass, jlong handle, jint player, jint mask) {
    storm_nes_set_player_keys(reinterpret_cast<StormNesContext*>(handle), player, static_cast<uint32_t>(mask));
}

JNIEXPORT void JNICALL Java_ru_stormgames_nes_NativeCore_nativeSetZapper(JNIEnv*, jclass, jlong handle, jfloat normX, jfloat normY, jboolean pressed, jboolean offscreen) {
    storm_nes_set_zapper(reinterpret_cast<StormNesContext*>(handle), normX, normY,
                         pressed == JNI_TRUE ? 1 : 0, offscreen == JNI_TRUE ? 1 : 0);
}

JNIEXPORT void JNICALL Java_ru_stormgames_nes_NativeCore_nativeFdsFlipSide(JNIEnv*, jclass, jlong handle) {
    storm_nes_fds_flip_side(reinterpret_cast<StormNesContext*>(handle));
}

JNIEXPORT void JNICALL Java_ru_stormgames_nes_NativeCore_nativeFdsEjectInsert(JNIEnv*, jclass, jlong handle) {
    storm_nes_fds_eject_insert(reinterpret_cast<StormNesContext*>(handle));
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_nes_NativeCore_nativeFdsGetStatus(JNIEnv* env, jclass, jlong handle, jintArray outStatus) {
    auto* ctx = reinterpret_cast<StormNesContext*>(handle);
    if (!ctx || !outStatus || env->GetArrayLength(outStatus) < 4) return -1;
    int disk = 0, side = 0, num_disks = 0, inserted = 0;
    int rc = storm_nes_fds_get_status(ctx, &disk, &side, &num_disks, &inserted);
    if (rc == 0) {
        jint buf[4] = { disk, side, num_disks, inserted };
        env->SetIntArrayRegion(outStatus, 0, 4, buf);
    }
    return rc;
}

JNIEXPORT jint JNICALL Java_ru_stormgames_nes_NativeCore_nativeFdsSetDiskSide(JNIEnv*, jclass, jlong handle, jint disk, jint side) {
    return storm_nes_fds_set_disk_side(reinterpret_cast<StormNesContext*>(handle), disk, side);
}

JNIEXPORT void JNICALL Java_ru_stormgames_nes_NativeCore_nativeSetExpansionDevice(JNIEnv*, jclass, jlong handle, jint deviceType) {
    storm_nes_set_expansion_device(reinterpret_cast<StormNesContext*>(handle), deviceType);
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_nes_NativeCore_nativeGetDipOptions(JNIEnv* env, jclass, jlong handle) {
    auto* ctx = reinterpret_cast<StormNesContext*>(handle);
    if (!ctx) return safe_new_string_utf(env, "[]");
    char buf[8192] = {};
    int rc = storm_nes_get_dip_options_json(ctx, buf, static_cast<int>(sizeof(buf)));
    return safe_new_string_utf(env, (rc >= 0) ? buf : "[]");
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_nes_NativeCore_nativeSetDipOption(JNIEnv* env, jclass, jlong handle, jstring key, jstring value) {
    auto* ctx = reinterpret_cast<StormNesContext*>(handle);
    if (!ctx || !key || !value) return -1;
    return storm_nes_set_dip_option(ctx, jstring_to_std(env, key).c_str(), jstring_to_std(env, value).c_str());
}

JNIEXPORT void JNICALL Java_ru_stormgames_nes_NativeCore_nativeInsertCoin(JNIEnv*, jclass, jlong handle, jint slot) {
    storm_nes_insert_coin(reinterpret_cast<StormNesContext*>(handle), slot);
}

JNIEXPORT void JNICALL Java_ru_stormgames_nes_NativeCore_nativeSetMic(JNIEnv*, jclass, jlong handle, jboolean pressed) {
    storm_nes_set_mic(reinterpret_cast<StormNesContext*>(handle), pressed == JNI_TRUE ? 1 : 0);
}

JNIEXPORT jboolean JNICALL Java_ru_stormgames_nes_NativeCore_nativePc10IsActive(JNIEnv*, jclass, jlong handle) {
    return storm_nes_pc10_is_active(reinterpret_cast<StormNesContext*>(handle)) != 0 ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_nes_NativeCore_nativePc10GetHintInfo(JNIEnv* env, jclass, jlong handle) {
    auto* ctx = reinterpret_cast<StormNesContext*>(handle);
    char buf[8192] = {};
    int rc = storm_nes_pc10_get_hint_json(ctx, buf, static_cast<int>(sizeof(buf)));
    return safe_new_string_utf(env, (rc == 0 && buf[0]) ? buf : "{\"active\":false}");
}

JNIEXPORT jboolean JNICALL
Java_ru_stormgames_nes_NativeCore_nativePc10RenderHintRgba(JNIEnv* env, jclass, jlong handle, jintArray dstPixels) {
    auto* ctx = reinterpret_cast<StormNesContext*>(handle);
    if (!ctx || !dstPixels) return JNI_FALSE;
    const jsize len = env->GetArrayLength(dstPixels);
    if (len < 256 * 240) return JNI_FALSE;
    jint* ptr = env->GetIntArrayElements(dstPixels, nullptr);
    if (!ptr) return JNI_FALSE;
    int rc = storm_nes_pc10_render_hint_argb(ctx, reinterpret_cast<uint32_t*>(ptr), static_cast<int>(len));
    env->ReleaseIntArrayElements(dstPixels, ptr, (rc == 0) ? 0 : JNI_ABORT);
    return (rc == 0) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL Java_ru_stormgames_nes_NativeCore_nativeSetFastForward(JNIEnv*, jclass, jlong handle, jfloat mult) {
    storm_nes_set_fast_forward(reinterpret_cast<StormNesContext*>(handle), mult);
}

JNIEXPORT jint JNICALL Java_ru_stormgames_nes_NativeCore_nativeRewindStep(JNIEnv*, jclass, jlong handle) {
    int rc = storm_nes_rewind_step(reinterpret_cast<StormNesContext*>(handle));
    if (rc == 0) storm::pp_bump_frame_seq();
    return rc;
}

JNIEXPORT jint JNICALL Java_ru_stormgames_nes_NativeCore_nativeRewindAvailableFrames(JNIEnv*, jclass, jlong handle) {
    return storm_nes_rewind_available_frames(reinterpret_cast<StormNesContext*>(handle));
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_nes_NativeCore_nativeSaveStateFile(JNIEnv* env, jclass, jlong handle, jstring path) {
    auto* ctx = reinterpret_cast<StormNesContext*>(handle);
    if (!ctx || !path) return -1;
    return storm_nes_save_state_file(ctx, jstring_to_std(env, path).c_str());
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_nes_NativeCore_nativeLoadStateFile(JNIEnv* env, jclass, jlong handle, jstring path) {
    auto* ctx = reinterpret_cast<StormNesContext*>(handle);
    if (!ctx || !path) return -1;
    int rc = storm_nes_load_state_file(ctx, jstring_to_std(env, path).c_str());
    if (rc == 0) storm::pp_bump_frame_seq();
    return rc;
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_nes_NativeCore_nativeSaveSramFile(JNIEnv* env, jclass, jlong handle, jstring path) {
    auto* ctx = reinterpret_cast<StormNesContext*>(handle);
    if (!ctx || !path) return -1;
    return storm_nes_save_sram_file(ctx, jstring_to_std(env, path).c_str());
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_nes_NativeCore_nativeLoadSramFile(JNIEnv* env, jclass, jlong handle, jstring path) {
    auto* ctx = reinterpret_cast<StormNesContext*>(handle);
    if (!ctx || !path) return -1;
    return storm_nes_load_sram_file(ctx, jstring_to_std(env, path).c_str());
}

JNIEXPORT jboolean JNICALL Java_ru_stormgames_nes_NativeCore_nativeIsSramDirty(JNIEnv*, jclass, jlong handle) {
    return storm_nes_is_sram_dirty(reinterpret_cast<StormNesContext*>(handle)) != 0 ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL Java_ru_stormgames_nes_NativeCore_nativeCheatsClear(JNIEnv*, jclass, jlong handle) {
    storm_nes_cheats_clear(reinterpret_cast<StormNesContext*>(handle));
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_nes_NativeCore_nativeCheatAdd(JNIEnv* env, jclass, jlong handle, jstring name, jstring code, jboolean enabled) {
    auto* ctx = reinterpret_cast<StormNesContext*>(handle);
    if (!ctx || !code) return -1;
    return storm_nes_cheat_add(ctx, jstring_to_std(env, name).c_str(), jstring_to_std(env, code).c_str(), enabled == JNI_TRUE ? 1 : 0);
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_nes_NativeCore_nativeReadMemory(JNIEnv* env, jclass, jlong handle, jint region, jint addr, jbyteArray dst) {
    auto* ctx = reinterpret_cast<StormNesContext*>(handle);
    if (!ctx || !dst) return 0;
    jsize len = env->GetArrayLength(dst);
    if (len <= 0) return 0;
    jbyte* buf = env->GetByteArrayElements(dst, nullptr);
    if (!buf) return 0;
    size_t got = storm_nes_read_memory(ctx, region, static_cast<uint32_t>(addr),
                                       reinterpret_cast<uint8_t*>(buf), static_cast<size_t>(len));
    env->ReleaseByteArrayElements(dst, buf, 0);
    return static_cast<jint>(got);
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_nes_NativeCore_nativeWriteMemory(JNIEnv*, jclass, jlong handle, jint region, jint addr, jint value, jint sizeBytes) {
    auto* ctx = reinterpret_cast<StormNesContext*>(handle);
    if (!ctx) return -1;
    uint8_t bytes[4] = {
        static_cast<uint8_t>(value & 0xFF),
        static_cast<uint8_t>((value >> 8) & 0xFF),
        static_cast<uint8_t>((value >> 16) & 0xFF),
        static_cast<uint8_t>((value >> 24) & 0xFF),
    };
    size_t n = (sizeBytes == 2 || sizeBytes == 4) ? static_cast<size_t>(sizeBytes) : 1;
    return storm_nes_write_memory(ctx, region, static_cast<uint32_t>(addr), bytes, n);
}

JNIEXPORT jint JNICALL Java_ru_stormgames_nes_NativeCore_nativeMemSearchReset(JNIEnv*, jclass, jlong handle, jint region, jint valueSize) {
    return storm_nes_mem_search_reset(reinterpret_cast<StormNesContext*>(handle), region, valueSize);
}

JNIEXPORT jint JNICALL Java_ru_stormgames_nes_NativeCore_nativeMemSearchFilter(JNIEnv*, jclass, jlong handle, jint cmpOp, jint targetValue) {
    return storm_nes_mem_search_filter(reinterpret_cast<StormNesContext*>(handle), cmpOp, static_cast<uint32_t>(targetValue));
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_nes_NativeCore_nativeMemSearchGetResults(JNIEnv* env, jclass, jlong handle, jintArray outAddrs, jintArray outVals) {
    auto* ctx = reinterpret_cast<StormNesContext*>(handle);
    if (!ctx || !outAddrs || !outVals) return 0;
    jsize maxN = std::min(env->GetArrayLength(outAddrs), env->GetArrayLength(outVals));
    if (maxN <= 0) return 0;
    std::vector<uint32_t> addrs(static_cast<size_t>(maxN));
    std::vector<uint32_t> vals(static_cast<size_t>(maxN));
    int got = storm_nes_mem_search_get_results(ctx, addrs.data(), vals.data(), static_cast<int>(maxN));
    if (got > 0) {
        env->SetIntArrayRegion(outAddrs, 0, got, reinterpret_cast<const jint*>(addrs.data()));
        env->SetIntArrayRegion(outVals, 0, got, reinterpret_cast<const jint*>(vals.data()));
    }
    return got;
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_nes_NativeCore_nativeComputeRaHash(JNIEnv* env, jclass, jstring path, jint platform) {
    if (!path) return nullptr;
    char hash[33] = {};
    int rc = storm_nes_compute_ra_hash(jstring_to_std(env, path).c_str(), platform, hash);
    return (rc == 0) ? safe_new_string_utf(env, hash) : nullptr;
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_nes_NativeCore_nativeComputeRaHashBuffer(JNIEnv* env, jclass, jbyteArray data, jint platform) {
    if (!data) return nullptr;
    jsize len = env->GetArrayLength(data);
    if (len <= 0) return nullptr;
    jbyte* bytes = env->GetByteArrayElements(data, nullptr);
    if (!bytes) return nullptr;
    char hash[33] = {};
    int rc = storm_nes_compute_ra_hash_buffer(bytes, static_cast<size_t>(len), platform, hash);
    env->ReleaseByteArrayElements(data, bytes, JNI_ABORT);
    return (rc == 0) ? safe_new_string_utf(env, hash) : nullptr;
}

JNIEXPORT jint JNICALL Java_ru_stormgames_nes_NativeCore_setHardcoreMode(JNIEnv*, jclass, jlong handle, jboolean enabled) {
    return storm_nes_set_hardcore_mode(reinterpret_cast<StormNesContext*>(handle), enabled == JNI_TRUE ? 1 : 0);
}

JNIEXPORT jboolean JNICALL Java_ru_stormgames_nes_NativeCore_isHardcoreMode(JNIEnv*, jclass, jlong handle) {
    return storm_nes_get_hardcore_mode(reinterpret_cast<StormNesContext*>(handle)) != 0 ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jstring JNICALL Java_ru_stormgames_nes_NativeCore_raGetLoadedRomHash(JNIEnv* env, jclass, jlong handle) {
    auto* ctx = reinterpret_cast<StormNesContext*>(handle);
    if (!ctx) return nullptr;
    char hash[33] = {};
    if (storm_nes_get_loaded_ra_hash(ctx, hash) != 0) return nullptr;
    return safe_new_string_utf(env, hash);
}

JNIEXPORT void JNICALL Java_ru_stormgames_nes_NativeCore_raReset(JNIEnv*, jclass, jlong handle) {
    storm_nes_ra_reset(reinterpret_cast<StormNesContext*>(handle));
}

JNIEXPORT void JNICALL Java_ru_stormgames_nes_NativeCore_raClearAll(JNIEnv*, jclass, jlong handle) {
    storm_nes_ra_clear_all(reinterpret_cast<StormNesContext*>(handle));
}

JNIEXPORT jint JNICALL Java_ru_stormgames_nes_NativeCore_raActivateAchievement(JNIEnv* env, jclass, jlong handle, jint id, jstring memaddr) {
    auto* ctx = reinterpret_cast<StormNesContext*>(handle);
    if (!ctx || !memaddr) return -1;
    return storm_nes_ra_activate_achievement(ctx, static_cast<uint32_t>(id), jstring_to_std(env, memaddr).c_str());
}

JNIEXPORT void JNICALL Java_ru_stormgames_nes_NativeCore_raDeactivateAchievement(JNIEnv*, jclass, jlong handle, jint id) {
    storm_nes_ra_deactivate_achievement(reinterpret_cast<StormNesContext*>(handle), static_cast<uint32_t>(id));
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_nes_NativeCore_raActivateLeaderboard(JNIEnv* env, jclass, jlong handle, jint id, jstring memaddr, jstring format) {
    auto* ctx = reinterpret_cast<StormNesContext*>(handle);
    if (!ctx || !memaddr) return -1;
    return storm_nes_ra_activate_leaderboard(ctx, static_cast<uint32_t>(id),
                                             jstring_to_std(env, memaddr).c_str(),
                                             jstring_to_std(env, format).c_str());
}

JNIEXPORT void JNICALL Java_ru_stormgames_nes_NativeCore_raDeactivateLeaderboard(JNIEnv*, jclass, jlong handle, jint id) {
    storm_nes_ra_deactivate_leaderboard(reinterpret_cast<StormNesContext*>(handle), static_cast<uint32_t>(id));
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_nes_NativeCore_raActivateRichPresence(JNIEnv* env, jclass, jlong handle, jstring script) {
    auto* ctx = reinterpret_cast<StormNesContext*>(handle);
    if (!ctx) return -1;
    return storm_nes_ra_activate_rich_presence(ctx, jstring_to_std(env, script).c_str());
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_nes_NativeCore_raPollEvent(JNIEnv* env, jclass, jlong handle) {
    auto* ctx = reinterpret_cast<StormNesContext*>(handle);
    if (!ctx) return nullptr;
    StormNesRaEvent ev{};
    if (storm_nes_ra_poll_event(ctx, &ev) == 0) return nullptr;
    char buf[256];
    std::snprintf(buf, sizeof(buf), "%d|%u|%d|%d|%s",
                  ev.type, ev.id, ev.value, ev.target, sanitize_field(ev.formatted).c_str());
    return safe_new_string_utf(env, buf);
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_nes_NativeCore_raGetRichPresence(JNIEnv* env, jclass, jlong handle) {
    auto* ctx = reinterpret_cast<StormNesContext*>(handle);
    if (!ctx) return nullptr;
    char buf[512] = {};
    int len = storm_nes_ra_get_rich_presence(ctx, buf, sizeof(buf));
    if (len < 0) return nullptr;
    return safe_new_string_utf(env, buf);
}

JNIEXPORT jlong JNICALL
Java_ru_stormgames_nes_NativeCore_raGetAchievementMeasured(JNIEnv*, jclass, jlong handle, jint id) {
    auto* ctx = reinterpret_cast<StormNesContext*>(handle);
    if (!ctx) return -1L;
    uint32_t val = 0, target = 0;
    if (storm_nes_ra_get_achievement_measured(ctx, static_cast<uint32_t>(id), &val, &target) != 0) return -1L;
    return (static_cast<jlong>(val) << 32) | static_cast<jlong>(target);
}

JNIEXPORT jint JNICALL Java_ru_stormgames_nes_NativeCore_raGetAchievementState(JNIEnv*, jclass, jlong handle, jint id) {
    return storm_nes_ra_get_achievement_state(reinterpret_cast<StormNesContext*>(handle), static_cast<uint32_t>(id));
}

JNIEXPORT jbyteArray JNICALL
Java_ru_stormgames_nes_NativeCore_raSerializeProgress(JNIEnv* env, jclass, jlong handle) {
    auto* ctx = reinterpret_cast<StormNesContext*>(handle);
    if (!ctx) return nullptr;
    int needed = storm_nes_ra_serialize_progress(ctx, nullptr, 0);
    if (needed <= 0) return nullptr;
    std::vector<uint8_t> buf(static_cast<size_t>(needed));
    int wrote = storm_nes_ra_serialize_progress(ctx, buf.data(), needed);
    if (wrote <= 0) return nullptr;
    jbyteArray arr = env->NewByteArray(wrote);
    if (arr) env->SetByteArrayRegion(arr, 0, wrote, reinterpret_cast<const jbyte*>(buf.data()));
    return arr;
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_nes_NativeCore_raDeserializeProgress(JNIEnv* env, jclass, jlong handle, jbyteArray data) {
    auto* ctx = reinterpret_cast<StormNesContext*>(handle);
    if (!ctx || !data) return -1;
    jsize len = env->GetArrayLength(data);
    if (len <= 0) return -1;
    jbyte* bytes = env->GetByteArrayElements(data, nullptr);
    if (!bytes) return -1;
    int rc = storm_nes_ra_deserialize_progress(ctx, reinterpret_cast<const uint8_t*>(bytes), static_cast<int>(len));
    env->ReleaseByteArrayElements(data, bytes, JNI_ABORT);
    return rc;
}

JNIEXPORT jobjectArray JNICALL
Java_ru_stormgames_nes_NativeCore_raBuildLoginRequest(JNIEnv* env, jclass, jstring username, jstring password, jstring apiToken) {
    char url[512] = {}, post[2048] = {};
    int rc = storm_nes_ra_build_login_request(
        jstring_to_std(env, username).c_str(),
        jstring_to_std(env, password).c_str(),
        jstring_to_std(env, apiToken).c_str(),
        url, sizeof(url), post, sizeof(post));
    return make_url_post_pair(env, rc, url, post);
}

JNIEXPORT jobjectArray JNICALL
Java_ru_stormgames_nes_NativeCore_raBuildStartSessionRequest(JNIEnv* env, jclass, jstring username, jstring apiToken, jint gameId, jstring gameHash, jboolean hardcore) {
    char url[512] = {}, post[2048] = {};
    int rc = storm_nes_ra_build_start_session_request(
        jstring_to_std(env, username).c_str(),
        jstring_to_std(env, apiToken).c_str(),
        static_cast<uint32_t>(gameId),
        jstring_to_std(env, gameHash).c_str(),
        hardcore == JNI_TRUE ? 1 : 0,
        url, sizeof(url), post, sizeof(post));
    return make_url_post_pair(env, rc, url, post);
}

JNIEXPORT jobjectArray JNICALL
Java_ru_stormgames_nes_NativeCore_raBuildAwardRequest(JNIEnv* env, jclass, jstring username, jstring apiToken, jint achievementId, jboolean hardcore, jstring gameHash) {
    char url[512] = {}, post[2048] = {};
    int rc = storm_nes_ra_build_award_request(
        jstring_to_std(env, username).c_str(),
        jstring_to_std(env, apiToken).c_str(),
        static_cast<uint32_t>(achievementId),
        hardcore == JNI_TRUE ? 1 : 0,
        jstring_to_std(env, gameHash).c_str(),
        url, sizeof(url), post, sizeof(post));
    return make_url_post_pair(env, rc, url, post);
}

JNIEXPORT jobjectArray JNICALL
Java_ru_stormgames_nes_NativeCore_raBuildLboardRequest(JNIEnv* env, jclass, jstring username, jstring apiToken, jint lboardId, jint score, jstring gameHash) {
    char url[512] = {}, post[2048] = {};
    int rc = storm_nes_ra_build_lboard_request(
        jstring_to_std(env, username).c_str(),
        jstring_to_std(env, apiToken).c_str(),
        static_cast<uint32_t>(lboardId),
        score,
        jstring_to_std(env, gameHash).c_str(),
        url, sizeof(url), post, sizeof(post));
    return make_url_post_pair(env, rc, url, post);
}

JNIEXPORT jobjectArray JNICALL
Java_ru_stormgames_nes_NativeCore_raBuildPingRequest(JNIEnv* env, jclass, jstring username, jstring apiToken, jint gameId, jstring richPresence, jstring gameHash, jboolean hardcore) {
    char url[512] = {}, post[2048] = {};
    int rc = storm_nes_ra_build_ping_request(
        jstring_to_std(env, username).c_str(),
        jstring_to_std(env, apiToken).c_str(),
        static_cast<uint32_t>(gameId),
        jstring_to_std(env, richPresence).c_str(),
        jstring_to_std(env, gameHash).c_str(),
        hardcore == JNI_TRUE ? 1 : 0,
        url, sizeof(url), post, sizeof(post));
    return make_url_post_pair(env, rc, url, post);
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_nes_NativeCore_nativeNetplayStartLocal(JNIEnv* env, jclass, jlong handle, jstring gameTitle) {
    return static_cast<jint>(storm_nes_netplay_start_local(
        reinterpret_cast<StormNesContext*>(handle), jstring_to_std(env, gameTitle).c_str()));
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_nes_NativeCore_nativeNetplayStartLanHost(JNIEnv* env, jclass, jlong handle, jstring gameTitle, jstring roomName, jint tcpPort) {
    return static_cast<jint>(storm_nes_netplay_start_lan_host(
        reinterpret_cast<StormNesContext*>(handle),
        jstring_to_std(env, gameTitle).c_str(),
        jstring_to_std(env, roomName).c_str(),
        static_cast<uint16_t>(tcpPort)));
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_nes_NativeCore_nativeNetplayStartLanClient(JNIEnv* env, jclass, jlong handle, jstring hostIp, jint tcpPort) {
    return static_cast<jint>(storm_nes_netplay_start_lan_client(
        reinterpret_cast<StormNesContext*>(handle),
        jstring_to_std(env, hostIp).c_str(),
        static_cast<uint16_t>(tcpPort)));
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_nes_NativeCore_nativeNetplayStartInternet(JNIEnv* env, jclass, jlong handle, jint mode, jstring roomCode, jint playerSlot, jstring gameTitle) {
    return static_cast<jint>(storm_nes_netplay_start_internet(
        reinterpret_cast<StormNesContext*>(handle),
        static_cast<int>(mode),
        jstring_to_std(env, roomCode).c_str(),
        static_cast<int>(playerSlot),
        jstring_to_std(env, gameTitle).c_str(),
        nullptr, nullptr));
}

JNIEXPORT jobjectArray JNICALL
Java_ru_stormgames_nes_NativeCore_nativeNetplayDiscoverLan(JNIEnv* env, jclass, jint timeoutMs) {
    StormNetplayLanRoom rooms[16]{};
    int n = storm_nes_netplay_discover_lan(rooms, 16, static_cast<int>(timeoutMs));
    jclass strCls = env->FindClass("java/lang/String");
    if (!strCls || env->ExceptionCheck()) { env->ExceptionClear(); return nullptr; }
    jobjectArray arr = env->NewObjectArray(n > 0 ? n : 0, strCls, nullptr);
    if (!arr || env->ExceptionCheck()) { env->ExceptionClear(); return nullptr; }
    for (int i = 0; i < n; ++i) {
        char line[512]{};
        std::snprintf(line, sizeof(line), "%s|%u|%s|%s|%s|%d",
                      rooms[i].host_ip, static_cast<unsigned>(rooms[i].port),
                      rooms[i].room_name, rooms[i].emulator, rooms[i].game_title, rooms[i].player_count);
        env->SetObjectArrayElement(arr, i, safe_new_string_utf(env, line));
    }
    return arr;
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_nes_NativeCore_nativeNetplayPushRelayPacket(JNIEnv* env, jclass, jlong handle, jint frame, jint channel,
                               jint playerSlot, jint flags, jbyteArray payload) {
    auto* ctx = reinterpret_cast<StormNesContext*>(handle);
    jbyte* ptr = nullptr;
    jsize len = 0;
    if (payload) {
        len = env->GetArrayLength(payload);
        if (len > 0) ptr = env->GetByteArrayElements(payload, nullptr);
    }
    int rc = storm_nes_netplay_push_relay_packet(ctx, static_cast<uint32_t>(frame), static_cast<uint16_t>(channel),
                                                 static_cast<uint8_t>(playerSlot), static_cast<uint8_t>(flags),
                                                 reinterpret_cast<const uint8_t*>(ptr),
                                                 static_cast<uint16_t>(len > 0 ? len : 0));
    if (ptr) env->ReleaseByteArrayElements(payload, ptr, JNI_ABORT);
    return static_cast<jint>(rc);
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_nes_NativeCore_nativeNetplayGetStatus(JNIEnv* env, jclass, jlong handle) {
    auto* ctx = reinterpret_cast<StormNesContext*>(handle);
    StormNetplayStatus st{};
    if (storm_nes_netplay_get_status(ctx, &st) != 0) return safe_new_string_utf(env, "");
    char buf[384]{};
    std::snprintf(buf, sizeof(buf), "%d|%d|%d|%d|%d|%d|%llu|%llu|%s|%s",
                  st.mode, st.active, st.connected, st.player_slot, st.player_count, st.ping_ms,
                  static_cast<unsigned long long>(st.tx_packets),
                  static_cast<unsigned long long>(st.rx_packets),
                  st.room_code, st.status_text);
    return safe_new_string_utf(env, buf);
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_nes_NativeCore_nativeNetplaySendInput(JNIEnv*, jclass, jlong handle, jint frame, jint playerSlot, jint padMask) {
    return static_cast<jint>(storm_nes_netplay_send_input(
        reinterpret_cast<StormNesContext*>(handle),
        static_cast<uint32_t>(frame),
        static_cast<uint8_t>(playerSlot),
        static_cast<uint32_t>(padMask)));
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_nes_NativeCore_nativeNetplayPollInput(JNIEnv* env, jclass, jlong handle, jintArray outFrameSlotMask) {
    auto* ctx = reinterpret_cast<StormNesContext*>(handle);
    if (!ctx || !outFrameSlotMask || env->GetArrayLength(outFrameSlotMask) < 3) return -1;
    uint32_t frame = 0, pad_mask = 0;
    uint8_t player_slot = 0;
    int rc = storm_nes_netplay_poll_input(ctx, &frame, &player_slot, &pad_mask);
    if (rc > 0) {
        jint buf[3] = { static_cast<jint>(frame), static_cast<jint>(player_slot), static_cast<jint>(pad_mask) };
        env->SetIntArrayRegion(outFrameSlotMask, 0, 3, buf);
    }
    return static_cast<jint>(rc);
}

JNIEXPORT jint JNICALL Java_ru_stormgames_nes_NativeCore_nativeNetplaySyncState(JNIEnv*, jclass, jlong handle) {
    return static_cast<jint>(storm_nes_netplay_sync_state(reinterpret_cast<StormNesContext*>(handle)));
}

JNIEXPORT void JNICALL Java_ru_stormgames_nes_NativeCore_nativeNetplayStop(JNIEnv*, jclass, jlong handle) {
    storm_nes_netplay_stop(reinterpret_cast<StormNesContext*>(handle));
}

JNIEXPORT jint JNICALL Java_ru_stormgames_nes_NativeCore_nativeNetplaySetRelayInfo(JNIEnv*, jclass, jlong handle, jint playerCount, jint pingMs) {
    return static_cast<jint>(storm_nes_netplay_set_relay_info(reinterpret_cast<StormNesContext*>(handle),
                                                              static_cast<int>(playerCount), static_cast<int>(pingMs)));
}

JNIEXPORT jint JNICALL Java_ru_stormgames_nes_NativeCore_nativeNetplayPollOutboundRelay(
    JNIEnv* env, jclass, jlong handle, jintArray outMeta4, jbyteArray outPayload) {
    auto* ctx = reinterpret_cast<StormNesContext*>(handle);
    if (!ctx || !outMeta4 || env->GetArrayLength(outMeta4) < 4) return -1;
    uint32_t frame = 0; uint16_t channel = 0; uint8_t slot = 0, flags = 0;
    uint8_t buf[60000]{};
    int maxLen = outPayload ? static_cast<int>(std::min<jsize>(env->GetArrayLength(outPayload), 60000)) : 0;
    int rc = storm_nes_netplay_poll_outbound_relay(ctx, &frame, &channel, &slot, &flags, buf, maxLen);
    if (rc > 0) {
        int payLen = rc - 1;
        jint meta[4] = { static_cast<jint>(frame), static_cast<jint>(channel), static_cast<jint>(slot), static_cast<jint>(flags) };
        env->SetIntArrayRegion(outMeta4, 0, 4, meta);
        if (outPayload && payLen > 0) env->SetByteArrayRegion(outPayload, 0, payLen, reinterpret_cast<const jbyte*>(buf));
    }
    return static_cast<jint>(rc);
}

} // extern "C"

#endif // ANDROID
