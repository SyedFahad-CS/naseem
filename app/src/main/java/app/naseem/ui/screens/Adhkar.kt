package app.naseem.ui.screens

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.naseem.data.Content
import app.naseem.data.Dhikr
import app.naseem.data.DhikrGroup
import app.naseem.ui.Body
import app.naseem.ui.Chip
import app.naseem.ui.Eyebrow
import app.naseem.ui.Haptics
import app.naseem.ui.Heading
import app.naseem.ui.LocalBottomInset
import app.naseem.ui.LocalPalette
import app.naseem.ui.PillButton
import app.naseem.ui.TopBar
import dev.liquiddroid.compose.LiquidButton
import app.naseem.ui.AppPane
import dev.liquiddroid.compose.LiquidSegments
import dev.liquiddroid.liquid.ButtonStyle
import dev.liquiddroid.compose.GlassButtonSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** Per-day progress for every routine, kept in SharedPreferences. No streaks: it only remembers where you are today. */
private object AdhkarStore {
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("naseem_adhkar", Context.MODE_PRIVATE)
    fun today(): String = LocalDate.now().toString()

    fun load(ctx: Context, day: String, group: String): Map<String, Int> {
        val raw = prefs(ctx).getString("p:$day:$group", "") ?: ""
        val out = HashMap<String, Int>()
        raw.split(';').forEach { kv ->
            val i = kv.indexOf('=')
            if (i > 0) kv.substring(i + 1).toIntOrNull()?.let { out[kv.substring(0, i)] = it }
        }
        return out
    }

    fun save(ctx: Context, day: String, group: String, progress: Map<String, Int>) {
        prefs(ctx).edit().putString("p:$day:$group", progress.entries.joinToString(";") { "${it.key}=${it.value}" }).apply()
    }

    /** (counts done, counts total) for one routine today. */
    fun summary(ctx: Context, day: String, g: DhikrGroup): Pair<Int, Int> {
        val prog = load(ctx, day, g.id)
        var a = 0
        var b = 0
        g.items.forEach { b += it.count; a += minOf(prog[it.id] ?: 0, it.count) }
        return a to b
    }
}

private val routineHint = mapOf(
    "morning" to "After Fajr, until sunrise",
    "evening" to "After Asr, until Maghrib",
    "after_salah" to "After every obligatory prayer",
    "tasbih_fatima" to "33 · 33 · 34 after prayer or before sleep",
    "before_sleep" to "When you go to bed",
    "waking" to "When you wake up",
    "travel" to "Leaving home and on the road",
    "daily_life" to "Eating, dressing, entering the mosque",
)

@Composable
internal fun Bar(fraction: Float, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Box(modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(p.line)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(6.dp).clip(CircleShape).background(p.accent))
    }
}

@Composable
private fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    LiquidSegments(
        items = options.mapIndexed { i, o -> i to o },
        selected = selected,
        onSelected = onSelect,
        modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth(),
        height = 44.dp,
    )
}

/** One tab for remembrance: guided Adhkar routines and a free Tasbeeh counter. */
@Composable
fun AdhkarScreen(haptics: Boolean = true) {
    val ctx = LocalContext.current.applicationContext
    val groups by produceState<List<DhikrGroup>>(emptyList()) {
        value = withContext(Dispatchers.IO) { Content.adhkar(ctx) }
    }
    var seg by rememberSaveable { mutableIntStateOf(0) }
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    val g = groups.firstOrNull { it.id == openId }
    if (g != null) {
        BackHandler { openId = null }
        Session(g, haptics) { openId = null }
        return
    }
    Column(Modifier.fillMaxSize()) {
        Heading("Adhkar", Modifier.padding(start = 20.dp, top = 14.dp, end = 20.dp, bottom = 12.dp))
        Segmented(listOf("Adhkar", "Tasbeeh"), seg) { seg = it }
        if (seg == 0) RoutineList(groups) { openId = it } else TasbeehPane(haptics, Modifier.weight(1f))
    }
}

@Composable
private fun RoutineList(groups: List<DhikrGroup>, open: (String) -> Unit) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val day = remember { AdhkarStore.today() }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 24.dp + LocalBottomInset.current),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "groups") {
            AppPane(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
                Column(Modifier.fillMaxWidth()) {
                    groups.forEachIndexed { idx, grp ->
                        val (a, b) = AdhkarStore.summary(ctx, day, grp)
                        val complete = b > 0 && a >= b
                        Column(
                            Modifier.fillMaxWidth().clickable { open(grp.id) }.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(grp.title, color = p.text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                    Body(routineHint[grp.id] ?: "${grp.items.size} supplications", muted = true, size = 12)
                                }
                                Text(if (complete) "Done ✓" else if (a > 0) "$a / $b" else "${grp.items.size}", color = if (complete) p.accent else p.muted, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                            if (a > 0) Bar(a.toFloat() / b)
                        }
                        if (idx != groups.lastIndex) Box(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(1.dp)
                                .background(p.line.copy(alpha = (p.line.alpha * 0.65f).coerceAtLeast(0.08f))),
                        )
                    }
                }
            }
        }
        item {
            Body("Texts and references come from standard collections. Entries marked “to be verified” have not yet been checked against a printed source.", muted = true, size = 12)
        }
    }
}

