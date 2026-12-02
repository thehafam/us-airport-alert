package com.thehafam.airportalert.ui.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(onBack: () -> Unit, onPaywall: () -> Unit, vm: SearchViewModel = hiltViewModel()) {
    val query by vm.query.collectAsStateWithLifecycle()
    val results by vm.results.collectAsStateWithLifecycle()
    val watched by vm.watched.collectAsStateWithLifecycle()
    val saving by vm.saving.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var replace by remember { mutableStateOf<SearchEvent.ConfirmReplace?>(null) }

    LaunchedEffect(Unit) {
        vm.events.collect { e ->
            when (e) {
                SearchEvent.Saved -> onBack()
                SearchEvent.Paywall -> onPaywall()
                is SearchEvent.ConfirmReplace -> replace = e
                is SearchEvent.Error -> snackbar.showSnackbar(e.message)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Add airport") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { pad ->
        Column(Modifier.padding(pad)) {
            OutlinedTextField(
                value = query, onValueChange = { vm.query.value = it },
                label = { Text("Code, airport or city") }, singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(16.dp),
            )
            if (saving) LinearProgressIndicator(Modifier.fillMaxWidth())
            LazyColumn {
                items(results, key = { it.c }) { a ->
                    ListItem(
                        headlineContent = { Text("${a.c} · ${a.n}") },
                        supportingContent = { Text("${a.city}, ${a.st}") },
                        trailingContent = { if (a.c in watched) Icon(Icons.Default.CheckCircle, "Added") },
                        modifier = Modifier.clickable(enabled = !saving) { vm.onSelect(a.c) },
                    )
                }
            }
        }
    }

    replace?.let { r ->
        AlertDialog(
            onDismissRequest = { replace = null },
            title = { Text("Free plan: 1 airport") },
            text = { Text("Replace ${r.oldCode} with ${r.newCode}, or upgrade to Pro for unlimited airports.") },
            confirmButton = { TextButton(onClick = { replace = null; vm.replaceWith(r.newCode) }) { Text("Replace") } },
            dismissButton = { TextButton(onClick = { replace = null; onPaywall() }) { Text("Go Pro") } },
        )
    }
}
