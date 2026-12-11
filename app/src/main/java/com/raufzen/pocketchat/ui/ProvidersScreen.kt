package com.raufzen.pocketchat.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.raufzen.pocketchat.data.ChatStore
import com.raufzen.pocketchat.data.Provider
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProvidersScreen(store: ChatStore, onBack: () -> Unit) {
    var editing by remember { mutableStateOf<Provider?>(null) }
    var adding by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Providers") },
                actions = {
                    TextButton(onClick = onBack) { Text("Done") }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            store.error?.let { msg ->
                Text(
                    text = msg,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(store.providers.size) { index ->
                    val p = store.providers[index]
                    ProviderCard(
                        provider = p,
                        busy = store.fetching.contains(p.id),
                        active = store.activeProvider?.id == p.id,
                        onUse = {
                            store.activate(p.id, p.models.firstOrNull().orEmpty())
                            onBack()
                        },
                        onRefresh = { store.refreshModels(p) },
                        onEdit = { editing = p },
                        onDelete = { store.deleteProvider(p.id) }
                    )
                }
            }
            Button(
                onClick = { adding = true },
                modifier = Modifier.fillMaxWidth().padding(12.dp)
            ) {
                Text("Add provider")
            }
        }
    }

    if (adding) {
        ProviderDialog(
            initial = null,
            onDismiss = { adding = false },
            onSave = { created ->
                store.addProvider(created)
                adding = false
                if (created.models.isEmpty()) store.refreshModels(created)
            }
        )
    }

    editing?.let { current ->
        ProviderDialog(
            initial = current,
            onDismiss = { editing = null },
            onSave = { updated ->
                store.updateProvider(updated)
                editing = null
                if (updated.models.isEmpty()) store.refreshModels(updated)
            }
        )
    }
}

@Composable
private fun ProviderCard(
    provider: Provider,
    busy: Boolean,
    active: Boolean,
    onUse: () -> Unit,
    onRefresh: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = provider.name,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                if (active) {
                    Text(
                        text = "ACTIVE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Text(
                text = provider.baseUrl,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = when {
                    busy -> "Fetching models"
                    provider.models.isEmpty() -> "No models yet, tap Refresh"
                    else -> provider.models.size.toString() + " models"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onUse, enabled = provider.models.isNotEmpty()) {
                    Text("Use")
                }
                TextButton(onClick = onRefresh, enabled = !busy) {
                    Text("Refresh")
                }
                TextButton(onClick = onEdit) {
                    Text("Edit")
                }
                TextButton(onClick = onDelete) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

private data class EndpointPreset(val label: String, val baseUrl: String)

private val endpointPresets = listOf(
    EndpointPreset("OneRouter", "https://llm.onerouter.pro/v1"),
    EndpointPreset("OpenRouter", "https://openrouter.ai/api/v1"),
    EndpointPreset("OpenAI", "https://api.openai.com/v1"),
    EndpointPreset("Groq", "https://api.groq.com/openai/v1"),
    EndpointPreset("DeepSeek", "https://api.deepseek.com/v1"),
    EndpointPreset("Together", "https://api.together.xyz/v1"),
    EndpointPreset("Ollama", "http://192.168.1.2:11434/v1")
)

@Composable
private fun ProviderDialog(
    initial: Provider?,
    onDismiss: () -> Unit,
    onSave: (Provider) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var baseUrl by remember { mutableStateOf(initial?.baseUrl.orEmpty()) }
    var apiKey by remember { mutableStateOf(initial?.apiKey.orEmpty()) }
    var modelsText by remember { mutableStateOf(initial?.models?.joinToString("\n").orEmpty()) }
    var validationError by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            tonalElevation = 8.dp,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth().padding(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp)
            ) {
                Text(
                    text = if (initial == null) "Add provider" else "Edit provider",
                    style = MaterialTheme.typography.titleMedium
                )
                if (initial == null) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        endpointPresets.forEach { preset ->
                            AssistChip(
                                onClick = {
                                    name = preset.label
                                    baseUrl = preset.baseUrl
                                },
                                label = {
                                    Text(preset.label, style = MaterialTheme.typography.labelSmall)
                                }
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    label = { Text("Base URL") },
                    placeholder = { Text("https://host/v1") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("API key") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = modelsText,
                    onValueChange = { modelsText = it },
                    label = { Text("Models, one per line (optional)") },
                    minLines = 2,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
                validationError?.let { text ->
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = text,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Spacer(Modifier.height(14.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val url = baseUrl.trim().trimEnd('/')
                            if (!url.startsWith("http://") && !url.startsWith("https://")) {
                                validationError = "Base URL must start with http:// or https://"
                            } else {
                                val models = modelsText
                                    .split('\n', ',')
                                    .map { it.trim() }
                                    .filter { it.isNotEmpty() }
                                    .distinct()
                                val fallbackName = url
                                    .removePrefix("https://")
                                    .removePrefix("http://")
                                    .substringBefore("/")
                                onSave(
                                    Provider(
                                        id = initial?.id ?: UUID.randomUUID().toString(),
                                        name = name.trim().ifBlank { fallbackName },
                                        baseUrl = url,
                                        apiKey = apiKey.trim(),
                                        models = models
                                    )
                                )
                            }
                        }
                    ) {
                        Text("Save")
                    }
                }
            }
        }
    }
}
