package com.pluemo.app

import android.app.DownloadManager
import android.content.Context
import android.content.ContentValues
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.OpenableColumns
import android.provider.Settings
import android.provider.MediaStore
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.FileInputStream
import java.net.URLDecoder

private val Ink = Color(0xFF090D16)
private val Panel = Color(0xFF141C2B)
private val PanelAlt = Color(0xFF1C293B)
private val Mint = Color(0xFF83F0C2)
private val Muted = Color(0xFF9AA9BD)
private val Paper = Color(0xFFF1F5F9)
private val Warn = Color(0xFFFFC078)

data class GameEntry(val name: String, val uri: String, val console: String)

object PluemoDebug {
    val entries = mutableStateListOf<String>()
    fun add(message: String) {
        val line = "${System.currentTimeMillis()}  $message"
        entries.add(line)
        while (entries.size > 500) entries.removeAt(0)
        android.util.Log.i("Pluemo", message)
    }
    fun all(): String = (listOf("Pluemo diagnostic log", "Android ${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT})", "Player: RetroArch external integration") + entries.toList()).joinToString("\n")
}

class MainActivity : androidx.activity.ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        PluemoDebug.add("Application started")
        setContent { PluemoApp(onExit = { finish() }) }
    }
}

@Composable
fun PluemoApp(onExit: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("pluemo", Context.MODE_PRIVATE) }
    var page by remember { mutableStateOf("Home") }
    var games by remember { mutableStateOf(loadGames(context)) }
    var selected by remember { mutableStateOf<GameEntry?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var showExit by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(prefs.getBoolean("controls", true)) }
    var opacity by remember { mutableFloatStateOf(prefs.getFloat("opacity", 0.72f)) }
    val reduceMotion = remember { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }

    BackHandler {
        when {
            selected != null -> selected = null
            showExit -> showExit = false
            page == "Debug" || page == "Settings" -> page = "More"
            page != "Home" -> page = "Home"
            else -> {
                PluemoDebug.add("Back pressed at Home; exit confirmation displayed")
                showExit = true
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            try {
                if (uri.scheme != "file") context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                val name = queryName(context, uri)
                val system = ConsoleCatalog.systemForFileName(name)
                val size = querySize(context, uri)
                when {
                    system == null -> notice = "Unsupported file type. See the console format list."
                    size != null && size > MAX_GAME_BYTES -> notice = "Files larger than 512 MiB aren't imported."
                    games.any { it.uri == uri.toString() } -> notice = "That game is already in your library."
                    else -> {
                        games = games + GameEntry(name, uri.toString(), system.name)
                        saveGames(context, games)
                        PluemoDebug.add("Imported file: $name / ${system.id} / size=${size ?: "unknown"}")
                        notice = "Added $name to your library."
                    }
                }
            } catch (error: Exception) {
                PluemoDebug.add("Import failed: ${error.javaClass.simpleName}: ${error.message}")
                notice = "Pluemo couldn't access that file. Try selecting it again."
            }
        }
    }

    fun refreshGames() { games = loadGames(context) }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Mint, onPrimary = Ink, background = Ink, surface = Panel,
        onSurface = Paper, onBackground = Paper, secondary = Color(0xFF9AB8FF)
    )) {
        Scaffold(
            containerColor = Ink,
            bottomBar = {
                NavigationBar(containerColor = Panel, contentColor = Paper) {
                    listOf("Home", "Games", "Store", "More").forEach { item ->
                        NavigationBarItem(
                            selected = page == item,
                            onClick = { page = item },
                            icon = { Text(when (item) { "Home" -> "⌂"; "Games" -> "▤"; "Store" -> "⇩"; "More" -> "•••"; else -> "⚙" }, fontSize = 19.sp) },
                            label = { Text(item) },
                            colors = NavigationBarItemDefaults.colors(selectedIconColor = Mint, selectedTextColor = Mint, indicatorColor = PanelAlt, unselectedTextColor = Muted)
                        )
                    }
                }
            },
            snackbarHost = {
                notice?.let { message ->
                    Snackbar(modifier = Modifier.padding(12.dp), action = { TextButton(onClick = { notice = null }) { Text("OK") } }) { Text(message) }
                }
            }
        ) { padding ->
            AnimatedContent(
                targetState = page,
                modifier = Modifier.fillMaxSize().padding(padding),
                transitionSpec = { if (reduceMotion) EnterTransition.None.togetherWith(ExitTransition.None) else fadeIn(tween(180)).togetherWith(fadeOut(tween(120))) },
                label = "destination"
            ) { destination ->
                when (destination) {
                    "Home" -> HomeScreen(games, { page = "Games" }, { picker.launch(arrayOf("*/*")) }, { selected = it }, { selected = GameEntry(it.name, "", it.name) })
                    "Games" -> LibraryScreen(games, { picker.launch(arrayOf("*/*")) }, { selected = it }, { entry ->
                        games = games.filterNot { it.uri == entry.uri }; saveGames(context, games); PluemoDebug.add("Removed library entry: ${entry.name}")
                    })
                    "Store" -> StoreScreen(
                        onDownload = { url, consoleId ->
                            val result = enqueueAuthorizedDownload(context, url, consoleId)
                            notice = result
                        },
                        onCheck = {
                            val result = importCompletedDownloads(context, games)
                            refreshGames()
                            notice = result
                        },
                        onOpen = { url -> openExternal(context, url) }
                    )
                    "Debug" -> DebugScreen(onClear = { PluemoDebug.entries.clear(); PluemoDebug.add("Log cleared") })
                    "More" -> MoreScreen(onDebug = { page = "Debug" }, onSettings = { page = "Settings" })
                    else -> SettingsScreen(controlsVisible, { controlsVisible = it; prefs.edit().putBoolean("controls", it).apply() }, opacity, { opacity = it; prefs.edit().putFloat("opacity", it).apply() }, onDebug = { page = "Debug" }, onExit = { showExit = true })
                }
            }
        }

        selected?.let { entry ->
            val system = ConsoleCatalog.systemForFileName(entry.name)
            AlertDialog(
                onDismissRequest = { selected = null },
                containerColor = Panel,
                title = { Text(entry.name, color = Paper, fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(entry.console, color = Mint, fontWeight = FontWeight.SemiBold)
                        Text("File status: ${if (entry.uri.isBlank()) "console catalogue entry" else "in your library"}", color = Muted)
                        val runtime = system?.retroArchCore
                        Text(if (runtime != null) "Player: RetroArch · core: ${runtime.removeSuffix("_libretro_android.so")}" else "Player: not configured for this console", color = if (runtime != null) Mint else Warn)
                        Text(if (entry.uri.isBlank()) "Choose a game from your library to play." else "Pluemo opens RetroArch and passes it your game file and matching core.", color = Muted, fontSize = 13.sp)
                    }
                },
                confirmButton = {
                    if (entry.uri.isNotBlank() && system?.retroArchCore != null) {
                        TextButton(onClick = {
                            notice = launchWithRetroArch(context, entry, system)
                            selected = null
                        }) { Text("Play", color = Mint) }
                    } else {
                        TextButton(onClick = { selected = null }) { Text("OK", color = Mint) }
                    }
                },
                dismissButton = { TextButton(onClick = { selected = null }) { Text("Close", color = Paper) } }
            )
        }

        if (showExit) {
            AlertDialog(
                onDismissRequest = { showExit = false },
                containerColor = Panel,
                title = { Text("Exit Pluemo?", color = Paper, fontWeight = FontWeight.Bold) },
                text = { Text("Your library is saved automatically. Do you want to close the app?", color = Muted) },
                confirmButton = { TextButton(onClick = { PluemoDebug.add("User confirmed app exit"); onExit() }) { Text("Exit app", color = Color(0xFFFF9B9B)) } },
                dismissButton = { TextButton(onClick = { showExit = false; PluemoDebug.add("Exit cancelled") }) { Text("Stay", color = Mint) } }
            )
        }
    }
}

