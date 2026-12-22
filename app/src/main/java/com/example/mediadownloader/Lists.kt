@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.mediadownloader

import android.app.DownloadManager
import android.content.*
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.*
import coil.compose.AsyncImage
import java.text.DateFormat
import java.util.Date
import kotlin.math.*

@Composable
fun EntryRow(vm: MainViewModel, e: Entry, history: Boolean) {
    val s = vm.status[e.dm]
    val group = vm.group(e)
    var menu by remember { mutableStateOf(false) }
    Card(onClick = { if (group == 2) vm.downloads.open(e.dm, false) }, shape = RoundedCornerShape(18.dp)) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Thumb(e.thumb, Modifier.size(76.dp))
            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                Text(e.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
                val info = when {
                    group == 2 -> "${e.platform} • ${DateFormat.getDateInstance().format(Date(e.date))} • ${mb(s?.total ?: 0L)}"
                    group == 3 -> "Failed"
                    s?.state == DownloadManager.STATUS_PAUSED -> "Paused: waiting for network or Wi-Fi"
                    s == null || s.state != DownloadManager.STATUS_RUNNING -> "Waiting..."
                    s.total > 0 -> "${mb(s.done)} / ${mb(s.total)} • ${s.done * 100 / s.total}%"
                    else -> mb(s.done)
                }
                Text(info, style = MaterialTheme.typography.bodySmall)
                if (group == 1 && s != null && s.state != DownloadManager.STATUS_PAUSED) {
                    val bar = Modifier.padding(top = 6.dp).fillMaxWidth().height(6.dp).clip(CircleShape)
                    if (s.state == DownloadManager.STATUS_RUNNING && s.total > 0) {
                        val fraction by animateFloatAsState((s.done.toFloat() / s.total).coerceIn(0f, 1f),
                            tween(1000, easing = LinearEasing), label = "download")
                        Box(bar.background(Color.Gray.copy(alpha = .25f))) {
                            Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(Gradient))
                        }
                    } else LinearProgressIndicator(bar)
                }
                if (history) Row {
                    IconButton({ vm.downloads.open(e.dm, false) }) { Icon(Icons.Default.PlayArrow, "Open") }
                    IconButton({ vm.downloads.open(e.dm, true) }) { Icon(Icons.Default.Share, "Share") }
                    Box {
                        IconButton({ menu = true }) { Icon(Icons.Default.MoreVert, "More") }
                        DropdownMenu(menu, { menu = false }) {
                            DropdownMenuItem({ Text("Download again") }, { menu = false; vm.again(e.source) })
                            DropdownMenuItem({ Text("Delete file") }, { menu = false; vm.delete(e) })
                        }
                    }
                }
            }
            if (!history) when (group) {
                1 -> IconButton({ vm.delete(e) }) { Icon(Icons.Default.Close, "Cancel") }
                2 -> Icon(Icons.Default.CheckCircle, "Completed", tint = MaterialTheme.colorScheme.primary)
                else -> IconButton({ vm.retry(e) }) { Icon(Icons.Default.Refresh, "Retry") }
            }
        }
    }
}

@Composable
fun ListScreen(vm: MainViewModel, history: Boolean) {
    var filter by remember { mutableIntStateOf(0) }
    val base = vm.entries.filter { if (history) vm.group(it) == 2 else !it.cleared }
    val shown = base.filter { history || filter == 0 || vm.group(it) == filter }
    Page {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(if (history) Icons.Default.History else Icons.Default.Download, null)
                Text(if (history) "Download History" else "Downloads", Modifier.weight(1f).padding(start = 10.dp),
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                IconButton({ if (history) vm.clearHistory() else vm.clearCompleted() }) { Icon(Icons.Default.Delete, "Clear list") }
            }
        }
        if (!history) item {
            Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                listOf("All", "Active", "Completed", "Failed").forEachIndexed { i, name ->
                    FilterChip(filter == i, { filter = i }, { Text("$name ${base.count { i == 0 || vm.group(it) == i }}") })
                }
            }
        }
        if (shown.isEmpty()) item { Text(if (history) "Finished downloads appear here." else "Nothing here yet. Paste a link on Home.", Modifier.padding(24.dp)) }
        items(shown, key = { it.id }) { EntryRow(vm, it, history) }
        if (!history && base.isNotEmpty()) item { GradientButton("Clear Completed", Icons.Default.Delete) { vm.clearCompleted() } }
    }
}
