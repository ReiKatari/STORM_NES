#ifdef ANDROID

#include <GLES3/gl3.h>
#include <android/log.h>
#include "storm_nes_core.h"
#include "storm_internal.hpp"
#include "storm_postprocess.hpp"
#include "storm_gles3_shaders.hpp"
#include <algorithm>
#include <cmath>
#include <cstdint>
#include <cstring>
#include <mutex>
#include <string>

namespace storm {

extern bool librashader_apply_gl(GLuint src_tex, uint32_t src_w, uint32_t src_h,
                                 int vp_x, int vp_y, uint32_t vp_w, uint32_t vp_h, int rotation_deg,
                                 float target_fps, GLuint out_fbo);
extern void librashader_reset_gl();

static std::mutex g_gles_ver_mu;
static std::string g_gles_version_str;
static std::string g_gles_cache_dir;

void gles_set_cache_dir(const std::string& cache_dir) {
    std::lock_guard<std::mutex> lock(g_gles_ver_mu);
    g_gles_cache_dir = cache_dir;
}

std::string gles_get_version_string() {
    std::lock_guard<std::mutex> lock(g_gles_ver_mu);
    return g_gles_version_str;
}

static std::string get_cache_dir_copy() {
    std::lock_guard<std::mutex> lock(g_gles_ver_mu);
    return g_gles_cache_dir;
}

static float halton_seq(int index, int base) {
    float f = 1.0f;
    float r = 0.0f;
    int i = index;
    while (i > 0) {
        f /= static_cast<float>(base);
        r += f * static_cast<float>(i % base);
        i /= base;
    }
    return r;
}

static void parse_gles_version(const char* ver, int& out_major, int& out_minor) {
    out_major = 2;
    out_minor = 0;
    if (!ver) return;
    for (const char* p = ver; *p; ++p) {
        if (*p >= '0' && *p <= '9' && p[1] == '.' && p[2] >= '0' && p[2] <= '9') {
            out_major = *p - '0';
            out_minor = p[2] - '0';
            return;
        }
    }
}

class Gles3Renderer {
public:
    bool init(const std::string& shader_source) {
        destroy();

        const char* gl_ver_cstr = reinterpret_cast<const char*>(glGetString(GL_VERSION));
        if (gl_ver_cstr) {
            std::lock_guard<std::mutex> lock(g_gles_ver_mu);
            g_gles_version_str = gl_ver_cstr;
        }
        parse_gles_version(gl_ver_cstr, gl_major_, gl_minor_);
        is_gles3_ = (gl_major_ >= 3);

        const std::string cache_dir = get_cache_dir_copy();
        const uint32_t settings_flags = is_gles3_ ? 1u : 0u;
        if (!is_gles3_) {
            prog_ = gles_link_program(
                kGles2VertexShader, kGles2FragmentShader, cache_dir,
                false, gl_major_, gl_minor_, settings_flags);
        } else {
            std::string body = shader_source.empty()
                ? std::string(kFallbackShader)
                : gles_strip_version_directive(shader_source);

            std::string vs_src = "#version 300 es\n#define STORM_VERTEX_SHADER\n" + body;
            std::string fs_src = "#version 300 es\n#define STORM_FRAGMENT_SHADER\n" + body;

            prog_ = gles_link_program(
                vs_src.c_str(), fs_src.c_str(), cache_dir,
                true, gl_major_, gl_minor_, settings_flags);
            if (!prog_ && !shader_source.empty()) {
                std::string fb(kFallbackShader);
                prog_ = gles_link_program(
                    ("#version 300 es\n#define STORM_VERTEX_SHADER\n" + fb).c_str(),
                    ("#version 300 es\n#define STORM_FRAGMENT_SHADER\n" + fb).c_str(),
                    cache_dir, true, gl_major_, gl_minor_, settings_flags);
            }
        }
        if (!prog_) {
            return false;
        }

        glGenTextures(2, tex_);
        for (int i = 0; i < 2; ++i) {
            glBindTexture(GL_TEXTURE_2D, tex_[i]);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_NEAREST);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_NEAREST);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
        }

        static constexpr float quad_flipped[16] = {
            -1.0f, -1.0f, 0.0f, 1.0f,
             1.0f, -1.0f, 1.0f, 1.0f,
            -1.0f,  1.0f, 0.0f, 0.0f,
             1.0f,  1.0f, 1.0f, 0.0f,
        };
        static constexpr float quad_unflipped[16] = {
            -1.0f, -1.0f, 0.0f, 0.0f,
             1.0f, -1.0f, 1.0f, 0.0f,
            -1.0f,  1.0f, 0.0f, 1.0f,
             1.0f,  1.0f, 1.0f, 1.0f,
        };
        create_quad(vao_, vbo_, quad_flipped, sizeof(quad_flipped), is_gles3_);
        if (is_gles3_) {
            create_quad(vao_fbo_, vbo_fbo_, quad_unflipped, sizeof(quad_unflipped), true);
            glBindVertexArray(0);
        }

