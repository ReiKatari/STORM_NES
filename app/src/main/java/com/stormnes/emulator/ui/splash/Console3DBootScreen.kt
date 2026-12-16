package com.stormnes.emulator.ui.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.LinearProgressIndicator
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import com.stormnes.emulator.R
import com.stormnes.emulator.ui.common.stormAllSystemBarsPadding
import com.stormnes.emulator.ui.theme.SpaceGrotesk
import com.stormnes.emulator.ui.theme.WatermelonMono
import kotlinx.coroutines.delay

@Composable
fun Console3DBootScreen(
    statusText: String = stringResource(R.string.boot_initializing),
    onFinished: () -> Unit,
) {
    val revealAnim = remember { Animatable(0f) }
    val fadeOutAnim = remember { Animatable(1f) }

    LaunchedEffect(Unit) {
        revealAnim.animateTo(1f, animationSpec = tween(750, easing = FastOutSlowInEasing))
        delay(950)
        fadeOutAnim.animateTo(0f, animationSpec = tween(350, easing = FastOutSlowInEasing))
        onFinished()
    }

    val infiniteTransition = rememberInfiniteTransition(label = "nes_3d_boot")
    val spinY by infiniteTransition.animateFloat(
        initialValue = -16f,
        targetValue = 16f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "spin_y",
    )
    val tiltX by infiniteTransition.animateFloat(
        initialValue = 6f,
        targetValue = -4f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "tilt_x",
    )
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.5f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "led_pulse",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .alpha(fadeOutAnim.value)
            .clickable { onFinished() }
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF131D36),
                        Color(0xFF080C16),
                        Color(0xFF04050A),
                    ),
                    radius = 1200f,
                )
            )
            .stormAllSystemBarsPadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(24.dp),
        ) {
            // 3D Rotating NES / Famicom / Dendy / Vs. / PlayChoice-10 Console + Controller Silhouette
            Box(
                modifier = Modifier
                    .width(326.dp)
                    .height(176.dp)
                    .graphicsLayer {
                        rotationY = spinY
                        rotationX = tiltX
                        scaleX = 0.85f + 0.15f * revealAnim.value
                        scaleY = 0.85f + 0.15f * revealAnim.value
                        cameraDistance = 14f * density
                    }
                    .shadow(28.dp, RoundedCornerShape(14.dp), spotColor = Color(0xFFDC2626))
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFFCBD5E1), Color(0xFF94A3B8), Color(0xFF475569)),
                        )
                    )
                    .border(
                        width = 1.8.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFFEF4444), Color(0xFF38BDF8), Color(0xFFF8FAFC)),
                        ),
                        shape = RoundedCornerShape(14.dp),
                    )
                    .padding(10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF1E293B))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    // Top NES Console Cartridge Bay & Power / Reset strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFEF4444).copy(alpha = pulse))
                                    .shadow(6.dp, CircleShape, spotColor = Color(0xFFEF4444)),
                            )
                            Box(Modifier.size(width = 22.dp, height = 8.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFF475569)))
                            Box(Modifier.size(width = 22.dp, height = 8.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFF475569)))
                        }
                        Box(
                            modifier = Modifier
                                .width(126.dp)
                                .height(14.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(Color(0xFF090D16))
                                .border(1.dp, Color(0xFFEF4444).copy(alpha = 0.65f), RoundedCornerShape(3.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "72-PIN / FDS / VS",
                                color = Color(0xFFE2E8F0),
                                fontFamily = WatermelonMono,
                                fontSize = 7.sp,
                                letterSpacing = 0.8.sp,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(width = 28.dp, height = 8.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color(0xFF0F172A))
                                .border(1.dp, Color(0xFF64748B), RoundedCornerShape(2.dp)),
                        )
                    }

                    // Middle Classic NES Controller Faceplate (D-Pad, Select/Start, Horizontal B/A) + Storm CRT Core
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        // Left Classic NES D-Pad
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF0B0E17))
                                .border(1.dp, Color(0xFF334155), RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Canvas(modifier = Modifier.size(32.dp)) {
                                val arm = size.width * 0.34f
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                drawRoundRect(Color(0xFF94A3B8), Offset(cx - arm / 2f, 0f), Size(arm, size.height), CornerRadius(3f, 3f))
                                drawRoundRect(Color(0xFF94A3B8), Offset(0f, cy - arm / 2f), Size(size.width, arm), CornerRadius(3f, 3f))
                            }
                        }

                        // Center CRT Screen + SELECT/START strip
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(72.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFF06080F))
                                    .border(1.2.dp, Color(0xFF38BDF8).copy(alpha = 0.65f), RoundedCornerShape(8.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val w = size.width
                                    val h = size.height
                                    drawRect(
                                        brush = Brush.linearGradient(
                                            colors = listOf(Color(0xFF091B34), Color(0xFF1E1024), Color(0xFF050A14)),
                                        )
                                    )
                                    val cx = w / 2f
                                    val cy = h / 2f
                                    val bolt = Path().apply {
                                        moveTo(cx + 6f, cy - 22f)
                                        lineTo(cx - 14f, cy + 1f)
                                        lineTo(cx - 1f, cy + 1f)
                                        lineTo(cx - 7f, cy + 22f)
                                        lineTo(cx + 14f, cy - 2f)
                                        lineTo(cx + 1f, cy - 2f)
                                        close()
                                    }
                                    drawPath(
                                        path = bolt,
                                        brush = Brush.linearGradient(
                                            colors = listOf(Color(0xFFEF4444), Color(0xFFFFFFFF), Color(0xFF38BDF8)),
                                        ),
                                    )
                                    drawPath(
                                        path = bolt,
                                        color = Color(0xFF38BDF8).copy(alpha = 0.55f * pulse),
                                        style = Stroke(width = 2f),
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color(0xFFCBD5E1).copy(alpha = 0.14f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(Modifier.size(width = 20.dp, height = 5.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFF64748B)))
                                Box(Modifier.size(width = 20.dp, height = 5.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFF64748B)))
                            }
                        }

                        // Right Authentic Horizontal B / A Buttons
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFFCBD5E1).copy(alpha = 0.16f))
                                .border(1.dp, Color(0xFF475569), RoundedCornerShape(10.dp))
                                .padding(horizontal = 7.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFDC2626))
                                    .border(1.2.dp, Color(0xFFFCA5A5), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("B", color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                            }
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFDC2626))
                                    .border(1.2.dp, Color(0xFFFCA5A5), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("A", color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // Bottom 7-Platform Badge Strip
                    Text(
                        text = "NES | FAMICOM | FDS | DENDY | VS. | PC10 | NESMAKER",
                        color = Color(0xFF94A3B8),
                        fontFamily = WatermelonMono,
                        fontSize = 7.2.sp,
                        letterSpacing = 0.4.sp,
                        maxLines = 1,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )
                }
            }

            Spacer(Modifier.height(28.dp))

            Text(
                text = "STORM NES",
                color = Color.White,
                fontFamily = SpaceGrotesk,
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 2.2.sp,
            )

            Spacer(Modifier.height(6.dp))

            Text(
                text = statusText,
                color = Color(0xFF94A3B8),
                fontFamily = WatermelonMono,
                fontSize = 11.sp,
            )

            Spacer(Modifier.height(16.dp))

            LinearProgressIndicator(
                progress = revealAnim.value,
                color = Color(0xFF00E5FF),
                backgroundColor = Color(0xFF1E293B),
                modifier = Modifier
                    .width(200.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp)),
            )
        }
    }
}
