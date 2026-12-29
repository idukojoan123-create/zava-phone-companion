package com.zava.phonecompanion

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.MediaStore
import android.provider.Settings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import java.util.Locale

private data class AppShortcut(val title: String, val packageName: String? = null, val action: String = "package")
private enum class Page { HOME, APPS, TOOLS, NOTES, ASSISTANT, SETTINGS }
private val bg = Color(0xFF080D19)
private val panel = Color(0xFF121D31)
private val muted = Color(0xFF9AAAC5)
private val accent = Color(0xFF9AAEFF)

class MainActivity : ComponentActivity() {
    private var tts: TextToSpeech? = null
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this) { status -> if (status == TextToSpeech.SUCCESS) tts?.language = Locale.getDefault() }
        setContent { ZavaApp(onSpeak = { tts?.speak(it, TextToSpeech.QUEUE_FLUSH, null, "zava-reply") }) }
    }
    override fun onDestroy() { tts?.shutdown(); super.onDestroy() }
}

@Composable
private fun ZavaApp(onSpeak: (String) -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("zava_local", Context.MODE_PRIVATE) }
    var page by remember { mutableStateOf(Page.HOME) }
    var query by remember { mutableStateOf("") }
    var note by remember { mutableStateOf(prefs.getString("note", "") ?: "") }
    var status by remember { mutableStateOf("Ready when you are.") }
    var webQuery by remember { mutableStateOf("https://www.google.com") }
    var showBrowser by remember { mutableStateOf(false) }
    var calculator by remember { mutableStateOf("") }
    val pulse = rememberInfiniteTransition(label = "orb")
    val scale by pulse.animateFloat(0.94f, 1.06f, infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pulse")
    val apps = remember { loadInstalledApps(context) }
    val filtered = apps.filter { it.title.contains(query, true) }
    val speech = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (spoken.isNullOrBlank()) status = "I couldn't hear that clearly. Try again."
        else {
            query = spoken
            val lower = spoken.lowercase(Locale.getDefault()).trim()
            when {
                lower.startsWith("search ") -> { webQuery = "https://www.google.com/search?q=" + Uri.encode(spoken.substringAfter("search ")); showBrowser = true; status = "Searching the web." }
                lower.startsWith("open ") -> launchNamedApp(context, lower.removePrefix("open ").trim()) { status = it }
                lower.startsWith("call ") -> {
                    val n = spoken.substringAfter("call ").trim()
                    try { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(n)))); status = "Review the number in your dialer before calling." }
                    catch (_: Exception) { status = "Couldn't open the dialer." }
                }
                lower.startsWith("alarm") || lower.startsWith("set alarm") -> {
                    try { context.startActivity(Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_SKIP_UI, false)); status = "Set and save your alarm in Clock." }
                    catch (_: Exception) { status = "Clock app unavailable." }
                }
                lower.startsWith("timer") -> {
                    try { context.startActivity(Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH, 60).putExtra(AlarmClock.EXTRA_SKIP_UI, false)); status = "Opening timer." }
                    catch (_: Exception) { status = "Timer app unavailable." }
                }
                else -> { page = Page.ASSISTANT; status = "Open your connected ZAVA assistant in Telegram to continue." }
            }
        }
    }
    fun startVoice() {
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Talk to ZAVA")
        }
        try { speech.launch(i) } catch (_: Exception) { status = "Speech recognition isn't available on this phone." }
    }
    BackHandler(enabled = showBrowser || page != Page.HOME) {
        if (showBrowser) showBrowser = false else page = Page.HOME
    }

    if (showBrowser) {
        Column(Modifier.fillMaxSize().background(bg)) {
            Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { showBrowser = false }) { Icon(Icons.Default.ArrowBack, null, tint = Color.White) }
                Text("ZAVA WEB", color = Color.White, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { webQuery = "https://www.google.com" }) { Icon(Icons.Default.Home, null, tint = accent) }
            }
            AndroidView(factory = { ctx -> WebView(ctx).apply { webViewClient = WebViewClient(); settings.javaScriptEnabled = true; settings.domStorageEnabled = true; loadUrl(webQuery) } }, modifier = Modifier.fillMaxSize(), update = { view -> if (view.url != webQuery) view.loadUrl(webQuery) })
        }
        return
    }

    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF070B14), Color(0xFF101B2D), bg)))) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("ZAVA", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp)
                Text("YOUR PHONE. YOUR ASSISTANT.", color = muted, fontSize = 9.sp, letterSpacing = 1.2.sp)
            }
            Spacer(Modifier.weight(1f))
            Text("READY", color = Color(0xFF91E8C0), fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
        when (page) {
            Page.HOME -> HomePage(status, scale, onVoice = { startVoice() }, onAssistant = { page = Page.ASSISTANT }, onSearch = { webQuery = if (query.isBlank()) "https://www.google.com" else "https://www.google.com/search?q=" + Uri.encode(query); showBrowser = true }, query = query, onQuery = { query = it }, onApps = { page = Page.APPS }, onTools = { page = Page.TOOLS }, onNotes = { page = Page.NOTES }, onOpenApp = { a -> launchShortcut(context, a) { status = it } })
            Page.APPS -> AppsPage(filtered, query, { query = it }, { a -> launchShortcut(context, a) { status = it } })
            Page.TOOLS -> ToolsPage(
                onAlarm = { try { context.startActivity(Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_SKIP_UI, false)) } catch (_: Exception) { status = "Clock app unavailable." } },
                onTimer = { try { context.startActivity(Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH, 300).putExtra(AlarmClock.EXTRA_SKIP_UI, false)) } catch (_: Exception) { status = "Timer app unavailable." } },
                onCalendar = { try { context.startActivity(Intent(Intent.ACTION_VIEW, CalendarContract.CONTENT_URI)) } catch (_: Exception) { status = "Calendar app unavailable." } },
                onCalculator = { page = Page.TOOLS; calculator = if (calculator.isBlank()) "0" else calculator },
                onCamera = { launchShortcut(context, AppShortcut("Camera", action = "camera")) { status = it } },
                onPhotos = { launchShortcut(context, AppShortcut("Photos", action = "photos")) { status = it } },
                onPhone = { try { context.startActivity(Intent(Intent.ACTION_DIAL)) } catch (_: Exception) { status = "Dialer unavailable." } },
                onWeb = { webQuery = "https://www.google.com"; showBrowser = true },
                calculator = calculator, onCalculatorChange = { calculator = it }, onSpeak = onSpeak
            )
            Page.NOTES -> NotesPage(note, { note = it; prefs.edit().putString("note", it).apply() })
            Page.ASSISTANT -> AssistantPage(status) { openZavaBot(context) { status = it } }
            Page.SETTINGS -> SettingsPage(onSystemSettings = { try { context.startActivity(Intent(Settings.ACTION_SETTINGS)) } catch (_: Exception) {} }, onVoice = { startVoice() })
        }
        Spacer(Modifier.weight(1f, fill = false))
        NavigationBar(containerColor = Color(0xFF0B1323), contentColor = accent) {
            listOf(Triple(Page.HOME, "Home", Icons.Default.Home), Triple(Page.APPS, "Apps", Icons.Default.Apps), Triple(Page.TOOLS, "Tools", Icons.Default.Build), Triple(Page.NOTES, "Notes", Icons.Default.EditNote), Triple(Page.SETTINGS, "Settings", Icons.Default.Settings)).forEach { (p, label, icon) ->
                NavigationBarItem(selected = page == p, onClick = { page = p }, icon = { Icon(icon, contentDescription = label) }, label = { Text(label, fontSize = 10.sp) }, colors = NavigationBarItemDefaults.colors(selectedIconColor = accent, selectedTextColor = Color.White, indicatorColor = Color(0xFF1B2B4A), unselectedIconColor = muted, unselectedTextColor = muted))
            }
        }
    }
}

