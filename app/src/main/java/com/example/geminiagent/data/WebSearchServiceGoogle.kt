package com.example.geminiagent.data




import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

object WebSearchServiceGoogle {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private const val BASE_URL = "https://www.searchapi.io/api/v1/search"

    suspend fun search(
        query: String,
        apiKey: String
    ): String = withContext(Dispatchers.IO) {
        try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = "$BASE_URL?engine=google&q=$encoded&api_key=$apiKey&num=5"

            val request = Request.Builder()
                .url(url)
                .addHeader("Accept", "application/json")
                .get()
                .build()

            val response = client.newCall(request).execute()
            val body = response.body?.string()
                ?: return@withContext "No response from search API"

            if (!response.isSuccessful) {
                val error = runCatching {
                    JSONObject(body).optString("error", "Unknown error")
                }.getOrDefault("Search failed")
                return@withContext "Search error: $error"
            }

            parseSearchResults(body)

        } catch (e: Exception) {
            "Search unavailable: ${e.localizedMessage}"
        }
    }

    private fun parseSearchResults(jsonBody: String): String {
        val json = JSONObject(jsonBody)
        return buildString {

            // ── Answer Box (direct answer at top of Google) ──────────────
            val answerBox = json.optJSONObject("answer_box")
            if (answerBox != null) {
                val answer = answerBox.optString("answer", "")
                    .ifBlank { answerBox.optString("snippet", "") }
                if (answer.isNotBlank()) {
                    appendLine("✅ Direct Answer: $answer")
                    appendLine()
                }
            }

            // ── Knowledge Graph (Wikipedia-style info panel) ──────────────
            val kg = json.optJSONObject("knowledge_graph")
            if (kg != null) {
                val title       = kg.optString("title", "")
                val description = kg.optString("description", "")
                val type        = kg.optString("type", "")
                if (title.isNotBlank()) {
                    appendLine("📌 $title${if (type.isNotBlank()) " ($type)" else ""}")
                    if (description.isNotBlank()) appendLine(description)
                    appendLine()
                }
            }

            // ── Organic Results (regular Google results) ──────────────────
            val organic = json.optJSONArray("organic_results")
            if (organic != null && organic.length() > 0) {
                appendLine("🔍 Search Results:")
                for (i in 0 until minOf(organic.length(), 4)) {
                    val result  = organic.getJSONObject(i)
                    val title   = result.optString("title", "")
                    val snippet = result.optString("snippet", "")
                    val source  = result.optString("source", "")
                    if (title.isNotBlank() || snippet.isNotBlank()) {
                        appendLine()
                        if (title.isNotBlank())   appendLine("📄 $title${if (source.isNotBlank()) " — $source" else ""}")
                        if (snippet.isNotBlank()) appendLine(snippet)
                    }
                }
            }

            // ── Related Questions (People Also Ask) ───────────────────────
            val relatedQs = json.optJSONArray("related_questions")
            if (relatedQs != null && relatedQs.length() > 0) {
                appendLine()
                appendLine("❓ Related Questions:")
                for (i in 0 until minOf(relatedQs.length(), 3)) {
                    val q        = relatedQs.getJSONObject(i)
                    val question = q.optString("question", "")
                    val answer   = q.optString("answer", "")
                        .ifBlank { q.optString("snippet", "") }
                    if (question.isNotBlank()) {
                        appendLine("• $question")
                        if (answer.isNotBlank()) appendLine("  → $answer")
                    }
                }
            }

        }.trim().ifBlank { "No results found for: $jsonBody" }
    }
}