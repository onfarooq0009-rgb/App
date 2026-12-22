package com.example.mediadownloader

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.ui.graphics.Color

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handle(intent)
        setContent {
            val colors = if (isSystemInDarkTheme())
                darkColorScheme(primary = Color(0xFFB6ADFF), secondary = Color(0xFF5FE0B5), background = Color(0xFF131120), surface = Color(0xFF1D1A2E))
            else lightColorScheme(primary = Color(0xFF5B4BDB), secondary = Color(0xFF14A87C), background = Color(0xFFF7F6FD), surface = Color.White)
            MaterialTheme(colors) {
                Scaffold(bottomBar = {
                    NavigationBar {
                        listOf("Home" to Icons.Default.Home, "Downloads" to Icons.Default.List).forEachIndexed { i, (label, icon) ->
                            NavigationBarItem(vm.tab == i, { vm.tab = i }, { Icon(icon, null) }, label = { Text(label) })
                        }
                    }
                }) { padding -> if (vm.tab == 0) HomeScreen(vm, padding) else DownloadsScreen(vm, padding) }
                vm.percent?.let { ParsingDialog(it) { vm.cancel() } }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent) {
        // Skip relaunches from Recents, which would download the same share again.
        if (intent.action == Intent.ACTION_SEND && intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0)
            vm.shared(intent.getStringExtra(Intent.EXTRA_TEXT))
    }
}
