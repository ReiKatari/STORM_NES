cmake_minimum_required(VERSION 3.22)
project(storm_nes_core LANGUAGES C CXX)


# STORM Fast-Build: auto-enable sccache / ccache compiler launcher when available
if((ANDROID OR NOT MSVC) AND NOT CMAKE_C_COMPILER_LAUNCHER AND NOT CMAKE_CXX_COMPILER_LAUNCHER)
    find_program(STORM_SCCACHE_BIN NAMES sccache sccache.exe ccache ccache.exe
        PATHS
            "$ENV{LOCALAPPDATA}/Microsoft/WinGet/Packages/Mozilla.sccache_Microsoft.Winget.Source_8wekyb3d8bbwe/sccache-v0.21.0-x86_64-pc-windows-msvc"
            "$ENV{LOCALAPPDATA}/Microsoft/WinGet/Links"
        NO_CMAKE_FIND_ROOT_PATH
    )
    if(STORM_SCCACHE_BIN)
        message(STATUS "STORM Fast-Build: using compiler cache ${STORM_SCCACHE_BIN}")
        set(CMAKE_C_COMPILER_LAUNCHER "${STORM_SCCACHE_BIN}")
        set(CMAKE_CXX_COMPILER_LAUNCHER "${STORM_SCCACHE_BIN}")
    endif()
endif()

set(CMAKE_C_STANDARD 11)
set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_POSITION_INDEPENDENT_CODE ON)

option(STORM_NES_BUILD_TESTS "Build desktop smoke test executable" ON)

if(MSVC)
    add_compile_options(/MP2 /Gy /wd4244 /wd4267 /wd4146 /wd4996)
    add_link_options($<$<NOT:$<CONFIG:Debug>>:/OPT:REF> $<$<NOT:$<CONFIG:Debug>>:/OPT:ICF>)
    add_compile_definitions(_CRT_SECURE_NO_WARNINGS NOMINMAX WIN32_LEAN_AND_MEAN)
endif()

# ------------------------------------------------------------------------------
# 1. Shared libretro-common static library (compiled once to avoid duplicates)
# ------------------------------------------------------------------------------
set(FCEUMM_DIR "${CMAKE_CURRENT_SOURCE_DIR}/third_party/fceumm")
set(FCEUMM_SRC_DIR "${FCEUMM_DIR}/src")
set(LIBRETRO_COMMON_DIR "${FCEUMM_SRC_DIR}/drivers/libretro/libretro-common")

set(STORM_LIBRETRO_COMMON_SRC
    "${LIBRETRO_COMMON_DIR}/compat/compat_posix_string.c"
    "${LIBRETRO_COMMON_DIR}/compat/compat_snprintf.c"
    "${LIBRETRO_COMMON_DIR}/compat/compat_strcasestr.c"
    "${LIBRETRO_COMMON_DIR}/compat/compat_strl.c"
    "${LIBRETRO_COMMON_DIR}/compat/fopen_utf8.c"
    "${LIBRETRO_COMMON_DIR}/encodings/encoding_deflate.c"
    "${LIBRETRO_COMMON_DIR}/encodings/encoding_utf.c"
    "${LIBRETRO_COMMON_DIR}/file/file_path.c"
    "${LIBRETRO_COMMON_DIR}/file/file_path_io.c"
    "${LIBRETRO_COMMON_DIR}/formats/dds/rdds.c"
    "${LIBRETRO_COMMON_DIR}/formats/png/rpng.c"
    "${LIBRETRO_COMMON_DIR}/formats/vorbis/rvorbis.c"
    "${LIBRETRO_COMMON_DIR}/formats/vp8/rvp8.c"
    "${LIBRETRO_COMMON_DIR}/formats/wav/rwav.c"
    "${LIBRETRO_COMMON_DIR}/formats/webp/rwebp.c"
    "${LIBRETRO_COMMON_DIR}/streams/file_stream.c"
    "${LIBRETRO_COMMON_DIR}/streams/file_stream_transforms.c"
    "${LIBRETRO_COMMON_DIR}/streams/memory_stream.c"
    "${LIBRETRO_COMMON_DIR}/streams/trans_stream.c"
    "${LIBRETRO_COMMON_DIR}/streams/trans_stream_deflate.c"
    "${LIBRETRO_COMMON_DIR}/streams/trans_stream_pipe.c"
    "${LIBRETRO_COMMON_DIR}/string/stdstring.c"
    "${LIBRETRO_COMMON_DIR}/time/rtime.c"
    "${LIBRETRO_COMMON_DIR}/vfs/vfs_implementation.c"
)

