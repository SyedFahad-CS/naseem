package app.naseem.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import dev.liquiddroid.compose.GlassRecipe
import dev.liquiddroid.compose.LiquidPane

/**
 * How much of the LiquidDroid glass pipeline a screen is allowed to use.
 *
 * [Full] draws real glass, [Lite] keeps the layout as a solid card (no glass host work, no outgoing glass), and [Flat]
 * is the same solid card for code that must never reach LiquidDroid. The tier is chosen only by the Appearance setting,
 * never guessed from the device, so the owner decides when a phone needs the lighter version.
 */
enum class GlassTier { Full, Lite, Flat }

val LocalGlassTier = staticCompositionLocalOf { GlassTier.Full }

/** Appearance setting: 0 Auto, 1 Full, 2 Reduced. Full always means glass; Auto follows the glass-controls toggle. */
fun glassTier(appearance: Int, glassControls: Boolean): GlassTier = when (appearance) {
    1 -> GlassTier.Full
    2 -> GlassTier.Lite
    else -> if (glassControls) GlassTier.Full else GlassTier.Flat
}

/** Makes the tier available to every pane below. */
@Composable
fun ProvideGlassTier(tier: GlassTier, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalGlassTier provides tier, content = content)
}

/**
 * One pane wrapper for every card in the app. Full uses the LiquidDroid pane; Lite and Flat draw a plain solid card.
 * Use this instead of `LiquidPane` directly, so a reduced tier never reaches the glass host.
 */
@Composable
fun AppPane(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    recipe: GlassRecipe? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    if (LocalGlassTier.current == GlassTier.Full) {
        when {
            recipe != null && onClick != null -> LiquidPane(modifier = modifier, recipe = recipe, shape = shape, onClick = onClick) { content() }
            recipe != null -> LiquidPane(modifier = modifier, recipe = recipe, shape = shape) { content() }
            onClick != null -> LiquidPane(modifier = modifier, shape = shape, onClick = onClick) { content() }
            else -> LiquidPane(modifier = modifier, shape = shape) { content() }
        }
    } else {
        FlatCard(modifier = modifier, onClick = onClick, padding = PaddingValues(0.dp), shape = shape, content = content)
    }
}
