package com.fusioncore.app.mobile.feature.game

import androidx.compose.runtime.Composable
import com.fusioncore.app.mobile.feature.gamemenu.GameMenuActivity
import com.fusioncore.app.shared.game.BaseGameActivity
import com.fusioncore.app.shared.game.BaseGameScreenViewModel

class GameActivity : BaseGameActivity() {
    @Composable
    override fun GameScreen(viewModel: BaseGameScreenViewModel) {
        MobileGameScreen(viewModel)
    }

    override fun getDialogClass() = GameMenuActivity::class.java
}