@Composable
private fun HomeScreen(games: List<GameEntry>, onLibrary: () -> Unit, onImport: () -> Unit, onGame: (GameEntry) -> Unit, onConsole: (ConsoleSystem) -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Text("Pluemo", color = Paper, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text("Your games, all in one place.", color = Muted, fontSize = 14.sp)
        }
        item {
            Button(onClick = onImport, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Ink)) { Text("＋  Add a game") }
        }
        item { SectionHeading("Recently added", "${games.size} games") }
        if (games.isEmpty()) item { EmptyPanel("Your library is empty", "Add a game file from your device to get started.", "Add a game", onImport) }
        else items(games.take(5), key = { it.uri }) { game -> GameRow(game) { onGame(game) } }
        item {
            OutlinedButton(onClick = onLibrary, modifier = Modifier.fillMaxWidth()) { Text("Open full library", color = Paper) }
        }
        item {
            Text("Systems", color = Paper, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
            Text("18 console formats recognized. Playback is available through RetroArch for configured systems.", color = Muted, fontSize = 13.sp)
        }
        items(ConsoleCatalog.systems.filter { it.retroArchCore != null }) { system ->
            Row(Modifier.fillMaxWidth().clickable { onConsole(system) }.padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(system.name, color = Paper, modifier = Modifier.weight(1f))
                Text("RetroArch ›", color = Mint, fontSize = 12.sp)
            }
        }
    }
}
@Composable
private fun LibraryScreen(games: List<GameEntry>, onImport: () -> Unit, onOpen: (GameEntry) -> Unit, onRemove: (GameEntry) -> Unit) {
    var search by remember { mutableStateOf("") }
    val filteredGames = remember(games, search) {
        val needle = search.trim().lowercase()
        if (needle.isEmpty()) games
        else games.filter { it.name.lowercase().contains(needle) || it.console.lowercase().contains(needle) }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(24.dp))
        Text("YOUR LIBRARY", color = Mint, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
        Text("The collection", color = Paper, fontSize = 29.sp, fontWeight = FontWeight.Bold)
        Text("${filteredGames.size} of ${games.size} games", color = Muted)
        Spacer(Modifier.height(14.dp))
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Search games or consoles") },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Paper,
                unfocusedTextColor = Paper,
                focusedBorderColor = Mint,
                unfocusedBorderColor = Muted,
                focusedLabelColor = Mint,
                unfocusedLabelColor = Muted
            )
        )
        Spacer(Modifier.height(14.dp))
        if (games.isEmpty()) {
            EmptyPanel("Your shelf is waiting", "Add legally obtained homebrew, public-domain, or rights-cleared games from your device.", "＋ Import a game", onImport)
        } else if (filteredGames.isEmpty()) {
            EmptyPanel("No matching games", "Try a different title or console name.", "Clear search", { search = "" })
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                items(filteredGames, key = { it.uri }) { game ->
                    Row(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(16.dp)).clickable { onOpen(game) }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(44.dp).background(PanelAlt, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) { Text("▣", color = Mint, fontSize = 20.sp) }
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text(game.name, color = Paper, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            Text(game.console, color = Muted, fontSize = 12.sp)
                        }
                        TextButton(onClick = { onRemove(game) }) { Text("Remove", color = Color(0xFFFF9B9B)) }
                    }
                }
                item { OutlinedButton(onClick = onImport, modifier = Modifier.fillMaxWidth()) { Text("＋ Import another game") } }
            }
        }
    }
}

