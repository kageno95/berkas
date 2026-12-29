package com.axdrone.engine

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

private val Bg = Color(0xFF090D14)
private val Panel = Color(0xFF141C28)
private val Accent = Color(0xFF58D6C5)
private val Muted = Color(0xFF91A0B4)

private const val MODULE_SCRIPT = "/data/user_de/0/com.android.shell/axeron/plugins/cheos_drone_horizontal/patch.sh"

private data class DroneStatus(
    val mode: String,
    val previous: String,
    val active: String,
    val expiry: String,
    val packageCount: String,
    val packages: String
) {
    companion object {
        fun parse(raw: String): DroneStatus {
            val p = raw.replace("\r", "").split("\n")
            return DroneStatus(
                p.getOrNull(0).orEmpty().ifBlank { "OFF" },
                p.getOrNull(1).orEmpty(),
                p.getOrNull(2).orEmpty(),
                p.getOrNull(3).orEmpty(),
                p.getOrNull(4).orEmpty().ifBlank { "0" },
                p.getOrNull(5).orEmpty()
            )
        }
    }
}

private object AxManagerBridge {
    fun run(action: String, variant: Int? = null): String {
        val args = when (action) {
            "status" -> "status"
            "off" -> "off"
            "select" -> {
                require(variant != null && variant in 1..5) { "Pilihan POV tidak valid." }
                "select " + variant
            }
            else -> error("Perintah tidak dikenal.")
        }
        val command = "if [ ! -f '$MODULE_SCRIPT' ]; then echo 'Plugin Drone tidak ditemukan di AxManager.' >&2; exit 20; fi; exec sh '$MODULE_SCRIPT' $args"
        val process = try {
            ProcessBuilder("su", "-c", command).redirectErrorStream(true).start()
        } catch (e: Exception) {
            throw IllegalStateException("su tidak tersedia. Perangkat harus memiliki KernelSU/Magisk dan izin root.", e)
        }
        val output = process.inputStream.bufferedReader().use { it.readText() }
        if (!process.waitFor(100, TimeUnit.SECONDS)) {
            process.destroyForcibly()
            throw IllegalStateException("Proses AxManager melewati batas waktu.")
        }
        if (process.exitValue() != 0) {
            throw IllegalStateException(output.ifBlank { "Perintah gagal, kode " + process.exitValue() })
        }
        return output.trim()
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { DroneScreen() }
    }
}

