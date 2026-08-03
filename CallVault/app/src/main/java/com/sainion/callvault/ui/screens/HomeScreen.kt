package com.sainion.callvault.ui.screens

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.sainion.callvault.ui.RecordingsViewModel

private enum class Tab(val label: String) { VAULT("Vault"), RECORD("Dual Rec") }

@Composable
fun HomeScreen(vm: RecordingsViewModel) {
    var tab by remember { mutableStateOf(Tab.VAULT) }

    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = tab == Tab.VAULT,
                    onClick = { tab = Tab.VAULT },
                    icon = { Icon(Icons.AutoMirrored.Filled.List, contentDescription = null) },
                    label = { Text(Tab.VAULT.label) }
                )
                NavigationBarItem(
                    selected = tab == Tab.RECORD,
                    onClick = { tab = Tab.RECORD },
                    icon = { Icon(Icons.Default.Mic, contentDescription = null) },
                    label = { Text(Tab.RECORD.label) }
                )
            }
        }
    ) { padding ->
        when (tab) {
            Tab.VAULT -> RecordingsScreen(vm, Modifier.fillMaxSize().padding(padding))
            Tab.RECORD -> androidx.compose.foundation.layout.Box(Modifier.padding(padding)) {
                CompanionRecorderScreen()
            }
        }
    }
}
