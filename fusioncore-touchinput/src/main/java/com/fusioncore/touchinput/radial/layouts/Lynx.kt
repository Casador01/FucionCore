package com.fusioncore.touchinput.radial.layouts

import android.view.KeyEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import com.fusioncore.touchinput.radial.controls.FusionCoreControlButton
import com.fusioncore.touchinput.radial.controls.FusionCoreControlCross
import com.fusioncore.touchinput.radial.controls.FusionCoreControlFaceButtons
import com.fusioncore.touchinput.radial.layouts.shared.ComposeTouchLayouts
import com.fusioncore.touchinput.radial.layouts.shared.SecondaryButtonMenu
import com.fusioncore.touchinput.radial.layouts.shared.SecondaryButtonStart
import com.fusioncore.touchinput.radial.settings.TouchControllerSettingsManager
import com.fusioncore.touchinput.radial.ui.FusionCoreButtonForeground
import gg.padkit.PadKitScope
import gg.padkit.ids.Id
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf

@Composable
fun PadKitScope.LynxLeft(
    modifier: Modifier = Modifier,
    settings: TouchControllerSettingsManager.Settings,
) {
    BaseLayoutLeft(
        settings = settings,
        modifier = modifier,
        primaryDial = { FusionCoreControlCross(id = Id.DiscreteDirection(ComposeTouchLayouts.MOTION_SOURCE_DPAD)) },
        secondaryDials = {
            FusionCoreControlButton(
                modifier = Modifier.radialPosition(120f),
                id = Id.Key(KeyEvent.KEYCODE_BUTTON_L1),
                label = "OPTION 1",
            )
            FusionCoreControlButton(
                modifier = Modifier.radialPosition(-120f),
                id = Id.Key(KeyEvent.KEYCODE_BUTTON_R1),
                label = "OPTION 2",
            )
        },
    )
}

@Composable
fun PadKitScope.LynxRight(
    modifier: Modifier = Modifier,
    settings: TouchControllerSettingsManager.Settings,
) {
    BaseLayoutRight(
        settings = settings,
        modifier = modifier,
        primaryDial = {
            FusionCoreControlFaceButtons(
                rotationInDegrees = -15f,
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
            SecondaryButtonStart()
            SecondaryButtonMenu(settings)
        },
    )
}
