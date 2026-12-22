package com.example.mediadownloader

import android.app.DownloadManager
import android.content.*
import android.net.Uri
import android.os.Environment
import org.json.*

data class Entry(val id: Long, val dm: Long, val title: String, val platform: String, val source: String,
    val date: Long, val thumb: String, val url: String, val file: String, val cleared: Boolean)
data class Status(val state: Int, val done: Long, val total: Long)

/** Android's DownloadManager does the transfers; extra ones wait here until a slot is free. */
class Downloads(private val context: Context) {
    private val manager = context.getSystemService(DownloadManager::class.java)
    private val prefs = context.getSharedPreferences("app", Context.MODE_PRIVATE)
    private val busy = listOf(DownloadManager.STATUS_PENDING, DownloadManager.STATUS_RUNNING, DownloadManager.STATUS_PAUSED)

    fun flag(key: String, default: Boolean) = prefs.getBoolean(key, default)
    fun number(key: String, default: Int) = prefs.getInt(key, default)
    fun put(key: String, value: Any) = prefs.edit().apply {
        if (value is Boolean) putBoolean(key, value) else putInt(key, value as Int)
    }.apply()

    fun history(): List<Entry> {
        val a = JSONArray(prefs.getString("entries", null) ?: "[]")
        return (0 until a.length()).map { a.getJSONObject(it) }.map {
            Entry(it.getLong("id"), it.getLong("dm"), it.getString("title"), it.getString("platform"), it.getString("source"),
                it.getLong("date"), it.optString("thumb"), it.getString("url"), it.getString("file"), it.optBoolean("cleared"))
        }
    }

    fun save(list: List<Entry>) = prefs.edit().putString("entries", JSONArray(list.map {
        JSONObject().put("id", it.id).put("dm", it.dm).put("title", it.title).put("platform", it.platform).put("source", it.source)
            .put("date", it.date).put("thumb", it.thumb).put("url", it.url).put("file", it.file).put("cleared", it.cleared)
    }).toString()).apply()

    fun statuses(): Map<Long, Status> = manager.query(DownloadManager.Query()).use { c ->
        buildMap {
            fun long(column: String) = c.getLong(c.getColumnIndexOrThrow(column))
            while (c.moveToNext()) put(long(DownloadManager.COLUMN_ID), Status(long(DownloadManager.COLUMN_STATUS).toInt(),
                long(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR), long(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)))
        }
    }

    fun add(m: Media, o: Option, source: String): Long {
        val id = System.nanoTime()
        val safe = m.title.replace(Regex("[^\\p{L}\\p{N} _-]"), "").take(60).trim().ifEmpty { "media" }
        save(listOf(Entry(id, -1, m.title, m.platform, source, System.currentTimeMillis(), m.thumbnail ?: "", o.url,
            "${safe}_$id.${o.ext.filter(Char::isLetterOrDigit)}", false)) + history())
        pump()
        return id
    }

    /** Starts waiting entries, oldest first, up to the chosen limit. */
    fun pump() {
        val list = history()
        if (list.none { it.dm < 0 }) return
        val states = statuses()
        var active = list.count { it.dm >= 0 && states[it.dm]?.state in busy }
        save(list.asReversed().map {
            if (it.dm < 0 && active < number("max", 3)) {
                // A rejected download is marked failed (id 0 never exists) instead of retried forever.
                runCatching { enqueue(it) }.fold({ id -> active++; it.copy(dm = id) }, { _ -> it.copy(dm = 0) })
            } else it
        }.asReversed())
    }

    private fun enqueue(e: Entry) = manager.enqueue(DownloadManager.Request(Uri.parse(e.url))
        .setTitle(e.title)
        .addRequestHeader("User-Agent", Api.AGENT)
        .addRequestHeader("Referer", "${Api.BASE}/video-downloader")
        .setNotificationVisibility(if (flag("notify", true)) DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED else DownloadManager.Request.VISIBILITY_HIDDEN)
        .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "MediaDownloader/${e.file}")
        .setAllowedOverMetered(!flag("wifi", false)))

    /** Cancels if running and deletes the file. */
    fun delete(e: Entry) {
        if (e.dm >= 0) manager.remove(e.dm)
        save(history().filterNot { it.id == e.id })
    }

    fun open(dm: Long, share: Boolean) {
        val uri = manager.getUriForDownloadedFile(dm) ?: return
        val type = manager.getMimeTypeForDownloadedFile(dm) ?: "*/*"
        val intent = if (share) Intent(Intent.ACTION_SEND).setType(type).putExtra(Intent.EXTRA_STREAM, uri)
            else Intent(Intent.ACTION_VIEW).setDataAndType(uri, type)
        context.launchIntent(intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }
}

class DoneReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = Downloads(context.applicationContext).pump()
}
