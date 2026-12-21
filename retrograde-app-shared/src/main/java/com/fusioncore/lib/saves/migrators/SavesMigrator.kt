package com.fusioncore.lib.saves.migrators

import com.fusioncore.lib.library.CoreID
import com.fusioncore.lib.library.SystemCoreConfig
import com.fusioncore.lib.library.db.entity.Game
import com.fusioncore.lib.storage.DirectoriesManager

interface SavesMigrator {
    fun loadPreviousSaveForGame(
        game: Game,
        directoriesManager: DirectoriesManager,
    ): ByteArray?
}

fun SystemCoreConfig.getSavesMigrator(): SavesMigrator? {
    return when (this.coreID) {
        CoreID.MELONDS -> MelonDsSavesMigrator
        else -> null
    }
}
