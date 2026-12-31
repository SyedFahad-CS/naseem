package app.naseem

import app.naseem.data.QuranRepo
import app.naseem.data.Reciters
import android.app.Application
import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.naseem.core.Place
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
import kotlinx.coroutines.launch

class AppVm(app: Application) : AndroidViewModel(app) {
    val repo = SettingsRepo(app)

    /** One player for the whole app, so recitation continues while you move between screens. */
    val player = AyahPlayer()

    /** Reciters from Quran.com (starts with the default so the UI is never empty). */
    val reciters = kotlinx.coroutines.flow.MutableStateFlow(listOf(Reciters.default))

    /** null until the first read from disk. */
    val settings: StateFlow<UserSettings?> = repo.flow.map<UserSettings, UserSettings?> { it }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        // the player needs surah names and ayah counts to carry on into the next surah
        viewModelScope.launch {
            val l = runCatching { QuranRepo(app).surahs() }.getOrNull()
            if (l != null) player.surahInfo = { n -> l.getOrNull(n - 1)?.let { it.english to it.ayahs } }
        }
        viewModelScope.launch { reciters.value = runCatching { Reciters.list(app) }.getOrDefault(reciters.value) }
        // Prayer/reminder settings reschedule alarms and refresh widgets. Appearance and widget-only settings refresh
        // widgets without touching alarms. Everything else is ignored here.
        viewModelScope.launch {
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
                    runCatching { Adhan.reschedule(getApplication()) }
                    runCatching { OccasionAlerts.reschedule(getApplication()) }
                    runCatching { WidgetUpdater.updateAll(getApplication()) }
                }
        }
        viewModelScope.launch {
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
                    runCatching { WidgetUpdater.updateAll(getApplication()) }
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
