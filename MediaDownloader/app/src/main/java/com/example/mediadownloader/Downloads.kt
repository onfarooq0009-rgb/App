package com.example.mediadownloader

import android.app.DownloadManager
import android.content.*
import android.net.Uri
import android.os.Environment
import org.json.*

data class Entry(val id: Long, val title: String, val platform: String, val source: String, val date: Long)
data class Status(val state: Int, val done: Long, val total: Long)

/** Android's DownloadManager does background transfer, resume and notifications. */
class Downloads(private val context: Context) {
    private val manager = context.getSystemService(DownloadManager::class.java)
    private val prefs = context.getSharedPreferences("app", Context.MODE_PRIVATE)

    var wifiOnly: Boolean
        get() = prefs.getBoolean("wifi", false)
        set(value) = prefs.edit().putBoolean("wifi", value).apply()

    var autoDownload: Boolean
        get() = prefs.getBoolean("auto", true)
        set(value) = prefs.edit().putBoolean("auto", value).apply()

    fun history(): List<Entry> {
        val a = JSONArray(prefs.getString("history", "[]"))
        return (0 until a.length()).map { a.getJSONObject(it) }.map {
            Entry(it.getLong("id"), it.getString("title"), it.getString("platform"), it.getString("source"), it.getLong("date"))
        }
    }

    private fun save(list: List<Entry>) = prefs.edit().putString("history", JSONArray(list.map {
        JSONObject().put("id", it.id).put("title", it.title).put("platform", it.platform).put("source", it.source).put("date", it.date)
    }).toString()).apply()

    fun start(media: Media, option: Option, source: String) {
        val safe = media.title.replace(Regex("[^\\p{L}\\p{N} _-]"), "").take(60).trim().ifEmpty { "media" }
        val name = "${safe}_${option.item}_${System.currentTimeMillis()}.${option.ext.filter(Char::isLetterOrDigit)}"
        val request = DownloadManager.Request(Uri.parse(option.url))
            .setTitle(media.title)
            .addRequestHeader("User-Agent", Api.AGENT)
            .addRequestHeader("Referer", "${Api.BASE}/video-downloader")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "MediaDownloader/$name")
            .setAllowedOverMetered(!wifiOnly)
        save(listOf(Entry(manager.enqueue(request), media.title, media.platform, source, System.currentTimeMillis())) + history())
    }

    fun status(id: Long): Status? = manager.query(DownloadManager.Query().setFilterById(id)).use { c ->
        if (!c.moveToFirst()) null else {
            fun long(column: String) = c.getLong(c.getColumnIndexOrThrow(column))
            Status(long(DownloadManager.COLUMN_STATUS).toInt(), long(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR), long(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
        }
    }

    /** Cancels if running and deletes the file. */
    fun delete(id: Long) { manager.remove(id); save(history().filterNot { it.id == id }) }

    fun open(id: Long, share: Boolean) {
        val uri = manager.getUriForDownloadedFile(id) ?: return
        val type = manager.getMimeTypeForDownloadedFile(id) ?: "*/*"
        val intent = if (share) Intent(Intent.ACTION_SEND).setType(type).putExtra(Intent.EXTRA_STREAM, uri)
            else Intent(Intent.ACTION_VIEW).setDataAndType(uri, type)
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        runCatching { context.startActivity(Intent.createChooser(intent, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}
