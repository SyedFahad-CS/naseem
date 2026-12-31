package app.naseem.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/** Tracks vertical scroll direction to drive [dev.liquiddroid.compose.LiquidDock]'s compact state. */
@Stable
internal class DockCollapseState(private val thresholdPx: Float) {
    internal val anim = Animatable(0f)

    var collapsed by mutableStateOf(false)
        private set

    private var travel = 0f

    val progress: State<Float> = derivedStateOf { anim.value }

    val connection = object : NestedScrollConnection {
        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            if (available.y > 0f) {
                reset()
                return Offset.Zero
            }
            if (consumed.y == 0f) return Offset.Zero
            if (travel * consumed.y < 0f) travel = 0f
            travel += consumed.y
            if (abs(travel) >= thresholdPx) {
                collapsed = travel < 0f
                travel = 0f
            }
            return Offset.Zero
        }
    }

    fun expand() = reset()

    private fun reset() {
        travel = 0f
        collapsed = false
    }
}

@Composable
internal fun rememberDockCollapseState(enabled: Boolean, resetKey: Any?): DockCollapseState {
    val thresholdPx = with(LocalDensity.current) { 28.dp.toPx() }
    val state = remember { DockCollapseState(thresholdPx) }
    LaunchedEffect(resetKey) { state.expand() }
    LaunchedEffect(state, enabled) {
        state.expand()
        if (!enabled) {
            state.anim.snapTo(0f)
            return@LaunchedEffect
        }
        snapshotFlow { state.collapsed }.collect { collapsed ->
            state.anim.animateTo(
                if (collapsed) 1f else 0f,
                spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                    visibilityThreshold = 0.001f,
                ),
            )
        }
    }
    return state
}
