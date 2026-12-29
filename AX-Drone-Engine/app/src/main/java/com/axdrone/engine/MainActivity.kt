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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Bg = Color(0xFF090D14)
private val Panel = Color(0xFF141C28)
private val Accent = Color(0xFF58D6C5)
private val Muted = Color(0xFF91A0B4)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { AXDroneApp() }
    }
}

@Composable
private fun AXDroneApp() {
    var zoom by remember { mutableFloatStateOf(2f) }
    var status by remember { mutableStateOf("Belum ada modul visual yang dipasang") }

    MaterialTheme(colorScheme = darkColorScheme(
        background = Bg, surface = Panel, primary = Accent,
        onPrimary = Color(0xFF06110F), onBackground = Color.White, onSurface = Color.White
    )) {
        Scaffold(containerColor = Bg, bottomBar = {
            NavigationBar(containerColor = Panel) {
                listOf("Home" to Icons.Default.Dashboard, "Profiles" to Icons.Default.Tune,
                    "Tools" to Icons.Default.Build, "Logs" to Icons.Default.ReceiptLong).forEach {
                    NavigationBarItem(selected = it.first == "Home", onClick = {},
                        icon = { Icon(it.second, contentDescription = it.first) },
                        label = { Text(it.first, fontSize = 10.sp) })
                }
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
                            Text("ENGINE", fontSize = 30.sp, fontWeight = FontWeight.Black)
                            Text("Standalone control center • v0.1.0", color = Muted, fontSize = 12.sp)
                        }
                        Surface(color = Color(0xFF18332F), shape = RoundedCornerShape(50)) {
                            Text("SAFE MODE", color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                        }
                    }
                }
                item {
                    SectionCard("GAME COMPATIBILITY", "Pemeriksaan aplikasi target") {
                        InfoLine("Package", "com.mobile.legends")
                        InfoLine("Game detected", "Belum diperiksa")
                        InfoLine("Build target", "2.2.38 (referensi modul)")
                        Text("Versi game belum diverifikasi.", color = Muted, fontSize = 11.sp)
                    }
                }
                item {
                    SectionCard("DRONE PROFILE", "Kontrol profil visual lokal") {
                        Text("Zoom preset", color = Muted, fontSize = 12.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            listOf(1.5f, 2f, 3f, 4f, 5f).forEach { value ->
                                val active = zoom == value
                                Surface(onClick = { zoom = value },
                                    color = if (active) Accent else Color(0xFF202B3A),
                                    shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f)) {
                                    Text("\${value}x", color = if (active) Color.Black else Color.White,
                                        fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 12.dp),
                                        textAlign = TextAlign.Center)
                                }
                            }
                        }
                        InfoLine("Selected profile", "\${zoom}x • Horizontal")
                        Text("Preset ini hanya preferensi UI dan belum mengubah kamera atau file game.",
                            color = Muted, fontSize = 11.sp)
                    }
                }
                item {
                    SectionCard("MODULE MANAGER", "Import dan validasi paket") {
                        InfoLine("Module source", "Belum dipilih")
                        InfoLine("Integrity", "Belum diperiksa")
                        Button(onClick = { status = "Import ZIP belum diaktifkan pada build awal." },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color.Black)) {
                            Icon(Icons.Default.FolderOpen, null)
                            Spacer(Modifier.width(8.dp))
                            Text("IMPORT MODULE ZIP")
                        }
                        Text(status, color = Muted, fontSize = 11.sp)
                    }
                }
                item {
                    SectionCard("BACKUP & RECOVERY", "Perlindungan sebelum perubahan") {
                        InfoLine("Backup status", "Belum ada backup")
                        InfoLine("Restore point", "Tidak tersedia")
                        Text("Backup/restore belum diaktifkan.", color = Muted, fontSize = 11.sp)
                    }
                }
                item {
                    SectionCard("SAFETY", "Batas kemampuan versi awal") {
                        Bullet("Tidak menjalankan skrip atau binary dari ZIP secara otomatis.")
                        Bullet("Tidak melakukan bypass anti-cheat atau menyamarkan modifikasi.")
                        Bullet("Memvalidasi isi arsip sebelum integrasi.")
                        Bullet("Menyediakan log dan rollback untuk perubahan yang didukung.")
                    }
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

@Composable
private fun Bullet(text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("•", color = Accent)
        Text(text, color = Color.White, fontSize = 12.sp)
    }
}
