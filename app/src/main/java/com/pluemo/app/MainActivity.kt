package com.pluemo.app

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import org.json.JSONArray

private val Ink = Color(0xFF090D16)
private val Panel = Color(0xFF141C2B)
private val PanelAlt = Color(0xFF1C293B)
private val Mint = Color(0xFF83F0C2)
private val Muted = Color(0xFF9AA9BD)
private val Paper = Color(0xFFF1F5F9)

data class GameEntry(val name: String, val uri: String, val console: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { PluemoApp() }
    }
}

@Composable
fun PluemoApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("pluemo", Context.MODE_PRIVATE) }
    var page by remember { mutableStateOf("Home") }
    var games by remember { mutableStateOf(loadGames(prefs)) }
    var selected by remember { mutableStateOf<GameEntry?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var controlsVisible by remember { mutableStateOf(prefs.getBoolean("controls", true)) }
    var opacity by remember { mutableFloatStateOf(prefs.getFloat("opacity", 0.72f)) }
    val reduceMotion = remember { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
                val name = queryName(context, uri)
                val system = ConsoleCatalog.systemForFileName(name)
                val size = querySize(context, uri)
                when {
                    system == null -> notice = "That file type isn't in Pluemo's console catalogue."
                    size != null && size > 512L * 1024L * 1024L -> notice = "Files larger than 512 MiB aren't imported."
                    games.any { it.uri == uri.toString() } -> notice = "That game is already in your library."
                    else -> {
                        games = games + GameEntry(name, uri.toString(), system.name)
                        saveGames(prefs, games)
                        notice = "Added $name to your library."
                    }
                }
            } catch (_: Exception) {
                notice = "Pluemo couldn't retain access to that file. Try selecting it again."
            }
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Mint, onPrimary = Ink, background = Ink, surface = Panel,
        onSurface = Paper, onBackground = Paper, secondary = Color(0xFF9AB8FF)
    )) {
        Scaffold(
            containerColor = Ink,
            bottomBar = {
                NavigationBar(containerColor = Panel, contentColor = Paper) {
                    listOf("Home", "Library", "Settings").forEach { item ->
                        NavigationBarItem(
                            selected = page == item,
                            onClick = { page = item },
                            icon = { Text(when (item) { "Home" -> "⌂"; "Library" -> "▤"; else -> "⚙" }, fontSize = 19.sp) },
                            label = { Text(item) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Mint, selectedTextColor = Mint,
                                indicatorColor = PanelAlt, unselectedTextColor = Muted
                            )
                        )
                    }
                }
            },
            snackbarHost = {
                notice?.let {
                    Snackbar(modifier = Modifier.padding(12.dp), action = {
                        TextButton(onClick = { notice = null }) { Text("OK") }
                    }) { Text(it) }
                }
            }
        ) { padding ->
            AnimatedContent(
                targetState = page,
                modifier = Modifier.fillMaxSize().padding(padding),
                transitionSpec = {
                    if (reduceMotion) EnterTransition.None.togetherWith(ExitTransition.None)
                    else fadeIn(tween(180)).togetherWith(fadeOut(tween(120)))
                },
                label = "destination"
            ) { destination ->
                when (destination) {
                    "Home" -> HomeScreen(
                        games = games,
                        onLibrary = { page = "Library" },
                        onImport = { picker.launch(arrayOf("*/*")) },
                        onConsole = { selected = GameEntry(it.name, "", it.name) }
                    )
                    "Library" -> LibraryScreen(
                        games = games,
                        onImport = { picker.launch(arrayOf("*/*")) },
                        onOpen = { selected = it },
                        onRemove = { entry ->
                            games = games.filterNot { it.uri == entry.uri }
                            saveGames(prefs, games)
                        }
                    )
                    else -> SettingsScreen(
                        controlsVisible = controlsVisible,
                        onControlsChange = {
                            controlsVisible = it
                            prefs.edit().putBoolean("controls", it).apply()
                        },
                        opacity = opacity,
                        onOpacityChange = {
                            opacity = it
                            prefs.edit().putFloat("opacity", it).apply()
                        }
                    )
                }
            }
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(primary = Mint, onPrimary = Ink, background = Ink, surface = Panel, onSurface = Paper, onBackground = Paper, secondary = Color(0xFF9AB8FF))) {
        selected?.let { entry ->
        val system = ConsoleCatalog.systemForFileName(entry.name)
        AlertDialog(
            onDismissRequest = { selected = null },
            containerColor = Panel,
            title = { Text(entry.name, color = Paper, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(entry.console, color = Mint, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (entry.uri.isBlank() || system?.status == SupportStatus.PLANNED) {
                            "This console is listed for discovery, but a compatible emulator core has not been integrated."
                        } else {
                            "The game is in your library, but Pluemo does not yet include an emulator runtime. Gameplay is unavailable in this release."
                        },
                        color = Muted
                    )
                    Text("Runtime status: unavailable", color = Color(0xFFFFC078), fontSize = 12.sp)
                }
            },
            confirmButton = { TextButton(onClick = { selected = null }) { Text("Got it", color = Mint) } }
        )
        }
    }
}

