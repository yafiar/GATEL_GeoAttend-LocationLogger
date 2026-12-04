package com.gatel.attendance

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel

private enum class Tab(val label: String, val icon: ImageVector) {
    CHECK_IN("Check-In", Icons.Outlined.VerifiedUser),
    HISTORY("History", Icons.Outlined.History),
    SITES("Sites", Icons.Outlined.Place),
    PROFILE("Profile", Icons.Outlined.Person),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { GatelTheme { GatelApp() } }
    }
}

@Composable
private fun GatelApp(vm: AppViewModel = viewModel()) {
    var tab by rememberSaveable { mutableStateOf(Tab.CHECK_IN) }
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    var camera by rememberSaveable { mutableStateOf(false) }
    var recorded by remember { mutableStateOf<Record?>(null) }
    val open = vm.records.find { it.id == openId }

    if (!vm.signedIn) {
        Surface(Modifier.fillMaxSize()) {
            Box(Modifier.safeDrawingPadding()) { SignedOutScreen(vm) }
        }
        return
    }
    if (camera) {
        BackHandler { camera = false }
        Surface(Modifier.fillMaxSize()) {
            Box(Modifier.safeDrawingPadding()) { CameraScreen(vm) { camera = false } }
        }
        return
    }

    BackHandler(enabled = open != null || tab != Tab.CHECK_IN) {
        if (open != null) openId = null else tab = Tab.CHECK_IN
    }

    Scaffold(
        containerColor = Color.White,
        bottomBar = {
            NavigationBar(containerColor = Color.White) {
                Tab.entries.forEach {
                    NavigationBarItem(
                        selected = tab == it,
                        onClick = { tab = it; openId = null },
                        icon = { Icon(it.icon, null) },
                        label = { Text(it.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Gatel.Primary, selectedTextColor = Gatel.Primary,
                            unselectedIconColor = Gatel.Muted, unselectedTextColor = Gatel.Muted,
                            indicatorColor = Gatel.Tint,
                        ),
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).consumeWindowInsets(padding).imePadding()) {
            when (tab) {
                Tab.CHECK_IN -> CheckInScreen(vm, { camera = true }) { recorded = it }
                Tab.HISTORY ->
                    if (open != null) DetailScreen(vm, open) { openId = null }
                    else HistoryScreen(vm) { openId = it.id }
                Tab.SITES -> SitesScreen(vm) { tab = Tab.CHECK_IN }
                Tab.PROFILE -> ProfileScreen(vm)
            }
        }
    }

    recorded?.let { record ->
        AlertDialog(
            onDismissRequest = { recorded = null },
            title = { Text("Check-in recorded") },
            text = {
                val status = if (record.verified) "Verified" else "Flagged: " + record.flags.joinToString { it.label }
                Text("${vm.worker.name}\n${record.siteName}\n${formatStampTime(record.stamp.timeMillis)}\n$status")
            },
            confirmButton = {
                TextButton({ recorded = null; tab = Tab.HISTORY; openId = null }) { Text("View History") }
            },
            dismissButton = { TextButton({ recorded = null }) { Text("Done") } },
        )
    }
}