add_library(storm_libretro_common STATIC ${STORM_LIBRETRO_COMMON_SRC})
target_include_directories(storm_libretro_common PUBLIC "${LIBRETRO_COMMON_DIR}/include")
target_compile_definitions(storm_libretro_common PRIVATE __LIBRETRO__)
if(MSVC)
    target_compile_options(storm_libretro_common PRIVATE /wd4018 /wd4244 /wd4267 /wd4996 $<$<NOT:$<CONFIG:Debug>>:/O2> $<$<NOT:$<CONFIG:Debug>>:/Oi> $<$<NOT:$<CONFIG:Debug>>:/Ot>)
else()
    target_compile_options(storm_libretro_common PRIVATE -std=gnu11 -Wno-unused-parameter -Wno-sign-compare $<$<NOT:$<CONFIG:Debug>>:-O3> $<$<NOT:$<CONFIG:Debug>>:-fno-math-errno> $<$<NOT:$<CONFIG:Debug>>:-fno-trapping-math> $<$<NOT:$<CONFIG:Debug>>:-fomit-frame-pointer>)
endif()

# ------------------------------------------------------------------------------
# 2. FCEUmm static library (Performance / Balanced / Low-Latency / Maximum)
# ------------------------------------------------------------------------------
file(GLOB FCEUMM_BOARDS_SRC "${FCEUMM_SRC_DIR}/boards/*.c")
file(GLOB FCEUMM_INPUT_SRC  "${FCEUMM_SRC_DIR}/input/*.c")

set(FCEUMM_SRC
    ${FCEUMM_BOARDS_SRC}
    ${FCEUMM_INPUT_SRC}
    "${FCEUMM_SRC_DIR}/ntsc/nes_ntsc.c"
    "${FCEUMM_SRC_DIR}/drivers/libretro/libretro.c"
    "${FCEUMM_SRC_DIR}/drivers/libretro/libretro_dipswitch.c"
    "${FCEUMM_SRC_DIR}/cart.c"
    "${FCEUMM_SRC_DIR}/cheat.c"
    "${FCEUMM_SRC_DIR}/crc32.c"
    "${FCEUMM_SRC_DIR}/fceu-endian.c"
    "${FCEUMM_SRC_DIR}/fceu-memory.c"
    "${FCEUMM_SRC_DIR}/fceu.c"
    "${FCEUMM_SRC_DIR}/fds.c"
    "${FCEUMM_SRC_DIR}/fds_apu.c"
    "${FCEUMM_SRC_DIR}/file.c"
    "${FCEUMM_SRC_DIR}/filter.c"
    "${FCEUMM_SRC_DIR}/general.c"
    "${FCEUMM_SRC_DIR}/input.c"
    "${FCEUMM_SRC_DIR}/md5.c"
    "${FCEUMM_SRC_DIR}/nsf.c"
    "${FCEUMM_SRC_DIR}/palette.c"
    "${FCEUMM_SRC_DIR}/ppu.c"
    "${FCEUMM_SRC_DIR}/sound.c"
    "${FCEUMM_SRC_DIR}/state.c"
    "${FCEUMM_SRC_DIR}/video.c"
    "${FCEUMM_SRC_DIR}/vsuni.c"
    "${FCEUMM_SRC_DIR}/ines.c"
    "${FCEUMM_SRC_DIR}/unif.c"
    "${FCEUMM_SRC_DIR}/x6502.c"
    "${FCEUMM_SRC_DIR}/hdpack/hdpack_load.c"
    "${FCEUMM_SRC_DIR}/hdpack/hdpack_image.c"
    "${FCEUMM_SRC_DIR}/hdpack/hdpack_ppu.c"
    "${FCEUMM_SRC_DIR}/hdpack/hdpack_render.c"
    "${FCEUMM_SRC_DIR}/hdpack/hdpack_audio.c"
    "${FCEUMM_SRC_DIR}/hdpack/hdpack_patch.c"
)

