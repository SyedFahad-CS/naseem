package app.naseem.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import app.naseem.data.QuranRepo
import app.naseem.data.Reciter
import app.naseem.data.Reciters
import app.naseem.player.Ambient
import app.naseem.player.AyahPlayer
import dev.liquiddroid.compose.GlassRecipe
import dev.liquiddroid.compose.GlassSymbol
import dev.liquiddroid.compose.LiquidIconButton
import dev.liquiddroid.compose.LiquidSlider
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

internal fun AyahPlayer.fraction(): Float = if (!active || durationMs <= 0) 0f else (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)

private fun mmss(ms: Int): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}

/** An ayah's words with the one being recited picked out in the accent colour. Falls back to the plain text until the words have loaded. */
@Composable
fun ReciteText(arabic: String, words: List<Pair<Int, String>>?, current: Int, base: androidx.compose.ui.graphics.Color, accent: androidx.compose.ui.graphics.Color, fontSize: Int, modifier: Modifier = Modifier, align: TextAlign = TextAlign.End) {
    val text = if (words.isNullOrEmpty() || current <= 0) androidx.compose.ui.text.AnnotatedString(arabic) else buildAnnotatedString {
        words.forEachIndexed { i, (pos, w) ->
            if (i > 0) append(" ")
            if (pos == current) withStyle(SpanStyle(color = accent, fontWeight = FontWeight.Bold, background = accent.copy(alpha = 0.25f))) { append(w) } else append(w)
        }
    }
    Text(text, modifier = modifier, color = base, fontSize = fontSize.sp, lineHeight = (fontSize * 1.85f).sp, fontFamily = FontFamily.Serif, textAlign = align, style = TextStyle(textDirection = TextDirection.Rtl))
}

/**
 * The small LiquidDroid glass pane above the navigation while a recitation is active. Tap it to open the full player.
 */
@Composable
fun MiniPlayer(
    player: AyahPlayer,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalPalette.current
    AppPane(
        modifier = modifier.fillMaxWidth(),
        recipe = GlassRecipe.RegularMedium,
        shape = RoundedCornerShape(24.dp),
        onClick = onOpen,
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth().padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(p.surface2), contentAlignment = Alignment.Center) {
                    Text("\u06de", color = p.text, fontSize = 22.sp)
                }
                Column(Modifier.weight(1f)) {
                    Text(player.surahName, color = p.text, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text(
                        if (player.loading) "Loading\u2026" else "Ayah ${player.current} of ${player.total} \u00b7 ${player.reciter.name}",
                        color = p.muted, fontSize = 11.sp, maxLines = 1,
                    )
                }
                LiquidIconButton(
                    symbol = if (player.playing) GlassSymbol.Pause else GlassSymbol.Play,
                    contentDescription = "Play or pause",
                    size = 40.dp,
                    iconSize = 20.dp,
                    onClick = { player.toggle() },
                )
                // stop and dismiss: ends the recitation and removes the player
                LiquidIconButton(
                    symbol = GlassSymbol.Close,
                    contentDescription = "Stop and close player",
                    size = 36.dp,
                    iconSize = 18.dp,
                    onClick = { player.stop() },
                )
            }
            // overall progress through the surah
            MiniPlayerProgress(player, Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 8.dp))
        }
    }
}

@Composable
private fun MiniPlayerProgress(player: AyahPlayer, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val f = player.fraction()
    Box(modifier.height(2.dp).clip(CircleShape).background(p.line)) {
        Box(Modifier.fillMaxWidth(f.coerceIn(0f, 1f)).height(2.dp).background(p.text))
    }
}

/** Whether a reciter has per-word timings for a surah, looked up lazily for the selected reciter and remembered for the session. */
private object WordTimingCache {
    private val known = HashMap<String, Boolean>()

    fun peek(reciterId: String, surah: Int): Boolean? = known["$reciterId:$surah"]

    suspend fun has(reciterId: String, surah: Int): Boolean {
        val key = "$reciterId:$surah"
        known[key]?.let { return it }
        val ok = try {
            val r = Reciters.recitation(reciterId, surah)
            r.verses.any { v -> v.wordAt(v.to) > 0 || v.wordAt(v.from + 1) > 0 }
        } catch (e: Exception) { false }
        known[key] = ok
        return ok
    }
}

private fun initials(name: String): String {
    val parts = name.split(' ', '-').filter { w -> w.isNotEmpty() && w[0].isLetter() }
    return parts.take(2).joinToString("") { w -> w.first().uppercaseChar().toString() }.ifEmpty { "?" }
}

