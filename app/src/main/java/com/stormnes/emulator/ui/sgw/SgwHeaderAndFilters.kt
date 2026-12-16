package com.stormnes.emulator.ui.sgw

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.remember
import com.stormnes.emulator.ui.common.stormTvFocusRing
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormnes.emulator.R
import com.stormnes.emulator.sgw.SgwCatalogSnapshot
import com.stormnes.emulator.sgw.SgwDownloadProgress
import com.stormnes.emulator.sgw.SgwEntryStatus
import com.stormnes.emulator.sgw.SgwGameEntry
import com.stormnes.emulator.sgw.SgwUpdateCandidate
import com.stormnes.emulator.ui.common.StormBottomBackBar
import com.stormnes.emulator.ui.common.StormDropdownOption
import com.stormnes.emulator.ui.common.StormOptionDropdown
import com.stormnes.emulator.ui.common.StormPillPalette
import com.stormnes.emulator.ui.common.WatermelonRowSeparator
import com.stormnes.emulator.ui.common.bouncingClickable
import com.stormnes.emulator.ui.common.stormHorizontalSafePadding
import com.stormnes.emulator.ui.common.stormTopSystemBarPadding
import com.stormnes.emulator.ui.theme.Manrope
import com.stormnes.emulator.ui.theme.WatermelonMono
import com.stormnes.emulator.ui.theme.watermelon
internal sealed interface SgwStatusFilter {
    data object ALL : SgwStatusFilter
    data object STORM_TEAM : SgwStatusFilter
    data object TRANSLATIONS : SgwStatusFilter
    data object INSTALLED : SgwStatusFilter
    data class TEAM(val name: String) : SgwStatusFilter
}

internal enum class SgwRegionFilter(val code: String?, val fixedLabel: String? = null) {
    ALL(null),
    US("US"),
    EU("EU"),
    JP("JP"),
    WW("WW"),
    BRA("BR", "BRA"),
    KOR("KR", "KOR"),
}

internal enum class SgwSortMode(val labelRes: Int) {
    NAME_ASC(R.string.sgw_sort_name_asc),
    NAME_DESC(R.string.sgw_sort_name_desc),
    UPDATES_FIRST(R.string.sgw_sort_updates_first),
    INSTALLED_FIRST(R.string.sgw_sort_installed_first),
    TRANSLATIONS_FIRST(R.string.sgw_sort_translations_first),
    SIZE_DESC(R.string.sgw_sort_size_desc),
    SIZE_ASC(R.string.sgw_sort_size_asc),
}

internal data class SgwDisplayItem(
    val key: String,
    val entry: SgwGameEntry,
    val installStatus: SgwEntryStatus,
    val updateCandidate: SgwUpdateCandidate?,
)

@Composable
internal fun SgwHeaderBar(
    snapshot: SgwCatalogSnapshot,
    isLoading: Boolean,
    downloadProgress: SgwDownloadProgress?,
    totalCatalogCount: Int,
    refreshRotation: Float,
    onRefresh: () -> Unit,
) {
    val colors = watermelon
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .stormTopSystemBarPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .stormHorizontalSafePadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surface2)
                    .border(1.dp, colors.line, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.CloudDownload,
                    contentDescription = null,
                    tint = colors.green,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.sgw_store_title),
                    color = colors.text,
                    fontFamily = Manrope,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitleText = when {
                    downloadProgress != null -> {
                        val pct = if (downloadProgress.totalBytes > 0L) {
                            ((downloadProgress.downloadedBytes * 100L) / downloadProgress.totalBytes)
                                .toInt().coerceIn(0, 100)
                        } else null
                        if (pct != null) {
                            "${downloadProgress.statusText}: $pct% (${downloadProgress.title})"
                        } else {
                            "${downloadProgress.statusText}: ${downloadProgress.title}"
                        }
                    }
                    totalCatalogCount > 0 -> stringResource(
                        R.string.sgw_catalog_count_summary,
                        totalCatalogCount,
                        snapshot.nesGames.size,
                        snapshot.famicomGames.size,
                        snapshot.fdsGames.size,
                    )
                    else -> stringResource(R.string.sgw_store_subtitle)
                }
                Text(
                    text = subtitleText,
                    color = if (downloadProgress != null) colors.green else colors.text2,
                    fontFamily = Manrope,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            val refreshSrc = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surface2)
                    .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                    .stormTvFocusRing(refreshSrc, shape = RoundedCornerShape(10.dp))
                    .bouncingClickable(interactionSource = refreshSrc, enabled = !isLoading, onClick = onRefresh),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = stringResource(R.string.retry),
                    tint = if (isLoading) colors.green else colors.text,
                    modifier = Modifier
                        .size(18.dp)
                        .graphicsLayer { rotationZ = if (isLoading) refreshRotation else 0f },
                )
            }
        }
        WatermelonRowSeparator()
    }
}

