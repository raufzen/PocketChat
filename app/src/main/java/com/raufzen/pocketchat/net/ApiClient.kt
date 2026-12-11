package com.raufzen.pocketchat.net

import com.raufzen.pocketchat.data.ChatMessage
import com.raufzen.pocketchat.data.Provider
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Minimal client for the OpenAI-compatible REST API:
 *   GET  {base}/models
 *   POST {base}/chat/completions   (stream = true, SSE)
 *
 * Callbacks run on OkHttp worker threads; the UI layer posts updates to the main thread.
 */
object ApiClient {

    private val jsonType = "application/json; charset=utf-8".toMediaType()

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.SECONDS)
        .build()

    fun fetchModels(provider: Provider, onResult: (Result<List<String>>) -> Unit): Call {
        val request = Request.Builder()
            .url(provider.modelsUrl())
            .apply {
                if (provider.apiKey.isNotBlank()) {
                    header("Authorization", "Bearer " + provider.apiKey)
                }
            }
            .get()
            .build()

        val call = client.newCall(request)
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                onResult(Result.failure(e))
            }

            override fun onResponse(call: Call, response: Response) {
                response.use { r ->
                    val text = try { r.body?.string().orEmpty() } catch (e: Exception) { "" }
                    if (!r.isSuccessful) {
                        onResult(Result.failure(IOException("HTTP " + r.code + ": " + text.take(300))))
                        return
                    }
                    val models = try {
                        parseModels(text)
                    } catch (e: Exception) {
                        onResult(Result.failure(IOException("Could not read model list: " + text.take(200))))
                        return
                    }
                    onResult(Result.success(models))
                }
            }
        })
        return call
    }

    fun streamChat(
        provider: Provider,
        model: String,
        history: List<ChatMessage>,
        onDelta: (String) -> Unit,
        onDone: () -> Unit,
        onError: (String) -> Unit
    ): Call {
        val messages = JSONArray()
        history.forEach { m ->
            messages.put(JSONObject().put("role", m.role).put("content", m.content))
        }
        val payload = JSONObject()
            .put("model", model)
            .put("stream", true)
            .put("messages", messages)

        val request = Request.Builder()
            .url(provider.chatUrl())
            .apply {
                if (provider.apiKey.isNotBlank()) {
                    header("Authorization", "Bearer " + provider.apiKey)
                }
            }
            .header("Accept", "text/event-stream")
            .post(payload.toString().toRequestBody(jsonType))
            .build()

        val call = client.newCall(request)
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (call.isCanceled()) onDone() else onError(e.message ?: "Network error")
            }

            override fun onResponse(call: Call, response: Response) {
                response.use { r ->
                    if (!r.isSuccessful) {
                        val body = try { r.body?.string().orEmpty() } catch (e: Exception) { "" }
                        onError("HTTP " + r.code + ": " + body.take(400))
                        return
                    }
                    val body = r.body
                    if (body == null) {
                        onError("Empty response from provider")
                        return
                    }
                    val contentType = r.header("Content-Type").orEmpty()
                    if (!contentType.contains("text/event-stream")) {
                        val text = try { body.string() } catch (e: Exception) { "" }
                        val content = try {
                            JSONObject(text).getJSONArray("choices").getJSONObject(0)
                                .getJSONObject("message").optString("content")
                        } catch (e: Exception) { "" }
                        if (content.isBlank()) {
                            onError("Unexpected response: " + text.take(300))
                        } else {
                            onDelta(content)
                            onDone()
                        }
                        return
                    }
                    try {
                        body.byteStream().bufferedReader().use { reader ->
                            var line = reader.readLine()
                            while (line != null) {
                                if (line.startsWith("data:")) {
                                    val data = line.substring(5).trim()
                                    if (data == "[DONE]") break
                                    if (data.isNotEmpty()) handleChunk(data, onDelta, onError)
                                }
                                line = reader.readLine()
                            }
                        }
                        onDone()
                    } catch (e: IOException) {
                        if (call.isCanceled()) onDone() else onError(e.message ?: "Stream interrupted")
                    }
                }
            }
        })
        return call
    }

    private fun handleChunk(data: String, onDelta: (String) -> Unit, onError: (String) -> Unit) {
        val obj = try { JSONObject(data) } catch (e: Exception) { return }
        val err = obj.optJSONObject("error")
        if (err != null) {
            onError(err.optString("message").ifBlank { "Provider error" })
            return
        }
        val choices = obj.optJSONArray("choices") ?: return
        if (choices.length() == 0) return
        val choice = choices.optJSONObject(0) ?: return
        val delta = choice.optJSONObject("delta") ?: choice.optJSONObject("message") ?: return
        val raw = delta.opt("content")
        if (raw == null || raw == JSONObject.NULL) return
        val text = raw.toString()
        if (text.isNotEmpty()) onDelta(text)
    }

    private fun parseModels(text: String): List<String> {
        val trimmed = text.trim()
        val out = mutableListOf<String>()
        if (trimmed.startsWith("[")) {
            val arr = JSONArray(trimmed)
            for (i in 0 until arr.length()) {
                when (val item = arr.opt(i)) {
                    is JSONObject -> out.add(item.optString("id").ifBlank { item.optString("name") })
                    is String -> out.add(item)
                }
            }
        } else {
            val obj = JSONObject(trimmed)
            val arr = obj.optJSONArray("data") ?: obj.optJSONArray("models")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    out.add(item.optString("id").ifBlank { item.optString("name") })
                }
            }
        }
        return out.filter { it.isNotBlank() }.distinct().sorted()
    }
}