/**
 * Searchable list of every reciter Quran.com offers, each with an initials avatar. When [surah] is given, the selected reciter gets a tag
 * saying whether it has word-by-word timings for that surah ("Word by word") or only verse timings ("Verse by verse"). Only the selected
 * reciter is checked, so opening the list never fires a request per visible row.
 */
@Composable
fun ReciterDialog(list: List<Reciter>, selectedId: String, onPick: (Reciter) -> Unit, surah: Int = 0, onDismiss: () -> Unit) {
    val p = LocalPalette.current
    var q by remember { mutableStateOf("") }
    val shown = remember(list, q) { if (q.isBlank()) list else list.filter { it.name.contains(q.trim(), ignoreCase = true) } }
    var selectedHasTimings by remember(selectedId, surah) { mutableStateOf(if (surah > 0) WordTimingCache.peek(selectedId, surah) else null) }
    LaunchedEffect(selectedId, surah) {
        if (surah > 0 && selectedHasTimings == null) selectedHasTimings = WordTimingCache.has(selectedId, surah)
    }
    Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.clip(RoundedCornerShape(24.dp)).background(p.surface).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Reciter", color = p.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            BasicTextField(
                value = q, onValueChange = { q = it }, singleLine = true, textStyle = TextStyle(color = p.text, fontSize = 15.sp), cursorBrush = SolidColor(p.accent),
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(p.surface2).padding(horizontal = 16.dp, vertical = 10.dp),
                decorationBox = { inner -> if (q.isEmpty()) Text("Search reciters", color = p.muted, fontSize = 15.sp); inner() },
            )
            LazyColumn(Modifier.height(380.dp)) {
                items(shown, key = { it.id }, contentType = { "reciter" }) { r ->
                    val on = r.id == selectedId
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onPick(r); onDismiss() }.padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(Modifier.size(40.dp).clip(CircleShape).background(if (on) p.accent else p.surface2), contentAlignment = Alignment.Center) {
                            Text(initials(r.name), color = if (on) p.onAccent else p.text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(r.name, color = if (on) p.accent else p.text, fontSize = 15.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium)
                            if (surah > 0 && on) {
                                val t = selectedHasTimings
                                Text(
                                    if (t == null) "Checking timings…" else if (t) "Word by word" else "Verse by verse",
                                    color = if (t == true) p.accent else p.muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                        if (on) Text("✓", color = p.accent, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/** The surahs that will play after the current one; tapping one starts it. */
@Composable
private fun QueueDialog(player: AyahPlayer, onDismiss: () -> Unit) {
    val p = LocalPalette.current
    val upcoming = if (player.surah in 1..113) (player.surah + 1..minOf(114, player.surah + 10)).toList() else emptyList()
    Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.clip(RoundedCornerShape(24.dp)).background(p.surface).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Up next", color = p.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("Now playing: ${player.surah}. ${player.surahName}", color = p.accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            if (upcoming.isEmpty()) {
                Text("This is the last surah. Playback stops when it ends.", color = p.muted, fontSize = 14.sp)
            } else {
                if (player.surahInfo == null) Text("Surah names are not available yet, so jumping is off.", color = p.muted, fontSize = 12.sp)
                Text("The recitation continues into these automatically.", color = p.muted, fontSize = 12.sp)
                LazyColumn(Modifier.height(320.dp)) {
                    items(upcoming, key = { it }, contentType = { "surah" }) { n ->
                        val name = player.surahInfo?.invoke(n)?.first ?: "Surah $n"
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { player.jumpToSurah(n); onDismiss() }.padding(horizontal = 8.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("$n", color = p.muted, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(34.dp))
                            Text(name, color = p.text, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

/** Mixes ambient loops under the recitation. Only reachable when assets/ambient/manifest.json lists sounds. */
@Composable
private fun AmbientDialog(onDismiss: () -> Unit) {
    val p = LocalPalette.current
    Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.clip(RoundedCornerShape(24.dp)).background(p.surface).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Ambient sounds", color = p.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("Plays under the recitation. Nothing starts until you switch it on.", color = p.muted, fontSize = 12.sp)
            Text("Overall volume", color = p.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            LiquidSlider(
                value = Ambient.master,
                onValueChange = { v -> Ambient.updateMaster(v) },
                valueRange = 0f..1f,
                modifier = Modifier.fillMaxWidth(),
            )
            Ambient.sounds.forEach { sd ->
                val on = Ambient.isActive(sd.id)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Chip(sd.name, on) { Ambient.toggle(sd.id) }
                    LiquidSlider(
                        value = Ambient.volumeOf(sd.id),
                        onValueChange = { v -> Ambient.setVolume(sd.id, v) },
                        valueRange = 0f..1f,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

/** Only this composable reads the 10 Hz playback position, so the rest of the full player is not recomposed every tick. */
@Composable
private fun FullPlayerProgress(player: AyahPlayer, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    var seekDrag by remember { mutableStateOf<Float?>(null) }
    Column(modifier.fillMaxWidth()) {
        LiquidSlider(
            value = seekDrag ?: player.fraction(),
            onValueChange = { seekDrag = it },
            valueRange = 0f..1f,
            modifier = Modifier.fillMaxWidth(),
            onValueChangeFinished = {
                seekDrag?.let { player.seekToFraction(it) }
                seekDrag = null
            },
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(mmss(player.positionMs), color = p.muted, fontSize = 11.sp)
            Text("-" + mmss((player.durationMs - player.positionMs).coerceAtLeast(0)), color = p.muted, fontSize = 11.sp)
        }
    }
}

/**
 * Full-screen player: a close handle and title on top, the artwork area (here the recited ayah itself, with the current word lit) or
 * the lyrics list, the title block, the LiquidDroid seek bar with times, glass transport buttons, then reciter, queue, lyrics,
 * ambient and sleep timer. Pulling the top bar or the artwork down closes it.
 *
 * [loadVerses] supplies (ayah number, Arabic text) for the lyrics view; by default the cached surah text from [QuranRepo] is used.
 */
@Composable
fun FullPlayer(
    player: AyahPlayer,
    reciters: List<Reciter>,
    onClose: () -> Unit,
    onReciter: (Reciter) -> Unit,
    modifier: Modifier = Modifier,
    loadVerses: (suspend (Int) -> List<Pair<Int, String>>)? = null,
) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var showReciters by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    var showAmbient by remember { mutableStateOf(false) }
    var showLyrics by remember { mutableStateOf(false) }
    var words by remember { mutableStateOf<List<Pair<Int, String>>?>(null) }
    var ayahText by remember { mutableStateOf("") }
    var verses by remember { mutableStateOf<List<Pair<Int, String>>>(emptyList()) }
    var versesFor by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { Ambient.attach(ctx) }
    LaunchedEffect(player.surah, player.current) {
        val s = player.surah; val a = player.current
        if (a > 0) { words = Reciters.words(s, a); ayahText = words?.joinToString(" ") { it.second }.orEmpty() }
    }
    LaunchedEffect(player.surah, showLyrics) {
        val s = player.surah
        if (showLyrics && s > 0 && versesFor != s) {
            verses = emptyList()
            val loader = loadVerses
            val list = try {
                if (loader != null) loader(s) else QuranRepo(ctx.applicationContext).ayahs(s).map { it.number to it.arabic }
            } catch (e: Exception) { emptyList() }
            verses = list
            if (list.isNotEmpty()) versesFor = s
        }
    }
    if (showReciters) ReciterDialog(reciters, player.reciter.id, onReciter, player.surah) { showReciters = false }
    if (showQueue) QueueDialog(player) { showQueue = false }
    if (showAmbient) AmbientDialog { showAmbient = false }

    // pull down to close: the whole screen follows the finger and either slides away or springs back
    val drag = remember { Animatable(0f) }
    val thresholdPx = with(LocalDensity.current) { 140.dp.toPx() }
    val dragMod = Modifier.pointerInput(Unit) {
        detectVerticalDragGestures(
            onDragEnd = { scope.launch { if (drag.value > thresholdPx) onClose() else drag.animateTo(0f) } },
            onDragCancel = { scope.launch { drag.animateTo(0f) } },
            onVerticalDrag = { change, dy -> change.consume(); scope.launch { drag.snapTo((drag.value + dy).coerceAtLeast(0f)) } },
        )
    }

    Box(modifier.fillMaxSize().offset { IntOffset(0, drag.value.roundToInt()) }.background(p.bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 22.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth().then(dragMod), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                LiquidIconButton(
                    symbol = GlassSymbol.Back,
                    contentDescription = "Close player",
                    size = 44.dp,
                    iconSize = 22.dp,
                    onClick = onClose,
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("NOW PLAYING", color = p.muted, fontSize = 9.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
                    Text(if (showLyrics) "Lyrics" else "Quran recitation", color = p.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                LiquidIconButton(
                    symbol = GlassSymbol.Close,
                    contentDescription = "Stop and close player",
                    size = 44.dp,
                    iconSize = 22.dp,
                    onClick = { player.stop(); onClose() },
                )
            }
            if (showLyrics) {
                LiveLyricsView(player, verses, words, modifier = Modifier.weight(1f).fillMaxWidth().padding(top = 8.dp))
            } else {
                Spacer(Modifier.weight(1f))
                // the artwork area: the ayah being recited, word by word
                Box(
                    Modifier.fillMaxWidth().then(dragMod).clip(RoundedCornerShape(32.dp)).background(p.surface).padding(horizontal = 20.dp, vertical = 26.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("AYAH ${player.current}", color = p.muted, fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
                        Box(Modifier.height(190.dp), contentAlignment = Alignment.Center) {
                            Column(Modifier.verticalScrollCompat()) {
                                ActiveReciteText(player, ayahText.ifBlank { "…" }, words, Modifier.fillMaxWidth())
                            }
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
            }
            Text(player.surahName, color = p.text, fontSize = 28.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(
                if (player.error != null) player.error ?: "" else if (player.loading) "Loading recitation…" else "Ayah ${player.current} of ${player.total}",
                color = p.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp), textAlign = TextAlign.Center,
            )
            Text(player.reciter.name, color = p.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp), textAlign = TextAlign.Center)
            Spacer(Modifier.height(10.dp))
            FullPlayerProgress(player)
            Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(26.dp)) {
                LiquidIconButton(
                    symbol = GlassSymbol.PreviousTrack,
                    contentDescription = "Previous ayah",
                    size = 52.dp,
                    iconSize = 24.dp,
                    onClick = { player.previous() },
                )
                LiquidIconButton(
                    symbol = if (player.playing) GlassSymbol.Pause else GlassSymbol.Play,
                    contentDescription = "Play or pause",
                    prominent = true,
                    size = 76.dp,
                    iconSize = 34.dp,
                    onClick = { player.toggle() },
                )
                LiquidIconButton(
                    symbol = GlassSymbol.NextTrack,
                    contentDescription = "Next ayah",
                    size = 52.dp,
                    iconSize = 24.dp,
                    onClick = { player.next() },
                )
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Chip("Reciter", false) { showReciters = true }
                Chip("Lyrics", showLyrics) { showLyrics = !showLyrics }
                Chip("Queue", false) { showQueue = true }
                if (Ambient.sounds.isNotEmpty()) Chip("Ambient", Ambient.activeIds.isNotEmpty()) { showAmbient = true }
                Chip("Stop", false) { player.stop(); onClose() }
                SleepTimerLabel(player.sleepAtMs)
                Chip("Off", player.sleepAtMs == 0L) { player.setSleep(0) }
                listOf(15, 30, 60).forEach { m -> Chip("$m min", false) { player.setSleep(m) } }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

/** Reads player.word locally so FullPlayer does not recompose on every recited word. */
@Composable
private fun ActiveReciteText(player: AyahPlayer, arabic: String, words: List<Pair<Int, String>>?, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    ReciteText(arabic, words, player.word, p.text, p.accent, 28, modifier, TextAlign.Center)
}

/** Reads player.current and player.word locally so FullPlayer does not recompose on every recited word. */
@Composable
private fun LiveLyricsView(player: AyahPlayer, verses: List<Pair<Int, String>>, words: List<Pair<Int, String>>?, modifier: Modifier = Modifier) {
    LyricsView(verses, player.current, player.word, words, onTap = { n -> player.seekToAyah(n) }, modifier = modifier)
}

/** Owns the 1 Hz sleep countdown loop so FullPlayer stays idle when the timer is running. */
@Composable
private fun SleepTimerLabel(sleepAtMs: Long) {
    val p = LocalPalette.current
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(sleepAtMs) {
        while (sleepAtMs != 0L) {
            nowMs = System.currentTimeMillis()
            kotlinx.coroutines.delay(1000)
        }
    }
    val left = if (sleepAtMs == 0L) 0L else ((sleepAtMs - nowMs) / 1000).coerceAtLeast(0)
    Text(if (left > 0) "Sleep · ${countdown(left)}" else "Sleep", color = p.muted, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp))
}

private fun Modifier.verticalScrollCompat(): Modifier = this
