package com.example.core

import com.example.BuildConfig
import com.example.model.SearchSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

sealed interface WebSearchOutcome {
    data class Success(
        val sources: List<SearchSource>,
        val engineLabel: String
    ) : WebSearchOutcome

    data class Unavailable(
        val reason: String
    ) : WebSearchOutcome
}

interface WebSearchTransport {
    suspend fun fetchJson(url: String, postBody: String? = null, headers: Map<String, String> = emptyMap()): Result<String>
}

object OkHttpWebSearchTransport : WebSearchTransport {
    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .build()
    }

    override suspend fun fetchJson(url: String, postBody: String?, headers: Map<String, String>): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val builder = Request.Builder().url(url)
                headers.forEach { (k, v) -> builder.addHeader(k, v) }
                if (postBody != null) {
                    builder.post(postBody.toRequestBody(JSON_MEDIA))
                } else {
                    builder.get()
                }
                client.newCall(builder.build()).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        Result.failure(IllegalStateException("HTTP ${resp.code}"))
                    } else {
                        Result.success(body)
                    }
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
}

class WebSearchClient(
    private val transport: WebSearchTransport = OkHttpWebSearchTransport,
    private val googleApiKey: String = BuildConfig.GOOGLE_API_KEY,
    private val searchCx: String = BuildConfig.SEARCH_CX,
    private val serperApiKey: String = BuildConfig.SEARCH_API_KEY
) {
    private fun cleanKey(value: String, placeholder: String): String? =
        value.trim().takeIf { it.isNotBlank() && it != placeholder }

    suspend fun search(query: String, maxResults: Int = 5): WebSearchOutcome {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) return WebSearchOutcome.Unavailable("Empty search query.")

        // 1. Prefer Google Custom Search if GOOGLE_API_KEY + SEARCH_CX configured
        val gKey = cleanKey(googleApiKey, "MY_GOOGLE_API_KEY")
        val cx = cleanKey(searchCx, "MY_SEARCH_CX")
        if (gKey != null && cx != null) {
            val encoded = URLEncoder.encode(cleanQuery, "UTF-8")
            val url = "https://www.googleapis.com/customsearch/v1?key=$gKey&cx=$cx&num=${maxResults.coerceIn(1, 8)}&safe=active&q=$encoded"
            val res = transport.fetchJson(url)
            if (res.isSuccess) {
                val parsed = parseGoogleCustomSearch(res.getOrThrow(), maxResults)
                if (parsed.isNotEmpty()) return WebSearchOutcome.Success(parsed, "Google Search")
            }
        }

        // 2. Try Serper Search if SEARCH_API_KEY configured
        val sKey = cleanKey(serperApiKey, "MY_SEARCH_API_KEY")
        if (sKey != null) {
            val body = JSONObject().apply {
                put("q", cleanQuery)
                put("num", maxResults.coerceIn(1, 8))
            }.toString()
            val res = transport.fetchJson(
                url = "https://google.serper.dev/search",
                postBody = body,
                headers = mapOf("X-API-KEY" to sKey, "Content-Type" to "application/json")
            )
            if (res.isSuccess) {
                val parsed = parseSerperResults(res.getOrThrow(), maxResults)
                if (parsed.isNotEmpty()) return WebSearchOutcome.Success(parsed, "Live Web Search")
            }
        }

        // 3. Real public knowledge fallback (Wikipedia OpenSearch + DuckDuckGo Instant Answer)
        val encoded = URLEncoder.encode(cleanQuery, "UTF-8")
        val collected = mutableListOf<SearchSource>()

        val wikiUrl = "https://en.wikipedia.org/w/api.php?action=opensearch&search=$encoded&limit=${maxResults.coerceIn(1, 5)}&namespace=0&format=json"
        transport.fetchJson(wikiUrl).onSuccess { raw ->
            collected.addAll(parseWikipediaOpenSearch(raw))
        }

        if (collected.size < maxResults) {
            val ddgUrl = "https://api.duckduckgo.com/?q=$encoded&format=json&no_html=1&skip_disambig=1"
            transport.fetchJson(ddgUrl).onSuccess { raw ->
                collected.addAll(parseDuckDuckGoJson(raw, maxResults - collected.size))
            }
        }

        val unique = collected
            .filter { it.url.startsWith("http") && it.title.isNotBlank() }
            .distinctBy { it.url }
            .take(maxResults)

        return if (unique.isNotEmpty()) {
            WebSearchOutcome.Success(unique, "Live Reference Search")
        } else {
            WebSearchOutcome.Unavailable("Live web search could not reach results right now.")
        }
    }

    companion object {
        fun parseGoogleCustomSearch(raw: String, maxResults: Int): List<SearchSource> = runCatching {
            val items = JSONObject(raw).optJSONArray("items") ?: return emptyList()
            (0 until minOf(items.length(), maxResults)).mapNotNull { i ->
                val obj = items.getJSONObject(i)
                val link = obj.optString("link").trim()
                val title = obj.optString("title").trim()
                val snippet = obj.optString("snippet").trim()
                if (link.startsWith("http") && title.isNotBlank()) SearchSource(title, link, snippet) else null
            }
        }.getOrElse { emptyList() }

        fun parseSerperResults(raw: String, maxResults: Int): List<SearchSource> = runCatching {
            val items = JSONObject(raw).optJSONArray("organic") ?: return emptyList()
            (0 until minOf(items.length(), maxResults)).mapNotNull { i ->
                val obj = items.getJSONObject(i)
                val link = obj.optString("link").trim()
                val title = obj.optString("title").trim()
                val snippet = obj.optString("snippet").trim()
                if (link.startsWith("http") && title.isNotBlank()) SearchSource(title, link, snippet) else null
            }
        }.getOrElse { emptyList() }

        fun parseWikipediaOpenSearch(raw: String): List<SearchSource> = runCatching {
            val arr = JSONArray(raw)
            if (arr.length() < 4) return emptyList()
            val titles = arr.getJSONArray(1)
            val descs = arr.getJSONArray(2)
            val urls = arr.getJSONArray(3)
            val count = minOf(titles.length(), urls.length())
            (0 until count).mapNotNull { i ->
                val title = titles.optString(i).trim()
                val desc = if (i < descs.length()) descs.optString(i).trim() else ""
                val link = urls.optString(i).trim()
                if (link.startsWith("http") && title.isNotBlank()) {
                    SearchSource(title, link, desc.ifBlank { "Wikipedia article for $title" })
                } else null
            }
        }.getOrElse { emptyList() }

        fun parseDuckDuckGoJson(raw: String, maxResults: Int): List<SearchSource> = runCatching {
            val obj = JSONObject(raw)
            val out = mutableListOf<SearchSource>()
            val absText = obj.optString("AbstractText").trim()
            val absUrl = obj.optString("AbstractURL").trim()
            val heading = obj.optString("Heading").trim()
            if (absUrl.startsWith("http") && absText.isNotBlank()) {
                out.add(SearchSource(heading.ifBlank { "Reference" }, absUrl, absText))
            }
            val related = obj.optJSONArray("RelatedTopics")
            if (related != null) {
                for (i in 0 until related.length()) {
                    if (out.size >= maxResults) break
                    val item = related.optJSONObject(i) ?: continue
                    val firstUrl = item.optString("FirstURL").trim()
                    val text = item.optString("Text").trim()
                    if (firstUrl.startsWith("http") && text.isNotBlank()) {
                        out.add(SearchSource(text.substringBefore(" - ").take(80), firstUrl, text))
                    }
                }
            }
            out.take(maxResults)
        }.getOrElse { emptyList() }

        fun formatSourcesAsContext(sources: List<SearchSource>): String {
            if (sources.isEmpty()) return ""
            return buildString {
                appendLine("LIVE WEB SEARCH CONTEXT (cite using the exact verified titles/URLs below only):")
                sources.forEachIndexed { idx, src ->
                    appendLine("[${idx + 1}] ${src.title} (${src.url})")
                    if (src.snippet.isNotBlank()) appendLine("    ${src.snippet}")
                }
            }
        }

        fun encodeSourcesJson(sources: List<SearchSource>): String? {
            if (sources.isEmpty()) return null
            val arr = JSONArray()
            sources.forEach { s ->
                arr.put(JSONObject().apply {
                    put("title", s.title)
                    put("url", s.url)
                    put("snippet", s.snippet)
                })
            }
            return arr.toString()
        }

        fun decodeSourcesJson(raw: String?): List<SearchSource> {
            if (raw.isNullOrBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                (0 until arr.length()).mapNotNull { i ->
                    val o = arr.getJSONObject(i)
                    val title = o.optString("title")
                    val url = o.optString("url")
                    val snippet = o.optString("snippet")
                    if (url.startsWith("http")) SearchSource(title, url, snippet) else null
                }
            }.getOrElse { emptyList() }
        }
    }
}
