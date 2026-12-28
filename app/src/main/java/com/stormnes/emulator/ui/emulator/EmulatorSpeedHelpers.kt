package com.stormnes.emulator.ui.emulator

import android.app.Activity
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import com.stormnes.emulator.data.NesPrefs
import com.stormnes.emulator.ui.emulator.overlay.FAST_FORWARD_UNLIMITED_MULT
import com.stormnes.emulator.ui.emulator.overlay.isUnlimitedFastForward
import ru.stormgames.nes.NativeCore
import kotlin.math.roundToInt

internal data class FastForwardPace(
    val isUnlimited: Boolean,
    val effectiveMult: Float,
    val stepsPerTick: Int,
)

internal fun resolveFastForwardPace(ff: Boolean, rawMult: Float): FastForwardPace {
    if (!ff) return FastForwardPace(isUnlimited = false, effectiveMult = 1.0f, stepsPerTick = 1)
    val unlimited = isUnlimitedFastForward(rawMult)
    val eff = if (unlimited) FAST_FORWARD_UNLIMITED_MULT else rawMult.coerceIn(0.5f, 6.0f)
    val steps = when {
        unlimited -> 16
        eff < 2.0f -> 1
        else -> eff.roundToInt().coerceIn(2, 6)
    }
    return FastForwardPace(isUnlimited = unlimited, effectiveMult = eff, stepsPerTick = steps)
}

/**
 * Calibrated rewind game-frames per 60Hz tick (E247 true slow-motion calibration):
 * 0.5x = 0.10 frames/tick (6 fps ultra-smooth creeping slow-motion for millisecond control),
 * 1.0x = 0.25 (15 fps), 1.5x = 0.50 (30 fps), 2.0x = 1.00 (60 fps = 1x real-time),
 * 3.0x = 2.00 (120 fps), 4.0x = 3.50 (210 fps).
 */
internal fun calibratedRewindFramesPerTick(multiplier: Float): Float {
    val m = if (multiplier.isFinite()) multiplier.coerceIn(0.5f, 4.0f) else 1.0f
    return when {
        m <= 0.55f -> 0.10f
        m <= 1.05f -> 0.25f
        m <= 1.55f -> 0.50f
        m <= 2.05f -> 1.00f
        m <= 3.05f -> 2.00f
        else -> 3.50f
    }
}

internal class FastForwardStepAccumulator {
    private var accum = 0f

    fun nextSteps(multiplier: Float, isUnlimited: Boolean): Int {
        if (isUnlimited) return 16
        val m = if (multiplier.isFinite()) multiplier.coerceIn(0.5f, 8.0f) else 2.0f
        if (m < 1.0f) {
            accum = 0f
            return 1
        }
        accum += m
        val steps = accum.toInt().coerceIn(1, 8)
        accum -= steps.toFloat()
        return steps
    }

    fun reset() {
        accum = 0f
    }
}

internal class RewindSpeedAccumulator {
    private var accum = 0f

