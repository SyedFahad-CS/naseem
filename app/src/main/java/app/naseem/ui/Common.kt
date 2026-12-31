package app.naseem.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.liquiddroid.compose.GlassSymbol
import dev.liquiddroid.compose.LiquidIconButton
import dev.liquiddroid.compose.material3.Button as LiquidMaterialButton
import dev.liquiddroid.compose.material3.FilterChip as LiquidFilterChip
import dev.liquiddroid.compose.material3.OutlinedButton as LiquidOutlinedButton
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
    FlatCard(modifier, onClick, padding, content)
}

@Composable
fun FlatCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, padding: PaddingValues = PaddingValues(16.dp), content: @Composable () -> Unit) {
    val p = LocalPalette.current
    var m = modifier.clip(CardShape).background(p.surface).border(BorderStroke(if (onClick != null) 1.2.dp else 1.dp, if (onClick != null) p.line.copy(alpha = (p.line.alpha * 1.6f).coerceAtMost(0.5f)) else p.line), CardShape)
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
    if (filled) LiquidMaterialButton(onClick = onClick, modifier = modifier, content = content)
    else LiquidOutlinedButton(onClick = onClick, modifier = modifier, content = content)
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
    LiquidFilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(text, color = if (selected) p.onAccent else p.text, fontSize = 13.sp, fontWeight = FontWeight.Bold) },
    )
}

/** A clock that ticks on each whole second; only composables that read it recompose. */
@Composable
fun rememberNow(): State<ZonedDateTime> {
    val s = remember { mutableStateOf(ZonedDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            s.value = ZonedDateTime.now()
            delay(1000L - System.currentTimeMillis() % 1000L)
        }
    }
    return s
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
