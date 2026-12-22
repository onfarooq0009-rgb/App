package com.example.mediadownloader

import android.app.DownloadManager
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import java.text.DateFormat

private fun mb(bytes: Long) = "%.1f MB".format(bytes / 1_048_576.0)

@Composable
fun Page(padding: PaddingValues, content: LazyListScope.() -> Unit) = LazyColumn(
    Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp), content = content)

@Composable
fun DownloadsScreen(vm: MainViewModel, padding: PaddingValues) {
    var tick by remember { mutableIntStateOf(0) }
    var wifi by remember { mutableStateOf(vm.downloads.wifiOnly) }
    LaunchedEffect(Unit) { while (true) { delay(1000); tick++ } }
    val rows = remember(tick) { vm.downloads.history().map { it to vm.downloads.status(it.id) } }
    Page(padding) {
        item { Text("Your downloads", Modifier.padding(top = 16.dp), style = MaterialTheme.typography.headlineMedium) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Switch(vm.autoDownload, { vm.setAuto(it) })
                Text("Auto-download shared links")
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Switch(wifi, { wifi = it; vm.downloads.wifiOnly = it })
                Text("Wi-Fi only (new downloads)")
            }
        }
        if (rows.isEmpty()) item { Text("No downloads yet") }
        items(rows, key = { it.first.id }) { (entry, s) ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text(entry.title, maxLines = 2)
                    val state = when (s?.state) {
                        DownloadManager.STATUS_SUCCESSFUL -> "Completed · ${mb(s.total)}"
                        DownloadManager.STATUS_FAILED -> "Failed"
                        DownloadManager.STATUS_PAUSED -> "Waiting for network"
                        DownloadManager.STATUS_PENDING -> "Queued"
                        DownloadManager.STATUS_RUNNING -> "Downloading ${mb(s.done)}" + if (s.total > 0) " (${s.done * 100 / s.total}%)" else ""
                        else -> "File removed"
                    }
                    Text("${entry.platform} · $state · ${DateFormat.getDateInstance().format(entry.date)}", style = MaterialTheme.typography.bodySmall)
                    if (s?.state == DownloadManager.STATUS_RUNNING && s.total > 0)
                        LinearProgressIndicator(progress = { s.done.toFloat() / s.total }, modifier = Modifier.fillMaxWidth())
                    Row {
                        if (s?.state == DownloadManager.STATUS_SUCCESSFUL) {
                            TextButton({ vm.downloads.open(entry.id, false) }) { Text("Open") }
                            TextButton({ vm.downloads.open(entry.id, true) }) { Text("Share") }
                        }
                        TextButton({ vm.again(entry.source) }) { Text("Again") }
                        TextButton({ vm.downloads.delete(entry.id); tick++ }) { Text("Delete") }
                    }
                }
            }
        }
    }
}
