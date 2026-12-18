package com.stormnes.emulator.ui.common

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.DropdownMenu
import androidx.compose.material.DropdownMenuItem
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormnes.emulator.R
import com.stormnes.emulator.model.ConsoleSystem
import com.stormnes.emulator.ui.theme.SpaceGrotesk
import com.stormnes.emulator.ui.theme.WatermelonMono
import com.stormnes.emulator.ui.theme.watermelon

@DrawableRes
fun platformIconRes(system: ConsoleSystem): Int = when (system) {
    ConsoleSystem.NES -> R.drawable.ic_plat_nes
    ConsoleSystem.FAMICOM -> R.drawable.ic_plat_famicom
    ConsoleSystem.FDS -> R.drawable.ic_plat_fds
    ConsoleSystem.DENDY -> R.drawable.ic_plat_dendy
    ConsoleSystem.VS_SYSTEM -> R.drawable.ic_plat_vs_system
    ConsoleSystem.PLAYCHOICE10 -> R.drawable.ic_plat_playchoice10
    ConsoleSystem.NESMAKER -> R.drawable.ic_plat_nesmaker
}

data class StormDropdownOption<T>(
    val key: T,
    val label: String,
    @DrawableRes val iconRes: Int? = null,
    val count: Int? = null,
    val vectorIcon: ImageVector? = null,
)

@Composable
fun <T> StormIconDropdown(
    selected: T,
    options: List<StormDropdownOption<T>>,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    accentColor: Color = watermelon.green,
    compact: Boolean = false,
) = StormOptionDropdown(
    selectedKey = selected,
    options = options,
    onSelect = onSelect,
    modifier = modifier,
    highlighted = highlighted,
    accentColor = accentColor,
    compact = compact,
)

@Composable
fun <T> StormOptionDropdown(
    selectedKey: T,
    options: List<StormDropdownOption<T>>,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    accentColor: Color = watermelon.green,
    compact: Boolean = false,
) {
    val colors = watermelon
    var expanded by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val active = options.firstOrNull { it.key == selectedKey } ?: options.firstOrNull()
    val shape = RoundedCornerShape(if (compact) 10.dp else 12.dp)
    val bgColor = when {
        highlighted -> accentColor.copy(alpha = if (colors.isDark) 0.16f else 0.14f)
        colors.isDark -> colors.surface2
        else -> colors.surface3
    }
    val borderColor = when {
        isFocused -> Color(0xFF00E5FF)
        highlighted -> accentColor
        else -> colors.line
    }
    val borderWidth = if (isFocused) 2.dp else if (highlighted) 1.25.dp else 1.dp

    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (compact) 34.dp else 40.dp)
                .clip(shape)
                .background(bgColor)
                .border(borderWidth, borderColor, shape)
                .clickable(interactionSource = interactionSource, indication = null) {
                    if (options.isNotEmpty()) expanded = true
                }
                .padding(horizontal = if (compact) 9.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            if (active?.iconRes != null) {
                Image(
                    painter = painterResource(active.iconRes),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(if (compact) 18.dp else 20.dp)
                        .clip(RoundedCornerShape(4.dp)),
                )
                Spacer(Modifier.width(if (compact) 6.dp else 8.dp))
            } else if (active?.vectorIcon != null) {
                Icon(
                    imageVector = active.vectorIcon,
                    contentDescription = null,
                    tint = Color(0xFF00E5FF),
                    modifier = Modifier.size(if (compact) 17.dp else 19.dp),
                )
                Spacer(Modifier.width(if (compact) 6.dp else 8.dp))
            }
            Text(
                text = active?.label.orEmpty(),
                color = if (highlighted) accentColor else colors.text,
                fontFamily = SpaceGrotesk,
                fontSize = if (compact) 11.5.sp else 12.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 6.dp),
            )
            if (active?.count != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors.surface)
                        .border(0.8.dp, colors.line, RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = active.count.toString(),
                        color = if (highlighted) accentColor else colors.text2,
                        fontFamily = WatermelonMono,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.width(6.dp))
            }
            Icon(
                imageVector = Icons.Filled.KeyboardArrowDown,
                contentDescription = null,
                tint = if (highlighted) accentColor else colors.text2,
                modifier = Modifier
                    .size(if (compact) 17.dp else 19.dp)
                    .graphicsLayer { rotationZ = if (expanded) 180f else 0f },
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier
                .background(colors.surface)
                .widthIn(min = 210.dp)
                .heightIn(max = 380.dp),
        ) {
            StormPopupImmersiveEffect()
            options.forEach { opt ->
                val isSelected = opt.key == selectedKey
                DropdownMenuItem(
                    onClick = {
                        expanded = false
                        onSelect(opt.key)
                    },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        if (opt.iconRes != null) {
                            Image(
                                painter = painterResource(opt.iconRes),
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                            )
                            Spacer(Modifier.width(9.dp))
                        } else if (opt.vectorIcon != null) {
                            Icon(
                                imageVector = opt.vectorIcon,
                                contentDescription = null,
                                tint = if (isSelected) Color(0xFF00E5FF) else colors.text2,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(9.dp))
                        }
                        Text(
                            text = opt.label,
                            color = if (isSelected) Color(0xFF00E5FF) else colors.text,
                            fontFamily = SpaceGrotesk,
                            fontSize = 12.5.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                        )
                        if (opt.count != null) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(colors.surface2)
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = opt.count.toString(),
                                    color = if (isSelected) Color(0xFF00E5FF) else colors.text2,
                                    fontFamily = WatermelonMono,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = Color(0xFF00E5FF),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StormPlatformDropdown(
    selectedSystem: ConsoleSystem,
    onSelectSystem: (ConsoleSystem) -> Unit,
    modifier: Modifier = Modifier,
    counts: Map<ConsoleSystem, Int>? = null,
    compact: Boolean = false,
) {
    val options = remember(counts) {
        ConsoleSystem.entries.map { sys ->
            StormDropdownOption(
                key = sys,
                label = sys.fullName,
                iconRes = platformIconRes(sys),
                count = counts?.get(sys),
            )
        }
    }
    StormOptionDropdown(
        selectedKey = selectedSystem,
        options = options,
        onSelect = onSelectSystem,
        modifier = modifier,
        highlighted = false,
        compact = compact,
    )
}
