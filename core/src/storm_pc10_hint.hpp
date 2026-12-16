#ifndef STORM_PC10_HINT_HPP
#define STORM_PC10_HINT_HPP

#include <cstddef>
#include <cstdint>
#include <string>
#include <vector>

namespace storm {

struct PlayChoiceHintState {
    static constexpr int kScreenW = 256;
    static constexpr int kScreenH = 240;
    static constexpr int kLinesPerPage = 14;
    static constexpr int kMaxLineChars = 30;
    static constexpr size_t kInstRomSize = 8192;

    bool active = false;
    bool has_inst_rom = false;
    std::string title;
    int time_seconds = 300;
    int credits = 1;
    int channel = 1;
    int page = 0;
    int frame_counter = 0;
    std::vector<std::vector<std::string>> pages;

    void reset_all();
    void reset_soft();
    void init_from_rom(const uint8_t* rom_data, size_t rom_size,
                       const char* title_hint, int detected_platform);
    void on_coin_insert();
    void on_channel_select();
    void on_enter();
    void on_reset_button();
    void tick_frame();

    int page_count() const;
    std::vector<std::string> current_lines() const;
    std::string to_json() const;
    bool render_argb8888(uint32_t* dst_argb, int dst_cap_px) const;
};

} // namespace storm

#endif // STORM_PC10_HINT_HPP