add_library(fceumm_core STATIC ${FCEUMM_SRC})
target_include_directories(fceumm_core PRIVATE
    "${FCEUMM_SRC_DIR}/drivers/libretro"
    "${LIBRETRO_COMMON_DIR}/include"
    "${FCEUMM_SRC_DIR}"
    "${FCEUMM_SRC_DIR}/input"
    "${FCEUMM_SRC_DIR}/boards"
    "${FCEUMM_SRC_DIR}/ntsc"
)
if(MSVC)
    set_source_files_properties("${FCEUMM_SRC_DIR}/drivers/libretro/libretro.c" PROPERTIES
        COMPILE_OPTIONS "/FI${CMAKE_CURRENT_SOURCE_DIR}/src/fceumm_options_prefix.h")
else()
    set_source_files_properties("${FCEUMM_SRC_DIR}/drivers/libretro/libretro.c" PROPERTIES
        COMPILE_OPTIONS "-include;${CMAKE_CURRENT_SOURCE_DIR}/src/fceumm_options_prefix.h")
endif()
target_compile_definitions(fceumm_core PRIVATE
    __LIBRETRO__
    PATH_MAX=1024
    FCEU_VERSION_NUMERIC=9900
    FRONTEND_SUPPORTS_RGB888
    HAVE_NTSC_FILTER
    HAVE_HDPACK
    STATIC_LINKING
    # Symbol prefixing for all libretro entrypoints + md5 (avoids rcheevos md5_finish clash)
    retro_init=fceumm_retro_init
    retro_deinit=fceumm_retro_deinit
    retro_api_version=fceumm_retro_api_version
    retro_get_system_info=fceumm_retro_get_system_info
    retro_get_system_av_info=fceumm_retro_get_system_av_info
    retro_set_environment=fceumm_retro_set_environment
    retro_set_video_refresh=fceumm_retro_set_video_refresh
    retro_set_audio_sample=fceumm_retro_set_audio_sample
    retro_set_audio_sample_batch=fceumm_retro_set_audio_sample_batch
    retro_set_input_poll=fceumm_retro_set_input_poll
    retro_set_input_state=fceumm_retro_set_input_state
    retro_set_controller_port_device=fceumm_retro_set_controller_port_device
    retro_reset=fceumm_retro_reset
    retro_run=fceumm_retro_run
    retro_serialize_size=fceumm_retro_serialize_size
    retro_serialize=fceumm_retro_serialize
    retro_unserialize=fceumm_retro_unserialize
    retro_cheat_reset=fceumm_retro_cheat_reset
    retro_cheat_set=fceumm_retro_cheat_set
    retro_load_game=fceumm_retro_load_game
    retro_load_game_special=fceumm_retro_load_game_special
    retro_unload_game=fceumm_retro_unload_game
    retro_get_region=fceumm_retro_get_region
    retro_get_memory_data=fceumm_retro_get_memory_data
    retro_get_memory_size=fceumm_retro_get_memory_size
    retro_run_blit=fceumm_retro_run_blit
    retro_set_custom_palette=fceumm_retro_set_custom_palette
    md5_starts=fceumm_md5_starts
    md5_update=fceumm_md5_update
    md5_finish=fceumm_md5_finish
    md5_asciistr=fceumm_md5_asciistr
)
if(MSVC)
    target_compile_definitions(fceumm_core PRIVATE INLINE=_inline)
    target_compile_options(fceumm_core PRIVATE /wd4018 /wd4244 /wd4267 /wd4146 /wd4996 /wd4101 /wd4090 $<$<NOT:$<CONFIG:Debug>>:/O2> $<$<NOT:$<CONFIG:Debug>>:/Oi> $<$<NOT:$<CONFIG:Debug>>:/Ot>)
else()
    target_compile_options(fceumm_core PRIVATE -std=gnu11 -Wno-unused-parameter -Wno-sign-compare -Wno-write-strings -Wno-implicit-function-declaration $<$<NOT:$<CONFIG:Debug>>:-O3> $<$<NOT:$<CONFIG:Debug>>:-fno-math-errno> $<$<NOT:$<CONFIG:Debug>>:-fno-trapping-math> $<$<NOT:$<CONFIG:Debug>>:-fomit-frame-pointer>)
