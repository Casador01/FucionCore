package com.fusioncore.lib.core.custom

import android.content.SharedPreferences
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class CustomCore(
    val id: String,
    val displayName: String,
    val path: String,
    val source: String,
    val sha256: String,
    val installedAt: Long,
    val abi: String = "unknown",
)

/** Keeps track of user-installed libretro cores. Stored as JSON in the app preferences. */
class CustomCoreRegistry(private val sharedPreferences: SharedPreferences) {
    private val json = Json { ignoreUnknownKeys = true }

    @Synchronized
    fun list(): List<CustomCore> {
        val raw = sharedPreferences.getString(KEY, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<CustomCore>>(raw) }.getOrDefault(emptyList())
    }

    fun find(id: String): CustomCore? = list().firstOrNull { it.id == id }

    @Synchronized
    fun add(core: CustomCore) {
        save(list().filter { it.id != core.id } + core)
    }

    @Synchronized
    fun remove(id: String) {
        save(list().filter { it.id != id })
    }

    private fun save(cores: List<CustomCore>) {
        check(sharedPreferences.edit().putString(KEY, json.encodeToString(cores)).commit()) {
            "No se pudo guardar el registro de núcleos."
        }
    }

    companion object {
        private const val KEY = "pref_custom_cores_registry"
        const val SELECTION_PREFIX = "custom:"

        fun selectionValue(id: String) = "$SELECTION_PREFIX$id"

        fun idFromSelection(value: String): String? =
            value.takeIf { it.startsWith(SELECTION_PREFIX) }?.removePrefix(SELECTION_PREFIX)
    }
}
