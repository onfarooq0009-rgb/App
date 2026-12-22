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
fun PreviewScreen(vm: MainViewModel, m: Media) {
    val context = LocalContext.current
    val time = m.duration?.let { "%d:%02d".format(it / 60, it % 60) }
    Page {
        item {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                IconButton({ vm.media = null }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                IconButton({ context.shareText(vm.source) }) { Icon(Icons.Default.Share, "Share link") }
            }
        }
        item {
            Box(contentAlignment = Alignment.Center) {
                Thumb(m.thumbnail, Modifier.fillMaxWidth().height(210.dp))
                FilledIconButton({
                    m.options.firstOrNull { it.type != "audio" }?.let {
                        context.launchIntent(Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse(it.url), if (it.type == "video") "video/*" else "image/*"))
                    }
                }, Modifier.size(60.dp)) { Icon(Icons.Default.PlayArrow, "Preview") }
                time?.let { Text(it, Modifier.align(Alignment.BottomEnd).padding(10.dp).background(Color.Black.copy(alpha = .6f), CircleShape).padding(horizontal = 10.dp), color = Color.White) }
            }
        }
        item {
            Column {
                Text(m.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 3)
                Text(listOfNotNull(m.platform, m.author, time).joinToString(" • "))
            }
        }
        item { Header("Available Downloads") }
        itemsIndexed(m.options) { i, o ->
            Card(onClick = { vm.selected = i }, shape = RoundedCornerShape(18.dp),
                border = if (vm.selected == i) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    val tint = when (o.type) { "audio" -> Color(0xFFF5367A); "video" -> Color(0xFF7B2FF2); else -> Color(0xFF14B870) }
                    Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(tint), contentAlignment = Alignment.Center) {
                        Icon(when (o.type) { "audio" -> Icons.Default.MusicNote; "video" -> Icons.Default.Movie; else -> Icons.Default.Image }, null, tint = Color.White)
                    }
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        val item = if (m.options.any { it.item > 1 }) " • item ${o.item}" else ""
                        Text("${o.type.replaceFirstChar { it.uppercaseChar() }} (${o.quality})$item", fontWeight = FontWeight.Bold)
                        Text(o.ext.uppercase() + (o.size?.let { " • ${mb(it)}" } ?: ""), style = MaterialTheme.typography.bodySmall)
                    }
                    RadioButton(vm.selected == i, { vm.selected = i })
                }
            }
        }
        item { GradientButton("Download Now", Icons.Default.Download) { m.options.getOrNull(vm.selected)?.let { vm.download(m, it) } } }
        if (m.options.any { it.item > 1 }) item { SoftButton("Download all items", Icons.Default.Download) { vm.downloadAll(m) } }
    }
}
