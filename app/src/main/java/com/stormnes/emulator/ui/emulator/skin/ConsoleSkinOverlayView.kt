package com.stormnes.emulator.ui.emulator.skin

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlin.math.roundToInt
import androidx.compose.ui.unit.IntSize
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import com.stormnes.emulator.R
import com.stormnes.emulator.StormNesApplication
import com.stormnes.emulator.model.ConsoleSystem
import com.stormnes.emulator.model.ScreenRectConfig
import com.stormnes.emulator.ui.emulator.overlay.BezelCutoutSpec
import com.stormnes.emulator.ui.emulator.overlay.PlayfieldLayoutSolver

enum class NesSkinId(
    val key: String,
    val system: ConsoleSystem?,
    @StringRes val labelRes: Int,
) {
    NONE("none", null, R.string.skin_none),

    // ==================== 1. NINTENDO ENTERTAINMENT SYSTEM (10 models) ====================
    NES_FRONT_LOADER("nes_front_loader", ConsoleSystem.NES, R.string.skin_nes_front_loader),
    NES_TOP_LOADER("nes_top_loader", ConsoleSystem.NES, R.string.skin_nes_top_loader),
    NES_ACTION_SET("nes_action_set", ConsoleSystem.NES, R.string.skin_nes_action_set),
    NES_CHALLENGE_SET("nes_challenge_set", ConsoleSystem.NES, R.string.skin_nes_challenge_set),
    NES_GOLD_EDITION("nes_gold_edition", ConsoleSystem.NES, R.string.skin_nes_gold_edition),
    NES_TRANSPARENT_CRYSTAL("nes_transparent_crystal", ConsoleSystem.NES, R.string.skin_nes_transparent_crystal),
    NES_MATTE_BLACK("nes_matte_black", ConsoleSystem.NES, R.string.skin_nes_matte_black),
    NES_ZAPPER_ORANGE("nes_zapper_orange", ConsoleSystem.NES, R.string.skin_nes_zapper_orange),
    NES_STORM_AURORA("nes_storm_aurora", ConsoleSystem.NES, R.string.skin_nes_storm_aurora),
    NES_STORM_STYLE("nes_storm_style", ConsoleSystem.NES, R.string.skin_nes_storm_style),

    // ==================== 2. NINTENDO FAMILY COMPUTER (10 models) ====================
    FC_HVC001("fc_hvc001", ConsoleSystem.FAMICOM, R.string.skin_fc_hvc001),
    FC_AV_HVC101("fc_av_hvc101", ConsoleSystem.FAMICOM, R.string.skin_fc_av_hvc101),
    FC_TWIN_RED("fc_twin_red", ConsoleSystem.FAMICOM, R.string.skin_fc_twin_red),
    FC_TWIN_BLACK("fc_twin_black", ConsoleSystem.FAMICOM, R.string.skin_fc_twin_black),
    FC_SHARP_C1("fc_sharp_c1", ConsoleSystem.FAMICOM, R.string.skin_fc_sharp_c1),
    FC_TITLER("fc_titler", ConsoleSystem.FAMICOM, R.string.skin_fc_titler),
    FC_GOLD_EDITION("fc_gold_edition", ConsoleSystem.FAMICOM, R.string.skin_fc_gold_edition),
    FC_TRANSPARENT_CRYSTAL("fc_transparent_crystal", ConsoleSystem.FAMICOM, R.string.skin_fc_transparent_crystal),
    FC_STORM_AURORA("fc_storm_aurora", ConsoleSystem.FAMICOM, R.string.skin_fc_storm_aurora),
    FC_STORM_STYLE("fc_storm_style", ConsoleSystem.FAMICOM, R.string.skin_fc_storm_style),

    // ==================== 3. FAMICOM DISK SYSTEM (10 models) ====================
    FDS_RED_TWIN("fds_red_twin", ConsoleSystem.FDS, R.string.skin_fds_red_twin),
    FDS_YELLOW_DISK("fds_yellow_disk", ConsoleSystem.FDS, R.string.skin_fds_yellow_disk),
    FDS_TWIN_AN500R("fds_twin_an500r", ConsoleSystem.FDS, R.string.skin_fds_twin_an500r),
    FDS_TWIN_AN500B("fds_twin_an500b", ConsoleSystem.FDS, R.string.skin_fds_twin_an500b),
    FDS_TWIN_AN505BK("fds_twin_an505bk", ConsoleSystem.FDS, R.string.skin_fds_twin_an505bk),
    FDS_DISK_WRITER("fds_disk_writer", ConsoleSystem.FDS, R.string.skin_fds_disk_writer),
    FDS_GOLD_EDITION("fds_gold_edition", ConsoleSystem.FDS, R.string.skin_fds_gold_edition),
    FDS_TRANSPARENT_CRYSTAL("fds_transparent_crystal", ConsoleSystem.FDS, R.string.skin_fds_transparent_crystal),
    FDS_STORM_AURORA("fds_storm_aurora", ConsoleSystem.FDS, R.string.skin_fds_storm_aurora),
    FDS_STORM_STYLE("fds_storm_style", ConsoleSystem.FDS, R.string.skin_fds_storm_style),

    // ==================== 4. STEEPLER DENDY (10 models) ====================
    DENDY_CLASSIC("dendy_classic", ConsoleSystem.DENDY, R.string.skin_dendy_classic),
    DENDY_JUNIOR("dendy_junior", ConsoleSystem.DENDY, R.string.skin_dendy_junior),
    DENDY_JUNIOR_II("dendy_junior_ii", ConsoleSystem.DENDY, R.string.skin_dendy_junior_ii),
    DENDY_JUNIOR_IVP("dendy_junior_ivp", ConsoleSystem.DENDY, R.string.skin_dendy_junior_ivp),
    DENDY_SUBOR_PRO("dendy_subor_pro", ConsoleSystem.DENDY, R.string.skin_dendy_subor_pro),
    DENDY_ELEPHANT("dendy_elephant", ConsoleSystem.DENDY, R.string.skin_dendy_elephant),
    DENDY_GOLD_EDITION("dendy_gold_edition", ConsoleSystem.DENDY, R.string.skin_dendy_gold_edition),
    DENDY_TRANSPARENT_CRYSTAL("dendy_transparent_crystal", ConsoleSystem.DENDY, R.string.skin_dendy_transparent_crystal),
    DENDY_STORM_AURORA("dendy_storm_aurora", ConsoleSystem.DENDY, R.string.skin_dendy_storm_aurora),
    DENDY_STORM_STYLE("dendy_storm_style", ConsoleSystem.DENDY, R.string.skin_dendy_storm_style),

    // ==================== 5. NINTENDO VS. SYSTEM (10 models) ====================
    VS_RED_TENT("vs_red_tent", ConsoleSystem.VS_SYSTEM, R.string.skin_vs_red_tent),
    VS_UNISYSTEM("vs_unisystem", ConsoleSystem.VS_SYSTEM, R.string.skin_vs_unisystem),
    VS_DUALSYSTEM("vs_dualsystem", ConsoleSystem.VS_SYSTEM, R.string.skin_vs_dualsystem),
    VS_SKY_BLUE("vs_sky_blue", ConsoleSystem.VS_SYSTEM, R.string.skin_vs_sky_blue),
    VS_CRIMSON_ARCADE("vs_crimson_arcade", ConsoleSystem.VS_SYSTEM, R.string.skin_vs_crimson_arcade),
    VS_STEEL_CABINET("vs_steel_cabinet", ConsoleSystem.VS_SYSTEM, R.string.skin_vs_steel_cabinet),
    VS_GOLD_EDITION("vs_gold_edition", ConsoleSystem.VS_SYSTEM, R.string.skin_vs_gold_edition),
    VS_TRANSPARENT_CRYSTAL("vs_transparent_crystal", ConsoleSystem.VS_SYSTEM, R.string.skin_vs_transparent_crystal),
    VS_STORM_AURORA("vs_storm_aurora", ConsoleSystem.VS_SYSTEM, R.string.skin_vs_storm_aurora),
    VS_STORM_STYLE("vs_storm_style", ConsoleSystem.VS_SYSTEM, R.string.skin_vs_storm_style),

    // ==================== 6. NINTENDO PLAYCHOICE-10 (10 models) ====================
    PC10_ARCADE_CAB("pc10_arcade_cab", ConsoleSystem.PLAYCHOICE10, R.string.skin_pc10_arcade_cab),
    PC10_DUAL_MONITOR("pc10_dual_monitor", ConsoleSystem.PLAYCHOICE10, R.string.skin_pc10_dual_monitor),
    PC10_COUNTERTOP("pc10_countertop", ConsoleSystem.PLAYCHOICE10, R.string.skin_pc10_countertop),
    PC10_WOODGRAIN("pc10_woodgrain", ConsoleSystem.PLAYCHOICE10, R.string.skin_pc10_woodgrain),
    PC10_MIDNIGHT_BLUE("pc10_midnight_blue", ConsoleSystem.PLAYCHOICE10, R.string.skin_pc10_midnight_blue),
    PC10_SILVER_STEEL("pc10_silver_steel", ConsoleSystem.PLAYCHOICE10, R.string.skin_pc10_silver_steel),
    PC10_GOLD_EDITION("pc10_gold_edition", ConsoleSystem.PLAYCHOICE10, R.string.skin_pc10_gold_edition),
    PC10_TRANSPARENT_CRYSTAL("pc10_transparent_crystal", ConsoleSystem.PLAYCHOICE10, R.string.skin_pc10_transparent_crystal),
    PC10_STORM_AURORA("pc10_storm_aurora", ConsoleSystem.PLAYCHOICE10, R.string.skin_pc10_storm_aurora),
    PC10_STORM_STYLE("pc10_storm_style", ConsoleSystem.PLAYCHOICE10, R.string.skin_pc10_storm_style),

    // ==================== 7. NESMAKER (10 models) ====================
    NESMAKER_DEVKIT("nesmaker_devkit", ConsoleSystem.NESMAKER, R.string.skin_nesmaker_devkit),
    NESMAKER_KAZZO_BLUE("nesmaker_kazzo_blue", ConsoleSystem.NESMAKER, R.string.skin_nesmaker_kazzo_blue),
    NESMAKER_PIXEL_GREEN("nesmaker_pixel_green", ConsoleSystem.NESMAKER, R.string.skin_nesmaker_pixel_green),
    NESMAKER_SYNTH_PURPLE("nesmaker_synth_purple", ConsoleSystem.NESMAKER, R.string.skin_nesmaker_synth_purple),
    NESMAKER_INDIE_ORANGE("nesmaker_indie_orange", ConsoleSystem.NESMAKER, R.string.skin_nesmaker_indie_orange),
    NESMAKER_CARBON_PRO("nesmaker_carbon_pro", ConsoleSystem.NESMAKER, R.string.skin_nesmaker_carbon_pro),
    NESMAKER_GOLD_EDITION("nesmaker_gold_edition", ConsoleSystem.NESMAKER, R.string.skin_nesmaker_gold_edition),
    NESMAKER_TRANSPARENT_CRYSTAL("nesmaker_transparent_crystal", ConsoleSystem.NESMAKER, R.string.skin_nesmaker_transparent_crystal),
    NESMAKER_STORM_AURORA("nesmaker_storm_aurora", ConsoleSystem.NESMAKER, R.string.skin_nesmaker_storm_aurora),
    NESMAKER_STORM_STYLE("nesmaker_storm_style", ConsoleSystem.NESMAKER, R.string.skin_nesmaker_storm_style);

    fun localizedLabel(@Suppress("UNUSED_PARAMETER") context: Context): String =
        StormNesApplication.appString(labelRes)

    @Composable
    fun localizedLabel(): String = stringResource(labelRes)

    companion object {
        fun forSystem(system: ConsoleSystem): List<NesSkinId> =
            entries.filter { it.system == system } + listOf(NONE)

        fun fromKey(key: String?, system: ConsoleSystem): NesSkinId {
            val found = entries.firstOrNull { it.key.equals(key, ignoreCase = true) }
            if (found == NONE) return NONE
            if (found != null && found.system == system) return found
            return entries.first { it.system == system }
        }
    }
}

