package com.stormnes.emulator.ui.emulator

import android.os.Build
import android.os.PowerManager
import androidx.annotation.RequiresApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.concurrent.locks.LockSupport

internal fun EmulatorController.sleepUntilNs(targetNs: Long, thermalThrottle: Boolean) {
    var remainingNs = targetNs - System.nanoTime()
    if (remainingNs <= 0L) return
    if (thermalThrottle) {
        LockSupport.parkNanos(remainingNs)
        return
    }
    if (remainingNs > 2_000_000L) LockSupport.parkNanos(remainingNs - 1_500_000L)
    while (isRunning.get() && !isPaused.get()) {
        remainingNs = targetNs - System.nanoTime()
        if (remainingNs <= 0L) break
        if (remainingNs <= 400_000L && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Thread.onSpinWait()
        } else {
            Thread.yield()
        }
    }
}

@RequiresApi(Build.VERSION_CODES.Q)
internal fun EmulatorController.registerThermalListenerApi29() {
    val pm = powerManager ?: return
    val init = pm.currentThermalStatus >= PowerManager.THERMAL_STATUS_MODERATE
    if (isThermalThrottled.getAndSet(init) != init) applyCoreConfig()
    val l = (thermalListenerObj as? PowerManager.OnThermalStatusChangedListener)
        ?: PowerManager.OnThermalStatusChangedListener { s ->
            val t = s >= PowerManager.THERMAL_STATUS_MODERATE
            if (isThermalThrottled.getAndSet(t) != t) {
                activityScope.launch(Dispatchers.IO) { applyCoreConfig() }
            }
        }.also { thermalListenerObj = it }
    runCatching { pm.addThermalStatusListener(l) }
}

@RequiresApi(Build.VERSION_CODES.Q)
internal fun EmulatorController.unregisterThermalListenerApi29() {
    val pm = powerManager ?: return
    (thermalListenerObj as? PowerManager.OnThermalStatusChangedListener)?.let {
        runCatching { pm.removeThermalStatusListener(it) }
    }
}
