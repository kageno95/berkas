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

data class DroneStatus(
    val mode: String = "OFF",
    val previous: String = "",
    val active: String = "",
    val expiry: String = "",
    val packageCount: String = "0",
    val packages: String = ""
) {
    companion object {
        fun parse(raw: String): DroneStatus {
            val lines = raw.replace("\r", "").split("\n")
            return DroneStatus(
                mode = lines.getOrNull(0).orEmpty().ifBlank { "OFF" },
                previous = lines.getOrNull(1).orEmpty(),
                active = lines.getOrNull(2).orEmpty(),
                expiry = lines.getOrNull(3).orEmpty(),
                packageCount = lines.getOrNull(4).orEmpty().ifBlank { "0" },
                packages = lines.getOrNull(5).orEmpty()
            )
        }
    }
}

private object AxManagerBridge {
    private const val SCRIPT = "/data/user_de/0/com.android.shell/axeron/plugins/cheos_drone_horizontal/patch.sh"

    fun run(action: String, selection: Int? = null): String {
        val args = when (action) {
            "status" -> "status"
            "off" -> "off"
            "select" -> {
                require(selection != null && selection in 1..5) { "Pilihan POV tidak valid." }
                "select $selection"
            }
            else -> error("Perintah tidak dikenal.")
        }
        val command = """
            P='$SCRIPT'
            if [ ! -f "\${'" ]; then
              echo "Plugin Drone tidak ditemukan di AxManager: $P" >&2
              exit 20
            fi
            exec sh "$P" $args
        """.trimIndent()
        val process = try {
            ProcessBuilder("su", "-c", command).redirectErrorStream(true).start()
        } catch (e: Exception) {
            throw IllegalStateException("Perintah root (su) tidak tersedia. Pastikan perangkat memakai KernelSU/Magisk.", e)
        }
        val output = process.inputStream.bufferedReader().use { it.readText() }
        if (!process.waitFor(100, TimeUnit.SECONDS)) {
            process.destroyForcibly()
            throw IllegalStateException("Waktu proses habis.")
        }
        if (process.exitValue() != 0) {
            throw IllegalStateException(output.ifBlank { "Perintah AxManager gagal (" + process.exitValue() + ")." })
        }
        return output.trim()
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { AXDroneApp() }
    }
}