@Composable
private fun HomePage(status: String, scale: Float, onVoice: () -> Unit, onAssistant: () -> Unit, onSearch: () -> Unit, query: String, onQuery: (String) -> Unit, onApps: () -> Unit, onTools: () -> Unit, onNotes: () -> Unit, onOpenApp: (AppShortcut) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFF182B50), Color(0xFF111A31), Color(0xFF251B49))), RoundedCornerShape(25.dp)).padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(104.dp).background(Color(0xFF657BDE).copy(alpha = 0.32f), CircleShape), contentAlignment = Alignment.Center) {
                Box(Modifier.size(78.dp * scale).background(Brush.radialGradient(listOf(Color(0xFFE4E9FF), Color(0xFF8297FF), Color(0xFF44399F))), CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.AutoAwesome, null, tint = Color.White, modifier = Modifier.size(34.dp))
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("YOUR AI COMPANION", color = accent, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            Text("Hello. I'm ZAVA.", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
            Text(status, color = muted, fontSize = 11.sp)
            Spacer(Modifier.height(12.dp))
            Button(onClick = onVoice, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF536AC3)), shape = RoundedCornerShape(24.dp)) {
                Icon(Icons.Default.Mic, null); Spacer(Modifier.width(7.dp)); Text("Talk to ZAVA")
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            HomeTile("AI Assistant", "Telegram connection", Icons.Default.Forum, Modifier.weight(1f), onAssistant)
            HomeTile("Web search", "Search online", Icons.Default.Language, Modifier.weight(1f), onSearch)
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth().background(panel, RoundedCornerShape(15.dp)).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Search, null, tint = muted)
            BasicTextField(query, onQuery, Modifier.weight(1f).padding(10.dp), singleLine = true, textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 14.sp), decorationBox = { inner -> if (query.isEmpty()) Text("Find an app or search the web", color = muted, fontSize = 12.sp); inner() })
            IconButton(onClick = onSearch) { Icon(Icons.Default.ArrowForward, null, tint = accent) }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            HomeTile("App library", "All installed apps", Icons.Default.Apps, Modifier.weight(1f), onApps)
            HomeTile("Phone tools", "Alarms, timer, more", Icons.Default.Build, Modifier.weight(1f), onTools)
            HomeTile("My notes", "Saved on this phone", Icons.Default.EditNote, Modifier.weight(1f), onNotes)
        }
        Spacer(Modifier.height(14.dp))
        Text("QUICK LAUNCH", color = muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        Spacer(Modifier.height(7.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(AppShortcut("Camera", action = "camera"), AppShortcut("Photos", action = "photos"), AppShortcut("Phone", action = "phone"), AppShortcut("Settings", action = "settings")).forEach { a ->
                Column(Modifier.weight(1f).background(panel, RoundedCornerShape(13.dp)).clickable { onOpenApp(a) }.padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(appIcon(a.title), null, tint = accent); Spacer(Modifier.height(4.dp)); Text(a.title, color = Color.White, fontSize = 10.sp)
                }
            }
        }
    }
}

