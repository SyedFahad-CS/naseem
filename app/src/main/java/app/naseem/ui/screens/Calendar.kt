package app.naseem.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalContext
import app.naseem.data.Occasion
import app.naseem.data.Occasions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.naseem.data.UserSettings
import app.naseem.ui.Body
import app.naseem.ui.Chip
import app.naseem.ui.Eyebrow
import app.naseem.ui.Hijri
import app.naseem.ui.LocalPalette
import app.naseem.ui.AppPane
import app.naseem.ui.TopBar
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun CalendarScreen(s: UserSettings, back: () -> Unit) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val zone = s.place?.zone ?: java.time.ZoneId.systemDefault()
    val today = remember { LocalDate.now(zone) }
    val todayH = remember(today, s.hijriOffset) { Hijri.of(today, s.hijriOffset) }
    var shift by remember { mutableIntStateOf(0) }
    var picked by remember { mutableStateOf<LocalDate?>(null) }
    // month being shown
    val index = (todayH.year * 12 + (todayH.month - 1)) + shift
    val year = Math.floorDiv(index, 12)
    val month = Math.floorMod(index, 12) + 1
    val first = remember(year, month, s.hijriOffset) { Hijri.toGregorian(year, month, 1, s.hijriOffset) }
    val length = remember(year, month) { Hijri.monthLength(year, month) }
    // occasions of each day in this month, from the bundled calendar (exact dates 2026-2029, repeating by Hijri date outside that)
    val monthEvents by produceState<Map<Int, List<Occasion>>>(emptyMap(), year, month, first, s.hijriOffset) {
        value = if (first == null) emptyMap() else withContext(Dispatchers.IO) {
            (1..length).associateWith { d ->
                val g = first.plusDays((d - 1).toLong())
                Occasions.on(ctx, g, Hijri.Day(year, month, d))
            }.filterValues { it.isNotEmpty() }
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = app.naseem.ui.LocalBottomInset.current)) {
        TopBar("Calendar", back)
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Chip("‹", false) { shift -= 1 }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${Hijri.months[month - 1]} $year AH", color = p.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    if (first != null) Body("${first.format(DateTimeFormatter.ofPattern("MMM yyyy"))} – ${first.plusDays((length - 1).toLong()).format(DateTimeFormatter.ofPattern("MMM yyyy"))}", muted = true, size = 12)
                }
                Chip("›", false) { shift += 1 }
            }
            if (first == null) {
                Body("This month is outside the range of the built-in Hijri calendar.", muted = true)
            } else {
                val lead = first.dayOfWeek.value % 7  // Sunday first
                Row(Modifier.fillMaxWidth()) {
                    listOf("S", "M", "T", "W", "T", "F", "S").forEach { Text(it, Modifier.weight(1f), color = p.muted, fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center) }
                }
                val cells = lead + length
                val rows = (cells + 6) / 7
                for (r in 0 until rows) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (c in 0 until 7) {
                            val day = r * 7 + c - lead + 1
                            if (day < 1 || day > length) {
                                Box(Modifier.weight(1f).aspectRatio(1f))
                            } else {
                                val g = first.plusDays((day - 1).toLong())
                                val isToday = g == today
                                val evs = monthEvents[day]
                                val marked = evs != null
                                val sel = picked == g
                                Box(
                                    Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(12.dp))
                                        .background(if (isToday) p.accent else if (sel || marked) p.surface2 else Color.Transparent)
                                        .clickable { picked = if (sel) null else g },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("$day", color = if (isToday) p.onAccent else p.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                        Text("${g.dayOfMonth}", color = if (isToday) p.onAccent else p.muted, fontSize = 10.sp)
                                        if (marked) Box(Modifier.padding(top = 2.dp).size(5.dp).clip(CircleShape).background(if (isToday) p.onAccent else p.accent))
                                    }
                                }
                            }
                        }
                    }
                }
                val pk = picked
                val shown: List<Pair<Int, Occasion>> = if (pk != null) {
                    val d = (java.time.temporal.ChronoUnit.DAYS.between(first, pk) + 1).toInt()
                    monthEvents[d].orEmpty().map { d to it }
                } else monthEvents.flatMap { (d, l) -> l.map { d to it } }
                if (pk != null && shown.isEmpty()) AppPane(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) { Body("Nothing marked on ${pk.format(DateTimeFormatter.ofPattern("EEE d MMM"))}.", Modifier.padding(16.dp), muted = true, size = 14) }
                if (shown.isNotEmpty()) AppPane(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Eyebrow(if (pk != null) pk.format(DateTimeFormatter.ofPattern("EEEE d MMMM")) else "This month")
                        shown.forEach { (d, o) ->
                            val g = first.plusDays((d - 1).toLong())
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(o.title, color = p.text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                Body("$d ${Hijri.months[month - 1]} · ${g.format(DateTimeFormatter.ofPattern("EEE d MMM"))} · " + when (o.kind) { 'B' -> "Celebration"; 'M' -> "Commemoration"; else -> "Event" } + (if (o.approx) " · approximate" else ""), muted = true, size = 12)
                                if (pk != null && !o.approx && o.about.isNotBlank()) Body(o.about, size = 13)
                            }
                        }
                        if (pk == null && shown.any { !it.second.approx }) Body("Tap a day to read about it.", muted = true, size = 12)
                    }
                }
                Body("Day numbers follow the Umm al-Qura calendar (adjust by a day in Settings). Occasions come from the bundled ShiaCal calendar for 1448–1450 AH (Jun 2026 – May 2029) on its own dates, so one can sit a day off the Hijri number. Outside that range they repeat by Hijri date and are approximate.", muted = true, size = 12)
            }
        }
    }
}
