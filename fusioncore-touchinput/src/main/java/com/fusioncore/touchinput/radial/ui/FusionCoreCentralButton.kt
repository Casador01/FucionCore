package com.fusioncore.touchinput.radial.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import com.fusioncore.touchinput.radial.LocalFusionCorePadTheme

@Composable
fun FusionCoreCentralButton(
    pressedState: State<Boolean>,
    label: String? = null,
) {
    val theme = LocalFusionCorePadTheme.current
    Box(modifier = Modifier.padding(theme.padding)) {
        FusionCoreControlBackground()
        FusionCoreButtonForeground(
            pressed = pressedState,
            label = label,
        )
    }
}