endif()

# ------------------------------------------------------------------------------
# 3. Nestopia static library (Accuracy profile)
# ------------------------------------------------------------------------------
set(NESTOPIA_DIR "${CMAKE_CURRENT_SOURCE_DIR}/third_party/nestopia")

file(GLOB NESTOPIA_CORE_SRC
    "${NESTOPIA_DIR}/source/core/*.cpp"
    "${NESTOPIA_DIR}/source/core/api/*.cpp"
    "${NESTOPIA_DIR}/source/core/board/*.cpp"
    "${NESTOPIA_DIR}/source/core/input/*.cpp"
    "${NESTOPIA_DIR}/source/core/vssystem/*.cpp"
)

set(NESTOPIA_SRC
    ${NESTOPIA_CORE_SRC}
    "${NESTOPIA_DIR}/libretro/libretro.cpp"
)

add_library(nestopia_core STATIC ${NESTOPIA_SRC})
target_include_directories(nestopia_core PRIVATE
    "${NESTOPIA_DIR}/libretro"
    "${NESTOPIA_DIR}"
    "${NESTOPIA_DIR}/source"
    "${NESTOPIA_DIR}/libretro/libretro-common/include"
)
target_compile_definitions(nestopia_core PRIVATE
    __LIBRETRO__
    NST_NO_ZLIB
    GIT_VERSION=""
    # Symbol prefixing for all libretro entrypoints + libretro.cpp globals
    retro_init=nestopia_retro_init
    retro_deinit=nestopia_retro_deinit
    retro_api_version=nestopia_retro_api_version
    retro_get_system_info=nestopia_retro_get_system_info
    retro_get_system_av_info=nestopia_retro_get_system_av_info
    retro_set_environment=nestopia_retro_set_environment
    retro_set_video_refresh=nestopia_retro_set_video_refresh
    retro_set_audio_sample=nestopia_retro_set_audio_sample
    retro_set_audio_sample_batch=nestopia_retro_set_audio_sample_batch
    retro_set_input_poll=nestopia_retro_set_input_poll
    retro_set_input_state=nestopia_retro_set_input_state
    retro_set_controller_port_device=nestopia_retro_set_controller_port_device
    retro_reset=nestopia_retro_reset
    retro_run=nestopia_retro_run
    retro_serialize_size=nestopia_retro_serialize_size
    retro_serialize=nestopia_retro_serialize
    retro_unserialize=nestopia_retro_unserialize
    retro_cheat_reset=nestopia_retro_cheat_reset
    retro_cheat_set=nestopia_retro_cheat_set
    retro_load_game=nestopia_retro_load_game
    retro_load_game_special=nestopia_retro_load_game_special
    retro_unload_game=nestopia_retro_unload_game
    retro_get_region=nestopia_retro_get_region
    retro_get_memory_data=nestopia_retro_get_memory_data
    retro_get_memory_size=nestopia_retro_get_memory_size
    video_width=nestopia_video_width
    pitch=nestopia_pitch
    crossx=nestopia_crossx
    crossy=nestopia_crossy
)
if(MSVC)
    target_compile_options(nestopia_core PRIVATE /wd4018 /wd4244 /wd4267 /wd4146 /wd4996 /wd4805 /wd4309 $<$<NOT:$<CONFIG:Debug>>:/O2> $<$<NOT:$<CONFIG:Debug>>:/Oi> $<$<NOT:$<CONFIG:Debug>>:/Ot>)
else()
    target_compile_options(nestopia_core PRIVATE -Wno-unused-parameter -Wno-sign-compare -Wno-write-strings -Wno-reorder -Wno-switch -Wno-c++11-narrowing $<$<NOT:$<CONFIG:Debug>>:-O3> $<$<NOT:$<CONFIG:Debug>>:-fno-math-errno> $<$<NOT:$<CONFIG:Debug>>:-fno-trapping-math> $<$<NOT:$<CONFIG:Debug>>:-fomit-frame-pointer>)
endif()

