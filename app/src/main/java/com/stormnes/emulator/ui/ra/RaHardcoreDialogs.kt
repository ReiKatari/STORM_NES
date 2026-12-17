package com.stormnes.emulator.ui.ra

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.CircularProgressIndicator
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormnes.emulator.R
import com.stormnes.emulator.data.NesPrefs
import com.stormnes.emulator.data.RaConnectionDiagnostics
import com.stormnes.emulator.data.RaUserProfile
import com.stormnes.emulator.data.RetroAchievementsClient
import com.stormnes.emulator.ui.common.StormChoiceOption
import com.stormnes.emulator.ui.common.StormDsCompactConfirmDialog
import com.stormnes.emulator.ui.common.StormDsDialogScaffold
import com.stormnes.emulator.ui.common.StormRequestInitialFocus
import com.stormnes.emulator.ui.common.StormSettingsChoiceDialog
import com.stormnes.emulator.ui.common.stormGamepadTextField
import com.stormnes.emulator.ui.common.stormTvFocusRing
import com.stormnes.emulator.ui.theme.SpaceGrotesk
import com.stormnes.emulator.ui.theme.WatermelonColors
import com.stormnes.emulator.ui.theme.watermelon
import kotlinx.coroutines.launch
@Composable
internal fun RaSettingsExtraDialogs(
    profile: RaUserProfile,
    onProfileChange: (RaUserProfile) -> Unit,
    showLogoutConfirm: Boolean,
    onDismissLogoutConfirm: () -> Unit,
    showTestConnModal: Boolean,
    onDismissTestConnModal: () -> Unit,
    testConnState: RaTestConnState,
    diagResult: RaConnectionDiagnostics?,
    pendingCount: Int,
    onRetestConnection: () -> Unit,
    showPosChoice: Boolean,
    onDismissPosChoice: () -> Unit,
    notifPos: String,
    onSelectNotifPos: (String) -> Unit,
    showStyleChoice: Boolean,
    onDismissStyleChoice: () -> Unit,
    notifStyle: String,
    onSelectNotifStyle: (String) -> Unit,
    showSoundChoice: Boolean,
    onDismissSoundChoice: () -> Unit,
    notifSound: String,
    soundOptions: List<Pair<String, Int>>,
    onSelectNotifSound: (String) -> Unit,
) {
    val colors = watermelon
    if (showLogoutConfirm) {
        StormDsCompactConfirmDialog(
            onDismiss = { onDismissLogoutConfirm() },
            onConfirm = {
                NesPrefs.clearRaAccount()
                onProfileChange(RetroAchievementsClient.getCachedProfile())
                onDismissLogoutConfirm()
            },
            title = stringResource(R.string.ra_sign_out),
            message = stringResource(R.string.ra_logout_confirm_msg),
            icon = Icons.Filled.EmojiEvents,
            iconTint = colors.green,
            cancelLabel = stringResource(R.string.cancel),
            confirmLabel = stringResource(R.string.ra_sign_out),
            confirmColor = colors.red,
        )
    }

    if (showTestConnModal) {
        StormDsDialogScaffold(
            onDismiss = { onDismissTestConnModal() },
            title = stringResource(R.string.ra_test_connection),
            icon = Icons.Filled.Wifi,
            maxWidth = 420.dp,
            maxHeightFraction = 0.85f,
            fillHeight = false,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (testConnState) {
                    RaTestConnState.IDLE,
                    RaTestConnState.TESTING -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 20.dp),
                        ) {
                            CircularProgressIndicator(
                                color = colors.green,
                                modifier = Modifier.size(24.dp),
                                strokeWidth = 2.5.dp,
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = stringResource(R.string.ra_diag_checking),
                                color = colors.text,
                                fontFamily = SpaceGrotesk,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                    RaTestConnState.RESULT -> {
                        val current = diagResult
                        if (current != null) {
                            val reachValue = if (current.serverReachable) {
                                "retroachievements.org - ${stringResource(R.string.ra_diag_reachable_fmt, current.latencyMs)}"
                            } else {
                                "retroachievements.org - ${stringResource(R.string.ra_diag_unreachable_fmt, current.message)}"
                            }
                            ConnectionDiagnosticRow(
                                label = stringResource(R.string.ra_diag_reachability),
                                value = reachValue,
                                statusIcon = if (current.serverReachable) Icons.Filled.CheckCircle else Icons.Filled.Error,
                                statusColor = if (current.serverReachable) colors.green else colors.red,
                            )

                            val (authText, authIcon, authColor) = if (current.authenticated) {
                                Triple(
                                    stringResource(R.string.ra_diag_auth_ok_fmt, current.username),
                                    Icons.Filled.CheckCircle,
                                    colors.green,
                                )
                            } else {
                                Triple(
                                    stringResource(R.string.ra_diag_auth_none),
                                    Icons.Filled.Warning,
                                    WatermelonColors.gold,
                                )
                            }
                            ConnectionDiagnosticRow(
                                label = stringResource(R.string.ra_diag_account),
                                value = authText,
                                statusIcon = authIcon,
                                statusColor = authColor,
                            )

                            val queueText = if (pendingCount == 0) {
                                stringResource(R.string.ra_sync_all_synced)
                            } else {
                                stringResource(R.string.ra_pending_count_fmt, pendingCount)
                            }
                            ConnectionDiagnosticRow(
                                label = stringResource(R.string.ra_sync_pending),
                                value = queueText,
                                statusIcon = if (pendingCount == 0) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                                statusColor = if (pendingCount == 0) colors.green else WatermelonColors.gold,
                            )

                            Spacer(Modifier.height(4.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                val retestSrc = remember { MutableInteractionSource() }
                                val closeSrc = remember { MutableInteractionSource() }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(colors.surface2)
                                        .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                                        .stormTvFocusRing(retestSrc, shape = RoundedCornerShape(12.dp))
                                        .clickable(interactionSource = retestSrc, indication = LocalIndication.current) { onRetestConnection() }
                                        .padding(vertical = 12.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = stringResource(R.string.ra_diag_retest),
                                        color = colors.text,
                                        fontFamily = SpaceGrotesk,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                val onAccent = if (colors.green.luminance() > 0.45f) Color(0xFF0B0F14) else Color.White
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(colors.green)
                                        .stormTvFocusRing(closeSrc, shape = RoundedCornerShape(12.dp))
                                        .clickable(interactionSource = closeSrc, indication = LocalIndication.current) { onDismissTestConnModal() }
                                        .padding(vertical = 12.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = stringResource(R.string.ra_test_connection_close),
                                        color = onAccent,
                                        fontFamily = SpaceGrotesk,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPosChoice) {
        val posKeys = listOf("top", "bottom")
        StormSettingsChoiceDialog(
            title = stringResource(R.string.ra_notif_pos),
            icon = Icons.Filled.EmojiEvents,
            options = listOf(
                StormChoiceOption(stringResource(R.string.ra_pos_top)),
                StormChoiceOption(stringResource(R.string.ra_pos_bottom)),
            ),
            selectedIndex = posKeys.indexOf(notifPos).coerceAtLeast(0),
            onSelect = { idx ->
                val chosen = posKeys.getOrElse(idx) { "top" }
                onSelectNotifPos(chosen)
            },
            onDismiss = { onDismissPosChoice() },
        )
    }

    if (showStyleChoice) {
        val styleKeys = listOf("detailed", "compact")
        StormSettingsChoiceDialog(
            title = stringResource(R.string.ra_notif_style),
            icon = Icons.Filled.EmojiEvents,
            options = listOf(
                StormChoiceOption(stringResource(R.string.ra_style_detailed)),
                StormChoiceOption(stringResource(R.string.ra_style_compact)),
            ),
            selectedIndex = styleKeys.indexOf(notifStyle).coerceAtLeast(0),
            onSelect = { idx ->
                val chosen = styleKeys.getOrElse(idx) { "detailed" }
                onSelectNotifStyle(chosen)
            },
            onDismiss = { onDismissStyleChoice() },
        )
    }

    if (showSoundChoice) {
        StormSettingsChoiceDialog(
            title = stringResource(R.string.ra_notif_sound),
            icon = Icons.Filled.EmojiEvents,
            options = soundOptions.map { StormChoiceOption(stringResource(it.second)) },
            selectedIndex = soundOptions.indexOfFirst { it.first == notifSound }.coerceAtLeast(0),
            onSelect = { idx ->
                val chosen = soundOptions.getOrElse(idx) { soundOptions.first() }.first
                onSelectNotifSound(chosen)
            },
            onDismiss = { onDismissSoundChoice() },
        )
    }
}

@Composable
fun RetroAchievementsLoginModal(
    existingUsername: String?,
    onLoginSuccess: (RaUserProfile) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val scope = rememberCoroutineScope()
    var username by rememberSaveable { mutableStateOf(existingUsername.orEmpty()) }
    var password by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    val usernameFocus = remember { FocusRequester() }
    val passwordFocus = remember { FocusRequester() }
    StormRequestInitialFocus(usernameFocus, Unit)

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.ra_login_title),
        subtitle = stringResource(R.string.ra_enable_sub),
        icon = Icons.Filled.EmojiEvents,
        iconTint = colors.green,
        maxWidth = 440.dp,
        maxHeightFraction = 0.85f,
        fillHeight = false,
        showBottomBackButton = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.ra_username),
                    color = colors.text2,
                    fontFamily = SpaceGrotesk,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surface2)
                        .border(
                            width = 1.2.dp,
                            color = if (username.isNotEmpty()) colors.green.copy(alpha = 0.65f) else colors.line,
                            shape = RoundedCornerShape(12.dp),
                        )
                        .pointerInput(Unit) { detectTapGestures { runCatching { usernameFocus.requestFocus() } } }
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Person,
                        contentDescription = null,
                        tint = colors.green,
                        modifier = Modifier.size(19.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (username.isEmpty()) {
                            Text(
                                text = stringResource(R.string.ra_username),
                                color = colors.text3,
                                fontFamily = SpaceGrotesk,
                                fontSize = 14.5.sp,
                            )
                        }
                        BasicTextField(
                            value = username,
                            onValueChange = { username = it },
                            textStyle = TextStyle(
                                color = colors.text,
                                fontFamily = SpaceGrotesk,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            cursorBrush = SolidColor(colors.green),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .stormGamepadTextField(usernameFocus, shape = RoundedCornerShape(8.dp), singleLine = true),
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.ra_password),
                    color = colors.text2,
                    fontFamily = SpaceGrotesk,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surface2)
                        .border(
                            width = 1.2.dp,
                            color = if (password.isNotEmpty()) colors.green.copy(alpha = 0.65f) else colors.line,
                            shape = RoundedCornerShape(12.dp),
                        )
                        .pointerInput(Unit) { detectTapGestures { runCatching { passwordFocus.requestFocus() } } }
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = colors.green,
                        modifier = Modifier.size(19.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (password.isEmpty()) {
                            Text(
                                text = stringResource(R.string.ra_password),
                                color = colors.text3,
                                fontFamily = SpaceGrotesk,
                                fontSize = 14.5.sp,
                            )
                        }
                        BasicTextField(
                            value = password,
                            onValueChange = { password = it },
                            textStyle = TextStyle(
                                color = colors.text,
                                fontFamily = SpaceGrotesk,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            cursorBrush = SolidColor(colors.green),
                            singleLine = true,
                            visualTransformation = if (passwordVisible) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            keyboardOptions = KeyboardOptions(
                                autoCorrectEnabled = false,
                                keyboardType = KeyboardType.Password,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .stormGamepadTextField(passwordFocus, shape = RoundedCornerShape(8.dp), singleLine = true),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    val visSrc = remember { MutableInteractionSource() }
                    Icon(
                        imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = null,
                        tint = colors.text3,
                        modifier = Modifier
                            .size(22.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .stormTvFocusRing(visSrc, shape = RoundedCornerShape(6.dp))
                            .clickable(interactionSource = visSrc, indication = LocalIndication.current) { passwordVisible = !passwordVisible },
                    )
                }
            }

            val currentError = errorMsg
            if (!currentError.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.red.copy(alpha = 0.14f))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = currentError,
                        color = colors.red,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            Spacer(Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val cancelSrc = remember { MutableInteractionSource() }
                val signInSrc = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surface2)
                        .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                        .stormTvFocusRing(cancelSrc, shape = RoundedCornerShape(12.dp))
                        .clickable(interactionSource = cancelSrc, indication = LocalIndication.current) { onDismiss() }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.cancel),
                        color = colors.text2,
                        fontFamily = SpaceGrotesk,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }

                val onAccent = if (colors.green.luminance() > 0.45f) Color(0xFF0B0F14) else Color.White
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (busy) colors.surface2 else colors.green)
                        .stormTvFocusRing(signInSrc, shape = RoundedCornerShape(12.dp))
                        .clickable(interactionSource = signInSrc, indication = LocalIndication.current, enabled = !busy) {
                            scope.launch {
                                busy = true
                                errorMsg = null
                                val res = RetroAchievementsClient.login(username.trim(), password)
                                busy = false
                                if (res.success) {
                                    onLoginSuccess(res.profile)
                                } else {
                                    errorMsg = res.error
                                }
                            }
                        }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (busy) {
                        CircularProgressIndicator(
                            color = colors.green,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp),
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.ra_sign_in),
                            color = onAccent,
                            fontFamily = SpaceGrotesk,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RaSwitchToHardcoreConfirmDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    StormDsCompactConfirmDialog(
        onDismiss = onDismiss,
        onConfirm = onConfirm,
        title = stringResource(R.string.ra_switch_to_hardcore_title),
        message = stringResource(R.string.ra_switch_to_hardcore_msg),
        icon = Icons.Filled.Warning,
        iconTint = Color(0xFFFACC15),
        cancelLabel = stringResource(R.string.cancel),
        confirmLabel = stringResource(R.string.confirm),
        confirmColor = Color(0xFFFACC15),
        confirmTextColor = Color(0xFF05060A),
    )
}
