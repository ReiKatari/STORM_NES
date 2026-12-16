package com.stormnes.emulator.data

import android.content.Context
import com.stormnes.emulator.model.PhysicalAction

internal object NesInputAndRaPrefsHelper {
    private fun playerKeyPref(player: Int, action: PhysicalAction): String =
        if (player <= 0) "key_map_${action.name}" else "key_map_p${player + 1}_${action.name}"

    fun getPlayerKeyCodeForAction(player: Int, action: PhysicalAction): Int {
        val p = player.coerceIn(0, 3)
        val def = if (p == 0 || action.coreKeyMask != 0) action.defaultKeyCode else 0
        if (!NesPrefs.isInitialized()) return def
        return NesPrefs.prefs.getInt(playerKeyPref(p, action), def)
    }

    fun setPlayerKeyCodeForAction(player: Int, action: PhysicalAction, keyCode: Int) {
        val p = player.coerceIn(0, 3)
        NesPrefs.prefs.edit().putInt(playerKeyPref(p, action), keyCode).apply()
        NesPrefs.fastKeyMaps.remove(p)
    }

    fun clearPlayerKeyCodeForAction(player: Int, action: PhysicalAction) {
        val p = player.coerceIn(0, 3)
        NesPrefs.prefs.edit().putInt(playerKeyPref(p, action), 0).apply()
        NesPrefs.fastKeyMaps.remove(p)
    }

    fun clearAllPlayerKeyMappings(player: Int) {
        val p = player.coerceIn(0, 3)
        val edit = NesPrefs.prefs.edit()
        PhysicalAction.entries.forEach { edit.putInt(playerKeyPref(p, it), 0) }
        edit.apply()
        NesPrefs.fastKeyMaps.remove(p)
    }

    fun resetPlayerKeyMappings(player: Int) {
        val p = player.coerceIn(0, 3)
        val edit = NesPrefs.prefs.edit()
        PhysicalAction.entries.forEach { edit.remove(playerKeyPref(p, it)) }
        edit.apply()
        NesPrefs.fastKeyMaps.remove(p)
    }

    fun swapPlayerKeyMappings(playerA: Int = 0, playerB: Int = 1) {
        val pA = playerA.coerceIn(0, 3)
        val pB = playerB.coerceIn(0, 3)
        if (pA == pB || !NesPrefs.isInitialized()) return
        val hasCustomA = PhysicalAction.entries.any { NesPrefs.prefs.contains(playerKeyPref(pA, it)) }
        val hasCustomB = PhysicalAction.entries.any { NesPrefs.prefs.contains(playerKeyPref(pB, it)) }
        if (!hasCustomA && !hasCustomB) return
        val edit = NesPrefs.prefs.edit()
        for (action in PhysicalAction.entries) {
            if (pA > 0 && pB > 0 || action.coreKeyMask != 0) {
                val kA = getPlayerKeyCodeForAction(pA, action)
                val kB = getPlayerKeyCodeForAction(pB, action)
                edit.putInt(playerKeyPref(pA, action), kB)
                edit.putInt(playerKeyPref(pB, action), kA)
            }
        }
        edit.apply()
        NesPrefs.fastKeyMaps.remove(pA)
        NesPrefs.fastKeyMaps.remove(pB)
    }

    fun buildFastKeyMap(player: Int): Map<Int, List<PhysicalAction>> {
        val p = player.coerceIn(0, 3)
        NesPrefs.fastKeyMaps[p]?.let { return it }
        val built = HashMap<Int, MutableList<PhysicalAction>>(PhysicalAction.entries.size)
        for (action in PhysicalAction.entries) {
            val code = getPlayerKeyCodeForAction(p, action)
            if (code != 0) {
                built.getOrPut(code) { ArrayList(2) }.add(action)
            }
        }
        val frozen = built.mapValues { (_, list) -> list.toList() }
        NesPrefs.fastKeyMaps[p] = frozen
        return frozen
    }

    fun getKeyCodeForAction(action: PhysicalAction): Int =
        getPlayerKeyCodeForAction(0, action)

    fun setKeyCodeForAction(action: PhysicalAction, keyCode: Int) {
        setPlayerKeyCodeForAction(0, action, keyCode)
    }

    fun clearKeyCodeForAction(action: PhysicalAction) {
        clearPlayerKeyCodeForAction(0, action)
    }

    fun clearAllKeyMappings() {
        clearAllPlayerKeyMappings(0)
    }

    fun resetKeyMappings() {
        resetPlayerKeyMappings(0)
    }

    fun loadPauseTileOrder(context: Context): List<String> {
        val raw = context.getSharedPreferences("storm_nes_ui_prefs", Context.MODE_PRIVATE)
            .getString("pause_tile_order", "") ?: ""
        return raw.split(',').map { it.trim() }.filter { it.isNotEmpty() }
    }

