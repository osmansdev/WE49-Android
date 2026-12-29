package com.we49.android

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private enum class Screen { HOME, LIBRARY, GRAPHICS, CONTROLLER, PERFORMANCE, ABOUT }

private val colors = darkColorScheme(
    primary = Color(0xFFE61C24), secondary = Color(0xFF2979FF), background = Color(0xFF0B0C10),
    surface = Color(0xFF121212), onPrimary = Color.White,
)

@Composable
fun We49Root() {
    var screen by rememberSaveable { mutableStateOf(Screen.HOME) }
    BackHandler(screen != Screen.HOME) { screen = Screen.HOME }
    MaterialTheme(colorScheme = colors) {
        Surface(Modifier.fillMaxSize()) {
            Column(
                Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (screen != Screen.HOME) Text(screen.name.lowercase().replaceFirstChar { it.uppercase() }, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                when (screen) {
                    Screen.HOME -> Home { screen = it }
                    Screen.LIBRARY -> Library()
                    Screen.GRAPHICS -> Graphics()
                    Screen.CONTROLLER -> Controller()
                    Screen.PERFORMANCE -> Performance()
                    Screen.ABOUT -> About()
                }
            }
        }
    }
}

@Composable
private fun Home(open: (Screen) -> Unit) {
    val context = LocalContext.current
    val game = remember { GameLibrary(context).selected() }
    Image(painterResource(R.drawable.header_logo), "WE49 Android", Modifier.fillMaxWidth())
    Image(painterResource(R.drawable.cover_placeholder), "Game cover placeholder", Modifier.height(180.dp))
    Text("Winning Eleven 49 Addon — Based on World Soccer Winning Eleven 10 (PlayStation 2 Edition)", textAlign = TextAlign.Center)
    Button(
        onClick = {
            if (game == null) open(Screen.LIBRARY)
            else context.startActivity(Intent(context, EmulatorActivity::class.java).putExtra(EmulatorActivity.EXTRA_URI, game.uri))
        },
        Modifier.fillMaxWidth().height(56.dp),
    ) { Text("PLAY NOW", fontSize = 20.sp, fontWeight = FontWeight.Black) }
    Text(game?.let { "Selected: ${it.name}" } ?: "No game imported yet", color = Color.Gray)
    listOf(
        "Game library" to Screen.LIBRARY, "Graphics settings" to Screen.GRAPHICS, "Controller settings" to Screen.CONTROLLER,
        "Performance settings" to Screen.PERFORMANCE, "About" to Screen.ABOUT,
    ).forEach { (label, target) ->
        FilledTonalButton(
            { open(target) }, Modifier.fillMaxWidth(),
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = Color(0xFF15233F), contentColor = Color.White),
        ) { Text(label) }
    }
}

@Composable
private fun Library() {
    val context = LocalContext.current
    val library = remember { GameLibrary(context) }
    val scope = rememberCoroutineScope()
    var games by remember { mutableStateOf(library.all()) }
    var selected by remember { mutableStateOf(library.selected()) }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    fun refresh() { games = library.all(); selected = library.selected() }

    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { GameImporter.import(context, uri) } }
            result.onSuccess { library.add(it); refresh(); message = "Imported ${it.name}" }
                .onFailure { message = "Import failed: ${it.message}" }
            busy = false
        }
    }
    Button({ pick.launch(arrayOf("*/*")) }, enabled = !busy) { Text("Import ISO") }
    if (busy) CircularProgressIndicator()
    if (message.isNotEmpty()) Text(message)
    games.forEach { game ->
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text(game.name, fontWeight = FontWeight.Bold)
                Text("${"%.2f".format(game.size / 1e9)} GB · ${game.serial.ifEmpty { "no serial" }} · ${game.video.ifEmpty { "video mode not stated" }}")
                Text(game.boot, color = Color.Gray, fontSize = 12.sp)
                Row {
                    TextButton({ library.select(game); refresh() }) { Text(if (game == selected) "Selected ✓" else "Select") }
                    TextButton({ library.remove(game); refresh() }) { Text("Remove") }
                }
            }
        }
    }
    MemoryCardExport()
}

@Composable
private fun MemoryCardExport() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf("") }
    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            message = withContext(Dispatchers.IO) {
                runCatching {
                    val root = context.filesDir.resolve("play")
                    val files = listOf("vfs/mc0", "vfs/mc1").flatMap { root.resolve(it).walkTopDown().filter { f -> f.isFile }.toList() }
                    require(files.isNotEmpty()) { "No memory card data yet." }
                    ZipOutputStream(context.contentResolver.openOutputStream(uri)!!).use { zip ->
                        files.forEach { file ->
                            zip.putNextEntry(ZipEntry(file.relativeTo(root).path))
                            file.inputStream().use { it.copyTo(zip) }
                        }
                    }
                    "Exported ${files.size} files"
                }.getOrElse { "Export failed: ${it.message}" }
            }
        }
    }
    OutlinedButton({ create.launch("we49-memory-card.zip") }) { Text("Back up memory card") }
    if (message.isNotEmpty()) Text(message)
}

