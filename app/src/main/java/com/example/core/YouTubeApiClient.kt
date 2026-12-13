package com.example.core

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class YouTubeVideoItem(
    val videoId: String,
    val title: String,
    val channelTitle: String,
    val thumbnailUrl: String,
    val durationLabel: String,
    val watchUrl: String
)

sealed interface YouTubeSearchResult {
    data class Success(val videos: List<YouTubeVideoItem>) : YouTubeSearchResult
    data object NotConfigured : YouTubeSearchResult
    data class Error(val message: String) : YouTubeSearchResult
}

object YouTubeApiClient {
    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    internal fun resolveGoogleOrYouTubeKey(
        youtubeKey: String = BuildConfig.YOUTUBE_API_KEY,
        googleKey: String = BuildConfig.GOOGLE_API_KEY
    ): String? {
        val cleanYt = youtubeKey.trim().takeIf { it.isNotBlank() && it != "MY_YOUTUBE_API_KEY" }
        if (cleanYt != null) return cleanYt
        return googleKey.trim().takeIf { it.isNotBlank() && it != "MY_GOOGLE_API_KEY" }
    }

    fun isConfigured(): Boolean = resolveGoogleOrYouTubeKey() != null

    suspend fun searchEducationalVideos(query: String, maxResults: Int = 3): YouTubeSearchResult =
        withContext(Dispatchers.IO) {
            val apiKey = resolveGoogleOrYouTubeKey()
                ?: return@withContext YouTubeSearchResult.NotConfigured
            try {
                val encodedQuery = URLEncoder.encode(query, "UTF-8")
                val searchUrl = "https://www.googleapis.com/youtube/v3/search" +
                    "?part=snippet&type=video&safeSearch=strict&videoEmbeddable=true" +
                    "&maxResults=$maxResults&q=$encodedQuery&key=$apiKey"
                val searchResp = client.newCall(Request.Builder().url(searchUrl).build()).execute()
                if (!searchResp.isSuccessful) {
                    return@withContext YouTubeSearchResult.Error("YouTube search returned HTTP ${searchResp.code}")
                }
                val searchBody = searchResp.body?.string().orEmpty()
                val searchJson = JSONObject(searchBody)
                val items = searchJson.optJSONArray("items") ?: return@withContext YouTubeSearchResult.Success(emptyList())
                val ids = mutableListOf<String>()
                val prelim = mutableMapOf<String, Triple<String, String, String>>()
                for (i in 0 until items.length()) {
                    val obj = items.getJSONObject(i)
                    val videoId = obj.optJSONObject("id")?.optString("videoId").orEmpty()
                    val snippet = obj.optJSONObject("snippet")
                    if (videoId.isNotBlank() && snippet != null) {
                        val title = snippet.optString("title", "Video")
                        val channel = snippet.optString("channelTitle", "YouTube")
                        val thumb = snippet.optJSONObject("thumbnails")
                            ?.optJSONObject("medium")
                            ?.optString("url")
                            ?: "https://i.ytimg.com/vi/$videoId/mqdefault.jpg"
                        ids.add(videoId)
                        prelim[videoId] = Triple(title, channel, thumb)
                    }
                }
                if (ids.isEmpty()) return@withContext YouTubeSearchResult.Success(emptyList())

                val durations = mutableMapOf<String, String>()
                val detailsUrl = "https://www.googleapis.com/youtube/v3/videos" +
                    "?part=contentDetails&id=${ids.joinToString(",")}&key=$apiKey"
                val detailsResp = client.newCall(Request.Builder().url(detailsUrl).build()).execute()
                if (detailsResp.isSuccessful) {
                    val detailsJson = JSONObject(detailsResp.body?.string().orEmpty())
                    val detItems = detailsJson.optJSONArray("items")
                    if (detItems != null) {
                        for (i in 0 until detItems.length()) {
                            val d = detItems.getJSONObject(i)
                            val vid = d.optString("id")
                            val iso = d.optJSONObject("contentDetails")?.optString("duration").orEmpty()
                            durations[vid] = formatIsoDuration(iso)
                        }
                    }
                }

                val finalVideos = ids.mapNotNull { id ->
                    val meta = prelim[id] ?: return@mapNotNull null
                    YouTubeVideoItem(
                        videoId = id,
                        title = meta.first,
                        channelTitle = meta.second,
                        thumbnailUrl = meta.third,
                        durationLabel = durations[id] ?: "Video",
                        watchUrl = "https://www.youtube.com/watch?v=$id"
                    )
                }
                YouTubeSearchResult.Success(finalVideos)
            } catch (e: Exception) {
                YouTubeSearchResult.Error(e.localizedMessage ?: "Failed to search YouTube")
            }
        }

    private fun formatIsoDuration(iso: String): String {
        val regex = Regex("PT(?:(\\d+)H)?(?:(\\d+)M)?(?:(\\d+)S)?")
        val match = regex.matchEntire(iso) ?: return "Video"
        val h = match.groupValues[1].toIntOrNull() ?: 0
        val m = match.groupValues[2].toIntOrNull() ?: 0
        val s = match.groupValues[3].toIntOrNull() ?: 0
        return if (h > 0) String.format("%d:%02d:%02d", h, m, s) else String.format("%d:%02d", m, s)
    }
}
