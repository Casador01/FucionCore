package com.fusioncore.touchinput.radial.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import com.fusioncore.touchinput.controller.R
import gg.padkit.ui.DefaultCrossForeground

@Composable
fun FusionCoreCrossForegroundAlternate(directionState: State<Offset>) {
    DefaultCrossForeground(
        modifier = Modifier.fillMaxSize(),
        directionState = directionState,
        allowDiagonals = false,
        leftDial = {
            FusionCoreButtonForeground(
                pressed = it,
                icon = R.drawable.direction_alt_foreground_left,
            )
        },
        rightDial = {
            FusionCoreButtonForeground(
                pressed = it,
                icon = R.drawable.direction_alt_foreground_right,
            )
        },
        topDial = {
            FusionCoreButtonForeground(
                pressed = it,
                icon = R.drawable.direction_alt_foreground_up,
            )
        },
        bottomDial = {
            FusionCoreButtonForeground(
                pressed = it,
                icon = R.drawable.direction_alt_foreground_down,
            )
        },
        foregroundComposite = {
            FusionCoreCompositeForeground(it)
        },
    )
}
