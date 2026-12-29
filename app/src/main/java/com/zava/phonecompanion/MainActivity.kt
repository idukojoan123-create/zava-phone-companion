package com.zava.phonecompanion

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.provider.MediaStore
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.content.Context
import java.util.Locale

private data class AppShortcut(val title: String, val packageName: String? = null, val action: String = "package")

class MainActivity : ComponentActivity() {
    private var tts: TextToSpeech? = null
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) tts?.language = Locale.getDefault()
        }
        setContent { ZavaHome(onSpeak = { speak(it) }) }
    }
    private fun speak(message: String) { tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "zava-reply") }
    override fun onDestroy() { tts?.shutdown(); super.onDestroy() }
}

@Composable
private fun ZavaHome(onSpeak: (String) -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("zava_local", Context.MODE_PRIVATE) }
    var note by remember { mutableStateOf(prefs.getString("note", "") ?: "") }
    var search by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Your phone companion is ready.") }
    var showNotes by remember { mutableStateOf(false) }
    val speech = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!spoken.isNullOrBlank()) {
            search = spoken
            status = "I heard: $spoken"
            handleCommand(context, spoken) { status = it }
        } else status = "I couldn't hear that clearly. Try again."
    }
    val shortcuts = listOf(
        AppShortcut("Camera", action = "camera"),
        AppShortcut("Photos", action = "photos"),
        AppShortcut("YouTube", "com.google.android.youtube"),
        AppShortcut("TikTok", "com.zhiliaoapp.musically"),
        AppShortcut("Chrome", "com.android.chrome"),
        AppShortcut("Maps", "com.google.android.apps.maps"),
        AppShortcut("Gmail", "com.google.android.gm"),
        AppShortcut("Calendar", "com.google.android.calendar"),
        AppShortcut("Clock", "com.google.android.deskclock"),
        AppShortcut("Files", "com.google.android.documentsui"),
        AppShortcut("Settings", action = "settings"),
        AppShortcut("Phone", action = "phone"),
        AppShortcut("Messages", "com.google.android.apps.messaging"),
        AppShortcut("WhatsApp", "com.whatsapp"),
        AppShortcut("Telegram", "org.telegram.messenger"),
        AppShortcut("Spotify", "com.spotify.music"),
        AppShortcut("Play Store", "com.android.vending")
    )
    val filtered = shortcuts.filter { it.title.contains(search, ignoreCase = true) }
    Column(
        modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF070B18), Color(0xFF111B35), Color(0xFF080B16)))).padding(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("ZAVA", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.width(8.dp))
            Text("PHONE COMPANION", color = Color(0xFF9BAAD0), fontSize = 10.sp, letterSpacing = 2.sp)
            Spacer(Modifier.weight(1f))
            Icon(Icons.Default.Bluetooth, contentDescription = "Device pairing coming later", tint = Color(0xFF8798C5))
        }
        Spacer(Modifier.height(20.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(Modifier.size(118.dp).background(Brush.radialGradient(listOf(Color(0xFF5B6CFF), Color(0xFF273A91), Color.Transparent)), CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.AutoAwesome, contentDescription = "ZAVA assistant", tint = Color.White, modifier = Modifier.size(45.dp))
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("How can I help?", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
        Text(status, color = Color(0xFFAAB7D5), fontSize = 13.sp)
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth().background(Color(0xFF17213A), RoundedCornerShape(18.dp)).padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            BasicTextField(value = search, onValueChange = { search = it }, modifier = Modifier.weight(1f), singleLine = true, textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 15.sp), decorationBox = { inner ->
                if (search.isEmpty()) Text("Search apps or the web…", color = Color(0xFF8290B2))
                inner()
            })
            IconButton(onClick = {
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Talk to ZAVA")
                }
                try { speech.launch(intent) } catch (_: Exception) { status = "Speech recognition isn't available on this phone." }
            }) { Icon(Icons.Default.Mic, contentDescription = "Voice input", tint = Color(0xFF9EACFF)) }
            IconButton(onClick = {
                if (search.isNotBlank()) {
                    val url = "https://www.google.com/search?q=" + Uri.encode(search)
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    status = "Opening real web results for: $search"
                }
            }) { Icon(Icons.Default.Search, contentDescription = "Search web", tint = Color.White) }
        }
        Spacer(Modifier.height(18.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("YOUR APPS", color = Color(0xFF9EACCF), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { showNotes = !showNotes }) { Text(if (showNotes) "Hide notes" else "Notes") }
        }
        if (showNotes) {
            Column(Modifier.fillMaxWidth().background(Color(0xFF17213A), RoundedCornerShape(16.dp)).padding(12.dp)) {
                BasicTextField(note, { note = it; prefs.edit().putString("note", it).apply() }, modifier = Modifier.fillMaxWidth().heightIn(min = 65.dp), textStyle = androidx.compose.ui.text.TextStyle(color = Color.White), decorationBox = { inner -> if (note.isEmpty()) Text("Write a note. It stays on this phone.", color = Color.Gray); inner() })
            }
            Spacer(Modifier.height(10.dp))
        }
        LazyVerticalGrid(columns = GridCells.Fixed(3), modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(filtered) { app ->
                Column(
                    Modifier.fillMaxWidth().background(Color(0xFF17213A), RoundedCornerShape(16.dp)).clickable {
                        launchShortcut(context, app) { status = it }
                    }.padding(vertical = 16.dp, horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(iconFor(app.title), contentDescription = null, tint = Color(0xFFB9C5FF), modifier = Modifier.size(25.dp))
                    Spacer(Modifier.height(8.dp))
                    Text(app.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
        Text("Some controls need Android permissions or a future native integration.", color = Color(0xFF7180A4), fontSize = 10.sp)
    }
}

private fun iconFor(title: String) = when (title) {
    "Camera" -> Icons.Default.CameraAlt
    "Photos" -> Icons.Default.PhotoLibrary
    "YouTube" -> Icons.Default.PlayCircle
    "TikTok" -> Icons.Default.MusicNote
    "Chrome" -> Icons.Default.Language
    "Maps" -> Icons.Default.Map
    "Gmail" -> Icons.Default.Mail
    "Calendar" -> Icons.Default.CalendarMonth
    "Clock" -> Icons.Default.AccessTime
    "Files" -> Icons.Default.Folder
    "Settings" -> Icons.Default.Settings
    "Phone" -> Icons.Default.Call
    "Messages" -> Icons.Default.Chat
    "WhatsApp", "Telegram" -> Icons.Default.Forum
    "Spotify" -> Icons.Default.Headphones
    else -> Icons.Default.Apps
}

private fun launchShortcut(context: Context, app: AppShortcut, report: (String) -> Unit) {
    try {
        val intent: Intent? = when (app.action) {
            "camera" -> Intent(MediaStore.ACTION_IMAGE_CAPTURE)
            "photos" -> Intent(Intent.ACTION_GET_CONTENT).setType("image/*")
            "settings" -> Intent(Settings.ACTION_SETTINGS)
            "phone" -> Intent(Intent.ACTION_DIAL)
            else -> context.packageManager.getLaunchIntentForPackage(app.packageName.orEmpty())
        }
        if (intent == null) report(app.title + " isn't installed or no compatible app was found.")
        else {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            report("Opening " + app.title + ".")
        }
    } catch (_: Exception) { report("Android couldn't open " + app.title + ".") }
}

private fun handleCommand(context: Context, command: String, report: (String) -> Unit) {
    val lower = command.lowercase(Locale.getDefault())
    when {
        lower.startsWith("open ") -> {
            val target = lower.removePrefix("open ").trim()
            val packageName = mapOf("youtube" to "com.google.android.youtube", "tiktok" to "com.zhiliaoapp.musically", "chrome" to "com.android.chrome", "whatsapp" to "com.whatsapp", "telegram" to "org.telegram.messenger")[target]
            val intent: Intent? = if (target == "settings") Intent(Settings.ACTION_SETTINGS) else packageName?.let { context.packageManager.getLaunchIntentForPackage(it) }
            if (intent != null) context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) else report("I couldn't find that app. Use the app grid to open supported apps.")
        }
        lower.startsWith("search ") -> {
            val query = command.substringAfter("search ", "")
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(query)))
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
        else -> report("I can open supported apps or search the web. Full conversational AI and deeper phone controls need a secure backend and Android permissions.")
    }
}
