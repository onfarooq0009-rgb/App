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

val Gradient = Brush.horizontalGradient(listOf(Color(0xFF9B2CF5), Color(0xFF2F8CFF)))
fun mb(bytes: Long) = "%.1f MB".format(bytes / 1_048_576.0)
fun Context.launchIntent(intent: Intent) { runCatching { startActivity(Intent.createChooser(intent, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
fun Context.shareText(text: String) = launchIntent(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text))

@Composable
fun AppTheme(dark: Boolean, content: @Composable () -> Unit) = MaterialTheme(
    if (dark) darkColorScheme(primary = Color(0xFFB79CFF), background = Color(0xFF0F0D1F), surface = Color(0xFF0F0D1F), surfaceContainerHighest = Color(0xFF1D1A33))
    else lightColorScheme(primary = Color(0xFF7B2FF2), background = Color.White, surface = Color.White, onSurface = Color(0xFF17132E), onBackground = Color(0xFF17132E),
        surfaceContainer = Color.White, surfaceContainerHigh = Color.White, surfaceContainerHighest = Color(0xFFF4F2FD), secondaryContainer = Color(0xFFEDE5FF)),
    content = content)

@Composable
fun Page(content: LazyListScope.() -> Unit) = LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp),
    contentPadding = PaddingValues(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)

@Composable
fun GradientButton(text: String, icon: ImageVector, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Gradient).clickable(onClick = onClick).padding(16.dp),
    Arrangement.Center, Alignment.CenterVertically) {
    Icon(icon, null, tint = Color.White)
    Text(text, Modifier.padding(start = 8.dp), color = Color.White, fontWeight = FontWeight.Bold)
}

@Composable
fun SoftButton(text: String, icon: ImageVector, modifier: Modifier = Modifier.fillMaxWidth(), onClick: () -> Unit) =
    FilledTonalButton(onClick, modifier.height(50.dp), shape = RoundedCornerShape(16.dp)) {
        Icon(icon, null); Text(text, Modifier.padding(start = 8.dp))
    }

@Composable
fun Header(text: String, action: String? = null, onClick: () -> Unit = {}) =
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        if (action != null) TextButton(onClick) { Text(action) }
    }

@Composable
fun Thumb(url: String?, modifier: Modifier) =
    AsyncImage(url, null, modifier.clip(RoundedCornerShape(14.dp)).background(Gradient), contentScale = ContentScale.Crop)
