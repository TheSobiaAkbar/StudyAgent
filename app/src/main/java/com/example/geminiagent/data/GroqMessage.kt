package com.example.geminiagent.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class GroqMessage(
    val role: String,   // "system", "user", or "assistant"
    val content: String
)

object GroqApiService {

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private const val BASE_URL = "https://api.groq.com/openai/v1/chat/completions"
    private const val MODEL = "llama-3.3-70b-versatile" // Best free model on Groq

    suspend fun sendMessage(
        apiKey: String,
        messages: List<GroqMessage>
    ): String = withContext(Dispatchers.IO) {

        // Build messages JSON array
        val messagesArray = JSONArray().apply {
            messages.forEach { msg ->
                put(JSONObject().apply {
                    put("role", msg.role)
                    put("content", msg.content)
                })
            }
        }

        // Build request body
        val requestBody = JSONObject().apply {
            put("model", MODEL)
            put("messages", messagesArray)
            put("temperature", 0.7)
            put("max_tokens", 2048)
            put("top_p", 0.95)
        }.toString().toRequestBody("application/json".toMediaType())

        val request = Request.Builder()
            .url(BASE_URL)
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Content-Type", "application/json")
            .post(requestBody)
            .build()

        val response = client.newCall(request).execute()
        val responseBody = response.body?.string()
            ?: throw Exception("Empty response from Groq")

        if (!response.isSuccessful) {
            val error = JSONObject(responseBody).optJSONObject("error")
                ?.optString("message") ?: "Unknown error"
            throw Exception("Groq API error: $error")
        }

        // Extract text from response
        JSONObject(responseBody)
            .getJSONArray("choices")
            .getJSONObject(0)
            .getJSONObject("message")
            .getString("content")
    }

    // ── Available free models on Groq ──────────────────────────────────────
    val FREE_MODELS = listOf(
        "llama-3.3-70b-versatile",   // Best overall ⭐
        "llama-3.1-8b-instant",      // Fastest ⚡
        "mixtral-8x7b-32768",        // Long context 📄
        "gemma2-9b-it"               // Google's model 🔍
    )
}