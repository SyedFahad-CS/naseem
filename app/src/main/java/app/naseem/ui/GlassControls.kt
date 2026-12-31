package app.naseem.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Slider as MaterialSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch as MaterialSwitch
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.liquiddroid.compose.LiquidSlider
import dev.liquiddroid.compose.LiquidSwitch

/**
 * Switch and slider that use LiquidDroid's glass controls. [glass] = false falls back to the standard Material controls
 * (Settings > Appearance > Liquid glass controls).
 */
@Composable
fun NaseemSwitch(glass: Boolean, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    if (!glass) {
        MaterialSwitch(checked = checked, onCheckedChange = onCheckedChange)
        return
    }
    LiquidSwitch(checked = checked, onCheckedChange = onCheckedChange)
}

@Composable
fun NaseemSlider(
    glass: Boolean,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChangeFinished: () -> Unit = {},
) {
    if (!glass) {
        val p = LocalPalette.current
        MaterialSlider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            onValueChangeFinished = onValueChangeFinished,
            colors = SliderDefaults.colors(thumbColor = p.accent, activeTrackColor = p.accent, inactiveTrackColor = p.line),
        )
        return
    }
    LiquidSlider(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        valueRange = valueRange,
        onValueChangeFinished = onValueChangeFinished,
    )
}
