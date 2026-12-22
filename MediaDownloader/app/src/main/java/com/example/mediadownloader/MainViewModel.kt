package com.example.mediadownloader

import android.app.Application
import android.widget.Toast
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*

class MainViewModel(app: Application) : AndroidViewModel(app) {
    val downloads = Downloads(app)
    var url by mutableStateOf("")
    var media by mutableStateOf<Media?>(null)
    var error by mutableStateOf<String?>(null)
    var percent by mutableStateOf<Int?>(null) // null = not parsing
    var tab by mutableIntStateOf(0)
    var autoDownload by mutableStateOf(downloads.autoDownload)
    private var source = ""
    private var job: Job? = null

    fun setAuto(on: Boolean) { autoDownload = on; downloads.autoDownload = on }

    fun shared(text: String?) {
        url = Regex("https?://\\S+").find(text ?: return)?.value ?: return
        tab = 0
        analyze(autoDownload)
    }

    fun cancel() { job?.cancel(); percent = null }

    fun analyze(auto: Boolean = false) {
        cancel()
        media = null
        val link = url.trim()
        error = if (link.startsWith("http://") || link.startsWith("https://")) null else "Enter a link that starts with https://"
        if (error != null) return
        job = viewModelScope.launch {
            // The service reports no parsing progress, so this is an estimate that stops at 95.
            val ticker = launch {
                var p = 0
                while (true) { percent = p; delay(150); if (p < 95) p += maxOf(1, (95 - p) / 12) }
            }
            try {
                val found = Api.analyze(link)
                ticker.cancel(); percent = 100; delay(300)
                media = found; source = link
                if (auto) best(found).forEach { download(it) }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { error = e.message ?: "Network error" }
            ticker.cancel()
            percent = null
        }
    }

    /** One file per item in the post: HD video or image first, audio only if nothing else. */
    private fun best(m: Media) = m.options.groupBy { it.item }.values.map { formats ->
        val visual = formats.filter { it.type != "audio" }.ifEmpty { formats }
        visual.firstOrNull { it.quality.contains("HD", true) } ?: visual.maxBy { it.size ?: 0L }
    }

    fun download(option: Option) {
        try {
            downloads.start(media!!, option, source)
            tab = 1
            Toast.makeText(getApplication<Application>(), "Download started", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) { error = "Could not start download: ${e.message}" }
    }

    /** Fresh links: download links expire after about an hour. */
    fun again(link: String) { url = link; tab = 0; analyze() }
}
