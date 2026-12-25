package com.luciddocs.app

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun LucidRoot(repo: LibraryStore) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    var busy by remember { mutableStateOf(false) }
    var pickerKind by remember { mutableStateOf<DocumentKind?>(null) }

    val message: (String) -> Unit = remember(scope, snackbar) {
        { text -> scope.launch { snackbar.showSnackbar(text) } }
    }

    val importAndOpen: (Uri, DocumentKind?) -> Unit = remember(scope, repo, navController, message) {
        { uri, kind ->
            if (!busy) {
                busy = true
                scope.launch {
                    val result = runCatching {
                        withContext(Dispatchers.IO) { repo.importUri(uri, kind) }
                    }
                    busy = false
                    result.onSuccess { entry ->
                        navController.navigate("doc/${entry.id}")
                    }.onFailure {
                        message(it.message ?: "Could not open this document.")
                    }
                }
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) importAndOpen(uri, pickerKind)
    }

    val pickDocument: (DocumentKind?) -> Unit = remember(picker) {
        { kind ->
            pickerKind = kind
            picker.launch(DocumentKind.pickerMimes(kind))
        }
    }

    Box(Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = "main",
        ) {
            composable("main") {
                val docs by repo.docs.collectAsStateWithLifecycle()
                MainScaffold(
                    docs = docs,
                    repo = repo,
                    snackbarHostState = snackbar,
                    onOpenDoc = { doc ->
                        repo.touch(doc.id)
                        navController.navigate("doc/${doc.id}")
                    },
                    onPickDocument = pickDocument,
                    onImportUri = importAndOpen,
                    onCreateBlank = { kind ->
                        if (!busy) {
                            busy = true
                            scope.launch {
                                val result = runCatching {
                                    withContext(Dispatchers.IO) {
                                        if (kind == DocumentKind.PDF) LucidApp.ensurePdfBoxInitialized(context)
                                        val bytes = createBlankDocument(kind)
                                        repo.registerBytes(blankDocumentName(kind), kind, bytes, open = true)
                                    }
                                }
                                busy = false
                                result.onSuccess { entry -> navController.navigate("doc/${entry.id}") }
                                    .onFailure { message("Could not create document: ${it.message ?: "unknown error"}") }
                            }
                        }
                    },
                )
            }
            composable(
                route = "doc/{docId}",
                arguments = listOf(navArgument("docId") { type = NavType.StringType }),
            ) { entry ->
                val docId = entry.arguments?.getString("docId")
                val doc = remember(docId) { docId?.let { repo.doc(it) } }
                if (doc == null) {
                    LaunchedEffect(docId) { navController.popBackStack() }
                } else {
                    DocumentRoute(
                        doc = doc,
                        repo = repo,
                        onBack = {
                            repo.flushProgress()
                            navController.popBackStack()
                        },
                    )
                }
            }
        }

        if (busy) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LucidTheme.palette.scrim)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .semantics { contentDescription = "Preparing document" },
                contentAlignment = Alignment.Center,
            ) {
                Surface(shape = MaterialTheme.shapes.large, color = LucidTheme.palette.card) {
                    Row(
                        modifier = Modifier.padding(LucidSpace.xl),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.5.dp,
                            color = LucidTheme.palette.primary,
                        )
                        Spacer(Modifier.width(LucidSpace.md))
                        Text("Preparing document\u2026", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}
