package com.bremspace.bremdraw.ui.canvas

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Merge
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bremspace.bremdraw.model.BlendModeOption
import com.bremspace.bremdraw.model.LayerMeta
import com.bremspace.bremdraw.ui.theme.StudioAccent
import com.bremspace.bremdraw.ui.theme.StudioBorder
import com.bremspace.bremdraw.ui.theme.StudioSurface
import com.bremspace.bremdraw.ui.theme.StudioSurfaceElevated
import com.bremspace.bremdraw.ui.theme.StudioText
import com.bremspace.bremdraw.ui.theme.StudioTextMuted
import kotlin.math.roundToInt

@Composable
fun LayersPanel(
    layers: List<LayerMeta>,
    activeIndex: Int,
    thumbnails: Map<Long, Bitmap>,
    onSelectLayer: (Int) -> Unit,
    onAddLayer: () -> Unit,
    onDuplicateLayer: (Int) -> Unit,
    onMergeDown: (Int) -> Unit,
    onDeleteLayer: (Int) -> Unit,
    onClearLayer: () -> Unit,
    onToggleVisible: (Int, Boolean) -> Unit,
    onSetOpacity: (Int, Float) -> Unit,
    onSetBlendMode: (Int, BlendModeOption) -> Unit,
    onToggleAlphaLock: (Int, Boolean) -> Unit,
    onToggleClipped: (Int, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeLayer = layers.getOrNull(activeIndex)
    var showBlendMenu by remember { mutableStateOf(false) }

    Surface(
        color = StudioSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, StudioBorder),
        shadowElevation = 12.dp,
        modifier = modifier.widthIn(min = 285.dp, max = 340.dp),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Layers (${layers.size})", color = StudioText, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Row {
                    IconButton(onClick = onAddLayer, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Add, contentDescription = "Add Layer", tint = StudioAccent)
                    }
                    if (activeLayer != null) {
                        IconButton(
                            onClick = { onDuplicateLayer(activeLayer.index) },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate", tint = StudioText)
                        }
                        IconButton(
                            onClick = { onMergeDown(activeLayer.index) },
                            enabled = activeLayer.index > 0,
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                Icons.Default.Merge,
                                contentDescription = "Merge Down",
                                tint = if (activeLayer.index > 0) StudioText else StudioTextMuted,
                            )
                        }
                        IconButton(
                            onClick = { onDeleteLayer(activeLayer.index) },
                            enabled = layers.size > 1,
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                Icons.Default.DeleteOutline,
                                contentDescription = "Delete Layer",
                                tint = if (layers.size > 1) StudioText else StudioTextMuted,
                            )
                        }
                    }
                }
            }

            if (activeLayer != null) {
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box {
                        TextButton(onClick = { showBlendMenu = true }) {
                            Text("Blend: ${activeLayer.blendMode.label}", color = StudioAccent, fontSize = 12.sp)
                        }
                        DropdownMenu(
                            expanded = showBlendMenu,
                            onDismissRequest = { showBlendMenu = false },
                        ) {
                            BlendModeOption.entries.forEach { mode ->
                                DropdownMenuItem(
                                    text = { Text(mode.label) },
                                    onClick = {
                                        showBlendMenu = false
                                        onSetBlendMode(activeLayer.index, mode)
                                    },
                                )
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { onToggleClipped(activeLayer.index, !activeLayer.clipped) }) {
                            Text(
                                if (activeLayer.clipped) "Clip: ON" else "Clip",
                                color = if (activeLayer.clipped) StudioAccent else StudioTextMuted,
                                fontSize = 12.sp,
                            )
                        }
                        TextButton(onClick = onClearLayer) {
                            Text("Clear", color = StudioTextMuted, fontSize = 12.sp)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Opacity ${(activeLayer.opacity * 100).roundToInt()}%", color = StudioTextMuted, fontSize = 11.sp)
                    Spacer(Modifier.width(8.dp))
                    Slider(
                        value = activeLayer.opacity,
                        onValueChange = { onSetOpacity(activeLayer.index, it) },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(thumbColor = StudioAccent, activeTrackColor = StudioAccent),
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Spacer(Modifier.height(6.dp))
            // Display top layer first (Procreate/ibisPaint stack order)
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 290.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(layers.reversed(), key = { it.id }) { layer ->
                    val isSelected = layer.index == activeIndex
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (isSelected) StudioAccent.copy(alpha = 0.20f) else StudioSurfaceElevated,
                                RoundedCornerShape(10.dp),
                            )
                            .clickable { onSelectLayer(layer.index) }
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val thumb = thumbnails[layer.id]
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .background(Color.White, RoundedCornerShape(6.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (thumb != null) {
                                Image(
                                    bitmap = thumb.asImageBitmap(),
                                    contentDescription = layer.name,
                                    modifier = Modifier.size(38.dp),
                                )
                            } else {
                                Icon(Icons.Default.Layers, contentDescription = null, tint = Color.Gray)
                            }
                        }

                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = (if (layer.clipped) "↳ " else "") + layer.name,
                                color = if (isSelected) StudioAccent else StudioText,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                fontSize = 13.sp,
                                maxLines = 1,
                            )
                            Text(
                                text = "${layer.blendMode.label} • ${(layer.opacity * 100).roundToInt()}%",
                                color = StudioTextMuted,
                                fontSize = 11.sp,
                            )
                        }

                        IconButton(
                            onClick = { onToggleAlphaLock(layer.index, !layer.alphaLock) },
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                imageVector = if (layer.alphaLock) Icons.Default.Lock else Icons.Default.LockOpen,
                                contentDescription = "Alpha Lock",
                                tint = if (layer.alphaLock) StudioAccent else StudioTextMuted,
                                modifier = Modifier.size(16.dp),
                            )
                        }

                        IconButton(
                            onClick = { onToggleVisible(layer.index, !layer.visible) },
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                imageVector = if (layer.visible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                contentDescription = "Visibility",
                                tint = if (layer.visible) StudioText else StudioTextMuted,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
