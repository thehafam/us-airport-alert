package com.thehafam.airportalert.ui.paywall

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** 결제 연동(Play Billing + 서버 검증)은 다음 단계. onPurchase는 그때 BillingRepository로 연결. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaywallScreen(onBack: () -> Unit, onPurchase: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Airport Alert Pro") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                "Unlimited watched airports",
                "Live status for every US airport",
                "Push alerts for all your airports",
            ).forEach {
                ListItem(headlineContent = { Text(it) }, leadingContent = { Icon(Icons.Default.Check, null) })
            }
            Button(onClick = onPurchase, modifier = Modifier.fillMaxWidth()) { Text("Upgrade to Pro") }
            Text(
                "Free plan keeps 1 airport with live status and alerts.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline,
            )
        }
    }
}
