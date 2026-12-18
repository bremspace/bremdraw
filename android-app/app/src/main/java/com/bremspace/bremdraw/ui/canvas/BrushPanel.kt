package com.bremspace.bremdraw.ui.canvas

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bremspace.bremdraw.model.BrushConfigState
import com.bremspace.bremdraw.model.BrushKindOption
import com.bremspace.bremdraw.ui.theme.StudioAccent
import com.bremspace.bremdraw.ui.theme.StudioBorder
import com.bremspace.bremdraw.ui.theme.StudioSurface
import com.bremspace.bremdraw.ui.theme.StudioSurfaceElevated
import com.bremspace.bremdraw.ui.theme.StudioText
import com.bremspace.bremdraw.ui.theme.StudioTextMuted
import kotlin.math.roundToInt

@Composable
fun BrushPanel(
    brush: BrushConfigState,
    onSelectPreset: (BrushKindOption) -> Unit,
    onUpdateBrush: (BrushConfigState) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = StudioSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, StudioBorder),
        shadowElevation = 12.dp,
        modifier = modifier.widthIn(min = 270.dp, max = 330.dp),
    ) {
        Column(
            modifier = Modifier
                .padding(14.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Text("Brush Library", color = StudioText, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            Spacer(Modifier.height(8.dp))

            BrushKindOption.entries.forEach { preset ->
                val selected = brush.kind == preset
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .background(
                            if (selected) StudioAccent.copy(alpha = 0.18f) else StudioSurfaceElevated,
                            RoundedCornerShape(10.dp),
                        )
                        .clickable { onSelectPreset(preset) }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = preset.label,
                        color = if (selected) StudioAccent else StudioText,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        fontSize = 13.sp,
                    )
                    Text(
                        text = "${preset.defaultSize.roundToInt()}px",
                        color = StudioTextMuted,
                        fontSize = 11.sp,
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Text("Brush Dynamics", color = StudioText, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Spacer(Modifier.height(6.dp))

            LabeledSlider(
                label = "Stabilizer (ibis-style)",
                valueText = "${brush.stabilizer}",
                value = brush.stabilizer.toFloat(),
                range = 0f..10f,
                onChange = { onUpdateBrush(brush.copy(stabilizer = it.roundToInt())) },
            )
            LabeledSlider(
                label = "Flow",
                valueText = "${(brush.flow * 100).roundToInt()}%",
                value = brush.flow,
                range = 0.05f..1f,
                onChange = { onUpdateBrush(brush.copy(flow = it)) },
            )
            LabeledSlider(
                label = "Hardness",
                valueText = "${(brush.hardness * 100).roundToInt()}%",
                value = brush.hardness,
                range = 0f..0.99f,
                onChange = { onUpdateBrush(brush.copy(hardness = it)) },
            )
            LabeledSlider(
                label = "Spacing",
                valueText = "${(brush.spacing * 100).roundToInt()}%",
                value = brush.spacing,
                range = 0.05f..0.60f,
                onChange = { onUpdateBrush(brush.copy(spacing = it)) },
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Checkbox(
                    checked = brush.pressureSize,
                    onCheckedChange = { onUpdateBrush(brush.copy(pressureSize = it)) },
                )
                Text("Pressure → Size", color = StudioText, fontSize = 12.sp)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Checkbox(
                    checked = brush.pressureOpacity,
                    onCheckedChange = { onUpdateBrush(brush.copy(pressureOpacity = it)) },
                )
                Text("Pressure → Opacity", color = StudioText, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, color = StudioTextMuted, fontSize = 12.sp)
            Text(valueText, color = StudioText, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = StudioAccent,
                activeTrackColor = StudioAccent,
                inactiveTrackColor = Color(0xFF393E4F),
            ),
        )
    }
}
