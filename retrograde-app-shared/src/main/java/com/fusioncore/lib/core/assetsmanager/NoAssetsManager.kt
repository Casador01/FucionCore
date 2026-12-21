package com.fusioncore.lib.core.assetsmanager

import android.content.SharedPreferences
import com.fusioncore.lib.core.CoreUpdater
import com.fusioncore.lib.library.CoreID
import com.fusioncore.lib.storage.DirectoriesManager

class NoAssetsManager : CoreID.AssetsManager {
    override suspend fun clearAssets(directoriesManager: DirectoriesManager) {}

    override suspend fun retrieveAssetsIfNeeded(
        coreUpdaterApi: CoreUpdater.CoreManagerApi,
        directoriesManager: DirectoriesManager,
        sharedPreferences: SharedPreferences,
    ) {
    }
}