/** The big round tap target: a progress ring with the running count inside. */
@Composable
internal fun TapRing(count: Int, total: Int, caption: String, size: Dp, onTap: () -> Unit) {
    val p = LocalPalette.current
    val frac = if (total <= 0) 0f else (count.toFloat() / total).coerceIn(0f, 1f)
    AppPane(modifier = Modifier.size(size), shape = CircleShape, onClick = onTap) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val w = 8.dp.toPx()
                val inset = w / 2
                val d = Size(this.size.width - w, this.size.height - w)
                drawArc(color = p.line, startAngle = 0f, sweepAngle = 360f, useCenter = false, topLeft = Offset(inset, inset), size = d, style = Stroke(w))
                if (frac > 0f) drawArc(color = p.accent, startAngle = -90f, sweepAngle = 360f * frac, useCenter = false, topLeft = Offset(inset, inset), size = d, style = Stroke(w, cap = StrokeCap.Round))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("$count", color = p.text, fontSize = (size.value * 0.30f).sp, fontWeight = FontWeight.Bold)
                Body(caption, muted = true, size = 13)
            }
        }
    }
}

@Composable
private fun Session(g: DhikrGroup, haptics: Boolean, close: () -> Unit) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val day = remember { AdhkarStore.today() }
    val progress = remember(g.id) { mutableStateMapOf<String, Int>().also { it.putAll(AdhkarStore.load(ctx, day, g.id)) } }
    val log = remember(g.id) { mutableStateListOf<String>() }
    val scope = rememberCoroutineScope()

    fun counted(d: Dhikr): Int = minOf(progress[d.id] ?: 0, d.count)
    fun finished(d: Dhikr): Boolean = counted(d) >= d.count

    var index by rememberSaveable(g.id) { mutableIntStateOf(g.items.indexOfFirst { !finished(it) }.coerceAtLeast(0)) }
    val last = g.items.size - 1
    val at = index.coerceIn(0, last)

    fun persist() = AdhkarStore.save(ctx, day, g.id, progress)

    fun advance(from: Int) {
        val n = g.items.size
        for (k in 1..n) {
            val j = (from + k) % n
            if (!finished(g.items[j])) { index = j; return }
        }
    }

    fun tap() {
        val d = g.items[at]
        val cur = progress[d.id] ?: 0
        if (cur >= d.count) return
        progress[d.id] = cur + 1
        log.add(d.id)
        persist()
        if (cur + 1 >= d.count) {
            Haptics.done(ctx, haptics)
            val from = at
            scope.launch { delay(380); if (index == from) advance(from) }
        } else Haptics.tick(ctx, haptics)
    }

    fun undo() {
        if (log.isEmpty()) return
        val id = log.removeAt(log.lastIndex)
        val n = (progress[id] ?: 0) - 1
        if (n <= 0) progress.remove(id) else progress[id] = n
        val where = g.items.indexOfFirst { it.id == id }
        if (where >= 0) index = where
        persist()
        Haptics.tick(ctx, haptics)
    }

    fun reset() { progress.clear(); log.clear(); index = 0; persist() }

    BackHandler { close() }
    val total = g.items.sumOf { it.count }
    val done = g.items.sumOf { counted(it) }
    val allDone = g.items.all { finished(it) }
    val d = g.items[at]

    Column(Modifier.fillMaxSize()) {
        TopBar(g.title, close)
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Bar(if (total == 0) 0f else done.toFloat() / total)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Body(if (allDone) "All ${g.items.size} complete" else "${at + 1} of ${g.items.size}", Modifier.weight(1f), muted = true, size = 13)
                LiquidButton(
                    title = "Undo",
                    onClick = { undo() },
                    enabled = log.isNotEmpty(),
                    style = ButtonStyle.Regular,
                    size = GlassButtonSize.Small,
                )
            }
        }
        if (allDone) {
            Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp), contentAlignment = Alignment.Center) {
                AppPane(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                        Text("Alhamdulillah", color = p.accent, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                        Body("You finished ${g.title.lowercase()}. May Allah accept it.", muted = true)
                        PillButton("Done", filled = true) { close() }
                        PillButton("Start over", filled = false) { reset() }
                    }
                }
            }
            Box(Modifier.height(LocalBottomInset.current))
        } else {
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Eyebrow(d.title)
                Text(d.arabic, color = p.text, fontSize = 28.sp, lineHeight = 54.sp, textAlign = TextAlign.Center, fontFamily = FontFamily.Serif, modifier = Modifier.fillMaxWidth())
                if (d.meaning.isNotBlank()) Body(d.meaning, muted = true, size = 15)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (d.source.isNotBlank()) Box(Modifier.weight(1f)) { Eyebrow(d.source) }
                    if (!d.verified) Text(
                        "to be verified", color = p.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(p.accent.copy(alpha = 0.12f)).padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
            Column(Modifier.fillMaxWidth().padding(bottom = 14.dp + LocalBottomInset.current), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (g.items.size <= 16) Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    g.items.forEachIndexed { i, it ->
                        val fin = finished(it)
                        Box(Modifier.size(if (i == at) 10.dp else 7.dp).clip(CircleShape).background(if (fin || i == at) p.accent else p.line))
                    }
                }
                TapRing(counted(d), d.count, if (d.count == 1) "tap when done" else "of ${d.count}", 168.dp) { tap() }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Chip("‹ Previous", false) { if (at > 0) index = at - 1 }
                    Chip("Next ›", false) { if (at < last) index = at + 1 }
                }
            }
        }
    }
}
