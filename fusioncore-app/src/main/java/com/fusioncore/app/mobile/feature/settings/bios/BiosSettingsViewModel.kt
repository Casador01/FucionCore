package com.fusioncore.app.mobile.feature.settings.bios

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.fusioncore.lib.bios.Bios
import com.fusioncore.lib.bios.BiosManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

class BiosSettingsViewModel(private val biosManager: BiosManager) : ViewModel() {
    data class UiState(
        val biosInfo: BiosManager.BiosInfo = BiosManager.BiosInfo(emptyList(), emptyList()),
        val busy: Boolean = false,
        val importedBios: Bios? = null,
        val errorMessage: String? = null,
    )

    class Factory
        @Inject
        constructor(private val biosManager: BiosManager) : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return BiosSettingsViewModel(biosManager) as T
            }
        }

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState

    init {
        refresh()
    }

    fun refresh() {
        if (_uiState.value.busy) return
        _uiState.value = _uiState.value.copy(busy = true, importedBios = null, errorMessage = null)
        viewModelScope.launch {
            try {
                _uiState.value = UiState(biosInfo = biosManager.getBiosInfoAsync())
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.value = UiState(errorMessage = exception.message ?: "No se pudo leer la carpeta de BIOS.")
            }
        }
    }

    fun import(uri: Uri, contentResolver: ContentResolver) {
        if (_uiState.value.busy) return
        _uiState.value = _uiState.value.copy(busy = true, importedBios = null, errorMessage = null)
        viewModelScope.launch {
            var importedBios: Bios? = null
            var errorMessage: String? = null
            try {
                val inputStream =
                    withContext(Dispatchers.IO) {
                        contentResolver.openInputStream(uri)
                            ?: throw BiosManager.BiosImportException("No se pudo abrir el archivo seleccionado.")
                    }
                importedBios = inputStream.use { biosManager.importBios(it) }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                errorMessage = exception.message ?: "No se pudo importar la BIOS."
            }

            try {
                val biosInfo = biosManager.getBiosInfoAsync()
                _uiState.value = UiState(biosInfo, importedBios = importedBios, errorMessage = errorMessage)
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.value =
                    UiState(
                        importedBios = importedBios,
                        errorMessage = errorMessage ?: exception.message ?: "No se pudo actualizar la lista de BIOS.",
                    )
            }
        }
    }
}
