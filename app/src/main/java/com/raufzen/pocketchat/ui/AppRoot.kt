package com.raufzen.pocketchat.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.raufzen.pocketchat.data.ChatStore

@Composable
fun AppRoot() {
    var showProviders by remember { mutableStateOf(false) }
    BackHandler(enabled = showProviders) { showProviders = false }
    if (showProviders) {
        ProvidersScreen(store = ChatStore, onBack = { showProviders = false })
    } else {
        ChatScreen(store = ChatStore, onOpenProviders = { showProviders = true })
    }
}
