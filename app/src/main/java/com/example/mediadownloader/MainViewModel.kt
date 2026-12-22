package com.example.mediadownloader

import android.app.Application
import android.app.DownloadManager
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*

class MainViewModel(app: Application) : AndroidViewModel(app) {
    val downloads = Downloads(app)
    var url by mutableStateOf("")
    var media by mutableStateOf<Media?>(null)
    var selected by mutableIntStateOf(0)
    var error by mutableStateOf<String?>(null)
    var percent by mutableStateOf<Int?>(null) // null = not parsing
    var tab by mutableIntStateOf(0)
    var about by mutableStateOf(false)
    var done by mutableStateOf<Entry?>(null)
    var entries by mutableStateOf(listOf<Entry>())
    var status by mutableStateOf(mapOf<Long, Status>())
    var tick by mutableIntStateOf(0)
    var theme by mutableIntStateOf(downloads.number("theme", 0)) // 0 light, 1 dark, 2 system
    var source = ""
    private var job: Job? = null
    private var lastClip: String? = null
    private val watching = mutableSetOf<Long>()

    fun chooseTheme(value: Int) { theme = value; downloads.put("theme", value) }
    fun put(key: String, value: Any) { downloads.put(key, value); tick++ }
    private fun link(text: String?) = text?.let { Regex("https?://\\S+").find(it)?.value }

    fun shared(text: String?) {
        url = link(text) ?: return
        tab = 0
        analyze(downloads.flag("auto", true))
    }

    fun clipboard(text: String?) {
        if (!downloads.flag("clip", true) || text == lastClip) return
        lastClip = text
        if (url.isEmpty()) link(text)?.let { url = it }
    }

    fun cancel() { job?.cancel(); percent = null }

    fun analyze(auto: Boolean = false) {
        cancel()
        media = null
        val target = link(url) ?: ""
        error = if (target.isNotEmpty()) null else "Enter a link that starts with https://"
        if (error != null) return
        job = viewModelScope.launch {
            // The service reports no parsing progress, so this estimate stops at 95.
            val ticker = launch {
                var p = 0
                while (true) { percent = p; delay(150); if (p < 95) p += maxOf(1, (95 - p) / 12) }
            }
            try {
                val found = Api.analyze(target)
                ticker.cancel(); percent = 100; delay(300)
                source = target
                if (auto) downloadAll(found) else { media = found; selected = 0 }
            } catch (e: CancellationException) { throw e }
            catch (e: java.net.UnknownHostException) { error = "Can't reach the server. Check your internet" }
            catch (e: java.io.InterruptedIOException) { error = "The request timed out. Try again" }
            catch (e: Exception) { error = e.message ?: "Network error" }
            ticker.cancel()
            percent = null
        }
    }

    /** One file per item in the post: HD video or image first, audio only if nothing else. */
    fun downloadAll(m: Media) = m.options.groupBy { it.item }.values.forEach { formats ->
        val visual = formats.filter { it.type != "audio" }.ifEmpty { formats }
        download(m, visual.firstOrNull { it.quality.contains("HD", true) } ?: visual.maxBy { it.size ?: 0L })
    }

    fun download(m: Media, option: Option) {
        try { watching += downloads.add(m, option, source); tab = 1; refresh() }
        catch (e: Exception) { error = "Could not start download: ${e.message}"; tab = 0 }
    }

    fun refresh() {
        downloads.pump()
        status = downloads.statuses()
        entries = downloads.history()
        entries.firstOrNull { it.id in watching && group(it) == 2 }?.let { watching -= it.id; done = it }
    }

    /** 1 = active or waiting, 2 = completed, 3 = failed */
    fun group(e: Entry): Int = if (e.dm < 0) 1 else when (status[e.dm]?.state) {
        DownloadManager.STATUS_SUCCESSFUL -> 2
        DownloadManager.STATUS_FAILED, null -> 3
        else -> 1
    }

    fun delete(e: Entry) { watching -= e.id; downloads.delete(e); refresh() }
    fun clearCompleted() {
        downloads.save(entries.filter { group(it) != 3 }.map { if (group(it) == 2) it.copy(cleared = true) else it })
        refresh()
    }
    fun clearHistory() { downloads.save(entries.filter { group(it) != 2 }); refresh() }
    /** Fresh links: download links expire after about an hour. */
    fun again(link: String) { url = link; tab = 0; analyze() }
    fun retry(e: Entry) { delete(e); again(e.source) }

    init { viewModelScope.launch { while (true) { refresh(); delay(1000) } } }
}
