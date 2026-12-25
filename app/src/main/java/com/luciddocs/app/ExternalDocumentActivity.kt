package com.luciddocs.app

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Dedicated task-isolated viewer for ACTION_VIEW / ACTION_SEND intents launched from other apps
 * (such as WhatsApp, Gmail, or file managers). Running in its own task affinity prevents the
 * document screen from getting embedded inside the caller's task stack, so going Home and
 * tapping the caller's icon returns to the caller instead of Lucid Docs.
 */
class ExternalDocumentActivity : ComponentActivity() {

    private sealed interface OpenState {
        data object Loading : OpenState
        data class Ready(val doc: DocEntry) : OpenState
        data class Failed(val message: String) : OpenState
    }

    private val openState = MutableStateFlow<OpenState>(OpenState.Loading)
    private var importJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repo = (application as LucidApp).library
        if (savedInstanceState == null) {
            handleIncomingIntent(intent, repo)
        } else {
            val savedDocId = savedInstanceState.getString(STATE_DOC_ID)
            val existing = savedDocId?.let { repo.doc(it) }
            if (existing != null) {
                openState.value = OpenState.Ready(existing)
            } else {
                handleIncomingIntent(intent, repo)
            }
        }

        setContent {
            val settings by repo.settings.collectAsStateWithLifecycle()
            val state by openState.collectAsStateWithLifecycle()
            val dark = when (settings.theme) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            val view = LocalView.current
            SideEffect {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            LucidTheme(darkTheme = dark) {
                when (val current = state) {
                    OpenState.Loading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(LucidTheme.palette.background)
                                .safeDrawingPadding(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Surface(
                                shape = MaterialTheme.shapes.large,
                                color = LucidTheme.palette.card,
                            ) {
                                Row(
                                    modifier = Modifier.padding(LucidSpace.xl),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(24.dp),
                                        strokeWidth = 2.5.dp,
                                        color = LucidTheme.palette.primary,
                                    )
                                    Spacer(Modifier.width(LucidSpace.md))
                                    Text(
                                        "Opening document\u2026",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = LucidTheme.palette.text,
                                    )
                                }
                            }
                        }
                    }

                    is OpenState.Failed -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(LucidTheme.palette.background)
                                .safeDrawingPadding(),
                            contentAlignment = Alignment.Center,
                        ) {
                            EmptyState(
                                icon = Icons.Rounded.Description,
                                title = "Could not open document",
                                message = current.message,
                                actionLabel = "Close",
                                onAction = { finish() },
                            )
                        }
                    }

                    is OpenState.Ready -> {
                        DocumentRoute(
                            doc = current.doc,
                            repo = repo,
                            onBack = { finish() },
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent, (application as LucidApp).library)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        val current = openState.value
        if (current is OpenState.Ready) {
            outState.putString(STATE_DOC_ID, current.doc.id)
        }
    }

    override fun onStop() {
        (application as LucidApp).library.flushProgress()
        super.onStop()
    }

    private fun handleIncomingIntent(intent: Intent?, repo: LibraryStore) {
        val uri = extractUri(intent)
        if (uri == null) {
            openState.value = OpenState.Failed("No readable document was provided.")
            return
        }
        importJob?.cancel()
        openState.value = OpenState.Loading
        importJob = lifecycleScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) { repo.importUri(uri, null) }
            }
            result.onSuccess { entry ->
                openState.value = OpenState.Ready(entry)
            }.onFailure { throwable ->
                openState.value = OpenState.Failed(
                    throwable.message ?: "This file format is not supported or could not be read.",
                )
            }
        }
    }

    private fun extractUri(intent: Intent?): Uri? {
        if (intent == null) return null
        return when (intent.action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_STREAM)
            }
            else -> null
        }
    }

    private companion object {
        const val STATE_DOC_ID = "external_doc_id"
    }
}
