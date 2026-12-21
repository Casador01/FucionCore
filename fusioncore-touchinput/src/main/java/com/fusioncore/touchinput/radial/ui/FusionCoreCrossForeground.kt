package com.fusioncore.touchinput.radial.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import com.fusioncore.touchinput.radial.LocalFusionCorePadTheme
import gg.padkit.ui.DefaultCrossForeground

@Composable
fun FusionCoreCrossForeground(
    allowDiagonals: Boolean,
    directionState: State<Offset>,
) {
    DefaultCrossForeground(
        modifier = Modifier.fillMaxSize(),
        directionState = directionState,
        allowDiagonals = allowDiagonals,
        leftDial = {
            FusionCoreCrossButton(it, Icons.Default.KeyboardArrowLeft)
        },
        rightDial = {
            FusionCoreCrossButton(it, Icons.Default.KeyboardArrowRight)
        },
        topDial = {
            FusionCoreCrossButton(it, Icons.Default.KeyboardArrowUp)
        },
        bottomDial = {
            FusionCoreCrossButton(it, Icons.Default.KeyboardArrowDown)
        },
        foregroundComposite = {
            FusionCoreCompositeForeground(it)
        },
    )
}

@Composable
private fun FusionCoreCrossButton(
    pressedState: State<Boolean>,
    imageVector: ImageVector,
) {
    FusionCoreButtonForeground(
        pressed = pressedState,
        label = { },
        icon = {
            Icon(
                modifier = Modifier.size(maxWidth * 0.5f, maxHeight * 0.5f),
                imageVector = imageVector,
                contentDescription = "",
                tint = LocalFusionCorePadTheme.current.icons(pressedState.value),
            )
        },
    )
}
