package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.AppPreferences
import com.example.ui.editor.EditorScreen
import com.example.ui.editor.EditorViewModel
import com.example.ui.home.HomeScreen
import com.example.ui.home.HomeViewModel
import com.example.ui.i18n.LocalUiStrings
import com.example.ui.i18n.stringsFor
import com.example.ui.theme.WordDocTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var incomingDocId = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        val app = application as WordDocApplication
        setContent {
            val prefs by app.preferences.preferencesFlow.collectAsStateWithLifecycle(initialValue = AppPreferences())
            var openDocId by rememberSaveable { mutableStateOf<String?>(null) }

            val pendingExternal = incomingDocId.value
            if (pendingExternal != null) {
                openDocId = pendingExternal
                incomingDocId.value = null
            }

            CompositionLocalProvider(LocalUiStrings provides stringsFor(prefs.language)) {
                WordDocTheme(themeMode = prefs.themeMode) {
                    val activeId = openDocId
                    if (activeId == null) {
                        val homeVm: HomeViewModel = viewModel(factory = HomeViewModel.Factory(app))
                        HomeScreen(
                            viewModel = homeVm,
                            onOpenDocument = { id -> openDocId = id },
                        )
                    } else {
                        val editorVm: EditorViewModel = viewModel(
                            key = "editor_$activeId",
                            factory = EditorViewModel.Factory(app, activeId),
                        )
                        EditorScreen(
                            viewModel = editorVm,
                            themeMode = prefs.themeMode,
                            onBack = { openDocId = null },
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val uri: Uri = intent?.data ?: return
        if (intent.action != Intent.ACTION_VIEW) return
        val app = application as WordDocApplication
        lifecycleScope.launch {
            val imported = app.repository.importFromUri(uri)
            if (imported != null) {
                incomingDocId.value = imported.id
            }
        }
    }
}
