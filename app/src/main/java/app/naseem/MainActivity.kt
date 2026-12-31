package app.naseem

import android.os.Bundle
import android.os.PowerManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.naseem.data.Keys
import app.naseem.ui.FullPlayer
import app.naseem.ui.GlassTier
import app.naseem.ui.LocalBottomInset
import app.naseem.ui.LocalPalette
import app.naseem.ui.MiniPlayer
import app.naseem.ui.NaseemTheme
import app.naseem.ui.Onboarding
import app.naseem.ui.ProvideGlassTier
import app.naseem.ui.animatorDurationScale
import app.naseem.ui.glassTier
import app.naseem.ui.rememberAnimationsEnabled
import app.naseem.ui.rememberDockCollapseState
import app.naseem.ui.screens.AdhkarScreen
import app.naseem.ui.screens.CalendarScreen
import app.naseem.ui.screens.DuaLibraryScreen
import app.naseem.ui.screens.FastingScreen
import app.naseem.ui.screens.HadithScreen
import app.naseem.ui.screens.HomeScreen
import app.naseem.ui.screens.MoreScreen
import app.naseem.ui.screens.QiblaScreen
import app.naseem.ui.screens.QuranScreen
import app.naseem.ui.screens.QuotesScreen
import app.naseem.ui.screens.SettingsScreen
import app.naseem.ui.screens.ZakatScreen
import dev.liquiddroid.compose.GlassSettings
import dev.liquiddroid.compose.LiquidDock
import dev.liquiddroid.compose.LiquidDockItem
import dev.liquiddroid.compose.LiquidDroidApp
import dev.liquiddroid.compose.LiquidGlassHost
import dev.liquiddroid.compose.LiquidScaffold
import dev.liquiddroid.liquid.GlassAppearance
import io.github.neoruaa.glasmio.icons.SfSymbol

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        updatePreferredRefreshRate()
        setContent { Root() }
    }

    override fun onResume() {
        super.onResume()
        updatePreferredRefreshRate()
    }

    /**
     * Hints the system compositor to use the highest supported refresh rate at the current resolution.
     * Leaves the system default alone when battery saver is on or system animations are disabled.
     */
    private fun updatePreferredRefreshRate() {
        runCatching {
            val powerSave = getSystemService(PowerManager::class.java)?.isPowerSaveMode == true
            val animationsOn = animatorDurationScale(this) > 0f
            val desiredModeId = if (powerSave || !animationsOn) {
                0
            } else {
                val d = display ?: return@runCatching
                val current = d.mode
                val best = d.supportedModes
                    .filter { it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight }
                    .maxByOrNull { it.refreshRate }
                if (best != null && best.modeId != current.modeId && best.refreshRate > current.refreshRate + 0.5f) {
                    best.modeId
                } else {
                    0
                }
            }
            val attrs = window.attributes
            if (attrs.preferredDisplayModeId != desiredModeId) {
                attrs.preferredDisplayModeId = desiredModeId
                window.attributes = attrs
            }
        }
    }
}

/** Runs [block] once, just before this window draws its first frame. */
@Composable
private fun NotifyFirstFrame(block: () -> Unit) {
    val view = LocalView.current
    val current by rememberUpdatedState(block)
    DisposableEffect(view) {
        val observer = view.viewTreeObserver
        var fired = false
        val listener = android.view.ViewTreeObserver.OnPreDrawListener {
            if (!fired) {
                fired = true
                current()
            }
            true
        }
        observer.addOnPreDrawListener(listener)
        onDispose { if (observer.isAlive) observer.removeOnPreDrawListener(listener) }
    }
}


private val navItems = listOf(
    LiquidDockItem(0, "Prayer", SfSymbol.House, selectedSymbol = SfSymbol.HouseFilled),
    LiquidDockItem(1, "Quran", SfSymbol.SquareStack, selectedSymbol = SfSymbol.SquareStackFilled),
    LiquidDockItem(2, "Adhkar", SfSymbol.Sparkles),
    LiquidDockItem(3, "Qibla", SfSymbol.Safari, selectedSymbol = SfSymbol.SafariFilled),
    LiquidDockItem(4, "More", SfSymbol.Ellipsis),
)