@Composable
private fun AXDroneApp() {
    val scope = rememberCoroutineScope()
    var drone by remember { mutableStateOf<DroneStatus?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Hubungkan ke AxManager untuk membaca status POV.") }
    var error by remember { mutableStateOf(false) }
    var confirmOff by remember { mutableStateOf(false) }

    suspend fun refreshStatus() {
        val raw = withContext(Dispatchers.IO) { AxManagerBridge.run("status") }
        drone = DroneStatus.parse(raw)
    }

    fun execute(action: String, selection: Int? = null) {
        if (busy) return
        scope.launch {
            busy = true
            error = false
            message = when (action) {
                "select" -> "Memasang profil POV " + selection + "…"
                "off" -> "Menonaktifkan profil POV…"
                else -> "Memeriksa AxManager…"
            }
            try {
                val output = withContext(Dispatchers.IO) { AxManagerBridge.run(action, selection) }
                refreshStatus()
                message = output.ifBlank { "Perintah berhasil dijalankan." }
            } catch (e: Exception) {
                error = true
                message = e.message ?: "Gagal menjalankan perintah."
            } finally {
                busy = false
            }
        }
    }

    LaunchedEffect(Unit) {
        try {
            refreshStatus()
            message = "Terhubung ke plugin AxManager."
        } catch (e: Exception) {
            error = true
            message = e.message ?: "AxManager belum terhubung."
        }
    }

    if (confirmOff) {
        AlertDialog(
            onDismissRequest = { confirmOff = false },
            title = { Text("Matikan POV?") },
            text = { Text("Profil mini_patch akan dihapus dari folder data MLBB yang terdeteksi.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmOff = false
                    execute("off")
                }) { Text("MATIKAN", color = Color(0xFFFF7777)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmOff = false }) { Text("BATAL") }
            },
            containerColor = Panel,
            titleContentColor = Color.White,
            textContentColor = Muted
        )
    }

    MaterialTheme(colorScheme = darkColorScheme(
        background = Bg, surface = Panel, primary = Accent,
        onPrimary = Color(0xFF06110F), onBackground = Color.White, onSurface = Color.White
    )) {
        Scaffold(containerColor = Bg, bottomBar = {
            NavigationBar(containerColor = Panel) {
                NavigationBarItem(selected = true, onClick = {},
                    icon = { Icon(Icons.Default.Dashboard, null) }, label = { Text("POV", fontSize = 10.sp) })
                NavigationBarItem(selected = false, onClick = { execute("status") },
                    icon = { Icon(Icons.Default.Refresh, null) }, label = { Text("Refresh", fontSize = 10.sp) })
                NavigationBarItem(selected = false, onClick = { confirmOff = true },
                    icon = { Icon(Icons.Default.PowerSettingsNew, null) }, label = { Text("OFF", fontSize = 10.sp) })
            }
        }) { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(top = 22.dp, bottom = 24.dp)
            ) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("AX DRONE", color = Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                            Text("POV CONTROL", fontSize = 27.sp, fontWeight = FontWeight.Black)
                            Text("Native app • AxManager bridge", color = Muted, fontSize = 12.sp)
                        }
                        Surface(color = if (drone?.mode == "ON") Color(0xFF18332F) else Color(0xFF34252A),
                            shape = RoundedCornerShape(50)) {
                            Text(if (drone?.mode == "ON") "PLUGIN ON" else "PLUGIN OFF",
                                color = if (drone?.mode == "ON") Accent else Color(0xFFFF9999),
                                fontSize = 10.sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                        }
                    }
                }
                item {
                    SectionCard("STATUS PERANGKAT", "Koneksi root dan plugin AxManager") {
                        InfoLine("Plugin", drone?.mode ?: "Belum terhubung")
                        InfoLine("POV aktif", drone?.active?.takeIf { it.isNotBlank() }?.let { "Drone " + it } ?: "Belum dipasang")
                        InfoLine("POV tersimpan", drone?.previous?.takeIf { it.isNotBlank() }?.let { "Drone " + it } ?: "-")
                        InfoLine("Masa aktif", drone?.expiry?.ifBlank { "-" } ?: "-")
                        InfoLine("Folder MLBB", drone?.packageCount ?: "-")
                        if (!drone?.packages.isNullOrBlank()) Text(drone?.packages.orEmpty(), color = Muted, fontSize = 11.sp)
                        OutlinedButton(onClick = { execute("status") }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.Refresh, null)
                            Spacer(Modifier.width(8.dp))
                            Text("PERBARUI STATUS")
                        }
                    }
                }
                item {
                    SectionCard("PILIH PROFIL POV", "Pilih salah satu varian Drone Horizontal") {
                        (1..5).chunked(2).forEach { pair ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                pair.forEach { number ->
                                    val selected = drone?.active == number.toString()
                                    Button(
                                        onClick = { execute("select", number) },
                                        enabled = !busy && drone?.mode == "ON",
                                        modifier = Modifier.weight(1f).height(58.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (selected) Accent else Color(0xFF202B3A),
                                            contentColor = if (selected) Color.Black else Color.White,
                                            disabledContainerColor = Color(0xFF18212D),
                                            disabledContentColor = Muted
                                        )
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text("POV " + number, fontWeight = FontWeight.Bold)
                                            Text(if (selected) "AKTIF" else "DRONE " + number, fontSize = 9.sp)
                                        }
                                    }
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                        Text(
                            if (drone?.mode == "ON") "Memilih profil akan mengunduh paket, memverifikasi SHA-256, lalu memasangnya melalui plugin."
                            else "Aktifkan plugin Drone Horizontal menjadi ON di AxManager terlebih dahulu.",
                            color = Muted, fontSize = 11.sp
                        )
                    }
                }
                item {
                    SectionCard("LOG PROSES", "Respons terakhir dari AxManager") {
                        if (busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = Accent)
                        Text(message, color = if (error) Color(0xFFFF8A8A) else Muted, fontSize = 12.sp)
                        if (error) Text("Pastikan AxManager aktif, plugin Drone Horizontal terpasang, dan izin root diberikan.", color = Muted, fontSize = 11.sp)
                    }
                }
                item {
                    Text(
                        "Aplikasi memanggil patch.sh milik plugin AxManager. Paket POV mengikuti hash SHA-256 yang ditetapkan modul sumber; tidak ada bypass anti-cheat.",
                        color = Muted, fontSize = 10.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionCard(title: String, subtitle: String, content: @Composable ColumnScope.() -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = Panel),
        shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
            Text(subtitle, color = Muted, fontSize = 12.sp)
            content()
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Muted, fontSize = 12.sp)
        Text(value, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}
}P" ]; then
              echo "Plugin Drone tidak ditemukan di AxManager: \${'" >&2
              exit 20
            fi
            exec sh "$P" $args
        """.trimIndent()
        val process = try {
            ProcessBuilder("su", "-c", command).redirectErrorStream(true).start()
        } catch (e: Exception) {
            throw IllegalStateException("Perintah root (su) tidak tersedia. Pastikan perangkat memakai KernelSU/Magisk.", e)
        }
        val output = process.inputStream.bufferedReader().use { it.readText() }
        if (!process.waitFor(100, TimeUnit.SECONDS)) {
            process.destroyForcibly()
            throw IllegalStateException("Waktu proses habis.")
        }
        if (process.exitValue() != 0) {
            throw IllegalStateException(output.ifBlank { "Perintah AxManager gagal (" + process.exitValue() + ")." })
        }
        return output.trim()
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { AXDroneApp() }
    }
}

@Composable
private fun AXDroneApp() {
    val scope = rememberCoroutineScope()
    var drone by remember { mutableStateOf<DroneStatus?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Hubungkan ke AxManager untuk membaca status POV.") }
    var error by remember { mutableStateOf(false) }
    var confirmOff by remember { mutableStateOf(false) }

    suspend fun refreshStatus() {
        val raw = withContext(Dispatchers.IO) { AxManagerBridge.run("status") }
        drone = DroneStatus.parse(raw)
    }

    fun execute(action: String, selection: Int? = null) {
        if (busy) return
        scope.launch {
            busy = true
            error = false
            message = when (action) {
                "select" -> "Memasang profil POV " + selection + "…"
                "off" -> "Menonaktifkan profil POV…"
                else -> "Memeriksa AxManager…"
            }
            try {
                val output = withContext(Dispatchers.IO) { AxManagerBridge.run(action, selection) }
                refreshStatus()
                message = output.ifBlank { "Perintah berhasil dijalankan." }
            } catch (e: Exception) {
                error = true
                message = e.message ?: "Gagal menjalankan perintah."
            } finally {
                busy = false
            }
        }
    }

    LaunchedEffect(Unit) {
        try {
            refreshStatus()
            message = "Terhubung ke plugin AxManager."
        } catch (e: Exception) {
            error = true
            message = e.message ?: "AxManager belum terhubung."
        }
    }

    if (confirmOff) {
        AlertDialog(
            onDismissRequest = { confirmOff = false },
            title = { Text("Matikan POV?") },
            text = { Text("Profil mini_patch akan dihapus dari folder data MLBB yang terdeteksi.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmOff = false
                    execute("off")
                }) { Text("MATIKAN", color = Color(0xFFFF7777)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmOff = false }) { Text("BATAL") }
            },
            containerColor = Panel,
            titleContentColor = Color.White,
            textContentColor = Muted
        )
    }

    MaterialTheme(colorScheme = darkColorScheme(
        background = Bg, surface = Panel, primary = Accent,
        onPrimary = Color(0xFF06110F), onBackground = Color.White, onSurface = Color.White
    )) {
        Scaffold(containerColor = Bg, bottomBar = {
            NavigationBar(containerColor = Panel) {
                NavigationBarItem(selected = true, onClick = {},
                    icon = { Icon(Icons.Default.Dashboard, null) }, label = { Text("POV", fontSize = 10.sp) })
                NavigationBarItem(selected = false, onClick = { execute("status") },
                    icon = { Icon(Icons.Default.Refresh, null) }, label = { Text("Refresh", fontSize = 10.sp) })
                NavigationBarItem(selected = false, onClick = { confirmOff = true },
                    icon = { Icon(Icons.Default.PowerSettingsNew, null) }, label = { Text("OFF", fontSize = 10.sp) })
            }
        }) { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(top = 22.dp, bottom = 24.dp)
            ) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("AX DRONE", color = Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                            Text("POV CONTROL", fontSize = 27.sp, fontWeight = FontWeight.Black)
                            Text("Native app • AxManager bridge", color = Muted, fontSize = 12.sp)
                        }
                        Surface(color = if (drone?.mode == "ON") Color(0xFF18332F) else Color(0xFF34252A),
                            shape = RoundedCornerShape(50)) {
                            Text(if (drone?.mode == "ON") "PLUGIN ON" else "PLUGIN OFF",
                                color = if (drone?.mode == "ON") Accent else Color(0xFFFF9999),
                                fontSize = 10.sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                        }
                    }
                }
                item {
                    SectionCard("STATUS PERANGKAT", "Koneksi root dan plugin AxManager") {
                        InfoLine("Plugin", drone?.mode ?: "Belum terhubung")
                        InfoLine("POV aktif", drone?.active?.takeIf { it.isNotBlank() }?.let { "Drone " + it } ?: "Belum dipasang")
                        InfoLine("POV tersimpan", drone?.previous?.takeIf { it.isNotBlank() }?.let { "Drone " + it } ?: "-")
                        InfoLine("Masa aktif", drone?.expiry?.ifBlank { "-" } ?: "-")
                        InfoLine("Folder MLBB", drone?.packageCount ?: "-")
                        if (!drone?.packages.isNullOrBlank()) Text(drone?.packages.orEmpty(), color = Muted, fontSize = 11.sp)
                        OutlinedButton(onClick = { execute("status") }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.Refresh, null)
                            Spacer(Modifier.width(8.dp))
                            Text("PERBARUI STATUS")
                        }
                    }
                }
                item {
                    SectionCard("PILIH PROFIL POV", "Pilih salah satu varian Drone Horizontal") {
                        (1..5).chunked(2).forEach { pair ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                pair.forEach { number ->
                                    val selected = drone?.active == number.toString()
                                    Button(
                                        onClick = { execute("select", number) },
                                        enabled = !busy && drone?.mode == "ON",
                                        modifier = Modifier.weight(1f).height(58.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (selected) Accent else Color(0xFF202B3A),
                                            contentColor = if (selected) Color.Black else Color.White,
                                            disabledContainerColor = Color(0xFF18212D),
                                            disabledContentColor = Muted
                                        )
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text("POV " + number, fontWeight = FontWeight.Bold)
                                            Text(if (selected) "AKTIF" else "DRONE " + number, fontSize = 9.sp)
                                        }
                                    }
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                        Text(
                            if (drone?.mode == "ON") "Memilih profil akan mengunduh paket, memverifikasi SHA-256, lalu memasangnya melalui plugin."
                            else "Aktifkan plugin Drone Horizontal menjadi ON di AxManager terlebih dahulu.",
                            color = Muted, fontSize = 11.sp
                        )
                    }
                }
                item {
                    SectionCard("LOG PROSES", "Respons terakhir dari AxManager") {
                        if (busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = Accent)
                        Text(message, color = if (error) Color(0xFFFF8A8A) else Muted, fontSize = 12.sp)
                        if (error) Text("Pastikan AxManager aktif, plugin Drone Horizontal terpasang, dan izin root diberikan.", color = Muted, fontSize = 11.sp)
                    }
                }
                item {
                    Text(
                        "Aplikasi memanggil patch.sh milik plugin AxManager. Paket POV mengikuti hash SHA-256 yang ditetapkan modul sumber; tidak ada bypass anti-cheat.",
                        color = Muted, fontSize = 10.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionCard(title: String, subtitle: String, content: @Composable ColumnScope.() -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = Panel),
        shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
            Text(subtitle, color = Muted, fontSize = 12.sp)
            content()
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Muted, fontSize = 12.sp)
        Text(value, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}
}P" >&2
              exit 20
            fi
            exec sh "\${'" $args
        """.trimIndent()
        val process = try {
            ProcessBuilder("su", "-c", command).redirectErrorStream(true).start()
        } catch (e: Exception) {
            throw IllegalStateException("Perintah root (su) tidak tersedia. Pastikan perangkat memakai KernelSU/Magisk.", e)
        }
        val output = process.inputStream.bufferedReader().use { it.readText() }
        if (!process.waitFor(100, TimeUnit.SECONDS)) {
            process.destroyForcibly()
            throw IllegalStateException("Waktu proses habis.")
        }
        if (process.exitValue() != 0) {
            throw IllegalStateException(output.ifBlank { "Perintah AxManager gagal (" + process.exitValue() + ")." })
        }
        return output.trim()
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { AXDroneApp() }
    }
}