@Composable
private fun HomeScreen(
    games: List<GameEntry>,
    onLibrary: () -> Unit,
    onImport: () -> Unit,
    onConsole: (ConsoleSystem) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 26.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("PLUEMO", color = Mint, fontSize = 13.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp)
                    Text("Your retro corner.", color = Paper, fontSize = 29.sp, fontWeight = FontWeight.Bold)
                }
                Box(Modifier.size(46.dp).background(PanelAlt, CircleShape), contentAlignment = Alignment.Center) {
                    Text("P", color = Mint, fontSize = 23.sp, fontWeight = FontWeight.Black)
                }
            }
        }
        item {
            Column(
                Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(24.dp)).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("A LITTLE NOSTALGIA\nGOES A LONG WAY.", color = Paper, fontSize = 23.sp, lineHeight = 29.sp, fontWeight = FontWeight.ExtraBold)
                Text("Build your collection. Pick your system. Keep your games close.", color = Muted, fontSize = 14.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = onImport, colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Ink)) {
                        Text("＋ Import games", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(onClick = onLibrary) { Text("My library", color = Paper) }
                }
            }
        }
        item { SectionHeading("Your collection", "${games.size} games") }
        if (games.isEmpty()) {
            item { EmptyPanel("No games yet", "Import a game file you own or are authorized to use. Pluemo never bundles ROMs.", "＋ Add your first game", onImport) }
        } else {
            items(games.take(3)) { game ->
                GameRow(game = game, onClick = {
                    onConsole(ConsoleCatalog.systemForFileName(game.name) ?: ConsoleCatalog.systems.first())
                })
            }
        }
        item { SectionHeading("Explore systems", "10 systems") }
        items(ConsoleCatalog.systems) { system -> ConsoleCard(system, onClick = { onConsole(system) }) }
    }
}

