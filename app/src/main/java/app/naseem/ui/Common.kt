package app.naseem.ui

import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.liquiddroid.compose.GlassSymbol
import dev.liquiddroid.compose.LiquidIconButton
import dev.liquiddroid.compose.LiquidButton
import dev.liquiddroid.compose.material3.FilterChip as LiquidFilterChip
import dev.liquiddroid.liquid.ButtonStyle
import kotlinx.coroutines.delay
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

val CardShape = RoundedCornerShape(22.dp)

/**
 * Height of the floating glass chrome (nav bar, mini-player, system bar) at the bottom. Pages scroll underneath it so the glass has real content
 * to show through; each scrolling screen adds this to its bottom content padding so the last item can still be reached.
 */
val LocalBottomInset = androidx.compose.runtime.staticCompositionLocalOf { 0.dp }

/**
 * The standard card: a solid surface with a hairline edge that gets slightly stronger when the card can be pressed. Cards and list rows stay
 * solid so scrolling stays fast; LiquidDroid glass is used for controls, bars and the floating navigation/player chrome.
 */
@Composable
fun GlassCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, padding: PaddingValues = PaddingValues(16.dp), content: @Composable () -> Unit) {
    FlatCard(modifier, onClick, padding, content = content)
}

@Composable
fun FlatCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, padding: PaddingValues = PaddingValues(16.dp), shape: Shape = CardShape, content: @Composable () -> Unit) {
    val p = LocalPalette.current
    var m = modifier.clip(shape).background(p.surface)
    if (onClick != null) m = m.clickable(onClick = onClick)
    Box(m.padding(padding)) { content() }
}

@Composable
fun Heading(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier = modifier, color = LocalPalette.current.text, fontSize = 26.sp, fontWeight = FontWeight.Bold)
}

@Composable
fun Eyebrow(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(), modifier = modifier, color = LocalPalette.current.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
}

@Composable
fun Body(text: String, modifier: Modifier = Modifier, muted: Boolean = false, size: Int = 15) {
    val p = LocalPalette.current
    Text(text, modifier = modifier, color = if (muted) p.muted else p.text, fontSize = size.sp, lineHeight = (size * 1.45f).sp, fontWeight = FontWeight.Medium)
}

@Composable
fun PillButton(text: String, modifier: Modifier = Modifier, filled: Boolean = true, onClick: () -> Unit) {
    val p = LocalPalette.current
    val content: @Composable RowScope.() -> Unit = {
        Text(text, color = if (filled) p.onAccent else p.text, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
    LiquidButton(
        onClick = onClick,
        modifier = modifier,
        style = if (filled) ButtonStyle.Prominent else ButtonStyle.Regular,
        content = content,
    )
}

@Composable
fun TopBar(title: String, onBack: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (onBack != null) {
            LiquidIconButton(
                symbol = GlassSymbol.Back,
                contentDescription = "Back",
                size = 40.dp,
                onClick = onBack,
            )
        }
        Heading(title)
    }
}

@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    if (LocalGlassTier.current == GlassTier.Full) {
        LiquidFilterChip(
            selected = selected,
            onClick = onClick,
            label = { Text(text, color = if (selected) p.onAccent else p.text, fontSize = 13.sp, fontWeight = FontWeight.Bold) },
        )
    } else {
        Box(
            Modifier.clip(RoundedCornerShape(50))
                .background(if (selected) p.accent else p.surface2)
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(text, color = if (selected) p.onAccent else p.text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/** True only while this composition's lifecycle owner is resumed, so clocks and animations can pause in the background. */
@Composable
private fun rememberResumed(): State<Boolean> {
    val owner = LocalLifecycleOwner.current
    val resumed = remember { mutableStateOf(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> resumed.value = true
                Lifecycle.Event.ON_PAUSE -> resumed.value = false
                else -> {}
            }
        }
        owner.lifecycle.addObserver(observer)
        resumed.value = owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    return resumed
}

@Composable
private fun rememberClock(periodMs: Long): State<ZonedDateTime> {
    val s = remember { mutableStateOf(ZonedDateTime.now()) }
    val resumed by rememberResumed()
    LaunchedEffect(resumed, periodMs) {
        if (!resumed) return@LaunchedEffect
        s.value = ZonedDateTime.now()
        while (true) {
            val wait = (periodMs - System.currentTimeMillis() % periodMs).coerceAtLeast(1L)
            delay(wait)
            s.value = ZonedDateTime.now()
        }
    }
    return s
}

/**
 * Minute-granular clock for dates and times; only composables that read it recompose, and it stops while the screen is not resumed.
 * Use [rememberSecondNow] only inside a visible countdown.
 */
@Composable
fun rememberNow(): State<ZonedDateTime> = rememberClock(60_000L)

/** Whole-second clock for a visible countdown. Stops while the screen is not resumed or the countdown leaves the composition. */
@Composable
fun rememberSecondNow(): State<ZonedDateTime> = rememberClock(1_000L)

/** Reads Android's animator duration scale (0 when system animations are disabled, 1 at default speed). */
fun animatorDurationScale(ctx: Context): Float =
    runCatching { Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) }
        .getOrDefault(1f)
        .coerceAtLeast(0f)

/** System animation setting, off while the screen is paused, for static sky and onboarding scenes in reduced-motion mode. */
@Composable
fun rememberAnimationsEnabled(): Boolean {
    val ctx = LocalContext.current
    val resumed by rememberResumed()
    // Re-read on resume so toggling system animations takes effect without restarting the app.
    val systemOn = remember(ctx, resumed) { animatorDurationScale(ctx) > 0f }
    return resumed && systemOn
}

fun clock(t: ZonedDateTime?, use24: Boolean): String =
    if (t == null) "--:--" else t.format(DateTimeFormatter.ofPattern(if (use24) "HH:mm" else "h:mm a"))

fun countdown(totalSeconds: Long): String {
    val s = totalSeconds.coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%02d:%02d".format(m, sec)
}
