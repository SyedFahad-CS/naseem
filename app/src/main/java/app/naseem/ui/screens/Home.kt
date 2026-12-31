package app.naseem.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import app.naseem.AppVm
import app.naseem.core.Methods
import app.naseem.core.NextInfo
import app.naseem.core.Prayer
import app.naseem.core.PrayerEngine
import app.naseem.data.Content
import app.naseem.data.UserSettings
import app.naseem.ui.Body
import app.naseem.ui.BrandHeader
import app.naseem.ui.Chip
import app.naseem.ui.Eyebrow
import app.naseem.ui.Hijri
import app.naseem.ui.LiveSkyCard
import app.naseem.ui.LocalBottomInset
import app.naseem.ui.LocalPalette
import app.naseem.ui.PillButton
import app.naseem.ui.clock
import app.naseem.ui.countdown
import app.naseem.ui.dayPart
import app.naseem.ui.rememberNow
import app.naseem.ui.rememberSecondNow
import app.naseem.ui.salam
import dev.liquiddroid.compose.LiquidPane
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

private val PrayerPaneShape = RoundedCornerShape(24.dp)

@Composable
fun HomeScreen(vm: AppVm, s: UserSettings, openSub: (String) -> Unit, openSettings: () -> Unit, openProfile: () -> Unit) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val place = s.place
    val now = rememberNow()
    val next by remember(place, s.config) {
        derivedStateOf { place?.let { PrayerEngine.next(now.value, it, s.config) } }
    }

    LazyColumn(
        Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp + LocalBottomInset.current),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { BrandHeader(s, vm, openProfile, Modifier.padding(top = 6.dp)) }
        item {
            Column {
                val zone = place?.zone ?: java.time.ZoneId.systemDefault()
                val today by remember(zone) { derivedStateOf { now.value.withZoneSameInstant(zone).toLocalDate() } }
                val hour by remember(zone) { derivedStateOf { now.value.withZoneSameInstant(zone).hour } }
                Text(salam(s.name), color = p.text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Body("${dayPart(hour)} · ${today.format(DateTimeFormatter.ofPattern("EEEE, d MMMM"))}", muted = true)
                val h = runCatching { Hijri.of(today, s.hijriOffset).toString() }.getOrDefault("")
                Body(listOfNotNull(place?.name, h.ifBlank { null }).joinToString(" · "), muted = true, size = 13)
            }
        }
        if (place == null) {
            item { SetLocationCard(vm, openSettings) }
        } else {
            item {
                var nextPaneHeight by remember { mutableIntStateOf(0) }
                val paneHeight = with(LocalDensity.current) { nextPaneHeight.toDp() }
                Box(Modifier.fillMaxWidth()) {
                    LiveSkyCard(
                        s, now,
                        height = 190.dp + paneHeight,
                        captionBottomPadding = paneHeight + 14.dp,
                    )
                    CompactNext(
                        next, s,
                        Modifier.align(Alignment.BottomCenter).padding(horizontal = 12.dp)
                            .onSizeChanged { nextPaneHeight = it.height },
                    )
                }
            }
            item { FivePrayers(s, now) }
            item { FastingMini(s, now) { openSub("fasting") } }
            item { NightAndMethodCard(s) }
        }
        item {
            val q = remember { Content.quoteOfDay(ctx) }
            LiquidPane(
                modifier = Modifier.fillMaxWidth(),
                shape = PrayerPaneShape,
                onClick = { openSub("quotes") },
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Eyebrow("Quote of the day")
                    Text("“${q.text}”", color = p.text, fontSize = 17.sp, lineHeight = 25.sp, fontWeight = FontWeight.Medium)
                    Body("${q.author} · ${q.source}", muted = true, size = 12)
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Chip("Calendar", false) { openSub("calendar") }
                Chip("Dua library", false) { openSub("duas") }
                Chip("Zakat", false) { openSub("zakat") }
                Chip("Hadith", false) { openSub("hadith") }
            }
        }
    }
}

@Composable
private fun SetLocationCard(vm: AppVm, openSettings: () -> Unit) {
    val ctx = LocalContext.current
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        if (r.values.any { it }) {
            busy = true
            vm.useDeviceLocation(ctx) { err -> busy = false; error = err }
        } else error = "Location permission was not granted. You can search for your city instead."
    }
    LiquidPane(modifier = Modifier.fillMaxWidth(), shape = PrayerPaneShape) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Eyebrow("Welcome")
            Text("Where are you?", color = LocalPalette.current.text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Body("Prayer times are calculated on your phone from your location and date, so they work anywhere in the world and offline.", muted = true)
            PillButton(if (busy) "Finding you…" else "Use my location") {
                val has = ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                if (has) {
                    busy = true
                    vm.useDeviceLocation(ctx) { err -> busy = false; error = err }
                } else launcher.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
            }
            PillButton("Search for a city", filled = false, onClick = openSettings)
            error?.let { Body(it, muted = true, size = 13) }
        }
    }
}

