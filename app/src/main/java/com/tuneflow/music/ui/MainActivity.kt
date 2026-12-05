package com.tuneflow.music.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tuneflow.music.TuneFlowApp
import com.tuneflow.music.ui.navigation.TuneFlowRoot
import com.tuneflow.music.ui.theme.TuneFlowTheme
import com.tuneflow.music.ui.viewmodel.TuneFlowViewModel

class MainActivity : ComponentActivity() {

    private var sharedTextState by mutableStateOf<String?>(null)

    private val requestNotificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        requestNotificationPermissionIfNeeded()
        extractSharedText(intent)

        val appContainer = (application as TuneFlowApp).container

        setContent {
            TuneFlowTheme {
                val vm: TuneFlowViewModel = viewModel(
                    factory = TuneFlowViewModel.Factory(appContainer)
                )
                TuneFlowRoot(
                    viewModel = vm,
                    sharedUrlInput = sharedTextState,
                    onConsumedSharedUrl = { sharedTextState = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        extractSharedText(intent)
    }

    private fun extractSharedText(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val shared = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim()
            if (!shared.isNullOrBlank()) {
                val urlMatch = Regex("https?://\\S+").find(shared)?.value ?: shared
                sharedTextState = urlMatch
            }
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
