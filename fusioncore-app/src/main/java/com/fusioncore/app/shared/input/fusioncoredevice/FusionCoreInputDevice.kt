package com.fusioncore.app.shared.input.fusioncoredevice

import android.content.Context
import android.view.InputDevice
import com.fusioncore.app.shared.input.InputKey
import com.fusioncore.app.shared.input.RetroKey
import com.fusioncore.app.shared.settings.GameShortcutType

interface FusionCoreInputDevice {
    fun getCustomizableKeys(): List<RetroKey>

    fun getDefaultBindings(): Map<InputKey, RetroKey>

    fun isSupported(): Boolean

    fun isEnabledByDefault(appContext: Context): Boolean

    fun getSupportedShortcuts(): List<GameShortcutType>
}

fun InputDevice?.getFusionCoreInputDevice(): FusionCoreInputDevice {
    return when {
        this == null -> FusionCoreInputDeviceUnknown
        (sources and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD -> FusionCoreInputDeviceGamePad(this)
        (sources and InputDevice.SOURCE_KEYBOARD) == InputDevice.SOURCE_KEYBOARD -> FusionCoreInputDeviceKeyboard(this)
        else -> FusionCoreInputDeviceUnknown
    }
}