@Composable
private fun StoreScreen(onDownload: (String, String) -> Unit, onCheck: () -> Unit, onOpen: (String) -> Unit) {
    var url by remember { mutableStateOf("") }
    var rightsConfirmed by remember { mutableStateOf(false) }
    var selectedConsole by remember { mutableStateOf(ConsoleCatalog.systems.first()) }
    var consoleMenuExpanded by remember { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Text("PLUEMO STORE", color = Mint, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            Text("Homebrew & downloads", color = Paper, fontSize = 27.sp, fontWeight = FontWeight.Bold)
            Text("Browse creator-published games or paste a direct HTTPS link to a ROM file you are authorized to download.", color = Muted, fontSize = 13.sp)
        }
        item {
            StoreSourceCard("itch.io · Homebrew games", "Discover original indie and retro homebrew releases. Check each creator's page and license; the tag itself is not a blanket license.", "Browse homebrew") { onOpen("https://itch.io/games/tag-homebrew") }
        }
        item {
            StoreSourceCard("RetroSouls", "Developer site known for original retro-style games and releases. Confirm the exact platform and download permissions on each title.", "Visit developer") { onOpen("https://retrosouls.net/") }
        }
        item {
            Column(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(18.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Download a game file", color = Paper, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text("Paste a direct HTTPS file URL ending in a supported console extension (.nes, .gb, .gba, .sfc, .md, etc.). Downloads are saved privately in Pluemo and can be imported into your library.", color = Muted, fontSize = 13.sp)
                Box {
                    OutlinedButton(onClick = { consoleMenuExpanded = true }, modifier = Modifier.fillMaxWidth()) { Text("Target console: ${selectedConsole.name}", color = Paper) }
                    DropdownMenu(expanded = consoleMenuExpanded, onDismissRequest = { consoleMenuExpanded = false }) {
                        ConsoleCatalog.systems.filter { it.retroArchCore != null }.forEach { system -> DropdownMenuItem(text = { Text(system.name) }, onClick = { selectedConsole = system; consoleMenuExpanded = false }) }
                    }
                }
                OutlinedTextField(value = url, onValueChange = { url = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Direct HTTPS download URL") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri), colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Paper, unfocusedTextColor = Paper, focusedBorderColor = Mint, unfocusedBorderColor = Muted, focusedLabelColor = Mint, unfocusedLabelColor = Muted))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = rightsConfirmed, onCheckedChange = { rightsConfirmed = it }, colors = CheckboxDefaults.colors(checkedColor = Mint, uncheckedColor = Muted))
                    Text("I have permission to download and use this game file.", color = Muted, fontSize = 12.sp)
                }
                Button(onClick = { onDownload(url.trim(), selectedConsole.id); url = ""; rightsConfirmed = false }, enabled = rightsConfirmed && url.isNotBlank(), modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Ink)) { Text("Download game file") }
                OutlinedButton(onClick = onCheck, modifier = Modifier.fillMaxWidth()) { Text("Check downloads & add completed games", color = Paper) }
            }
        }
        item {
            Column(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(18.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("A note about legality", color = Warn, fontWeight = FontWeight.Bold)
                Text("Pluemo does not host or link to unauthorized commercial ROM collections. A game's age, ownership of a cartridge, or appearance on a homebrew directory does not automatically grant download rights. Use only files the creator or rights holder has authorized.", color = Muted, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun StoreSourceCard(title: String, description: String, action: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(18.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, color = Paper, fontWeight = FontWeight.Bold)
        Text(description, color = Muted, fontSize = 12.sp)
        TextButton(onClick = onClick) { Text(action + " ↗", color = Mint) }
    }
}

@Composable
private fun MoreScreen(onDebug: () -> Unit, onSettings: () -> Unit) {
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("More", color = Paper, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text("Tools and app options", color = Muted)
        OutlinedButton(onClick = onSettings, modifier = Modifier.fillMaxWidth()) { Text("Settings", color = Paper) }
        OutlinedButton(onClick = onDebug, modifier = Modifier.fillMaxWidth()) { Text("Diagnostics", color = Paper) }
        Text("Player", color = Paper, fontWeight = FontWeight.SemiBold)
        Text("Pluemo uses RetroArch as its player. Install RetroArch, open Online Updater → Core Downloader, and install the core matching your console.", color = Muted, fontSize = 13.sp)
        Button(onClick = {
            val pkg = findRetroArchPackage(context)
            if (pkg != null) {
                val launch = context.packageManager.getLaunchIntentForPackage(pkg)
                if (launch != null) context.startActivity(launch) else openExternal(context, "https://docs.libretro.com/guides/install-android/")
            } else openExternal(context, "https://docs.libretro.com/guides/install-android/")
        }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Ink)) {
            Text(if (findRetroArchPackage(context) != null) "Open RetroArch to install cores" else "Get RetroArch")
        }
    }
}
@Composable
private fun DebugScreen(onClear: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    val runtimeInstalled = findRetroArchPackage(LocalContext.current) != null
    Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("DIAGNOSTICS", color = Mint, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
        Text("Debug console", color = Paper, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text("${PluemoDebug.entries.size} events · latest first", color = Muted, fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { clipboard.setText(AnnotatedString(PluemoDebug.all())) }, colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Ink), modifier = Modifier.weight(1f)) { Text("Copy all logs") }
            OutlinedButton(onClick = onClear, modifier = Modifier.weight(1f)) { Text("Clear logs", color = Paper) }
        }
        Column(Modifier.fillMaxWidth().weight(1f).background(Panel, RoundedCornerShape(14.dp)).padding(12.dp)) {
            Text(if (runtimeInstalled) "RetroArch installed" else "RetroArch not installed", color = if (runtimeInstalled) Mint else Warn, fontWeight = FontWeight.Bold)
            Text("Play requests are handed to RetroArch with a ROM path and mapped core. Downloads, imports, duplicate checks, and exit actions are logged.", color = Muted, fontSize = 12.sp)
            Spacer(Modifier.height(10.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                items(PluemoDebug.entries.reversed()) { line -> Text(line, color = Muted, fontSize = 10.sp) }
            }
        }
    }
}

@Composable
private fun SettingsScreen(controlsVisible: Boolean, onControlsChange: (Boolean) -> Unit, opacity: Float, onOpacityChange: (Float) -> Unit, onDebug: () -> Unit, onExit: () -> Unit) {
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Settings", color = Paper, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text("Simple setup for your player.", color = Muted)
        Text("Pluemo uses RetroArch to run games. Install RetroArch, then install the matching core from its Online Updater. Grant RetroArch file access if Android asks. Pluemo then passes the shared ROM path and mapped core path when you press Play.", color = Muted, fontSize = 14.sp)
        Button(onClick = { openExternal(context, "https://docs.libretro.com/guides/install-android/") }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Ink)) { Text("Install or update RetroArch") }
        OutlinedButton(onClick = onDebug, modifier = Modifier.fillMaxWidth()) { Text("Diagnostics", color = Paper) }
        OutlinedButton(onClick = onExit, modifier = Modifier.fillMaxWidth()) { Text("Exit Pluemo", color = Color(0xFFFF9B9B)) }
    }
}
@Composable
private fun ConsoleCard(system: ConsoleSystem, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(18.dp)).clickable(onClick = onClick).padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
        val symbol = when (system.id) { "nes", "snes" -> "N"; "gb", "gba" -> "G"; "megadrive", "mastersystem", "gamegear" -> "S"; "ps1" -> "P"; else -> "◆" }
        Box(Modifier.size(48.dp).background(PanelAlt, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) { Text(symbol, color = Mint, fontWeight = FontWeight.Black, fontSize = 22.sp) }
        Column(Modifier.weight(1f).padding(start = 13.dp)) { Text(system.name, color = Paper, fontWeight = FontWeight.SemiBold); Text(system.description, color = Muted, fontSize = 12.sp) }
        Column(horizontalAlignment = Alignment.End) {
            Text(if (system.status == SupportStatus.LIBRARY_ONLY) "FILE TYPES" else "PLANNED", color = if (system.status == SupportStatus.LIBRARY_ONLY) Mint else Warn, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            Text("›", color = Muted, fontSize = 24.sp)
        }
    }
}

@Composable
private fun GameRow(game: GameEntry, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("▣", color = Mint, fontSize = 22.sp)
        Column(Modifier.weight(1f).padding(start = 12.dp)) { Text(game.name, color = Paper, fontWeight = FontWeight.SemiBold, maxLines = 1); Text(game.console, color = Muted, fontSize = 12.sp) }
        Text("›", color = Muted, fontSize = 22.sp)
    }
}

@Composable
private fun EmptyPanel(title: String, message: String, action: String, onAction: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(20.dp)).padding(22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("✦", color = Mint, fontSize = 28.sp); Text(title, color = Paper, fontSize = 19.sp, fontWeight = FontWeight.Bold); Text(message, color = Muted, fontSize = 13.sp)
        Button(onClick = onAction, colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Ink)) { Text(action) }
    }
}

