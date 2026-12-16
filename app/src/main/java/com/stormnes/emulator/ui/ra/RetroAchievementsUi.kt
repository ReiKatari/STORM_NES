package com.stormnes.emulator.ui.ra

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.stormnes.emulator.R
import com.stormnes.emulator.data.NesPrefs
import com.stormnes.emulator.data.RaConnectionDiagnostics
import com.stormnes.emulator.data.RaUserProfile
import com.stormnes.emulator.data.RetroAchievementsClient
import com.stormnes.emulator.ui.common.StormDsDialogScaffold
import com.stormnes.emulator.ui.common.StormDsPreferenceCard
import com.stormnes.emulator.ui.common.StormDsPreferenceCategory
import com.stormnes.emulator.ui.common.StormDsSwitchPreferenceCard
import com.stormnes.emulator.ui.theme.Manrope
import com.stormnes.emulator.ui.theme.SpaceGrotesk
import com.stormnes.emulator.ui.theme.WatermelonColors
import com.stormnes.emulator.ui.theme.WatermelonMono
import com.stormnes.emulator.ui.theme.watermelon
import kotlinx.coroutines.launch
import java.text.NumberFormat
import androidx.compose.ui.platform.LocalResources
internal enum class RaTestConnState {
    IDLE,
    TESTING,
    RESULT,
}

