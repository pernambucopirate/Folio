package io.github.pernambucopirate.folio

import android.content.Context
import android.os.Bundle
import io.github.pernambucopirate.folio.i18n.LanguageStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import io.github.pernambucopirate.folio.focus.FocusSystem
import io.github.pernambucopirate.folio.ui.AppViewModel
import io.github.pernambucopirate.folio.ui.FolioRoot

class MainActivity : ComponentActivity() {

    private val vm: AppViewModel by viewModels()

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LanguageStore.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { FolioRoot(vm) }
    }

    override fun onStart() {
        super.onStart()
        vm.onAppReturned()
        runCatching { vm.reconcileStreak() }
        runCatching { vm.autoSyncKoreader() }
        runCatching { vm.autoSyncKindle() }
        runCatching { vm.ncAutoBackup() }
        runCatching { vm.resumeSound() }
    }

    override fun onStop() {
        super.onStop()
        // Tela apagada (lendo um livro físico) ou rotação não contam como "sair do app".
        if (!isChangingConfigurations && FocusSystem.isScreenOn(this)) vm.onAppLeft()
    }
}