@Composable
private fun AXDroneApp() {
    val scope = rememberCoroutineScope()
    var drone by remember { mutableStateOf<DroneStatus?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Hubungkan ke AxManager untuk membaca status POV.") }
    var error by remember { mutableStateOf(false) }
    var confirmOff by remember { mutableStateOf(false) }

    suspend fun refreshStatus() {
        val raw = withContext(Dispatchers.IO) { AxManagerBridge.run("status") }
        drone = DroneStatus.parse(raw)
    }

    fun execute(action: String, selection: Int? = null) {
        if (busy) return
        scope.launch {
            busy = true
            error = false
            message = when (action) {
                "select" -> "Memasang profil POV " + selection + "…"
                "off" -> "Menonaktifkan profil POV…"
                else -> "Memeriksa AxManager…"
            }
            try {
                val output = withContext(Dispatchers.IO) { AxManagerBridge.run(action, selection) }
                refreshStatus()
                message = output.ifBlank { "Perintah berhasil dijalankan." }
            } catch (e: Exception) {
                error = true
                message = e.message ?: "Gagal menjalankan perintah."
            } finally {
                busy = false
            }
        }
    }

    LaunchedEffect(Unit) {
        try {
            refreshStatus()
            message = "Terhubung ke plugin AxManager."
        } catch (e: Exception) {
            error = true
            message = e.message ?: "AxManager belum terhubung."
        }
    }

    if (confirmOff) {
        AlertDialog(
            onDismissRequest = { confirmOff = false },
            title = { Text("Matikan POV?") },
            text = { Text("Profil mini_patch akan dihapus dari folder data MLBB yang terdeteksi.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmOff = false
                    execute("off")
                }) { Text("MATIKAN", color = Color(0xFFFF7777)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmOff = false }) { Text("BATAL") }
            },
            containerColor = Panel,
            titleContentColor = Color.White,
            textContentColor = Muted
        )
    }

    MaterialTheme(colorScheme = darkColorScheme(
        background = Bg, surface = Panel, primary = Accent,
        onPrimary = Color(0xFF06110F), onBackground = Color.White, onSurface = Color.White
    )) {
        Scaffold(containerColor = Bg, bottomBar = {
            NavigationBar(containerColor = Panel) {
                NavigationBarItem(selected = true, onClick = {},
                    icon = { Icon(Icons.Default.Dashboard, null) }, label = { Text("POV", fontSize = 10.sp) })
                NavigationBarItem(selected = false, onClick = { execute("status") },
                    icon = { Icon(Icons.Default.Refresh, null) }, label = { Text("Refresh", fontSize = 10.sp) })
                NavigationBarItem(selected = false, onClick = { confirmOff = true },
                    icon = { Icon(Icons.Default.PowerSettingsNew, null) }, label = { Text("OFF", fontSize = 10.sp) })
            }
        }) { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(top = 22.dp, bottom = 24.dp)
            ) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("AX DRONE", color = Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                            Text("POV CONTROL", fontSize = 27.sp, fontWeight = FontWeight.Black)
                            Text("Native app • AxManager bridge", color = Muted, fontSize = 12.sp)
                        }
                        Surface(color = if (drone?.mode == "ON") Color(0xFF18332F) else Color(0xFF34252A),
                            shape = RoundedCornerShape(50)) {
                            Text(if (drone?.mode == "ON") "PLUGIN ON" else "PLUGIN OFF",
                                color = if (drone?.mode == "ON") Accent else Color(0xFFFF9999),
                                fontSize = 10.sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                        }
                    }
                }
                item {
                    SectionCard("STATUS PERANGKAT", "Koneksi root dan plugin AxManager") {
                        InfoLine("Plugin", drone?.mode ?: "Belum terhubung")
                        InfoLine("POV aktif", drone?.active?.takeIf { it.isNotBlank() }?.let { "Drone " + it } ?: "Belum dipasang")
                        InfoLine("POV tersimpan", drone?.previous?.takeIf { it.isNotBlank() }?.let { "Drone " + it } ?: "-")
                        InfoLine("Masa aktif", drone?.expiry?.ifBlank { "-" } ?: "-")
                        InfoLine("Folder MLBB", drone?.packageCount ?: "-")
                        if (!drone?.packages.isNullOrBlank()) Text(drone?.packages.orEmpty(), color = Muted, fontSize = 11.sp)
                        OutlinedButton(onClick = { execute("status") }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.Refresh, null)
                            Spacer(Modifier.width(8.dp))
                            Text("PERBARUI STATUS")
                        }
                    }
                }
                item {
                    SectionCard("PILIH PROFIL POV", "Pilih salah satu varian Drone Horizontal") {
                        (1..5).chunked(2).forEach { pair ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                pair.forEach { number ->
                                    val selected = drone?.active == number.toString()
                                    Button(
                                        onClick = { execute("select", number) },
                                        enabled = !busy && drone?.mode == "ON",
                                        modifier = Modifier.weight(1f).height(58.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (selected) Accent else Color(0xFF202B3A),
                                            contentColor = if (selected) Color.Black else Color.White,
                                            disabledContainerColor = Color(0xFF18212D),
                                            disabledContentColor = Muted
                                        )
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text("POV " + number, fontWeight = FontWeight.Bold)
                                            Text(if (selected) "AKTIF" else "DRONE " + number, fontSize = 9.sp)
                                        }
                                    }
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                        Text(
                            if (drone?.mode == "ON") "Memilih profil akan mengunduh paket, memverifikasi SHA-256, lalu memasangnya melalui plugin."
                            else "Aktifkan plugin Drone Horizontal menjadi ON di AxManager terlebih dahulu.",
                            color = Muted, fontSize = 11.sp
                        )
                    }
                }
                item {
                    SectionCard("LOG PROSES", "Respons terakhir dari AxManager") {
                        if (busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = Accent)
                        Text(message, color = if (error) Color(0xFFFF8A8A) else Muted, fontSize = 12.sp)
                        if (error) Text("Pastikan AxManager aktif, plugin Drone Horizontal terpasang, dan izin root diberikan.", color = Muted, fontSize = 11.sp)
                    }
                }
                item {
                    Text(
                        "Aplikasi memanggil patch.sh milik plugin AxManager. Paket POV mengikuti hash SHA-256 yang ditetapkan modul sumber; tidak ada bypass anti-cheat.",
                        color = Muted, fontSize = 10.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionCard(title: String, subtitle: String, content: @Composable ColumnScope.() -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = Panel),
        shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
            Text(subtitle, color = Muted, fontSize = 12.sp)
            content()
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Muted, fontSize = 12.sp)
        Text(value, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}
}P" $args
        """.trimIndent()
        val process = try {
            ProcessBuilder("su", "-c", command).redirectErrorStream(true).start()
        } catch (e: Exception) {
            throw IllegalStateException("Perintah root (su) tidak tersedia. Pastikan perangkat memakai KernelSU/Magisk.", e)
        }
        val output = process.inputStream.bufferedReader().use { it.readText() }
        if (!process.waitFor(100, TimeUnit.SECONDS)) {
            process.destroyForcibly()
            throw IllegalStateException("Waktu proses habis.")
        }
        if (process.exitValue() != 0) {
            throw IllegalStateException(output.ifBlank { "Perintah AxManager gagal (" + process.exitValue() + ")." })
        }
        return output.trim()
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { AXDroneApp() }
    }
}

@Composable
private fun AXDroneApp() {
    val scope = rememberCoroutineScope()
    var drone by remember { mutableStateOf<DroneStatus?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Hubungkan ke AxManager untuk membaca status POV.") }
    var error by remember { mutableStateOf(false) }
    var confirmOff by remember { mutableStateOf(false) }

    suspend fun refreshStatus() {
        val raw = withContext(Dispatchers.IO) { AxManagerBridge.run("status") }
        drone = DroneStatus.parse(raw)
    }

    fun execute(action: String, selection: Int? = null) {
        if (busy) return
        scope.launch {
            busy = true
            error = false
            message = when (action) {
                "select" -> "Memasang profil POV " + selection + "…"
                "off" -> "Menonaktifkan profil POV…"
                else -> "Memeriksa AxManager…"
            }
            try {
                val output = withContext(Dispatchers.IO) { AxManagerBridge.run(action, selection) }
                refreshStatus()
                message = output.ifBlank { "Perintah berhasil dijalankan." }
            } catch (e: Exception) {
                error = true
                message = e.message ?: "Gagal menjalankan perintah."
            } finally {
                busy = false
            }
        }
    }

    LaunchedEffect(Unit) {
        try {
            refreshStatus()
            message = "Terhubung ke plugin AxManager."
        } catch (e: Exception) {
            error = true
            message = e.message ?: "AxManager belum terhubung."
        }
    }

    if (confirmOff) {
        AlertDialog(
            onDismissRequest = { confirmOff = false },
            title = { Text("Matikan POV?") },
            text = { Text("Profil mini_patch akan dihapus dari folder data MLBB yang terdeteksi.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmOff = false
                    execute("off")
                }) { Text("MATIKAN", color = Color(0xFFFF7777)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmOff = false }) { Text("BATAL") }
            },
            containerColor = Panel,
            titleContentColor = Color.White,
            textContentColor = Muted
        )
    }

    MaterialTheme(colorScheme = darkColorScheme(
        background = Bg, surface = Panel, primary = Accent,
        onPrimary = Color(0xFF06110F), onBackground = Color.White, onSurface = Color.White
    )) {
        Scaffold(containerColor = Bg, bottomBar = {
            NavigationBar(containerColor = Panel) {
                NavigationBarItem(selected = true, onClick = {},
                    icon = { Icon(Icons.Default.Dashboard, null) }, label = { Text("POV", fontSize = 10.sp) })
                NavigationBarItem(selected = false, onClick = { execute("status") },
                    icon = { Icon(Icons.Default.Refresh, null) }, label = { Text("Refresh", fontSize = 10.sp) })
                NavigationBarItem(selected = false, onClick = { confirmOff = true },
                    icon = { Icon(Icons.Default.PowerSettingsNew, null) }, label = { Text("OFF", fontSize = 10.sp) })
            }
        }) { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(top = 22.dp, bottom = 24.dp)
            ) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("AX DRONE", color = Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                            Text("POV CONTROL", fontSize = 27.sp, fontWeight = FontWeight.Black)
                            Text("Native app • AxManager bridge", color = Muted, fontSize = 12.sp)
                        }
                        Surface(color = if (drone?.mode == "ON") Color(0xFF18332F) else Color(0xFF34252A),
                            shape = RoundedCornerShape(50)) {
                            Text(if (drone?.mode == "ON") "PLUGIN ON" else "PLUGIN OFF",
                                color = if (drone?.mode == "ON") Accent else Color(0xFFFF9999),
                                fontSize = 10.sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                        }
                    }
                }
                item {
                    SectionCard("STATUS PERANGKAT", "Koneksi root dan plugin AxManager") {
                        InfoLine("Plugin", drone?.mode ?: "Belum terhubung")
                        InfoLine("POV aktif", drone?.active?.takeIf { it.isNotBlank() }?.let { "Drone " + it } ?: "Belum dipasang")
                        InfoLine("POV tersimpan", drone?.previous?.takeIf { it.isNotBlank() }?.let { "Drone " + it } ?: "-")
                        InfoLine("Masa aktif", drone?.expiry?.ifBlank { "-" } ?: "-")
                        InfoLine("Folder MLBB", drone?.packageCount ?: "-")
                        if (!drone?.packages.isNullOrBlank()) Text(drone?.packages.orEmpty(), color = Muted, fontSize = 11.sp)
                        OutlinedButton(onClick = { execute("status") }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.Refresh, null)
                            Spacer(Modifier.width(8.dp))
                            Text("PERBARUI STATUS")
                        }
                    }
                }
                item {
                    SectionCard("PILIH PROFIL POV", "Pilih salah satu varian Drone Horizontal") {
                        (1..5).chunked(2).forEach { pair ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                pair.forEach { number ->
                                    val selected = drone?.active == number.toString()
                                    Button(
                                        onClick = { execute("select", number) },
                                        enabled = !busy && drone?.mode == "ON",
                                        modifier = Modifier.weight(1f).height(58.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (selected) Accent else Color(0xFF202B3A),
                                            contentColor = if (selected) Color.Black else Color.White,
                                            disabledContainerColor = Color(0xFF18212D),
                                            disabledContentColor = Muted
                                        )
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text("POV " + number, fontWeight = FontWeight.Bold)
                                            Text(if (selected) "AKTIF" else "DRONE " + number, fontSize = 9.sp)
                                        }
                                    }
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                        Text(
                            if (drone?.mode == "ON") "Memilih profil akan mengunduh paket, memverifikasi SHA-256, lalu memasangnya melalui plugin."
                            else "Aktifkan plugin Drone Horizontal menjadi ON di AxManager terlebih dahulu.",
                            color = Muted, fontSize = 11.sp
                        )
                    }
                }
                item {
                    SectionCard("LOG PROSES", "Respons terakhir dari AxManager") {
                        if (busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = Accent)
                        Text(message, color = if (error) Color(0xFFFF8A8A) else Muted, fontSize = 12.sp)
                        if (error) Text("Pastikan AxManager aktif, plugin Drone Horizontal terpasang, dan izin root diberikan.", color = Muted, fontSize = 11.sp)
                    }
                }
                item {
                    Text(
                        "Aplikasi memanggil patch.sh milik plugin AxManager. Paket POV mengikuti hash SHA-256 yang ditetapkan modul sumber; tidak ada bypass anti-cheat.",
                        color = Muted, fontSize = 10.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionCard(title: String, subtitle: String, content: @Composable ColumnScope.() -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = Panel),
        shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
            Text(subtitle, color = Muted, fontSize = 12.sp)
            content()
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Muted, fontSize = 12.sp)
        Text(value, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}