@Composable
private fun DroneScreen() {
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf<DroneStatus?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Memeriksa koneksi AxManager…") }
    var isError by remember { mutableStateOf(false) }
    var confirmOff by remember { mutableStateOf(false) }

    suspend fun refresh() {
        val result = withContext(Dispatchers.IO) { AxManagerBridge.run("status") }
        status = DroneStatus.parse(result)
    }

    fun runAction(action: String, variant: Int? = null) {
        if (busy) return
        scope.launch {
            busy = true
            isError = false
            message = if (action == "select") "Memasang POV " + variant + "…" else "Menjalankan perintah…"
            try {
                val result = withContext(Dispatchers.IO) { AxManagerBridge.run(action, variant) }
                refresh()
                message = result.ifBlank { "Perintah berhasil." }
            } catch (e: Exception) {
                isError = true
                message = e.message ?: "Terjadi kesalahan."
            } finally {
                busy = false
            }
        }
    }

    LaunchedEffect(Unit) {
        try {
            refresh()
            message = "Terhubung ke plugin AxManager."
        } catch (e: Exception) {
            isError = true
            message = e.message ?: "AxManager belum terhubung."
        }
    }

    if (confirmOff) {
        AlertDialog(
            onDismissRequest = { confirmOff = false },
            title = { Text("Matikan POV?") },
            text = { Text("File mini_patch akan dihapus dari folder data MLBB yang terdeteksi.") },
            confirmButton = {
                TextButton(onClick = { confirmOff = false; runAction("off") }) {
                    Text("MATIKAN", color = Color(0xFFFF7777))
                }
            },
            dismissButton = { TextButton(onClick = { confirmOff = false }) { Text("BATAL") } },
            containerColor = Panel,
            titleContentColor = Color.White,
            textContentColor = Muted
        )
    }

    MaterialTheme(colorScheme = darkColorScheme(
        background = Bg, surface = Panel, primary = Accent,
        onPrimary = Color.Black, onBackground = Color.White, onSurface = Color.White
    )) {
        Scaffold(
            containerColor = Bg,
            bottomBar = {
                NavigationBar(containerColor = Panel) {
                    NavigationBarItem(selected = true, onClick = {}, icon = { Icon(Icons.Default.Tune, null) }, label = { Text("POV") })
                    NavigationBarItem(selected = false, onClick = { runAction("status") }, icon = { Icon(Icons.Default.Refresh, null) }, label = { Text("Refresh") })
                    NavigationBarItem(selected = false, onClick = { confirmOff = true }, icon = { Icon(Icons.Default.PowerSettingsNew, null) }, label = { Text("OFF") })
                }
            }
        ) { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(top = 22.dp, bottom = 24.dp)
            ) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("AX DRONE", color = Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                            Text("POV CONTROL", fontSize = 28.sp, fontWeight = FontWeight.Black)
                            Text("Native APK • AxManager integration", color = Muted, fontSize = 12.sp)
                        }
                        Surface(color = if (status?.mode == "ON") Color(0xFF18332F) else Color(0xFF34252A), shape = RoundedCornerShape(50)) {
                            Text(
                                if (status?.mode == "ON") "PLUGIN ON" else "PLUGIN OFF",
                                color = if (status?.mode == "ON") Accent else Color(0xFFFF9999),
                                fontSize = 10.sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
                item {
                    PanelCard("STATUS PERANGKAT", "Status real dari plugin AxManager") {
                        StatusLine("Plugin", status?.mode ?: "Belum terhubung")
                        StatusLine("POV aktif", status?.active?.takeIf { it.isNotBlank() }?.let { "Drone " + it } ?: "Belum dipasang")
                        StatusLine("Pilihan tersimpan", status?.previous?.takeIf { it.isNotBlank() }?.let { "Drone " + it } ?: "-")
                        StatusLine("Kedaluwarsa", status?.expiry?.ifBlank { "-" } ?: "-")
                        StatusLine("Folder MLBB", status?.packageCount ?: "-")
                        if (!status?.packages.isNullOrBlank()) Text(status?.packages.orEmpty(), color = Muted, fontSize = 11.sp)
                        OutlinedButton(onClick = { runAction("status") }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.Refresh, null)
                            Spacer(Modifier.width(8.dp))
                            Text("PERBARUI STATUS")
                        }
                    }
                }
                item {
                    PanelCard("PILIH PROFIL POV", "Pilih Drone Horizontal 1–5") {
                        (1..5).chunked(2).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                row.forEach { n ->
                                    val active = status?.active == n.toString()
                                    Button(
                                        onClick = { runAction("select", n) },
                                        enabled = !busy && status?.mode == "ON",
                                        modifier = Modifier.weight(1f).height(58.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (active) Accent else Color(0xFF202B3A),
                                            contentColor = if (active) Color.Black else Color.White
                                        )
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text("POV " + n, fontWeight = FontWeight.Bold)
                                            Text(if (active) "AKTIF" else "DRONE " + n, fontSize = 9.sp)
                                        }
                                    }
                                }
                                if (row.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                        Text(
                            if (status?.mode == "ON") "Pemasangan memakai paket modul dan pemeriksaan SHA-256 bawaan."
                            else "Aktifkan plugin Drone Horizontal menjadi ON di AxManager terlebih dahulu.",
                            color = Muted, fontSize = 11.sp
                        )
                    }
                }
                item {
                    PanelCard("LOG PROSES", "Respons terakhir") {
                        if (busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = Accent)
                        Text(message, color = if (isError) Color(0xFFFF8A8A) else Muted, fontSize = 12.sp)
                        if (isError) Text("Periksa izin root, status AxManager, dan lokasi plugin.", color = Muted, fontSize = 11.sp)
                    }
                }
                item {
                    Text("APK ini menjalankan patch.sh dari plugin AxManager. Tidak ada bypass anti-cheat.", color = Muted, fontSize = 10.sp)
                }
            }
        }
    }
}

@Composable
private fun PanelCard(title: String, subtitle: String, content: @Composable ColumnScope.() -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
            Text(subtitle, color = Muted, fontSize = 12.sp)
            content()
        }
    }
}

@Composable
private fun StatusLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Muted, fontSize = 12.sp)
        Text(value, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}