        main_u_.tex = glGetUniformLocation(prog_, "u_tex");
        main_u_.prev_tex = glGetUniformLocation(prog_, "u_prev_tex");
        main_u_.lcd_size = glGetUniformLocation(prog_, "u_emu_lcd_size");
        main_u_.render_size = glGetUniformLocation(prog_, "u_render_size");
        main_u_.display_mode = glGetUniformLocation(prog_, "u_display_mode");
        main_u_.grayscale = glGetUniformLocation(prog_, "u_lcd_is_grayscale");
        main_u_.integer = glGetUniformLocation(prog_, "u_integer_scaling");
        main_u_.cc_strength = glGetUniformLocation(prog_, "u_color_correction_strength");
        main_u_.red = glGetUniformLocation(prog_, "u_red_color");
        main_u_.green = glGetUniformLocation(prog_, "u_green_color");
        main_u_.blue = glGetUniformLocation(prog_, "u_blue_color");
        main_u_.gamma = glGetUniformLocation(prog_, "u_input_gamma");
        main_u_.contrast = glGetUniformLocation(prog_, "u_contrast");
        main_u_.brightness = glGetUniformLocation(prog_, "u_brightness");
        main_u_.ghosting = glGetUniformLocation(prog_, "u_ghosting");

        has_cur_ = false;
        has_prev_ = false;
        history_valid_ = false;
        last_uploaded_seq_ = 0;
        fsr3_frame_idx_ = 0;
        return true;
    }

    void resize(int surface_w, int surface_h) {
        if (surface_w <= 0 || surface_h <= 0) return;
        surface_w_ = surface_w;
        surface_h_ = surface_h;
    }

    void render(const uint32_t* rgba, int w, int h,
                int vp_x, int vp_y, int vp_w, int vp_h,
                int display_mode, float ghosting, float cc_strength,
                bool is_grayscale, bool integer_scaling,
                int cc_mode = 0, float target_fps = 60.0988f) {
        if (!prog_ || surface_w_ <= 0 || surface_h_ <= 0) return;

        glBindFramebuffer(GL_FRAMEBUFFER, 0);
        glDisable(GL_SCISSOR_TEST);
        glDisable(GL_BLEND);
        glDisable(GL_DEPTH_TEST);
        glDisable(GL_CULL_FACE);
        glViewport(0, 0, surface_w_, surface_h_);
        glClearColor(0.0f, 0.0f, 0.0f, 1.0f);
        glClear(GL_COLOR_BUFFER_BIT);

        if (!rgba || w <= 0 || h <= 0 || vp_w <= 0 || vp_h <= 0) return;

        if (w != last_w_ || h != last_h_) {
            has_cur_ = false;
            has_prev_ = false;
            history_valid_ = false;
            last_uploaded_seq_ = 0;
            fsr3_frame_idx_ = 0;
            last_w_ = w;
            last_h_ = h;
        }

        const PostProcessParams post = get_post_process_params();
        const bool fg_midpoint = is_gles3_ &&
                                 post.frame_gen_enabled &&
                                 post.frame_gen_alpha > 0.01f &&
                                 post.frame_gen_alpha < 0.99f;

        const uint64_t cur_seq = pp_get_frame_seq();
        const bool need_upload = !has_cur_ || !has_prev_ || (last_uploaded_seq_ != cur_seq) ||
                                 (tex_w_[cur_tex_] != w) || (tex_h_[cur_tex_] != h);
        if (need_upload) {
            if (has_cur_) cur_tex_ ^= 1;
            int prev_idx = cur_tex_ ^ 1;
            upload_slot(cur_tex_, rgba, w, h, is_gles3_);
            has_cur_ = true;
            last_uploaded_seq_ = cur_seq;
            if (is_gles3_ && (!has_prev_ || tex_w_[prev_idx] != w || tex_h_[prev_idx] != h)) {
                upload_slot(prev_idx, rgba, w, h, false);
                has_prev_ = true;
            } else if (!is_gles3_) {
                has_prev_ = true;
            }
        }

        int prev = cur_tex_ ^ 1;
        GLuint input_tex = tex_[cur_tex_];

        const ColorCorrectionProfile& cc_prof = get_color_correction_profile(cc_mode);
        const float eff_cc_strength = (cc_mode == STORM_COLOR_CORRECTION_DISABLED) ? 0.0f : std::clamp(cc_strength, 0.0f, 1.0f);

        if (!is_gles3_) {
            const GLenum gles2_filter = (display_mode == STORM_VIDEO_FILTER_BILINEAR ||
                                         display_mode == STORM_VIDEO_FILTER_CRT_SCANLINES ||
                                         display_mode == STORM_VIDEO_FILTER_SHARP_BILINEAR)
                ? GL_LINEAR : GL_NEAREST;
            glBindTexture(GL_TEXTURE_2D, input_tex);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, gles2_filter);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, gles2_filter);

            glBindFramebuffer(GL_FRAMEBUFFER, 0);
            glViewport(vp_x, vp_y, vp_w, vp_h);
            glUseProgram(prog_);
            if (main_u_.tex >= 0) bind_tex(0, input_tex, main_u_.tex);
            if (main_u_.lcd_size >= 0) glUniform2f(main_u_.lcd_size, static_cast<float>(w), static_cast<float>(h));
            if (main_u_.render_size >= 0) glUniform2f(main_u_.render_size, static_cast<float>(vp_w), static_cast<float>(vp_h));
            if (main_u_.display_mode >= 0) glUniform1i(main_u_.display_mode, display_mode);
            if (main_u_.grayscale >= 0) glUniform1f(main_u_.grayscale, is_grayscale ? 1.0f : 0.0f);
            if (main_u_.cc_strength >= 0) glUniform1f(main_u_.cc_strength, eff_cc_strength);
            if (main_u_.red >= 0) glUniform3f(main_u_.red, cc_prof.matrix[0], cc_prof.matrix[3], cc_prof.matrix[6]);
            if (main_u_.green >= 0) glUniform3f(main_u_.green, cc_prof.matrix[1], cc_prof.matrix[4], cc_prof.matrix[7]);
            if (main_u_.blue >= 0) glUniform3f(main_u_.blue, cc_prof.matrix[2], cc_prof.matrix[5], cc_prof.matrix[8]);
            if (main_u_.gamma >= 0) glUniform1f(main_u_.gamma, cc_prof.gamma);
            if (main_u_.contrast >= 0) glUniform1f(main_u_.contrast, cc_prof.contrast);
            if (main_u_.brightness >= 0) glUniform1f(main_u_.brightness, cc_prof.brightness);
            draw_quad(vao_, vbo_, false);
            return;
        }

        if (fg_midpoint && ensure_fg_prog() && ensure_fg_fbo(w, h)) {
            glBindFramebuffer(GL_FRAMEBUFFER, fbo_fg_);
            glViewport(0, 0, w, h);
            glUseProgram(prog_fg_);
            bind_tex(0, tex_[prev], fg_u_.prev);
            bind_tex(1, tex_[cur_tex_], fg_u_.cur);
            if (fg_u_.texel >= 0) glUniform2f(fg_u_.texel, 1.0f / static_cast<float>(w), 1.0f / static_cast<float>(h));
            if (fg_u_.alpha >= 0) glUniform1f(fg_u_.alpha, post.frame_gen_alpha);
            draw_quad(vao_fbo_, vbo_fbo_, true);
            glBindFramebuffer(GL_FRAMEBUFFER, 0);
            input_tex = tex_fg_;
        }

        const bool use_depth = (post.depth_3d_mode != 0) && ensure_depth3d_prog() && ensure_depth_fbo(vp_w, vp_h);
        const GLuint out_fbo = use_depth ? fbo_depth_ : 0;
        const int out_x = use_depth ? 0 : vp_x;
        const int out_y = use_depth ? 0 : vp_y;

        if (librashader_apply_gl(input_tex, static_cast<uint32_t>(w), static_cast<uint32_t>(h),
                                 out_x, out_y, static_cast<uint32_t>(vp_w), static_cast<uint32_t>(vp_h),
                                 rotation_deg_, target_fps, out_fbo)) {
            if (use_depth) draw_depth3d_to_screen(vp_x, vp_y, vp_w, vp_h, post);
            return;
        }

        int eff_fsr = post.fsr_mode;
        if (eff_fsr == 0) {
            if (display_mode == STORM_VIDEO_FILTER_FSR1) eff_fsr = 1;
            else if (display_mode == STORM_VIDEO_FILTER_FSR3) eff_fsr = 2;
        }

        if (eff_fsr == 1 || eff_fsr == 2) {
            float q_scale = fsr_quality_scale(post.fsr_quality);
            int st_w = std::max(1, std::clamp(static_cast<int>(std::lround(static_cast<float>(vp_w) * q_scale)),
                                              std::min(w, vp_w), std::max(w, vp_w)));
            int st_h = std::max(1, std::clamp(static_cast<int>(std::lround(static_cast<float>(vp_h) * q_scale)),
                                              std::min(h, vp_h), std::max(h, vp_h)));
            float sharp = std::clamp(post.rcas_sharpness + fsr_quality_sharpness_bias(post.fsr_quality), 0.0f, 1.0f);

            if (eff_fsr == 1 && ensure_fsr1_progs() && ensure_stage_fbos(st_w, st_h, false)) {
                glBindFramebuffer(GL_FRAMEBUFFER, fbo_stage1_);
                glViewport(0, 0, st_w, st_h);
                glUseProgram(prog_easu_);
                bind_tex(0, input_tex, easu_u_.tex);
                bind_tex(1, tex_[prev], easu_u_.prev);
                if (easu_u_.src_size >= 0) glUniform2f(easu_u_.src_size, static_cast<float>(w), static_cast<float>(h));
                if (easu_u_.inv_src >= 0) glUniform2f(easu_u_.inv_src, 1.0f / static_cast<float>(w), 1.0f / static_cast<float>(h));
                if (easu_u_.ghosting >= 0) glUniform1f(easu_u_.ghosting, std::clamp(ghosting, 0.0f, 1.0f));
                draw_quad(vao_fbo_, vbo_fbo_, true);

                draw_rcas_to_target(out_fbo, out_x, out_y, vp_w, vp_h, st_w, st_h, sharp, eff_cc_strength, cc_prof);
                if (use_depth) draw_depth3d_to_screen(vp_x, vp_y, vp_w, vp_h, post);
                return;
            }

            if (eff_fsr == 2 && ensure_fsr3_progs() && ensure_stage_fbos(st_w, st_h, true)) {
                float jx = (halton_seq((fsr3_frame_idx_ & 15) + 1, 2) - 0.5f) * 0.5f;
                float jy = (halton_seq((fsr3_frame_idx_ & 15) + 1, 3) - 0.5f) * 0.5f;

                glBindFramebuffer(GL_FRAMEBUFFER, fbo_stage1_);
                glViewport(0, 0, st_w, st_h);
                glUseProgram(prog_temporal_);
                bind_tex(0, input_tex, temp_u_.tex);
                bind_tex(1, tex_[prev], temp_u_.prev);
                bind_tex(2, tex_history_, temp_u_.history);
                if (temp_u_.src_size >= 0) glUniform2f(temp_u_.src_size, static_cast<float>(w), static_cast<float>(h));
                if (temp_u_.inv_src >= 0) glUniform2f(temp_u_.inv_src, 1.0f / static_cast<float>(w), 1.0f / static_cast<float>(h));
                if (temp_u_.inv_stage >= 0) glUniform2f(temp_u_.inv_stage, 1.0f / static_cast<float>(st_w), 1.0f / static_cast<float>(st_h));
                if (temp_u_.jitter >= 0) glUniform2f(temp_u_.jitter, jx, jy);
                if (temp_u_.reset >= 0) glUniform1f(temp_u_.reset, history_valid_ ? 0.0f : 1.0f);
                if (temp_u_.ghosting >= 0) glUniform1f(temp_u_.ghosting, std::clamp(ghosting, 0.0f, 1.0f));
                draw_quad(vao_fbo_, vbo_fbo_, true);

                draw_rcas_to_target(out_fbo, out_x, out_y, vp_w, vp_h, st_w, st_h, sharp, eff_cc_strength, cc_prof);
                if (use_depth) draw_depth3d_to_screen(vp_x, vp_y, vp_w, vp_h, post);

                std::swap(fbo_stage1_, fbo_history_);
                std::swap(tex_stage1_, tex_history_);
                history_valid_ = true;
                fsr3_frame_idx_ = (fsr3_frame_idx_ + 1) & 15;
                return;
            }
        }

        glBindFramebuffer(GL_FRAMEBUFFER, out_fbo);
        glViewport(out_x, out_y, vp_w, vp_h);
        glUseProgram(prog_);

        if (main_u_.tex >= 0) bind_tex(0, input_tex, main_u_.tex);
        if (main_u_.prev_tex >= 0) bind_tex(1, tex_[prev], main_u_.prev_tex);
        if (main_u_.lcd_size >= 0) glUniform2f(main_u_.lcd_size, static_cast<float>(w), static_cast<float>(h));
        if (main_u_.render_size >= 0) glUniform2f(main_u_.render_size, static_cast<float>(vp_w), static_cast<float>(vp_h));
        if (main_u_.display_mode >= 0) glUniform1i(main_u_.display_mode, display_mode);
        if (main_u_.grayscale >= 0) glUniform1f(main_u_.grayscale, is_grayscale ? 1.0f : 0.0f);
        if (main_u_.integer >= 0) glUniform1f(main_u_.integer, integer_scaling ? 1.0f : 0.0f);
        if (main_u_.ghosting >= 0) glUniform1f(main_u_.ghosting, std::clamp(ghosting, 0.0f, 1.0f));
        if (main_u_.cc_strength >= 0) glUniform1f(main_u_.cc_strength, eff_cc_strength);
        if (main_u_.red >= 0) glUniform3f(main_u_.red, cc_prof.matrix[0], cc_prof.matrix[3], cc_prof.matrix[6]);
        if (main_u_.green >= 0) glUniform3f(main_u_.green, cc_prof.matrix[1], cc_prof.matrix[4], cc_prof.matrix[7]);
        if (main_u_.blue >= 0) glUniform3f(main_u_.blue, cc_prof.matrix[2], cc_prof.matrix[5], cc_prof.matrix[8]);
        if (main_u_.gamma >= 0) glUniform1f(main_u_.gamma, cc_prof.gamma);
        if (main_u_.contrast >= 0) glUniform1f(main_u_.contrast, cc_prof.contrast);
        if (main_u_.brightness >= 0) glUniform1f(main_u_.brightness, cc_prof.brightness);

        draw_quad(vao_, vbo_, is_gles3_);
        if (use_depth) draw_depth3d_to_screen(vp_x, vp_y, vp_w, vp_h, post);
    }

    void set_rotation(int deg) {
        rotation_deg_ = ((deg % 360) + 360) % 360;
    }

    void destroy() {
        librashader_reset_gl();
        destroy_fbos();
        del_buf(vbo_fbo_); del_vao(vao_fbo_);
        if (pbo_[0] || pbo_[1]) { glDeleteBuffers(2, pbo_); pbo_[0] = pbo_[1] = 0; }
        pbo_bytes_ = 0; pbo_idx_ = 0;
        del_buf(vbo_); del_vao(vao_);
        if (tex_[0] || tex_[1]) { glDeleteTextures(2, tex_); tex_[0] = tex_[1] = 0; }
        del_prog(prog_fg_); del_prog(prog_easu_); del_prog(prog_temporal_);
        del_prog(prog_rcas_); del_prog(prog_depth3d_); del_prog(prog_);
        tried_fg_ = tried_rcas_ = tried_easu_ = tried_temporal_ = tried_depth3d_ = false;
        main_u_ = {}; fg_u_ = {}; easu_u_ = {}; temp_u_ = {}; rcas_u_ = {}; depth_u_ = {};
        has_cur_ = has_prev_ = history_valid_ = false;
        last_uploaded_seq_ = 0; fsr3_frame_idx_ = 0;
        last_w_ = last_h_ = 0;
        tex_w_[0] = tex_w_[1] = tex_h_[0] = tex_h_[1] = 0;
    }