private enum class HardwareShellForm {
    NES_CONSOLE,
    FAMICOM,
    FDS_DISK,
    DENDY,
    ARCADE_CAB,
    DEVKIT,
    AURORA,
}

private data class SkinColors(
    val bodyTop: Color,
    val bodyBottom: Color,
    val bezelOuter: Color,
    val bezelInner: Color,
    val accent: Color,
    val secondaryTrim: Color,
    val powerLed: Color,
    val form: HardwareShellForm,
    val translucent: Boolean = false,
    val metallic: Boolean = false,
)

private fun resolvePalette(id: NesSkinId): SkinColors = when (id) {
    // 1. NES
    NesSkinId.NES_FRONT_LOADER -> SkinColors(Color(0xFFD5D4CE), Color(0xFF9EA0A6), Color(0xFF2B2D35), Color(0xFF16181F), Color(0xFFE11D48), Color(0xFF3A3D48), Color(0xFFFF2442), HardwareShellForm.NES_CONSOLE, false, false)
    NesSkinId.NES_TOP_LOADER -> SkinColors(Color(0xFFDCDAD4), Color(0xFFA9ABB2), Color(0xFF474B57), Color(0xFF1D2029), Color(0xFFDC2626), Color(0xFF64748B), Color(0xFFEF4444), HardwareShellForm.NES_CONSOLE, false, false)
    NesSkinId.NES_ACTION_SET -> SkinColors(Color(0xFFCFCED4), Color(0xFF8C8E98), Color(0xFF262933), Color(0xFF12141A), Color(0xFFF97316), Color(0xFFE11D48), Color(0xFFFF3B30), HardwareShellForm.NES_CONSOLE, false, false)
    NesSkinId.NES_CHALLENGE_SET -> SkinColors(Color(0xFFC4C5CC), Color(0xFF7B7D88), Color(0xFF1E222B), Color(0xFF101218), Color(0xFF38BDF8), Color(0xFFE11D48), Color(0xFFFF2442), HardwareShellForm.NES_CONSOLE, false, false)
    NesSkinId.NES_GOLD_EDITION -> SkinColors(Color(0xFFF6D365), Color(0xFFB48119), Color(0xFFD97706), Color(0xFF231D0F), Color(0xFFFEF08A), Color(0xFFB45309), Color(0xFF22C55E), HardwareShellForm.NES_CONSOLE, false, true)
    NesSkinId.NES_TRANSPARENT_CRYSTAL -> SkinColors(Color(0xFF93C5FD), Color(0xFF3B82F6), Color(0xFF60A5FA), Color(0xFF0F172A), Color(0xFFBAE6FD), Color(0xFF1D4ED8), Color(0xFF38BDF8), HardwareShellForm.NES_CONSOLE, true, false)
    NesSkinId.NES_MATTE_BLACK -> SkinColors(Color(0xFF23262F), Color(0xFF101218), Color(0xFF3E4352), Color(0xFF0E1015), Color(0xFFEF4444), Color(0xFF334155), Color(0xFFEF4444), HardwareShellForm.NES_CONSOLE, false, false)
    NesSkinId.NES_ZAPPER_ORANGE -> SkinColors(Color(0xFFFB923C), Color(0xFFC2410C), Color(0xFF334155), Color(0xFF141820), Color(0xFFFDBA74), Color(0xFF7C2D12), Color(0xFFEF4444), HardwareShellForm.NES_CONSOLE, false, false)
    NesSkinId.NES_STORM_AURORA -> SkinColors(Color(0xFF0E1526), Color(0xFF050810), Color(0xFF00E5FF), Color(0xFF070A12), Color(0xFF00E5FF), Color(0xFF22C55E), Color(0xFF00E5FF), HardwareShellForm.AURORA, false, false)
    NesSkinId.NES_STORM_STYLE -> SkinColors(Color(0xFF18102C), Color(0xFF090612), Color(0xFFA855F7), Color(0xFF0B0714), Color(0xFFEC4899), Color(0xFF38BDF8), Color(0xFFEC4899), HardwareShellForm.AURORA, false, false)

    // 2. FAMICOM
    NesSkinId.FC_HVC001 -> SkinColors(Color(0xFFF8F4EB), Color(0xFFD6CEC0), Color(0xFF991B1B), Color(0xFF2B1014), Color(0xFFDC2626), Color(0xFFD4AF37), Color(0xFFEF4444), HardwareShellForm.FAMICOM, false, false)
    NesSkinId.FC_AV_HVC101 -> SkinColors(Color(0xFFD9D8D2), Color(0xFF9E9EA6), Color(0xFF475569), Color(0xFF1A1C23), Color(0xFF94A3B8), Color(0xFF334155), Color(0xFFEF4444), HardwareShellForm.FAMICOM, false, false)
    NesSkinId.FC_TWIN_RED -> SkinColors(Color(0xFFDC2626), Color(0xFF7F1D1D), Color(0xFF1E293B), Color(0xFF111318), Color(0xFFFCA5A5), Color(0xFF450A0A), Color(0xFF22C55E), HardwareShellForm.FAMICOM, false, false)
    NesSkinId.FC_TWIN_BLACK -> SkinColors(Color(0xFF1F242D), Color(0xFF0E1015), Color(0xFF334155), Color(0xFF0B0D12), Color(0xFF10B981), Color(0xFFEF4444), Color(0xFF10B981), HardwareShellForm.FAMICOM, false, false)
    NesSkinId.FC_SHARP_C1 -> SkinColors(Color(0xFF991B1B), Color(0xFF450A0A), Color(0xFF334155), Color(0xFF11141B), Color(0xFFF87171), Color(0xFF1E293B), Color(0xFFEF4444), HardwareShellForm.FAMICOM, false, false)
    NesSkinId.FC_TITLER -> SkinColors(Color(0xFF2B303A), Color(0xFF141820), Color(0xFF64748B), Color(0xFF111318), Color(0xFF38BDF8), Color(0xFF475569), Color(0xFF38BDF8), HardwareShellForm.FAMICOM, false, true)
    NesSkinId.FC_GOLD_EDITION -> SkinColors(Color(0xFFFDE047), Color(0xFFB45309), Color(0xFF92400E), Color(0xFF241606), Color(0xFFFEF08A), Color(0xFFDC2626), Color(0xFFEF4444), HardwareShellForm.FAMICOM, false, true)
    NesSkinId.FC_TRANSPARENT_CRYSTAL -> SkinColors(Color(0xFFFCA5A5), Color(0xFFDC2626), Color(0xFFF87171), Color(0xFF1B0C10), Color(0xFFFECACA), Color(0xFF991B1B), Color(0xFFFB7185), HardwareShellForm.FAMICOM, true, false)
    NesSkinId.FC_STORM_AURORA -> SkinColors(Color(0xFF1E1024), Color(0xFF0A050E), Color(0xFFF43F5E), Color(0xFF0D0610), Color(0xFFF43F5E), Color(0xFFFACC15), Color(0xFFF43F5E), HardwareShellForm.AURORA, false, false)
    NesSkinId.FC_STORM_STYLE -> SkinColors(Color(0xFF280B18), Color(0xFF10040A), Color(0xFFFB7185), Color(0xFF12060B), Color(0xFFF43F5E), Color(0xFF38BDF8), Color(0xFFFB7185), HardwareShellForm.AURORA, false, false)

    // 3. FDS
    NesSkinId.FDS_RED_TWIN -> SkinColors(Color(0xFFB91C1C), Color(0xFF7F1D1D), Color(0xFFF5F0E6), Color(0xFF1B1014), Color(0xFFFACC15), Color(0xFFD97706), Color(0xFF22C55E), HardwareShellForm.FDS_DISK, false, false)
    NesSkinId.FDS_YELLOW_DISK -> SkinColors(Color(0xFFFACC15), Color(0xFFCA8A04), Color(0xFF991B1B), Color(0xFF1F160A), Color(0xFFEF4444), Color(0xFF854D0E), Color(0xFFEF4444), HardwareShellForm.FDS_DISK, false, false)
    NesSkinId.FDS_TWIN_AN500R -> SkinColors(Color(0xFFDC2626), Color(0xFF991B1B), Color(0xFF1E293B), Color(0xFF0F131A), Color(0xFFFCA5A5), Color(0xFF334155), Color(0xFF22C55E), HardwareShellForm.FDS_DISK, false, false)
    NesSkinId.FDS_TWIN_AN500B -> SkinColors(Color(0xFF262A34), Color(0xFF111319), Color(0xFF475569), Color(0xFF0C0E13), Color(0xFFE11D48), Color(0xFF334155), Color(0xFFEF4444), HardwareShellForm.FDS_DISK, false, false)
    NesSkinId.FDS_TWIN_AN505BK -> SkinColors(Color(0xFF181C24), Color(0xFF090B10), Color(0xFF10B981), Color(0xFF0A0D12), Color(0xFF34D399), Color(0xFF059669), Color(0xFF10B981), HardwareShellForm.FDS_DISK, false, false)
    NesSkinId.FDS_DISK_WRITER -> SkinColors(Color(0xFFE2E8F0), Color(0xFF94A3B8), Color(0xFFDC2626), Color(0xFF181A22), Color(0xFFEF4444), Color(0xFF475569), Color(0xFF22C55E), HardwareShellForm.FDS_DISK, false, true)
    NesSkinId.FDS_GOLD_EDITION -> SkinColors(Color(0xFFFCD34D), Color(0xFFB45309), Color(0xFF78350F), Color(0xFF1E1408), Color(0xFFFEF08A), Color(0xFF92400E), Color(0xFF22C55E), HardwareShellForm.FDS_DISK, false, true)
    NesSkinId.FDS_TRANSPARENT_CRYSTAL -> SkinColors(Color(0xFFFDE047), Color(0xFFD97706), Color(0xFFFACC15), Color(0xFF1C1406), Color(0xFFFEF08A), Color(0xFF92400E), Color(0xFFFACC15), HardwareShellForm.FDS_DISK, true, false)
    NesSkinId.FDS_STORM_AURORA -> SkinColors(Color(0xFF1F120A), Color(0xFF0B0603), Color(0xFFF59E0B), Color(0xFF100A05), Color(0xFFF59E0B), Color(0xFFEF4444), Color(0xFFF59E0B), HardwareShellForm.AURORA, false, false)
    NesSkinId.FDS_STORM_STYLE -> SkinColors(Color(0xFF250D14), Color(0xFF0F0508), Color(0xFFE11D48), Color(0xFF12060A), Color(0xFFFACC15), Color(0xFFE11D48), Color(0xFFFACC15), HardwareShellForm.AURORA, false, false)

    // 4. DENDY
    NesSkinId.DENDY_CLASSIC -> SkinColors(Color(0xFFDEDCD3), Color(0xFFB4B0A4), Color(0xFF475569), Color(0xFF1E222A), Color(0xFFDC2626), Color(0xFF2563EB), Color(0xFFFF2442), HardwareShellForm.DENDY, false, false)
    NesSkinId.DENDY_JUNIOR -> SkinColors(Color(0xFFECEAE2), Color(0xFFC2BEB2), Color(0xFF3B4252), Color(0xFF191D24), Color(0xFFEF4444), Color(0xFF475569), Color(0xFFEF4444), HardwareShellForm.DENDY, false, false)
    NesSkinId.DENDY_JUNIOR_II -> SkinColors(Color(0xFF272B36), Color(0xFF13161D), Color(0xFF64748B), Color(0xFF101218), Color(0xFFFACC15), Color(0xFFEF4444), Color(0xFF22C55E), HardwareShellForm.DENDY, false, false)
    NesSkinId.DENDY_JUNIOR_IVP -> SkinColors(Color(0xFF334155), Color(0xFF1E293B), Color(0xFF94A3B8), Color(0xFF0F172A), Color(0xFF38BDF8), Color(0xFF2563EB), Color(0xFF38BDF8), HardwareShellForm.DENDY, false, false)
    NesSkinId.DENDY_SUBOR_PRO -> SkinColors(Color(0xFFCBD5E1), Color(0xFF94A3B8), Color(0xFF1E293B), Color(0xFF0F172A), Color(0xFF2563EB), Color(0xFFDC2626), Color(0xFF22C55E), HardwareShellForm.DENDY, false, true)
    NesSkinId.DENDY_ELEPHANT -> SkinColors(Color(0xFF9CA3AF), Color(0xFF6B7280), Color(0xFF374151), Color(0xFF111827), Color(0xFFF59E0B), Color(0xFF4B5563), Color(0xFFEF4444), HardwareShellForm.DENDY, false, false)
    NesSkinId.DENDY_GOLD_EDITION -> SkinColors(Color(0xFFF6D365), Color(0xFFB48119), Color(0xFF92400E), Color(0xFF201809), Color(0xFFFEF08A), Color(0xFFD97706), Color(0xFF22C55E), HardwareShellForm.DENDY, false, true)
    NesSkinId.DENDY_TRANSPARENT_CRYSTAL -> SkinColors(Color(0xFF86EFAC), Color(0xFF16A34A), Color(0xFF4ADE80), Color(0xFF0D2114), Color(0xFFBBF7D0), Color(0xFF15803D), Color(0xFF4ADE80), HardwareShellForm.DENDY, true, false)
    NesSkinId.DENDY_STORM_AURORA -> SkinColors(Color(0xFF10192D), Color(0xFF060A14), Color(0xFF38BDF8), Color(0xFF080D18), Color(0xFF38BDF8), Color(0xFFEF4444), Color(0xFF38BDF8), HardwareShellForm.AURORA, false, false)
    NesSkinId.DENDY_STORM_STYLE -> SkinColors(Color(0xFF1E142B), Color(0xFF0B0712), Color(0xFFF97316), Color(0xFF100A16), Color(0xFFFACC15), Color(0xFFF97316), Color(0xFFFACC15), HardwareShellForm.AURORA, false, false)

    // 5. VS. SYSTEM
    NesSkinId.VS_RED_TENT -> SkinColors(Color(0xFFDC2626), Color(0xFF7F1D1D), Color(0xFF1E293B), Color(0xFF0F1318), Color(0xFFFACC15), Color(0xFF991B1B), Color(0xFFFACC15), HardwareShellForm.ARCADE_CAB, false, false)
    NesSkinId.VS_UNISYSTEM -> SkinColors(Color(0xFF2563EB), Color(0xFF1E3A8A), Color(0xFF0F172A), Color(0xFF090D16), Color(0xFF60A5FA), Color(0xFF1D4ED8), Color(0xFF38BDF8), HardwareShellForm.ARCADE_CAB, false, false)
    NesSkinId.VS_DUALSYSTEM -> SkinColors(Color(0xFF334155), Color(0xFF0F172A), Color(0xFFEF4444), Color(0xFF0B0F19), Color(0xFFF87171), Color(0xFF38BDF8), Color(0xFFEF4444), HardwareShellForm.ARCADE_CAB, false, true)
    NesSkinId.VS_SKY_BLUE -> SkinColors(Color(0xFF0284C7), Color(0xFF0369A1), Color(0xFF1E293B), Color(0xFF0B141E), Color(0xFF7DD3FC), Color(0xFF075985), Color(0xFF38BDF8), HardwareShellForm.ARCADE_CAB, false, false)
    NesSkinId.VS_CRIMSON_ARCADE -> SkinColors(Color(0xFF991B1B), Color(0xFF450A0A), Color(0xFF374151), Color(0xFF111827), Color(0xFFFCA5A5), Color(0xFF7F1D1D), Color(0xFFEF4444), HardwareShellForm.ARCADE_CAB, false, false)
    NesSkinId.VS_STEEL_CABINET -> SkinColors(Color(0xFF94A3B8), Color(0xFF475569), Color(0xFF1E293B), Color(0xFF0F172A), Color(0xFFE2E8F0), Color(0xFF334155), Color(0xFF22C55E), HardwareShellForm.ARCADE_CAB, false, true)
    NesSkinId.VS_GOLD_EDITION -> SkinColors(Color(0xFFFACC15), Color(0xFFA16207), Color(0xFF422006), Color(0xFF1C1004), Color(0xFFFEF08A), Color(0xFF854D0E), Color(0xFFFACC15), HardwareShellForm.ARCADE_CAB, false, true)
    NesSkinId.VS_TRANSPARENT_CRYSTAL -> SkinColors(Color(0xFF67E8F9), Color(0xFF0891B2), Color(0xFF22D3EE), Color(0xFF082026), Color(0xFFA5F3FC), Color(0xFF0E7490), Color(0xFF22D3EE), HardwareShellForm.ARCADE_CAB, true, false)
    NesSkinId.VS_STORM_AURORA -> SkinColors(Color(0xFF1A0E1E), Color(0xFF08040A), Color(0xFFEC4899), Color(0xFF0B050E), Color(0xFFEC4899), Color(0xFF00E5FF), Color(0xFFEC4899), HardwareShellForm.AURORA, false, false)
    NesSkinId.VS_STORM_STYLE -> SkinColors(Color(0xFF13182B), Color(0xFF060810), Color(0xFFEF4444), Color(0xFF0A0D18), Color(0xFFEF4444), Color(0xFFFACC15), Color(0xFFEF4444), HardwareShellForm.AURORA, false, false)

    // 6. PLAYCHOICE-10
    NesSkinId.PC10_ARCADE_CAB -> SkinColors(Color(0xFF1E3A8A), Color(0xFF0F172A), Color(0xFF38BDF8), Color(0xFF0B101D), Color(0xFF38BDF8), Color(0xFF1D4ED8), Color(0xFF38BDF8), HardwareShellForm.ARCADE_CAB, false, false)
    NesSkinId.PC10_DUAL_MONITOR -> SkinColors(Color(0xFF312E81), Color(0xFF1E1B4B), Color(0xFFA5B4FC), Color(0xFF0E0D24), Color(0xFF818CF8), Color(0xFF4338CA), Color(0xFF818CF8), HardwareShellForm.ARCADE_CAB, false, false)
    NesSkinId.PC10_COUNTERTOP -> SkinColors(Color(0xFF334155), Color(0xFF1E293B), Color(0xFF64748B), Color(0xFF0F172A), Color(0xFF38BDF8), Color(0xFF475569), Color(0xFF22C55E), HardwareShellForm.ARCADE_CAB, false, true)
    NesSkinId.PC10_WOODGRAIN -> SkinColors(Color(0xFF92400E), Color(0xFF451A03), Color(0xFFD97706), Color(0xFF1A0B04), Color(0xFFFBBF24), Color(0xFF78350F), Color(0xFFF59E0B), HardwareShellForm.ARCADE_CAB, false, false)
    NesSkinId.PC10_MIDNIGHT_BLUE -> SkinColors(Color(0xFF0F172A), Color(0xFF020617), Color(0xFF2563EB), Color(0xFF050A14), Color(0xFF60A5FA), Color(0xFF1E40AF), Color(0xFF3B82F6), HardwareShellForm.ARCADE_CAB, false, false)
    NesSkinId.PC10_SILVER_STEEL -> SkinColors(Color(0xFFCBD5E1), Color(0xFF64748B), Color(0xFF334155), Color(0xFF0F172A), Color(0xFF94A3B8), Color(0xFF475569), Color(0xFF22C55E), HardwareShellForm.ARCADE_CAB, false, true)
    NesSkinId.PC10_GOLD_EDITION -> SkinColors(Color(0xFFFDE047), Color(0xFFB45309), Color(0xFF78350F), Color(0xFF1F1607), Color(0xFFFEF08A), Color(0xFFD97706), Color(0xFF22C55E), HardwareShellForm.ARCADE_CAB, false, true)
    NesSkinId.PC10_TRANSPARENT_CRYSTAL -> SkinColors(Color(0xFFA5B4FC), Color(0xFF4F46E5), Color(0xFF818CF8), Color(0xFF11102B), Color(0xFFC7D2FE), Color(0xFF4338CA), Color(0xFF818CF8), HardwareShellForm.ARCADE_CAB, true, false)
    NesSkinId.PC10_STORM_AURORA -> SkinColors(Color(0xFF0A1628), Color(0xFF040912), Color(0xFF00E5FF), Color(0xFF060E1A), Color(0xFF00E5FF), Color(0xFF6366F1), Color(0xFF00E5FF), HardwareShellForm.AURORA, false, false)
    NesSkinId.PC10_STORM_STYLE -> SkinColors(Color(0xFF0D1422), Color(0xFF05080F), Color(0xFF38BDF8), Color(0xFF070B14), Color(0xFF38BDF8), Color(0xFF22C55E), Color(0xFF22C55E), HardwareShellForm.AURORA, false, false)

    // 7. NESMAKER
    NesSkinId.NESMAKER_DEVKIT -> SkinColors(Color(0xFF18181B), Color(0xFF09090B), Color(0xFF10B981), Color(0xFF090D0C), Color(0xFF34D399), Color(0xFF059669), Color(0xFF10B981), HardwareShellForm.DEVKIT, false, false)
    NesSkinId.NESMAKER_KAZZO_BLUE -> SkinColors(Color(0xFF1E3A8A), Color(0xFF0F172A), Color(0xFF38BDF8), Color(0xFF09101E), Color(0xFF7DD3FC), Color(0xFF0284C7), Color(0xFF38BDF8), HardwareShellForm.DEVKIT, false, false)
    NesSkinId.NESMAKER_PIXEL_GREEN -> SkinColors(Color(0xFF14532D), Color(0xFF052E16), Color(0xFF22C55E), Color(0xFF071A0E), Color(0xFF86EFAC), Color(0xFF16A34A), Color(0xFF22C55E), HardwareShellForm.DEVKIT, false, false)
    NesSkinId.NESMAKER_SYNTH_PURPLE -> SkinColors(Color(0xFF4C1D95), Color(0xFF2E1065), Color(0xFFA855F7), Color(0xFF16082E), Color(0xFFD8B4FE), Color(0xFF7E22CE), Color(0xFFA855F7), HardwareShellForm.DEVKIT, false, false)
    NesSkinId.NESMAKER_INDIE_ORANGE -> SkinColors(Color(0xFFEA580C), Color(0xFF9A3412), Color(0xFFFDBA74), Color(0xFF240F05), Color(0xFFFED7AA), Color(0xFFC2410C), Color(0xFFFB923C), HardwareShellForm.DEVKIT, false, false)
    NesSkinId.NESMAKER_CARBON_PRO -> SkinColors(Color(0xFF27272A), Color(0xFF18181B), Color(0xFF52525B), Color(0xFF09090B), Color(0xFFA1A1AA), Color(0xFF3F3F46), Color(0xFF22C55E), HardwareShellForm.DEVKIT, false, true)
    NesSkinId.NESMAKER_GOLD_EDITION -> SkinColors(Color(0xFFFACC15), Color(0xFFB45309), Color(0xFF78350F), Color(0xFF1D1305), Color(0xFFFEF08A), Color(0xFFD97706), Color(0xFF22C55E), HardwareShellForm.DEVKIT, false, true)
    NesSkinId.NESMAKER_TRANSPARENT_CRYSTAL -> SkinColors(Color(0xFF6EE7B7), Color(0xFF059669), Color(0xFF34D399), Color(0xFF062018), Color(0xFFA7F3D0), Color(0xFF047857), Color(0xFF34D399), HardwareShellForm.DEVKIT, true, false)
    NesSkinId.NESMAKER_STORM_AURORA -> SkinColors(Color(0xFF0A1D18), Color(0xFF040B09), Color(0xFF00E5FF), Color(0xFF06100E), Color(0xFF10B981), Color(0xFF00E5FF), Color(0xFF00E5FF), HardwareShellForm.AURORA, false, false)
    NesSkinId.NESMAKER_STORM_STYLE -> SkinColors(Color(0xFF121526), Color(0xFF060810), Color(0xFF22C55E), Color(0xFF090B14), Color(0xFF22C55E), Color(0xFFA855F7), Color(0xFF22C55E), HardwareShellForm.AURORA, false, false)

    NesSkinId.NONE -> SkinColors(Color.Black, Color.Black, Color.Black, Color.Black, Color.Black, Color.Black, Color.Green, HardwareShellForm.NES_CONSOLE, false, false)
}


