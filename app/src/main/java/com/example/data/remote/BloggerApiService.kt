package com.example.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class BloggerPostSummary(
    val id: String,
    val title: String,
    val url: String,
    val published: String
)

object UrlSafety {
    fun isSafeWebUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return false
        return try {
            val uri = java.net.URI(trimmed)
            val scheme = uri.scheme?.lowercase()
            (scheme == "https" || scheme == "http") && !uri.host.isNullOrBlank()
        } catch (_: Exception) {
            false
        }
    }
}

class BloggerApiService {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    suspend fun fetchRecentPosts(blogId: String, apiKey: String): Result<List<BloggerPostSummary>> =
        withContext(Dispatchers.IO) {
            try {
                val cleanBlogId = blogId.trim()
                val cleanKey = apiKey.trim()
                require(cleanBlogId.isNotEmpty() && cleanKey.isNotEmpty()) {
                    "Blog ID and Blogger API Key are required."
                }
                val encodedBlogId = URLEncoder.encode(cleanBlogId, "UTF-8")
                val encodedKey = URLEncoder.encode(cleanKey, "UTF-8")
                val url = "https://www.googleapis.com/blogger/v3/blogs/$encodedBlogId/posts?maxResults=10&key=$encodedKey"
                val request = Request.Builder().url(url).get().build()
                client.newCall(request).execute().use { response ->
                    val bodyStr = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        return@withContext Result.failure(
                            IllegalStateException("Blogger API error (${response.code}): ${bodyStr.take(160)}")
                        )
                    }
                    val root = JSONObject(bodyStr)
                    val items = root.optJSONArray("items") ?: return@withContext Result.success(emptyList())
                    val posts = buildList {
                        for (i in 0 until items.length()) {
                            val obj = items.getJSONObject(i)
                            val postUrl = obj.optString("url")
                            if (UrlSafety.isSafeWebUrl(postUrl)) {
                                add(
                                    BloggerPostSummary(
                                        id = obj.optString("id"),
                                        title = obj.optString("title", "Untitled Post"),
                                        url = postUrl,
                                        published = obj.optString("published", "")
                                    )
                                )
                            }
                        }
                    }
                    Result.success(posts)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
}