@Composable
fun Root(vm: AppVm = viewModel()) {
    NotifyFirstFrame { vm.onFirstFrame() }
    val s by vm.settings.collectAsStateWithLifecycle()
    val st = s
    if (st == null) {
        Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFF111314)))
        return
    }
    NaseemTheme(st.theme, st.accent, st.amoled, st.accentHue) {
        val appearance = when (st.theme) {
            1 -> GlassAppearance.Dark
            2 -> GlassAppearance.Light
            else -> GlassAppearance.System
        }
        LiquidDroidApp(
            settings = GlassSettings(appearance = appearance, haptics = st.haptics),
            preserveMaterialTheme = true,
        ) {
            val p = LocalPalette.current
            if (!st.onboarded) {
                Onboarding(vm, st) { vm.edit { it[Keys.ONBOARDED] = true } }
                return@LiquidDroidApp
            }
            var tab by rememberSaveable { mutableIntStateOf(0) }
            var sub by rememberSaveable { mutableStateOf<String?>(null) }
            BackHandler(enabled = sub != null) { sub = null }
            BackHandler(enabled = sub == null && tab != 0) { tab = 0 }

            var fullPlayer by rememberSaveable { mutableStateOf(false) }
            val player = vm.player
            LaunchedEffect(player.active) { if (!player.active) fullPlayer = false }
            BackHandler(enabled = fullPlayer) { fullPlayer = false }

            val collapse = rememberDockCollapseState(
                enabled = !fullPlayer,
                resetKey = (sub ?: "") + "|" + tab,
            )

            val tier = glassTier(st.glassAppearance, st.glassUi)
            val animations = rememberAnimationsEnabled()
            LiquidGlassHost(
                modifier = Modifier.fillMaxSize(),
                settings = GlassSettings(appearance = appearance, haptics = st.haptics),
                backdrop = {
                    val top = lerp(p.bg, p.accent, if (p.dark) 0.12f else 0.10f)
                    val bottom = lerp(p.bg, p.accent, if (p.dark) 0.04f else 0.05f)
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(top, p.bg, bottom))))
                },
            ) {
                ProvideGlassTier(tier) {
                LiquidScaffold(
                    modifier = Modifier.fillMaxSize().imePadding().nestedScroll(collapse.connection),
                    containerColor = Color.Transparent,
                    bottomBar = {
                        Column(Modifier.fillMaxWidth()) {
                            if (player.active) {
                                MiniPlayer(
                                    player = player,
                                    onOpen = { fullPlayer = true },
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                )
                            }
                            LiquidDock(
                                items = navItems,
                                selectedKey = tab,
                                onSelected = { i -> tab = i; sub = null },
                                onReselect = { sub = null },
                                compactProgress = collapse.progress,
                                onExpand = { collapse.expand() },
                            )
                        }
                    },
                ) { insets ->
                    CompositionLocalProvider(LocalBottomInset provides insets.calculateBottomPadding()) {
                        Column(Modifier.fillMaxSize().statusBarsPadding()) {
                            Box(Modifier.weight(1f).fillMaxWidth()) {
                                AnimatedContent(
                                    targetState = (sub ?: "") + "|" + tab,
                                    transitionSpec = {
                                        when {
                                            !animations -> EnterTransition.None togetherWith ExitTransition.None
                                            tier == GlassTier.Full -> (fadeIn(tween(240)) + slideInVertically(tween(280)) { it / 28 }) togetherWith fadeOut(tween(120))
                                            else -> fadeIn(tween(160)) togetherWith fadeOut(tween(90))
                                        }
                                    },
                                    label = "screen",
                                ) { key ->
                                    val open = key.substringBefore('|').ifEmpty { null }
                                    val shownTab = key.substringAfter('|').toIntOrNull() ?: 0
                                    Box(Modifier.fillMaxSize()) {
                                        if (open != null) {
                                            when (open) {
                                                "settings" -> SettingsScreen(vm, st) { sub = null }
                                                "calendar" -> CalendarScreen(st) { sub = null }
                                                "fasting" -> FastingScreen(vm, st) { sub = null }
                                                "quotes" -> QuotesScreen(vm) { sub = null }
                                                "zakat" -> ZakatScreen(st) { sub = null }
                                                "duas" -> DuaLibraryScreen { sub = null }
                                                "hadith" -> HadithScreen { sub = null }
                                                else -> sub = null
                                            }
                                        } else when (shownTab) {
                                            0 -> HomeScreen(vm, st, openSub = { sub = it }, openSettings = { sub = "settings" }, openProfile = { sub = "settings" })
                                            1 -> QuranScreen(vm, st)
                                            2 -> AdhkarScreen(st.haptics)
                                            3 -> QiblaScreen(st) { sub = "settings" }
                                            else -> MoreScreen { sub = it }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                AnimatedVisibility(
                    visible = fullPlayer && player.active,
                    enter = if (animations) slideInVertically(tween(380)) { it } + fadeIn(tween(240)) else EnterTransition.None,
                    exit = if (animations) slideOutVertically(tween(300)) { it } + fadeOut(tween(200)) else ExitTransition.None,
                ) {
                    LaunchedEffect(Unit) { vm.ensureReciters() }
                    val recs by vm.reciters.collectAsState()
                    FullPlayer(player, recs, onClose = { fullPlayer = false }, onReciter = { r -> vm.edit { it[Keys.RECITER_ID] = r.id }; player.changeReciter(r) })
                }
                }
            }
        }
    }
}