object Skin3DRepository {
    val STYLES_3D: List<String> = listOf(
        "classic_3d",
        "pearl_white_3d",
        "cobalt_matte_3d",
        "obsidian_3d",
        "atomic_smoke_3d",
    )

    data class Skin3DCutout(
        val left: Float = 0.0597f,
        val top: Float = 0.1125f,
        val right: Float = 0.9403f,
        val bottom: Float = 0.41f,
    )

    data class Skin3DManifestEntry(
        val id: String,
        val platform: String,
        val style: String,
        val assetFile: String,
        val portraitAssetFile: String,
        val landscapeAssetFile: String,
        val cutout: Skin3DCutout,
        val landscapeCutout: Skin3DCutout,
    )

    private val bitmapCache = object : android.util.LruCache<String, ImageBitmap>(14 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap): Int = (value.width * value.height * 4).coerceAtLeast(1)
    }

    @Volatile
    private var manifestCache: Map<String, Skin3DManifestEntry>? = null

    fun getManifestMap(context: Context): Map<String, Skin3DManifestEntry> {
        manifestCache?.let { return it }
        synchronized(this) {
            manifestCache?.let { return it }
            val parsed = runCatching {
                val raw = context.assets.open("skins3d/skins3d_manifest.json").bufferedReader().use { it.readText() }
                val root = org.json.JSONObject(raw)
                val arr = root.optJSONArray("skins") ?: return@runCatching emptyMap()
                val map = LinkedHashMap<String, Skin3DManifestEntry>(arr.length())
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    val platform = obj.optString("platform").trim().lowercase()
                    val style = obj.optString("style").trim().lowercase()
                    if (id.isEmpty() || platform.isEmpty() || style.isEmpty()) continue
                    val cuts = obj.optJSONArray("cutouts")
                    val c0 = if (cuts != null && cuts.length() > 0) cuts.optJSONObject(0) else null
                    val cutout = Skin3DCutout(
                        left = (c0?.optDouble("left", 0.0597) ?: 0.0597).toFloat().coerceIn(0.01f, 0.35f),
                        top = (c0?.optDouble("top", 0.1125) ?: 0.1125).toFloat().coerceIn(0.01f, 0.45f),
                        right = (c0?.optDouble("right", 0.9403) ?: 0.9403).toFloat().coerceIn(0.65f, 0.99f),
                        bottom = (c0?.optDouble("bottom", 0.41) ?: 0.41).toFloat().coerceIn(0.25f, 0.98f),
                    )
                    val lCuts = obj.optJSONArray("landscapeCutouts")
                    val lc0 = if (lCuts != null && lCuts.length() > 0) lCuts.optJSONObject(0) else null
                    val landscapeCutout = Skin3DCutout(
                        left = (lc0?.optDouble("left", 0.185) ?: 0.185).toFloat().coerceIn(0.01f, 0.45f),
                        top = (lc0?.optDouble("top", 0.08) ?: 0.08).toFloat().coerceIn(0.01f, 0.45f),
                        right = (lc0?.optDouble("right", 0.815) ?: 0.815).toFloat().coerceIn(0.55f, 0.99f),
                        bottom = (lc0?.optDouble("bottom", 0.92) ?: 0.92).toFloat().coerceIn(0.25f, 0.98f),
                    )
                    val assetFile = obj.optString("assetFile", "$platform/$style.webp").trim()
                    val portraitAssetFile = obj.optString("portraitAssetFile", obj.optString("portraitFile", assetFile)).trim()
                    val landscapeAssetFile = obj.optString("landscapeAssetFile", obj.optString("file", "${platform}/${style}_landscape.webp")).trim()
                    map["${platform}__${style}"] = Skin3DManifestEntry(id, platform, style, assetFile, portraitAssetFile, landscapeAssetFile, cutout, landscapeCutout)
                }
                map.toMap()
            }.getOrDefault(emptyMap())
            manifestCache = parsed
            return parsed
        }
    }

    fun resolveStyleForSkin(skinId: NesSkinId): String? {
        val sys = skinId.system ?: return null
        if (skinId == NesSkinId.NONE) return null
        val sysSkins = NesSkinId.entries.filter { it.system == sys }
        val idx = sysSkins.indexOf(skinId).coerceAtLeast(0)
        return STYLES_3D[idx % STYLES_3D.size]
    }

    @StringRes
    fun labelResForStyle(styleKey: String?): Int = when (styleKey?.lowercase()) {
        "pearl_white_3d" -> R.string.skin_3d_pearl_white
        "cobalt_matte_3d" -> R.string.skin_3d_cobalt_matte
        "obsidian_3d" -> R.string.skin_3d_obsidian
        "atomic_smoke_3d" -> R.string.skin_3d_atomic_smoke
        else -> R.string.skin_3d_classic
    }

    @StringRes
    fun labelResForSkin(skinId: NesSkinId): Int =
        labelResForStyle(resolveStyleForSkin(skinId))

    fun getCutout(context: Context, system: ConsoleSystem, styleKey: String, isLandscape: Boolean = false): Skin3DCutout {
        val key = "${system.name.lowercase()}__${styleKey.lowercase()}"
        val entry = getManifestMap(context)[key]
        return if (isLandscape) {
            entry?.landscapeCutout ?: Skin3DCutout(0.185f, 0.08f, 0.815f, 0.92f)
        } else {
            entry?.cutout ?: Skin3DCutout()
        }
    }

    private fun cacheKey(system: ConsoleSystem, styleKey: String, maxW: Int, maxH: Int, isLandscape: Boolean = false): String {
        val bucket = maxOf(maxW, maxH).coerceIn(256, 2400)
        val orient = if (isLandscape) "L" else "P"
        return "${system.name.lowercase()}_${styleKey.lowercase()}_${orient}_$bucket"
    }

    fun getCachedBitmap(system: ConsoleSystem, styleKey: String, maxW: Int, maxH: Int, isLandscape: Boolean = false): ImageBitmap? =
        bitmapCache.get(cacheKey(system, styleKey, maxW, maxH, isLandscape))

    fun loadSkin3DBitmap(
        context: Context,
        system: ConsoleSystem,
        styleKey: String,
        maxW: Int,
        maxH: Int,
        isLandscape: Boolean = false,
    ): ImageBitmap? {
        val sysKey = system.name.lowercase()
        val styleLower = styleKey.lowercase()
        val cKey = cacheKey(system, styleLower, maxW, maxH, isLandscape)
        bitmapCache.get(cKey)?.let { return it }

        val entry = getManifestMap(context)["${sysKey}__${styleLower}"]
        val candidates = if (isLandscape) {
            listOfNotNull(
                entry?.landscapeAssetFile?.takeIf { it.isNotBlank() }?.let { "skins3d/$it" },
                "skins3d/$sysKey/${styleLower}_landscape.webp",
                entry?.assetFile?.takeIf { it.isNotBlank() }?.let { "skins3d/$it" },
                "skins3d/$sysKey/$styleLower.webp",
            ).distinct()
        } else {
            listOfNotNull(
                "skins3d/$sysKey/$styleLower.webp",
                entry?.portraitAssetFile?.takeIf { it.isNotBlank() }?.let { "skins3d/$it" },
                entry?.assetFile?.takeIf { it.isNotBlank() }?.let { "skins3d/$it" },
            ).distinct()
        }

        for (rel in candidates) {
            val bmp = runCatching {
                context.assets.open(rel).use { stream ->
                    val bytes = stream.readBytes()
                    val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                    val targetMax = maxOf(maxW, maxH).coerceIn(256, 2400)
                    var sample = 1
                    while ((bounds.outWidth / sample) > targetMax || (bounds.outHeight / sample) > targetMax) {
                        sample *= 2
                    }
                    val opts = android.graphics.BitmapFactory.Options().apply {
                        inSampleSize = sample
                        inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
                    }
                    android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.asImageBitmap()
                }
            }.getOrNull()
            if (bmp != null) {
                bitmapCache.put(cKey, bmp)
                return bmp
            }
        }
        return null
    }
}

