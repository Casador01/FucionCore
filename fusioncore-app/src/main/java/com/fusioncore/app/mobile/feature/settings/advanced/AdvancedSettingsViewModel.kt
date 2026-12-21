package com.fusioncore.app.mobile.feature.settings.advanced

import android.content.Context
import android.text.format.Formatter
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.fusioncore.app.shared.settings.SettingsInteractor
import com.fusioncore.lib.storage.cache.CacheCleaner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.io.File
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

class AdvancedSettingsViewModel(
    private val appContext: Context,
    private val settingsInteractor: SettingsInteractor,
) : ViewModel() {
    class Factory(
        private val appContext: Context,
        private val settingsInteractor: SettingsInteractor,
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AdvancedSettingsViewModel(appContext, settingsInteractor) as T
        }
    }

    data class CacheState(
        val default: String,
        val values: List<String>,
        val displayNames: List<String>,
    )

    data class State(val cache: CacheState)

    val uiState =
        initializeState(appContext)
            .stateIn(viewModelScope, started = SharingStarted.Lazily, null)

    private fun initializeState(appContext: Context): Flow<State?> =
        flow {
            val supportedCacheValues = CacheCleaner.getSupportedCacheLimits()

            val default = CacheCleaner.getDefaultCacheLimit().toString()

            val displayNames =
                supportedCacheValues
                    .map { getSizeLabel(appContext, it) }

            val values =
                supportedCacheValues
                    .map { it.toString() }

            emit(State(CacheState(default, values, displayNames)))
        }

    private fun getSizeLabel(
        appContext: Context,
        size: Long,
    ): String {
        return Formatter.formatShortFileSize(appContext, size)
    }

    private val _cacheUsageBytes = MutableStateFlow<Long?>(null)
    val cacheUsageBytes: StateFlow<Long?> = _cacheUsageBytes

    init {
        refreshCacheUsage()
    }

    fun refreshCacheUsage() {
        viewModelScope.launch(Dispatchers.IO) {
            _cacheUsageBytes.value = dirSize(appContext.cacheDir)
        }
    }

    /** Deletes every file in the app cache (cached ROM copies are recreated on demand). */
    fun clearCache() {
        viewModelScope.launch {
            CacheCleaner.cleanAll(appContext)
            refreshCacheUsage()
        }
    }

    fun formatSize(bytes: Long): String = Formatter.formatShortFileSize(appContext, bytes)

    private fun dirSize(dir: File): Long = dir.walkBottomUp().filter { it.isFile }.sumOf { it.length() }

    fun resetAllSettings() {
        settingsInteractor.resetAllSettings()
    }
}
