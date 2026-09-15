package com.example.mindview

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.mindview.domain.model.DocumentRef
import com.example.mindview.ui.document.DocumentScreen
import com.example.mindview.ui.theme.MindViewTheme
import com.example.mindview.ui.welcome.WelcomeRoute
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MindViewTheme {
                MindViewApp()
            }
        }
    }
}

/**
 * Top-level destination switch.
 *
 * Hand-rolled on purpose while there are only two screens; swap for Navigation Compose once a
 * third destination or deep links arrive.
 */
@Composable
private fun MindViewApp() {
    var openDocument by remember { mutableStateOf<DocumentRef?>(null) }

    when (val document = openDocument) {
        null -> WelcomeRoute(onDocumentOpened = { openDocument = it })
        else -> {
            BackHandler { openDocument = null }
            DocumentScreen(document = document, onBack = { openDocument = null })
        }
    }
}