@Composable
private fun SectionHeading(title: String, detail: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Text(title, color = Paper, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)); Text(detail, color = Muted, fontSize = 12.sp) }
}

private const val MAX_GAME_BYTES = 512L * 1024L * 1024L

private fun enqueueAuthorizedDownload(context: Context, rawUrl: String, expectedConsoleId: String): String {
    return try {
        val uri = Uri.parse(rawUrl)
        if (uri.scheme != "https" || uri.host.isNullOrBlank()) return "Only direct HTTPS download links are accepted."
        val name = URLDecoder.decode(uri.lastPathSegment ?: "", "UTF-8").substringAfterLast('/').take(120)
        val system = ConsoleCatalog.systemForFileName(name)
        if (system == null) return "Unsupported file extension. Use a known console ROM format."
        if (system.id != expectedConsoleId) return "That file looks like ${system.name}, not the selected console. Change the target console or check the URL."
        val safeName = name.replace(Regex("[^A-Za-z0-9._ -]"), "_").ifBlank { "homebrew.${system.extensions.first()}" }
        val request = DownloadManager.Request(uri)
            .setTitle(safeName)
            .setDescription("Pluemo authorized game download")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(false)
            .setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, safeName)
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val id = manager.enqueue(request)
        val prefs = context.getSharedPreferences("pluemo", Context.MODE_PRIVATE)
        val array = try { JSONArray(prefs.getString("download_ids", "[]")) } catch (_: Exception) { JSONArray() }
        array.put(JSONObject().put("id", id).put("name", safeName).put("console", system.name))
        prefs.edit().putString("download_ids", array.toString()).apply()
        PluemoDebug.add("Download queued: $safeName / ${system.id} / downloadId=$id")
        "Download queued: $safeName. Check Downloads when it finishes."
    } catch (error: Exception) {
        PluemoDebug.add("Download enqueue failed: ${error.javaClass.simpleName}: ${error.message}")
        "Could not start download: ${error.message ?: "unknown error"}"
    }
}

