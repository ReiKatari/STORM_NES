package com.stormnes.emulator.ui.emulator

import android.content.Context
import android.hardware.input.InputManager
import android.os.Handler
import android.os.Looper
import android.util.SparseArray
import android.util.SparseIntArray
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.stormnes.emulator.R
import com.stormnes.emulator.data.NesPrefs
import com.stormnes.emulator.model.FastForwardMode
import com.stormnes.emulator.model.GamepadAxisBinding
import com.stormnes.emulator.model.OverlayLayoutPreset
import com.stormnes.emulator.model.PhysicalAction
import com.stormnes.emulator.ui.emulator.overlay.formatFastForwardLabel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ru.stormgames.nes.NativeCore
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicIntegerArray
import kotlin.concurrent.withLock
import kotlin.math.abs

internal enum class PauseBackDecision {
    DISMISS_SUB_MODAL,
    RESUME_GAMEPLAY,
    OPEN_PAUSE_MENU,
}

internal fun resolvePauseBackDecision(
    isPausedMenuOpen: Boolean,
    hasOpenSubModal: Boolean = false,
): PauseBackDecision = when {
    hasOpenSubModal -> PauseBackDecision.DISMISS_SUB_MODAL
    isPausedMenuOpen -> PauseBackDecision.RESUME_GAMEPLAY
    else -> PauseBackDecision.OPEN_PAUSE_MENU
}

internal class AxisHotkeyEdgeTracker(
    private val slotCount: Int = 4,
    private val actionCount: Int = PhysicalAction.entries.size,
) {
    private val active = Array(slotCount) { BooleanArray(actionCount) }

    fun isActive(slot: Int, action: PhysicalAction): Boolean {
        val s = slot.coerceIn(0, slotCount - 1)
        return active[s][action.ordinal]
    }

    fun evaluateBindings(
        slot: Int,
        bindings: List<Triple<Int, PhysicalAction, Pair<Float, Float>>>,
        onEdge: (PhysicalAction, Boolean) -> Unit,
    ) {
        val s = slot.coerceIn(0, slotCount - 1)
        val slotState = active[s]
        val nextActive = BooleanArray(actionCount)
        for ((encoded, action, rawAndMin) in bindings) {
            if (action.coreKeyMask != 0) continue
            val ord = action.ordinal
            val wasActive = slotState[ord]
            val isPressed = GamepadAxisBinding.isAxisActive(
                encoded = encoded,
                rawValue = rawAndMin.first,
                wasActive = wasActive,
                rangeMin = rawAndMin.second,
            )
            if (isPressed) nextActive[ord] = true
        }
        val allActions = PhysicalAction.entries
        for (ord in 0 until actionCount) {
            val now = nextActive[ord]
            if (now != slotState[ord]) {
                slotState[ord] = now
                onEdge(allActions[ord], now)
            }
        }
    }

    fun releaseAll(onEdge: (PhysicalAction, Boolean) -> Unit) {
        val allActions = PhysicalAction.entries
        for (s in 0 until slotCount) {
            val slotState = active[s]
            for (ord in 0 until actionCount) {
                if (slotState[ord]) {
                    slotState[ord] = false
                    onEdge(allActions[ord], false)
                }
            }
        }
    }
}

internal class FastPlayerInputTable(
    val keyMasks: SparseIntArray,
    val turboMasks: SparseIntArray,
    val hotkeyActions: SparseArray<IntArray>,
    val axisCodes: IntArray,
    val axisPositive: BooleanArray,
    val axisCoreMasks: IntArray,
    val axisIsTurbo: BooleanArray,
    val axisActionOrdinals: IntArray,
    val boundAxisSet: SparseIntArray,
)

internal fun applyP1P2PortSwap(rawSlot: Int, swapP1P2: Boolean): Int {
    val s = rawSlot.coerceIn(0, 3)
    return if (swapP1P2) {
        when (s) {
            0 -> 1
            1 -> 0
            else -> s
        }
    } else {
        s
    }
}

