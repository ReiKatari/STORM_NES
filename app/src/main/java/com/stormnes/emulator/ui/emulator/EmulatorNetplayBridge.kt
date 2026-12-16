package com.stormnes.emulator.ui.emulator

import androidx.compose.runtime.mutableStateOf
import com.stormnes.emulator.netplay.StormInternetRelayClient
import ru.stormgames.nes.NativeCore

/**
 * Bridges unified netplay state, LAN discovery, and per-frame input/state
 * synchronization between the emulation loop and UI overlays.
 */
internal class EmulatorNetplayBridge {
    val linkStatusState = mutableStateOf(LinkStatusInfo())

    private var lastNetplayActive = false

    fun refreshLinkStatus(nativeHandle: Long = 0L): LinkStatusInfo {
        val st = if (nativeHandle != 0L) {
            val raw = runCatching { NativeCore.nativeNetplayGetStatus(nativeHandle) }.getOrNull()
            val info = if (!raw.isNullOrBlank()) NativeCore.parseNetplayStatus(raw) else null
            if (info != null && info.active && info.mode != NativeCore.NETPLAY_MODE_NONE) {
                LinkStatusInfo(
                    active = true,
                    playerCount = info.playerCount.coerceAtLeast(1),
                    statusText = info.statusText,
                )
            } else {
                LinkStatusInfo()
            }
        } else {
            LinkStatusInfo()
        }
        linkStatusState.value = st
        return st
    }

    /**
     * Synchronizes netplay state and remote/local player masks inside [coreLock].
     * Returns true when connected netplay handled player key injection for this frame.
     */
    fun syncEmulationFrameLocked(nativeHandle: Long, frameCounter: Int, p1Combined: Int): Boolean {
        val netRaw = if (frameCounter % 4 == 0 || lastNetplayActive) {
            runCatching { NativeCore.nativeNetplayGetStatus(nativeHandle) }.getOrNull()
        } else {
            null
        }
        val netInfo = if (netRaw != null) NativeCore.parseNetplayStatus(netRaw) else null
        val isRemoteNetplay = netInfo != null && netInfo.active &&
            netInfo.mode != NativeCore.NETPLAY_MODE_NONE &&
            netInfo.mode != NativeCore.NETPLAY_MODE_LOCAL
        if (isRemoteNetplay && !lastNetplayActive) {
            runCatching { NativeCore.nativeNetplaySyncState(nativeHandle) }
        }
        lastNetplayActive = isRemoteNetplay

        if (isRemoteNetplay && netInfo != null && netInfo.connected) {
            val localSlot = netInfo.playerSlot.coerceIn(0, 3)
            NativeCore.nativeSetPlayerKeys(nativeHandle, localSlot, p1Combined)
            return true
        }
        return false
    }

    fun discoverLanRooms(timeoutMs: Int = 600): List<NativeCore.NetplayLanRoomInfo> {
        val raw = runCatching { NativeCore.nativeNetplayDiscoverLan(timeoutMs) }.getOrNull()
        return NativeCore.parseNetplayLanRooms(raw)
    }

    fun startLocalHost(nativeHandle: Long, gameTitle: String): Int {
        if (nativeHandle == 0L) return -1
        return runCatching { NativeCore.nativeNetplayStartLocal(nativeHandle, gameTitle) }.getOrDefault(-1).also {
            refreshLinkStatus(nativeHandle)
        }
    }

    fun startLanHost(nativeHandle: Long, gameTitle: String, roomName: String, tcpPort: Int): Int {
        if (nativeHandle == 0L) return -1
        return runCatching {
            NativeCore.nativeNetplayStartLanHost(nativeHandle, gameTitle, roomName, tcpPort)
        }.getOrDefault(-1).also {
            refreshLinkStatus(nativeHandle)
        }
    }

    fun joinLanRoom(nativeHandle: Long, hostIp: String, tcpPort: Int): Int {
        if (nativeHandle == 0L) return -1
        return runCatching {
            NativeCore.nativeNetplayStartLanClient(nativeHandle, hostIp, tcpPort)
        }.getOrDefault(-1).also {
            refreshLinkStatus(nativeHandle)
        }
    }

    fun stopNetplay(nativeHandle: Long) {
        StormInternetRelayClient.shared.stopRelayLoop()
        if (nativeHandle != 0L) {
            runCatching { NativeCore.nativeNetplayStop(nativeHandle) }
        }
        lastNetplayActive = false
        linkStatusState.value = LinkStatusInfo()
    }

    fun resetState() {
        StormInternetRelayClient.shared.stopRelayLoop()
        lastNetplayActive = false
        linkStatusState.value = LinkStatusInfo()
    }
}
