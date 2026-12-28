package com.stormnes.emulator.ui.emulator

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.hardware.*
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.util.Log
import android.view.Choreographer
import android.view.Surface
import android.widget.Toast
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import com.stormnes.emulator.R
import com.stormnes.emulator.data.NesPrefs
import com.stormnes.emulator.data.RetroAchievementsClient
import com.stormnes.emulator.data.RomRepository
import com.stormnes.emulator.model.*
import com.stormnes.emulator.ui.emulator.overlay.FAST_FORWARD_UNLIMITED_MULT
import com.stormnes.emulator.ui.emulator.overlay.Pc10HintInfo
import com.stormnes.emulator.ui.emulator.overlay.isUnlimitedFastForward
import com.stormnes.emulator.ui.emulator.overlay.parsePc10HintInfo
import kotlinx.coroutines.*
import ru.stormgames.nes.NativeCore
import java.io.File
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.locks.LockSupport
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlin.math.roundToInt

/**
 * Coordinates the native emulation thread, Choreographer VSync lock, FrameGen,
 * ADPF/big-core tuning, rewind, FDS/PC10 polling, sensors, and thermal throttling.
 */
internal class EmulatorController(
    private val activity: Activity,
    internal val activityScope: CoroutineScope,
    private val compilerModeResolver: (NesCoreConfig) -> Int,
) {
    val coreLock = ReentrantLock(); val pauseLock = ReentrantLock(); val pauseCondition = pauseLock.newCondition()
    val vsyncLock = ReentrantLock(); val vsyncCondition = vsyncLock.newCondition()
    @Volatile var nativeHandle: Long = 0L; var romEntry: RomEntry? = null; var activeSystem: ConsoleSystem = ConsoleSystem.NES
    @Volatile var perGameOverrides: PerGameRuntimeOverrides = PerGameRuntimeOverrides.EMPTY
    val isRunning = AtomicBoolean(false); val isPaused = AtomicBoolean(false)
    val isBootCompleted = AtomicBoolean(false)
    val fastForward = AtomicBoolean(false); val fastForwardState = mutableStateOf(false)
    val slowMotion = AtomicBoolean(false); val slowMotionState = mutableStateOf(false)
    val rewindHeld = AtomicBoolean(false); val rewindHeldState = mutableStateOf(false)
    val rewindTapGlowState = mutableStateOf(false)
    private var rewindTapGlowJob: Job? = null
    private val rewindAccumulator = RewindSpeedAccumulator()
    private val ffAccumulator = FastForwardStepAccumulator()
    val isThermalThrottled = AtomicBoolean(false)
    val fdsStatusState = mutableStateOf(IntArray(4)); val fpsValueState = mutableIntStateOf(60)
    val activeCoreLabelState = mutableStateOf(NativeCore.CORE_BRAND_NAME)
    val activeVirtualPortState = mutableIntStateOf(0)
    val showPauseMenuState = mutableStateOf(false); val statusToastState = mutableStateOf<String?>(null)
    var sessionStartMs = 0L
    val pc10HintVisibleState = mutableStateOf(false); val pc10HintInfoState = mutableStateOf<Pc10HintInfo?>(null)
    val pc10HintBitmapState = mutableStateOf<Bitmap?>(null)
    private var fdsPollJob: Job? = null
    private val pc10Pixels = IntArray(256 * 240); private val pc10Bitmaps = arrayOfNulls<Bitmap>(2); private var pc10BufferIdx = 0
    @Volatile var turboRateHz: Int = 15; @Volatile var player2TurboRateHz: Int = 15
    @Volatile var isActivityResumed = false; @Volatile var emuThread: Thread? = null
    private val vsyncSeq = AtomicLong(0L); private val lastVsyncNs = AtomicLong(0L); @Volatile private var choreographerActive = false
    private val vsyncCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            lastVsyncNs.set(frameTimeNanos); vsyncSeq.incrementAndGet(); vsyncLock.withLock { vsyncCondition.signalAll() }
            if (choreographerActive && isRunning.get() && !isPaused.get()) Choreographer.getInstance().postFrameCallback(this)
            else choreographerActive = false
        }
    }
    internal var powerManager: PowerManager? = null
    internal var thermalListenerObj: Any? = null
    private val depthMotion = EmulatorDepthMotionHelper(activity)
    lateinit var surfaceHost: EmulatorSurfaceHost; lateinit var inputBridge: EmulatorInputBridge
    lateinit var saveManager: EmulatorSaveStateManager; lateinit var netplayBridge: EmulatorNetplayBridge; lateinit var raBridge: EmulatorRaBridge

    fun attachSubsystems(
        sensorListener: SensorEventListener, surfaceHost: EmulatorSurfaceHost, inputBridge: EmulatorInputBridge,
        saveManager: EmulatorSaveStateManager, netplayBridge: EmulatorNetplayBridge, raBridge: EmulatorRaBridge,
    ) {
        this.surfaceHost = surfaceHost; this.inputBridge = inputBridge
        this.saveManager = saveManager; this.netplayBridge = netplayBridge; this.raBridge = raBridge
        depthMotion.attach(sensorListener)
        powerManager = activity.getSystemService(Context.POWER_SERVICE) as? PowerManager
    }

    fun setVirtualPort(port: Int) {
        val p = port.coerceIn(0, 1)
        activeVirtualPortState.intValue = p
        if (::inputBridge.isInitialized) {
            inputBridge.virtualPort.set(p)
            inputBridge.pushCombinedKeys()
        }
    }
    fun showToast(msg: String) {
        activityScope.launch(Dispatchers.Main) {
            statusToastState.value = msg; delay(1800)
            if (statusToastState.value == msg) statusToastState.value = null
        }
    }
    fun ensureChoreographerRunning() {
        if (choreographerActive || !isActivityResumed || !isRunning.get() || isPaused.get()) return
        activity.runOnUiThread {
            if (!choreographerActive && isActivityResumed && isRunning.get() && !isPaused.get()) {
                choreographerActive = true; Choreographer.getInstance().postFrameCallback(vsyncCallback)
            }
        }
    }
    fun stopChoreographer() {
        choreographerActive = false
        activity.runOnUiThread { runCatching { Choreographer.getInstance().removeFrameCallback(vsyncCallback) } }
    }
    private fun awaitNextChoreographerVsync(prevSeq: Long) {
        ensureChoreographerRunning()
        vsyncLock.withLock {
            val deadlineNs = System.nanoTime() + 22_000_000L
            while (isRunning.get() && !isPaused.get() && vsyncSeq.get() == prevSeq) {
                val rem = deadlineNs - System.nanoTime(); if (rem <= 0L) break
                runCatching { vsyncCondition.await(rem, TimeUnit.NANOSECONDS) }
            }
        }
    }

    fun bootNativeCore(rom: RomEntry, streamedRomPath: String? = null, freshStart: Boolean = false) {
        romEntry = rom; activeSystem = rom.consoleSystem
        perGameOverrides = PerGameRuntimeOverrides.load(activity, rom)
        isBootCompleted.set(false)
        val initialLoggedIn = RetroAchievementsClient.isLoggedIn()
        val initialHardcore = initialLoggedIn && RetroAchievementsClient.isHardcore()
        raBridge.lastRaLoggedInState = initialLoggedIn
        raBridge.raHardcoreActive.set(initialHardcore)
        raBridge.raHardcoreActiveState.value = initialHardcore
        activityScope.launch(Dispatchers.IO) {
            val lower = rom.fileName.lowercase()
            val isRawNes = lower.endsWith(".nes") || lower.endsWith(".fds") || lower.endsWith(".unf") || lower.endsWith(".unif")
            val patchFile = if (rom.isCloudSgw) null else saveManager.materializePatchToCache(rom)
            val h = NativeCore.nativeCreate()
            if (h == 0L) { withContext(Dispatchers.Main) { activity.finish() }; return@launch }

            val raActiveHardcore = RetroAchievementsClient.isLoggedIn() && RetroAchievementsClient.isHardcore()
            raBridge.raHardcoreActive.set(raActiveHardcore)
            val streamedFile = streamedRomPath?.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.isFile }
            var cachedRom = streamedFile ?: if (!isRawNes || !rom.uriString.startsWith("content://")) saveManager.materializeRomToCache(rom) else null
            var loadedRc = -1; var newW = 256; var newH = 240; var resolvedCore = NativeCore.CORE_BRAND_NAME

            coreLock.withLock {
                nativeHandle = h
                NativeCore.nativeSetSystemDir(h, File(activity.filesDir, "bios").apply { mkdirs() }.absolutePath)
                applyCoreConfigLocked(h, rom)
                if (streamedFile == null && isRawNes && rom.uriString.startsWith("content://")) {
                    loadedRc = saveManager.loadRomFdLocked(h, rom)
                }
            }
            if (loadedRc != 0) {
                val romFile = cachedRom ?: saveManager.materializeRomToCache(rom).also { cachedRom = it }
                coreLock.withLock { if (romFile != null) loadedRc = NativeCore.nativeLoadRomFile(h, romFile.absolutePath) }
            }
            coreLock.withLock {
                if (loadedRc != 0) { NativeCore.nativeDestroy(h); nativeHandle = 0L } else {
                    saveManager.loadSramAndPatchLocked(h, rom, patchFile)
                    saveManager.loadAutoStateOnStartLocked(h, rom, raActiveHardcore, freshStart)
                    val wh = IntArray(2); surfaceHost.updateNativeTimingFromFps(NativeCore.nativeGetVideoInfo(h, wh))
                    if (wh[0] > 0 && wh[1] > 0) { newW = wh[0]; newH = wh[1] }
                    NativeCore.getRomInfo(h)?.let { info ->
                        resolvedCore = info.activeCore.ifBlank { NativeCore.CORE_BRAND_NAME }
                        RetroAchievementsClient.currentCoreName = resolvedCore
                    }
                    NativeCore.setHardcoreMode(h, raActiveHardcore)
                    if (raActiveHardcore || !perGameOverrides.areCheatsEnabled()) NativeCore.nativeCheatsClear(h)
                    else applyCheatsLocked(h, NesPrefs.getCheatsForRom(RomRepository.getRomStorageKey(rom)))
                    NativeCore.nativeAudioStart(h)
                    val initCfg = perGameOverrides.applyCoreConfig(NesPrefs.coreConfigState.value)
                    runCatching { NativeCore.nativeSetAudioLatencyMs(h, initCfg.audioLatencyMs.coerceIn(6, 250)) }
                    runCatching { NativeCore.nativeSetAudioStereoPanorama(h, initCfg.audioStereoPanorama.coerceIn(0, 12)) }
                    if (initCfg.audioMuted) NativeCore.nativeAudioPause(true)
                }
            }
            if (loadedRc != 0) {
                withContext(Dispatchers.Main) {
                    val msg = if (cachedRom == null && !isRawNes) R.string.toast_rom_read_error else R.string.toast_core_start_fail
                    Toast.makeText(activity, activity.getString(msg), Toast.LENGTH_LONG).show(); activity.finish()
                }; return@launch
            }
            withContext(Dispatchers.Main) {
                raBridge.raHardcoreActiveState.value = raActiveHardcore
                surfaceHost.videoWidthState.intValue = newW; surfaceHost.videoHeightState.intValue = newH
                activeCoreLabelState.value = resolvedCore
            }
            sessionStartMs = System.currentTimeMillis(); refreshFdsStatus(); pollPc10Hint()
            surfaceHost.syncPostProcessConfig()
            isBootCompleted.set(true)
            startEmulationLoop(); raBridge.initSessionOnBoot(rom, cachedRom)
        }
    }


    private fun awaitPausedIfNeeded(): Boolean {
        if (!isPaused.get() && nativeHandle != 0L) return false
        if (nativeHandle != 0L && surfaceHost.useVulkanState.value && surfaceHost.pendingVkRender.compareAndSet(true, false)) {
            surfaceHost.renderVulkanFrame()
        }
        pauseLock.withLock {
            if (isRunning.get() && (isPaused.get() || nativeHandle == 0L) &&
                !(surfaceHost.useVulkanState.value && surfaceHost.pendingVkRender.get())
            ) runCatching { pauseCondition.await() }
        }
        return true
    }

    private var consecutiveSlowFrames = 0
    private var realtimeSkipNextFrame = false
    private val is32BitRuntime: Boolean by lazy { !runCatching { Process.is64Bit() }.getOrDefault(true) }

    fun startEmulationLoop() {
        isRunning.set(true); ensureChoreographerRunning()
        emuThread = Thread({
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_DISPLAY)
            val opt = NesPrefs.getEffectiveOptimizationProfile()
            runCatching { NativeCore.nativeSetEmulationThreadTuning(opt != NativeCore.OPT_LITE, true) }
            val startCfg = perGameOverrides.applyCoreConfig(NesPrefs.coreConfigState.value)
            val startHandle = nativeHandle
            if (startHandle != 0L) {
                runCatching { NativeCore.nativeSetAudioLatencyMs(startHandle, startCfg.audioLatencyMs.coerceIn(6, 250)) }
                runCatching { NativeCore.nativeSetAudioStereoPanorama(startHandle, startCfg.audioStereoPanorama.coerceIn(0, 12)) }
            }
            var nextTickNs = System.nanoTime(); var frameCounter = 0; var fpsCount = 0
            var fpsLastMs = System.currentTimeMillis(); var lastPeriodicAutoSaveMs = fpsLastMs; var wasRewinding = false; var lastFfMult = 1.0f
            consecutiveSlowFrames = 0; realtimeSkipNextFrame = false

            while (isRunning.get()) {
                try {
                if (awaitPausedIfNeeded()) {
                    nextTickNs = System.nanoTime()
                    consecutiveSlowFrames = 0
                    realtimeSkipNextFrame = false
                    continue
                }
                val frameWorkStartNs = System.nanoTime()
                val ff = fastForward.get(); val cfg = NesPrefs.coreConfigState.value
                val ffPace = resolveFastForwardPace(ff, cfg.fastForwardMultiplier)
                val isUnlimitedFf = ffPace.isUnlimited
                val effFfMult = ffPace.effectiveMult
                val stepsPerTick = if (ff) ffAccumulator.nextSteps(effFfMult, isUnlimitedFf) else { ffAccumulator.reset(); 1 }
                if (rewindHeld.get() && !raBridge.raHardcoreActive.get()) {
                    if (!wasRewinding) {
                        wasRewinding = true
                        rewindAccumulator.reset()
                        nextTickNs = System.nanoTime()
                        NativeCore.nativeSetRewindActive(nativeHandle, true)
                        NativeCore.nativeAudioPause(shouldMuteAudio())
                    }
                    val rwSteps = rewindAccumulator.nextStepCount(cfg.rewindSpeedMultiplier, cfg.rewindInterval)
                    if (rwSteps > 0) stepRewindFramesLocked(rwSteps)
                    frameCounter++
                    val stepNs = surfaceHost.targetFrameDurationNs
                    val nowNs = System.nanoTime()
                    nextTickNs = (nextTickNs + stepNs).coerceIn(nowNs - stepNs * 2L, nowNs + stepNs * 2L)
                    if (nextTickNs > nowNs) sleepUntilNs(nextTickNs, isThermalThrottled.get())
                    continue
                }
                if (wasRewinding) { wasRewinding = false; rewindAccumulator.reset(); nextTickNs = System.nanoTime(); NativeCore.nativeSetRewindActive(nativeHandle, false); NativeCore.nativeAudioPause(shouldMuteAudio()) }

                if (effFfMult != lastFfMult) {
                    lastFfMult = effFfMult
                    coreLock.withLock { if (nativeHandle != 0L) NativeCore.nativeSetFastForward(nativeHandle, effFfMult) }
                }
                val halfPeriod = (30 / turboRateHz.coerceIn(5, 30)).coerceAtLeast(1)
                val turboPulse = ((frameCounter / halfPeriod) % 2) == 0
                val p2HalfPeriod = (30 / player2TurboRateHz.coerceIn(5, 30)).coerceAtLeast(1)
                val p2TurboPulse = ((frameCounter / p2HalfPeriod) % 2) == 0
                val p1Combined = inputBridge.computeFrameP1Mask(turboPulse); val frameVsyncSeq = vsyncSeq.get()
                coreLock.withLock {
                    if (nativeHandle != 0L) {
                        if (!netplayBridge.syncEmulationFrameLocked(nativeHandle, frameCounter, p1Combined)) {
                            NativeCore.nativeSetKeys(nativeHandle, p1Combined)
                            for (slot in 1..3) {
                                val slotPulse = if (slot == 1) p2TurboPulse else turboPulse
                                NativeCore.nativeSetPlayerKeys(nativeHandle, slot, inputBridge.computeFrameSlotMask(slot, slotPulse))
                            }
                        }
                        for (i in 0 until stepsPerTick) NativeCore.nativeRunFrame(nativeHandle)
                    }
                }
                val skip = cfg.frameSkip.coerceIn(0, 4); val thermal = isThermalThrottled.get()
                val skipForRealtime = realtimeSkipNextFrame && !ff && skip == 0
                if (skipForRealtime) realtimeSkipNextFrame = false
                val shouldRender = !skipForRealtime && (skip == 0 || (frameCounter % (skip + 1)) == 0)
                val frameGenActive = cfg.frameGenerationEnabled && surfaceHost.displayRefreshHz >= 85f && !ff && !thermal && skip == 0 && !skipForRealtime
                if (shouldRender) {
                    surfaceHost.pendingVkRender.set(false); NativeCore.nativeSetFrameGenAlpha(0.0f); surfaceHost.requestVideoRender()
                } else if (!skipForRealtime && surfaceHost.useVulkanState.value && surfaceHost.pendingVkRender.compareAndSet(true, false)) {
                    NativeCore.nativeSetFrameGenAlpha(0.0f); surfaceHost.renderVulkanFrame()
                } else if (!frameGenActive) NativeCore.nativeSetFrameGenAlpha(0.0f)

                val stepNs = surfaceHost.targetFrameDurationNs
                val frameWorkNs = System.nanoTime() - frameWorkStartNs
                val slowDeviceEligible = is32BitRuntime || opt == NativeCore.OPT_LITE || thermal
                if (!ff && skip == 0 && !skipForRealtime && slowDeviceEligible && frameWorkNs > (stepNs * 135L) / 100L) {
                    if (++consecutiveSlowFrames >= 2) {
                        realtimeSkipNextFrame = true
                        consecutiveSlowFrames = 0
                    }
                } else {
                    consecutiveSlowFrames = 0
                }

                frameCounter++; fpsCount += stepsPerTick
                val nowMs = System.currentTimeMillis(); val elapsedMs = nowMs - fpsLastMs
                if (elapsedMs >= 500L) {
                    val computedFps = ((fpsCount * 1000L) / elapsedMs).toInt().coerceAtLeast(0)
                    fpsCount = 0; fpsLastMs = nowMs
                    activity.runOnUiThread { fpsValueState.intValue = computedFps }
                }
                if (activeSystem == ConsoleSystem.FDS && frameCounter % 30 == 0) refreshFdsStatus()
                if (activeSystem == ConsoleSystem.PLAYCHOICE10 && frameCounter % 15 == 0) pollPc10Hint()
                if (frameCounter % 300 == 0) saveManager.flushSramIfDirty()
                val periodicMin = cfg.periodicAutoSaveMin
                if (periodicMin > 0 && !raBridge.raHardcoreActive.get()) {
                    val nowAutoMs = System.currentTimeMillis()
                    if (nowAutoMs - lastPeriodicAutoSaveMs >= periodicMin * 60_000L) {
                        lastPeriodicAutoSaveMs = nowAutoMs
                        coreLock.withLock {
                            romEntry?.let { r -> saveManager.saveAutoStateSilentLocked(nativeHandle, r, raBridge.raHardcoreActive.get()) }
                        }
                    }
                }
                val slow = slowMotion.get() && !ff
                nextTickNs = paceNextFrame(nextTickNs, ff, slow, isUnlimitedFf, effFfMult, stepsPerTick, thermal, frameGenActive, frameVsyncSeq)
                } catch (t: Throwable) {
                    Log.e("StormNesEmu", "Emulation loop recovered from error", t)
                    nextTickNs = System.nanoTime()
                    LockSupport.parkNanos(4_000_000L)
                }
            }
        }, "StormNesEmuThread").apply { start() }
    }

    private fun stepRewindFramesLocked(count: Int) {
        var didRewind = false; var avail = 0
        coreLock.withLock {
            if (nativeHandle != 0L) {
                for (i in 0 until count.coerceAtLeast(1)) { if (NativeCore.nativeRewindStep(nativeHandle) == 0) didRewind = true else break }
                NativeCore.nativeFlushRewindAudio(nativeHandle)
                avail = NativeCore.nativeRewindAvailableFrames(nativeHandle)
            }
        }
        val availSnapshot = avail
        activity.runOnUiThread { saveManager.rewindFramesState.intValue = availSnapshot }
        if (didRewind) surfaceHost.requestVideoRender()
        if (!didRewind || avail <= 0) {
            rewindHeld.set(false)
            activity.runOnUiThread { rewindHeldState.value = false }
            val h = nativeHandle; if (h != 0L) NativeCore.nativeSetRewindActive(h, false)
            NativeCore.nativeAudioPause(shouldMuteAudio())
            if (!didRewind) showToast(activity.getString(R.string.toast_rewind_empty))
        }
    }

    private fun paceNextFrame(
        prevTickNs: Long, ff: Boolean, slow: Boolean, isUnlimitedFf: Boolean, effFfMult: Float, stepsPerTick: Int,
        thermalThrottle: Boolean, frameGenActive: Boolean, frameVsyncSeq: Long,
    ): Long {
        if (ff && isUnlimitedFf) { NativeCore.nativeSetFrameGenAlpha(0.0f); return System.nanoTime() }
        val stepNs = surfaceHost.targetFrameDurationNs
        if (ff) {
            NativeCore.nativeSetFrameGenAlpha(0.0f)
            val ffStepNs = if (effFfMult < 0.99f) (stepNs.toDouble() / effFfMult.coerceIn(0.25f, 0.99f)).toLong() else stepNs
            val nowNs = System.nanoTime()
            val nextTickNs = (prevTickNs + ffStepNs).coerceIn(nowNs - ffStepNs * 2L, nowNs + ffStepNs * 2L)
            if (nextTickNs > nowNs) sleepUntilNs(nextTickNs, thermalThrottle)
            return nextTickNs
        }
        if (slow) {
            NativeCore.nativeSetFrameGenAlpha(0.0f)
            val slowStepNs = stepNs * 2L
            val nowNs = System.nanoTime()
            val nextTickNs = (prevTickNs + slowStepNs).coerceIn(nowNs - slowStepNs * 2L, nowNs + slowStepNs * 2L)
            if (nextTickNs > nowNs) sleepUntilNs(nextTickNs, thermalThrottle)
            return nextTickNs
        }
        if (!surfaceHost.useVulkanState.value && !thermalThrottle && !frameGenActive && surfaceHost.displayRefreshHz in 58f..62f &&
            stepNs in 16_000_000L..17_500_000L && isActivityResumed
        ) {
            awaitNextChoreographerVsync(frameVsyncSeq)
            val vblankNs = lastVsyncNs.get()
            return if (vblankNs > 0L) vblankNs else System.nanoTime()
        }
        val nowNs = System.nanoTime()
        val maxLagNs = stepNs * 2L
        var nextTickNs = (prevTickNs + stepNs).coerceIn(nowNs - maxLagNs, nowNs + maxLagNs)
        val vblankNs = lastVsyncNs.get()
        if (isActivityResumed && vblankNs > 0L && stepNs > 0L) {
            val phaseDiff = (nextTickNs - vblankNs) % stepNs
            if (phaseDiff in 1L..(stepNs / 6L)) {
                nextTickNs -= phaseDiff / 2L
            }
        }
        val rem = nextTickNs - System.nanoTime()
        if (rem > 0L) {
            if (frameGenActive) {
                sleepUntilNs(nextTickNs - (stepNs / 2L), thermalThrottle)
                if (isRunning.get() && !isPaused.get() && !fastForward.get()) { NativeCore.nativeSetFrameGenAlpha(0.5f); surfaceHost.requestVideoRender() }
            }
            sleepUntilNs(nextTickNs, thermalThrottle)
        }
        return nextTickNs
    }

    fun togglePc10Hint(visible: Boolean? = null) {
        val next = visible ?: !pc10HintVisibleState.value; pc10HintVisibleState.value = next
        if (next) pollPc10Hint(forceRender = true)
    }

    private fun pollPc10Hint(forceRender: Boolean = false) {
        if (activeSystem != ConsoleSystem.PLAYCHOICE10) return
        var active = false; var rawJson: String? = null; var renderedOk = false
        coreLock.withLock {
            val h = nativeHandle
            if (h != 0L) {
                active = runCatching { NativeCore.nativePc10IsActive(h) }.getOrDefault(false)
                if (active) {
                    rawJson = runCatching { NativeCore.nativePc10GetHintInfo(h) }.getOrNull()
                    if (pc10HintVisibleState.value || forceRender) {
                        renderedOk = runCatching { NativeCore.nativePc10RenderHintRgba(h, pc10Pixels) }.getOrDefault(false)
                    }
                }
            }
        }
        val parsed = rawJson?.let { runCatching { parsePc10HintInfo(it) }.getOrNull() }
        val bmp = if (renderedOk) {
            pc10BufferIdx = (pc10BufferIdx + 1) and 1
            val target = pc10Bitmaps[pc10BufferIdx]?.takeIf { !it.isRecycled && it.width == 256 && it.height == 240 }
                ?: Bitmap.createBitmap(256, 240, Bitmap.Config.ARGB_8888).also { pc10Bitmaps[pc10BufferIdx] = it }
            target.setPixels(pc10Pixels, 0, 256, 0, 0, 256, 240); target
        } else null
        activityScope.launch(Dispatchers.Main) {
            if (parsed != null) pc10HintInfoState.value = parsed
            if (bmp != null && pc10HintVisibleState.value) pc10HintBitmapState.value = bmp
        }
    }

    fun applyCoreConfig() {
        val rom = romEntry ?: return
        coreLock.withLock { if (nativeHandle != 0L) applyCoreConfigLocked(nativeHandle, rom) }
        NativeCore.nativeAudioPause(shouldMuteAudio()); surfaceHost.syncPostProcessConfig(); surfaceHost.requestVideoRender()
    }

    fun applyCoreConfigLocked(h: Long, rom: RomEntry) {
        val ov = PerGameRuntimeOverrides.load(activity, rom).also { perGameOverrides = it }
        val cfg = ov.applyCoreConfig(NesPrefs.coreConfigState.value); val hc = raBridge.raHardcoreActive.get(); val thermal = isThermalThrottled.get()
        turboRateHz = cfg.turboRateHz.coerceIn(5, 30)
        player2TurboRateHz = cfg.player2TurboRateHz.coerceIn(5, 30)
        val effRewindMb = if (is32BitRuntime) cfg.rewindBufferMb.coerceIn(1, 16) else cfg.rewindBufferMb
        val effFilter = ov.applyFilter(NesPrefs.getOverlayProfile(activeSystem).shaderOverlay)
        NativeCore.nativeSetConfig(
            h, ov.applyCompiler(compilerModeResolver(cfg)), cfg.regionMode, cfg.nesPalette, cfg.removeSpriteLimit,
            if (hc) 0 else cfg.overclockMode, cfg.expAudioVrc6, cfg.expAudioVrc7, cfg.expAudioFds,
            cfg.expAudioMmc5, cfg.expAudioN163, cfg.fourScoreMode, cfg.zapperMode, cfg.fdsAutoInsert,
            cfg.biosFdsPath, cfg.overscanCrop, cfg.colorCorrectionMode,
            effFilter, cfg.audioHighpassMode, cfg.audioInterpMode,
            cfg.channelVolumes.toFloatArray(), cfg.masterVolume, if (thermal) 0 else cfg.runAheadFrames,
            if (hc) false else cfg.rewindEnabled, effRewindMb, cfg.rewindInterval,
            cfg.dynamicRateControl, cfg.drcMaxSkew, NesPrefs.getEffectiveOptimizationProfile(),
        )
        NativeCore.nativeSetUpscale(h, if (thermal) 1 else cfg.resolutionScale, if (thermal) NativeCore.UPSCALE_NONE else cfg.upscaleMode)
        NativeCore.nativeSetPerformance(h, if (hc) 100 else cfg.cpuOverclockPct, cfg.frameSkip)
        runCatching { NativeCore.nativeSetExpansionDevice(h, cfg.expansionDevice) }
        runCatching { NativeCore.nativeSetAudioLatencyMs(h, cfg.audioLatencyMs.coerceIn(6, 250)) }
        runCatching { NativeCore.nativeSetAudioStereoPanorama(h, cfg.audioStereoPanorama.coerceIn(0, 12)) }
        surfaceHost.updateNativeTimingFromFps(NativeCore.nativeGetVideoInfo(h, IntArray(2)))
        val opt = NesPrefs.getEffectiveOptimizationProfile()
        runCatching { NativeCore.nativeSetEmulationThreadTuning(opt != NativeCore.OPT_LITE, true) }
        NativeCore.getRomInfo(h)?.let { info ->
            val coreName = info.activeCore.ifBlank { NativeCore.CORE_BRAND_NAME }
            RetroAchievementsClient.currentCoreName = coreName
            activity.runOnUiThread { activeCoreLabelState.value = coreName }
        }
    }

    fun applyCheats(cheats: List<CheatItem>) {
        if (raBridge.raHardcoreActive.get()) {
            coreLock.withLock { if (nativeHandle != 0L) NativeCore.nativeCheatsClear(nativeHandle) }
            showToast(activity.getString(R.string.ra_hardcore_blocked_cheats)); return
        }
        if (!perGameOverrides.areCheatsEnabled()) {
            coreLock.withLock { if (nativeHandle != 0L) NativeCore.nativeCheatsClear(nativeHandle) }
            return
        }
        coreLock.withLock { if (nativeHandle != 0L) applyCheatsLocked(nativeHandle, cheats) }
    }

    fun applyCheatsLocked(h: Long, cheats: List<CheatItem>) {
        NativeCore.nativeCheatsClear(h); cheats.forEach { if (it.enabled) NativeCore.nativeCheatAdd(h, it.name, it.code, true) }
    }

    fun performRewindStep(onFlushAudio: (Long) -> Unit = { NativeCore.nativeFlushRewindAudio(it) }) {
        if (raBridge.raHardcoreActive.get()) { showToast(activity.getString(R.string.ra_hardcore_blocked_rewind)); return }
        val steps = resolveRewindTapSteps(NesPrefs.coreConfigState.value.rewindSpeedMultiplier)
        coreLock.withLock {
            if (nativeHandle == 0L) return
            var rc = 0; var didStep = false
            for (i in 0 until steps) { rc = NativeCore.nativeRewindStep(nativeHandle); if (rc == 0) didStep = true else break }
            onFlushAudio(nativeHandle)
            if (didStep) {
                saveManager.rewindFramesState.intValue = NativeCore.nativeRewindAvailableFrames(nativeHandle)
                surfaceHost.requestVideoRender(); triggerRewindTapGlow()
            } else {
                showToast(activity.getString(if (rc == NativeCore.STORM_ERR_HARDCORE_BLOCKED) R.string.ra_hardcore_blocked_rewind else R.string.toast_rewind_empty))
            }
        }
    }

    fun setRewindActive(enabled: Boolean) {
        if (enabled && raBridge.raHardcoreActive.get()) { showToast(activity.getString(R.string.ra_hardcore_blocked_rewind)); return }
        if (enabled && fastForward.get()) applyFastForwardState(false)
        if (enabled && !NesPrefs.coreConfigState.value.rewindEnabled) { NesPrefs.updateCoreConfig { it.copy(rewindEnabled = true) }; applyCoreConfig() }
        val h = nativeHandle
        if (enabled && h != 0L && coreLock.withLock { NativeCore.nativeRewindAvailableFrames(h) } <= 0) {
            rewindHeld.set(false); rewindHeldState.value = false; showToast(activity.getString(R.string.toast_rewind_empty)); return
        }
        rewindHeld.set(enabled); rewindHeldState.value = enabled
        if (h != 0L) { NativeCore.nativeSetRewindActive(h, enabled); if (!enabled) NativeCore.nativeFlushRewindAudio(h) }
        NativeCore.nativeAudioPause(shouldMuteAudio())
    }

    private fun triggerRewindTapGlow() {
        activityScope.launch(Dispatchers.Main) {
            rewindTapGlowJob?.cancel(); rewindTapGlowState.value = true
            rewindTapGlowJob = launch { delay(240L); rewindTapGlowState.value = false }
        }
    }

    fun shouldMuteAudio(): Boolean = NesPrefs.coreConfigState.value.let { cfg ->
        isPaused.get() || cfg.audioMuted || rewindHeld.get() || (fastForward.get() && cfg.muteAudioOnFastForward)
    }

    fun applyFastForwardState(enabled: Boolean): Float {
        if (enabled && rewindHeld.get()) setRewindActive(false)
        fastForward.set(enabled); fastForwardState.value = enabled
        if (enabled) { slowMotion.set(false); slowMotionState.value = false }
        val cfg = NesPrefs.coreConfigState.value
        val pace = resolveFastForwardPace(enabled, cfg.fastForwardMultiplier)
        val nativeMult = if (raBridge.raHardcoreActive.get()) pace.effectiveMult.coerceAtLeast(1.0f) else pace.effectiveMult
        coreLock.withLock { if (nativeHandle != 0L) NativeCore.nativeSetFastForward(nativeHandle, nativeMult) }
        NativeCore.nativeAudioPause(shouldMuteAudio()); return nativeMult
    }

    fun toggleSlowMotion() {
        val next = !slowMotion.get()
        slowMotion.set(next); slowMotionState.value = next
        if (next) { fastForward.set(false); fastForwardState.value = false }
        coreLock.withLock { if (nativeHandle != 0L) NativeCore.nativeSetFastForward(nativeHandle, if (next) 0.5f else 1.0f) }
        NativeCore.nativeAudioPause(shouldMuteAudio())
        showToast(if (next) "0.5x" else "1.0x")
    }

    fun frameAdvanceStep() {
        if (!isPaused.get()) setPaused(true)
        val p1 = inputBridge.computeFrameP1Mask(false)
        coreLock.withLock {
            val h = nativeHandle
            if (h != 0L) {
                NativeCore.nativeSetKeys(h, p1)
                for (slot in 1..3) NativeCore.nativeSetPlayerKeys(h, slot, inputBridge.computeFrameSlotMask(slot, false))
                NativeCore.nativeRunFrame(h)
            }
        }
        saveManager.livePauseFrameState.value = saveManager.captureLiveFrameBitmap()
        surfaceHost.requestVideoRender()
    }

    fun togglePauseMenu() = setPaused(!showPauseMenuState.value)

    fun setPaused(paused: Boolean, keepOverlayBitmap: Boolean = false) {
        if (paused && rewindHeld.get()) {
            rewindHeld.set(false); rewindHeldState.value = false
            val h = nativeHandle
            if (h != 0L) { NativeCore.nativeSetRewindActive(h, false); NativeCore.nativeFlushRewindAudio(h) }
        }
        isPaused.set(paused); showPauseMenuState.value = paused; NativeCore.nativeAudioPause(shouldMuteAudio())
        if (paused) {
            stopChoreographer()
            coreLock.withLock { if (nativeHandle != 0L) saveManager.rewindFramesState.intValue = NativeCore.nativeRewindAvailableFrames(nativeHandle) }
            saveManager.livePauseFrameState.value = saveManager.captureLiveFrameBitmap(); saveManager.flushSramIfDirty()
        } else {
            if (!keepOverlayBitmap) saveManager.livePauseFrameState.value = null
            pauseLock.withLock { pauseCondition.signalAll() }; ensureChoreographerRunning()
        }
    }

    fun refreshFdsStatus() {
        if (activeSystem != ConsoleSystem.FDS) return
        val status = IntArray(4)
        if (coreLock.withLock { nativeHandle != 0L && NativeCore.nativeFdsGetStatus(nativeHandle, status) == 0 }) {
            activity.runOnUiThread {
                if (!status.contentEquals(fdsStatusState.value)) {
                    fdsStatusState.value = status
                }
            }
        }
    }

    private fun scheduleFdsStatusPolls() {
        fdsPollJob?.cancel()
        fdsPollJob = activityScope.launch(Dispatchers.Default) {
            for (delayMs in listOf(150L, 450L, 500L, 500L)) {
                delay(delayMs); if (!isRunning.get()) break; refreshFdsStatus()
            }
        }
    }

    fun flipFdsSide(closePause: Boolean = false) {
        coreLock.withLock { if (nativeHandle != 0L) NativeCore.nativeFdsFlipSide(nativeHandle) }
        refreshFdsStatus(); scheduleFdsStatusPolls()
        showToast(activity.getString(R.string.action_fds_flip)); if (closePause) setPaused(false)
    }
    fun ejectInsertFds(closePause: Boolean = false) {
        coreLock.withLock { if (nativeHandle != 0L) NativeCore.nativeFdsEjectInsert(nativeHandle) }
        refreshFdsStatus(); scheduleFdsStatusPolls()
        showToast(activity.getString(R.string.action_fds_eject)); if (closePause) setPaused(false)
    }
    fun cycleFdsDiskSide() {
        if (activeSystem != ConsoleSystem.FDS) return
        val cur = fdsStatusState.value; val numDisks = cur.getOrElse(0) { 1 }.coerceIn(1, 4)
        val nextFlat = (cur.getOrElse(1) { 0 }.coerceIn(0, numDisks - 1) * 2 + cur.getOrElse(2) { 0 }.coerceIn(0, 1) + 1) % (numDisks * 2)
        val nextDisk = nextFlat / 2; val nextSide = nextFlat % 2
        coreLock.withLock { if (nativeHandle != 0L) NativeCore.nativeFdsSetDiskSide(nativeHandle, nextDisk, nextSide) }
        refreshFdsStatus(); scheduleFdsStatusPolls()
        showToast("FDS: Disk ${nextDisk + 1} Side ${if (nextSide == 0) "A" else "B"}")
    }
    fun insertCoin(slot: Int, closePause: Boolean = false) {
        coreLock.withLock { if (nativeHandle != 0L) NativeCore.nativeInsertCoin(nativeHandle, slot) }
        showToast(activity.getString(R.string.action_coin)); if (closePause) setPaused(false)
    }
    fun triggerZapperOffscreenReload() = inputBridge.triggerZapperOffscreenReload()
    fun onDepthModeChanged(dMode: Int) = depthMotion.onDepthModeChanged(dMode, isActivityResumed)
    fun onSensorChanged(event: SensorEvent?) = depthMotion.onSensorChanged(event, nativeHandle)


    fun onResume() {
        isActivityResumed = true; inputBridge.rebuildFastInputCache(); surfaceHost.onResume()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) registerThermalListenerApi29()
        raBridge.onResumeSync(); applyCoreConfig(); surfaceHost.requestVideoRender()
        if (!showPauseMenuState.value) { isPaused.set(false); pauseLock.withLock { pauseCondition.signalAll() }; ensureChoreographerRunning(); NativeCore.nativeAudioPause(shouldMuteAudio()) }
        depthMotion.registerIfNeeded()
    }
    fun onPause() {
        isActivityResumed = false; isPaused.set(true); stopChoreographer(); inputBridge.clearAllOnPause()
        NativeCore.nativeAudioPause(true); saveManager.flushSram(); saveManager.saveAutoStateOnExit(raBridge.raHardcoreActive.get())
        depthMotion.unregister()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) unregisterThermalListenerApi29()
        surfaceHost.onPause()
    }
    fun onStop() = saveManager.flushSram()
    fun onDestroy() {
        fdsPollJob?.cancel(); stopChoreographer(); isRunning.set(false); isPaused.set(false); surfaceHost.pendingVkRender.set(false)
        pauseLock.withLock { pauseCondition.signalAll() }; vsyncLock.withLock { vsyncCondition.signalAll() }
        val thread = emuThread; emuThread = null; thread?.interrupt()
        val recycledBitmaps = pc10Bitmaps.toList()
        pc10HintBitmapState.value = null
        surfaceHost.onDestroy()
        RetroAchievementsClient.currentCoreName = null; raBridge.dispose(); inputBridge.dispose()
        Thread({
            runCatching { thread?.join(4000L) }; saveManager.flushSram(); saveManager.saveAutoStateOnExit(raBridge.raHardcoreActive.get())
            coreLock.withLock { if (nativeHandle != 0L && (thread == null || !thread.isAlive)) { NativeCore.nativeDestroy(nativeHandle); nativeHandle = 0L } }
            saveManager.recycle(); recycledBitmaps.forEach { if (it != null && !it.isRecycled) it.recycle() }
        }, "StormNesTeardown").start()
    }
}