private fun importCompletedDownloads(context: Context, existing: List<GameEntry>): String {
    val prefs = context.getSharedPreferences("pluemo", Context.MODE_PRIVATE)
    val old = try { JSONArray(prefs.getString("download_ids", "[]")) } catch (_: Exception) { JSONArray() }
    val remaining = JSONArray()
    var imported = 0
    var waiting = 0
    var failed = 0
    val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
    for (index in 0 until old.length()) {
        val item = old.getJSONObject(index)
        val id = item.getLong("id")
        val name = item.getString("name")
        val console = item.getString("console")
        val cursor = manager.query(DownloadManager.Query().setFilterById(id))
        var status = -1
        var reason = 0
        var bytes = -1L
        cursor?.use {
            if (it.moveToFirst()) {
                status = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                reason = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))
                bytes = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
            }
        }
        when (status) {
            DownloadManager.STATUS_SUCCESSFUL -> {
                try {
                    val source = manager.getUriForDownloadedFile(id) ?: throw IllegalStateException("download URI missing")
                    val targetDir = File(context.filesDir, "games").apply { mkdirs() }
                    val target = File(targetDir, "${id}_$name")
                    context.contentResolver.openInputStream(source).use { input ->
                        requireNotNull(input) { "download stream unavailable" }
                        FileOutputStream(target).use { output ->
                            val buffer = ByteArray(64 * 1024)
                            var total = 0L
                            while (true) {
                                val count = input.read(buffer)
                                if (count < 0) break
                                total += count
                                if (total > MAX_GAME_BYTES) throw IllegalStateException("file exceeds 512 MiB limit")
                                output.write(buffer, 0, count)
                            }
                        }
                    }
                    val entry = GameEntry(name, Uri.fromFile(target).toString(), console)
                    if (existing.none { it.uri == entry.uri }) {
                        val updated = loadGames(context) + entry
                        saveGames(context, updated)
                        imported++
                        PluemoDebug.add("Download completed and added to library: $name / bytes=$bytes")
                    } else target.delete()
                } catch (error: Exception) {
                    failed++
                    PluemoDebug.add("Completed download import failed: $name / ${error.message}")
                }
            }
            DownloadManager.STATUS_FAILED -> {
                failed++
                PluemoDebug.add("Download failed: $name / reason=$reason")
            }
            DownloadManager.STATUS_PENDING, DownloadManager.STATUS_RUNNING, DownloadManager.STATUS_PAUSED -> {
                waiting++
                remaining.put(item)
            }
            else -> { failed++; PluemoDebug.add("Download record unavailable: $name / status=$status") }
        }
    }
    prefs.edit().putString("download_ids", remaining.toString()).apply()
    return "Added $imported game(s). $waiting still downloading. $failed failed or unavailable."
}

