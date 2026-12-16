package com.stormnes.emulator.ui.emulator

import com.stormnes.emulator.ui.emulator.overlay.FAST_FORWARD_UNLIMITED_MULT
import com.stormnes.emulator.ui.emulator.overlay.isUnlimitedFastForward
import kotlin.math.roundToInt

internal data class FastForwardPace(
    val isUnlimited: Boolean,
    val effectiveMult: Float,
    val stepsPerTick: Int,
)

internal fun resolveFastForwardPace(ff: Boolean, rawMult: Float): FastForwardPace {
    if (!ff) return FastForwardPace(isUnlimited = false, effectiveMult = 1.0f, stepsPerTick = 1)
    val unlimited = isUnlimitedFastForward(rawMult)
    val eff = if (unlimited) FAST_FORWARD_UNLIMITED_MULT else rawMult.coerceIn(1.5f, 8.0f)
    val steps = when {
        unlimited -> 4
        eff < 2.0f -> 1
        else -> eff.roundToInt().coerceIn(2, 8)
    }
    return FastForwardPace(isUnlimited = unlimited, effectiveMult = eff, stepsPerTick = steps)
}

internal class RewindSpeedAccumulator {
    private var accum = 0f

    fun nextStepCount(multiplier: Float): Int {
        val speed = if (multiplier.isFinite()) multiplier.coerceIn(0.5f, 4.0f) else 1.0f
        accum += speed
        var steps = 0
        while (accum >= 1f) {
            steps++
            accum -= 1f
        }
        return steps
    }

    fun reset() {
        accum = 0f
    }
}

internal fun resolveRewindTapSteps(multiplier: Float): Int =
    if (multiplier.isFinite()) multiplier.roundToInt().coerceIn(1, 4) else 1
