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
private fun SettingLine(icon: ImageVector, title: String, onClick: () -> Unit = {}, trailing: @Composable () -> Unit = {}) =
    Card(onClick = onClick, shape = RoundedCornerShape(16.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null)
            Text(title, Modifier.weight(1f).padding(start = 12.dp))
            trailing()
        }
    }

@Composable
private fun Toggle(vm: MainViewModel, icon: ImageVector, title: String, key: String, default: Boolean) {
    vm.tick // redraw after a change
    val on = vm.downloads.flag(key, default)
    SettingLine(icon, title, { vm.put(key, !on) }) { Switch(on, { vm.put(key, it) }) }
}

@Composable
fun SettingsScreen(vm: MainViewModel) {
    val context = LocalContext.current
    fun toast(text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
    Page {
        item { Header("Settings") }
        item { Text("Appearance") }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("Light" to Icons.Default.LightMode, "Dark" to Icons.Default.DarkMode, "System" to Icons.Default.PhoneAndroid)
                    .forEachIndexed { i, (name, icon) ->
                        val color = if (vm.theme == i) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        OutlinedCard(onClick = { vm.chooseTheme(i) }, modifier = Modifier.weight(1f), border = BorderStroke(2.dp, color)) {
                            Column(Modifier.fillMaxWidth().padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) { Icon(icon, null); Text(name) }
                        }
                    }
            }
        }
        item { SettingLine(Icons.Default.Folder, "Download folder\n/Download/MediaDownloader", { context.launchIntent(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS)) }) }
        item {
            vm.tick
            val max = vm.downloads.number("max", 3)
            SettingLine(Icons.Default.Download, "Max downloads (tap to change)", { vm.put("max", max % 5 + 1) }) { Text("$max") }
        }
        item { Toggle(vm, Icons.Default.Share, "Auto-download shared links", "auto", true) }
        item { Toggle(vm, Icons.Default.ContentPaste, "Auto-detect clipboard links", "clip", true) }
        item { Toggle(vm, Icons.Default.Wifi, "Wi-Fi only download", "wifi", false) }
        item { Toggle(vm, Icons.Default.Notifications, "Show notifications", "notify", true) }
        item { SettingLine(Icons.Default.Delete, "Clear history", { vm.clearHistory(); toast("History cleared") }) }
        item { SettingLine(Icons.Default.CleaningServices, "Clear cache", { context.cacheDir.deleteRecursively(); toast("Cache cleared") }) }
        item { SettingLine(Icons.Default.Info, "About app and privacy policy", { vm.about = true }) }
    }
}

@Composable
fun AboutDialog(vm: MainViewModel) {
    val context = LocalContext.current
    var note by remember { mutableStateOf("Download your favorite media easily!") }
    val store = "https://play.google.com/store/apps/details?id=${context.packageName}"
    AlertDialog(
        onDismissRequest = { vm.about = false },
        confirmButton = { TextButton({ vm.about = false }) { Text("Close") } },
        icon = { Image(painterResource(R.drawable.ic_app), null, Modifier.size(72.dp)) },
        title = { Text("Media Downloader 1.0") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(note)
                TextButton({ note = "Links you analyze are sent to dotplays.com to fetch the media. Your download history stays on this phone. No account is needed." }) { Text("Privacy policy") }
                TextButton({ note = "Download only content you own or have permission to save, and follow each platform's rules." }) { Text("Terms of service") }
                TextButton({ context.launchIntent(Intent(Intent.ACTION_VIEW, Uri.parse(store))) }) { Text("Rate app") }
                TextButton({ context.shareText(store) }) { Text("Share app") }
            }
        })
}

@Composable
fun CompletedDialog(vm: MainViewModel, e: Entry) = Dialog({ vm.done = null }) {
    Card(shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.background)) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(contentAlignment = Alignment.Center) {
                val colors = listOf(Color(0xFFF5367A), Color(0xFFFFB02E), Color(0xFF7B2FF2), Color(0xFF22C3E6))
                Canvas(Modifier.size(160.dp)) {
                    repeat(14) { i ->
                        val angle = i * 2 * PI / 14
                        drawCircle(colors[i % 4], 4.dp.toPx(), center + Offset(cos(angle).toFloat(), sin(angle).toFloat()) * (size.minDimension * .45f))
                    }
                }
                Icon(Icons.Default.CheckCircle, null, Modifier.size(96.dp), tint = Color(0xFF16C784))
            }
            Text("Download Completed!", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("Saved to /Download/MediaDownloader")
            GradientButton("Open File", Icons.Default.PlayArrow) { vm.downloads.open(e.dm, false) }
            SoftButton("Share File", Icons.Default.Share) { vm.downloads.open(e.dm, true) }
            TextButton({ vm.done = null }) { Text("Done") }
        }
    }
}
