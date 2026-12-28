#ifdef ANDROID

#include "storm_nes_jni_internal.hpp"
#include "storm_slang_previewer.hpp"
#include "storm_adpf.hpp"
#include "storm_cpu_policy.hpp"
#include <algorithm>
#include <chrono>
#include <vector>

using storm::jni::g_adpf_enabled;
using storm::jni::g_pin_big_cores;
using storm::jni::g_thread_policy_gen;
using storm::jni::jstring_to_std;
using storm::jni::safe_new_string_utf;
using storm::jni::sanitize_field;

namespace {

struct PreparedFrame {
    const uint32_t* pixels = nullptr;
    int w = 0;
    int h = 0;
    int cc_mode = 0;
    float fps = 60.0988f;
};

PreparedFrame prepare_gpu_frame(StormNesContext* ctx, jint displayMode) {
    PreparedFrame out{};
    out.cc_mode = storm_nes_get_color_correction_mode(ctx);
    int raw_w = 0, raw_h = 0;
    storm_nes_get_video_info(ctx, &raw_w, &raw_h, &out.fps);

    const bool bypass_cpu_upscale = (storm::pp_get_fsr_mode() != 0) || storm::pp_get_frame_gen() ||
                                    (displayMode == STORM_VIDEO_FILTER_FSR1) || (displayMode == STORM_VIDEO_FILTER_FSR3);
    if (!bypass_cpu_upscale) {
        int uw = 0, uh = 0;
        if (storm_nes_get_upscaled_size(ctx, &uw, &uh) == 0 && uw > 0 && uh > 0 && (uw > raw_w || uh > raw_h)) {
            static thread_local std::vector<uint32_t> up_buf;
            up_buf.resize(static_cast<size_t>(uw) * static_cast<size_t>(uh));
            int out_w = uw, out_h = uh;
            if (storm_nes_copy_upscaled_frame(ctx, up_buf.data(), uw, STORM_PIXEL_FORMAT_RGBA8888, &out_w, &out_h) == 0) {
                out.pixels = up_buf.data();
                out.w = out_w;
                out.h = out_h;
                return out;
            }
        }
    }

    static thread_local std::vector<uint32_t> raw_buf;
    const int min_cap = std::max(raw_w * raw_h, 256 * 256);
    if (static_cast<int>(raw_buf.size()) < min_cap) raw_buf.resize(static_cast<size_t>(min_cap));
    int w = 0, h = 0;
    int rc = storm_nes_copy_raw_frame_rgba(ctx, raw_buf.data(), static_cast<int>(raw_buf.size()), &w, &h);
    if (rc != 0 && w > 0 && h > 0 && w * h > static_cast<int>(raw_buf.size())) {
        raw_buf.resize(static_cast<size_t>(w) * static_cast<size_t>(h));
        rc = storm_nes_copy_raw_frame_rgba(ctx, raw_buf.data(), static_cast<int>(raw_buf.size()), &w, &h);
    }
    if (rc == 0 && w > 0 && h > 0) {
        out.pixels = raw_buf.data();
        out.w = w;
        out.h = h;
    }
    return out;
}

} // namespace

namespace storm { std::string vk_last_driver_info(); }