# ------------------------------------------------------------------------------
# 4. rcheevos static library (RetroAchievements hashing + runtime)
# ------------------------------------------------------------------------------
file(GLOB_RECURSE RCHEEVOS_SRC
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/rcheevos/src/api/*.c"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/rcheevos/src/hash/*.c"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/rcheevos/src/runtime/*.c"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/rcheevos/src/util/*.c"
)
add_library(rcheevos STATIC ${RCHEEVOS_SRC})
target_include_directories(rcheevos
    PUBLIC "${CMAKE_CURRENT_SOURCE_DIR}/third_party/rcheevos/include"
    PRIVATE "${CMAKE_CURRENT_SOURCE_DIR}/third_party/rcheevos/src"
)
target_compile_definitions(rcheevos PRIVATE RC_HASH_NO_DISC RC_HASH_NO_ENCRYPTED)
if(MSVC)
    target_compile_options(rcheevos PRIVATE /wd4244 /wd4267 /wd4996 $<$<NOT:$<CONFIG:Debug>>:/O2> $<$<NOT:$<CONFIG:Debug>>:/Oi> $<$<NOT:$<CONFIG:Debug>>:/Ot>)
else()
    target_compile_options(rcheevos PRIVATE $<$<NOT:$<CONFIG:Debug>>:-O3> $<$<NOT:$<CONFIG:Debug>>:-fno-math-errno> $<$<NOT:$<CONFIG:Debug>>:-fno-trapping-math> $<$<NOT:$<CONFIG:Debug>>:-fomit-frame-pointer>)
endif()

# ------------------------------------------------------------------------------
# 5. Oboe & libadrenotools (Android only)
# ------------------------------------------------------------------------------
if(ANDROID)
    option(STORM_ENABLE_ADRENOTOOLS "Enable libadrenotools custom Vulkan driver loader on arm64-v8a" ON)
    add_subdirectory(third_party/oboe EXCLUDE_FROM_ALL)
    if(CMAKE_ANDROID_ARCH_ABI STREQUAL "arm64-v8a" AND STORM_ENABLE_ADRENOTOOLS)
        add_subdirectory(third_party/libadrenotools EXCLUDE_FROM_ALL)
    endif()
endif()

# ------------------------------------------------------------------------------
# 6. Unified storm_nes_core shared library
# ------------------------------------------------------------------------------
set(STORM_CORE_SRC
    src/storm_nes_core.cpp
    src/storm_nes_archive.cpp
    src/storm_nes_nsfe.cpp
    src/storm_nes_rom_info.cpp
    src/storm_nes_input.cpp
    src/storm_nes_video_audio.cpp
    src/storm_pc10_hint.cpp
    src/storm_compiler.cpp
    src/storm_color_lut.cpp
    src/storm_audio_dsp.cpp
    src/storm_rewind.cpp
    src/storm_patcher.cpp
    src/storm_cheats.cpp
    src/storm_upscaler.cpp
    src/storm_mem_search.cpp
    src/storm_ra_runtime.cpp
    src/storm_netplay_transport.cpp
)

if(ANDROID)
    list(APPEND STORM_CORE_SRC
        jni/storm_nes_jni.cpp
        jni/storm_nes_jni_video.cpp
        jni/storm_oboe_audio.cpp
        jni/storm_librashader.cpp
        jni/storm_slang_previewer.cpp
        jni/storm_gles3_renderer.cpp
        jni/storm_vk_swapchain.cpp
        jni/storm_vk_pipelines.cpp
        jni/storm_vk_postprocess.cpp
        jni/storm_vulkan_renderer.cpp
        jni/storm_adpf.cpp
        jni/storm_cpu_policy.cpp
    )
endif()

add_library(storm_nes_core SHARED ${STORM_CORE_SRC})
target_include_directories(storm_nes_core
    PUBLIC "${CMAKE_CURRENT_SOURCE_DIR}/include"
    PRIVATE
        "${CMAKE_CURRENT_SOURCE_DIR}/src"
        "${CMAKE_CURRENT_SOURCE_DIR}/jni"
        "${LIBRETRO_COMMON_DIR}/include"
        "${CMAKE_CURRENT_SOURCE_DIR}/third_party/rcheevos/include"
        "${CMAKE_CURRENT_SOURCE_DIR}/third_party/librashader"
)
target_compile_definitions(storm_nes_core PRIVATE STORM_NES_EXPORTS)
if(MSVC)
    target_compile_options(storm_nes_core PRIVATE $<$<NOT:$<CONFIG:Debug>>:/O2> $<$<NOT:$<CONFIG:Debug>>:/Oi> $<$<NOT:$<CONFIG:Debug>>:/Ot> $<$<NOT:$<CONFIG:Debug>>:/Oy>)
else()
    target_compile_options(storm_nes_core PRIVATE $<$<NOT:$<CONFIG:Debug>>:-O3> $<$<NOT:$<CONFIG:Debug>>:-fno-math-errno> $<$<NOT:$<CONFIG:Debug>>:-fno-trapping-math> $<$<NOT:$<CONFIG:Debug>>:-fomit-frame-pointer> $<$<NOT:$<CONFIG:Debug>>:-funroll-loops> $<$<NOT:$<CONFIG:Debug>>:-fno-semantic-interposition>)
    if(CMAKE_CXX_COMPILER_ID MATCHES "Clang")
        target_compile_options(storm_nes_core PRIVATE $<$<NOT:$<CONFIG:Debug>>:-fvectorize> $<$<NOT:$<CONFIG:Debug>>:-fslp-vectorize>)
    endif()
endif()

if(ANDROID)
    if(CMAKE_ANDROID_ARCH_ABI STREQUAL "arm64-v8a")
        foreach(_t storm_libretro_common fceumm_core nestopia_core rcheevos storm_nes_core)
            target_compile_options(${_t} PRIVATE $<$<NOT:$<CONFIG:Debug>>:-march=armv8-a> $<$<NOT:$<CONFIG:Debug>>:-mtune=cortex-a76>)
        endforeach()
    elseif(CMAKE_ANDROID_ARCH_ABI STREQUAL "armeabi-v7a")
        foreach(_t storm_libretro_common fceumm_core nestopia_core rcheevos storm_nes_core)
            target_compile_definitions(${_t} PRIVATE _FILE_OFFSET_BITS=64)
        endforeach()
    endif()
endif()

target_link_libraries(storm_nes_core PRIVATE fceumm_core nestopia_core storm_libretro_common rcheevos)

if(ANDROID)
    target_link_libraries(storm_nes_core PRIVATE oboe GLESv3 EGL android log z dl)
    target_link_options(storm_nes_core PRIVATE "-Wl,-z,max-page-size=16384" $<$<NOT:$<CONFIG:Debug>>:-Wl,-Bsymbolic-functions>)
    if(CMAKE_ANDROID_ARCH_ABI STREQUAL "arm64-v8a" AND STORM_ENABLE_ADRENOTOOLS)
        target_link_libraries(storm_nes_core PRIVATE adrenotools)
        target_compile_definitions(storm_nes_core PRIVATE STORM_HAS_ADRENOTOOLS=1 STORM_ENABLE_ADRENOTOOLS=1)
    endif()
elseif(WIN32)
    target_link_libraries(storm_nes_core PRIVATE ws2_32 shlwapi)
    set_target_properties(storm_nes_core PROPERTIES PREFIX "" OUTPUT_NAME "storm_nes_core")
endif()

# ------------------------------------------------------------------------------
# 7. Native smoke test executable (Desktop)
# ------------------------------------------------------------------------------

if(MSVC AND CMAKE_SIZEOF_VOID_P EQUAL 8 AND NOT CMAKE_SYSTEM_PROCESSOR MATCHES "ARM64|aarch64")
    set_source_files_properties("src/storm_compiler.cpp" "src/storm_upscaler.cpp" PROPERTIES COMPILE_OPTIONS "/arch:AVX2")
endif()

if(NOT ANDROID AND STORM_NES_BUILD_TESTS)
    add_executable(core_smoke_test tests/core_smoke_test.cpp)
    target_include_directories(core_smoke_test PRIVATE "${CMAKE_CURRENT_SOURCE_DIR}/include" "${CMAKE_CURRENT_SOURCE_DIR}/src")
    target_link_libraries(core_smoke_test PRIVATE storm_nes_core)
endif()
