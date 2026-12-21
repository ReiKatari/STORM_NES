@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.stormnes.emulator.ui.common

import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.documentfile.provider.DocumentFile
import com.stormnes.emulator.R
import com.stormnes.emulator.data.NesPrefs
import com.stormnes.emulator.data.RetroArchShaderPreset
import com.stormnes.emulator.data.ShaderRepository
import com.stormnes.emulator.model.ConsoleSystem
import com.stormnes.emulator.ui.theme.SpaceGrotesk
import com.stormnes.emulator.ui.theme.WatermelonMono
import com.stormnes.emulator.ui.theme.watermelon
import com.stormnes.emulator.utils.DirectoryPickerContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.stormgames.nes.NativeCore
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow

enum class ShaderGalleryCategory(@StringRes val labelRes: Int, val key: String) {
    ALL(R.string.shader_cat_all, "all"),
    BUILTIN(R.string.shader_cat_builtin, "builtin"),
    FEATURED(R.string.shader_cat_featured, "featured"),
    HANDHELD(R.string.shader_cat_handheld_short, "handheld"),
    CRT(R.string.shader_cat_crt_short, "crt"),
    PIXEL(R.string.shader_cat_pixel_short, "pixel"),
    UPSCALE(R.string.shader_cat_upscale_short, "upscale"),
    ANALOG(R.string.shader_cat_analog_short, "analog"),
    CUSTOM(R.string.shader_cat_custom_short, "custom"),
}

enum class ShaderPreviewMode(@StringRes val labelRes: Int) {
    SPLIT(R.string.shader_preview_split),
    AFTER(R.string.shader_preview_mode_after),
    BEFORE(R.string.shader_preview_mode_before),
}

data class BuiltinDisplayFilterDef(
    val mode: Int,
    @StringRes val titleRes: Int,
    @StringRes val descRes: Int,
    val category: ShaderGalleryCategory,
    val featured: Boolean = false,
)

val BUILTIN_DISPLAY_FILTERS = listOf(
    BuiltinDisplayFilterDef(
        mode = NativeCore.FILTER_CRT_SCANLINES,
        titleRes = R.string.filter_crt_scanlines,
        descRes = R.string.filter_crt_scanlines_desc,
        category = ShaderGalleryCategory.CRT,
        featured = true,
    ),
    BuiltinDisplayFilterDef(
        mode = NativeCore.FILTER_SHARP_BILINEAR,
        titleRes = R.string.filter_sharp_bilinear,
        descRes = R.string.filter_sharp_bilinear_desc,
        category = ShaderGalleryCategory.PIXEL,
        featured = true,
    ),
    BuiltinDisplayFilterDef(
        mode = NativeCore.FILTER_FSR1,
        titleRes = R.string.filter_fsr1,
        descRes = R.string.filter_fsr1_desc,
        category = ShaderGalleryCategory.UPSCALE,
        featured = true,
    ),
    BuiltinDisplayFilterDef(
        mode = NativeCore.FILTER_FSR3,
        titleRes = R.string.filter_fsr3,
        descRes = R.string.filter_fsr3_desc,
        category = ShaderGalleryCategory.UPSCALE,
        featured = true,
    ),
    BuiltinDisplayFilterDef(
        mode = NativeCore.FILTER_XBRZ_LITE,
        titleRes = R.string.filter_xbrz_lite,
        descRes = R.string.filter_xbrz_lite_desc,
        category = ShaderGalleryCategory.UPSCALE,
        featured = true,
    ),
    BuiltinDisplayFilterDef(
        mode = NativeCore.FILTER_NEAREST,
        titleRes = R.string.filter_nearest,
        descRes = R.string.filter_nearest_desc,
        category = ShaderGalleryCategory.PIXEL,
    ),
    BuiltinDisplayFilterDef(
        mode = NativeCore.FILTER_BILINEAR,
        titleRes = R.string.filter_bilinear,
        descRes = R.string.filter_bilinear_desc,
        category = ShaderGalleryCategory.PIXEL,
    ),
    BuiltinDisplayFilterDef(
        mode = NativeCore.FILTER_RGB_SUBPIXEL,
        titleRes = R.string.filter_rgb_subpixel,
        descRes = R.string.filter_rgb_subpixel_desc,
        category = ShaderGalleryCategory.HANDHELD,
        featured = false,
    ),
    BuiltinDisplayFilterDef(
        mode = NativeCore.FILTER_LCD_GRID,
        titleRes = R.string.filter_lcd_grid,
        descRes = R.string.filter_lcd_grid_desc,
        category = ShaderGalleryCategory.HANDHELD,
        featured = false,
    ),
)

