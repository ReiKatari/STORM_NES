package com.stormnes.emulator.ui.emulator

import android.content.Context
import android.graphics.Bitmap
import android.os.BatteryManager
import androidx.activity.compose.BackHandler
import com.stormnes.emulator.ui.theme.stormBlockFocusCycle
import com.stormnes.emulator.ui.theme.rememberStormBlockFocusCycle
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Switch
import androidx.compose.material.SwitchDefaults
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormnes.emulator.R
import com.stormnes.emulator.data.NesPrefs
import com.stormnes.emulator.data.RaGameSession
import com.stormnes.emulator.model.CheatItem
import com.stormnes.emulator.model.ConsoleSystem
import com.stormnes.emulator.model.RomEntry
import com.stormnes.emulator.ui.common.LocalIsTvMode
import com.stormnes.emulator.ui.common.StormBackButtonBottomPadding
import com.stormnes.emulator.ui.common.StormChoiceOption
import com.stormnes.emulator.ui.common.StormSettingsChoiceDialog
import com.stormnes.emulator.ui.common.stormModalBackBarReservedHeight
import com.stormnes.emulator.ui.common.StormRequestInitialFocus
import com.stormnes.emulator.ui.common.UnifiedBackButton
import com.stormnes.emulator.ui.common.bouncingClickable
import com.stormnes.emulator.ui.common.stormHorizontalSafePadding
import com.stormnes.emulator.ui.common.stormTopSystemBarPadding
import com.stormnes.emulator.ui.common.stormTvFocusRing
import com.stormnes.emulator.ui.common.tvOverscanPadding
import com.stormnes.emulator.ui.emulator.overlay.FAST_FORWARD_RADIAL_SPEEDS
import com.stormnes.emulator.ui.emulator.overlay.Pc10HintInfo
import com.stormnes.emulator.ui.emulator.overlay.REWIND_RADIAL_SPEEDS
import com.stormnes.emulator.ui.emulator.overlay.formatFastForwardLabel
import com.stormnes.emulator.ui.emulator.overlay.formatRewindSpeedLabel
import com.stormnes.emulator.ui.emulator.overlay.isUnlimitedFastForward
import com.stormnes.emulator.ui.ra.GameAchievementsDialog
import com.stormnes.emulator.ui.ra.RaMeasuredProgress
import com.stormnes.emulator.ui.settings.VideoInterlockCompactLine
import com.stormnes.emulator.ui.settings.computeVideoInterlockState
import com.stormnes.emulator.ui.settings.readDisplayRefreshHz
import com.stormnes.emulator.ui.theme.Manrope
import com.stormnes.emulator.ui.theme.SpaceGrotesk
import com.stormnes.emulator.ui.theme.WatermelonMono
import com.stormnes.emulator.ui.theme.watermelon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.ui.platform.LocalResources

@Composable
internal fun PauseConfirmationModal(isReset: Boolean, onCancel: () -> Unit, onConfirm: () -> Unit) {
    val colors = watermelon
    val title = stringResource(if (isReset) R.string.pause_reset else R.string.pause_exit)
    val message = stringResource(if (isReset) R.string.pause_confirm_reset else R.string.pause_confirm_exit)
    BackHandler { onCancel() }
    Box(
        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f))
            .pointerInput(Unit) { detectTapGestures { onCancel() } },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(28.dp).widthIn(max = 330.dp).clip(RoundedCornerShape(20.dp))
                .background(colors.surface).border(1.dp, colors.line, RoundedCornerShape(20.dp))
                .pointerInput(Unit) { detectTapGestures { } }
                .padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 16.dp),
        ) {
            Icon(if (isReset) Icons.Filled.RestartAlt else Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = colors.red, modifier = Modifier.size(34.dp))
            Text(title, color = colors.text, fontFamily = Manrope, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp))
            Text(message, color = colors.text3, fontFamily = Manrope, fontSize = 12.5.sp, lineHeight = 18.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
            val cancelSrc = remember { MutableInteractionSource() }
            val confirmSrc = remember { MutableInteractionSource() }
            val modalFocus = remember { FocusRequester() }
            StormRequestInitialFocus(modalFocus, isReset)
            Row(modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
                Box(
                    modifier = Modifier.weight(1f).heightIn(min = 42.dp).clip(RoundedCornerShape(11.dp)).background(colors.surface2)
                        .focusRequester(modalFocus)
                        .stormTvFocusRing(cancelSrc, shape = RoundedCornerShape(11.dp))
                        .clickable(interactionSource = cancelSrc, indication = LocalIndication.current, onClick = onCancel).padding(10.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(stringResource(R.string.cancel), color = colors.text, fontFamily = Manrope, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                Spacer(Modifier.width(9.dp))
                Box(
                    modifier = Modifier.weight(1f).heightIn(min = 42.dp).clip(RoundedCornerShape(11.dp)).background(colors.red)
                        .stormTvFocusRing(confirmSrc, shape = RoundedCornerShape(11.dp))
                        .clickable(interactionSource = confirmSrc, indication = LocalIndication.current, onClick = onConfirm).padding(10.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(title, color = Color.White, fontFamily = Manrope, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
        }
    }
}
