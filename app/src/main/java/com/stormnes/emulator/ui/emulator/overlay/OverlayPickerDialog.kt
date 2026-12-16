package com.stormnes.emulator.ui.emulator.overlay

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Tab
import androidx.compose.material.TabRow
import androidx.compose.material.TabRowDefaults
import androidx.compose.material.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormnes.emulator.R
import com.stormnes.emulator.data.NesPrefs
import com.stormnes.emulator.model.ConsoleSystem
import com.stormnes.emulator.ui.common.LocalIsTvMode
import com.stormnes.emulator.ui.common.StormDsDialogScaffold
import com.stormnes.emulator.ui.common.StormFolderPickerDialog
import com.stormnes.emulator.ui.common.StormFolderPickerLogic
import com.stormnes.emulator.ui.common.StormPickerMode
import com.stormnes.emulator.ui.common.StormPlatformDropdown
import com.stormnes.emulator.ui.common.stormTvFocusRing
import com.stormnes.emulator.ui.emulator.skin.BezelPickerDialog
import com.stormnes.emulator.ui.emulator.skin.BezelRepository
import com.stormnes.emulator.ui.emulator.skin.SystemBezelStyle
import com.stormnes.emulator.ui.theme.WatermelonMono
import com.stormnes.emulator.ui.theme.watermelon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.stormgames.nes.NativeCore

@Composable
fun OverlayPickerDialog(
    initialSystem: ConsoleSystem,
    liveFrameBitmap: Bitmap? = null,
    onShaderChanged: ((ConsoleSystem, String) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activeSystem by remember { mutableStateOf(initialSystem) }
    var studioTab by remember { mutableIntStateOf(0) }
    var showBezelDialog by remember { mutableStateOf(false) }
    var showTvBezelPicker by remember { mutableStateOf<ConsoleSystem?>(null) }
    val isTv = LocalIsTvMode.current

    val importBezelUri: (android.net.Uri, ConsoleSystem) -> Unit = { uri, targetSys ->
        scope.launch {
            val savedPath = BezelRepository.importCustomBezel(context, uri, targetSys)
            if (savedPath != null) {
                NesPrefs.updateOverlayProfile(targetSys) {
                    it.copy(bezelStyle = SystemBezelStyle.CUSTOM.key, customBezelPath = savedPath)
                }
            }
        }
    }
    val bezelImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) importBezelUri(uri, activeSystem)
    }

    var librashaderReady by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        librashaderReady = withContext(Dispatchers.IO) {
            runCatching { NativeCore.nativeIsLibrashaderAvailable() }.getOrDefault(false)
        }
    }

    val profile = NesPrefs.overlayStateFor(activeSystem).value

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.overlay_title),
        subtitle = stringResource(R.string.overlay_subtitle),
        icon = Icons.Filled.Gamepad,
        iconTint = colors.green,
        fullScreen = true,
    ) {
        Spacer(Modifier.height(8.dp))

        // Platform dropdown selector with icon
        StormPlatformDropdown(
            selectedSystem = activeSystem,
            onSelectSystem = { activeSystem = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
        )

        Spacer(Modifier.height(8.dp))

        // 3 Clean Visual Studio Tabs: Appearance | Controls | Hotkeys
        val tabTitles = listOf(
            R.string.overlay_tab_appearance,
            R.string.overlay_tab_controls,
            R.string.overlay_tab_hotkeys,
        )
        TabRow(
            selectedTabIndex = studioTab,
            backgroundColor = colors.surface,
            contentColor = colors.green,
            indicator = { tabPositions ->
                if (studioTab < tabPositions.size) {
                    TabRowDefaults.Indicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[studioTab]),
                        color = colors.green,
                        height = 2.5.dp,
                    )
                }
            },
        ) {
            tabTitles.forEachIndexed { idx, resId ->
                val sel = studioTab == idx
                Tab(
                    selected = sel,
                    onClick = { studioTab = idx },
                    text = {
                        Text(
                            text = stringResource(resId),
                            color = if (sel) colors.green else colors.text2,
                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            softWrap = true,
                        )
                    },
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (studioTab) {
                0 -> OverlayAppearanceTabContent(
                    activeTab = activeSystem,
                    profile = profile,
                    onOpenBezelDialog = { showBezelDialog = true },
                )
                1 -> OverlayControlsTabContent(
                    activeTab = activeSystem,
                    profile = profile,
                    librashaderReady = librashaderReady,
                    liveFrameBitmap = liveFrameBitmap,
                    onShaderChanged = onShaderChanged,
                )
                else -> OverlayHotkeySettingsSection(
                    activeTab = activeSystem,
                    profile = profile,
                )
            }
        }
    }

    if (showBezelDialog) {
        BezelPickerDialog(
            initialSystem = activeSystem,
            onDismiss = { showBezelDialog = false },
            onImportCustomPng = { targetSys ->
                activeSystem = targetSys
                if (isTv) {
                    showTvBezelPicker = targetSys
                } else {
                    StormFolderPickerLogic.safeLaunchSaf(bezelImportLauncher, arrayOf("image/*")) {
                        showTvBezelPicker = targetSys
                    }
                }
            },
        )
    }
    showTvBezelPicker?.let { targetSys ->
        StormFolderPickerDialog(
            mode = StormPickerMode.FILE,
            allowedExtensions = setOf("png", "webp", "jpg", "jpeg"),
            onSelectUri = { uri -> importBezelUri(uri, targetSys) },
            onDismiss = { showTvBezelPicker = null },
        )
    }
}
