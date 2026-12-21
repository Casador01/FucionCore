/*
 * RetrogradeApplicationComponent.kt
 *
 * Copyright (C) 2017 Retrograde Project
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package com.fusioncore.app

import com.fusioncore.app.shared.library.CoreUpdateWork
import com.fusioncore.app.shared.library.LibraryIndexWork
import com.fusioncore.app.shared.savesync.SaveSyncWork
import com.fusioncore.app.shared.storage.cache.CacheCleanerWork
import com.fusioncore.app.tv.FusionCoreTVApplicationModule
import com.fusioncore.app.tv.channel.ChannelUpdateWork
import com.fusioncore.lib.injection.AndroidWorkerInjectionModule
import com.fusioncore.lib.injection.PerApp
import dagger.Component
import dagger.android.AndroidInjector
import dagger.android.support.AndroidSupportInjectionModule

@Component(
    modules = [
        AndroidSupportInjectionModule::class,
        AndroidWorkerInjectionModule::class,
        FusionCoreApplicationModule::class,
        LibraryIndexWork.Module::class,
        SaveSyncWork.Module::class,
        ChannelUpdateWork.Module::class,
        CoreUpdateWork.Module::class,
        CacheCleanerWork.Module::class,
        FusionCoreTVApplicationModule::class,
    ],
)
@PerApp
interface FusionCoreApplicationComponent : AndroidInjector<FusionCoreApplication> {
    @Component.Builder
    abstract class Builder : AndroidInjector.Builder<FusionCoreApplication>()
}
