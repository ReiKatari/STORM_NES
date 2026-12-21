@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.stormnes.emulator.ui.ra

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.CircularProgressIndicator
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Warning
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.stormnes.emulator.R
import com.stormnes.emulator.data.NesPrefs
import com.stormnes.emulator.data.RaAchievementBadge
import com.stormnes.emulator.data.RaGameSession
import com.stormnes.emulator.ui.common.GamepadHint
import com.stormnes.emulator.ui.common.GamepadHintsFooter
import com.stormnes.emulator.ui.common.StormDialogImmersiveEffect
import com.stormnes.emulator.ui.common.StormRequestInitialFocus
import com.stormnes.emulator.ui.common.UnifiedBackButton
import com.stormnes.emulator.ui.common.stormHorizontalSafePadding
import com.stormnes.emulator.ui.common.stormTopSystemBarPadding
import com.stormnes.emulator.ui.common.stormTvFocusRing
import com.stormnes.emulator.ui.theme.SpaceGrotesk
import com.stormnes.emulator.ui.theme.WatermelonColors
import com.stormnes.emulator.ui.theme.WatermelonMono
import com.stormnes.emulator.ui.theme.watermelon
import androidx.compose.ui.platform.LocalResources
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
@Composable
fun WatermelonAchievementCard(
    achievement: RaAchievementBadge,
    measured: RaMeasuredProgress? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    val unlocked = achievement.unlocked || achievement.unlockedCasual || achievement.unlockedHardcore
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(13.dp)

    Row(
        modifier = modifier
            .clip(shape)
            .background(if (isFocused) colors.surface3 else colors.surface2)
            .stormTvFocusRing(interactionSource, shape = shape)
            .clickable(interactionSource = interactionSource, indication = LocalIndication.current, onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 11.dp),
    ) {
        AchievementBadgeBox(
            badgeUrl = achievement.badgeUrl,
            unlocked = unlocked,
            size = 42.dp,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = achievement.title,
                    color = if (unlocked) colors.text else colors.text2,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (achievement.isUnofficial) {
                    Spacer(Modifier.width(8.dp))
                    UnofficialBadge()
                }
                if (achievement.type.equals("missable", ignoreCase = true)) {
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Filled.Warning,
                        contentDescription = stringResource(R.string.ra_tab_missable),
                        tint = WatermelonColors.gold,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
            Text(
                text = achievement.description,
                color = colors.text3,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
            if (!unlocked && measured != null && measured.target > 0L) {
                val frac = (measured.value.toFloat() / measured.target.toFloat()).coerceIn(0f, 1f)
                val progressText = measured.formatted.ifBlank { "${measured.value}/${measured.target}" }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 7.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(colors.surface3),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(frac)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(colors.green),
                        )
                    }
                    Spacer(Modifier.width(9.dp))
                    Text(
                        text = progressText,
                        color = colors.text3,
                        fontFamily = WatermelonMono,
                        fontSize = 9.sp,
                    )
                }
            }
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = achievement.points.toString(),
            color = WatermelonColors.gold,
            fontFamily = WatermelonMono,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun UnofficialBadge() {
    Text(
        text = stringResource(R.string.ra_unofficial_short).uppercase(),
        color = WatermelonColors.gold,
        fontFamily = WatermelonMono,
        fontSize = 7.5.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.5.sp,
        modifier = Modifier
            .border(1.dp, WatermelonColors.gold, RoundedCornerShape(4.dp))
            .padding(horizontal = 5.dp, vertical = 1.dp),
    )
}

@Composable
private fun AchievementBadgeBox(
    badgeUrl: String,
    unlocked: Boolean,
    size: Dp,
) {
    val colors = watermelon
    val shape = RoundedCornerShape((size.value * 0.24f).dp)
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(colors.surface3)
            .border(1.dp, colors.line, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (badgeUrl.isNotBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(badgeUrl)
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                imageVector = if (unlocked) Icons.Filled.EmojiEvents else Icons.Filled.Lock,
                contentDescription = null,
                tint = if (unlocked) WatermelonColors.gold else colors.text3,
                modifier = Modifier.size(size * 0.5f),
            )
        }
    }
}

@Composable
fun AchievementDetailOverlay(
    achievement: RaAchievementBadge,
    measured: RaMeasuredProgress? = null,
    onClose: () -> Unit,
) {
    val colors = watermelon
    val unlocked = achievement.unlocked || achievement.unlockedCasual || achievement.unlockedHardcore

    BackHandler { onClose() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xE6080709))
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && (event.key == Key.ButtonB || event.key == Key.Back)) {
                    onClose()
                    true
                } else {
                    false
                }
            }
            .pointerInput(Unit) { detectTapGestures { onClose() } },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .padding(24.dp)
                .widthIn(max = 400.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(colors.surface)
                .border(1.dp, colors.line, RoundedCornerShape(18.dp))
                .pointerInput(Unit) { detectTapGestures { } }
                .padding(horizontal = 22.dp, vertical = 22.dp),
        ) {
            AchievementBadgeBox(
                badgeUrl = achievement.badgeUrl,
                unlocked = unlocked,
                size = 84.dp,
            )
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = achievement.title,
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (achievement.isUnofficial) {
                    Spacer(Modifier.width(8.dp))
                    UnofficialBadge()
                }
            }
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val statusText = stringResource(if (unlocked) R.string.ra_tab_unlocked else R.string.ra_tab_locked)
                Box(
                    Modifier
                        .size(7.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (unlocked) colors.green else colors.text3),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = statusText.uppercase(),
                    color = if (unlocked) colors.green else colors.text3,
                    fontFamily = WatermelonMono,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.6.sp,
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "- ${achievement.points}",
                    color = WatermelonColors.gold,
                    fontFamily = WatermelonMono,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.ra_points).uppercase(),
                    color = WatermelonColors.gold,
                    fontFamily = WatermelonMono,
                    fontSize = 8.sp,
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = achievement.description,
                color = colors.text2,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                textAlign = TextAlign.Center,
            )
            if (!unlocked && measured != null && measured.target > 0L) {
                val frac = (measured.value.toFloat() / measured.target.toFloat()).coerceIn(0f, 1f)
                val progressText = measured.formatted.ifBlank { "${measured.value}/${measured.target}" }
                Spacer(Modifier.height(16.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(colors.surface2),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(frac)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(colors.green),
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = progressText,
                        color = colors.text3,
                        fontFamily = WatermelonMono,
                        fontSize = 10.sp,
                    )
                }
            }
            if (achievement.type.equals("missable", ignoreCase = true)) {
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Warning,
                        contentDescription = null,
                        tint = WatermelonColors.gold,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.ra_tab_missable),
                        color = colors.text3,
                        fontSize = 11.sp,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            GamepadHintsFooter(
                hints = listOf(GamepadHint("B", stringResource(R.string.back))),
                showTopBorder = false,
            )
        }
    }
}

