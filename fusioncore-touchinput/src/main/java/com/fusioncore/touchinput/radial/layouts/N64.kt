package com.fusioncore.touchinput.radial.layouts

import android.view.KeyEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import com.fusioncore.touchinput.radial.controls.FusionCoreControlButton
import com.fusioncore.touchinput.radial.controls.FusionCoreControlCross
import com.fusioncore.touchinput.radial.controls.FusionCoreControlFaceButtons
import com.fusioncore.touchinput.radial.layouts.shared.ComposeTouchLayouts
import com.fusioncore.touchinput.radial.layouts.shared.SecondaryAnalogLeft
import com.fusioncore.touchinput.radial.layouts.shared.SecondaryButtonL
import com.fusioncore.touchinput.radial.layouts.shared.SecondaryButtonMenu
import com.fusioncore.touchinput.radial.layouts.shared.SecondaryButtonMenuPlaceholder
import com.fusioncore.touchinput.radial.layouts.shared.SecondaryButtonR
import com.fusioncore.touchinput.radial.layouts.shared.SecondaryButtonStart
import com.fusioncore.touchinput.radial.settings.TouchControllerSettingsManager
import com.fusioncore.touchinput.radial.ui.FusionCoreButtonForeground
import com.fusioncore.touchinput.radial.ui.FusionCoreCrossForegroundAlternate
import gg.padkit.PadKitScope
import gg.padkit.ids.Id
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf

@Composable
fun PadKitScope.N64Left(
    modifier: Modifier = Modifier,
    settings: TouchControllerSettingsManager.Settings,
) {
    BaseLayoutLeft(
        settings = settings,
        modifier = modifier,
        primaryDial = { FusionCoreControlCross(id = Id.DiscreteDirection(ComposeTouchLayouts.MOTION_SOURCE_DPAD)) },
        secondaryDials = {
            SecondaryAnalogLeft()
            SecondaryButtonL()
            FusionCoreControlButton(
                modifier = Modifier.radialPosition(60f),
                id = Id.Key(KeyEvent.KEYCODE_BUTTON_L2),
                label = "Z",
            )
            SecondaryButtonMenuPlaceholder(settings)
        },
    )
}

@Composable
fun PadKitScope.N64Right(
    modifier: Modifier = Modifier,
    settings: TouchControllerSettingsManager.Settings,
) {
    BaseLayoutRight(
        settings = settings,
        modifier = modifier,
        primaryDial = {
            FusionCoreControlFaceButtons(
                rotationInDegrees = 90f,
                ids =
                    persistentListOf(
                        Id.Key(KeyEvent.KEYCODE_BUTTON_B),
                        Id.Key(KeyEvent.KEYCODE_BUTTON_Y),
                        Id.Key(KeyEvent.KEYCODE_BUTTON_L2),
                    ),
                idsForegrounds =
                    persistentMapOf<Id.Key, @Composable (State<Boolean>) -> Unit>(
                        Id.Key(KeyEvent.KEYCODE_BUTTON_B) to { FusionCoreButtonForeground(pressed = it, label = "A") },
                        Id.Key(KeyEvent.KEYCODE_BUTTON_Y) to { FusionCoreButtonForeground(pressed = it, label = "B") },
                        Id.Key(KeyEvent.KEYCODE_BUTTON_L2) to { FusionCoreButtonForeground(pressed = it, label = "Z") },
                    ),
            )
        },
        secondaryDials = {
            SecondaryButtonR()
            SecondaryButtonStart(position = 2)
            FusionCoreControlCross(
                modifier =
                    Modifier
                        .radialPosition(+80f - 180f)
                        .radialScale(2.0f),
                id = Id.DiscreteDirection(ComposeTouchLayouts.MOTION_SOURCE_RIGHT_STICK),
                allowDiagonals = false,
                foreground = { FusionCoreCrossForegroundAlternate(it) },
            )
            SecondaryButtonMenu(settings)
        },
    )
}
