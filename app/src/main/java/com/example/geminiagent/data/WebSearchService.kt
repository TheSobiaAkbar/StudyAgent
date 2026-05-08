package com.example.geminiagent.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

object WebSearchService {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    suspend fun search(query: String): String = withContext(Dispatchers.IO) {
        try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = "https://api.duckduckgo.com/?q=$encoded&format=json&no_redirect=1&no_html=1"

            val request = Request.Builder()
                .url(url)
                .addHeader("User-Agent", "Mozilla/5.0")
                .build()

            val response = client.newCall(request).execute()
            val body = response.body?.string() ?: return@withContext ""

            val json = JSONObject(body)

            buildString {
                // Main summary
                val abstract = json.optString("Abstract", "")
                if (abstract.isNotBlank()) {
                    appendLine("📄 ${json.optString("AbstractSource")}: $abstract")
                    appendLine()
                }

                // Answer (short direct answer if available)
                val answer = json.optString("Answer", "")
                if (answer.isNotBlank()) {
                    appendLine("✅ Direct Answer: $answer")
                    appendLine()
                }

                // Related topics
                val topics = json.optJSONArray("RelatedTopics")
                if (topics != null && topics.length() > 0) {
                    appendLine("🔗 Related:")
                    for (i in 0 until minOf(topics.length(), 4)) {
                        val topic = topics.optJSONObject(i)
                        val text = topic?.optString("Text", "") ?: ""
                        if (text.isNotBlank()) appendLine("• $text")
                    }
                }
            }.trim().ifBlank { "" }  // Return empty if nothing found

        } catch (e: Exception) {
            ""  // Return empty on error — Groq will answer from its own knowledge
        }
    }
}