@Composable
private fun LibraryScreen(
    games: List<GameEntry>,
    onImport: () -> Unit,
    onOpen: (GameEntry) -> Unit,
    onRemove: (GameEntry) -> Unit
) {
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(28.dp))
        Text("YOUR LIBRARY", color = Mint, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
        Text("The collection", color = Paper, fontSize = 29.sp, fontWeight = FontWeight.Bold)
        Text("${games.size} imported games", color = Muted)
        Spacer(Modifier.height(18.dp))
        if (games.isEmpty()) {
            EmptyPanel("Your shelf is waiting", "Add legally obtained homebrew, public-domain, or rights-cleared games from your device.", "＋ Import a game", onImport)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                items(games, key = { it.uri }) { game ->
                    Row(
                        Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(16.dp)).clickable { onOpen(game) }.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(44.dp).background(PanelAlt, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                            Text("▣", color = Mint, fontSize = 20.sp)
                        }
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
private fun SettingsScreen(
    controlsVisible: Boolean,
    onControlsChange: (Boolean) -> Unit,
    opacity: Float,
    onOpacityChange: (Float) -> Unit
) {
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Spacer(Modifier.height(10.dp))
        Text("MAKE IT YOURS", color = Mint, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
        Text("Settings", color = Paper, fontSize = 29.sp, fontWeight = FontWeight.Bold)
        Column(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(18.dp)).padding(18.dp)) {
            Text("Future player controls", color = Paper, fontWeight = FontWeight.Bold)
            Text("These preferences are saved for a planned player. They do not affect gameplay in this release.", color = Muted, fontSize = 13.sp)
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Show touch controls", color = Paper, modifier = Modifier.weight(1f))
                Switch(checked = controlsVisible, onCheckedChange = onControlsChange)
            }
            Text("Control opacity · ${(opacity * 100).toInt()}%", color = Paper)
            Slider(value = opacity, onValueChange = onOpacityChange, valueRange = 0.2f..1f)
        }
        Column(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(18.dp)).padding(18.dp)) {
            Text("About Pluemo", color = Paper, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text("Version 1.0.0 · Android", color = Muted)
            Text("Emulator engines are not bundled in this build. Game launching is intentionally disabled until a compatible, license-reviewed runtime is integrated.", color = Muted, fontSize = 13.sp)
        }
    }
}

@Composable
private fun ConsoleCard(system: ConsoleSystem, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(18.dp)).clickable(onClick = onClick).padding(15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val symbol = when (system.id) {
            "nes", "snes" -> "N"
            "gb", "gba" -> "G"
            "megadrive", "mastersystem", "gamegear" -> "S"
            "ps1" -> "P"
            else -> "◆"
        }
        Box(Modifier.size(48.dp).background(PanelAlt, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
            Text(symbol, color = Mint, fontWeight = FontWeight.Black, fontSize = 22.sp)
        }
        Column(Modifier.weight(1f).padding(start = 13.dp)) {
            Text(system.name, color = Paper, fontWeight = FontWeight.SemiBold)
            Text(system.description, color = Muted, fontSize = 12.sp)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(if (system.status == SupportStatus.LIBRARY_ONLY) "CATALOGUED" else "PLANNED", color = if (system.status == SupportStatus.LIBRARY_ONLY) Mint else Color(0xFFFFC078), fontSize = 9.sp, fontWeight = FontWeight.Bold)
            Text("›", color = Muted, fontSize = 24.sp)
        }
    }
}

@Composable
private fun GameRow(game: GameEntry, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("▣", color = Mint, fontSize = 22.sp)
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(game.name, color = Paper, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(game.console, color = Muted, fontSize = 12.sp)
        }
        Text("›", color = Muted, fontSize = 22.sp)
    }
}

@Composable
private fun EmptyPanel(title: String, message: String, action: String, onAction: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(20.dp)).padding(22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("✦", color = Mint, fontSize = 28.sp)
        Text(title, color = Paper, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Text(message, color = Muted, fontSize = 13.sp)
        Button(onClick = onAction, colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Ink)) { Text(action) }
    }
}

@Composable
private fun SectionHeading(title: String, detail: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = Paper, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        Text(detail, color = Muted, fontSize = 12.sp)
    }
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
    games.forEach { game ->
        array.put(org.json.JSONObject().put("name", game.name).put("uri", game.uri).put("console", game.console))
    }
    context.getSharedPreferences("pluemo", Context.MODE_PRIVATE).edit().putString("games", array.toString()).apply()
}

private fun queryName(context: Context, uri: Uri): String {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0) return cursor.getString(index) ?: "Unknown game"
        }
    }
    return uri.lastPathSegment?.substringAfterLast('/') ?: "Unknown game"
}

private fun querySize(context: Context, uri: Uri): Long? {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val index = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (index >= 0 && !cursor.isNull(index)) return cursor.getLong(index)
        }
    }
    return null
}
