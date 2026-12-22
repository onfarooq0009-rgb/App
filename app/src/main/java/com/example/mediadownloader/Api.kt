package com.example.mediadownloader

import kotlinx.coroutines.*
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class Option(val item: Int, val quality: String, val type: String, val ext: String, val size: Long?, val url: String)
data class Media(val title: String, val author: String?, val platform: String, val options: List<Option>, val thumbnail: String?, val duration: Int?)

/** Built-in backend: the Kotlin port of client.js. The phone talks to dotplays directly. */
object Api {
    const val BASE = "https://www.dotplays.com"
    const val AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
    private val http = OkHttpClient.Builder().readTimeout(45, TimeUnit.SECONDS).callTimeout(60, TimeUnit.SECONDS).build()

    private val messages = mapOf(
        "UNSUPPORTED_PLATFORM" to "This platform is not supported",
        "UNSUPPORTED_CONTENT_TYPE" to "That link is not a supported media post",
        "SHORT_URL_RESOLVE_FAILED" to "Could not resolve this short link",
        "VIDEO_PRIVATE" to "This video is private",
        "VIDEO_NOT_FOUND" to "Video not found (deleted or wrong link)",
        "NO_MEDIA" to "No downloadable media in this post",
        "LOGIN_REQUIRED" to "This content requires a login",
        "LIVE_STREAM_UNAVAILABLE" to "Live streams are not supported",
        "GEO_RESTRICTED" to "This content is restricted in your region",
        "PLATFORM_MAINTENANCE" to "This platform is under maintenance",
        "EXTRACTION_TIMEOUT" to "The platform took too long. Try again",
    )

    private fun JSONObject.text(key: String) = if (isNull(key)) null else optString(key).ifBlank { null }
    private fun absolute(path: String) = if (path.startsWith("http")) path else "$BASE/${path.removePrefix("/")}"

    suspend fun analyze(link: String): Media = withContext(Dispatchers.IO) {
        val body = JSONObject().put("url", link).toString().toRequestBody("application/json".toMediaType())
        val request = Request.Builder().url("$BASE/api/extract").post(body)
            .header("User-Agent", AGENT).header("Accept", "application/json")
            .header("Origin", BASE).header("Referer", "$BASE/video-downloader")
            .build()
        http.newCall(request).execute().use { res ->
            val json = runCatching { JSONObject(res.body!!.string()) }.getOrNull()
                ?: throw IOException("Service unavailable (HTTP ${res.code})")
            if (!json.optBoolean("success")) {
                val code = json.optJSONObject("error")?.text("code")
                if (res.code == 429 || code == "RATE_LIMITED") {
                    val wait = res.header("Retry-After") ?: json.text("retryAfter") ?: "30"
                    throw IOException("Too many requests. Try again in $wait s.")
                }
                throw IOException(messages[code] ?: "Request failed (${code ?: res.code})")
            }
            val items = json.getJSONArray("items")
            val options = mutableListOf<Option>()
            var thumbnail: String? = null
            var duration: Int? = null
            for (i in 0 until items.length()) {
                val item = items.getJSONObject(i)
                thumbnail = thumbnail ?: item.text("thumbnail")?.let(::absolute)
                duration = duration ?: item.optInt("duration").takeIf { it > 0 }
                val formats = item.getJSONArray("formats")
                for (j in 0 until formats.length()) {
                    val f = formats.getJSONObject(j)
                    val url = f.text("url") ?: continue
                    options += Option(i + 1, f.text("label") ?: f.text("type") ?: "Media", f.text("type") ?: "file",
                        f.text("ext") ?: "bin", if (f.isNull("size")) null else f.optLong("size"), absolute(url))
                }
            }
            if (options.isEmpty()) throw IOException("No downloadable media found")
            val meta = json.optJSONObject("metadata")
            Media(meta?.text("title") ?: "Untitled media", meta?.text("author"), json.text("platform") ?: "unknown", options, thumbnail, duration)
        }
    }
}
