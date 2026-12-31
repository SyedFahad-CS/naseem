package app.naseem.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import app.naseem.AppVm
import androidx.compose.foundation.layout.heightIn
import app.naseem.data.Ayah
import app.naseem.ui.NaseemSwitch
import app.naseem.data.Bookmarks
import app.naseem.data.JuzStart
import app.naseem.data.Hifz
import app.naseem.data.Keys
import app.naseem.data.Mushaf
import app.naseem.data.MushafRepo
import app.naseem.ui.TajweedLegend
import app.naseem.ui.tajweedAnnotated
import app.naseem.data.MushafPrefs
import app.naseem.data.OfflineCard
import app.naseem.data.PageAyah
import app.naseem.data.QWord
import app.naseem.data.QuranRepo
import app.naseem.data.QuranTranslations
import app.naseem.data.Reciters
import app.naseem.data.Surah
import app.naseem.data.TranslationsPicker
import app.naseem.data.UserSettings
import app.naseem.player.AyahPlayer
import app.naseem.ui.Body
import app.naseem.ui.Chip
import app.naseem.ui.Eyebrow
import app.naseem.ui.Heading
import app.naseem.ui.LocalBottomInset
import app.naseem.ui.LocalPalette
import app.naseem.ui.PillButton
import app.naseem.ui.ReciteText
import app.naseem.ui.ReciterDialog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

// ---------------------------------------------------------------------------------------------------------------------
// Shared pieces: ayah actions, reader settings, Arabic with highlighted words
// ---------------------------------------------------------------------------------------------------------------------

private fun arabicDigits(n: Int) = n.toString().map { '٠' + (it - '0') }.joinToString("")

@Composable
private fun ActionRow(label: String, onClick: () -> Unit) {
    val p = LocalPalette.current
    Text(label, color = p.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 13.dp))
}

/** What you can do with one ayah: hear it from here, bookmark it, copy or share the text. */
@Composable
private fun AyahActions(title: String, arabic: String, translation: String, marked: Boolean, onPlay: () -> Unit, onTafsir: () -> Unit, onBookmark: () -> Unit, onDismiss: () -> Unit, vm: AppVm, surah: Int, ayah: Int, total: Int) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    var memo by remember { mutableStateOf(false) }
    var card by remember { mutableStateOf(false) }
    if (memo) AddToMemorySheet(vm, surah, ayah, total) { memo = false; onDismiss() }
    if (card) ShareCardDialog(title.substringBefore(" $surah:"), surah, ayah, arabic, translation) { card = false; onDismiss() }
    if (memo || card) return
    val text = arabic + "\n\n" + translation + "\n— " + title
    Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.clip(RoundedCornerShape(24.dp)).background(p.surface).padding(14.dp)) {
            Text(title, color = p.text, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp))
            ActionRow("Play from here") { onPlay(); onDismiss() }
            ActionRow("Tafsir") { onTafsir(); onDismiss() }
            ActionRow(if (marked) "Remove bookmark" else "Bookmark") { onBookmark(); onDismiss() }
            ActionRow("Copy") {
                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Quran", text))
                onDismiss()
            }
            ActionRow("Memorise") { memo = true }
            ActionRow("Share") { card = true }
        }
    }
}

/** The reading settings (Quran.com style bottom sheet); [onMode] is kept for old call sites and unused. */
@Composable
internal fun ReaderSettings(vm: AppVm, s: UserSettings, repo: QuranRepo, reading: Boolean, onMode: (Int) -> Unit, onChanged: () -> Unit = {}, onDismiss: () -> Unit) {
    ReadingSheet(vm, s, repo, onChanged = onChanged, onDismiss = onDismiss)
}