private fun DrawScope.drawSkin3DWebpFrame(
    bmp: ImageBitmap,
    cw: Int,
    ch: Int,
    screenRect: Rect,
    cutout: Skin3DRepository.Skin3DCutout,
) {
    val bw = bmp.width.coerceAtLeast(4)
    val bh = bmp.height.coerceAtLeast(4)
    val cutL = cutout.left.coerceIn(0.01f, 0.45f)
    val cutR = cutout.right.coerceIn(0.55f, 0.99f)
    val cutT = cutout.top.coerceIn(0.01f, 0.45f)
    val cutB = cutout.bottom.coerceIn(0.25f, 0.98f)

    val srcCutLeft = (bw * cutL).roundToInt().coerceIn(4, bw / 2 - 4)
    val srcCutRight = (bw * cutR).roundToInt().coerceIn(bw / 2 + 4, bw - 4)
    val srcCutTop = (bh * cutT).roundToInt().coerceIn(4, bh / 2)
    val srcCutBot = (bh * cutB).roundToInt().coerceIn(srcCutTop + 4, bh - 4)

    val dstTopH = screenRect.top.roundToInt().coerceIn(0, ch)
    val dstBotY = screenRect.bottom.roundToInt().coerceIn(dstTopH, ch)
    val dstBotH = (ch - dstBotY).coerceAtLeast(0)
    val dstLeftW = screenRect.left.roundToInt().coerceIn(0, cw)
    val dstRightX = screenRect.right.roundToInt().coerceIn(dstLeftW, cw)
    val dstRightW = (cw - dstRightX).coerceAtLeast(0)
    val midDstW = (dstRightX - dstLeftW).coerceAtLeast(0)
    val midSrcW = (srcCutRight - srcCutLeft).coerceAtLeast(1)
    val midDstH = (dstBotY - dstTopH).coerceAtLeast(0)
    val midSrcH = (srcCutBot - srcCutTop).coerceAtLeast(1)

    drawRect(color = Color(0xFF06080E), size = Size(cw.toFloat(), ch.toFloat()))
    if (dstLeftW > 0 && dstTopH > 0) {
        drawImage(bmp, androidx.compose.ui.unit.IntOffset.Zero, IntSize(srcCutLeft, srcCutTop), androidx.compose.ui.unit.IntOffset.Zero, IntSize(dstLeftW, dstTopH))
    }
    if (midDstW > 0 && dstTopH > 0) {
        drawImage(bmp, androidx.compose.ui.unit.IntOffset(srcCutLeft, 0), IntSize(midSrcW, srcCutTop), androidx.compose.ui.unit.IntOffset(dstLeftW, 0), IntSize(midDstW, dstTopH))
    }
    if (dstRightW > 0 && dstTopH > 0) {
        drawImage(bmp, androidx.compose.ui.unit.IntOffset(srcCutRight, 0), IntSize((bw - srcCutRight).coerceAtLeast(1), srcCutTop), androidx.compose.ui.unit.IntOffset(dstRightX, 0), IntSize(dstRightW, dstTopH))
    }
    if (midDstH > 0 && dstLeftW > 0) {
        drawImage(bmp, androidx.compose.ui.unit.IntOffset(0, srcCutTop), IntSize(srcCutLeft, midSrcH), androidx.compose.ui.unit.IntOffset(0, dstTopH), IntSize(dstLeftW, midDstH))
    }
    if (midDstH > 0 && dstRightW > 0) {
        drawImage(bmp, androidx.compose.ui.unit.IntOffset(srcCutRight, srcCutTop), IntSize((bw - srcCutRight).coerceAtLeast(1), midSrcH), androidx.compose.ui.unit.IntOffset(dstRightX, dstTopH), IntSize(dstRightW, midDstH))
    }
    if (dstLeftW > 0 && dstBotH > 0) {
        drawImage(bmp, androidx.compose.ui.unit.IntOffset(0, srcCutBot), IntSize(srcCutLeft, (bh - srcCutBot).coerceAtLeast(1)), androidx.compose.ui.unit.IntOffset(0, dstBotY), IntSize(dstLeftW, dstBotH))
    }
    if (midDstW > 0 && dstBotH > 0) {
        drawImage(bmp, androidx.compose.ui.unit.IntOffset(srcCutLeft, srcCutBot), IntSize(midSrcW, (bh - srcCutBot).coerceAtLeast(1)), androidx.compose.ui.unit.IntOffset(dstLeftW, dstBotY), IntSize(midDstW, dstBotH))
    }
    if (dstRightW > 0 && dstBotH > 0) {
        drawImage(bmp, androidx.compose.ui.unit.IntOffset(srcCutRight, srcCutBot), IntSize((bw - srcCutRight).coerceAtLeast(1), (bh - srcCutBot).coerceAtLeast(1)), androidx.compose.ui.unit.IntOffset(dstRightX, dstBotY), IntSize(dstRightW, dstBotH))
    }
}

