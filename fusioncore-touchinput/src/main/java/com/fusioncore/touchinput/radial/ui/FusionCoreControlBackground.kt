package com.fusioncore.touchinput.radial.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.fusioncore.touchinput.radial.LocalFusionCorePadTheme

@Composable
fun FusionCoreControlBackground(modifier: Modifier = Modifier) {
    val theme = LocalFusionCorePadTheme.current
    GlassSurface(
        modifier = modifier.fillMaxSize(),
        fillColor = theme.level1Fill,
        shadowColor = theme.level1Shadow,
        shadowWidth = theme.level1ShadowWidth,
    )
}