/**
 * One ayah's Arabic. With the word data loaded every word is its own tappable cell: a tap recites that word, a long press shows its meaning,
 * the word being recited is lit, and an optional line of translation or transliteration sits under each word. Tajweed colours are plain text
 * (Quran.com's tajweed markup is not split by word), so words are not tappable there. Without word data it falls back to plain text.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AyahArabic(
    a: Ayah, playing: Boolean, words: List<QWord>?, recWords: List<Pair<Int, String>>?, curWord: Int, fontSp: Int, tajweed: String? = null,
    indo: Boolean = false, below: String = "off", hold: String = "tr", tapPos: Int = 0, onWord: (Int) -> Unit = {},
) {
    val p = LocalPalette.current
    val ictx = LocalContext.current
    val indoFont = remember { QuranFonts.indoFamily(ictx) }
    if (tajweed != null && !indo) {
        Text(tajweedAnnotated(tajweed, if (playing) p.accent else p.text, p.dark), color = if (playing) p.accent else p.text, fontSize = fontSp.sp, lineHeight = (fontSp * 1.85f).sp, textAlign = TextAlign.Right, style = TextStyle(textDirection = TextDirection.Rtl), fontFamily = FontFamily.Serif, modifier = Modifier.fillMaxWidth().playingTint(playing))
    } else if (words != null && words.isNotEmpty()) {
        WordFlow(words, playing, curWord, tapPos, fontSp, below, hold, indo, indoFont, onWord)
    } else if (playing && recWords != null && recWords.isNotEmpty()) {
        ReciteText(a.arabic, recWords, curWord, p.text, p.accent, fontSp, Modifier.fillMaxWidth(), TextAlign.Right)
    } else {
        Text(a.arabic, color = if (playing) p.accent else p.text, fontSize = fontSp.sp, lineHeight = (fontSp * 1.85f).sp, textAlign = TextAlign.Right, style = TextStyle(textDirection = TextDirection.Rtl), fontFamily = FontFamily.Serif, modifier = Modifier.fillMaxWidth().playingTint(playing))
    }
}

@OptIn(ExperimentalLayoutApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun WordFlow(words: List<QWord>, playing: Boolean, curWord: Int, tapPos: Int, fontSp: Int, below: String, hold: String, indo: Boolean, indoFont: FontFamily, onWord: (Int) -> Unit) {
    val p = LocalPalette.current
    var tip by remember { mutableIntStateOf(0) }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            words.forEach { w ->
                val on = playing && w.pos == curWord
                val tapped = tapPos == w.pos
                Box {
                    Column(
                        Modifier.clip(RoundedCornerShape(8.dp)).combinedClickable(onClick = { onWord(w.pos) }, onLongClick = { tip = w.pos })
                            .background(if (tapped) WordTapColor.copy(alpha = 0.30f) else if (on) p.accent.copy(alpha = if (p.dark) 0.28f else 0.2f) else androidx.compose.ui.graphics.Color.Transparent).padding(horizontal = 3.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            if (indo && w.indo.isNotBlank()) w.indo else w.arabic, color = if (tapped) WordTapColor else if (on) p.accent else p.text, fontSize = fontSp.sp, lineHeight = (fontSp * (if (indo) 2.0f else 1.7f)).sp,
                            fontFamily = if (indo) indoFont else FontFamily.Serif, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                        )
                        val sub = when (below) { "tr" -> w.gloss; "tl" -> w.translit; else -> "" }
                        if (sub.isNotBlank()) Text(sub, color = if (on) p.accent else p.muted, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 96.dp))
                    }
                    if (tip == w.pos) WordTip(wordTipText(hold, w.gloss, w.translit)) { tip = 0 }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Translation mode: one surah, verse by verse
// ---------------------------------------------------------------------------------------------------------------------

@Composable
internal fun VerseReader(vm: AppVm, s: UserSettings, repo: QuranRepo, surah: Surah, startAyah: Int, close: () -> Unit, onTafsir: (Int, Int) -> Unit, onReading: (Int) -> Unit) {
    val p = LocalPalette.current
    var ayahs by remember { mutableStateOf<List<Ayah>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    val player = vm.player   // app-wide: recitation keeps playing when this reader closes
    val state = rememberLazyListState()
    LaunchedEffect(Unit) { vm.ensureReciters() }
    val reciters by vm.reciters.collectAsState()
    val reciter = reciters.firstOrNull { it.id == s.reciterId } ?: Reciters.default
    var showReciters by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var follow by remember { mutableStateOf(true) }
    var auto by remember { mutableStateOf(false) }
    var recWords by remember { mutableStateOf<List<Pair<Int, String>>?>(null) }
    var glossMap by remember { mutableStateOf<Map<Int, List<QWord>>?>(null) }
    var glossError by remember { mutableStateOf(false) }
    var trMap by remember { mutableStateOf<Map<Int, String>?>(null) }
    val rctx = LocalContext.current
    var trTick by remember { mutableIntStateOf(0) }
    val extraIds = remember(s.quranTranslationId, trTick) { QuranTranslations.selected(rctx).filter { it != s.quranTranslationId } }
    var extras by remember { mutableStateOf<Map<Int, List<String>>>(emptyMap()) }
    val tjOn = remember(trTick, MushafPrefs.rev.intValue) { MushafPrefs.tajweed(rctx) }
    var tjMap by remember { mutableStateOf<Map<Int, String>?>(null) }
    val indoOn = remember(trTick, MushafPrefs.rev.intValue) { MushafPrefs.edition(rctx).indopak }
    val below = remember(trTick, MushafPrefs.rev.intValue) { MushafPrefs.wordBelow(rctx) }
    val hold = remember(trTick, MushafPrefs.rev.intValue) { MushafPrefs.wordHold(rctx) }
    val trLayout = remember(trTick, MushafPrefs.rev.intValue) { MushafPrefs.trLayout(rctx) }
    LaunchedEffect(surah.number, tjOn) {
        tjMap = if (!tjOn) null else try { MushafRepo.tajweed(rctx, surah.number) } catch (e: CancellationException) { throw e } catch (e: Exception) { null }
    }
    LaunchedEffect(surah.number, extraIds) {
        extras = if (extraIds.isEmpty()) emptyMap() else try { QuranTranslations.verses(repo, surah.number, extraIds) } catch (e: CancellationException) { throw e } catch (e: Exception) { emptyMap() }
    }

    LaunchedEffect(surah.number, s.quranTranslationId) {
        trMap = null
        if (s.quranTranslationId != 20) {
            try { trMap = repo.translationMap(surah.number, s.quranTranslationId) } catch (e: CancellationException) { throw e } catch (e: Exception) { trMap = null }
        }
    }
    LaunchedEffect(player.surah, player.current) {
        recWords = null
        // only needed when the surah's word data could not be loaded (it carries the same words)
        if (glossMap == null && player.current > 0 && player.surah == surah.number) recWords = Reciters.words(player.surah, player.current)
    }
    // the word data (cached after the first read) drives tap-to-recite, hold-for-meaning, the Indo-Pak words and the highlight
    LaunchedEffect(surah.number) {
        glossError = false
        glossMap = null
        try { glossMap = repo.wordsOf(surah.number) } catch (e: CancellationException) { throw e } catch (e: Exception) { glossMap = null; glossError = true }
    }
    LaunchedEffect(surah.number, retry) {
        error = null
        try {
            val list = repo.ayahs(surah.number)
            ayahs = list
            if (startAyah in 2..list.size) state.scrollToItem(startAyah)
        } catch (e: CancellationException) { throw e } catch (e: Exception) { error = "This surah needs an internet connection the first time you open it." }
    }
    // remember where the reader stopped
    LaunchedEffect(surah.number) {
        snapshotFlow { state.firstVisibleItemIndex }.collectLatest { idx ->
            delay(1500)
            vm.edit { it[Keys.QURAN_SURAH] = surah.number; it[Keys.QURAN_AYAH] = idx.coerceAtLeast(1) }
        }
    }
    // follow the recitation (not while the finger is on the list)
    // a swipe by the reader pauses following; "Locate" brings it back
    LaunchedEffect(state.isScrollInProgress) { if (state.isScrollInProgress && !auto) follow = false }
    LaunchedEffect(player.current, player.surah, follow) {
        val a = player.current
        if (follow && a > 0 && player.surah == surah.number) {
            auto = true
            try { state.animateScrollToItem(a.coerceAtMost(ayahs?.size ?: 1)) } finally { auto = false }
        }
    }
    if (showReciters) ReciterDialog(reciters, reciter.id, { r -> vm.edit { it[Keys.RECITER_ID] = r.id }; if (player.active) player.changeReciter(r) }) { showReciters = false }
    if (showSettings) ReaderSettings(vm, s, repo, false, { _ -> onReading((state.firstVisibleItemIndex).coerceIn(1, ayahs?.size ?: 1)) }, { trTick++ }) { showSettings = false; trTick++ }
    var shareFor by remember { mutableStateOf<Ayah?>(null) }
    var memFor by remember { mutableStateOf<Ayah?>(null) }
    shareFor?.let { a -> ShareCardDialog(surah.english, surah.number, a.number, a.arabic, trMap?.get(a.number) ?: a.translation) { shareFor = null } }
    memFor?.let { a -> AddToMemorySheet(vm, surah.number, a.number, surah.ayahs) { memFor = null } }

    Column(Modifier.fillMaxSize()) {
        QuranBar(surah.english, "${surah.meaning} · ${surah.ayahs} Ayahs · ${surah.revelation}", close) {
            QIconButton(if (player.playing && player.surah == surah.number) QI.PAUSE else QI.PLAY, "Play", tint = p.accent) {
                val l = ayahs
                if (l != null) {
                    if (player.current == 0 || player.surah != surah.number) { follow = true; player.play(surah.number, surah.english, 1, l.size, reciter) } else player.toggle()
                }
            }
            QIconButton(QI.SLIDERS, "Reading settings") { showSettings = true }
        }
        ModeSwitch(false, Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) { _ ->
            vm.edit { it[Keys.QURAN_MODE] = 1 }
            onReading((state.firstVisibleItemIndex).coerceIn(1, ayahs?.size ?: 1))
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip(reciter.name, false) { showReciters = true }
            if (player.active && player.surah == surah.number) if (!follow) Chip("Locate", false) { follow = true }
            if (player.loading) Body("Loading audio…", muted = true, size = 12)
        }
        player.error?.let { Body(it, Modifier.padding(horizontal = 20.dp, vertical = 6.dp), muted = true, size = 13) }
        if (glossError && below != "off") Body("Word-by-word data needs an internet connection the first time for this surah.", Modifier.padding(horizontal = 20.dp, vertical = 6.dp), muted = true, size = 13)
        val list = ayahs
        when {
            error != null -> Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Body(error ?: "", muted = true); PillButton("Try again") { retry++ }
            }
            list == null -> Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                repeat(5) { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.fillMaxWidth(0.12f).height(10.dp).clip(RoundedCornerShape(5.dp)).background(p.surface2))
                    Box(Modifier.fillMaxWidth().height(34.dp).clip(RoundedCornerShape(8.dp)).background(p.surface2))
                    Box(Modifier.fillMaxWidth(0.7f).height(14.dp).clip(RoundedCornerShape(7.dp)).background(p.surface2))
                } }
            }
            else -> {
                val bookmarkSet = remember(s.bookmarks) { Bookmarks.setOf(s.bookmarks) }
                LazyColumn(state = state, contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp + LocalBottomInset.current)) {
                    item(key = "bismillah") {
                        if (surah.number != 1 && surah.number != 9) {
                            Text("بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ", color = p.accent, fontSize = (s.quranFont - 2).sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp), fontFamily = FontFamily.Serif)
                        } else Box(Modifier.size(1.dp))
                    }
                    itemsIndexed(list, key = { _, a -> a.number }, contentType = { _, _ -> "ayah" }) { _, a ->
                        val key = "a:${surah.number}:${a.number}"
                        val inMemory = Hifz.has(rctx, surah.number, a.number)
                        VerseAyahRow(
                            a = a,
                            surah = surah,
                            player = player,
                            marked = key in bookmarkSet,
                            inMemory = inMemory,
                            words = glossMap?.get(a.number),
                            recWords = recWords,
                            fontSp = s.quranFont,
                            tajweed = tjMap?.get(a.number),
                            indoOn = indoOn,
                            below = below,
                            hold = hold,
                            showTr = s.quranTr,
                            trTag = "R${s.quranTranslationId}",
                            trText = trMap?.get(a.number) ?: a.translation,
                            extras = extras,
                            trSize = (15 * QuranTranslations.size(rctx)).toInt(),
                            trLayout = trLayout,
                            onPlay = { follow = true; player.play(surah.number, surah.english, a.number, list.size, reciter) },
                            onBookmark = { vm.edit { it[Keys.BOOKMARKS] = Bookmarks.toggle(s.bookmarks, key) } },
                            onMemory = { memFor = a },
                            onTafsir = { onTafsir(surah.number, a.number) },
                            onShare = { shareFor = a },
                            onWord = { pos -> player.playWord(rctx, surah.number, a.number, pos, reciter, glossMap?.get(a.number)?.firstOrNull { it.pos == pos }?.audio) },
                        )
                    }
                }
            }
        }
    }
}

/** One verse row in VerseReader. Reads player state inside derivedStateOf so word ticks only recompose the active ayah. */
@Composable
private fun VerseAyahRow(
    a: Ayah,
    surah: Surah,
    player: AyahPlayer,
    marked: Boolean,
    inMemory: Boolean,
    words: List<QWord>?,
    recWords: List<Pair<Int, String>>?,
    fontSp: Int,
    tajweed: String?,
    indoOn: Boolean,
    below: String,
    hold: String,
    showTr: Boolean,
    trTag: String,
    trText: String,
    extras: Map<Int, List<String>>,
    trSize: Int,
    trLayout: String,
    onPlay: () -> Unit,
    onBookmark: () -> Unit,
    onMemory: () -> Unit,
    onTafsir: () -> Unit,
    onShare: () -> Unit,
    onWord: (Int) -> Unit,
) {
    val p = LocalPalette.current
    val playing by remember(player, surah.number, a.number) {
        derivedStateOf { player.current == a.number && player.surah == surah.number }
    }
    val playingAudio by remember(player, surah.number, a.number) {
        derivedStateOf { player.current == a.number && player.surah == surah.number && player.playing }
    }
    val curWord by remember(player, surah.number, a.number) {
        derivedStateOf { if (player.current == a.number && player.surah == surah.number) player.word else 0 }
    }
    val tapPos by remember(player, surah.number, a.number) {
        derivedStateOf { if (player.tapSurah == surah.number && player.tapAyah == a.number) player.tapPos else 0 }
    }
    Column(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("${surah.number}:${a.number}", color = if (playing) p.accent else p.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, modifier = Modifier.weight(1f))
            QIconButton(if (playingAudio) QI.PAUSE else QI.PLAY, "Play ayah ${a.number}", tint = if (playing) p.accent else p.muted, size = 36.dp, glass = false) {
                if (playing) player.toggle() else onPlay()
            }
            QIconButton(if (marked) QI.BOOKMARK_ON else QI.BOOKMARK, "Bookmark", tint = if (marked) p.accent else p.muted, size = 36.dp, glass = false, onClick = onBookmark)
            QIconButton(QI.PLUS, "Add to memory", tint = if (inMemory) p.accent else p.muted, size = 36.dp, glass = false, onClick = onMemory)
            QIconButton(QI.NOTE, "Tafsir", tint = p.muted, size = 36.dp, glass = false, onClick = onTafsir)
            QIconButton(QI.SHARE, "Share", tint = p.muted, size = 36.dp, glass = false, onClick = onShare)
        }
        AyahArabic(a, playing, words, recWords, curWord, fontSp, tajweed, indoOn, below, hold, tapPos, onWord)
        if (showTr) TrCard(trTag, trText, trSize, trLayout)
        if (showTr) extras.forEach { (id, l) -> l.getOrNull(a.number - 1)?.let { t -> TrCard("R$id", t, trSize, trLayout) } }
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))
}

/** A translation under its verse: a tinted card with the translation's id in the corner, as in the original. */
@Composable
private fun TrCard(tag: String, text: String, size: Int, layout: String = "line") {
    val p = LocalPalette.current
    if (layout != "line") {
        // "Text" and "Justified": no card, the verse reads as plain running text
        Text(text, color = p.text, fontSize = size.sp, lineHeight = (size * 1.6f).sp, textAlign = if (layout == "just") TextAlign.Justify else TextAlign.Start, modifier = Modifier.fillMaxWidth())
        return
    }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(p.accent.copy(alpha = 0.10f)).padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(tag, color = p.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Text(text, color = p.text, fontSize = size.sp, lineHeight = (size * 1.5f).sp)
    }
}

/** The verse or word being recited gets a soft tinted background, so it stands out even when the accent colour is the same as the text colour. */
@Composable
private fun Modifier.playingTint(on: Boolean): Modifier {
    if (!on) return this
    val p = LocalPalette.current
    return this.clip(RoundedCornerShape(8.dp)).background(p.accent.copy(alpha = if (p.dark) 0.2f else 0.14f))
}