private fun findRetroArchPackage(context: Context): String? {
    return listOf("com.retroarch", "com.retroarch.aarch64", "com.retroarch.ra32").firstOrNull { packageName ->
        try { context.packageManager.getPackageInfo(packageName, 0); true } catch (_: Exception) { false }
    }
}
private fun launchWithRetroArch(context: Context, entry: GameEntry, system: ConsoleSystem): String {
    val core = system.retroArchCore ?: return "No RetroArch core mapping is available for ${system.name}."
    return try {
        val installed = findRetroArchPackage(context)
        if (installed == null) {
            PluemoDebug.add("Play blocked: RetroArch is not installed for ${entry.name}")
            openExternal(context, "https://docs.libretro.com/guides/install-android/")
            return "Install RetroArch first. Then open it and use Online Updater → Core Downloader to install the ${system.name} core."
        }
        val source = Uri.parse(entry.uri)
        val displayName = System.currentTimeMillis().toString() + "_" + entry.name.replace(Regex("[^A-Za-z0-9._ -]"), "_")
        val sharedPath: String
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/octet-stream")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Pluemo")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val targetUri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Could not create shared game file")
            try {
                val input = if (source.scheme == "file") FileInputStream(File(source.path ?: error("Missing file path"))) else (context.contentResolver.openInputStream(source) ?: throw IllegalStateException("Could not open game file"))
                input.use { inputStream -> context.contentResolver.openOutputStream(targetUri, "w").use { output ->
                    requireNotNull(output) { "Could not write shared game file" }
                    inputStream.copyTo(output)
                } }
                val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                context.contentResolver.update(targetUri, done, null, null)
            } catch (error: Exception) {
                context.contentResolver.delete(targetUri, null, null)
                throw error
            }
            sharedPath = Environment.getExternalStorageDirectory().absolutePath + "/" + Environment.DIRECTORY_DOWNLOADS + "/Pluemo/" + displayName
        } else {
            return "Android 10 or newer is required for the shared ROM handoff to RetroArch."
        }
        val corePath = "/data/data/$installed/cores/$core"
        val intent = Intent().setClassName(installed, "com.retroarch.browser.retroactivity.RetroActivityFuture")
            .putExtra("ROM", sharedPath)
            .putExtra("LIBRETRO", corePath)
            .putExtra("QUITFOCUS", true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        PluemoDebug.add("RetroArch launch requested: ${entry.name}; package=$installed; core=$core; rom=$sharedPath")
        "Opening ${entry.name} in RetroArch. If its core is missing, install it from RetroArch → Online Updater → Core Downloader."
    } catch (error: Exception) {
        PluemoDebug.add("RetroArch launch failed: ${entry.name}; ${error.javaClass.simpleName}: ${error.message}")
        "Could not launch RetroArch: ${error.message ?: "unknown error"}. Check that RetroArch and the matching core are installed."
    }
}
private fun openExternal(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        PluemoDebug.add("Opened external homebrew source: $url")
    } catch (error: Exception) { PluemoDebug.add("Could not open external source: ${error.message}") }
}

