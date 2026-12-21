package com.fusioncore.app.mobile.feature.settings.customcores

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.fusioncore.lib.core.CoresSelection
import com.fusioncore.lib.core.custom.CustomCore
import com.fusioncore.lib.core.custom.CustomCoreRegistry
import com.fusioncore.lib.library.GameSystem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class CustomCoresViewModel(
    appContext: Context,
    private val prefs: SharedPreferences,
) : ViewModel() {
    class Factory(
        private val appContext: Context,
        private val prefs: SharedPreferences,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = CustomCoresViewModel(appContext, prefs) as T
    }

    data class UiState(
        val cores: List<CustomCore> = emptyList(),
        val assignments: Map<String, List<String>> = emptyMap(), // coreId -> system dbnames
        val busy: Boolean = false,
        val message: String? = null,
    )

    private val registry = CustomCoreRegistry(prefs)
    private val installer = GithubCoreInstaller(appContext, registry)

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state

    init {
        refresh()
    }

    private fun refresh(message: String? = _state.value.message) {
        val cores = registry.list()
        val assignments =
            cores.associate { core ->
                core.id to
                    GameSystem.all()
                        .filter { prefs.getString(CoresSelection.computeSystemPreferenceKey(it.id), null) == CustomCoreRegistry.selectionValue(core.id) }
                        .map { it.id.dbname }
            }
        _state.value = UiState(cores, assignments, busy = false, message = message)
    }

    fun install(input: String) = runInstall { installer.installFromInput(input) { msg -> _state.value = _state.value.copy(message = msg) } }

    fun import(uri: Uri) =
        runInstall {
            installer.installFromUri(uri) { msg -> _state.value = _state.value.copy(message = msg) }
        }

    private fun runInstall(block: suspend () -> CustomCore) {
        if (_state.value.busy) return
        _state.value = _state.value.copy(busy = true, message = "Instalando…")
        viewModelScope.launch {
            val msg =
                runCatching { block() }
                    .map { "Instalado: ${it.displayName}" }
                    .getOrElse { it.message ?: "Error desconocido" }
            refresh(msg)
        }
    }

    fun assign(core: CustomCore, system: GameSystem) {
        if (!prefs.edit().putString(CoresSelection.computeSystemPreferenceKey(system.id), CustomCoreRegistry.selectionValue(core.id)).commit()) {
            refresh("No se pudo asignar el núcleo.")
            return
        }
        refresh("${core.displayName} → ${system.id.dbname}")
    }

    fun unassign(
        core: CustomCore,
        system: GameSystem,
    ) {
        val key = CoresSelection.computeSystemPreferenceKey(system.id)
        if (prefs.getString(key, null) == CustomCoreRegistry.selectionValue(core.id)) {
            val saved = prefs.edit().putString(key, system.systemCoreConfigs.first().coreID.coreName).commit()
            refresh(if (saved) "${system.id.dbname}: núcleo predeterminado" else "No se pudo restaurar el núcleo predeterminado.")
        }
    }

    fun uninstall(core: CustomCore) {
        if (_state.value.busy) return
        val assignedSystems = GameSystem.all().filter { system ->
            prefs.getString(CoresSelection.computeSystemPreferenceKey(system.id), null) ==
                CustomCoreRegistry.selectionValue(core.id)
        }
        val editor = prefs.edit()
        assignedSystems.forEach { system ->
            editor.putString(
                CoresSelection.computeSystemPreferenceKey(system.id),
                system.systemCoreConfigs.first().coreID.coreName,
            )
        }
        if (!editor.commit()) {
            refresh("No se pudieron restaurar los sistemas asignados.")
            return
        }

        _state.value = _state.value.copy(busy = true, message = "Eliminando…")
        viewModelScope.launch {
            val message = runCatching { withContext(Dispatchers.IO) { installer.uninstall(core) } }
                .fold(
                    onSuccess = { "Eliminado: ${core.displayName}" },
                    onFailure = { it.message ?: "No se pudo eliminar el núcleo." },
                )
            refresh(message)
        }
    }
}