internal sealed interface GalleryEntry {
    val stableKey: String

    data class BuiltinFilter(val def: BuiltinDisplayFilterDef) : GalleryEntry {
        override val stableKey: String = "builtin_${def.mode}"
    }

    data class SlangpPreset(val preset: RetroArchShaderPreset) : GalleryEntry {
        override val stableKey: String = "slangp_${preset.id}"
    }
}

internal fun normalizeShaderPathForMatch(path: String?): String =
    ShaderRepository.normalizePresetPath(path)

internal fun resolveSelectedGalleryKey(
    entries: List<GalleryEntry>,
    stagedFilter: Int,
    stagedSlangpPath: String,
): String? {
    val normTarget = normalizeShaderPathForMatch(stagedSlangpPath)
    if (normTarget.isNotEmpty()) {
        val exactByPath = entries.firstOrNull { entry ->
            entry is GalleryEntry.SlangpPreset && normalizeShaderPathForMatch(entry.preset.path) == normTarget
        }
        if (exactByPath != null) return exactByPath.stableKey
        val exactById = entries.firstOrNull { entry ->
            entry is GalleryEntry.SlangpPreset && entry.preset.id.equals(stagedSlangpPath.trim(), ignoreCase = true)
        }
        return exactById?.stableKey
    }
    return entries.firstOrNull { entry ->
        entry is GalleryEntry.BuiltinFilter && entry.def.mode == stagedFilter
    }?.stableKey
}

private fun presetMatchesCategory(preset: RetroArchShaderPreset, cat: ShaderGalleryCategory): Boolean {
    if (cat == ShaderGalleryCategory.ALL) return true
    if (cat == ShaderGalleryCategory.BUILTIN) return false
    if (cat == ShaderGalleryCategory.FEATURED) return preset.featured
    if (cat == ShaderGalleryCategory.CUSTOM) return !preset.isBuiltIn || preset.category.equals("custom", ignoreCase = true)
    val c = preset.category.lowercase()
    return when (cat) {
        ShaderGalleryCategory.HANDHELD -> c.contains("handheld") || c.contains("lcd")
        ShaderGalleryCategory.CRT -> c.contains("crt")
        ShaderGalleryCategory.PIXEL -> c.contains("pixel") || c.contains("sharp")
        ShaderGalleryCategory.UPSCALE -> c.contains("upscale") || c.contains("fsr") || c.contains("aa")
        ShaderGalleryCategory.ANALOG -> c.contains("analog") || c.contains("color") || c.contains("fx")
        else -> true
    }
}

private class ShaderGalleryCatalogState(
    val activeLabel: String,
    val filteredEntries: List<GalleryEntry>,
    val activeCategory: ShaderGalleryCategory,
    val onCategoryChange: (ShaderGalleryCategory) -> Unit,
    val searchQuery: String,
    val onSearchQueryChange: (String) -> Unit,
    val onImportFile: () -> Unit,
    val onImportFolder: () -> Unit,
)