@Composable
fun RetroAchievementsSettingsContent(
    modifier: Modifier = Modifier,
    onHardcoreChanged: ((Boolean) -> Unit)? = null,
) {
    val colors = watermelon
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val soundOptions = remember {
        listOf(
            "chime" to R.string.ra_sound_chime,
            "trophy" to R.string.ra_sound_trophy,
            "retro" to R.string.ra_sound_retro,
            "none" to R.string.ra_sound_none,
        )
    }

    var profile by remember { mutableStateOf(RetroAchievementsClient.getCachedProfile()) }

    var showLoginModal by remember { mutableStateOf(false) }
    var showLogoutConfirm by remember { mutableStateOf(false) }
    var showTestConnModal by remember { mutableStateOf(false) }
    var testConnState by remember { mutableStateOf(RaTestConnState.IDLE) }
    var diagResult by remember { mutableStateOf<RaConnectionDiagnostics?>(null) }

    var showPosChoice by remember { mutableStateOf(false) }
    var showStyleChoice by remember { mutableStateOf(false) }
    var showSoundChoice by remember { mutableStateOf(false) }

    var raEnabled by remember { mutableStateOf(NesPrefs.isRaEnabled()) }
    var hardcore by remember { mutableStateOf(NesPrefs.isRaHardcore()) }
    LaunchedEffect(NesPrefs.raHardcoreState.value) {
        hardcore = NesPrefs.raHardcoreState.value
    }
    var richPresence by remember { mutableStateOf(NesPrefs.isRaRichPresence()) }
    var encore by remember { mutableStateOf(NesPrefs.isRaEncore()) }
    var unofficial by remember { mutableStateOf(NesPrefs.isRaUnofficial()) }
    var offlineSoftcore by remember { mutableStateOf(NesPrefs.isRaOfflineSoftcore()) }
    var challengeInd by remember { mutableStateOf(NesPrefs.isRaChallengeIndicators()) }
    var progressInd by remember { mutableStateOf(NesPrefs.isRaProgressIndicators()) }
    var leaderboardInd by remember { mutableStateOf(NesPrefs.isRaLeaderboardIndicators()) }
    var notifPos by remember { mutableStateOf(NesPrefs.getRaNotifPosition()) }
    var notifStyle by remember { mutableStateOf(NesPrefs.getRaNotifStyle()) }
    var notifSound by remember { mutableStateOf(NesPrefs.getRaNotifSound()) }
    var pendingCount by remember { mutableIntStateOf(NesPrefs.getRaPendingQueueCount()) }

    LaunchedEffect(profile.connected) {
        if (profile.connected) {
            profile = RetroAchievementsClient.refreshProfileWithToken()
        }
    }

    fun runConnectionTest() {
        testConnState = RaTestConnState.TESTING
        diagResult = null
        scope.launch {
            diagResult = RetroAchievementsClient.testConnection()
            testConnState = RaTestConnState.RESULT
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
    ) {
        if (profile.connected) {
            RetroAchievementsProfileCard(
                profile = profile,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }

        if (profile.connected) {
            StormDsPreferenceCard(
                title = stringResource(R.string.ra_sign_out),
                summary = stringResource(R.string.ra_connected_as, profile.username),
                onClick = { showLogoutConfirm = true },
            )
        } else {
            StormDsPreferenceCard(
                title = stringResource(R.string.ra_login_title),
                summary = stringResource(R.string.ra_not_connected),
                onClick = { showLoginModal = true },
            )
        }

        if (profile.connected) {
            StormDsSwitchPreferenceCard(
                title = stringResource(R.string.ra_enable),
                summary = stringResource(R.string.ra_enable_sub),
                checked = raEnabled,
                onCheckedChange = {
                    raEnabled = it
                    NesPrefs.setRaEnabled(it)
                },
            )

            if (raEnabled) {
                StormDsSwitchPreferenceCard(
                    title = stringResource(R.string.ra_hardcore),
                    summary = stringResource(R.string.ra_hardcore_sub),
                    checked = hardcore,
                    onCheckedChange = { wantsHardcore ->
                        if (onHardcoreChanged != null && wantsHardcore) {
                            onHardcoreChanged.invoke(true)
                        } else {
                            hardcore = wantsHardcore
                            NesPrefs.setRaHardcore(wantsHardcore)
                            if (wantsHardcore) {
                                richPresence = true
                                NesPrefs.setRaRichPresence(true)
                            }
                            onHardcoreChanged?.invoke(wantsHardcore)
                        }
                    },
                )

                if (!hardcore) {
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.ra_rich_presence),
                        summary = stringResource(R.string.ra_rich_presence_sub),
                        checked = richPresence,
                        onCheckedChange = {
                            richPresence = it
                            NesPrefs.setRaRichPresence(it)
                        },
                    )
                }

                StormDsSwitchPreferenceCard(
                    title = stringResource(R.string.ra_unofficial),
                    summary = stringResource(R.string.ra_unofficial_sub),
                    checked = unofficial,
                    onCheckedChange = {
                        unofficial = it
                        NesPrefs.setRaUnofficial(it)
                    },
                )

                StormDsSwitchPreferenceCard(
                    title = stringResource(R.string.ra_encore),
                    summary = stringResource(R.string.ra_encore_sub),
                    checked = encore,
                    onCheckedChange = {
                        encore = it
                        NesPrefs.setRaEncore(it)
                    },
                )

                StormDsSwitchPreferenceCard(
                    title = stringResource(R.string.ra_offline_casual),
                    summary = stringResource(R.string.ra_offline_casual_sub),
                    checked = offlineSoftcore,
                    onCheckedChange = {
                        offlineSoftcore = it
                        NesPrefs.setRaOfflineSoftcore(it)
                    },
                )

                StormDsSwitchPreferenceCard(
                    title = stringResource(R.string.ra_challenge_ind),
                    checked = challengeInd,
                    onCheckedChange = {
                        challengeInd = it
                        NesPrefs.setRaChallengeIndicators(it)
                    },
                )

                StormDsSwitchPreferenceCard(
                    title = stringResource(R.string.ra_progress_ind),
                    checked = progressInd,
                    onCheckedChange = {
                        progressInd = it
                        NesPrefs.setRaProgressIndicators(it)
                    },
                )

                StormDsSwitchPreferenceCard(
                    title = stringResource(R.string.ra_lb_ind),
                    checked = leaderboardInd,
                    onCheckedChange = {
                        leaderboardInd = it
                        NesPrefs.setRaLeaderboardIndicators(it)
                    },
                )
            }
        }

        StormDsPreferenceCategory(title = stringResource(R.string.ra_notif_section))

        val posLabel = stringResource(if (notifPos == "bottom") R.string.ra_pos_bottom else R.string.ra_pos_top)
        StormDsPreferenceCard(
            title = stringResource(R.string.ra_notif_pos),
            summary = posLabel,
            onClick = { showPosChoice = true },
        )

        val styleLabel = stringResource(if (notifStyle == "compact") R.string.ra_style_compact else R.string.ra_style_detailed)
        StormDsPreferenceCard(
            title = stringResource(R.string.ra_notif_style),
            summary = styleLabel,
            onClick = { showStyleChoice = true },
        )

        val soundLabel = stringResource(soundOptions.firstOrNull { it.first == notifSound }?.second ?: R.string.ra_sound_chime)
        StormDsPreferenceCard(
            title = stringResource(R.string.ra_notif_sound),
            summary = soundLabel,
            onClick = { showSoundChoice = true },
        )

        StormDsPreferenceCategory(title = stringResource(R.string.ra_cat_sync_and_diagnostics))

        StormDsPreferenceCard(
            title = stringResource(R.string.ra_sync_pending),
            summary = if (pendingCount == 0) {
                stringResource(R.string.ra_sync_all_synced)
            } else {
                stringResource(R.string.ra_pending_count_fmt, pendingCount)
            },
            onClick = {
                scope.launch {
                    val synced = RetroAchievementsClient.syncPendingSubmissions()
                    pendingCount = NesPrefs.getRaPendingQueueCount()
                    val msg = if (synced > 0) {
                        resources.getString(R.string.ra_synced_pending_fmt, synced)
                    } else {
                        resources.getString(R.string.ra_sync_all_synced)
                    }
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                }
            },
        )

        StormDsPreferenceCard(
            title = stringResource(R.string.ra_test_connection),
            summary = stringResource(R.string.ra_test_connection_sub),
            onClick = {
                showTestConnModal = true
                runConnectionTest()
            },
        )
    }

    if (showLoginModal) {
        RetroAchievementsLoginModal(
            existingUsername = NesPrefs.getRaUsername(),
            onLoginSuccess = { loggedProfile ->
                profile = loggedProfile
                showLoginModal = false
            },
            onDismiss = { showLoginModal = false },
        )
    }

    RaSettingsExtraDialogs(
        profile = profile,
        onProfileChange = { profile = it },
        showLogoutConfirm = showLogoutConfirm,
        onDismissLogoutConfirm = { showLogoutConfirm = false },
        showTestConnModal = showTestConnModal,
        onDismissTestConnModal = { showTestConnModal = false },
        testConnState = testConnState,
        diagResult = diagResult,
        pendingCount = pendingCount,
        onRetestConnection = { runConnectionTest() },
        showPosChoice = showPosChoice,
        onDismissPosChoice = { showPosChoice = false },
        notifPos = notifPos,
        onSelectNotifPos = { chosen ->
            notifPos = chosen
            NesPrefs.setRaNotifPosition(chosen)
        },
        showStyleChoice = showStyleChoice,
        onDismissStyleChoice = { showStyleChoice = false },
        notifStyle = notifStyle,
        onSelectNotifStyle = { chosen ->
            notifStyle = chosen
            NesPrefs.setRaNotifStyle(chosen)
        },
        showSoundChoice = showSoundChoice,
        onDismissSoundChoice = { showSoundChoice = false },
        notifSound = notifSound,
        soundOptions = soundOptions,
        onSelectNotifSound = { chosen ->
            notifSound = chosen
            NesPrefs.setRaNotifSound(chosen)
        },
    )
}

