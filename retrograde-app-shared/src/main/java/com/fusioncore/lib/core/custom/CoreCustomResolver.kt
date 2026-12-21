package com.fusioncore.lib.core.custom

import com.fusioncore.lib.library.CoreID
import com.fusioncore.lib.library.GameSystem
import com.fusioncore.lib.library.SystemCoreConfig
import java.io.File

object CoreCustomResolver {
    /**
     * Builds a SystemCoreConfig for a user-installed core. Controllers are inherited from the system's
     * default core. Save states are disabled because state files are keyed by CoreID and custom cores
     * share the same placeholder id.
     */
    fun resolve(
        system: GameSystem,
        selectionValue: String,
        registry: CustomCoreRegistry,
    ): SystemCoreConfig {
        val base = system.systemCoreConfigs.first()
        val id = CustomCoreRegistry.idFromSelection(selectionValue) ?: return base
        val core = registry.find(id)?.takeIf { File(it.path).exists() } ?: return base

        return base.copy(
            coreID = CoreID.CUSTOM,
            exposedSettings = emptyList(),
            exposedAdvancedSettings = emptyList(),
            defaultSettings = emptyList(),
            statesSupported = false,
            requiredBIOSFiles = emptyList(),
            regionalBIOSFiles = emptyMap(),
            supportsLibretroVFS = false,
            supportedOnlyArchitectures = null,
            customCorePath = core.path,
        )
    }
}
