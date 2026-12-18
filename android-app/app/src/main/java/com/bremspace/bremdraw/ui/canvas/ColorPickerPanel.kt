package com.bremspace.bremdraw.ui.canvas

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bremspace.bremdraw.ui.theme.StudioBorder
import com.bremspace.bremdraw.ui.theme.StudioSurface
import com.bremspace.bremdraw.ui.theme.StudioText
import com.bremspace.bremdraw.ui.theme.StudioTextMuted

private val QuickSwatches = listOf(
    0xFF111216.toInt(),
    0xFFFFFFFF.toInt(),
    0xFFE63946.toInt(),
    0xFFF4A261.toInt(),
    0xFFE9C46A.toInt(),
    0xFF2A9D8F.toInt(),
    0xFF4DA3FF.toInt(),
    0xFF7B2CBF.toInt(),
)

@Composable
fun ColorPickerPanel(
    selectedArgb: Int,
    onColorSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val hsvInit = remember(selectedArgb) {
        val out = FloatArray(3)
        android.graphics.Color.colorToHSV(selectedArgb, out)
        out
    }
    var hue by remember(selectedArgb) { mutableFloatStateOf(hsvInit[0]) }
    var sat by remember(selectedArgb) { mutableFloatStateOf(hsvInit[1]) }
    var value by remember(selectedArgb) { mutableFloatStateOf(hsvInit[2]) }

    fun emitColor(h: Float, s: Float, v: Float) {
        val argb = android.graphics.Color.HSVToColor(floatArrayOf(h, s, v))
        onColorSelected(argb)
    }

    Surface(
        color = StudioSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, StudioBorder),
        shadowElevation = 12.dp,
        modifier = modifier.widthIn(min = 260.dp, max = 300.dp),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Color Disc", color = StudioText, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "#%06X".format(0xFFFFFF and selectedArgb),
                        color = StudioTextMuted,
                        fontSize = 12.sp,
                    )
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(Color(selectedArgb))
                            .border(1.5.dp, Color.White, CircleShape),
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Saturation-Value Square
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .pointerInput(hue) {
                        detectTapGestures { offset ->
                            sat = (offset.x / size.width).coerceIn(0f, 1f)
                            value = (1f - offset.y / size.height).coerceIn(0f, 1f)
                            emitColor(hue, sat, value)
                        }
                    }
                    .pointerInput(hue) {
                        detectDragGestures { change, _ ->
                            sat = (change.position.x / size.width).coerceIn(0f, 1f)
                            value = (1f - change.position.y / size.height).coerceIn(0f, 1f)
                            emitColor(hue, sat, value)
                        }
                    },
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val pureHue = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, 1f, 1f)))
                    drawRect(brush = Brush.horizontalGradient(listOf(Color.White, pureHue)))
                    drawRect(brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                    val cx = sat * size.width
                    val cy = (1f - value) * size.height
                    drawCircle(
                        color = Color.White,
                        radius = 8.dp.toPx(),
                        center = Offset(cx, cy),
                        style = Stroke(width = 2.5.dp.toPx()),
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Text("Hue (${hue.toInt()}°)", color = StudioTextMuted, fontSize = 11.sp)
            Slider(
                value = hue,
                onValueChange = {
                    hue = it
                    emitColor(hue, sat, value)
                },
                valueRange = 0f..360f,
                colors = SliderDefaults.colors(
                    thumbColor = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, 1f, 1f))),
                    activeTrackColor = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, 1f, 1f))),
                ),
            )

            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                QuickSwatches.forEach { swatch ->
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(Color(swatch))
                            .border(
                                width = if (swatch == selectedArgb) 2.dp else 1.dp,
                                color = if (swatch == selectedArgb) Color.White else StudioBorder,
                                shape = CircleShape,
                            )
                            .clickable { onColorSelected(swatch) },
                    )
                }
            }
        }
    }
}