@Composable
private fun <T> Choice(title: String, options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text(title, fontWeight = FontWeight.Bold)
        options.forEach { option ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(option == selected, { onSelect(option) })
                Text(label(option))
            }
        }
    }
}

@Composable
private fun Toggle(title: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f))
        Switch(value, onChange)
    }
}

@Composable
private fun Graphics() {
    val context = LocalContext.current
    val settings = remember { Settings(context) }
    var version by remember { mutableIntStateOf(0) }
    fun change(block: () -> Unit) { block(); version++ }
    key(version) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Preset.entries.forEach { p -> OutlinedButton({ change { settings.apply(p) } }) { Text(p.label, fontSize = 12.sp) } }
        }
        Choice("Renderer (applies on next launch)", Renderer.entries, settings.renderer, { it.label }) { change { settings.renderer = it } }
        Choice("Internal resolution (OpenGL ES only)", listOf(1, 2, 3, 4), settings.resolution, { "${it}x" }) { change { settings.resolution = it } }
        Choice("Aspect", Aspect.entries, settings.aspect, { it.label }) { change { settings.aspect = it } }
        Toggle("Force bilinear filtering (OpenGL ES)", settings.bilinear) { change { settings.bilinear = it } }
        Toggle("16:9 output (stretches the picture)", settings.widescreen) { change { settings.widescreen = it } }
        Toggle("Limit frame rate to game timing", settings.limitFrameRate) { change { settings.limitFrameRate = it } }
        Toggle("Audio", settings.audio) { change { settings.audio = it } }
        Toggle("Show FPS", settings.showFps) { change { settings.showFps = it } }
    }
}

@Composable
private fun Setting(title: String, initial: Float, range: ClosedFloatingPointRange<Float>, save: (Float) -> Unit) {
    var value by remember { mutableFloatStateOf(initial) }
    Text("$title: ${"%.2f".format(value)}", Modifier.fillMaxWidth())
    Slider(value, { value = it }, valueRange = range, onValueChangeFinished = { save(value) })
}

@Composable
private fun Controller() {
    val context = LocalContext.current
    val settings = remember { Settings(context) }
    var leftHanded by remember { mutableStateOf(settings.leftHanded) }
    Setting("Button size", settings.buttonScale, 0.7f..1.4f) { settings.buttonScale = it }
    Setting("Opacity", settings.opacity, 0.15f..1f) { settings.opacity = it }
    Setting("Stick deadzone", settings.deadzone, 0f..0.4f) { settings.deadzone = it }
    Setting("Response curve (1 = linear)", settings.curve, 0.5f..2.5f) { settings.curve = it }
    Toggle("Left-handed layout", leftHanded) { leftHanded = it; settings.leftHanded = it }
    Button({
        context.startActivity(Intent(context, EmulatorActivity::class.java).putExtra(EmulatorActivity.EXTRA_EDIT, true))
    }) { Text("Move buttons") }
}

@Composable
private fun Performance() {
    val context = LocalContext.current
    val settings = remember { Settings(context) }
    val manager = remember { PerformanceManager(context) }
    var live by remember { mutableStateOf("Measuring…") }
    var version by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            live = "App CPU: ${manager.cpuPercent()}% of one core\nApp memory: ${manager.memoryMb()} MB\nThermal: ${manager.thermal()}"
        }
    }
    key(version) {
        val current = Profile.entries.firstOrNull { it.preset.resolution == settings.resolution && it.preset.bilinear == settings.bilinear }
        Text("Renderer: ${settings.renderer.label} · ${settings.resolution}x · profile: ${current?.label ?: "custom"}")
        Choice<Profile?>("Profile", Profile.entries, current, { it!!.label }) { settings.apply(it!!.preset); version++ }
        OutlinedButton({ settings.reset(); version++ }) { Text("Reset all settings") }
    }
    Text(live)
    Text(manager.device(), color = Color.Gray)
    Text("Game FPS is shown on screen while playing.", color = Color.Gray)
}

@Composable
private fun About() {
    val context = LocalContext.current
    val license = remember { runCatching { context.assets.open("LICENSE-Play.txt").bufferedReader().readText() }.getOrDefault("") }
    Text("WE49 Android 0.1.0 — development build. Compatibility with Winning Eleven 49 Addon has not been tested.")
    Text("Not affiliated with Konami or Sony. No game, BIOS or proprietary assets are included.")
    Text("Diagnostics", fontWeight = FontWeight.Bold)
    Text(remember { diagnostics(context) }, fontSize = 12.sp)
    Text("PS2 core: Play! by Jean-Philip Desjardins", fontWeight = FontWeight.Bold)
    Text(license, fontSize = 11.sp)
}