extern "C" {

JNIEXPORT jint JNICALL
Java_ru_stormgames_nes_NativeCore_nativeRunFrame(JNIEnv*, jclass, jlong handle) {
    auto* ctx = reinterpret_cast<StormNesContext*>(handle);
    static thread_local uint32_t applied_gen = 0;
    static thread_local storm::AdpfHintSession adpf;
    static thread_local int64_t adpf_last_target_ns = 0;
    static thread_local uint32_t adpf_report_div = 0;

    uint32_t cur_gen = g_thread_policy_gen.load(std::memory_order_relaxed);
    if (applied_gen != cur_gen) {
        storm::pin_current_thread_to_big_cores(g_pin_big_cores.load(std::memory_order_relaxed));
        applied_gen = cur_gen;
    }

    const bool adpf_on = g_adpf_enabled.load(std::memory_order_relaxed);
    if (adpf_on) {
        float fps = 60.0988f;
        if (ctx) storm_nes_get_video_info(ctx, nullptr, nullptr, &fps);
        const int64_t target_ns = (fps < 55.0f) ? 19997200LL : 16639267LL;
        adpf.begin_session(0, target_ns);
        if (adpf_last_target_ns != 0 && adpf_last_target_ns != target_ns) {
            adpf.update_target_duration(target_ns);
        }
        adpf_last_target_ns = target_ns;
    } else if (adpf_last_target_ns != 0) {
        adpf.close_session();
        adpf_last_target_ns = 0;
    }

    const auto t0 = std::chrono::steady_clock::now();
    int rc = storm_nes_run_frame(ctx);
    const auto t1 = std::chrono::steady_clock::now();
    if (adpf_on && rc == 0) {
        if ((++adpf_report_div & 7u) == 0u) {
            const int64_t elapsed_ns = std::clamp<int64_t>(
                static_cast<int64_t>(std::chrono::duration_cast<std::chrono::nanoseconds>(t1 - t0).count()),
                static_cast<int64_t>(100000), static_cast<int64_t>(100000000));
            adpf.report_actual_duration(elapsed_ns);
        }
    }
    if (rc == 0) {
        storm::pp_bump_frame_seq();
        storm::android_audio_poll_xrun_recovery();
    }
    return rc;
}

JNIEXPORT jfloat JNICALL
Java_ru_stormgames_nes_NativeCore_nativeGetVideoInfo(JNIEnv* env, jclass, jlong handle, jintArray outWH) {
    auto* ctx = reinterpret_cast<StormNesContext*>(handle);
    if (!ctx) return 0.0f;
    int w = 256, h = 240;
    float fps = 60.0988f;
    if (storm_nes_get_video_info(ctx, &w, &h, &fps) != 0) return 0.0f;
    if (outWH && env->GetArrayLength(outWH) >= 2) {
        jint buf[2] = {w, h};
        env->SetIntArrayRegion(outWH, 0, 2, buf);
    }
    return fps;
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_nes_NativeCore_nativeCopyFrame(JNIEnv* env, jclass, jlong handle, jintArray dstPixels, jint dstStridePx, jint pixelFormat) {
    auto* ctx = reinterpret_cast<StormNesContext*>(handle);
    if (!ctx || !dstPixels) return -1;
    jint* ptr = env->GetIntArrayElements(dstPixels, nullptr);
    if (!ptr) return -1;
    int rc = storm_nes_copy_frame(ctx, reinterpret_cast<uint32_t*>(ptr), dstStridePx, pixelFormat);
    env->ReleaseIntArrayElements(dstPixels, ptr, 0);
    return rc;
}

JNIEXPORT jboolean JNICALL
Java_ru_stormgames_nes_NativeCore_nativeAudioStart(JNIEnv*, jclass, jlong handle) {
    auto* ctx = reinterpret_cast<StormNesContext*>(handle);
    if (!ctx) return JNI_FALSE;
    return storm::android_audio_start(ctx) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_ru_stormgames_nes_NativeCore_nativeAudioStop(JNIEnv*, jclass) {
    storm::android_audio_stop();
}

JNIEXPORT void JNICALL
Java_ru_stormgames_nes_NativeCore_nativeAudioPause(JNIEnv*, jclass, jboolean paused) {
    storm::android_audio_pause(paused == JNI_TRUE);
}

JNIEXPORT void JNICALL
Java_ru_stormgames_nes_NativeCore_nativeSetAudioLatencyMs(JNIEnv*, jclass, jlong handle, jint latencyMs) {
    storm_nes_set_audio_latency_ms(reinterpret_cast<StormNesContext*>(handle), latencyMs);
    storm::android_audio_set_latency_ms(latencyMs);
}

JNIEXPORT void JNICALL
Java_ru_stormgames_nes_NativeCore_nativeSetAudioStereoPanorama(JNIEnv*, jclass, jlong handle, jint level) {
    storm_nes_set_audio_stereo_panorama(reinterpret_cast<StormNesContext*>(handle), level);
}



JNIEXPORT void JNICALL
Java_ru_stormgames_nes_NativeCore_nativeSetRewindActive(JNIEnv*, jclass, jlong handle, jboolean active) {
    storm_nes_set_rewind_active(reinterpret_cast<StormNesContext*>(handle), active == JNI_TRUE ? 1 : 0);
}

JNIEXPORT void JNICALL
Java_ru_stormgames_nes_NativeCore_nativeFlushRewindAudio(JNIEnv*, jclass, jlong handle) {
    storm_nes_flush_rewind_audio(reinterpret_cast<StormNesContext*>(handle));
}

JNIEXPORT jboolean JNICALL
Java_ru_stormgames_nes_NativeCore_nativeGlesInit(JNIEnv* env, jclass, jstring shaderSource) {
    return storm::gles_init(jstring_to_std(env, shaderSource)) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_ru_stormgames_nes_NativeCore_nativeGlesResize(JNIEnv*, jclass, jint width, jint height) {
    storm::gles_resize(width, height);
}

JNIEXPORT void JNICALL
Java_ru_stormgames_nes_NativeCore_nativeGlesRender(
    JNIEnv*, jclass, jlong handle,
    jint vpX, jint vpY, jint vpW, jint vpH,
    jint displayMode, jfloat ghosting, jfloat ccStrength,
    jboolean isGrayscale, jboolean integerScaling
) {
    auto* ctx = reinterpret_cast<StormNesContext*>(handle);
    const bool gray = (isGrayscale == JNI_TRUE);
    const bool integer = (integerScaling == JNI_TRUE);
    if (!ctx) {
        storm::gles_render(nullptr, 0, 0, vpX, vpY, vpW, vpH, displayMode, ghosting, ccStrength, gray, integer);
        return;
    }
    const PreparedFrame frame = prepare_gpu_frame(ctx, displayMode);
    storm::gles_render(frame.pixels, frame.w, frame.h, vpX, vpY, vpW, vpH,
                       displayMode, ghosting, ccStrength, gray, integer, frame.cc_mode, frame.fps);
}

JNIEXPORT void JNICALL
Java_ru_stormgames_nes_NativeCore_nativeGlesSetRotation(JNIEnv*, jclass, jint rotDeg) {
    storm::gles_set_rotation(rotDeg);
}

JNIEXPORT void JNICALL
Java_ru_stormgames_nes_NativeCore_nativeGlesDestroy(JNIEnv*, jclass) {
    storm::gles_destroy();
}

JNIEXPORT void JNICALL
Java_ru_stormgames_nes_NativeCore_nativeSetUpscale(JNIEnv*, jclass, jlong handle, jint scale, jint mode) {
    storm_nes_set_upscale(reinterpret_cast<StormNesContext*>(handle), scale, mode);
}

JNIEXPORT void JNICALL
Java_ru_stormgames_nes_NativeCore_nativeSetPerformance(JNIEnv*, jclass, jlong handle, jint cpuOverclockPct, jint frameSkip) {
    storm_nes_set_performance(reinterpret_cast<StormNesContext*>(handle), cpuOverclockPct, frameSkip);
}

JNIEXPORT jboolean JNICALL
Java_ru_stormgames_nes_NativeCore_nativeIsLibrashaderAvailable(JNIEnv*, jclass) {
    return storm::librashader_is_available() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_nes_NativeCore_nativeGetLibrashaderStatus(JNIEnv* env, jclass) {
    return safe_new_string_utf(env, storm::librashader_status().c_str());
}

JNIEXPORT void JNICALL
Java_ru_stormgames_nes_NativeCore_nativeSetRetroArchShader(JNIEnv* env, jclass, jstring presetPath) {
    storm::librashader_set_preset(jstring_to_std(env, presetPath));
}

JNIEXPORT jboolean JNICALL
Java_ru_stormgames_nes_NativeCore_nativeRenderSlangPresetPreview(
    JNIEnv* env, jclass,
    jintArray srcPixels, jint srcW, jint srcH,
    jstring presetPath,
    jintArray dstPixels, jint dstW, jint dstH,
    jint colorCorrectionMode
) {
    if (!srcPixels || !dstPixels || !presetPath || srcW <= 0 || srcH <= 0 || dstW <= 0 || dstH <= 0) {
        return JNI_FALSE;
    }
    const int64_t srcNeed = static_cast<int64_t>(srcW) * static_cast<int64_t>(srcH);
    const int64_t dstNeed = static_cast<int64_t>(dstW) * static_cast<int64_t>(dstH);
    if (srcNeed <= 0 || dstNeed <= 0 ||
        static_cast<int64_t>(env->GetArrayLength(srcPixels)) < srcNeed ||
        static_cast<int64_t>(env->GetArrayLength(dstPixels)) < dstNeed) {
        return JNI_FALSE;
    }
    std::string path = jstring_to_std(env, presetPath);
    if (path.empty()) return JNI_FALSE;

    jint* srcPtr = env->GetIntArrayElements(srcPixels, nullptr);
    jint* dstPtr = env->GetIntArrayElements(dstPixels, nullptr);
    bool ok = false;
    if (srcPtr && dstPtr) {
        ok = storm::StormOffscreenSlangPreviewer::instance().render(
            reinterpret_cast<const int32_t*>(srcPtr), static_cast<int>(srcW), static_cast<int>(srcH),
            path,
            reinterpret_cast<int32_t*>(dstPtr), static_cast<int>(dstW), static_cast<int>(dstH),
            static_cast<int>(colorCorrectionMode));
    }
    if (srcPtr) env->ReleaseIntArrayElements(srcPixels, srcPtr, JNI_ABORT);
    if (dstPtr) env->ReleaseIntArrayElements(dstPixels, dstPtr, ok ? 0 : JNI_ABORT);
    return ok ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_ru_stormgames_nes_NativeCore_nativeReleaseSlangPreviewer(JNIEnv*, jclass) {
    storm::StormOffscreenSlangPreviewer::instance().release();
}

JNIEXPORT jboolean JNICALL
Java_ru_stormgames_nes_NativeCore_nativeIsVulkanSupported(JNIEnv*, jclass) {
    std::string dev;
    return storm::vk_probe_support(dev) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_nes_NativeCore_nativeGetVulkanDeviceName(JNIEnv* env, jclass) {
    std::string dev;
    storm::vk_probe_support(dev);
    return safe_new_string_utf(env, dev.c_str());
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_nes_NativeCore_nativeGetVulkanInfo(JNIEnv* env, jclass) {
    std::string dev, dev_ver, inst_ver;
    if (!storm::vk_probe_info(dev, dev_ver, inst_ver)) return safe_new_string_utf(env, "|||");
    return safe_new_string_utf(env, (dev + "|" + dev_ver + "|" + inst_ver + "|" + storm::vk_last_driver_info()).c_str());
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_nes_NativeCore_nativeGetVulkanInfoWithDriver(
    JNIEnv* env, jclass, jstring customDriverPath, jstring nativeLibDir, jstring tmpDir
) {
    std::string dev, dev_ver, inst_ver;
    if (!storm::vk_probe_info(dev, dev_ver, inst_ver,
                              jstring_to_std(env, customDriverPath),
                              jstring_to_std(env, nativeLibDir),
                              jstring_to_std(env, tmpDir))) {
        return safe_new_string_utf(env, "|||");
    }
    return safe_new_string_utf(env, (dev + "|" + dev_ver + "|" + inst_ver + "|" + storm::vk_last_driver_info()).c_str());
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_nes_NativeCore_nativeGetGlesVersion(JNIEnv* env, jclass) {
    return safe_new_string_utf(env, storm::gles_get_version_string().c_str());
}

JNIEXPORT void JNICALL
Java_ru_stormgames_nes_NativeCore_nativeSetPostProcess(
    JNIEnv*, jclass, jint fsrMode, jfloat rcasSharpness, jint fsrQuality, jboolean frameGenEnabled
) {
    auto& st = storm::post_process_state();
    st.fsr_mode.store(std::clamp(static_cast<int>(fsrMode), 0, 2), std::memory_order_relaxed);
    st.rcas_sharpness.store(std::clamp(static_cast<float>(rcasSharpness), 0.0f, 1.0f), std::memory_order_relaxed);
    st.fsr_quality.store(std::clamp(static_cast<int>(fsrQuality), 0, 5), std::memory_order_relaxed);
    st.frame_gen_enabled.store(frameGenEnabled == JNI_TRUE, std::memory_order_relaxed);
}

JNIEXPORT void JNICALL
Java_ru_stormgames_nes_NativeCore_nativeSetFrameGenAlpha(JNIEnv*, jclass, jfloat alpha) {
    storm::post_process_state().frame_gen_alpha.store(std::clamp(static_cast<float>(alpha), 0.0f, 1.0f), std::memory_order_relaxed);
}

JNIEXPORT void JNICALL
Java_ru_stormgames_nes_NativeCore_nativeSetDepth3d(JNIEnv*, jclass, jint mode, jfloat strength) {
    auto& st = storm::post_process_state();
    st.depth_3d_mode.store(std::clamp(static_cast<int>(mode), 0, 3), std::memory_order_relaxed);
    st.depth_3d_strength.store(std::clamp(static_cast<float>(strength), 0.0f, 1.0f), std::memory_order_relaxed);
}

JNIEXPORT void JNICALL
Java_ru_stormgames_nes_NativeCore_nativeSetDepth3dTilt(JNIEnv*, jclass, jfloat tiltX, jfloat tiltY) {
    auto& st = storm::post_process_state();
    st.depth_tilt_x.store(std::clamp(static_cast<float>(tiltX), -1.0f, 1.0f), std::memory_order_relaxed);
    st.depth_tilt_y.store(std::clamp(static_cast<float>(tiltY), -1.0f, 1.0f), std::memory_order_relaxed);
}

JNIEXPORT void JNICALL
Java_ru_stormgames_nes_NativeCore_nativeSetCacheDir(JNIEnv* env, jclass, jstring cacheDir) {
    std::string dir = jstring_to_std(env, cacheDir);
    storm::vk_set_cache_dir(dir);
    storm::gles_set_cache_dir(dir);
}

JNIEXPORT void JNICALL
Java_ru_stormgames_nes_NativeCore_nativeSetEmulationThreadTuning(JNIEnv*, jclass, jboolean pinBigCores, jboolean adpfEnabled) {
    g_pin_big_cores.store(pinBigCores == JNI_TRUE, std::memory_order_relaxed);
    g_adpf_enabled.store(adpfEnabled == JNI_TRUE, std::memory_order_relaxed);
    g_thread_policy_gen.fetch_add(1, std::memory_order_relaxed);
}

JNIEXPORT jboolean JNICALL
Java_ru_stormgames_nes_NativeCore_nativeVkInit(
    JNIEnv* env, jclass, jobject surface,
    jstring customDriverPath, jstring nativeLibDir, jstring tmpDir
) {
    if (!surface) return JNI_FALSE;
    ANativeWindow* win = ANativeWindow_fromSurface(env, surface);
    if (!win) return JNI_FALSE;
    std::string drv = jstring_to_std(env, customDriverPath);
    std::string natDir = jstring_to_std(env, nativeLibDir);
    std::string tDir = jstring_to_std(env, tmpDir);
    if (!tDir.empty()) {
        storm::vk_set_cache_dir(tDir);
        storm::gles_set_cache_dir(tDir);
    }
    bool ok = storm::vk_init(win, drv, natDir, tDir);
    ANativeWindow_release(win);
    return ok ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_ru_stormgames_nes_NativeCore_nativeVkResize(JNIEnv*, jclass, jint width, jint height) {
    storm::vk_resize(width, height);
}

JNIEXPORT jboolean JNICALL
Java_ru_stormgames_nes_NativeCore_nativeVkRender(
    JNIEnv*, jclass, jlong handle,
    jint vpX, jint vpY, jint vpW, jint vpH,
    jint displayMode, jint rotDeg,
    jfloat ghosting, jfloat ccStrength,
    jboolean isGrayscale, jboolean integerScaling
) {
    auto* ctx = reinterpret_cast<StormNesContext*>(handle);
    if (!ctx) return JNI_FALSE;
    const PreparedFrame frame = prepare_gpu_frame(ctx, displayMode);
    if (!frame.pixels || frame.w <= 0 || frame.h <= 0) return JNI_TRUE;
    return storm::vk_render(frame.pixels, frame.w, frame.h, vpX, vpY, vpW, vpH,
                            displayMode, rotDeg, ghosting, ccStrength,
                            isGrayscale == JNI_TRUE, integerScaling == JNI_TRUE,
                            frame.cc_mode, frame.fps)
        ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_nes_NativeCore_nativeRenderPostProcessPreview(
    JNIEnv* env, jclass, jintArray srcRgba, jint w, jint h,
    jint filterMode, jint ccMode, jintArray dstRgba, jint dstW, jint dstH
) {
    if (!srcRgba || !dstRgba || w <= 0 || h <= 0 || dstW <= 0 || dstH <= 0) return -1;
    const jsize srcNeed = static_cast<jsize>(w) * static_cast<jsize>(h);
    const jsize dstNeed = static_cast<jsize>(dstW) * static_cast<jsize>(dstH);
    if (env->GetArrayLength(srcRgba) < srcNeed || env->GetArrayLength(dstRgba) < dstNeed) return -1;
    jint* srcPtr = env->GetIntArrayElements(srcRgba, nullptr);
    jint* dstPtr = env->GetIntArrayElements(dstRgba, nullptr);
    int rc = -1;
    if (srcPtr && dstPtr) {
        rc = storm_nes_render_postprocess_preview(
            reinterpret_cast<const uint32_t*>(srcPtr), w, h,
            filterMode, ccMode,
            reinterpret_cast<uint32_t*>(dstPtr), dstW, dstH);
    }
    if (srcPtr) env->ReleaseIntArrayElements(srcRgba, srcPtr, JNI_ABORT);
    if (dstPtr) env->ReleaseIntArrayElements(dstRgba, dstPtr, 0);
    return rc;
}

JNIEXPORT void JNICALL
Java_ru_stormgames_nes_NativeCore_nativeVkDestroy(JNIEnv*, jclass) {
    storm::vk_destroy();
}

JNIEXPORT void JNICALL
Java_ru_stormgames_nes_NativeCore_nativeSetOptimizationProfile(JNIEnv*, jclass, jlong handle, jint profile) {
    storm_nes_set_optimization_profile(reinterpret_cast<StormNesContext*>(handle), profile);
}

JNIEXPORT void JNICALL
Java_ru_stormgames_nes_NativeCore_nativeSetCompilerConfig(JNIEnv*, jclass, jlong handle, jboolean enabled, jint mode) {
    storm_nes_set_compiler_config(reinterpret_cast<StormNesContext*>(handle), enabled == JNI_TRUE ? 1 : 0, mode);
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_nes_NativeCore_nativeGetCompilerStats(JNIEnv* env, jclass, jlong handle) {
    auto* ctx = reinterpret_cast<StormNesContext*>(handle);
    StormNesCompilerStats st{};
    storm_nes_get_compiler_stats(ctx, &st);
    char buf[512];
    std::snprintf(buf, sizeof(buf), "%d|%d|%d|%d|%llu|%llu|%llu|%llu|%.2f|%s|%s|%s",
                  st.enabled, st.mode, st.idle_opt_active, st.simd_enabled,
                  static_cast<unsigned long long>(st.fastmem_hits),
                  static_cast<unsigned long long>(st.fastmem_misses),
                  static_cast<unsigned long long>(st.simd_frames_processed),
                  static_cast<unsigned long long>(st.zero_copy_frames),
                  st.avg_frame_time_us,
                  sanitize_field(st.simd_backend).c_str(),
                  sanitize_field(st.core_name).c_str(),
                  sanitize_field(st.compiler_name).c_str());
    return safe_new_string_utf(env, buf);
}

} // extern "C"

#endif // ANDROID
