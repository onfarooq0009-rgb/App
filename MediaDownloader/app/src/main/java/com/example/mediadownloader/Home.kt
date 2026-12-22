package com.example.mediadownloader

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.*
import coil.compose.AsyncImage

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
fun HomeScreen(vm: MainViewModel, padding: PaddingValues) {
    val clipboard = LocalClipboardManager.current
    Page(padding) {
        item {
            Column(
                Modifier.padding(top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF5B4BDB), Color(0xFF9B3FC8)))).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Media Downloader", color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text("Share a post to this app, or paste its link.", color = Color.White)
                TextField(
                    vm.url, { vm.url = it }, Modifier.fillMaxWidth(), placeholder = { Text("https://") }, singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    trailingIcon = { if (vm.url.isNotEmpty()) IconButton({ vm.url = ""; vm.media = null; vm.error = null }) { Icon(Icons.Default.Close, "Clear link") } },
                    colors = TextFieldDefaults.colors(focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button({ clipboard.getText()?.text?.let { vm.url = it } }, Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = .2f), contentColor = Color.White)) { Text("Paste link") }
                    Button({ vm.analyze() }, Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF3D2FB0))) { Text("Get media") }
                }
            }
        }
        vm.error?.let {
            item {
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Text(it, Modifier.padding(16.dp))
                }
            }
        }
        vm.media?.let { m ->
            item {
                Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
                    m.thumbnail?.let { AsyncImage(it, null, Modifier.fillMaxWidth().height(220.dp), contentScale = ContentScale.Crop) }
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(m.title, maxLines = 3, style = MaterialTheme.typography.titleMedium)
                        Text(listOfNotNull(m.platform, m.author, m.duration?.let { "%d:%02d".format(it / 60, it % 60) }).joinToString(", "))
                        m.options.forEach { o ->
                            Button({ vm.download(o) }, Modifier.fillMaxWidth()) {
                                Text("Download ${o.quality} ${o.ext.uppercase()}" +
                                    (if (m.options.any { it.item > 1 }) " (item ${o.item})" else "") +
                                    (o.size?.let { ", %.1f MB".format(it / 1_048_576.0) } ?: ""))
                            }
                        }
                    }
                }
            }
        }
        item { Text("${sites.size} supported sites", style = MaterialTheme.typography.titleLarge) }
        item {
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
                Column(Modifier.padding(horizontal = 8.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    sites.chunked(4).forEach { row ->
                        Row {
                            row.forEach { (name, initials, hex) ->
                                val color = Color(hex)
                                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(Modifier.size(48.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
                                        Text(initials, color = if (color.luminance() > .5f) Color.Black else Color.White, fontWeight = FontWeight.Bold)
                                    }
                                    Text(name, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                }
                            }
                            repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
        item { Text("Download from the share menu", style = MaterialTheme.typography.titleLarge) }
        item {
            Text("1. Open a public post and tap Share.\n2. Choose Media Downloader.\n3. " +
                if (vm.autoDownload) "The download starts by itself." else "Pick a quality to download.",
                Modifier.padding(bottom = 16.dp))
        }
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
