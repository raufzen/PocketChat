package com.raufzen.pocketchat.data

/**
 * One user-added OpenAI-compatible endpoint (OneRouter, OpenRouter, OpenAI, Groq,
 * DeepSeek, Together, Ollama, LM Studio, a proxy...).
 */
data class Provider(
    val id: String,
    val name: String,
    val baseUrl: String,
    val apiKey: String = "",
    val models: List<String> = emptyList()
) {
    fun modelsUrl(): String = baseUrl.trimEnd('/') + "/models"

    fun chatUrl(): String = baseUrl.trimEnd('/') + "/chat/completions"
}

data class ChatMessage(
    val role: String,
    val content: String
)
