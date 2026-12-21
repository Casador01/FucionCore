package com.fusioncore.touchinput.radial.layouts

import android.view.KeyEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import com.fusioncore.touchinput.radial.controls.FusionCoreControlCross
import com.fusioncore.touchinput.radial.controls.FusionCoreControlFaceButtons
import com.fusioncore.touchinput.radial.layouts.shared.ComposeTouchLayouts
import com.fusioncore.touchinput.radial.layouts.shared.SecondaryButtonL
import com.fusioncore.touchinput.radial.layouts.shared.SecondaryButtonMenu
import com.fusioncore.touchinput.radial.layouts.shared.SecondaryButtonMenuPlaceholder
import com.fusioncore.touchinput.radial.layouts.shared.SecondaryButtonR
import com.fusioncore.touchinput.radial.layouts.shared.SecondaryButtonSelect
import com.fusioncore.touchinput.radial.layouts.shared.SecondaryButtonStart
import com.fusioncore.touchinput.radial.settings.TouchControllerSettingsManager
import com.fusioncore.touchinput.radial.ui.FusionCoreButtonForeground
import gg.padkit.PadKitScope
import gg.padkit.ids.Id
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf

@Composable
fun PadKitScope.GBALeft(
    modifier: Modifier = Modifier,
    settings: TouchControllerSettingsManager.Settings,
) {
    BaseLayoutLeft(
        settings = settings,
        modifier = modifier,
        primaryDial = { FusionCoreControlCross(id = Id.DiscreteDirection(ComposeTouchLayouts.MOTION_SOURCE_DPAD)) },
        secondaryDials = {
            SecondaryButtonL()
            SecondaryButtonSelect(position = 2)
            SecondaryButtonMenuPlaceholder(settings)
        },
    )
}

@Composable
fun PadKitScope.GBARight(
    modifier: Modifier = Modifier,
    settings: TouchControllerSettingsManager.Settings,
) {
    BaseLayoutRight(
        settings = settings,
        modifier = modifier,
        primaryDial = {
            FusionCoreControlFaceButtons(
                rotationInDegrees = -30f,
                ids =
                    persistentListOf(
                        Id.Key(KeyEvent.KEYCODE_BUTTON_A),
                        Id.Key(KeyEvent.KEYCODE_BUTTON_B),
                    ),
                idsForegrounds =
                    persistentMapOf<Id.Key, @Composable (State<Boolean>) -> Unit>(
                        Id.Key(KeyEvent.KEYCODE_BUTTON_A) to { FusionCoreButtonForeground(pressed = it, label = "A") },
                        Id.Key(KeyEvent.KEYCODE_BUTTON_B) to { FusionCoreButtonForeground(pressed = it, label = "B") },
                    ),
            )
        },
        secondaryDials = {
            SecondaryButtonR()
            SecondaryButtonStart(position = 2)
            SecondaryButtonMenu(settings)
        },
    )
}