@Composable
internal fun SgwSearchAndFilterBar(
    snapshot: SgwCatalogSnapshot,
    selectedTab: SgwStoreTab,
    searchQuery: String,
    statusFilter: SgwStatusFilter,
    regionFilter: SgwRegionFilter,
    otherTranslatorTeams: List<String> = emptyList(),
    allTabEntriesCount: Int,
    pills: StormPillPalette,
    onSearchChange: (String) -> Unit,
    onSelectTab: (SgwStoreTab) -> Unit,
    onStatusFilterChange: (SgwStatusFilter) -> Unit,
    onRegionFilterChange: (SgwRegionFilter) -> Unit,
) {
    val colors = watermelon
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 7.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surface)
            .border(1.dp, colors.line, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Filled.Search,
            contentDescription = null,
            tint = colors.green,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (searchQuery.isEmpty()) {
                Text(
                    text = stringResource(R.string.sgw_search_hint),
                    color = colors.text3,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                singleLine = true,
                textStyle = TextStyle(color = colors.text, fontSize = 13.sp),
                cursorBrush = SolidColor(colors.green),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (searchQuery.isNotEmpty()) {
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = null,
                tint = colors.text3,
                modifier = Modifier
                    .size(18.dp)
                    .clickable { onSearchChange("") },
            )
        }
    }

    // Dropdown Selectors: Platform/Section + Status + Region (ZERO horizontal scroll strips)
    val tabOptions = listOf(
        StormDropdownOption(SgwStoreTab.ALL, stringResource(R.string.sgw_filter_all), SgwPlatformIcons.iconResForTab(SgwStoreTab.ALL), allTabEntriesCount),
        StormDropdownOption(SgwStoreTab.NES, stringResource(R.string.sgw_tab_nes), SgwPlatformIcons.iconResForTab(SgwStoreTab.NES), snapshot.nesGames.size),
        StormDropdownOption(SgwStoreTab.FAMICOM, stringResource(R.string.sgw_tab_famicom), SgwPlatformIcons.iconResForTab(SgwStoreTab.FAMICOM), snapshot.famicomGames.size),
        StormDropdownOption(SgwStoreTab.FDS, stringResource(R.string.sgw_tab_fds), SgwPlatformIcons.iconResForTab(SgwStoreTab.FDS), snapshot.fdsGames.size),
        StormDropdownOption(SgwStoreTab.DENDY, stringResource(R.string.sgw_tab_dendy), SgwPlatformIcons.iconResForTab(SgwStoreTab.DENDY), snapshot.dendyGames.size),
        StormDropdownOption(SgwStoreTab.VS_SYSTEM, stringResource(R.string.sgw_tab_vs), SgwPlatformIcons.iconResForTab(SgwStoreTab.VS_SYSTEM), snapshot.vsSystemGames.size),
        StormDropdownOption(SgwStoreTab.PLAYCHOICE10, stringResource(R.string.sgw_tab_pc10), SgwPlatformIcons.iconResForTab(SgwStoreTab.PLAYCHOICE10), snapshot.playChoice10Games.size),
        StormDropdownOption(SgwStoreTab.NESMAKER, stringResource(R.string.sgw_tab_nesmaker), SgwPlatformIcons.iconResForTab(SgwStoreTab.NESMAKER), snapshot.nesmakerGames.size),
        StormDropdownOption(SgwStoreTab.TRANSLATIONS, stringResource(R.string.sgw_tab_translations), SgwPlatformIcons.iconResForTab(SgwStoreTab.TRANSLATIONS), snapshot.translations.size),
        StormDropdownOption(SgwStoreTab.UPDATES, stringResource(R.string.sgw_tab_updates, snapshot.updates.size), R.drawable.ic_cat_all_games, snapshot.updates.size),
    )
    val teamOptions = remember(otherTranslatorTeams, statusFilter) {
        val list = LinkedHashSet(otherTranslatorTeams)
        if (statusFilter is SgwStatusFilter.TEAM) list.add(statusFilter.name)
        list.map { teamName ->
            val flt: SgwStatusFilter = SgwStatusFilter.TEAM(teamName)
            StormDropdownOption(flt, teamName, SgwPlatformIcons.iconResForSourceFilter(flt))
        }
    }
    val statusOptions: List<StormDropdownOption<SgwStatusFilter>> = listOf<StormDropdownOption<SgwStatusFilter>>(
        StormDropdownOption(
            SgwStatusFilter.ALL,
            stringResource(R.string.sgw_filter_all),
            SgwPlatformIcons.iconResForSourceFilter(SgwStatusFilter.ALL),
        ),
        StormDropdownOption(
            SgwStatusFilter.STORM_TEAM,
            "STORM TEAM",
            SgwPlatformIcons.iconResForSourceFilter(SgwStatusFilter.STORM_TEAM),
        ),
        StormDropdownOption(
            SgwStatusFilter.TRANSLATIONS,
            stringResource(R.string.sgw_filter_translations),
            SgwPlatformIcons.iconResForSourceFilter(SgwStatusFilter.TRANSLATIONS),
        ),
        StormDropdownOption(
            SgwStatusFilter.INSTALLED,
            stringResource(R.string.sgw_filter_installed),
            SgwPlatformIcons.iconResForSourceFilter(SgwStatusFilter.INSTALLED),
        ),
    ) + teamOptions
    val regionOptions = SgwRegionFilter.entries.map { reg ->
        val label = when (reg) {
            SgwRegionFilter.ALL -> stringResource(R.string.sgw_filter_region_all)
            SgwRegionFilter.US -> stringResource(R.string.region_usa)
            SgwRegionFilter.EU -> stringResource(R.string.region_europe)
            SgwRegionFilter.JP -> stringResource(R.string.region_japan)
            SgwRegionFilter.WW -> stringResource(R.string.region_world)
            SgwRegionFilter.BRA, SgwRegionFilter.KOR -> reg.fixedLabel ?: reg.name
        }
        StormDropdownOption(reg, label, SgwPlatformIcons.iconResForRegion(reg.code))
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        StormOptionDropdown(
            selectedKey = selectedTab,
            options = tabOptions,
            onSelect = onSelectTab,
            highlighted = selectedTab != SgwStoreTab.ALL,
            accentColor = if (selectedTab == SgwStoreTab.VS_SYSTEM) pills.purpleText else colors.green,
            compact = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StormOptionDropdown(
                selectedKey = statusFilter,
                options = statusOptions,
                onSelect = onStatusFilterChange,
                highlighted = statusFilter != SgwStatusFilter.ALL,
                accentColor = colors.green,
                compact = true,
                modifier = Modifier.weight(1f),
            )
            StormOptionDropdown(
                selectedKey = regionFilter,
                options = regionOptions,
                onSelect = onRegionFilterChange,
                highlighted = regionFilter != SgwRegionFilter.ALL,
                accentColor = colors.green,
                compact = true,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
internal fun SgwFilterChip(
    label: String,
    selected: Boolean,
    @DrawableRes iconRes: Int? = null,
    onClick: () -> Unit,
) {
    val colors = watermelon
    val chipSrc = remember(label) { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .height(32.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) colors.greenDim else colors.surface)
            .border(
                1.dp,
                if (selected) colors.green else colors.line,
                RoundedCornerShape(16.dp),
            )
            .stormTvFocusRing(chipSrc, shape = RoundedCornerShape(16.dp))
            .clickable(interactionSource = chipSrc, indication = LocalIndication.current, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (iconRes != null) {
                Image(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(16.dp).clip(RoundedCornerShape(4.dp)),
                )
            }
            Text(
                text = label,
                color = if (selected) colors.green else colors.text2,
                fontFamily = Manrope,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 11.5.sp,
                maxLines = 1,
            )
        }
    }
}

@Composable
internal fun SgwBottomSortBar(
    sortMode: SgwSortMode,
    hasActiveFilter: Boolean,
    shownCount: Int,
    totalCount: Int,
    onOpenSort: () -> Unit,
    onResetFilters: () -> Unit,
    onBack: () -> Unit,
) {
    val colors = watermelon
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface),
    ) {
        WatermelonRowSeparator()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .stormHorizontalSafePadding()
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val sortSrc = remember { MutableInteractionSource() }
            Row(
                modifier = Modifier
                    .height(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.surface2)
                    .border(1.dp, colors.line, RoundedCornerShape(8.dp))
                    .stormTvFocusRing(sortSrc, shape = RoundedCornerShape(8.dp))
                    .clickable(interactionSource = sortSrc, indication = LocalIndication.current) { onOpenSort() }
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.FilterList,
                    contentDescription = null,
                    tint = colors.green,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = stringResource(sortMode.labelRes),
                    color = colors.green,
                    fontFamily = Manrope,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }

            if (hasActiveFilter) {
                val resetSrc = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .height(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.surface2)
                        .border(1.dp, colors.line, RoundedCornerShape(8.dp))
                        .stormTvFocusRing(resetSrc, shape = RoundedCornerShape(8.dp))
                        .clickable(interactionSource = resetSrc, indication = LocalIndication.current, onClick = onResetFilters)
                        .padding(horizontal = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.sgw_reset_filters),
                        color = colors.text2,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            Text(
                text = stringResource(
                    R.string.sgw_shown_count_fmt,
                    shownCount,
                    totalCount,
                ),
                color = colors.text2,
                fontFamily = WatermelonMono,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        StormBottomBackBar(
            onBack = onBack,
            backgroundColor = colors.bg,
            showDivider = true,
            applyNavigationBarPadding = true,
        )
    }
}

@Composable
internal fun SgwEmptyState(
    text: String,
    actionLabel: String?,
    isDestructiveAction: Boolean = false,
    onAction: () -> Unit,
) {
    val colors = watermelon
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.CloudDownload,
            contentDescription = null,
            tint = colors.text3,
            modifier = Modifier.size(40.dp),
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = text,
            color = colors.text2,
            fontSize = 13.5.sp,
            textAlign = TextAlign.Center,
        )
        if (!actionLabel.isNullOrBlank()) {
            Spacer(Modifier.height(14.dp))
            val btnBg = if (isDestructiveAction) colors.red else colors.greenDim
            val btnBorder = if (isDestructiveAction) colors.red else colors.green
            val btnFg = if (isDestructiveAction) Color.White else colors.green
            val ctaSrc = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(btnBg)
                    .border(1.dp, btnBorder, RoundedCornerShape(10.dp))
                    .stormTvFocusRing(ctaSrc, shape = RoundedCornerShape(10.dp))
                    .clickable(interactionSource = ctaSrc, indication = LocalIndication.current, onClick = onAction)
                    .padding(horizontal = 18.dp, vertical = 9.dp),
            ) {
                Text(
                    text = actionLabel,
                    color = btnFg,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                )
            }
        }
    }
}