    fun getPauseTileOrder(): List<String> {
        val ctx = NesPrefs.appContextOrNull()
        if (ctx != null && NesPrefs.pauseTileOrderState.value.isEmpty()) {
            val loaded = loadPauseTileOrder(ctx)
            if (loaded.isNotEmpty()) NesPrefs.pauseTileOrderState.value = loaded
        }
        return NesPrefs.pauseTileOrderState.value
    }

    fun setPauseTileOrder(order: List<String>) {
        val copy = order.map { it.trim() }.filter { it.isNotEmpty() }
        NesPrefs.pauseTileOrderState.value = copy
        NesPrefs.appContextOrNull()?.let { ctx ->
            val edit = ctx.getSharedPreferences("storm_nes_ui_prefs", Context.MODE_PRIVATE).edit()
            if (copy.isEmpty()) edit.remove("pause_tile_order")
            else edit.putString("pause_tile_order", copy.joinToString(","))
            edit.apply()
        }
    }

    fun getHiddenPauseTiles(): Set<String> =
        if (NesPrefs.isInitialized()) (NesPrefs.prefs.getStringSet("pause_menu_hidden_tiles", emptySet())?.toSet() ?: emptySet())
        else NesPrefs.hiddenPauseTilesState.value

    fun setHiddenPauseTiles(keys: Set<String>) {
        val copy = keys.toSet()
        NesPrefs.hiddenPauseTilesState.value = copy
        if (NesPrefs.isInitialized()) {
            NesPrefs.prefs.edit().putStringSet("pause_menu_hidden_tiles", HashSet(copy)).apply()
        }
    }

    fun getActiveQuickSlot(): Int =
        if (NesPrefs.isInitialized()) NesPrefs.prefs.getInt("active_quick_slot", 1).coerceIn(1, 10)
        else NesPrefs.activeQuickSlotState.intValue

    fun setActiveQuickSlot(slot: Int) {
        val clamped = slot.coerceIn(1, 10)
        NesPrefs.activeQuickSlotState.intValue = clamped
        if (NesPrefs.isInitialized()) {
            NesPrefs.prefs.edit().putInt("active_quick_slot", clamped).apply()
        }
    }

    fun getRaUsername(): String = NesPrefs.prefs.getString("ra_username", "") ?: ""
    fun getRaToken(): String = NesPrefs.prefs.getString("ra_token", "") ?: ""
    fun isRaEnabled(): Boolean = NesPrefs.prefs.getBoolean("ra_enabled", true)
    fun isRaHardcore(): Boolean = NesPrefs.prefs.getBoolean("ra_hardcore", false)
    fun isRaRichPresence(): Boolean = NesPrefs.prefs.getBoolean("ra_rich_presence", true)
    fun isRaEncore(): Boolean = NesPrefs.prefs.getBoolean("ra_encore", false)
    fun isRaUnofficial(): Boolean = NesPrefs.prefs.getBoolean("ra_unofficial", false)
    fun isRaNotifications(): Boolean = NesPrefs.prefs.getBoolean("ra_notifications", true)
    fun isRaOfflineSoftcore(): Boolean = NesPrefs.prefs.getBoolean("ra_offline_softcore", true)
    fun isRaChallengeIndicators(): Boolean = NesPrefs.prefs.getBoolean("ra_challenge_indicators", true)
    fun isRaProgressIndicators(): Boolean = NesPrefs.prefs.getBoolean("ra_progress_indicators", true)
    fun isRaLeaderboardIndicators(): Boolean = NesPrefs.prefs.getBoolean("ra_leaderboard_indicators", true)
    fun isLeaderboardPopupsEnabled(): Boolean = isRaLeaderboardIndicators()
    fun getRaNotifPosition(): String = NesPrefs.prefs.getString("ra_notif_position", "top") ?: "top"
    fun getRaNotifStyle(): String = NesPrefs.prefs.getString("ra_notif_style", "detailed") ?: "detailed"
    fun getRaNotifSound(): String = NesPrefs.prefs.getString("ra_notif_sound", "chime") ?: "chime"
    fun getRaPendingQueueCount(): Int {
        val raw = getRaPendingQueueJson()
        return runCatching { org.json.JSONArray(raw).length() }.getOrDefault(0)
    }
    fun getRaPoints(): Int = NesPrefs.prefs.getInt("ra_points", 0)
    fun getRaSoftcorePoints(): Int = NesPrefs.prefs.getInt("ra_softcore_points", 0)
    fun getRaRank(): Int = NesPrefs.prefs.getInt("ra_rank", 0)
    fun getRaMotto(): String = NesPrefs.prefs.getString("ra_motto", "") ?: ""

