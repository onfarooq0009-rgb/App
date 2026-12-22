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
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        vm.refresh()
        if (savedInstanceState == null) handle(intent)
        setContent {
            val dark = vm.theme == 1 || (vm.theme == 2 && isSystemInDarkTheme())
            LaunchedEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(0) else SystemBarStyle.light(0, 0)
                enableEdgeToEdge(style, style)
            }
            AppTheme(dark) {
                Scaffold(bottomBar = {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.background) {
                        listOf("Home" to Icons.Default.Home, "Downloads" to Icons.Default.Download,
                            "History" to Icons.Default.History, "Settings" to Icons.Default.Settings).forEachIndexed { i, (name, icon) ->
                            NavigationBarItem(vm.tab == i, { vm.tab = i }, { Icon(icon, null) }, label = { Text(name) })
                        }
                    }
                }) { padding ->
                    Box(Modifier.padding(padding)) {
                        val media = vm.media
                        when (vm.tab) {
                            0 -> if (media != null) PreviewScreen(vm, media) else HomeScreen(vm)
                            1 -> ListScreen(vm, false)
                            2 -> ListScreen(vm, true)
                            else -> SettingsScreen(vm)
                        }
                    }
                }
                BackHandler(vm.tab != 0 || vm.media != null) { if (vm.tab != 0) { vm.tab = 0 } else { vm.media = null } }
                vm.percent?.let { ParsingDialog(it) { vm.cancel() } }
                vm.done?.let { CompletedDialog(vm, it) }
                if (vm.about) AboutDialog(vm)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && vm.downloads.flag("clip", true)) vm.clipboard(getSystemService(android.content.ClipboardManager::class.java).primaryClip?.getItemAt(0)?.text?.toString())
    }

    private fun handle(intent: Intent) {
        // Skip relaunches from Recents, which would download the same share again.
        if (intent.action == Intent.ACTION_SEND && intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0)
            vm.shared(intent.getStringExtra(Intent.EXTRA_TEXT))
    }
}