    fun nextStepCount(multiplier: Float, rewindInterval: Int = 1): Int {
        val rate = calibratedRewindFramesPerTick(multiplier)
        val interval = rewindInterval.coerceAtLeast(1).toFloat()
        accum += rate / interval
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

internal class EmulatorDepthMotionHelper(private val activity: Activity) {
    private var sensorManager: SensorManager? = null
    private var sensorListenerRef: SensorEventListener? = null
    @Volatile private var activeDepth3dMode = 0
    @Volatile private var depthUsesRotationVector = false
    @Volatile private var hasDepthBaseline = false
    @Volatile private var baseDepthPitch = 0f
    @Volatile private var baseDepthRoll = 0f
    @Volatile private var smoothDepthTiltX = 0f
    @Volatile private var smoothDepthTiltY = 0f
    private val depthRotMatrix = FloatArray(9)
    private val depthRemappedMatrix = FloatArray(9)
    private val depthOrientAngles = FloatArray(3)

    fun attach(listener: SensorEventListener) {
        sensorListenerRef = listener
        sensorManager = activity.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    }

    fun onDepthModeChanged(dMode: Int, isActivityResumed: Boolean) {
        if (dMode != NativeCore.DEPTH_3D_GYRO_PARALLAX) {
            smoothDepthTiltX = 0f; smoothDepthTiltY = 0f; hasDepthBaseline = false
            runCatching { NativeCore.nativeSetDepth3dTilt(0f, 0f) }
        }
        if (dMode != activeDepth3dMode) {
            activeDepth3dMode = dMode
            if (isActivityResumed) registerIfNeeded()
        }
    }

    fun registerIfNeeded() {
        val mgr = sensorManager ?: return; val listener = sensorListenerRef ?: return
        mgr.unregisterListener(listener); depthUsesRotationVector = false; hasDepthBaseline = false
        smoothDepthTiltX = 0f; smoothDepthTiltY = 0f
        if (NesPrefs.coreConfigState.value.depth3dMode != NativeCore.DEPTH_3D_GYRO_PARALLAX) return
        val rot = mgr.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR) ?: mgr.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        if (rot != null) { depthUsesRotationVector = true; mgr.registerListener(listener, rot, SensorManager.SENSOR_DELAY_GAME) }
        else mgr.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let { mgr.registerListener(listener, it, SensorManager.SENSOR_DELAY_GAME) }
    }

    fun unregister() {
        sensorListenerRef?.let { sensorManager?.unregisterListener(it) }
    }

    fun onSensorChanged(event: SensorEvent?, nativeHandle: Long) {
        if (event == null || nativeHandle == 0L || NesPrefs.coreConfigState.value.depth3dMode != NativeCore.DEPTH_3D_GYRO_PARALLAX) return
        @Suppress("DEPRECATION") val dispRot = activity.windowManager?.defaultDisplay?.rotation ?: Surface.ROTATION_0
        if (event.sensor.type == Sensor.TYPE_GAME_ROTATION_VECTOR || event.sensor.type == Sensor.TYPE_ROTATION_VECTOR) {
            SensorManager.getRotationMatrixFromVector(depthRotMatrix, event.values)
            val (ax, ay) = when (dispRot) {
                Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
                Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
                Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
                else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
            }
            SensorManager.remapCoordinateSystem(depthRotMatrix, ax, ay, depthRemappedMatrix)
            SensorManager.getOrientation(depthRemappedMatrix, depthOrientAngles)
            updateTilt(depthOrientAngles[2], depthOrientAngles[1])
        } else if (event.sensor.type == Sensor.TYPE_ACCELEROMETER && !depthUsesRotationVector) {
            val ax = event.values[0] / 9.81f; val ay = event.values[1] / 9.81f
            val (rx, ry) = when (dispRot) {
                Surface.ROTATION_90 -> -ay to ax; Surface.ROTATION_180 -> -ax to -ay; Surface.ROTATION_270 -> ay to -ax; else -> ax to ay
            }
            updateTilt(rx.coerceIn(-1f, 1f), ry.coerceIn(-1f, 1f))
        }
    }

    private fun updateTilt(rawRoll: Float, rawPitch: Float) {
        if (!hasDepthBaseline) { baseDepthRoll = rawRoll; baseDepthPitch = rawPitch; hasDepthBaseline = true; return }
        smoothDepthTiltX += (((rawRoll - baseDepthRoll) / 0.42f).coerceIn(-1f, 1f) - smoothDepthTiltX) * 0.18f
        smoothDepthTiltY += (((rawPitch - baseDepthPitch) / 0.42f).coerceIn(-1f, 1f) - smoothDepthTiltY) * 0.18f
        NativeCore.nativeSetDepth3dTilt(smoothDepthTiltX.coerceIn(-1f, 1f), smoothDepthTiltY.coerceIn(-1f, 1f))
    }
}