@Composable
fun GameAchievementsDialog(
    gameTitleFallback: String,
    session: RaGameSession?,
    isLoading: Boolean = false,
    raHardcoreActive: Boolean = NesPrefs.isRaHardcore(),
    richPresenceText: String = "",
    primedIds: Set<Int> = emptySet(),
    measuredMap: Map<Int, RaMeasuredProgress> = emptyMap(),
    onToggleHardcoreMode: ((Boolean) -> Unit)? = null,
    onOpenLogin: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    val resources = LocalResources.current
    val isLoggedIn = NesPrefs.getRaUsername().isNotBlank() && NesPrefs.getRaToken().isNotBlank()

    var detailAchievement by remember { mutableStateOf<RaAchievementBadge?>(null) }
    var closeSelectedLeaderboard by remember { mutableStateOf<(() -> Unit)?>(null) }
    val handleBack: () -> Unit = {
        when {
            detailAchievement != null -> detailAchievement = null
            closeSelectedLeaderboard != null -> closeSelectedLeaderboard?.invoke()
            else -> onDismiss()
        }
    }

    @Suppress("UNUSED_PARAMETER") val unusedGameTitleFallback = gameTitleFallback
    @Suppress("UNUSED_PARAMETER") val unusedRichPresenceText = richPresenceText
    @Suppress("UNUSED_PARAMETER") val unusedRaHardcoreActive = raHardcoreActive
    @Suppress("UNUSED_PARAMETER") val unusedOnToggleHardcore = onToggleHardcoreMode

    Dialog(
        onDismissRequest = handleBack,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        StormDialogImmersiveEffect(onBack = handleBack)
        val initialFocus = remember { FocusRequester() }
        val signInFocus = remember { FocusRequester() }
        if (detailAchievement == null) {
            StormRequestInitialFocus(
                focusRequester = if (!isLoggedIn && onOpenLogin != null) signInFocus else initialFocus,
                key = Triple(isLoggedIn, isLoading, session != null),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (colors.isDark) 0.82f else 0.65f))
                .pointerInput(Unit) { detectTapGestures { onDismiss() } },
            contentAlignment = Alignment.BottomCenter,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxWidth()
                    .stormTopSystemBarPadding()
                    .stormHorizontalSafePadding()
                    .padding(bottom = 16.dp)
                    .pointerInput(Unit) { detectTapGestures { } },
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .fillMaxHeight(0.85f)
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(colors.surface)
                        .border(1.dp, colors.line, RoundedCornerShape(20.dp)),
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.EmojiEvents,
                                contentDescription = null,
                                tint = colors.green,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.v870_ra_achievements_title),
                                    color = colors.text,
                                    fontFamily = SpaceGrotesk,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "RetroAchievements",
                                    color = colors.text3,
                                    fontSize = 10.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            val resumeSrc = remember { MutableInteractionSource() }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(colors.surface2)
                                    .border(1.dp, colors.green.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                    .focusRequester(initialFocus)
                                    .stormTvFocusRing(resumeSrc, shape = RoundedCornerShape(8.dp))
                                    .clickable(interactionSource = resumeSrc, indication = LocalIndication.current, onClick = onDismiss)
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Filled.PlayArrow,
                                        contentDescription = stringResource(R.string.pause_resume),
                                        tint = colors.green,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = stringResource(R.string.v870_overlay_resume_game),
                                        color = colors.green,
                                        fontFamily = SpaceGrotesk,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))

                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            when {
                                isLoading -> {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            CircularProgressIndicator(color = colors.green)
                                            Spacer(Modifier.height(10.dp))
                                            Text(stringResource(R.string.ra_loading), color = colors.text, fontSize = 13.sp)
                                        }
                                    }
                                }
                                !isLoggedIn -> {
                                    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Text(
                                                text = stringResource(R.string.ra_not_connected),
                                                color = colors.text,
                                                fontFamily = SpaceGrotesk,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 15.sp,
                                            )
                                            Text(
                                                text = stringResource(R.string.ra_enable_sub),
                                                color = colors.text2,
                                                fontSize = 12.5.sp,
                                                textAlign = TextAlign.Center,
                                            )
                                            if (onOpenLogin != null) {
                                                val onAccent = if (colors.green.luminance() > 0.45f) Color(0xFF0B0F14) else Color.White
                                                val loginSrc = remember { MutableInteractionSource() }
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(colors.green)
                                                        .focusRequester(signInFocus)
                                                        .stormTvFocusRing(loginSrc, shape = RoundedCornerShape(10.dp))
                                                        .clickable(interactionSource = loginSrc, indication = LocalIndication.current) { onOpenLogin() }
                                                        .padding(horizontal = 18.dp, vertical = 10.dp),
                                                ) {
                                                    Text(
                                                        text = stringResource(R.string.ra_sign_in),
                                                        color = onAccent,
                                                        fontFamily = SpaceGrotesk,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 13.sp,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                session == null -> {
                                    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Text(
                                                text = stringResource(R.string.ra_not_found_title),
                                                color = colors.text,
                                                fontFamily = SpaceGrotesk,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp,
                                            )
                                            Text(
                                                text = stringResource(R.string.ra_not_found_desc),
                                                color = colors.text2,
                                                fontSize = 12.sp,
                                                textAlign = TextAlign.Center,
                                            )
                                        }
                                    }
                                }
                                else -> {
                                    WatermelonAchievementList(
                                        session = session,
                                        modifier = Modifier.fillMaxSize(),
                                        raHardcoreActive = raHardcoreActive,
                                        primedIds = primedIds,
                                        measuredMap = measuredMap,
                                        onAchievementSelected = { detailAchievement = it },
                                        onOpenWeb = {
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(session.webUrl)))
                                            }
                                        },
                                        usesExternalBackButton = true,
                                        onBackHandlingChanged = { closeSelectedLeaderboard = it },
                                    )
                                }
                            }

                            detailAchievement?.let { ach ->
                                AchievementDetailOverlay(
                                    achievement = ach,
                                    measured = measuredMap[ach.id],
                                    onClose = { detailAchievement = null },
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                UnifiedBackButton(onClick = handleBack)
            }
        }
    }
}
