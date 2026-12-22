package com.flashshare.app

import android.os.Bundle
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { FlashShareApp() }
    }
}

@Composable
private fun FlashShareApp(vm: ShareViewModel = viewModel()) {
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris -> vm.pickFiles(uris) }
    var tab by remember { mutableIntStateOf(0) }
    val peers by vm.peers.collectAsState()
    val history by vm.history.collectAsState()
    val status by vm.status.collectAsState()
    val context = LocalContext.current
    var updateInfo by remember { mutableStateOf<ReleaseInfo?>(null) }
    var updateChecked by remember { mutableStateOf(false) }
    var updateError by remember { mutableStateOf<String?>(null) }
    var pairingMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val qrScanner = rememberLauncherForActivityResult(ScanContract()) { result ->
        val payload = result.contents
        if (payload != null) {
            scope.launch {
                pairingMessage = "Connecting to Windows device…"
                val paired = PairingClient.pair(payload)
                pairingMessage = paired.fold({ "✓ $it" }, { "Pairing failed: ${it.message ?: "Unknown error"}" })
            }
        }
    }

    LaunchedEffect(Unit) {
        val result = withContext(Dispatchers.IO) { ReleaseUpdater.checkLatest(context) }
        updateInfo = result?.takeIf { it.version.isNotBlank() }
        updateChecked = true
        if (result == null) updateError = "Could not check GitHub for updates. Please check your internet connection."
    }

    updateInfo?.let { release ->
        AlertDialog(
            onDismissRequest = { updateInfo = null },
            title = { Text("FLASH SHARE update available") },
            text = { Text("Version ${release.version} is available. Would you like to download it from GitHub?") },
            confirmButton = {
                TextButton(onClick = {
                    ReleaseUpdater.download(context, release)
                    updateInfo = null
                }) { Text("Download") }
            },
            dismissButton = { TextButton(onClick = { updateInfo = null }) { Text("Later") } }
        )
    }
    updateError?.let { message ->
        AlertDialog(onDismissRequest = { updateError = null },
            title = { Text("Update check") }, text = { Text(message) },
            confirmButton = { TextButton(onClick = { updateError = null }) { Text("OK") } })
    }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Color(0xFF8B5CF6), secondary = Color(0xFF22D3EE),
        background = Color(0xFF090B16), surface = Color(0xFF15192A)
    )) {
        Scaffold(
            containerColor = Color(0xFF090B16),
            bottomBar = {
                NavigationBar(containerColor = Color(0xFF111526)) {
                    NavigationBarItem(selected = tab == 0, onClick = { tab = 0 },
                        icon = { Icon(Icons.Default.Radar, null) }, label = { Text("Nearby") })
                    NavigationBarItem(selected = tab == 1, onClick = { tab = 1 },
                        icon = { Icon(Icons.Default.History, null) }, label = { Text("History") })
                    NavigationBarItem(selected = tab == 2, onClick = { tab = 2 },
                        icon = { Icon(Icons.Default.QrCode2, null) }, label = { Text("Connect") })
                }
            }
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(42.dp).background(
                        Brush.linearGradient(listOf(Color(0xFF8B5CF6), Color(0xFF22D3EE))),
                        RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.FlashOn, null, tint = Color.White)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("FLASH SHARE", fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                        Text("Fast • Private • Local", color = Color(0xFF9CA3B8), fontSize = 12.sp)
                    }
                    Spacer(Modifier.weight(1f))
                    Icon(Icons.Default.Wifi, null, tint = Color(0xFF22D3EE))
                }
                Spacer(Modifier.height(24.dp))
                if (tab == 0) {
                    Text("Send files nearby", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Text("Devices on your Wi-Fi network appear here.", color = Color(0xFFA5ABC0))
                    Spacer(Modifier.height(18.dp))
                    Button(onClick = { filePicker.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth().height(54.dp)) {
                        Icon(Icons.Default.Add, null); Spacer(Modifier.width(8.dp)); Text("Select files to send")
                    }
                    Spacer(Modifier.height(16.dp))
                    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF15192A))) {
                        Column(Modifier.padding(16.dp)) {
                            Text("DEVICE DISCOVERY", color = Color(0xFF9CA3B8), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            Text(status, color = Color.White)
                            Spacer(Modifier.height(10.dp))
                            OutlinedButton(onClick = { vm.startDiscovery() }, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Default.Refresh, null); Spacer(Modifier.width(8.dp)); Text("Refresh devices")
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(peers) { peer ->
                            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF15192A))) {
                                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.PhoneAndroid, null, tint = Color(0xFF22D3EE))
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(peer.name, color = Color.White, fontWeight = FontWeight.SemiBold)
                                        Text(peer.host, color = Color(0xFF9CA3B8), fontSize = 12.sp)
                                    }
                                    TextButton(onClick = { vm.sendTo(peer) }) { Text("Send") }
                                }
                            }
                        }
                    }
                } else if (tab == 1) {
                    Text("Transfer history", fontSize = 25.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Spacer(Modifier.height(16.dp))
                    if (history.isEmpty()) Text("Your completed and attempted transfers will appear here.", color = Color(0xFFA5ABC0))
                    LazyColumn { items(history) { item -> ListItem(
                        headlineContent = { Text(item.name) },
                        supportingContent = { Text(item.detail) },
                        leadingContent = { Icon(Icons.Default.InsertDriveFile, null) },
                        colors = ListItemDefaults.colors(containerColor = Color(0xFF15192A))
                    ) } }
                } else {
                    Text("Quick connect", fontSize = 25.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Spacer(Modifier.height(12.dp))
                    Text("Scan the QR code shown by FLASH SHARE on Windows. Keep both devices on the same Wi-Fi network.", color = Color(0xFFA5ABC0))
                    Spacer(Modifier.height(18.dp))
                    Button(onClick = {
                        val options = ScanOptions().setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                            .setPrompt("Scan the FLASH SHARE Windows QR code")
                            .setBeepEnabled(false).setOrientationLocked(false)
                        qrScanner.launch(options)
                    }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.QrCodeScanner, null); Spacer(Modifier.width(8.dp)); Text("Scan Windows QR code")
                    }
                    pairingMessage?.let {
                        Spacer(Modifier.height(14.dp))
                        Text(it, color = if (it.startsWith("✓")) Color(0xFF34D399) else Color(0xFFA5ABC0))
                    }
                }
            }
        }
    }
}