@Composable
private fun HomeTile(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Row(modifier.background(Color(0xFF17243A), RoundedCornerShape(15.dp)).clickable { onClick() }.padding(11.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = accent, modifier = Modifier.size(22.dp)); Spacer(Modifier.width(7.dp))
        Column { Text(title, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold); Text(subtitle, color = muted, fontSize = 8.sp) }
    }
}

@Composable
private fun AppsPage(apps: List<AppShortcut>, query: String, onQuery: (String) -> Unit, onOpen: (AppShortcut) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Text("APP LIBRARY", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text("${apps.size} apps found on this phone", color = muted, fontSize = 11.sp)
        BasicTextField(query, onQuery, Modifier.fillMaxWidth().padding(vertical = 12.dp).background(panel, RoundedCornerShape(12.dp)).padding(13.dp), singleLine = true, textStyle = androidx.compose.ui.text.TextStyle(color = Color.White), decorationBox = { inner -> if (query.isEmpty()) Text("Search installed apps…", color = muted); inner() })
        LazyVerticalGrid(columns = GridCells.Fixed(3), modifier = Modifier.fillMaxWidth().heightIn(max = 470.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(apps) { app -> Column(Modifier.fillMaxWidth().background(panel, RoundedCornerShape(13.dp)).clickable { onOpen(app) }.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(appIcon(app.title), null, tint = accent, modifier = Modifier.size(25.dp)); Spacer(Modifier.height(6.dp)); Text(app.title, color = Color.White, fontSize = 10.sp, maxLines = 1)
            } }
        }
    }
}

@Composable
private fun ToolsPage(onAlarm: () -> Unit, onTimer: () -> Unit, onCalendar: () -> Unit, onCalculator: () -> Unit, onCamera: () -> Unit, onPhotos: () -> Unit, onPhone: () -> Unit, onWeb: () -> Unit, calculator: String, onCalculatorChange: (String) -> Unit, onSpeak: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Text("PHONE TOOLS", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text("Shortcuts to tools already on your Android phone.", color = muted, fontSize = 11.sp)
        Spacer(Modifier.height(12.dp))
        listOf(Triple("Set an alarm", "Open Clock to review and save an alarm", Icons.Default.Alarm) to onAlarm, Triple("Timer", "Start a five-minute timer", Icons.Default.Timer) to onTimer, Triple("Calendar", "Open your calendar", Icons.Default.CalendarMonth) to onCalendar, Triple("Camera", "Take a photo", Icons.Default.CameraAlt) to onCamera, Triple("Photos", "Choose a picture", Icons.Default.PhotoLibrary) to onPhotos, Triple("Phone dialer", "Review a number before calling", Icons.Default.Call) to onPhone, Triple("Web search", "Search the internet", Icons.Default.Language) to onWeb).forEach { (item, action) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).background(panel, RoundedCornerShape(13.dp)).clickable { action() }.padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(item.third, null, tint = accent); Spacer(Modifier.width(12.dp)); Column { Text(item.first, color = Color.White, fontWeight = FontWeight.SemiBold); Text(item.second, color = muted, fontSize = 10.sp) }; Spacer(Modifier.weight(1f)); Icon(Icons.Default.ChevronRight, null, tint = muted)
            }
        }
        Spacer(Modifier.height(10.dp))
        Text("QUICK CALCULATOR", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        BasicTextField(calculator, onCalculatorChange, Modifier.fillMaxWidth().padding(vertical = 8.dp).background(panel, RoundedCornerShape(12.dp)).padding(14.dp), singleLine = true, textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 18.sp), decorationBox = { inner -> if (calculator.isEmpty()) Text("Type a calculation (e.g. 12 * 5)", color = muted); inner() })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { val result = calculateSimple(calculator); onCalculatorChange(result); onSpeak(result) }) { Text("Calculate") }
            OutlinedButton(onClick = { onCalculatorChange("") }) { Text("Clear") }
        }
    }
}

