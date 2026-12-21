package com.fusioncore.app.shared.input.fusioncoredevice

import android.content.Context
import com.fusioncore.app.shared.input.InputKey
import com.fusioncore.app.shared.input.RetroKey
import com.fusioncore.app.shared.settings.GameShortcutType

object FusionCoreInputDeviceUnknown : FusionCoreInputDevice {
    override fun getDefaultBindings(): Map<InputKey, RetroKey> = emptyMap()

    override fun isSupported(): Boolean = false

    override fun isEnabledByDefault(appContext: Context): Boolean = false

    override fun getSupportedShortcuts(): List<GameShortcutType> = emptyList()

    override fun getCustomizableKeys(): List<RetroKey> = emptyList()
}
