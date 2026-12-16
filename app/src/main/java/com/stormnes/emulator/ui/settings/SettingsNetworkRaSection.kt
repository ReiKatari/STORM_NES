package com.stormnes.emulator.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.stormnes.emulator.ui.emulator.MultiplayerPanelContent
import com.stormnes.emulator.ui.ra.RetroAchievementsSettingsContent

@Composable
internal fun SettingsMultiplayerSection() {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        MultiplayerPanelContent(nativeHandle = 0L)
    }
}

@Composable
internal fun SettingsRaSection() {
    RetroAchievementsSettingsContent()
}