private val NON_GAMEPAD_SENSOR_NAME_TOKENS = listOf(
    "fingerprint", "uinput-fpc", "goodix", "sensor", "accelerometer", "gyroscope", "magnetometer", "proximity",
)

internal fun isRealPhysicalGamepadDevice(
    name: String?,
    isVirtual: Boolean,
    sources: Int,
    hasGamepadButtons: Boolean,
    hasJoystickAxes: Boolean,
): Boolean {
    if (isVirtual) return false
    val lower = name?.lowercase().orEmpty()
    if (NON_GAMEPAD_SENSOR_NAME_TOKENS.any { lower.contains(it) }) return false
    val hasGamepadSrc = (sources and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
    val hasJoystickSrc = (sources and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
    if (!hasGamepadSrc && !hasJoystickSrc) return false
    return hasGamepadSrc || hasGamepadButtons || hasJoystickAxes
}

internal fun resolveExplicitPlayerAssignments(
    devices: List<Triple<Int, String, Pair<String, Int>>>, // id, descriptor, (name, controllerNumber)
    player1Descriptor: String = "",
    player2Descriptor: String = "",
): Map<Int, Int> {
    val result = LinkedHashMap<Int, Int>(devices.size)
    val usedSlots = BooleanArray(4)
    val assignedIds = HashSet<Int>(devices.size)

    fun bindPreferred(pref: String, targetSlot: Int) {
        val clean = pref.trim()
        if (clean.isBlank() || usedSlots[targetSlot]) return
        val match = devices.firstOrNull { (id, desc, nameCn) ->
            id !in assignedIds && (desc.equals(clean, ignoreCase = true) || nameCn.first.equals(clean, ignoreCase = true))
        }
        if (match != null) {
            usedSlots[targetSlot] = true
            assignedIds.add(match.first)
            result[match.first] = targetSlot
        }
    }

    bindPreferred(player1Descriptor, 0)
    bindPreferred(player2Descriptor, 1)

    val unassigned = ArrayList<Triple<Int, String, Pair<String, Int>>>()
    for (d in devices) {
        if (d.first in assignedIds) continue
        val cn = d.third.second
        if (cn in 1..4 && !usedSlots[cn - 1]) {
            usedSlots[cn - 1] = true
            assignedIds.add(d.first)
            result[d.first] = cn - 1
        } else {
            unassigned.add(d)
        }
    }
    for (d in unassigned) {
        val freeSlot = usedSlots.indexOfFirst { !it }
        val slot = if (freeSlot >= 0) {
            usedSlots[freeSlot] = true
            freeSlot
        } else 0
        result[d.first] = slot
    }
    return result
}

internal fun detectPhysicalGamepadDevices(
    im: InputManager?,
    player1Descriptor: String = "",
    player2Descriptor: String = "",
): List<Pair<InputDevice, Int>> {
    if (im == null) return emptyList()
    val padDevices = ArrayList<InputDevice>()
    for (id in im.inputDeviceIds) {
        val dev = im.getInputDevice(id) ?: continue
        val hasButtons = dev.hasKeys(
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_X,
            KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_BUTTON_SELECT,
            KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_R1,
        ).any { it }
        val hasAxes = dev.getMotionRange(MotionEvent.AXIS_X) != null && dev.getMotionRange(MotionEvent.AXIS_Y) != null
        if (isRealPhysicalGamepadDevice(dev.name, dev.isVirtual, dev.sources, hasButtons, hasAxes)) {
            padDevices.add(dev)
        }
    }
    val mapped = resolveExplicitPlayerAssignments(
        devices = padDevices.map { dev -> Triple(dev.id, dev.descriptor.orEmpty(), dev.name.orEmpty() to dev.controllerNumber) },
        player1Descriptor = player1Descriptor,
        player2Descriptor = player2Descriptor,
    )
    return padDevices.map { dev -> dev to (mapped[dev.id] ?: 0) }
}

internal fun routeCombinedSlotMasks(
    virtualPort: Int,
    touchKeyMask: Int,
    touchTurboMask: Int,
    turboPulse: Boolean,
    playerKeyMasks: IntArray,
    playerTurboMasks: IntArray,
    playerAxisKeyMasks: IntArray,
    playerAxisTurboMasks: IntArray,
    playerAxisDpadMasks: IntArray,
    sensorKeyMask: Int = 0,
): IntArray {
    val vPort = virtualPort.coerceIn(0, 3)
    return IntArray(4) { slot ->
        val touchKeys = if (vPort == slot) touchKeyMask else 0
        val touchTurbo = if (vPort == slot) touchTurboMask else 0
        val slotTurbo = if (turboPulse) touchTurbo or playerTurboMasks[slot] or playerAxisTurboMasks[slot] else 0
        val sensor = if (slot == 0) sensorKeyMask else 0
        touchKeys or playerKeyMasks[slot] or playerAxisKeyMasks[slot] or playerAxisDpadMasks[slot] or sensor or slotTurbo
    }
}

/**
 * Handles physical gamepad/keyboard mapping, multi-player slot assignment,
 * turbo/axis evaluation, Zapper touch aiming, Famicom microphone, and hotkeys.
 */
internal class EmulatorInputBridge(
    private val context: Context,
    private val activityScope: CoroutineScope,
    private val controller: EmulatorController,
    private val onSetRewindHeld: (Boolean) -> Unit,
    private val onToggleOrientationLock: () -> Unit = {},
    private val isAxisBinding: (Int) -> Boolean = { code -> GamepadAxisBinding.isAxis(code) },
) {
    val isGamepadConnectedState = mutableStateOf(false)
    val virtualPort = AtomicInteger(0)
    val touchKeyMask = AtomicInteger(0)
    val touchTurboMask = AtomicInteger(0)
    val playerKeyMasks = AtomicIntegerArray(4)
    val playerTurboMasks = AtomicIntegerArray(4)
    val playerAxisKeyMasks = AtomicIntegerArray(4)
    val playerAxisTurboMasks = AtomicIntegerArray(4)
    val playerAxisDpadMasks = AtomicIntegerArray(4)
    val sensorKeyMask = AtomicInteger(0)
    val zapperPadOverrideState = mutableStateOf(false)
    val zapperReticleState = mutableStateOf<Pair<Offset, Long>?>(null)
    val zapperReticleNormalizedState = mutableStateOf<Offset?>(null)
    val zapperFlashPulseState = mutableLongStateOf(0L)

    private var inputManagerRef: InputManager? = null
    private var inputDeviceListener: InputManager.InputDeviceListener? = null
    private var micReleaseJob: Job? = null
    private var startSelectComboLatched = false

    @Volatile private var deviceIdToPlayerSlot = SparseIntArray()
    @Volatile private var fastInputTables: Array<FastPlayerInputTable?> = arrayOfNulls(4)
    private val axisHotkeyTracker = AxisHotkeyEdgeTracker()

    fun registerDeviceListener() {
        val im = context.getSystemService(InputManager::class.java) ?: return
        inputManagerRef = im
        refreshConnectedGamepadState()
        val listener = object : InputManager.InputDeviceListener {
            override fun onInputDeviceAdded(deviceId: Int) = refreshConnectedGamepadState()
            override fun onInputDeviceRemoved(deviceId: Int) = refreshConnectedGamepadState()
            override fun onInputDeviceChanged(deviceId: Int) = refreshConnectedGamepadState()
        }
        inputDeviceListener = listener
        im.registerInputDeviceListener(listener, Handler(Looper.getMainLooper()))
    }

    fun unregisterDeviceListener() {
        inputDeviceListener?.let { l -> inputManagerRef?.unregisterInputDeviceListener(l) }
        inputDeviceListener = null
    }

    fun rebuildFastInputCache() {
        val tables = arrayOfNulls<FastPlayerInputTable>(4)
        for (player in 0 until 4) {
            val fastMap = runCatching { NesPrefs.buildFastKeyMap(player) }.getOrNull().orEmpty()
            val p1 = tables[0]
            if (player > 0 && fastMap.isEmpty() && p1 != null) {
                tables[player] = FastPlayerInputTable(
                    keyMasks = p1.keyMasks, turboMasks = p1.turboMasks, hotkeyActions = SparseArray(),
                    axisCodes = p1.axisCodes, axisPositive = p1.axisPositive, axisCoreMasks = p1.axisCoreMasks,
                    axisIsTurbo = p1.axisIsTurbo, axisActionOrdinals = IntArray(p1.axisActionOrdinals.size) { -1 },
                    boundAxisSet = p1.boundAxisSet,
                )
                continue
            }
            val keyMasks = SparseIntArray()
            val turboMasks = SparseIntArray()
            val hotkeyMap = SparseArray<IntArray>()
            val axCodes = ArrayList<Int>(); val axPos = ArrayList<Boolean>()
            val axMasks = ArrayList<Int>(); val axTurbo = ArrayList<Boolean>()
            val axOrds = ArrayList<Int>(); val boundAxes = SparseIntArray()

            for ((code, actions) in fastMap) {
                if (code == 0 || actions.isEmpty()) continue
                if (isAxisBinding(code)) {
                    val axis = GamepadAxisBinding.axisCode(code)
                    val pos = GamepadAxisBinding.isPositive(code)
                    boundAxes.put(axis, 1)
                    for (act in actions) {
                        axCodes.add(axis); axPos.add(pos)
                        axMasks.add(act.coreKeyMask); axTurbo.add(act.isTurbo)
                        axOrds.add(if (act.coreKeyMask == 0) act.ordinal else -1)
                    }
                } else {
                    var kMask = 0; var tMask = 0; var hkCount = 0
                    for (act in actions) {
                        if (act.coreKeyMask != 0) {
                            if (act.isTurbo) tMask = tMask or act.coreKeyMask else kMask = kMask or act.coreKeyMask
                        } else hkCount++
                    }
                    if (kMask != 0) keyMasks.put(code, kMask)
                    if (tMask != 0) turboMasks.put(code, tMask)
                    if (hkCount > 0) {
                        val arr = IntArray(hkCount)
                        var idx = 0
                        for (act in actions) if (act.coreKeyMask == 0) arr[idx++] = act.ordinal
                        hotkeyMap.put(code, arr)
                    }
                }
            }
            tables[player] = FastPlayerInputTable(
                keyMasks = keyMasks, turboMasks = turboMasks, hotkeyActions = hotkeyMap,
                axisCodes = axCodes.toIntArray(), axisPositive = axPos.toBooleanArray(),
                axisCoreMasks = axMasks.toIntArray(), axisIsTurbo = axTurbo.toBooleanArray(),
                axisActionOrdinals = axOrds.toIntArray(), boundAxisSet = boundAxes,
            )
        }
        fastInputTables = tables
    }

    fun refreshConnectedGamepadState() {
        val im = inputManagerRef ?: context.getSystemService(InputManager::class.java) ?: return
        val cfg = NesPrefs.coreConfigState.value
        val assignments = detectPhysicalGamepadDevices(im, cfg.player1DeviceDescriptor, cfg.player2DeviceDescriptor)
        val slotMap = SparseIntArray()
        for ((dev, slot) in assignments) {
            slotMap.put(dev.id, slot)
        }
        deviceIdToPlayerSlot = slotMap
        isGamepadConnectedState.value = assignments.isNotEmpty()
    }

    inline fun updateAtomicSlotMask(arr: AtomicIntegerArray, slot: Int, transform: (Int) -> Int) {
        while (true) {
            val prev = arr.get(slot)
            val next = transform(prev)
            if (prev == next || arr.compareAndSet(slot, prev, next)) break
        }
    }

    fun computeFrameP1Mask(turboPulse: Boolean): Int {
        val useTouch = virtualPort.get().coerceIn(0, 3) == 0
        val p1Touch = if (useTouch) touchKeyMask.get() else 0
        val p1TouchTurbo = if (useTouch) touchTurboMask.get() else 0
        val p1Turbo = if (turboPulse) p1TouchTurbo or playerTurboMasks.get(0) or playerAxisTurboMasks.get(0) else 0
        return p1Touch or playerKeyMasks.get(0) or playerAxisKeyMasks.get(0) or
            playerAxisDpadMasks.get(0) or sensorKeyMask.get() or p1Turbo
    }

    fun computeFrameSlotMask(slot: Int, turboPulse: Boolean): Int {
        val useTouch = virtualPort.get().coerceIn(0, 3) == slot
        val slotTouch = if (useTouch) touchKeyMask.get() else 0
        val slotTouchTurbo = if (useTouch) touchTurboMask.get() else 0
        val slotTurbo = if (turboPulse) slotTouchTurbo or playerTurboMasks.get(slot) or playerAxisTurboMasks.get(slot) else 0
        return slotTouch or playerKeyMasks.get(slot) or playerAxisKeyMasks.get(slot) or playerAxisDpadMasks.get(slot) or slotTurbo
    }

    fun pushCombinedKeys() {
        val h = controller.nativeHandle
        if (h == 0L) return
        val vPort = virtualPort.get().coerceIn(0, 3)
        val p1Touch = if (vPort == 0) touchKeyMask.get() else 0
        val p1 = p1Touch or playerKeyMasks.get(0) or playerAxisKeyMasks.get(0) or
            playerAxisDpadMasks.get(0) or sensorKeyMask.get()
        NativeCore.nativeSetKeys(h, p1)
        for (slot in 1..3) {
            val slotTouch = if (vPort == slot) touchKeyMask.get() else 0
            val slotMask = slotTouch or playerKeyMasks.get(slot) or playerAxisKeyMasks.get(slot) or playerAxisDpadMasks.get(slot)
            NativeCore.nativeSetPlayerKeys(h, slot, slotMask)
        }
    }

    fun pulseCoreKey(playerSlot: Int, keyBit: Int) {
        val slot = playerSlot.coerceIn(0, 3)
        updateAtomicSlotMask(playerKeyMasks, slot) { it or keyBit }
        pushCombinedKeys()
        activityScope.launch(Dispatchers.Main) {
            delay(100L)
            updateAtomicSlotMask(playerKeyMasks, slot) { it and keyBit.inv() }
            pushCombinedKeys()
        }
    }

    fun resolvePlayerSlot(deviceId: Int): Int {
        val raw = if (deviceId < 0) {
            0
        } else {
            val idx = deviceIdToPlayerSlot.indexOfKey(deviceId)
            if (idx >= 0) deviceIdToPlayerSlot.valueAt(idx).coerceIn(0, 3) else 0
        }
        return applyP1P2PortSwap(raw, NesPrefs.coreConfigState.value.swapPlayer1And2Ports)
    }

    fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean? = handleKeyEvent(keyCode, event, pressed = true)

    fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean? = handleKeyEvent(keyCode, event, pressed = false)

    private fun handleKeyEvent(keyCode: Int, event: KeyEvent?, pressed: Boolean): Boolean? {
        if (keyCode == KeyEvent.KEYCODE_UNKNOWN) return null
        if (pressed && (keyCode == KeyEvent.KEYCODE_MENU || keyCode == KeyEvent.KEYCODE_BUTTON_MODE)) {
            if (event == null || event.repeatCount == 0) controller.togglePauseMenu()
            return true
        }
        val slot = resolvePlayerSlot(event?.deviceId ?: -1)
        val table = fastInputTables[slot] ?: fastInputTables[0] ?: return null
        val kMask = table.keyMasks.get(keyCode, 0)
        val tMask = table.turboMasks.get(keyCode, 0)
        val hkOrds = table.hotkeyActions.get(keyCode)
        if (kMask == 0 && tMask == 0 && hkOrds == null) {
            if (pressed && (keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE || keyCode == KeyEvent.KEYCODE_INFO)) {
                if (event == null || event.repeatCount == 0) controller.togglePauseMenu()
                return true
            }
            return null
        }

        var updatedMask = false
        if (tMask != 0) {
            updateAtomicSlotMask(playerTurboMasks, slot) { if (pressed) it or tMask else it and tMask.inv() }
            updatedMask = true
        }
        if (kMask != 0) {
            updateAtomicSlotMask(playerKeyMasks, slot) { if (pressed) it or kMask else it and kMask.inv() }
            updatedMask = true
        }
        if (hkOrds != null && (!pressed || event == null || event.repeatCount == 0)) {
            val allActions = PhysicalAction.entries
            for (i in hkOrds.indices) {
                val ord = hkOrds[i]
                if (ord in allActions.indices) handleHotkey(allActions[ord], pressed)
            }
        }
        if (updatedMask) {
            pushCombinedKeys()
            if (slot == 0) {
                val ssMask = NativeCore.KEY_START or NativeCore.KEY_SELECT
                val ssHeld = (playerKeyMasks.get(0) and ssMask) == ssMask
                if (ssHeld && !startSelectComboLatched && pressed) {
                    startSelectComboLatched = true
                    controller.togglePauseMenu()
                } else if (!ssHeld) {
                    startSelectComboLatched = false
                }
            }
        }
        return true
    }

    fun onGenericMotionEvent(event: MotionEvent?): Boolean {
        if (event == null) return false
        val isJoystick = (event.source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
        val isGamepad = (event.source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
        if (!isJoystick && !isGamepad) return false

        val slot = resolvePlayerSlot(event.deviceId)
        val table = fastInputTables[slot] ?: fastInputTables[0]
        var customKeyBits = 0
        var customTurboBits = 0
        if (table != null) {
            val allActions = PhysicalAction.entries
            val dev = event.device
            val hotkeySamples = ArrayList<Triple<Int, PhysicalAction, Pair<Float, Float>>>(4)
            for (i in table.axisCodes.indices) {
                val axis = table.axisCodes[i]
                val encoded = GamepadAxisBinding.encode(axis, table.axisPositive[i])
                val rawVal = event.getAxisValue(axis)
                val rangeMin = dev?.getMotionRange(axis, event.source)?.min ?: 0.0f
                val cMask = table.axisCoreMasks[i]
                if (cMask != 0) {
                    if (GamepadAxisBinding.isAxisActive(encoded, rawVal, wasActive = false, rangeMin = rangeMin)) {
                        if (table.axisIsTurbo[i]) customTurboBits = customTurboBits or cMask
                        else customKeyBits = customKeyBits or cMask
                    }
                } else {
                    val actOrd = table.axisActionOrdinals[i]
                    if (actOrd in allActions.indices) {
                        hotkeySamples.add(Triple(encoded, allActions[actOrd], rawVal to rangeMin))
                    }
                }
            }
            axisHotkeyTracker.evaluateBindings(slot, hotkeySamples, ::handleHotkey)
        }
        playerAxisKeyMasks.set(slot, customKeyBits)
        playerAxisTurboMasks.set(slot, customTurboBits)

        val boundSet = table?.boundAxisSet
        val hatX = if (boundSet != null && boundSet.indexOfKey(MotionEvent.AXIS_HAT_X) >= 0) 0f else event.getAxisValue(MotionEvent.AXIS_HAT_X)
        val hatY = if (boundSet != null && boundSet.indexOfKey(MotionEvent.AXIS_HAT_Y) >= 0) 0f else event.getAxisValue(MotionEvent.AXIS_HAT_Y)
        val stickX = if (boundSet != null && boundSet.indexOfKey(MotionEvent.AXIS_X) >= 0) 0f else event.getAxisValue(MotionEvent.AXIS_X)
        val stickY = if (boundSet != null && boundSet.indexOfKey(MotionEvent.AXIS_Y) >= 0) 0f else event.getAxisValue(MotionEvent.AXIS_Y)
        val ax = if (abs(hatX) > 0.3f) hatX else stickX
        val ay = if (abs(hatY) > 0.3f) hatY else stickY
        val cfg = NesPrefs.coreConfigState.value
        val dzPct = if (slot == 0) cfg.player1DeadzonePercent else cfg.player2DeadzonePercent
        val dz = (dzPct.coerceIn(10, 70) / 100f)

        var maskBits = 0
        if (ax < -dz) maskBits = maskBits or NativeCore.KEY_LEFT
        if (ax > dz) maskBits = maskBits or NativeCore.KEY_RIGHT
        if (ay < -dz) maskBits = maskBits or NativeCore.KEY_UP
        if (ay > dz) maskBits = maskBits or NativeCore.KEY_DOWN
        playerAxisDpadMasks.set(slot, maskBits)
        pushCombinedKeys()
        return true
    }

    fun handleHotkey(action: PhysicalAction, pressed: Boolean) {
        val cfg = NesPrefs.coreConfigState.value
        when (action) {
            PhysicalAction.FAST_FORWARD -> {
                if (cfg.fastForwardMode == FastForwardMode.HOLD.prefValue) {
                    controller.applyFastForwardState(pressed)
                } else if (pressed) {
                    val next = !controller.fastForward.get()
                    val mult = controller.applyFastForwardState(next)
                    val label = formatFastForwardLabel(mult, context.getString(R.string.ff_speed_unlimited))
                    controller.showToast(
                        if (next) context.getString(R.string.toast_ff_on_label_fmt, label)
                        else context.getString(R.string.toast_ff_off),
                    )
                }
            }
            PhysicalAction.HOLD_FAST_FORWARD -> controller.applyFastForwardState(pressed)
            PhysicalAction.OPEN_MENU, PhysicalAction.PAUSE_TOGGLE -> if (pressed) controller.togglePauseMenu()
            PhysicalAction.TOGGLE_SOFT_INPUT -> if (pressed) {
                NesPrefs.updateCoreConfig { it.copy(showTouchControls = !it.showTouchControls) }
            }
            PhysicalAction.SCREEN_VIEW_LOCK -> if (pressed) {
                NesPrefs.updateCoreConfig { it.copy(screenViewLocked = !it.screenViewLocked) }
                controller.showToast(
                    context.getString(
                        if (NesPrefs.coreConfigState.value.screenViewLocked) R.string.screen_view_locked_toast
                        else R.string.screen_view_unlocked_toast,
                    ),
                )
            }
            PhysicalAction.TAKE_SCREENSHOT -> if (pressed) controller.saveManager.captureScreenshot()
            PhysicalAction.RESET_ROM -> if (pressed) {
                val h = controller.nativeHandle
                if (h != 0L) NativeCore.nativeReset(h)
            }
            PhysicalAction.REWIND -> onSetRewindHeld(pressed)
            PhysicalAction.SLOW_MOTION -> if (pressed) controller.toggleSlowMotion()
            PhysicalAction.FRAME_ADVANCE -> if (pressed) controller.frameAdvanceStep()
            PhysicalAction.QUICK_SAVE -> if (pressed) controller.saveManager.saveStateSlot(0)
            PhysicalAction.QUICK_LOAD -> if (pressed) controller.saveManager.loadStateSlot(0)
            PhysicalAction.SAVE_SLOT_PREV -> if (pressed) {
                val next = if (NesPrefs.getActiveQuickSlot() <= 1) 10 else NesPrefs.getActiveQuickSlot() - 1
                NesPrefs.setActiveQuickSlot(next)
                controller.showToast(context.getString(R.string.pause_quick_slot_fmt, next))
            }
            PhysicalAction.SAVE_SLOT_NEXT -> if (pressed) {
                val next = if (NesPrefs.getActiveQuickSlot() >= 10) 1 else NesPrefs.getActiveQuickSlot() + 1
                NesPrefs.setActiveQuickSlot(next)
                controller.showToast(context.getString(R.string.pause_quick_slot_fmt, next))
            }
            PhysicalAction.LOCK_ROTATION -> if (pressed) onToggleOrientationLock()
            PhysicalAction.CYCLE_LAYOUT -> if (pressed) {
                val presets = listOf(
                    OverlayLayoutPreset.CLASSIC_HANDHELD,
                    OverlayLayoutPreset.WIDE_GRIP,
                    OverlayLayoutPreset.COMPACT_MINIMAL,
                    OverlayLayoutPreset.FLOATING_GLASS,
                )
                val sys = controller.activeSystem
                val cur = OverlayLayoutPreset.fromKey(NesPrefs.overlayStateFor(sys).value.layoutPreset)
                val next = presets[(presets.indexOf(cur) + 1) % presets.size]
                NesPrefs.updateOverlayProfile(sys) { it.copy(layoutPreset = next.key) }
                controller.showToast(next.name.replace('_', ' '))
            }
            else -> {}
        }
    }

    fun handleZapperTouch(ev: MotionEvent, screenRect: Rect): Boolean {
        if (controller.nativeHandle == 0L || screenRect.width <= 1f || screenRect.height <= 1f) return false
        val action = ev.actionMasked
        val pressed = action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE
        val inside = ev.x in screenRect.left..screenRect.right && ev.y in screenRect.top..screenRect.bottom
        val nx = ((ev.x - screenRect.left) / screenRect.width).coerceIn(0f, 1f)
        val ny = ((ev.y - screenRect.top) / screenRect.height).coerceIn(0f, 1f)
        if (action == MotionEvent.ACTION_DOWN) {
            val now = System.currentTimeMillis()
            zapperReticleState.value = Offset(ev.x, ev.y) to now
            zapperReticleNormalizedState.value = Offset(nx, ny)
            zapperFlashPulseState.longValue = now
        } else if (action == MotionEvent.ACTION_MOVE) {
            zapperReticleNormalizedState.value = Offset(nx, ny)
        }
        controller.coreLock.withLock {
            val h = controller.nativeHandle
            if (h != 0L) NativeCore.nativeSetZapper(h, nx, ny, pressed, !inside)
        }
        return action != MotionEvent.ACTION_UP && action != MotionEvent.ACTION_CANCEL
    }

    fun triggerZapperOffscreenReload() {
        controller.coreLock.withLock {
            val h = controller.nativeHandle
            if (h != 0L) NativeCore.nativeSetZapper(h, 0.0f, 0.0f, true, true)
        }
        activityScope.launch(Dispatchers.Main) {
            delay(80L)
            controller.coreLock.withLock {
                val h = controller.nativeHandle
                if (h != 0L) NativeCore.nativeSetZapper(h, 0.0f, 0.0f, false, false)
            }
        }
        controller.showToast("Zapper: Reload")
    }

    fun setMicPressed(pressed: Boolean) {
        controller.coreLock.withLock {
            val h = controller.nativeHandle
            if (h != 0L) NativeCore.nativeSetMic(h, pressed)
        }
    }

    fun pulseMic() {
        setMicPressed(true)
        micReleaseJob?.cancel()
        micReleaseJob = activityScope.launch(Dispatchers.Main) {
            delay(220L)
            setMicPressed(false)
        }
    }

    fun clearAllOnPause() {
        micReleaseJob?.cancel()
        axisHotkeyTracker.releaseAll(::handleHotkey)
        if (controller.rewindHeld.get()) onSetRewindHeld(false)
        startSelectComboLatched = false
        sensorKeyMask.set(0)
        for (slot in 0..3) {
            playerKeyMasks.set(slot, 0); playerTurboMasks.set(slot, 0)
            playerAxisKeyMasks.set(slot, 0); playerAxisTurboMasks.set(slot, 0); playerAxisDpadMasks.set(slot, 0)
        }
        pushCombinedKeys()
    }

    fun dispose() {
        micReleaseJob?.cancel()
        sensorKeyMask.set(0)
        unregisterDeviceListener()
    }
}
