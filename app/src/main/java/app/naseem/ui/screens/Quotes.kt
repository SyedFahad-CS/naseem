package app.naseem.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.naseem.AppVm
import app.naseem.data.Content
import app.naseem.data.Quote
import java.time.LocalDate
import app.naseem.ui.Body
import app.naseem.ui.Eyebrow
import app.naseem.ui.FlatCard
import app.naseem.ui.LocalPalette
import app.naseem.ui.TopBar
import dev.liquiddroid.compose.LiquidPane

/** Small in-memory cache of quote collections, so a screen never blocks on file IO for them. */
@Composable
fun rememberQuotes(vm: AppVm): List<Quote> {
    val quoted by vm.quotes.collectAsState()
    return quoted.orEmpty()
}

/** Today's quote from an already parsed list; null until the list has loaded. */
fun quoteOf(list: List<Quote>, date: LocalDate = LocalDate.now()): Quote? =
    if (list.isEmpty()) null else Content.quoteOfDay(list, date)

/** Today's quote on top, then the whole collection. Every quote carries its source and grade. */
@Composable
fun QuotesScreen(vm: AppVm, back: () -> Unit) {
    val p = LocalPalette.current
    val all = rememberQuotes(vm)
    val today = quoteOf(all)
    Column(Modifier.fillMaxSize()) {
        TopBar("Daily quotes", back)
        LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(20.dp).let { PaddingValues(it.calculateLeftPadding(androidx.compose.ui.unit.LayoutDirection.Ltr), it.calculateTopPadding(), it.calculateRightPadding(androidx.compose.ui.unit.LayoutDirection.Ltr), 20.dp + app.naseem.ui.LocalBottomInset.current) }, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (today != null) item(key = "today") {
                LiquidPane(modifier = Modifier.fillMaxWidth(), shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp)) {
                    Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Eyebrow("Today")
                        Text("“${today.text}”", color = p.text, fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold)
                        Body("${today.author} · ${today.source}", muted = true, size = 13)
                    }
                }
            }
            item(key = "header") { Eyebrow("All quotes · ${all.size}") }
            itemsIndexed(all, key = { _, q -> q.id }, contentType = { _, _ -> "quote" }) { _, q ->
                FlatCard(Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Body("“${q.text}”")
                        Row { Body("${q.author} · ${q.source}${if (q.grade.isNotBlank()) " · ${q.grade}" else ""}", muted = true, size = 12) }
                    }
                }
            }
        }
    }
}