private fun loadGames(context: Context): List<GameEntry> {
    val raw = context.getSharedPreferences("pluemo", Context.MODE_PRIVATE).getString("games", "[]") ?: "[]"
    return try {
        val array = JSONArray(raw)
        (0 until array.length()).mapNotNull { index ->
            val item = array.getJSONObject(index)
            GameEntry(item.getString("name"), item.getString("uri"), item.getString("console"))
        }
    } catch (_: Exception) { emptyList() }
}

private fun saveGames(context: Context, games: List<GameEntry>) {
    val array = JSONArray()
    games.forEach { array.put(JSONObject().put("name", it.name).put("uri", it.uri).put("console", it.console)) }
    context.getSharedPreferences("pluemo", Context.MODE_PRIVATE).edit().putString("games", array.toString()).apply()
}

private fun queryName(context: Context, uri: Uri): String {
    if (uri.scheme == "file") return File(uri.path ?: "").name.ifBlank { "Unknown game" }
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) { val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME); if (index >= 0) return cursor.getString(index) ?: "Unknown game" }
    }
    return uri.lastPathSegment?.substringAfterLast('/') ?: "Unknown game"
}

private fun querySize(context: Context, uri: Uri): Long? {
    if (uri.scheme == "file") return File(uri.path ?: "").takeIf { it.exists() }?.length()
    context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) { val index = cursor.getColumnIndex(OpenableColumns.SIZE); if (index >= 0 && !cursor.isNull(index)) return cursor.getLong(index) }
    }
    return null
}
