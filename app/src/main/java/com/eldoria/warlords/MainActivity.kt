package com.eldoria.warlords

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import com.eldoria.warlords.ui.BattleResultDialog
import com.eldoria.warlords.ui.BattleScreen
import com.eldoria.warlords.ui.EldoriaTheme
import com.eldoria.warlords.ui.GameViewModel
import com.eldoria.warlords.ui.HeroScreen
import com.eldoria.warlords.ui.LevelUpDialog
import com.eldoria.warlords.ui.MapScreen
import com.eldoria.warlords.ui.TitleScreen
import com.eldoria.warlords.ui.TownScreen
import com.eldoria.warlords.ui.WinnerDialog

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            EldoriaTheme {
                EldoriaApp()
            }
        }
    }
}

@Composable
fun EldoriaApp(vm: GameViewModel = viewModel()) {
    val state = vm.state

    // Kampagnen-Fortschritt sicherstellen, sobald ein Sieger feststeht
    val winnerId = state?.winner
    val inGame = state != null
    androidx.compose.runtime.LaunchedEffect(inGame) {
        if (inGame && vm.settings.music) com.eldoria.warlords.ui.Music.start()
        else com.eldoria.warlords.ui.Music.stop()
    }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { com.eldoria.warlords.ui.Music.stop() }
    }
    androidx.compose.runtime.LaunchedEffect(winnerId) {
        if (winnerId != null) {
            vm.handleCampaignOutcome()
            vm.closeDynastyGame()
        }
    }

    when {
        state == null -> TitleScreen(vm)
        // aktive Schlacht → Schlachtfeld zeigen
        state.battle != null && !state.battle!!.finished -> BattleScreen(vm)
        // beendete Schlacht → Karte + Ergebnis-Dialog (Auswertung nach Bestätigung)
        vm.battleResultMsg != null -> MapScreen(vm)
        else -> when (val o = vm.overlay) {
            is GameViewModel.Overlay.Town -> TownScreen(vm, o.townId)
            is GameViewModel.Overlay.Hero -> HeroScreen(vm, o.heroId)
            else -> MapScreen(vm)
        }
    }

    // Globale Dialoge
    vm.levelUpPendingHero()?.let { hero ->
        LevelUpDialog(vm, hero)
    }
    if (vm.battleResultMsg != null) {
        BattleResultDialog(vm)
    }
    if (state?.winner != null && vm.battleResultMsg == null) {
        WinnerDialog(vm)
    }
}
