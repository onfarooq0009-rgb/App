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

// The supported list shown on dotplays.com/video-downloader: name, initials, tile colour.
private val sites = listOf(
    Triple("TikTok", "Tt", 0xFF17151F), Triple("Instagram", "Ig", 0xFFC83D7A), Triple("Facebook", "f", 0xFF3B76E8),
    Triple("X", "X", 0xFF000000), Triple("Pinterest", "P", 0xFFD32F2F), Triple("Reddit", "R", 0xFFEB5528),
    Triple("Snapchat", "Sc", 0xFFFFFC55), Triple("Threads", "@", 0xFF1A1A1A), Triple("Bluesky", "Bs", 0xFF3D84F5),
    Triple("Tumblr", "t", 0xFF0B1833), Triple("Telegram", "Tg", 0xFF4C9BD2), Triple("Streamable", "St", 0xFF408CF0),
    Triple("9GAG", "9", 0xFF000000), Triple("Imgur", "i", 0xFF57B374), Triple("LinkedIn", "in", 0xFF2C66BC),
    Triple("Kick", "K", 0xFF87F94F), Triple("OK.ru", "ok", 0xFFE0882F), Triple("iFunny", "iF", 0xFFF9CF45),
    Triple("BitChute", "B", 0xFFDD5142), Triple("Lemon8", "L8", 0xFFFBE167), Triple("RedNote", "RN", 0xFFEA3E4B),
)

@Composable
fun HomeScreen(vm: MainViewModel) {
    val clipboard = LocalClipboardManager.current
    var all by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    val paste: () -> Unit = { clipboard.getText()?.text?.let { vm.url = it } }
    Page {
        item {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                Box {
                    IconButton({ menu = true }) { Icon(Icons.Default.Menu, "Menu") }
                    DropdownMenu(menu, { menu = false }) {
                        DropdownMenuItem({ Text("Download history") }, { menu = false; vm.tab = 2 })
                        DropdownMenuItem({ Text("About app") }, { menu = false; vm.about = true })
                    }
                }
                IconButton({ vm.tab = 3 }) { Icon(Icons.Default.Settings, "Settings") }
            }
        }
        item {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Image(painterResource(R.drawable.ic_app), null, Modifier.size(96.dp))
                Text("Media Downloader", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text("Download • Save • Enjoy", color = MaterialTheme.colorScheme.primary)
            }
        }
        item {
            OutlinedTextField(vm.url, { vm.url = it }, Modifier.fillMaxWidth(), placeholder = { Text("Paste video link here...") },
                singleLine = true, shape = RoundedCornerShape(18.dp), leadingIcon = { Icon(Icons.Default.Link, null) },
                trailingIcon = { IconButton(paste) { Icon(Icons.Default.ContentCopy, "Paste") } })
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SoftButton("Paste", Icons.Default.ContentPaste, Modifier.weight(1f), paste)
                SoftButton("Clear", Icons.Default.Close, Modifier.weight(1f)) { vm.url = ""; vm.error = null }
            }
        }
        item { GradientButton("Analyze Link", Icons.Default.Download) { vm.analyze() } }
        vm.error?.let { item { Text(it, color = MaterialTheme.colorScheme.error) } }
        item { Header("Supported Platforms", if (all) "Show less" else "See All") { all = !all } }
        items((if (all) sites else sites.take(8)).chunked(4)) { row ->
            Row {
                row.forEach { (name, initials, hex) ->
                    val color = Color(hex)
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(52.dp).clip(RoundedCornerShape(14.dp)).background(color), contentAlignment = Alignment.Center) {
                            Text(initials, color = if (color.luminance() > .5f) Color.Black else Color.White, fontWeight = FontWeight.Bold)
                        }
                        Text(name, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        item { Header("Recent Downloads", "See All") { vm.tab = 2 } }
        if (vm.entries.isEmpty()) item { Text("Your downloads will show up here.") }
        items(vm.entries.take(3), key = { it.id }) { EntryRow(vm, it, false) }
    }
}

@Composable
fun ParsingDialog(percent: Int, onCancel: () -> Unit) {
    val motion = rememberInfiniteTransition(label = "parse")
    val bounce by motion.animateFloat(-6f, 6f, infiniteRepeatable(tween(600), RepeatMode.Reverse), label = "arrow")
    val phase by motion.animateFloat(0f, 3f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "tiles")
    Dialog(onDismissRequest = onCancel, properties = DialogProperties(dismissOnClickOutside = false)) {
        Card(shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("↓", Modifier.offset(y = bounce.dp), color = MaterialTheme.colorScheme.secondary,
                    style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    repeat(3) { i ->
                        Box(Modifier.size(48.dp).alpha(if (phase.toInt() % 3 == i) 1f else .25f).clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.secondary.copy(alpha = .18f)), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.PlayArrow, null, tint = MaterialTheme.colorScheme.secondary)
                        }
                    }
                }
                Text("$percent%", style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold)
                Text("Parsing the link, please wait…", style = MaterialTheme.typography.titleMedium)
                HorizontalDivider()
                Text("Only public posts can be downloaded.", style = MaterialTheme.typography.bodySmall)
                TextButton(onCancel) { Text("Cancel") }
            }
        }
    }
}
