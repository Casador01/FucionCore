package com.fusioncore.touchinput.radial.controls

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.fusioncore.touchinput.radial.LocalFusionCorePadTheme
import com.fusioncore.touchinput.radial.ui.FusionCoreButtonForeground
import com.fusioncore.touchinput.radial.ui.FusionCoreControlBackground
import gg.padkit.PadKitScope
import gg.padkit.controls.ControlButton
import gg.padkit.ids.Id
import gg.padkit.layouts.radial.secondarydials.LayoutRadialSecondaryDialsScope

context(PadKitScope, LayoutRadialSecondaryDialsScope)
@Composable
fun FusionCoreControlButton(
    modifier: Modifier = Modifier,
    id: Id.Key,
    label: String? = null,
    icon: Int? = null,
) {
    val theme = LocalFusionCorePadTheme.current
    ControlButton(
        modifier = modifier.padding(theme.padding),
        id = id,
        foreground = { FusionCoreButtonForeground(pressed = it, icon = icon, label = label) },
        background = { FusionCoreControlBackground() },
    )
}