@Composable
private fun rememberShaderGalleryCatalogState(
    stagedFilter: Int,
    stagedSlangpPath: String,
    isMaxPerformance: Boolean,
    initialCategory: ShaderGalleryCategory,
    onSelectSlangpPreset: (RetroArchShaderPreset) -> Unit,
): ShaderGalleryCatalogState {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()

    var activeCategory by remember(initialCategory) { mutableStateOf(initialCategory) }
    var searchQuery by remember { mutableStateOf("") }
    var refreshTick by remember { mutableIntStateOf(0) }
    var raPresets by remember { mutableStateOf<List<RetroArchShaderPreset>>(emptyList()) }

    LaunchedEffect(refreshTick) {
        raPresets = withContext(Dispatchers.IO) {
            ShaderRepository.listPresets(context)
        }
    }

    val fileImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val docName = runCatching { DocumentFile.fromSingleUri(context, uri)?.name }.getOrNull() ?: uri.lastPathSegment
                val imported = ShaderRepository.importCustomShader(context, uri, docName)
                if (imported != null) {
                    refreshTick++
                    activeCategory = ShaderGalleryCategory.CUSTOM
                    onSelectSlangpPreset(imported)
                    Toast.makeText(context, resources.getString(R.string.overlay_shader_added_fmt, imported.name), Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, resources.getString(R.string.overlay_shader_import_fail), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val folderImportLauncher = rememberLauncherForActivityResult(DirectoryPickerContract()) { uri ->
        if (uri != null) {
            scope.launch {
                val imported = ShaderRepository.importCustomShaderFolder(context, uri)
                if (imported.isNotEmpty()) {
                    refreshTick++
                    activeCategory = ShaderGalleryCategory.CUSTOM
                    onSelectSlangpPreset(imported.first())
                    Toast.makeText(context, resources.getString(R.string.overlay_shader_added_fmt, "${imported.size} .slangp"), Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, resources.getString(R.string.overlay_shader_import_fail), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
    var tvPickerMode by remember { mutableStateOf<StormPickerMode?>(null) }
    tvPickerMode?.let { pMode ->
        StormFolderPickerDialog(
            mode = pMode,
            allowedExtensions = if (pMode == StormPickerMode.FILE) setOf("slangp", "slang", "glslp", "glsl", "zip") else emptySet(),
            onSelectUri = { uri ->
                scope.launch {
                    if (pMode == StormPickerMode.FOLDER) {
                        val imported = ShaderRepository.importCustomShaderFolder(context, uri)
                        if (imported.isNotEmpty()) {
                            refreshTick++
                            activeCategory = ShaderGalleryCategory.CUSTOM
                            onSelectSlangpPreset(imported.first())
                            Toast.makeText(context, resources.getString(R.string.overlay_shader_added_fmt, "${imported.size} .slangp"), Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, resources.getString(R.string.overlay_shader_import_fail), Toast.LENGTH_SHORT).show()
                        }
                    } else {
                        val imported = ShaderRepository.importCustomShader(context, uri, uri.lastPathSegment)
                        if (imported != null) {
                            refreshTick++
                            activeCategory = ShaderGalleryCategory.CUSTOM
                            onSelectSlangpPreset(imported)
                            Toast.makeText(context, resources.getString(R.string.overlay_shader_added_fmt, imported.name), Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, resources.getString(R.string.overlay_shader_import_fail), Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            },
            onDismiss = { tvPickerMode = null },
        )
    }

    val activeLabel = remember(stagedFilter, stagedSlangpPath, raPresets) {
        if (stagedSlangpPath.isNotBlank()) {
            val normTarget = normalizeShaderPathForMatch(stagedSlangpPath)
            raPresets.firstOrNull { normalizeShaderPathForMatch(it.path) == normTarget }?.localizedName(context)
                ?: stagedSlangpPath.substringAfterLast('/').substringAfterLast('\\')
        } else {
            val def = BUILTIN_DISPLAY_FILTERS.firstOrNull { it.mode == stagedFilter }
            if (def != null) resources.getString(def.titleRes) else resources.getString(R.string.filter_nearest)
        }
    }

    val queryLower = searchQuery.trim().lowercase()
    val filteredEntries = remember(activeCategory, queryLower, raPresets, isMaxPerformance) {
        val list = ArrayList<GalleryEntry>()
        val seenKeys = HashSet<String>()
        val seenSlangPaths = HashSet<String>()
        for (def in BUILTIN_DISPLAY_FILTERS) {
            val catMatch = when (activeCategory) {
                ShaderGalleryCategory.ALL, ShaderGalleryCategory.BUILTIN -> true
                ShaderGalleryCategory.FEATURED -> def.featured
                else -> def.category == activeCategory
            }
            if (!catMatch) continue
            val name = resources.getString(def.titleRes)
            val desc = resources.getString(def.descRes)
            if (queryLower.isBlank() || name.lowercase().contains(queryLower) || desc.lowercase().contains(queryLower)) {
                val entry = GalleryEntry.BuiltinFilter(def)
                if (seenKeys.add(entry.stableKey)) list.add(entry)
            }
        }
        for (preset in ShaderRepository.deduplicatePresets(raPresets)) {
            if (preset.path.isBlank()) continue
            if (!presetMatchesCategory(preset, activeCategory)) continue
            val normPath = normalizeShaderPathForMatch(preset.path)
            if (normPath.isNotEmpty() && !seenSlangPaths.add(normPath)) continue
            val name = preset.localizedName(context)
            val desc = if (preset.descriptionRes != 0) resources.getString(preset.descriptionRes) else preset.description
            if (queryLower.isBlank() || name.lowercase().contains(queryLower) || desc.lowercase().contains(queryLower) || preset.id.lowercase().contains(queryLower)) {
                val entry = GalleryEntry.SlangpPreset(preset)
                if (seenKeys.add(entry.stableKey)) list.add(entry)
            }
        }
        list
    }

    return ShaderGalleryCatalogState(
        activeLabel = activeLabel,
        filteredEntries = filteredEntries,
        activeCategory = activeCategory,
        onCategoryChange = { activeCategory = it },
        searchQuery = searchQuery,
        onSearchQueryChange = { searchQuery = it },
        onImportFile = {
            if (StormTvMode.isTv(context)) {
                tvPickerMode = StormPickerMode.FILE
            } else {
                StormFolderPickerLogic.safeLaunchSaf(fileImportLauncher, arrayOf("*/*")) {
                    tvPickerMode = StormPickerMode.FILE
                }
            }
        },
        onImportFolder = {
            if (StormTvMode.isTv(context)) {
                tvPickerMode = StormPickerMode.FOLDER
            } else {
                StormFolderPickerLogic.safeLaunchSaf(folderImportLauncher, null) {
                    tvPickerMode = StormPickerMode.FOLDER
                }
            }
        },
    )
}

@Composable
private fun ShaderSearchAndImportRow(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onImportFile: () -> Unit,
    onImportFolder: () -> Unit,
    trailingCloseButton: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(38.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 6.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surface)
                .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = null,
                tint = colors.text3,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (searchQuery.isEmpty()) {
                    Text(
                        text = stringResource(R.string.shader_search_hint),
                        color = colors.text3,
                        fontFamily = SpaceGrotesk,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = colors.text,
                        fontFamily = SpaceGrotesk,
                        fontSize = 12.sp,
                    ),
                    cursorBrush = SolidColor(colors.green),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (searchQuery.isNotEmpty()) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.clear),
                    tint = colors.text3,
                    modifier = Modifier
                        .size(16.dp)
                        .clickable { onSearchQueryChange("") },
                )
            }
        }

        Box(
            modifier = Modifier
                .padding(vertical = 6.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surface2)
                .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                .clickable(onClick = onImportFile)
                .padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Filled.Add, contentDescription = null, tint = colors.green, modifier = Modifier.size(14.dp))
                Text(
                    text = ".slangp",
                    color = colors.text,
                    fontFamily = WatermelonMono,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        Box(
            modifier = Modifier
                .padding(vertical = 6.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surface2)
                .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                .clickable(onClick = onImportFolder)
                .padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Filled.FolderOpen, contentDescription = null, tint = colors.green, modifier = Modifier.size(14.dp))
                Text(
                    text = stringResource(R.string.shader_import_folder),
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }

        trailingCloseButton?.invoke()
    }
}

@Composable
private fun ShaderCategoryChipStrip(
    activeCategory: ShaderGalleryCategory,
    onSelectCategory: (ShaderGalleryCategory) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    FlowRow(
        modifier = modifier
            .fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        ShaderGalleryCategory.entries.forEach { cat ->
            val selected = activeCategory == cat
            Box(
                modifier = Modifier
                    .padding(vertical = 6.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (selected) colors.greenDim else colors.surface2)
                    .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(8.dp))
                    .clickable { onSelectCategory(cat) }
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(cat.labelRes),
                    color = if (selected) colors.green else colors.text2,
                    fontFamily = SpaceGrotesk,
                    fontSize = 11.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun ShaderPlatformChipStrip(
    activeSystem: ConsoleSystem,
    onSelectSystem: (ConsoleSystem) -> Unit,
    modifier: Modifier = Modifier,
) {
    StormPlatformDropdown(
        selectedSystem = activeSystem,
        onSelectSystem = onSelectSystem,
        modifier = modifier.fillMaxWidth(),
        compact = true,
    )
}

@Composable
private fun ShaderGalleryEntriesList(
    entries: List<GalleryEntry>,
    stagedFilter: Int,
    stagedSlangpPath: String,
    isMaxPerformance: Boolean,
    compactCards: Boolean,
    onSelectBuiltinFilter: (Int) -> Unit,
    onSelectSlangpPreset: (RetroArchShaderPreset) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    if (entries.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .heightIn(min = 90.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surface)
                .border(1.dp, colors.line, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.shader_gallery_empty),
                color = colors.text3,
                fontFamily = SpaceGrotesk,
                fontSize = 12.sp,
            )
        }
    } else {
        val selectedStableKey = remember(entries, stagedFilter, stagedSlangpPath) {
            resolveSelectedGalleryKey(entries, stagedFilter, stagedSlangpPath)
        }
        LazyColumn(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(if (compactCards) 5.dp else 6.dp),
        ) {
            items(entries, key = { it.stableKey }) { entry ->
                val selected = entry.stableKey == selectedStableKey
                when (entry) {
                    is GalleryEntry.BuiltinFilter -> {
                        val def = entry.def
                        val locked = def.mode == NativeCore.FILTER_FSR3 && isMaxPerformance
                        ShaderGalleryItemRow(
                            title = stringResource(def.titleRes),
                            subtitle = stringResource(def.descRes),
                            badge = stringResource(R.string.shader_cat_builtin),
                            selected = selected,
                            locked = locked,
                            compact = compactCards,
                            onClick = {
                                if (!locked) {
                                    onSelectBuiltinFilter(def.mode)
                                }
                            },
                        )
                    }
                    is GalleryEntry.SlangpPreset -> {
                        val p = entry.preset
                        val badgeText = if (p.isBuiltIn) ".slangp" else stringResource(R.string.shader_cat_custom_short)
                        ShaderGalleryItemRow(
                            title = p.localizedName(),
                            subtitle = p.localizedDescription(),
                            badge = badgeText,
                            selected = selected,
                            locked = false,
                            compact = compactCards,
                            onClick = { onSelectSlangpPreset(p) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShaderGalleryItemRow(
    title: String,
    subtitle: String,
    badge: String,
    selected: Boolean,
    locked: Boolean,
    compact: Boolean,
    onClick: () -> Unit,
) {
    val colors = watermelon
    val rowSrc = remember(title) { MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) colors.greenDim else colors.surface2)
            .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(10.dp))
            .stormTvFocusRing(rowSrc, shape = RoundedCornerShape(10.dp))
            .clickable(interactionSource = rowSrc, indication = LocalIndication.current, enabled = !locked, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = if (compact) 8.dp else 9.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = title,
                    color = when {
                        locked -> colors.text3
                        selected -> colors.green
                        else -> colors.text
                    },
                    fontFamily = SpaceGrotesk,
                    fontSize = if (compact) 12.5.sp else 13.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(colors.bg)
                        .border(1.dp, colors.line, RoundedCornerShape(5.dp))
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = badge,
                        color = colors.text3,
                        fontFamily = WatermelonMono,
                        fontSize = 9.sp,
                    )
                }
            }
            if (subtitle.isNotBlank()) {
                Spacer(Modifier.height(if (compact) 1.dp else 2.dp))
                Text(
                    text = subtitle,
                    color = colors.text2,
                    fontFamily = SpaceGrotesk,
                    fontSize = if (compact) 10.5.sp else 11.sp,
                    lineHeight = if (compact) 13.sp else 14.sp,
                    maxLines = if (compact) 1 else 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        when {
            locked -> Icon(Icons.Filled.Lock, contentDescription = null, tint = colors.text3, modifier = Modifier.size(16.dp))
            selected -> Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(colors.green),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(13.dp))
            }
        }
    }
}

@Composable
private fun ShaderGalleryActionFooter(
    onCancel: () -> Unit,
    onApply: () -> Unit,
    buttonHeight: Int = 42,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .height(buttonHeight.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.green)
                .clickable(onClick = onApply),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.apply),
                color = Color.Black,
                fontFamily = SpaceGrotesk,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun ShaderGalleryTopBar(
    subtitle: String,
    showCloseButton: Boolean,
    onDismiss: () -> Unit,
    heightDp: Int = 46,
) {
    val colors = watermelon
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(heightDp.dp)
            .background(colors.surface)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(colors.greenDim)
                .border(1.dp, colors.green.copy(alpha = 0.5f), RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.AutoFixHigh,
                contentDescription = null,
                tint = colors.green,
                modifier = Modifier.size(16.dp),
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.shader_gallery_title),
                color = colors.text,
                fontFamily = SpaceGrotesk,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                color = colors.text2,
                fontFamily = WatermelonMono,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (showCloseButton) {
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.surface2)
                    .border(1.dp, colors.line, RoundedCornerShape(8.dp))
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.close),
                    tint = colors.text2,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
fun StormShaderGalleryInlineContent(
    stagedFilter: Int,
    stagedSlangpPath: String,
    isMaxPerformance: Boolean,
    liveFrameBitmap: Bitmap? = null,
    initialCategory: ShaderGalleryCategory = ShaderGalleryCategory.ALL,
    onSelectBuiltinFilter: (Int) -> Unit,
    onSelectSlangpPreset: (RetroArchShaderPreset) -> Unit,
    modifier: Modifier = Modifier,
) {
    val catalog = rememberShaderGalleryCatalogState(
        stagedFilter = stagedFilter,
        stagedSlangpPath = stagedSlangpPath,
        isMaxPerformance = isMaxPerformance,
        initialCategory = initialCategory,
        onSelectSlangpPreset = onSelectSlangpPreset,
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ShaderBeforeAfterPreviewCard(
            filterMode = stagedFilter,
            slangpPath = stagedSlangpPath,
            activeLabel = catalog.activeLabel,
            liveFrameBitmap = liveFrameBitmap,
        )

        ShaderSearchAndImportRow(
            searchQuery = catalog.searchQuery,
            onSearchQueryChange = catalog.onSearchQueryChange,
            onImportFile = catalog.onImportFile,
            onImportFolder = catalog.onImportFolder,
        )

        ShaderCategoryChipStrip(
            activeCategory = catalog.activeCategory,
            onSelectCategory = catalog.onCategoryChange,
        )

        ShaderGalleryEntriesList(
            entries = catalog.filteredEntries,
            stagedFilter = stagedFilter,
            stagedSlangpPath = stagedSlangpPath,
            isMaxPerformance = isMaxPerformance,
            compactCards = false,
            onSelectBuiltinFilter = onSelectBuiltinFilter,
            onSelectSlangpPreset = onSelectSlangpPreset,
            modifier = Modifier.heightIn(min = 120.dp, max = 260.dp),
        )
    }
}

@Composable
fun StormShaderGalleryDialog(
    initialSystem: ConsoleSystem = ConsoleSystem.NES,
    showSystemTabs: Boolean = false,
    initialCategory: ShaderGalleryCategory = ShaderGalleryCategory.ALL,
    liveFrameBitmap: Bitmap? = null,
    onApplied: ((ConsoleSystem, Int, String) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    val config = LocalConfiguration.current
    val isLandscape = config.screenWidthDp > config.screenHeightDp

    var activeSystem by remember(initialSystem) { mutableStateOf(initialSystem) }
    val coreCfg = NesPrefs.coreConfigState.value
    val isMaxPerf = NesPrefs.getEffectiveOptimizationProfile() == NativeCore.OPT_PERFORMANCE ||
        coreCfg.optimizationProfile == NativeCore.OPT_PERFORMANCE

    val initialProfile = remember(activeSystem) { NesPrefs.getOverlayProfile(activeSystem) }
    var stagedFilter by remember(activeSystem) {
        mutableIntStateOf(
            if (initialProfile.retroArchShaderPath.isBlank()) coreCfg.videoFilter else initialProfile.shaderOverlay,
        )
    }
    var stagedSlangpPath by remember(activeSystem) { mutableStateOf(initialProfile.retroArchShaderPath) }

    val catalog = rememberShaderGalleryCatalogState(
        stagedFilter = stagedFilter,
        stagedSlangpPath = stagedSlangpPath,
        isMaxPerformance = isMaxPerf,
        initialCategory = initialCategory,
        onSelectSlangpPreset = { preset -> stagedSlangpPath = preset.path },
    )

    val applySelection: () -> Unit = {
        NesPrefs.updateOverlayProfile(activeSystem) {
            it.copy(
                shaderOverlay = stagedFilter,
                retroArchShaderPath = stagedSlangpPath,
            )
        }
        if (stagedSlangpPath.isBlank()) {
            NesPrefs.updateCoreConfig { it.copy(videoFilter = stagedFilter) }
        }
        val playable = ShaderRepository.resolvePlayableSlangpPath(context, stagedSlangpPath)
        runCatching { NativeCore.nativeSetRetroArchShader(playable) }
        onApplied?.invoke(activeSystem, stagedFilter, stagedSlangpPath)
        onDismiss()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        StormDialogImmersiveEffect()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.bg)
                .stormAllSystemBarsPadding(),
        ) {
            if (isLandscape) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = stormModalBackBarReservedHeight()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .weight(0.44f)
                            .padding(vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, colors.line, RoundedCornerShape(10.dp)),
                        ) {
                            ShaderGalleryTopBar(
                                subtitle = activeSystem.label,
                                showCloseButton = false,
                                onDismiss = onDismiss,
                                heightDp = 42,
                            )
                        }
                        if (showSystemTabs) {
                            ShaderPlatformChipStrip(
                                activeSystem = activeSystem,
                                onSelectSystem = { activeSystem = it },
                            )
                        }
                        ShaderBeforeAfterPreviewCard(
                            filterMode = stagedFilter,
                            slangpPath = stagedSlangpPath,
                            activeLabel = catalog.activeLabel,
                            liveFrameBitmap = liveFrameBitmap,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            previewHeight = null,
                            fillPreviewHeight = true,
                            compactHeader = true,
                        )
                        ShaderGalleryActionFooter(
                            onCancel = onDismiss,
                            onApply = applySelection,
                            buttonHeight = 40,
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(0.56f)
                            .padding(vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ShaderSearchAndImportRow(
                            searchQuery = catalog.searchQuery,
                            onSearchQueryChange = catalog.onSearchQueryChange,
                            onImportFile = catalog.onImportFile,
                            onImportFolder = catalog.onImportFolder,
                        )
                        ShaderCategoryChipStrip(
                            activeCategory = catalog.activeCategory,
                            onSelectCategory = catalog.onCategoryChange,
                        )
                        ShaderGalleryEntriesList(
                            entries = catalog.filteredEntries,
                            stagedFilter = stagedFilter,
                            stagedSlangpPath = stagedSlangpPath,
                            isMaxPerformance = isMaxPerf,
                            compactCards = true,
                            onSelectBuiltinFilter = { mode ->
                                stagedFilter = mode
                                stagedSlangpPath = ""
                            },
                            onSelectSlangpPreset = { preset ->
                                stagedSlangpPath = preset.path
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                        )
                    }
                }
            } else {
                val previewCanvasHeight = (config.screenHeightDp * 0.17f).dp.coerceIn(124.dp, 144.dp)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = stormModalBackBarReservedHeight()),
                ) {
                    ShaderGalleryTopBar(
                        subtitle = activeSystem.label,
                        showCloseButton = false,
                        onDismiss = onDismiss,
                        heightDp = 46,
                    )
                    Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        if (showSystemTabs) {
                            ShaderPlatformChipStrip(
                                activeSystem = activeSystem,
                                onSelectSystem = { activeSystem = it },
                            )
                        }
                        ShaderBeforeAfterPreviewCard(
                            filterMode = stagedFilter,
                            slangpPath = stagedSlangpPath,
                            activeLabel = catalog.activeLabel,
                            liveFrameBitmap = liveFrameBitmap,
                            previewHeight = previewCanvasHeight,
                            fillPreviewHeight = false,
                            compactHeader = true,
                        )
                        ShaderSearchAndImportRow(
                            searchQuery = catalog.searchQuery,
                            onSearchQueryChange = catalog.onSearchQueryChange,
                            onImportFile = catalog.onImportFile,
                            onImportFolder = catalog.onImportFolder,
                        )
                        ShaderCategoryChipStrip(
                            activeCategory = catalog.activeCategory,
                            onSelectCategory = catalog.onCategoryChange,
                        )
                        ShaderGalleryEntriesList(
                            entries = catalog.filteredEntries,
                            stagedFilter = stagedFilter,
                            stagedSlangpPath = stagedSlangpPath,
                            isMaxPerformance = isMaxPerf,
                            compactCards = true,
                            onSelectBuiltinFilter = { mode ->
                                stagedFilter = mode
                                stagedSlangpPath = ""
                            },
                            onSelectSlangpPreset = { preset ->
                                stagedSlangpPath = preset.path
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                        )
                    }

                    Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
                    ShaderGalleryActionFooter(
                        onCancel = onDismiss,
                        onApply = applySelection,
                        buttonHeight = 42,
                        modifier = Modifier
                            .background(colors.surface)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .stormHorizontalSafePadding()
                    .padding(bottom = StormBackButtonBottomPadding),
                contentAlignment = Alignment.Center,
            ) {
                UnifiedBackButton(onClick = onDismiss)
            }
        }
    }
}