/** One slim pane overlapping the foot of the sky: which prayer is next, how long until it, and when. */
@Composable
private fun CompactNext(next: NextInfo?, s: UserSettings, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    if (next == null) {
        LiquidPane(modifier = modifier.fillMaxWidth(), shape = PrayerPaneShape) {
            Body(
                "Prayer times are not available for this place and date. Try a different high-latitude rule in Settings.",
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                muted = true,
            )
        }
        return
    }
    val friday = next.prayer == Prayer.DHUHR && next.at.dayOfWeek == DayOfWeek.FRIDAY
    // The visible countdown owns the whole-second clock; its text and bar read it in small child composables.
    val secondNow = rememberSecondNow()
    LiquidPane(modifier = modifier.fillMaxWidth(), shape = PrayerPaneShape) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("NEXT", color = p.muted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                    Text(if (friday) "Jumu’ah" else next.prayer.label, color = p.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
                NextCountdownLine(next, secondNow)
                Text("  ·  ${clock(next.at, s.use24)}", color = p.muted, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(8.dp))
            NextProgressBar(next, secondNow)
        }
    }
}

@Composable
private fun NextCountdownLine(next: NextInfo, now: State<ZonedDateTime>) {
    val p = LocalPalette.current
    val local = now.value.withZoneSameInstant(next.at.zone)
    val remaining = Duration.between(local, next.at).seconds
    Text("in ${countdown(remaining)}", color = p.accent, fontSize = 17.sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun NextProgressBar(next: NextInfo, now: State<ZonedDateTime>) {
    val p = LocalPalette.current
    val local = now.value.withZoneSameInstant(next.at.zone)
    val remaining = Duration.between(local, next.at).seconds
    val total = Duration.between(next.prevAt, next.at).seconds.coerceAtLeast(1)
    val progress = (1f - remaining.toFloat() / total).coerceIn(0f, 1f)
    Box(Modifier.fillMaxWidth().height(3.dp).clip(CircleShape).background(p.line)) {
        Box(Modifier.fillMaxWidth(progress).height(3.dp).background(p.accent))
    }
}

/** The five daily prayers in one glass pane; the next one is highlighted. Sunrise stays in the sky card and the night card. */
@Composable
private fun FivePrayers(s: UserSettings, now: State<ZonedDateTime>) {
    val p = LocalPalette.current
    val place = s.place ?: return
    val zone = place.zone
    val date by remember(zone) { derivedStateOf { now.value.withZoneSameInstant(zone).toLocalDate() } }
    val today = remember(date, place, s.config) { PrayerEngine.schedule(date, place, s.config) }
    val nextPrayer by remember(place, s.config) { derivedStateOf { PrayerEngine.next(now.value, place, s.config)?.prayer } }
    LiquidPane(modifier = Modifier.fillMaxWidth(), shape = PrayerPaneShape) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Prayer.entries.filter { it.fard }.forEach { pr ->
                val on = pr == nextPrayer
                val shape = RoundedCornerShape(14.dp)
                Column(
                    Modifier.weight(1f).clip(shape).background(if (on) p.accent else Color.Transparent).padding(vertical = 10.dp, horizontal = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(pr.label, color = if (on) p.onAccent else p.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(3.dp))
                    Text(clock(today[pr.ordinal], s.use24).replace(" ", "\n"), color = if (on) p.onAccent else p.text, fontSize = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, lineHeight = 15.sp)
                }
            }
        }
    }
}

/** Suhoor ends at Fajr, Iftar is at Maghrib: both in one pane, with whichever comes next counting down. Tap for the duas. */
@Composable
private fun FastingMini(s: UserSettings, now: State<ZonedDateTime>, open: () -> Unit) {
    val p = LocalPalette.current
    val place = s.place ?: return
    val zone = place.zone
    val date by remember(zone) { derivedStateOf { now.value.withZoneSameInstant(zone).toLocalDate() } }
    val t = remember(date, place, s.config) { PrayerEngine.schedule(date, place, s.config) }
    val fajr = t[Prayer.FAJR.ordinal]
    val maghrib = t[Prayer.MAGHRIB.ordinal]
    val target = when {
        fajr != null && now.value.isBefore(fajr) -> "Suhoor ends in" to fajr
        maghrib != null && now.value.isBefore(maghrib) -> "Iftar in" to maghrib
        else -> null
    }
    LiquidPane(
        modifier = Modifier.fillMaxWidth(),
        shape = PrayerPaneShape,
        onClick = open,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column { Eyebrow("Suhoor ends"); Text(clock(fajr, s.use24), color = p.text, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
                if (target != null) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) { Eyebrow(target.first); FastingMiniCountdown(target.second) }
                }
                Column(horizontalAlignment = Alignment.End) { Eyebrow("Iftar"); Text(clock(maghrib, s.use24), color = p.text, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun FastingMiniCountdown(target: ZonedDateTime) {
    val p = LocalPalette.current
    val now = rememberSecondNow()
    val secs = Duration.between(now.value, target).seconds
    Text(countdown(secs), color = p.accent, fontSize = 18.sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun NightAndMethodCard(s: UserSettings) {
    val place = s.place ?: return
    val today = LocalDate.now(place.zone)
    val night = remember(today, place, s.config) { PrayerEngine.night(today, place, s.config) }
    val method = Methods.resolve(s.method, place)
    LiquidPane(modifier = Modifier.fillMaxWidth(), shape = PrayerPaneShape) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Eyebrow("Tonight")
            if (night != null) {
                Body("Islamic midnight  ${clock(night.first, s.use24)}")
                Body("Last third of the night begins  ${clock(night.second, s.use24)}")
            }
            Body("Method: ${Methods.names[method]}${if (s.method < 0) " (chosen for your location)" else ""}", muted = true, size = 12)
            Body("Calculated times are an aid; your local mosque timetable is the authority.", muted = true, size = 12)
        }
    }
}