fun computeGameViewportRect(
    containerW: Int,
    containerH: Int,
    nativeW: Int,
    nativeH: Int,
    skinId: NesSkinId,
    aspectMode: Int,
    customScreen: ScreenRectConfig? = null,
    safeLeftPx: Float = 0f,
    safeTopPx: Float = 0f,
    safeRightPx: Float = 0f,
    safeBottomPx: Float = 0f,
    densityPx: Float = 3.0f,
    bezelCutout: BezelCutoutSpec? = null,
): Rect = PlayfieldLayoutSolver.solve(
    containerW = containerW,
    containerH = containerH,
    nativeW = nativeW,
    nativeH = nativeH,
    skinId = skinId,
    aspectMode = aspectMode,
    customScreen = customScreen,
    safeLeftPx = safeLeftPx,
    safeTopPx = safeTopPx,
    safeRightPx = safeRightPx,
    safeBottomPx = safeBottomPx,
    densityPx = densityPx,
    bezelCutout = bezelCutout,
).gameRect

@Composable
fun ConsoleSkinOverlayView(
    skinId: NesSkinId,
    screenRect: Rect,
    dimmingPercent: Int = 100,
    modifier: Modifier = Modifier,
) {
    if (skinId == NesSkinId.NONE) return
    val context = LocalContext.current
    val palette = remember(skinId) { resolvePalette(skinId) }
    val styleKey3d = remember(skinId) { Skin3DRepository.resolveStyleForSkin(skinId) }
    val sys = skinId.system
    val dimFactor = (dimmingPercent.coerceIn(30, 100) / 100f)
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val wInt = constraints.maxWidth
        val hInt = constraints.maxHeight
        if (wInt <= 1 || hInt <= 1) return@BoxWithConstraints

        val isLandscape = wInt > hInt
        val cachedFastBmp = remember(sys, styleKey3d, wInt, hInt, isLandscape) {
            if (sys != null && styleKey3d != null) Skin3DRepository.getCachedBitmap(sys, styleKey3d, wInt, hInt, isLandscape) else null
        }
        val skinLoadResult by produceState<Pair<ImageBitmap?, Skin3DRepository.Skin3DCutout>?>(
            initialValue = cachedFastBmp?.let { it to Skin3DRepository.Skin3DCutout() },
            sys,
            styleKey3d,
            wInt,
            hInt,
            isLandscape,
        ) {
            value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                if (sys != null && styleKey3d != null) {
                    val bmp = Skin3DRepository.loadSkin3DBitmap(context, sys, styleKey3d, wInt, hInt, isLandscape)
                    val cut = Skin3DRepository.getCutout(context, sys, styleKey3d, isLandscape)
                    bmp to cut
                } else {
                    null to Skin3DRepository.Skin3DCutout()
                }
            }
        }
        val loadReady = skinLoadResult != null
        val skin3dBmp = skinLoadResult?.first
        val skin3dCutout = skinLoadResult?.second ?: Skin3DRepository.Skin3DCutout()

        var cachedBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
        var renderedW by remember { mutableIntStateOf(0) }
        var renderedH by remember { mutableIntStateOf(0) }

        LaunchedEffect(wInt, hInt, skinId, loadReady, skin3dBmp, skin3dCutout, screenRect) {
            if (!loadReady) return@LaunchedEffect
            if (renderedW != 0 && (renderedW != wInt || renderedH != hInt)) {
                kotlinx.coroutines.delay(45L)
            }
            val built = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                val imageBitmap = ImageBitmap(wInt, hInt, ImageBitmapConfig.Argb8888)
                val offscreenCanvas = ComposeCanvas(imageBitmap)
                val drawScope = CanvasDrawScope()
                drawScope.draw(
                    density = density,
                    layoutDirection = layoutDirection,
                    canvas = offscreenCanvas,
                    size = Size(wInt.toFloat(), hInt.toFloat()),
                ) {
                    val w = size.width
                    val h = size.height
                    val holePath = Path().apply {
                        addRoundRect(RoundRect(rect = screenRect, cornerRadius = CornerRadius(6f, 6f)))
                    }
                    clipPath(holePath, clipOp = ClipOp.Difference) {
                        if (skin3dBmp != null) {
                            drawSkin3DWebpFrame(skin3dBmp, wInt, hInt, screenRect, skin3dCutout)
                        } else {
                            drawNesHardwareChassis(w, h, screenRect, palette, 1f)
                        }
                    }
                    drawRoundRect(
                        color = Color.Black.copy(alpha = 0.85f),
                        topLeft = Offset(screenRect.left - 2.5f, screenRect.top - 2.5f),
                        size = Size(screenRect.width + 5f, screenRect.height + 5f),
                        cornerRadius = CornerRadius(8f, 8f),
                        style = Stroke(width = 3.5f),
                    )
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.14f),
                        topLeft = Offset(screenRect.left - 4f, screenRect.top - 4f),
                        size = Size(screenRect.width + 8f, screenRect.height + 8f),
                        cornerRadius = CornerRadius(10f, 10f),
                        style = Stroke(width = 1.2f),
                    )
                }
                imageBitmap.prepareToDraw()
                imageBitmap
            }
            cachedBitmap = built
            renderedW = wInt
            renderedH = hInt
        }

        val activeBmp = cachedBitmap
        if (activeBmp != null) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val dw = size.width.roundToInt().coerceAtLeast(1)
                val dh = size.height.roundToInt().coerceAtLeast(1)
                val holePath = Path().apply {
                    addRoundRect(RoundRect(rect = screenRect, cornerRadius = CornerRadius(6f, 6f)))
                }
                clipPath(holePath, clipOp = ClipOp.Difference) {
                    drawRect(color = Color.Black, size = size)
                    if (activeBmp.width == dw && activeBmp.height == dh) {
                        drawImage(activeBmp, alpha = dimFactor)
                    } else {
                        drawImage(activeBmp, dstSize = IntSize(dw, dh), alpha = dimFactor)
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawNesHardwareChassis(
    w: Float,
    h: Float,
    screenRect: Rect,
    p: SkinColors,
    dim: Float,
) {
    drawRect(
        brush = Brush.verticalGradient(listOf(p.bodyTop.scaleRgb(dim), p.bodyBottom.scaleRgb(dim))),
        size = Size(w, h),
    )
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = (if (p.metallic) 0.28f else 0.14f) * dim),
                Color.Transparent,
                Color.Black.copy(alpha = 0.26f),
            ),
            start = Offset(0f, 0f),
            end = Offset(w, h),
        ),
        size = Size(w, h),
    )
    if (p.metallic) {
        for (i in 0 until 24) {
            val y = (h / 24f) * i
            drawLine(
                color = Color.White.copy(alpha = (if (i % 3 == 0) 0.055f else 0.025f) * dim),
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = 1.4f,
            )
        }
    }
    if (p.translucent) {
        val traceCol = Color(0xFFD4AF37).copy(alpha = 0.16f * dim)
        drawRoundRect(
            color = Color(0xFF0A241A).copy(alpha = 0.20f * dim),
            topLeft = Offset(w * 0.07f, h * 0.06f),
            size = Size(w * 0.86f, h * 0.88f),
            cornerRadius = CornerRadius(16f, 16f),
        )
        for (i in 1..6) {
            val y = h * (0.12f * i)
            drawLine(traceCol, Offset(w * 0.10f, y), Offset(w * 0.90f, y), 1.4f)
        }
    }

    // Outer 3D molded bevel
    val edgeInset = (minOf(w, h) * 0.018f).coerceIn(4f, 12f)
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.30f * dim), Color.Black.copy(alpha = 0.38f))),
        topLeft = Offset(edgeInset, edgeInset),
        size = Size(w - edgeInset * 2f, h - edgeInset * 2f),
        cornerRadius = CornerRadius(24f, 24f),
        style = Stroke(width = 2.4f),
    )

    // Form-specific 3D hardware sculpting
    when (p.form) {
        HardwareShellForm.NES_CONSOLE -> {
            // Signature NES dark front-loader center stripe & cooling vents
            val stripeW = (w * 0.14f).coerceIn(28f, 68f)
            drawRect(
                color = Color(0xFF1A1D24).copy(alpha = 0.65f * dim),
                topLeft = Offset(w * 0.10f, 0f),
                size = Size(stripeW, h),
            )
            for (i in 0..5) {
                val vy = h * 0.03f + i * 7f
                drawLine(Color.Black.copy(alpha = 0.5f), Offset(w * 0.115f, vy), Offset(w * 0.10f + stripeW - 6f, vy), 2.5f)
            }
        }
        HardwareShellForm.FAMICOM, HardwareShellForm.FDS_DISK -> {
            // Famicom / FDS gold & crimson top trim bar + cartridge/disk eject slot accent
            drawRect(
                color = p.secondaryTrim.copy(alpha = 0.32f * dim),
                topLeft = Offset(0f, 0f),
                size = Size(w, (h * 0.055f).coerceIn(14f, 34f)),
            )
            drawLine(p.accent.copy(alpha = 0.78f * dim), Offset(w * 0.06f, h * 0.065f), Offset(w * 0.94f, h * 0.065f), 2.8f)
        }
        HardwareShellForm.DENDY -> {
            // Steepler Dendy twin cooling louvers & classic red/blue accent stripe
            drawLine(p.accent.copy(alpha = 0.85f * dim), Offset(w * 0.05f, h * 0.05f), Offset(w * 0.95f, h * 0.05f), 3f)
            drawLine(p.secondaryTrim.copy(alpha = 0.85f * dim), Offset(w * 0.05f, h * 0.062f), Offset(w * 0.95f, h * 0.062f), 2.5f)
        }
        HardwareShellForm.ARCADE_CAB -> {
            // Arcade marquee glow bar + coin door accent
            val marqueeH = (h * 0.055f).coerceIn(16f, 36f)
            drawRect(
                brush = Brush.horizontalGradient(listOf(p.accent.copy(alpha = 0.25f * dim), p.accent.copy(alpha = 0.65f * dim), p.accent.copy(alpha = 0.25f * dim))),
                topLeft = Offset(w * 0.08f, 6f),
                size = Size(w * 0.84f, marqueeH),
            )
        }
        HardwareShellForm.DEVKIT -> {
            // NESmaker Dev Kit diagnostic grid & LED rail
            for (i in 0..3) {
                drawCircle(p.accent.copy(alpha = 0.75f * dim), 4f, Offset(w * 0.08f + i * 14f, h * 0.045f))
            }
        }
        HardwareShellForm.AURORA -> {
            drawLine(
                brush = Brush.verticalGradient(listOf(Color.Transparent, p.accent.copy(alpha = 0.82f * dim), Color.Transparent)),
                start = Offset(3f, h * 0.10f),
                end = Offset(3f, h * 0.90f),
                strokeWidth = 3.5f,
            )
            drawLine(
                brush = Brush.verticalGradient(listOf(Color.Transparent, p.secondaryTrim.copy(alpha = 0.82f * dim), Color.Transparent)),
                start = Offset(w - 3f, h * 0.10f),
                end = Offset(w - 3f, h * 0.90f),
                strokeWidth = 3.5f,
            )
        }
    }

    // Recessed CRT / Monitor Bezel Frame
    val padX = (screenRect.width * 0.095f).coerceIn(14f, 44f)
    val padTop = (screenRect.height * 0.11f).coerceIn(14f, 36f)
    val padBot = (screenRect.height * 0.16f).coerceIn(18f, 50f)
    val bezelRect = Rect(
        left = (screenRect.left - padX).coerceAtLeast(6f),
        top = (screenRect.top - padTop).coerceAtLeast(6f),
        right = (screenRect.right + padX).coerceAtMost(w - 6f),
        bottom = (screenRect.bottom + padBot).coerceAtMost(h - 6f),
    )

    drawRoundRect(
        color = Color.Black.copy(alpha = 0.48f),
        topLeft = Offset(bezelRect.left - 2f, bezelRect.top - 1f),
        size = Size(bezelRect.width + 4f, bezelRect.height + 5f),
        cornerRadius = CornerRadius(18f, 18f),
    )
    drawRoundRect(
        brush = Brush.verticalGradient(
            listOf(p.bezelInner.scaleRgb(dim * 1.15f), p.bezelInner.scaleRgb(dim * 0.85f)),
            startY = bezelRect.top,
            endY = bezelRect.bottom,
        ),
        topLeft = Offset(bezelRect.left, bezelRect.top),
        size = Size(bezelRect.width, bezelRect.height),
        cornerRadius = CornerRadius(16f, 16f),
    )
    drawRoundRect(
        color = (if (p.form == HardwareShellForm.AURORA) p.accent else p.bezelOuter).copy(alpha = 0.72f * dim),
        topLeft = Offset(bezelRect.left, bezelRect.top),
        size = Size(bezelRect.width, bezelRect.height),
        cornerRadius = CornerRadius(16f, 16f),
        style = Stroke(width = if (p.form == HardwareShellForm.AURORA) 2.8f else 2.0f),
    )

    // Power LED
    val ledCenter = Offset(bezelRect.left + padX * 0.45f, screenRect.top + screenRect.height * 0.34f)
    drawCircle(p.powerLed.copy(alpha = 0.34f), 9.5f, ledCenter)
    drawCircle(p.powerLed, 4.2f, ledCenter)
    drawCircle(Color.White.copy(alpha = 0.65f), 1.4f, Offset(ledCenter.x - 1f, ledCenter.y - 1f))

    // Bottom bezel recessed hardware accent trim (pure geometry, zero text)
    val trimW = (bezelRect.width * 0.36f).coerceAtLeast(24f)
    val trimH = (padBot * 0.14f).coerceIn(2.5f, 4.5f)
    val trimY = screenRect.bottom + (padBot - trimH) * 0.52f
    drawRoundRect(
        color = p.accent.copy(alpha = 0.45f * dim),
        topLeft = Offset(bezelRect.center.x - trimW * 0.5f, trimY),
        size = Size(trimW, trimH),
        cornerRadius = CornerRadius(trimH * 0.5f, trimH * 0.5f),
    )
}

private fun Color.scaleRgb(factor: Float): Color {
    val f = factor.coerceIn(0f, 1.5f)
    return Color(
        red = (red * f).coerceIn(0f, 1f),
        green = (green * f).coerceIn(0f, 1f),
        blue = (blue * f).coerceIn(0f, 1f),
        alpha = alpha,
    )
}