private:
    struct MainUniforms {
        GLint tex = -1, prev_tex = -1, lcd_size = -1, render_size = -1, display_mode = -1;
        GLint grayscale = -1, integer = -1, cc_strength = -1;
        GLint red = -1, green = -1, blue = -1, gamma = -1, contrast = -1, brightness = -1, ghosting = -1;
    };
    struct FgUniforms { GLint prev = -1, cur = -1, texel = -1, alpha = -1; };
    struct EasuUniforms { GLint tex = -1, prev = -1, src_size = -1, inv_src = -1, ghosting = -1; };
    struct TempUniforms {
        GLint tex = -1, prev = -1, history = -1;
        GLint src_size = -1, inv_src = -1, inv_stage = -1, jitter = -1, reset = -1, ghosting = -1;
    };
    struct RcasUniforms {
        GLint tex = -1, inv_tex = -1, sharp = -1, cc = -1;
        GLint red = -1, green = -1, blue = -1, gamma = -1, contrast = -1, brightness = -1;
    };
    struct DepthUniforms { GLint tex = -1, inv_size = -1, mode = -1, strength = -1, tilt = -1; };

    static void del_prog(GLuint& p) { if (p) { glDeleteProgram(p); p = 0; } }
    static void del_buf(GLuint& b) { if (b) { glDeleteBuffers(1, &b); b = 0; } }
    static void del_vao(GLuint& v) { if (v) { glDeleteVertexArrays(1, &v); v = 0; } }
    static void del_fbo(GLuint& f) { if (f) { glDeleteFramebuffers(1, &f); f = 0; } }
    static void del_tex(GLuint& t) { if (t) { glDeleteTextures(1, &t); t = 0; } }

    static void create_quad(GLuint& vao, GLuint& vbo, const float* verts, size_t bytes, bool use_vao) {
        if (use_vao) {
            glGenVertexArrays(1, &vao);
            glBindVertexArray(vao);
        }
        glGenBuffers(1, &vbo);
        glBindBuffer(GL_ARRAY_BUFFER, vbo);
        glBufferData(GL_ARRAY_BUFFER, static_cast<GLsizeiptr>(bytes), verts, GL_STATIC_DRAW);
        if (use_vao) {
            glEnableVertexAttribArray(0);
            glVertexAttribPointer(0, 2, GL_FLOAT, GL_FALSE, 4 * sizeof(float), nullptr);
            glEnableVertexAttribArray(1);
            glVertexAttribPointer(1, 2, GL_FLOAT, GL_FALSE, 4 * sizeof(float), reinterpret_cast<void*>(2 * sizeof(float)));
        }
        glBindBuffer(GL_ARRAY_BUFFER, 0);
    }

    static void bind_tex(int unit, GLuint tex, GLint loc) {
        glActiveTexture(GL_TEXTURE0 + unit);
        glBindTexture(GL_TEXTURE_2D, tex);
        if (loc >= 0) glUniform1i(loc, unit);
    }

    static void draw_quad(GLuint vao, GLuint vbo, bool use_vao) {
        if (use_vao) {
            glBindVertexArray(vao);
        } else {
            glBindBuffer(GL_ARRAY_BUFFER, vbo);
            glEnableVertexAttribArray(0);
            glVertexAttribPointer(0, 2, GL_FLOAT, GL_FALSE, 4 * sizeof(float), nullptr);
            glEnableVertexAttribArray(1);
            glVertexAttribPointer(1, 2, GL_FLOAT, GL_FALSE, 4 * sizeof(float), reinterpret_cast<void*>(2 * sizeof(float)));
        }
        glDrawArrays(GL_TRIANGLE_STRIP, 0, 4);
        if (!use_vao) {
            glBindBuffer(GL_ARRAY_BUFFER, 0);
        }
    }

    void upload_slot(int idx, const uint32_t* rgba, int w, int h, bool allow_pbo) {
        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_2D, tex_[idx]);
        if (tex_w_[idx] != w || tex_h_[idx] != h) {
            const GLint internal_fmt = is_gles3_ ? GL_RGBA8 : GL_RGBA;
            glTexImage2D(GL_TEXTURE_2D, 0, internal_fmt, w, h, 0, GL_RGBA, GL_UNSIGNED_BYTE, rgba);
            tex_w_[idx] = w;
            tex_h_[idx] = h;
        } else if (allow_pbo && is_gles3_) {
            upload_texture_pbo(rgba, w, h);
        } else {
            glTexSubImage2D(GL_TEXTURE_2D, 0, 0, 0, w, h, GL_RGBA, GL_UNSIGNED_BYTE, rgba);
        }
    }

    void upload_texture_pbo(const uint32_t* rgba, int w, int h) {
        const size_t bytes = static_cast<size_t>(w) * static_cast<size_t>(h) * sizeof(uint32_t);
        if (!pbo_[0]) glGenBuffers(2, pbo_);
        if (pbo_[0] && pbo_[1] && bytes > 0) {
            if (pbo_bytes_ != bytes) {
                for (int i = 0; i < 2; ++i) {
                    glBindBuffer(GL_PIXEL_UNPACK_BUFFER, pbo_[i]);
                    glBufferData(GL_PIXEL_UNPACK_BUFFER, static_cast<GLsizeiptr>(bytes), nullptr, GL_STREAM_DRAW);
                }
                pbo_bytes_ = bytes;
            }
            pbo_idx_ ^= 1;
            glBindBuffer(GL_PIXEL_UNPACK_BUFFER, pbo_[pbo_idx_]);
            void* mapped = glMapBufferRange(GL_PIXEL_UNPACK_BUFFER, 0, static_cast<GLsizeiptr>(bytes),
                                            GL_MAP_WRITE_BIT | GL_MAP_INVALIDATE_BUFFER_BIT);
            if (mapped) {
                std::memcpy(mapped, rgba, bytes);
                glUnmapBuffer(GL_PIXEL_UNPACK_BUFFER);
                glTexSubImage2D(GL_TEXTURE_2D, 0, 0, 0, w, h, GL_RGBA, GL_UNSIGNED_BYTE, nullptr);
                glBindBuffer(GL_PIXEL_UNPACK_BUFFER, 0);
                return;
            }
            glBindBuffer(GL_PIXEL_UNPACK_BUFFER, 0);
        }
        glTexSubImage2D(GL_TEXTURE_2D, 0, 0, 0, w, h, GL_RGBA, GL_UNSIGNED_BYTE, rgba);
    }

    bool ensure_fg_prog() {
        if (prog_fg_) return true;
        if (tried_fg_) return false;
        tried_fg_ = true;
        prog_fg_ = gles_link_program(kPostVertexShader, kFrameGenFragmentShader, get_cache_dir_copy());
        if (prog_fg_) {
            fg_u_.prev = glGetUniformLocation(prog_fg_, "u_prev_tex");
            fg_u_.cur = glGetUniformLocation(prog_fg_, "u_cur_tex");
            fg_u_.texel = glGetUniformLocation(prog_fg_, "u_texel_size");
            fg_u_.alpha = glGetUniformLocation(prog_fg_, "u_alpha");
        }
        return prog_fg_ != 0;
    }

    bool ensure_rcas_prog() {
        if (prog_rcas_) return true;
        if (tried_rcas_) return false;
        tried_rcas_ = true;
        prog_rcas_ = gles_link_program(kPostVertexShader, kFsrRcasFragmentShader, get_cache_dir_copy());
        if (prog_rcas_) {
            rcas_u_.tex = glGetUniformLocation(prog_rcas_, "u_tex");
            rcas_u_.inv_tex = glGetUniformLocation(prog_rcas_, "u_inv_tex_size");
            rcas_u_.sharp = glGetUniformLocation(prog_rcas_, "u_sharpness");
            rcas_u_.cc = glGetUniformLocation(prog_rcas_, "u_color_correction_strength");
            rcas_u_.red = glGetUniformLocation(prog_rcas_, "u_red_color");
            rcas_u_.green = glGetUniformLocation(prog_rcas_, "u_green_color");
            rcas_u_.blue = glGetUniformLocation(prog_rcas_, "u_blue_color");
            rcas_u_.gamma = glGetUniformLocation(prog_rcas_, "u_input_gamma");
            rcas_u_.contrast = glGetUniformLocation(prog_rcas_, "u_contrast");
            rcas_u_.brightness = glGetUniformLocation(prog_rcas_, "u_brightness");
        }
        return prog_rcas_ != 0;
    }

    bool ensure_fsr1_progs() {
        if (!ensure_rcas_prog()) return false;
        if (prog_easu_) return true;
        if (tried_easu_) return false;
        tried_easu_ = true;
        prog_easu_ = gles_link_program(kPostVertexShader, kFsr1EasuFragmentShader, get_cache_dir_copy());
        if (prog_easu_) {
            easu_u_.tex = glGetUniformLocation(prog_easu_, "u_tex");
            easu_u_.prev = glGetUniformLocation(prog_easu_, "u_prev_tex");
            easu_u_.src_size = glGetUniformLocation(prog_easu_, "u_src_size");
            easu_u_.inv_src = glGetUniformLocation(prog_easu_, "u_inv_src_size");
            easu_u_.ghosting = glGetUniformLocation(prog_easu_, "u_ghosting");
        }
        return prog_easu_ != 0;
    }

    bool ensure_fsr3_progs() {
        if (!ensure_rcas_prog()) return false;
        if (prog_temporal_) return true;
        if (tried_temporal_) return false;
        tried_temporal_ = true;
        prog_temporal_ = gles_link_program(kPostVertexShader, kFsr3TemporalFragmentShader, get_cache_dir_copy());
        if (prog_temporal_) {
            temp_u_.tex = glGetUniformLocation(prog_temporal_, "u_tex");
            temp_u_.prev = glGetUniformLocation(prog_temporal_, "u_prev_tex");
            temp_u_.history = glGetUniformLocation(prog_temporal_, "u_history_tex");
            temp_u_.src_size = glGetUniformLocation(prog_temporal_, "u_src_size");
            temp_u_.inv_src = glGetUniformLocation(prog_temporal_, "u_inv_src_size");
            temp_u_.inv_stage = glGetUniformLocation(prog_temporal_, "u_inv_stage_size");
            temp_u_.jitter = glGetUniformLocation(prog_temporal_, "u_jitter");
            temp_u_.reset = glGetUniformLocation(prog_temporal_, "u_reset_history");
            temp_u_.ghosting = glGetUniformLocation(prog_temporal_, "u_ghosting");
        }
        return prog_temporal_ != 0;
    }

    bool ensure_depth3d_prog() {
        if (prog_depth3d_) return true;
        if (tried_depth3d_) return false;
        tried_depth3d_ = true;
        prog_depth3d_ = gles_link_program(kPostVertexShader, kDepth3dFragmentShader, get_cache_dir_copy());
        if (prog_depth3d_) {
            depth_u_.tex = glGetUniformLocation(prog_depth3d_, "u_tex");
            depth_u_.inv_size = glGetUniformLocation(prog_depth3d_, "u_inv_size");
            depth_u_.mode = glGetUniformLocation(prog_depth3d_, "u_depth_mode");
            depth_u_.strength = glGetUniformLocation(prog_depth3d_, "u_strength");
            depth_u_.tilt = glGetUniformLocation(prog_depth3d_, "u_tilt");
        }
        return prog_depth3d_ != 0;
    }

    bool ensure_depth_fbo(int w, int h) {
        if (w <= 0 || h <= 0) return false;
        if (fbo_depth_ && tex_depth_ && depth_w_ == w && depth_h_ == h) return true;
        if (!create_fbo_tex(fbo_depth_, tex_depth_, w, h, GL_LINEAR)) return false;
        depth_w_ = w; depth_h_ = h;
        return true;
    }

    void draw_depth3d_to_screen(int vp_x, int vp_y, int vp_w, int vp_h, const PostProcessParams& post) {
        glBindFramebuffer(GL_FRAMEBUFFER, 0);
        glViewport(vp_x, vp_y, vp_w, vp_h);
        glUseProgram(prog_depth3d_);
        bind_tex(0, tex_depth_, depth_u_.tex);
        if (depth_u_.inv_size >= 0) {
            glUniform2f(depth_u_.inv_size, 1.0f / static_cast<float>(std::max(1, depth_w_)),
                        1.0f / static_cast<float>(std::max(1, depth_h_)));
        }
        if (depth_u_.mode >= 0) glUniform1i(depth_u_.mode, post.depth_3d_mode);
        if (depth_u_.strength >= 0) glUniform1f(depth_u_.strength, post.depth_3d_strength);
        if (depth_u_.tilt >= 0) glUniform2f(depth_u_.tilt, post.depth_tilt_x, post.depth_tilt_y);
        draw_quad(vao_fbo_, vbo_fbo_, true);
    }

    static bool create_fbo_tex(GLuint& fbo, GLuint& tex, int w, int h, GLenum filter) {
        if (w <= 0 || h <= 0) return false;
        if (!fbo) glGenFramebuffers(1, &fbo);
        if (!tex) glGenTextures(1, &tex);
        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_2D, tex);
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, w, h, 0, GL_RGBA, GL_UNSIGNED_BYTE, nullptr);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, filter);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, filter);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
        glBindFramebuffer(GL_FRAMEBUFFER, fbo);
        glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, tex, 0);
        GLenum st = glCheckFramebufferStatus(GL_FRAMEBUFFER);
        glBindFramebuffer(GL_FRAMEBUFFER, 0);
        return st == GL_FRAMEBUFFER_COMPLETE;
    }

    bool ensure_fg_fbo(int w, int h) {
        if (fbo_fg_ && tex_fg_ && fg_w_ == w && fg_h_ == h) return true;
        if (!create_fbo_tex(fbo_fg_, tex_fg_, w, h, GL_NEAREST)) return false;
        fg_w_ = w; fg_h_ = h;
        return true;
    }

    bool ensure_stage_fbos(int w, int h, bool need_history) {
        if (stage_w_ != w || stage_h_ != h || !fbo_stage1_ || !tex_stage1_) {
            if (!create_fbo_tex(fbo_stage1_, tex_stage1_, w, h, GL_LINEAR)) return false;
            if (need_history && !create_fbo_tex(fbo_history_, tex_history_, w, h, GL_LINEAR)) return false;
            stage_w_ = w; stage_h_ = h;
            history_valid_ = false;
            return true;
        }
        if (need_history && (!fbo_history_ || !tex_history_)) {
            if (!create_fbo_tex(fbo_history_, tex_history_, w, h, GL_LINEAR)) return false;
            history_valid_ = false;
        }
        return true;
    }

    void draw_rcas_to_target(GLuint target_fbo, int vp_x, int vp_y, int vp_w, int vp_h,
                             int st_w, int st_h, float sharp, float cc_strength,
                             const ColorCorrectionProfile& cc_prof) {
        glBindFramebuffer(GL_FRAMEBUFFER, target_fbo);
        glViewport(vp_x, vp_y, vp_w, vp_h);
        glUseProgram(prog_rcas_);
        bind_tex(0, tex_stage1_, rcas_u_.tex);
        if (rcas_u_.inv_tex >= 0) glUniform2f(rcas_u_.inv_tex, 1.0f / static_cast<float>(st_w), 1.0f / static_cast<float>(st_h));
        if (rcas_u_.sharp >= 0) glUniform1f(rcas_u_.sharp, sharp);
        if (rcas_u_.cc >= 0) glUniform1f(rcas_u_.cc, std::clamp(cc_strength, 0.0f, 1.0f));
        if (rcas_u_.red >= 0) glUniform3f(rcas_u_.red, cc_prof.matrix[0], cc_prof.matrix[3], cc_prof.matrix[6]);
        if (rcas_u_.green >= 0) glUniform3f(rcas_u_.green, cc_prof.matrix[1], cc_prof.matrix[4], cc_prof.matrix[7]);
        if (rcas_u_.blue >= 0) glUniform3f(rcas_u_.blue, cc_prof.matrix[2], cc_prof.matrix[5], cc_prof.matrix[8]);
        if (rcas_u_.gamma >= 0) glUniform1f(rcas_u_.gamma, cc_prof.gamma);
        if (rcas_u_.contrast >= 0) glUniform1f(rcas_u_.contrast, cc_prof.contrast);
        if (rcas_u_.brightness >= 0) glUniform1f(rcas_u_.brightness, cc_prof.brightness);
        draw_quad(vao_, vbo_, is_gles3_);
    }

    void destroy_fbos() {
        del_fbo(fbo_fg_); del_tex(tex_fg_);
        del_fbo(fbo_stage1_); del_tex(tex_stage1_);
        del_fbo(fbo_history_); del_tex(tex_history_);
        del_fbo(fbo_depth_); del_tex(tex_depth_);
        fg_w_ = fg_h_ = stage_w_ = stage_h_ = depth_w_ = depth_h_ = 0;
    }

    int gl_major_ = 3, gl_minor_ = 0;
    bool is_gles3_ = true;
    GLuint prog_ = 0, prog_fg_ = 0, prog_easu_ = 0, prog_temporal_ = 0, prog_rcas_ = 0, prog_depth3d_ = 0;
    bool tried_fg_ = false, tried_rcas_ = false, tried_easu_ = false, tried_temporal_ = false, tried_depth3d_ = false;
    GLuint tex_[2] = {0, 0}, pbo_[2] = {0, 0};
    size_t pbo_bytes_ = 0;
    int pbo_idx_ = 0;
    GLuint vao_ = 0, vbo_ = 0, vao_fbo_ = 0, vbo_fbo_ = 0;
    GLuint fbo_fg_ = 0, tex_fg_ = 0, fbo_stage1_ = 0, tex_stage1_ = 0, fbo_history_ = 0, tex_history_ = 0, fbo_depth_ = 0, tex_depth_ = 0;
    int fg_w_ = 0, fg_h_ = 0, stage_w_ = 0, stage_h_ = 0, depth_w_ = 0, depth_h_ = 0;
    int cur_tex_ = 0, fsr3_frame_idx_ = 0, last_w_ = 0, last_h_ = 0;
    bool has_cur_ = false, has_prev_ = false, history_valid_ = false;
    uint64_t last_uploaded_seq_ = 0;
    int tex_w_[2] = {0, 0}, tex_h_[2] = {0, 0};
    int surface_w_ = 1, surface_h_ = 1, rotation_deg_ = 0;
    MainUniforms main_u_{};
    FgUniforms fg_u_{};
    EasuUniforms easu_u_{};
    TempUniforms temp_u_{};
    RcasUniforms rcas_u_{};
    DepthUniforms depth_u_{};
};

static Gles3Renderer g_gles3;

bool gles_init(const std::string& shader_source) { return g_gles3.init(shader_source); }
void gles_resize(int w, int h) { g_gles3.resize(w, h); }
void gles_set_rotation(int deg) { g_gles3.set_rotation(deg); }
void gles_render(const uint32_t* rgba, int w, int h, int vp_x, int vp_y, int vp_w, int vp_h,
                 int display_mode, float ghosting, float cc_strength, bool is_grayscale, bool integer_scaling,
                 int cc_mode = 0, float target_fps = 60.0988f) {
    g_gles3.render(rgba, w, h, vp_x, vp_y, vp_w, vp_h, display_mode, ghosting, cc_strength,
                   is_grayscale, integer_scaling, cc_mode, target_fps);
}
void gles_destroy() { g_gles3.destroy(); }

} // namespace storm

#endif // ANDROID