@Composable
private fun NotesPage(note: String, onChange: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Text("MY NOTES", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text("Saved privately on this phone.", color = muted, fontSize = 11.sp)
        Spacer(Modifier.height(12.dp))
        BasicTextField(note, onChange, Modifier.fillMaxWidth().heightIn(min = 220.dp).background(panel, RoundedCornerShape(16.dp)).padding(15.dp), textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 15.sp), decorationBox = { inner -> if (note.isEmpty()) Text("Write ideas, plans and reminders here…", color = muted); inner() })
    }
}

@Composable
private fun AssistantPage(status: String, onOpen: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Default.AutoAwesome, null, tint = accent, modifier = Modifier.size(48.dp))
        Spacer(Modifier.height(12.dp))
        Text("ZAVA AI ASSISTANT", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text("Your existing ZAVA assistant", color = muted, fontSize = 12.sp)
        Spacer(Modifier.height(18.dp))
        Text("Your Telegram assistant is the current live AI connection. Open it to chat, send voice notes and continue your existing conversation.", color = Color.White, fontSize = 13.sp)
        Spacer(Modifier.height(12.dp))
        Button(onClick = onOpen, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF536AC3))) { Icon(Icons.Default.Send, null); Spacer(Modifier.width(8.dp)); Text("Open ZAVA in Telegram") }
        Spacer(Modifier.height(12.dp))
        Text(status, color = muted, fontSize = 11.sp)
        Spacer(Modifier.height(12.dp))
        Text("In-app AI chat needs a secure backend connection. This screen does not claim that connection is already active.", color = Color(0xFFE4C98C), fontSize = 11.sp)
    }
}

