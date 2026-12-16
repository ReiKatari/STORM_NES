package com.stormnes.emulator.ui.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stormnes.emulator.data.FdsBiosStatus
import com.stormnes.emulator.data.NesPrefs
import com.stormnes.emulator.model.NesCoreConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsViewModel : ViewModel() {
    val config: StateFlow<NesCoreConfig> = NesPrefs.coreConfigFlow

    private val _fdsBiosStatus = MutableStateFlow<FdsBiosStatus?>(null)
    val fdsBiosStatus: StateFlow<FdsBiosStatus?> = _fdsBiosStatus.asStateFlow()

    fun syncConfigFromPrefs() = Unit

    fun updateConfig(transform: (NesCoreConfig) -> NesCoreConfig) {
        NesPrefs.updateCoreConfig(transform)
    }

    fun refreshBiosStatus(context: Context) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            val status = withContext(Dispatchers.IO) {
                NesPrefs.getFdsBiosStatus(appContext)
            }
            _fdsBiosStatus.value = status
        }
    }

    fun importFdsBios(
        context: Context,
        uri: Uri,
        onResult: (Result<FdsBiosStatus>) -> Unit = {},
    ) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                NesPrefs.importCustomFdsBios(appContext, uri)
            }
            result.onSuccess { status ->
                _fdsBiosStatus.value = status
            }
            onResult(result)
        }
    }

    fun resetFdsBios(
        context: Context,
        onDone: (FdsBiosStatus) -> Unit = {},
    ) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            val status = withContext(Dispatchers.IO) {
                NesPrefs.resetFdsBiosToBuiltIn(appContext)
            }
            _fdsBiosStatus.value = status
            onDone(status)
        }
    }
}
