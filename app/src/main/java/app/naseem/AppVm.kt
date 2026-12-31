package app.naseem

import app.naseem.data.QuranRepo
import app.naseem.data.Reciters
import android.app.Application
import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.naseem.core.Place
import app.naseem.data.Content
import app.naseem.data.Quote
import app.naseem.data.SettingsRepo
import app.naseem.data.UserSettings
import app.naseem.location.Locator
import app.naseem.notify.Adhan
import app.naseem.notify.OccasionAlerts
import app.naseem.player.AyahPlayer
import app.naseem.widget.WidgetUpdater
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class AppVm(app: Application) : AndroidViewModel(app) {
    val repo = SettingsRepo(app)

    /** One player for the whole app, so recitation continues while you move between screens. */
    val player = AyahPlayer()

    /** Reciters from Quran.com (starts with the default so the UI is never empty). Loaded on first use. */
    val reciters = kotlinx.coroutines.flow.MutableStateFlow(listOf(Reciters.default))

    /** Completes once the first window has been drawn, so startup work can wait for it. */
    private val firstFrame = kotlinx.coroutines.CompletableDeferred<Unit>()
    private val widgetRefresh = Channel<Unit>(Channel.CONFLATED)
    private var recitersJob: kotlinx.coroutines.Job? = null

    fun onFirstFrame() { firstFrame.complete(Unit) }

    /** Fetches the reciter list the first time something that shows it is opened. */
    fun ensureReciters() {
        if (recitersJob != null) return
        val app = getApplication<Application>()
        recitersJob = viewModelScope.launch {
            reciters.value = runCatching { Reciters.list(app) }.getOrDefault(reciters.value)
        }
    }

    /** null until the first read from disk. */
    val settings: StateFlow<UserSettings?> = repo.flow.map<UserSettings, UserSettings?> { it }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Bundled quotes, read and parsed off the main thread. */
    val quotes = kotlinx.coroutines.flow.MutableStateFlow<List<Quote>?>(null)

    init {
        // the player needs surah names and ayah counts to carry on into the next surah
        viewModelScope.launch {
            val l = runCatching { QuranRepo(app).surahs() }.getOrNull()
            if (l != null) player.surahInfo = { n -> l.getOrNull(n - 1)?.let { it.english to it.ayahs } }
        }
        // The quote collection is a bundled JSON file; parse it off the main thread.
        viewModelScope.launch(Dispatchers.IO) {
            val q = runCatching { Content.parseQuotes(Content.quotesJson(app)) }.getOrNull()
            if (q != null) quotes.value = q
        }
        // Single coalesced widget refresh loop: avoids duplicate startup renders and stays off the main thread.
        viewModelScope.launch(Dispatchers.IO) {
            firstFrame.await()
            for (unit in widgetRefresh) {
                delay(50)
                widgetRefresh.tryReceive()
                val app = getApplication<Application>()
                runCatching { WidgetUpdater.updateAll(app) }
            }
        }
        // Prayer/reminder settings reschedule alarms and refresh widgets. Appearance and widget-only settings refresh
        // widgets without touching alarms. Everything else is ignored here.
        viewModelScope.launch(Dispatchers.IO) {
            repo.flow
                .map {
                    PrayerKeys(
                        place = it.place,
                        method = it.method,
                        hanafi = it.hanafi,
                        highLat = it.highLat,
                        adjust = it.adjust,
                        notify = it.notify,
                        occasionNotify = it.occasionNotify,
                        occasionKinds = it.occasionKinds,
                        hijriOffset = it.hijriOffset,
                    )
                }
                .distinctUntilChanged()
                .collect {
                    val app = getApplication<Application>()
                    firstFrame.await()
                    runCatching { Adhan.reschedule(app) }
                    runCatching { OccasionAlerts.reschedule(app) }
                    widgetRefresh.trySend(Unit)
                }
        }
        viewModelScope.launch(Dispatchers.IO) {
            repo.flow
                .map {
                    WidgetKeys(
                        theme = it.theme,
                        accent = it.accent,
                        amoled = it.amoled,
                        accentHue = it.accentHue,
                        use24 = it.use24,
                        suhoorDuas = it.suhoorDuas,
                        iftarDuas = it.iftarDuas,
                        tasbeehPreset = it.tasbeehPreset,
                        tasbeehTarget = it.tasbeehTarget,
                        tasbeehCount = it.tasbeehCount,
                    )
                }
                .distinctUntilChanged()
                .collect {
                    widgetRefresh.trySend(Unit)
                }
        }
    }

    fun edit(block: (MutablePreferences) -> Unit) {
        viewModelScope.launch { repo.update(block) }
    }

    fun setPlace(p: Place) {
        viewModelScope.launch { repo.setPlace(p) }
    }

    /** Uses the device position (permission must already be granted). Returns an error message or null. */
    fun useDeviceLocation(ctx: Context, done: (String?) -> Unit) {
        viewModelScope.launch {
            val fix = runCatching { Locator.fix(ctx) }.getOrNull()
            if (fix == null) {
                done("Could not get a location fix. Check that location is on, or search for your city.")
            } else {
                repo.setPlace(Locator.placeFromFix(ctx, fix))
                done(null)
            }
        }
    }

    override fun onCleared() {
        player.release()
        super.onCleared()
    }
}

private data class PrayerKeys(
    val place: Place?,
    val method: Int,
    val hanafi: Boolean,
    val highLat: Int,
    val adjust: List<Int>,
    val notify: Int,
    val occasionNotify: Int,
    val occasionKinds: Int,
    val hijriOffset: Int,
)

private data class WidgetKeys(
    val theme: Int,
    val accent: Int,
    val amoled: Boolean,
    val accentHue: Int,
    val use24: Boolean,
    val suhoorDuas: String,
    val iftarDuas: String,
    val tasbeehPreset: Int,
    val tasbeehTarget: Int,
    val tasbeehCount: Int,
)
