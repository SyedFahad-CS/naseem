package app.naseem.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.naseem.ui.Body
import app.naseem.ui.Heading
import app.naseem.ui.LocalBottomInset
import app.naseem.ui.LocalPalette
import dev.liquiddroid.compose.LiquidPane

private data class Entry(val id: String, val title: String, val note: String)

private val groups = listOf(
    "Worship" to listOf(
        Entry("fasting", "Suhoor & Iftar", "Today's fasting times and duas"),
        Entry("zakat", "Zakat calculator", "A 2.5% estimate from your assets and debts"),
    ),
    "Library" to listOf(
        Entry("duas", "Dua library", "Authentic duas with source and grade"),
        Entry("hadith", "Hadith library", "HadeethEnc in Arabic, English and Urdu (online)"),
        Entry("quotes", "Daily quotes", "Sourced sayings, new every day"),
    ),
    "Time" to listOf(
        Entry("calendar", "Calendar", "Hijri and Gregorian, with occasions"),
    ),
)

/** Features and libraries. Anything about you or your choices (picture, name, theme, location, reminders) is in Settings, opened from your picture on Home. */
@Composable
fun MoreScreen(open: (String) -> Unit) {
    val p = LocalPalette.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 20.dp, top = 14.dp, end = 20.dp, bottom = 20.dp + LocalBottomInset.current),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Heading("More")
        groups.forEach { (title, list) ->
            Text(title, color = p.muted, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 4.dp, top = 6.dp))
            LiquidPane(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
                Column(Modifier.fillMaxWidth()) {
                    list.forEachIndexed { idx, e ->
                        Row(
                            Modifier.fillMaxWidth().clickable { open(e.id) }.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(e.title, color = p.text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                Body(e.note, muted = true, size = 13)
                            }
                            Text("›", color = p.muted, fontSize = 22.sp)
                        }
                        if (idx != list.lastIndex) Spacer(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(1.dp)
                                .background(p.line.copy(alpha = (p.line.alpha * 0.65f).coerceAtLeast(0.08f))),
                        )
                    }
                }
            }
        }
    }
}
