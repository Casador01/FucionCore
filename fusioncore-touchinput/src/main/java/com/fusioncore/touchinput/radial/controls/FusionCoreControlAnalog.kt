package com.fusioncore.touchinput.radial.controls

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.fusioncore.touchinput.radial.LocalFusionCorePadTheme
import com.fusioncore.touchinput.radial.ui.FusionCoreButtonForeground
import com.fusioncore.touchinput.radial.ui.FusionCoreControlBackground
import gg.padkit.PadKitScope
import gg.padkit.controls.ControlAnalog
import gg.padkit.ids.Id

context(PadKitScope)
@Composable
fun FusionCoreControlAnalog(
    modifier: Modifier = Modifier,
    analogPressId: Id.Key? = null,
    id: Id.ContinuousDirection,
) {
    val theme = LocalFusionCorePadTheme.current
    Box(
        modifier = modifier.padding(theme.padding),
        contentAlignment = Alignment.Center,
    ) {
        ControlAnalog(
            id = id,
            analogPressId = analogPressId,
            background = {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) { FusionCoreControlBackground(Modifier.fillMaxSize(0.8f)) }
            },
            foreground = { FusionCoreButtonForeground(pressed = it) },
        )
    }
}