@Composable
private fun SettingsPage(onSystemSettings: () -> Unit, onVoice: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(16.dp)) {
        Text("SETTINGS", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text("ZAVA Phone Companion", color = muted, fontSize = 11.sp)
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth().background(panel, RoundedCornerShape(13.dp)).clickable { onVoice() }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.Mic, null, tint = accent); Spacer(Modifier.width(12.dp)); Text("Test voice input", color = Color.White) }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth().background(panel, RoundedCornerShape(13.dp)).clickable { onSystemSettings() }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.Settings, null, tint = accent); Spacer(Modifier.width(12.dp)); Text("Open Android settings", color = Color.White) }
        Spacer(Modifier.height(14.dp))
        Text("Privacy: notes are stored locally. ZAVA opens phone tools using Android intents and asks Android to handle permissions. Calls are opened in the dialer for your review.", color = muted, fontSize = 11.sp)
    }
}

private fun loadInstalledApps(context: Context): List<AppShortcut> = try {
    context.packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), PackageManager.MATCH_ALL)
        .mapNotNull { r -> val p = r.activityInfo?.packageName ?: return@mapNotNull null; if (p == context.packageName) null else { val n = r.loadLabel(context.packageManager).toString().trim(); if (n.isBlank()) null else AppShortcut(n, p) } }
        .distinctBy { it.packageName }.sortedBy { it.title.lowercase(Locale.getDefault()) }
} catch (_: Exception) { emptyList() }

private fun launchNamedApp(context: Context, name: String, report: (String) -> Unit) {
    val app = loadInstalledApps(context).firstOrNull { it.title.equals(name, true) }
    if (app == null) report("I couldn't find that installed app. Search its name in the app library.") else launchShortcut(context, app, report)
}
private fun launchShortcut(context: Context, app: AppShortcut, report: (String) -> Unit) {
    try {
        val intent = when (app.action) {
            "camera" -> Intent(MediaStore.ACTION_IMAGE_CAPTURE)
            "photos" -> Intent(Intent.ACTION_GET_CONTENT).setType("image/*")
            "phone" -> Intent(Intent.ACTION_DIAL)
            "settings" -> Intent(Settings.ACTION_SETTINGS)
            else -> context.packageManager.getLaunchIntentForPackage(app.packageName.orEmpty())
        }
        if (intent == null) report(app.title + " isn't installed or no compatible app was found.")
        else { intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); context.startActivity(intent); report("Opening " + app.title + ".") }
    } catch (_: Exception) { report("Android couldn't open " + app.title + ".") }
}
private fun openZavaBot(context: Context, report: (String) -> Unit) {
    try {
        val uri = Uri.parse("https://t.me/ZavaTradeAI2026Bot")
        try { context.startActivity(Intent(Intent.ACTION_VIEW, uri).setPackage("org.telegram.messenger")) }
        catch (_: Exception) { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
        report("Opening your existing ZAVA AI bot in Telegram.")
    } catch (_: Exception) { report("Couldn't open Telegram. Please install Telegram and try again.") }
}
private fun appIcon(title: String) = when (title) {
    "Camera" -> Icons.Default.CameraAlt
    "Photos", "Gallery" -> Icons.Default.PhotoLibrary
    "YouTube" -> Icons.Default.PlayCircle
    "Chrome" -> Icons.Default.Language
    "Maps" -> Icons.Default.Map
    "Gmail" -> Icons.Default.Mail
    "Calendar" -> Icons.Default.CalendarMonth
    "Clock" -> Icons.Default.AccessTime
    "Files", "Drive" -> Icons.Default.Folder
    "Settings" -> Icons.Default.Settings
    "Phone" -> Icons.Default.Call
    "Messages", "Messenger", "WhatsApp", "Telegram" -> Icons.Default.Chat
    else -> Icons.Default.Apps
}
private fun calculateSimple(raw: String): String {
    return try {
        val s = raw.replace(" ", "")
        val m = Regex("^(-?\\d+(?:\\.\\d+)?)([+*/-])(-?\\d+(?:\\.\\d+)?)$").matchEntire(s) ?: return "Use two numbers and + - * or /"
        val a = m.groupValues[1].toDouble(); val b = m.groupValues[3].toDouble()
        val v = when (m.groupValues[2]) { "+" -> a+b; "-" -> a-b; "*" -> a*b; "/" -> if (b == 0.0) return "Cannot divide by zero" else a/b; else -> return "Invalid" }
        if (v % 1.0 == 0.0) v.toLong().toString() else v.toString()
    } catch (_: Exception) { "Invalid calculation" }
}