    fun setRaCredentials(username: String, token: String) {
        NesPrefs.prefs.edit().putString("ra_username", username).putString("ra_token", token).apply()
        NesPrefs.raRevisionState.intValue++
    }
    fun setRaProfileStats(points: Int, softcorePoints: Int, rank: Int, motto: String) {
        NesPrefs.prefs.edit()
            .putInt("ra_points", points)
            .putInt("ra_softcore_points", softcorePoints)
            .putInt("ra_rank", rank)
            .putString("ra_motto", motto)
            .apply()
        NesPrefs.raRevisionState.intValue++
    }
    fun setRaEnabled(v: Boolean) { NesPrefs.prefs.edit().putBoolean("ra_enabled", v).apply(); NesPrefs.raRevisionState.intValue++ }
    fun setRaHardcore(v: Boolean) {
        NesPrefs.raHardcoreState.value = v
        NesPrefs.prefs.edit().putBoolean("ra_hardcore", v).apply()
        NesPrefs.raRevisionState.intValue++
    }
    fun setRaRichPresence(v: Boolean) { NesPrefs.prefs.edit().putBoolean("ra_rich_presence", v).apply(); NesPrefs.raRevisionState.intValue++ }
    fun setRaEncore(v: Boolean) { NesPrefs.prefs.edit().putBoolean("ra_encore", v).apply(); NesPrefs.raRevisionState.intValue++ }
    fun setRaUnofficial(v: Boolean) { NesPrefs.prefs.edit().putBoolean("ra_unofficial", v).apply(); NesPrefs.raRevisionState.intValue++ }
    fun setRaNotifications(v: Boolean) { NesPrefs.prefs.edit().putBoolean("ra_notifications", v).apply(); NesPrefs.raRevisionState.intValue++ }
    fun setRaOfflineSoftcore(v: Boolean) { NesPrefs.prefs.edit().putBoolean("ra_offline_softcore", v).apply(); NesPrefs.raRevisionState.intValue++ }
    fun setRaChallengeIndicators(v: Boolean) { NesPrefs.prefs.edit().putBoolean("ra_challenge_indicators", v).apply(); NesPrefs.raRevisionState.intValue++ }
    fun setRaProgressIndicators(v: Boolean) { NesPrefs.prefs.edit().putBoolean("ra_progress_indicators", v).apply(); NesPrefs.raRevisionState.intValue++ }
    fun setRaLeaderboardIndicators(v: Boolean) { NesPrefs.prefs.edit().putBoolean("ra_leaderboard_indicators", v).apply(); NesPrefs.raRevisionState.intValue++ }
    fun setLeaderboardPopupsEnabled(v: Boolean) { setRaLeaderboardIndicators(v) }
    fun setRaNotifPosition(v: String) { NesPrefs.prefs.edit().putString("ra_notif_position", v).apply(); NesPrefs.raRevisionState.intValue++ }
    fun setRaNotifStyle(v: String) { NesPrefs.prefs.edit().putString("ra_notif_style", v).apply(); NesPrefs.raRevisionState.intValue++ }
    fun setRaNotifSound(v: String) { NesPrefs.prefs.edit().putString("ra_notif_sound", v).apply(); NesPrefs.raRevisionState.intValue++ }

    fun getRaPendingQueueJson(): String {
        return try {
            NesPrefs.prefs.getString("ra_pending_queue", "[]")?.takeIf { it.isNotBlank() } ?: "[]"
        } catch (_: ClassCastException) {
            val legacy = runCatching { NesPrefs.prefs.getStringSet("ra_pending_queue", emptySet()) }.getOrNull().orEmpty()
            val arr = org.json.JSONArray()
            for (item in legacy) {
                val id = item.toIntOrNull() ?: continue
                arr.put(org.json.JSONObject().apply {
                    put("kind", "achievement")
                    put("id", id)
                    put("hardcore", false)
                    put("score", 0)
                    put("hash", "")
                    put("timestamp", System.currentTimeMillis())
                })
            }
            val migrated = arr.toString()
            NesPrefs.prefs.edit().remove("ra_pending_queue").putString("ra_pending_queue", migrated).apply()
            migrated
        }
    }

    fun saveRaPendingQueueJson(jsonArrayStr: String) {
        NesPrefs.prefs.edit().putString("ra_pending_queue", jsonArrayStr).apply()
    }

    fun clearRaPendingQueue() { NesPrefs.prefs.edit().remove("ra_pending_queue").apply() }

    fun clearRaAccount() {
        NesPrefs.prefs.edit()
            .remove("ra_username")
            .remove("ra_token")
            .remove("ra_points")
            .remove("ra_softcore_points")
            .remove("ra_rank")
            .remove("ra_motto")
            .apply()
    }

}
