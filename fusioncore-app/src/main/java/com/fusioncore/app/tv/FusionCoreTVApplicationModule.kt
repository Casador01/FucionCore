package com.fusioncore.app.tv

import com.fusioncore.app.tv.folderpicker.TVFolderPickerActivity
import com.fusioncore.app.tv.folderpicker.TVFolderPickerLauncher
import com.fusioncore.app.tv.game.TVGameActivity
import com.fusioncore.app.tv.gamemenu.TVGameMenuActivity
import com.fusioncore.app.tv.input.TVGamePadBindingActivity
import com.fusioncore.app.tv.input.TVGamePadShortcutBindingActivity
import com.fusioncore.app.tv.main.MainTVActivity
import com.fusioncore.app.tv.settings.TVSettingsActivity
import com.fusioncore.lib.injection.PerActivity
import dagger.Module
import dagger.android.ContributesAndroidInjector

@Module
abstract class FusionCoreTVApplicationModule {
    @PerActivity
    @ContributesAndroidInjector(modules = [MainTVActivity.Module::class])
    abstract fun tvMainActivity(): MainTVActivity

    @PerActivity
    @ContributesAndroidInjector
    abstract fun tvGameActivity(): TVGameActivity

    @PerActivity
    @ContributesAndroidInjector
    abstract fun tvGameMenuActivity(): TVGameMenuActivity

    @PerActivity
    @ContributesAndroidInjector
    abstract fun tvFolderPickerLauncher(): TVFolderPickerLauncher

    @PerActivity
    @ContributesAndroidInjector
    abstract fun tvFolderPickerActivity(): TVFolderPickerActivity

    @PerActivity
    @ContributesAndroidInjector
    abstract fun tvGamePadBindingActivity(): TVGamePadBindingActivity

    @PerActivity
    @ContributesAndroidInjector
    abstract fun tvGamePadShortcutBindingActivity(): TVGamePadShortcutBindingActivity

    @PerActivity
    @ContributesAndroidInjector(modules = [TVSettingsActivity.Module::class])
    abstract fun tvSettingsActivity(): TVSettingsActivity
}
