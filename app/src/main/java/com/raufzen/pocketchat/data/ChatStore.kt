package com.raufzen.pocketchat.data

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.raufzen.pocketchat.net.ApiClient
import okhttp3.Call
import org.json.JSONArray
import org.json.JSONObject

/**
 * In-memory app state plus JSON persistence in SharedPreferences (no Room, no serialization plugin).
 * Every mutation that the UI observes happens on the main thread.
 */
object ChatStore {

    private var prefs: android.content.SharedPreferences? = null
    private val main = Handler(Looper.getMainLooper())

    var providers by mutableStateOf<List<Provider>>(emptyList())
        private set
    var activeProviderId by mutableStateOf("")
        private set
    var activeModel by mutableStateOf("")
        private set
    var messages by mutableStateOf<List<ChatMessage>>(emptyList())
        private set
    var streaming by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var fetching by mutableStateOf<Set<String>>(emptySet())
        private set

    private var call: Call? = null

    val activeProvider: Provider?
        get() = providers.firstOrNull { it.id == activeProviderId }

    fun init(context: Context) {
        if (prefs != null) return
        prefs = context.getSharedPreferences("pocketchat", Context.MODE_PRIVATE)
        load()
    }

    private fun load() {
        val p = prefs ?: return
        val list = mutableListOf<Provider>()
        val raw = p.getString("providers", null)
        if (raw != null) {
            try {
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    list.add(
                        Provider(
                            id = o.getString("id"),
                            name = o.getString("name"),
                            baseUrl = o.getString("baseUrl"),
                            apiKey = o.optString("apiKey"),
                            models = readStrings(o.optJSONArray("models"))
                        )
                    )
                }
            } catch (_: Exception) {
                list.clear()
            }
        }
        if (list.isEmpty()) {
            list.add(
                Provider(
                    id = "onerouter",
                    name = "OneRouter",
                    baseUrl = "https://llm.onerouter.pro/v1",
                    apiKey = "",
                    models = listOf("deepseek/deepseek-v4.1-flash-1017:free")
                )
            )
        }
        providers = list
        val savedActive = p.getString("active_provider", null)
        activeProviderId = if (savedActive != null && list.any { it.id == savedActive }) {
            savedActive
        } else {
            list.first().id
        }
        activeModel = p.getString(modelKey(activeProviderId), null)
            ?: activeProvider?.models?.firstOrNull().orEmpty()
        messages = readMessages(activeProviderId)
    }

    private fun modelKey(providerId: String) = "model_" + providerId

    private fun readStrings(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        val out = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            val s = arr.optString(i)
            if (s.isNotBlank()) out.add(s)
        }
        return out
    }

    private fun readMessages(providerId: String): List<ChatMessage> {
        val raw = prefs?.getString("messages_" + providerId, null) ?: return emptyList()
        val out = mutableListOf<ChatMessage>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(ChatMessage(o.getString("role"), o.getString("content")))
            }
        } catch (_: Exception) {
        }
        return out
    }

    private fun persistMessages() {
        val arr = JSONArray()
        messages.forEach { arr.put(JSONObject().put("role", it.role).put("content", it.content)) }
        prefs?.edit()?.putString("messages_" + activeProviderId, arr.toString())?.apply()
    }

    private fun persistProviders() {
        val arr = JSONArray()
        providers.forEach { pd ->
            arr.put(
                JSONObject()
                    .put("id", pd.id)
                    .put("name", pd.name)
                    .put("baseUrl", pd.baseUrl)
                    .put("apiKey", pd.apiKey)
                    .put("models", JSONArray(pd.models))
            )
        }
        prefs?.edit()?.putString("providers", arr.toString())?.apply()
    }

    fun addProvider(provider: Provider) {
        providers = providers + provider
        persistProviders()
        activate(provider.id, provider.models.firstOrNull().orEmpty())
    }

    fun updateProvider(provider: Provider) {
        providers = providers.map { if (it.id == provider.id) provider else it }
        persistProviders()
        if (provider.id == activeProviderId && activeModel.isBlank()) {
            activeModel = provider.models.firstOrNull().orEmpty()
        }
    }

    fun deleteProvider(id: String) {
        stop()
        providers = providers.filterNot { it.id == id }
        prefs?.edit()?.remove("messages_" + id)?.remove(modelKey(id))?.apply()
        persistProviders()
        if (activeProviderId == id) {
            val next = providers.firstOrNull()
            if (next != null) {
                activate(next.id, next.models.firstOrNull().orEmpty())
            } else {
                activeProviderId = ""
                activeModel = ""
                messages = emptyList()
            }
        }
    }

    fun activate(providerId: String, model: String) {
        if (providerId != activeProviderId) stop()
        activeProviderId = providerId
        val fallback = providers.firstOrNull { it.id == providerId }?.models?.firstOrNull().orEmpty()
        activeModel = model.ifBlank { fallback }
        prefs?.edit()
            ?.putString("active_provider", providerId)
            ?.putString(modelKey(providerId), activeModel)
            ?.apply()
        messages = readMessages(providerId)
        error = null
    }

    fun setModel(model: String) {
        activeModel = model
        prefs?.edit()?.putString(modelKey(activeProviderId), model)?.apply()
    }

    fun refreshModels(provider: Provider) {
        fetching = fetching + provider.id
        ApiClient.fetchModels(provider) { result ->
            main.post {
                fetching = fetching - provider.id
                result.onSuccess { models ->
                    providers = providers.map {
                        if (it.id == provider.id) it.copy(models = models) else it
                    }
                    persistProviders()
                    if (provider.id == activeProviderId && (activeModel.isBlank() || activeModel !in models)) {
                        activeModel = models.firstOrNull().orEmpty()
                        prefs?.edit()?.putString(modelKey(activeProviderId), activeModel)?.apply()
                    }
                    if (models.isEmpty()) error = "No models returned by " + provider.name
                }
                result.onFailure { e ->
                    error = provider.name + ": " + (e.message ?: "request failed")
                }
            }
        }
    }

    fun send(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || streaming) return
        val provider = activeProvider
        if (provider == null) {
            error = "Add a provider first"
            return
        }
        if (activeModel.isBlank()) {
            error = "Pick a model first"
            return
        }
        error = null
        val history = messages + ChatMessage("user", trimmed)
        messages = history + ChatMessage("assistant", "")
        streaming = true
        persistMessages()
        call = ApiClient.streamChat(
            provider = provider,
            model = activeModel,
            history = history,
            onDelta = { delta -> main.post { appendDelta(delta) } },
            onDone = { main.post { finishStream() } },
            onError = { msg -> main.post { error = msg; finishStream() } }
        )
    }

    private fun appendDelta(delta: String) {
        val list = messages.toMutableList()
        if (list.isEmpty() || list.last().role != "assistant") return
        val last = list.last()
        list[list.lastIndex] = last.copy(content = last.content + delta)
        messages = list
    }

    private fun finishStream() {
        streaming = false
        call = null
        val list = messages.toMutableList()
        if (list.isNotEmpty() && list.last().role == "assistant" && list.last().content.isBlank()) {
            list.removeAt(list.lastIndex)
            messages = list
        }
        persistMessages()
    }

    fun stop() {
        val current = call
        call = null
        current?.cancel()
        if (streaming) {
            streaming = false
            persistMessages()
        }
    }

    fun clearChat() {
        stop()
        messages = emptyList()
        error = null
        prefs?.edit()?.remove("messages_" + activeProviderId)?.apply()
    }

    fun dismissError() {
        error = null
    }
}