@Composable
private fun RetroAchievementsProfileCard(
    profile: RaUserProfile,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    val shape = RoundedCornerShape(15.dp)
    val numberFormat = remember { NumberFormat.getIntegerInstance() }
    val avatarData = profile.avatarUrl.ifBlank {
        "https://media.retroachievements.org/UserPic/${profile.username}.png"
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface2)
            .border(1.dp, WatermelonColors.gold.copy(alpha = 0.35f), shape),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(WatermelonColors.gold.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(avatarData)
                        .crossfade(true)
                        .build(),
                    contentDescription = profile.username,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            Column(Modifier.padding(start = 13.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.EmojiEvents,
                        contentDescription = null,
                        tint = WatermelonColors.gold,
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        text = stringResource(R.string.ra_welcome_eyebrow),
                        color = WatermelonColors.gold,
                        fontFamily = WatermelonMono,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        modifier = Modifier.padding(start = 5.dp),
                    )
                }
                Text(
                    text = profile.username,
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
                Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    ScorePill(
                        text = "${stringResource(R.string.ra_mode_hardcore)} ${numberFormat.format(profile.points)}",
                        accent = WatermelonColors.gold,
                    )
                    Box(Modifier.padding(start = 6.dp)) {
                        ScorePill(
                            text = "${stringResource(R.string.ra_mode_casual)} ${numberFormat.format(profile.softcorePoints)}",
                            accent = colors.green,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScorePill(text: String, accent: Color) {
    Text(
        text = text,
        color = accent,
        fontFamily = Manrope,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.4.sp,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(accent.copy(alpha = 0.14f))
            .padding(horizontal = 7.dp, vertical = 3.dp),
    )
}

@Composable
internal fun ConnectionDiagnosticRow(
    label: String,
    value: String,
    statusIcon: ImageVector,
    statusColor: Color,
) {
    val colors = watermelon
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surface2)
            .border(1.dp, colors.line, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Icon(
            imageVector = statusIcon,
            contentDescription = null,
            tint = statusColor,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                color = colors.text2,
                fontFamily = SpaceGrotesk,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = value,
                color = colors.text,
                fontFamily = SpaceGrotesk,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
fun RetroAchievementsAccountDialog(
    onHardcoreChanged: ((Boolean) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val profile = RetroAchievementsClient.getCachedProfile()
    val subtitle = if (profile.connected) {
        stringResource(R.string.ra_connected_as, profile.username)
    } else {
        stringResource(R.string.ra_not_connected)
    }

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = "RetroAchievements",
        subtitle = subtitle,
        icon = Icons.Filled.EmojiEvents,
        iconTint = WatermelonColors.gold,
        maxWidth = 760.dp,
        maxHeightFraction = 0.85f,
        showBottomBackButton = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 12.dp),
        ) {
            RetroAchievementsSettingsContent(onHardcoreChanged = onHardcoreChanged)
        }
    }
}
