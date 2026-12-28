package com.stormnes.emulator.ui.emulator

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.IntState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormnes.emulator.data.NesPrefs
import com.stormnes.emulator.data.RetroAchievementsClient
import com.stormnes.emulator.ui.common.stormBottomSystemBarPadding
import com.stormnes.emulator.ui.common.stormHorizontalSafePadding
import com.stormnes.emulator.ui.common.stormTopSystemBarPadding
import com.stormnes.emulator.ui.ra.RaLeaderboardTrackerPill
import com.stormnes.emulator.ui.ra.RaStartupSessionBanner
import com.stormnes.emulator.ui.ra.RaUnlockToastCard
import com.stormnes.emulator.ui.theme.SpaceGrotesk
import com.stormnes.emulator.ui.theme.WatermelonMono

@Composable
internal fun BoxScope.EmulatorFpsOverlayBadge(
    fpsState: IntState,
    screenRect: androidx.compose.ui.geometry.Rect,
    containerWidthPx: Int,
    safeTopPx: Float,
    safeRightPx: Float,
    density: Density,
    position: Int = 1,
) {
    val fpsAlign = when (position.coerceIn(0, 3)) {
        0 -> Alignment.TopStart
        2 -> Alignment.BottomStart
        3 -> Alignment.BottomEnd
        else -> Alignment.TopEnd
    }
    val isTop = position == 0 || position == 1
    val isStart = position == 0 || position == 2
    val fpsTopPx = maxOf(
        screenRect.top + with(density) { 6.dp.toPx() },
        safeTopPx + with(density) { 4.dp.toPx() },
    )
    val fpsSideMarginPx = maxOf(
        (if (isStart) screenRect.left else (containerWidthPx - screenRect.right)).coerceAtLeast(0f) + with(density) { 8.dp.toPx() },
        safeRightPx + with(density) { 8.dp.toPx() },
    )
    Box(
        modifier = Modifier
            .align(fpsAlign)
            .then(
                if (isTop) {
                    Modifier.padding(
                        top = with(density) { fpsTopPx.toDp() },
                        start = if (isStart) with(density) { fpsSideMarginPx.toDp() } else 0.dp,
                        end = if (!isStart) with(density) { fpsSideMarginPx.toDp() } else 0.dp,
                    )
                } else {
                    Modifier
                        .stormBottomSystemBarPadding()
                        .padding(
                            bottom = 12.dp,
                            start = if (isStart) with(density) { fpsSideMarginPx.toDp() } else 0.dp,
                            end = if (!isStart) with(density) { fpsSideMarginPx.toDp() } else 0.dp,
                        )
                },
            )
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0x990B0F1A))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = "${fpsState.intValue} FPS",
            color = Color(0xFF00E5FF),
            fontFamily = WatermelonMono,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
internal fun BoxScope.EmulatorToastsAndBannersHost(
    raBridge: EmulatorRaBridge,
    statusToast: String?,
) {
    val raRev = NesPrefs.raRevisionState.intValue
    AnimatedVisibility(
        visible = raBridge.raStartupBannerState.value != null,
        enter = fadeIn() + slideInVertically { -it },
        exit = fadeOut() + slideOutVertically { -it },
        modifier = Modifier
            .align(Alignment.TopCenter)
            .stormTopSystemBarPadding()
            .stormHorizontalSafePadding()
            .padding(top = 12.dp, start = 16.dp, end = 16.dp),
    ) { raBridge.raStartupBannerState.value?.let { (sess, hc) -> RaStartupSessionBanner(sess, hc) } }
    val notifPos = if (raRev >= 0) NesPrefs.getRaNotifPosition() else "top"
    val notifAlign = if (notifPos == "bottom") Alignment.BottomCenter else Alignment.TopCenter
    AnimatedVisibility(
        visible = raBridge.raUnlockToastState.value != null,
        enter = fadeIn() + slideInVertically { if (notifAlign == Alignment.TopCenter) -it else it },
        exit = fadeOut() + slideOutVertically { if (notifAlign == Alignment.TopCenter) -it else it },
        modifier = Modifier
            .align(notifAlign)
            .then(if (notifAlign == Alignment.TopCenter) Modifier.stormTopSystemBarPadding() else Modifier.stormBottomSystemBarPadding())
            .stormHorizontalSafePadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) { raBridge.raUnlockToastState.value?.let { RaUnlockToastCard(it) } }
    if (raRev >= 0 && RetroAchievementsClient.isLeaderboardPopupsEnabled()) {
        raBridge.raActiveLeaderboardState.value?.let { lbData ->
            RaLeaderboardTrackerPill(
                lb = lbData,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .stormBottomSystemBarPadding()
                    .stormHorizontalSafePadding()
                    .padding(end = 12.dp, bottom = 14.dp),
            )
        }
    }
    AnimatedVisibility(
        visible = !statusToast.isNullOrBlank(),
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .stormBottomSystemBarPadding()
            .stormHorizontalSafePadding()
            .padding(bottom = 22.dp, start = 16.dp, end = 16.dp),
    ) {
        if (!statusToast.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Color(0xEB1D5FD6), Color(0xEB2563EB))))
                    .border(1.5.dp, Color(0xCC60A5FA), RoundedCornerShape(14.dp))
                    .padding(horizontal = 18.dp, vertical = 9.dp),
            ) {
                Text(
                    text = statusToast,
                    color = Color.White,
                    fontFamily = SpaceGrotesk,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}
