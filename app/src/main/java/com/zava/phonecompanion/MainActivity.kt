package com.zava.phonecompanion

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.provider.MediaStore
import android.provider.Settings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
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
import androidx.compose.ui.viewinterop.AndroidView
import android.content.pm.PackageManager
import java.util.Locale

private data class AppShortcut(val title: String, val packageName: String? = null, val action: String = "package")

private val zavaApps = listOf(
    AppShortcut("Camera", action = "camera"),
    AppShortcut("Photos", action = "photos"),
    AppShortcut("Settings", action = "settings"),
    AppShortcut("Phone", action = "phone")
)

private val bg = Color(0xFF080D19)
private val panel = Color(0xFF121D31)
private val muted = Color(0xFF9AAAC5)
private val accent = Color(0xFF8FA7FF)

class MainActivity : ComponentActivity() {
    private var tts: TextToSpeech? = null
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) tts?.language = Locale.getDefault()
        }
        setContent { ZavaHome(onSpeak = { speak(it) }) }
    }
    private fun speak(message: String) {
        tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "zava-reply")
    }
    override fun onDestroy() {
        tts?.shutdown()
        super.onDestroy()
    }
}

@Composable
private fun ZavaHome(onSpeak: (String) -> Unit) {
    val context = LocalContext.current
    val pulse = rememberInfiniteTransition(label = "zava-pulse")
    val orbScale by pulse.animateFloat(initialValue = 0.94f, targetValue = 1.08f, animationSpec = infiniteRepeatable(animation = tween(1500, easing = FastOutSlowInEasing), repeatMode = RepeatMode.Reverse), label = "orb-scale")
    val orbGlow by pulse.animateFloat(initialValue = 0.28f, targetValue = 0.72f, animationSpec = infiniteRepeatable(animation = tween(1500, easing = FastOutSlowInEasing), repeatMode = RepeatMode.Reverse), label = "orb-glow")
    val prefs = remember { context.getSharedPreferences("zava_local", Context.MODE_PRIVATE) }
    var note by remember { mutableStateOf(prefs.getString("note", "") ?: "") }
    var search by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Ready when you are.") }
    var showNotes by remember { mutableStateOf(false) }
    var showBrowser by remember { mutableStateOf(false) }
    var webQuery by remember { mutableStateOf("https://www.google.com") }
    val speech = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!spoken.isNullOrBlank()) {
            search = spoken
            val lower = spoken.lowercase(Locale.getDefault()).trim()
            when {
                lower.startsWith("search ") -> {
                    webQuery = "https://www.google.com/search?q=" + Uri.encode(spoken.substringAfter("search "))
                    showBrowser = true
                    status = "Searching the web…"
                }
                lower.startsWith("open ") -> handleOpen(context, lower.removePrefix("open ").trim()) { status = it }
                lower.startsWith("call ") -> {
                    val number = spoken.substringAfter("call ").trim()
                    if (number.isBlank()) status = "Say call followed by a phone number."
                    else try {
                        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(number))))
                        status = "Opening the dialer. Review the number before calling."
                    } catch (_: Exception) { status = "Couldn't open the phone dialer." }
                }
                lower.startsWith("set alarm") || lower.startsWith("alarm") -> {
                    val time = Regex("(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?").find(lower)
                    try {
                        val intent = Intent(android.provider.AlarmClock.ACTION_SET_ALARM)
                            .putExtra(android.provider.AlarmClock.EXTRA_MESSAGE, "ZAVA alarm")
                            .putExtra(android.provider.AlarmClock.EXTRA_SKIP_UI, false)
                        if (time != null) {
                            var hour = time.groupValues[1].toInt().coerceIn(0, 23)
                            val minute = time.groupValues[2].ifBlank { "0" }.toInt().coerceIn(0, 59)
                            if (time.groupValues[3] == "pm" && hour < 12) hour += 12
                            if (time.groupValues[3] == "am" && hour == 12) hour = 0
                            intent.putExtra(android.provider.AlarmClock.EXTRA_HOUR, hour)
                            intent.putExtra(android.provider.AlarmClock.EXTRA_MINUTES, minute)
                        }
                        context.startActivity(intent)
                        status = if (time == null) "Opening alarm setup." else "Review and save your alarm in Clock."
                    } catch (_: Exception) { status = "Couldn't open the alarm app." }
                }
                else -> {
                    status = "Opening your ZAVA assistant in Telegram…"
                    openZavaBot(context) { status = it }
                }
            }
        } else status = "I couldn't hear that clearly. Try again."
    }

    val allApps = remember { (loadInstalledApps(context) + zavaApps).distinctBy { it.title.lowercase(Locale.getDefault()) } }
    val filtered = allApps.filter { it.title.contains(search, ignoreCase = true) }
    BackHandler(enabled = showBrowser) { showBrowser = false }

    if (showBrowser) {
        Column(Modifier.fillMaxSize().background(bg)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { showBrowser = false }) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Text("ZAVA WEB", color = Color.White, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { webQuery = "https://www.google.com"; }) {
                    Icon(Icons.Default.Home, contentDescription = "Home", tint = accent)
                }
            }
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        webViewClient = WebViewClient()
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        loadUrl(webQuery)
                    }
                },
                update = { view -> if (view.url != webQuery) view.loadUrl(webQuery) }
            )
        }
        return
    }

    Column(
        modifier = Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF070B14), Color(0xFF101B2D), Color(0xFF080D19))))
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("ZAVA", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp)
                Text("YOUR PHONE. YOUR ASSISTANT.", color = muted, fontSize = 9.sp, letterSpacing = 1.4.sp)
            }
            Spacer(Modifier.weight(1f))
            Row(
                Modifier.background(Color(0xFF17243A), RoundedCornerShape(30.dp)).padding(horizontal = 11.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(Modifier.size(7.dp).background(Color(0xFF62E6B1), CircleShape))
                Text("READY", color = Color(0xFFB7C8E8), fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            }
        }

        Spacer(Modifier.height(18.dp))
        Column(
            Modifier.fillMaxWidth()
                .background(Brush.linearGradient(listOf(Color(0xFF182B50), Color(0xFF111A31), Color(0xFF251B49))), RoundedCornerShape(26.dp))
                .padding(horizontal = 17.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(contentAlignment = Alignment.Center) {
                Box(Modifier.size(112.dp).background(Color(0xFF536DCE).copy(alpha = orbGlow), CircleShape))
                Box(
                    Modifier.size(88.dp * orbScale).background(
                        Brush.radialGradient(listOf(Color(0xFFE0E7FF), Color(0xFF8297FF), Color(0xFF5548B8), Color(0xFF263B75))),
                        CircleShape
                    ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = "ZAVA assistant", tint = Color.White, modifier = Modifier.size(37.dp))
                }
            }
            Spacer(Modifier.height(10.dp))
            Text("YOUR AI COMPANION", color = Color(0xFF9EAEFF), fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            Spacer(Modifier.height(4.dp))
            Text("Hello. I'm ZAVA.", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 21.sp)
            Spacer(Modifier.height(4.dp))
            Text(status, color = muted, fontSize = 12.sp)
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                repeat(5) { i ->
                    val heights = listOf(7, 13, 18, 11, 6)
                    Box(Modifier.width(4.dp).height((heights[i] * orbScale).dp).background(Color(0xFF9BAAFF), CircleShape))
                }
                Spacer(Modifier.width(3.dp))
                Text("VOICE • SEARCH • PHONE TOOLS", color = Color(0xFFB8C6E6), fontSize = 8.sp, letterSpacing = 1.sp)
            }
        }

        Spacer(Modifier.height(14.dp))
        Text("YOUR SHORTCUTS", color = Color(0xFF879BC2), fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.7.sp)
        Spacer(Modifier.height(7.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            ActionTile("Talk to ZAVA", "Your Telegram AI", Icons.Default.Forum, Modifier.weight(1f)) {
                openZavaBot(context) { status = it }
            }
            ActionTile("Search web", "Live Google results", Icons.Default.Language, Modifier.weight(1f)) {
                webQuery = if (search.isBlank()) "https://www.google.com" else "https://www.google.com/search?q=" + Uri.encode(search)
                showBrowser = true
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(
            Modifier.fillMaxWidth().background(panel, RoundedCornerShape(16.dp)).padding(start = 13.dp, end = 4.dp, top = 3.dp, bottom = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Search, contentDescription = null, tint = muted, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(8.dp))
            Box(Modifier.weight(1f)) {
                if (search.isEmpty()) Text("Ask, find an app, or search…", color = Color(0xFF71829F), fontSize = 13.sp)
                BasicTextField(
                    value = search,
                    onValueChange = { search = it },
                    singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 14.sp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            IconButton(onClick = {
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Talk to ZAVA")
                }
                try { speech.launch(intent) } catch (_: Exception) { status = "Speech recognition isn't available on this phone." }
            }) { Icon(Icons.Default.Mic, contentDescription = "Voice input", tint = accent) }
            IconButton(onClick = {
                webQuery = if (search.isBlank()) "https://www.google.com" else "https://www.google.com/search?q=" + Uri.encode(search)
                showBrowser = true
            }) { Icon(Icons.Default.ArrowForward, contentDescription = "Search", tint = Color.White) }
        }

        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("APP LIBRARY", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Text("${filtered.size} apps available on this phone", color = muted, fontSize = 10.sp)
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { showNotes = !showNotes }) {
                Icon(Icons.Default.EditNote, contentDescription = null, tint = accent, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (showNotes) "Close notes" else "Notes", color = accent, fontSize = 12.sp)
            }
        }
        if (showNotes) {
            Column(Modifier.fillMaxWidth().background(panel, RoundedCornerShape(14.dp)).padding(12.dp)) {
                BasicTextField(
                    value = note,
                    onValueChange = { note = it; prefs.edit().putString("note", it).apply() },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 55.dp),
                    textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 14.sp),
                    decorationBox = { inner -> if (note.isEmpty()) Text("Write a note. It stays on this phone.", color = muted); inner() }
                )
            }
            Spacer(Modifier.height(8.dp))
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            items(filtered) { app ->
                Column(
                    Modifier.fillMaxWidth().background(panel, RoundedCornerShape(15.dp))
                        .clickable { launchShortcut(context, app) { status = it } }
                        .padding(vertical = 13.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(iconFor(app.title), contentDescription = null, tint = accent, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.height(6.dp))
                    Text(app.title, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                }
            }
        }
        Text("Apps open only when installed. Web search uses your internet connection.", color = Color(0xFF74849F), fontSize = 9.sp)
    }
}

@Composable
private fun ActionTile(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier.background(Color(0xFF17243A), RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(23.dp))
        Spacer(Modifier.width(8.dp))
        Column {
            Text(title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = muted, fontSize = 9.sp)
        }
    }
}

private fun loadInstalledApps(context: Context): List<AppShortcut> {
    return try {
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        context.packageManager.queryIntentActivities(launcherIntent, 0)
            .mapNotNull { resolve ->
                val packageName = resolve.activityInfo?.packageName ?: return@mapNotNull null
                if (packageName == context.packageName) return@mapNotNull null
                val label = resolve.loadLabel(context.packageManager)?.toString()?.trim().orEmpty()
                if (label.isBlank()) null else AppShortcut(label, packageName)
            }
            .distinctBy { it.packageName }
            .sortedBy { it.title.lowercase(Locale.getDefault()) }
    } catch (_: Exception) {
        emptyList()
    }
}

private fun openZavaBot(context: Context, report: (String) -> Unit) {
    try {
        val uri = Uri.parse("https://t.me/ZavaTradeAI2026Bot")
        val telegramIntent = Intent(Intent.ACTION_VIEW, uri).setPackage("org.telegram.messenger")
        telegramIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(telegramIntent)
        } catch (_: Exception) {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        report("Opening your existing ZAVA AI bot in Telegram.")
    } catch (_: Exception) {
        report("Couldn't open Telegram. Please install Telegram and try again.")
    }
}

private fun iconFor(title: String) = when (title) {
    "Camera" -> Icons.Default.CameraAlt
    "Photos" -> Icons.Default.PhotoLibrary
    "YouTube" -> Icons.Default.PlayCircle
    "TikTok", "CapCut" -> Icons.Default.Movie
    "Chrome" -> Icons.Default.Language
    "Maps" -> Icons.Default.Map
    "Gmail" -> Icons.Default.Mail
    "Calendar" -> Icons.Default.CalendarMonth
    "Clock" -> Icons.Default.AccessTime
    "Files", "Google Drive" -> Icons.Default.Folder
    "Settings" -> Icons.Default.Settings
    "Phone" -> Icons.Default.Call
    "Messages", "Messenger" -> Icons.Default.Chat
    "WhatsApp", "Telegram" -> Icons.Default.Forum
    "Spotify" -> Icons.Default.Headphones
    "Instagram", "Facebook", "X", "Snapchat" -> Icons.Default.Groups
    "Netflix", "Prime Video" -> Icons.Default.Tv
    "ChatGPT", "Gemini" -> Icons.Default.AutoAwesome
    "Notes" -> Icons.Default.EditNote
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
    } catch (_: Exception) {
        report("Android couldn't open " + app.title + ".")
    }
}

private fun handleOpen(context: Context, target: String, report: (String) -> Unit) {
    val app = (loadInstalledApps(context) + zavaApps).firstOrNull { it.title.equals(target, ignoreCase = true) }
    if (app != null) launchShortcut(context, app, report)
    else if (target == "zava" || target == "zava bot" || target == "assistant") openZavaBot(context, report)
    else report("I couldn't find that app. Search its name in the app list.")
}
