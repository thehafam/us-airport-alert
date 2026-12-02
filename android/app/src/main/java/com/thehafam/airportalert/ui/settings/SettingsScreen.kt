package com.thehafam.airportalert.ui.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.thehafam.airportalert.model.FREE_WATCH_LIMIT
import com.thehafam.airportalert.push.Notifications

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit, onPaywall: () -> Unit, vm: SettingsViewModel = hiltViewModel()) {
    val ent by vm.entitlement.collectAsStateWithLifecycle()
    val notify by vm.notify.collectAsStateWithLifecycle()
    val airports by vm.airports.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val ctx = LocalContext.current
    var permitted by remember { mutableStateOf(Notifications.canPost(ctx)) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permitted = it }

    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState())) {
            ListItem(
                headlineContent = { Text(if (ent.isPro) "Pro" else "Free plan") },
                supportingContent = { Text(if (ent.isPro) "Unlimited airports · all US airports" else "$FREE_WATCH_LIMIT airport · your airport only") },
                trailingContent = { if (!ent.isPro) Button(onClick = onPaywall) { Text("Upgrade") } },
            )
            HorizontalDivider()
            ListItem(
                headlineContent = { Text("Push alerts") },
                supportingContent = { Text("Delays, ground stops and closures") },
                trailingContent = { Switch(checked = notify, onCheckedChange = vm::setNotify) },
            )
            if (notify && !permitted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ListItem(
                    headlineContent = { Text("Notifications are blocked", color = MaterialTheme.colorScheme.error) },
                    trailingContent = {
                        TextButton(onClick = { permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }) { Text("Allow") }
                    },
                )
            }
            HorizontalDivider()
            Text("My airports", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(16.dp))
            airports.forEach { code ->
                ListItem(
                    headlineContent = { Text(code) },
                    trailingContent = { IconButton(onClick = { vm.remove(code) }) { Icon(Icons.Default.Delete, "Remove $code") } },
                )
            }
            HorizontalDivider()
            Text(
                "Data: FAA NAS Status. Airport-level delays only; not flight-level status.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}
