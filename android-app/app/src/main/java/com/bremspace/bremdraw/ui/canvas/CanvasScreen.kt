package com.bremspace.bremdraw.ui.canvas

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bremspace.bremdraw.engine.BremCanvasSession
import com.bremspace.bremdraw.model.ActiveTool
import com.bremspace.bremdraw.model.BrushConfigState
import com.bremspace.bremdraw.model.BrushKindOption
import com.bremspace.bremdraw.model.GalleryProject
import com.bremspace.bremdraw.model.StudioPanel
import com.bremspace.bremdraw.model.SymmetryOption
import com.bremspace.bremdraw.ui.theme.StudioAccent
import com.bremspace.bremdraw.ui.theme.StudioBorder
import com.bremspace.bremdraw.ui.theme.StudioSurface
import com.bremspace.bremdraw.ui.theme.StudioSurfaceElevated
import com.bremspace.bremdraw.ui.theme.StudioText
import com.bremspace.bremdraw.ui.theme.StudioTextMuted
import java.io.File
import kotlin.math.roundToInt

@Composable
fun CanvasScreen(
    project: GalleryProject,
    onBackToGallery: () -> Unit,
) {
    val context = LocalContext.current
    val session = remember(project.id) { BremCanvasSession(project.width, project.height) }
    val compositeBitmap = remember(project.id) {
        Bitmap.createBitmap(project.width, project.height, Bitmap.Config.ARGB_8888).also {
            session.copyToBitmap(it)
        }
    }

    var frameTick by remember { mutableIntStateOf(0) }
    var activeTool by remember { mutableStateOf(ActiveTool.BRUSH) }
    var activePanel by remember { mutableStateOf(StudioPanel.NONE) }
    var selectedColor by remember { mutableIntStateOf(0xFF111216.toInt()) }
    var brushConfig by remember { mutableStateOf(BrushConfigState.fromPreset(BrushKindOption.HARD_PEN)) }
    var symmetry by remember { mutableStateOf(SymmetryOption.NONE) }
    var radialSegments by remember { mutableIntStateOf(6) }
    var layers by remember { mutableStateOf(session.getLayers()) }
    var activeLayerIdx by remember { mutableIntStateOf(session.activeLayerIndex()) }
    var canUndo by remember { mutableStateOf(false) }
    var canRedo by remember { mutableStateOf(false) }
    var thumbnails by remember { mutableStateOf<Map<Long, Bitmap>>(emptyMap()) }

    fun refreshFrame(refreshThumbs: Boolean = false) {
        session.copyToBitmap(compositeBitmap)
        canUndo = session.canUndo()
        canRedo = session.canRedo()
        layers = session.getLayers()
        activeLayerIdx = session.activeLayerIndex()
        if (refreshThumbs || activePanel == StudioPanel.LAYERS) {
            val map = LinkedHashMap<Long, Bitmap>(layers.size)
            for (layer in layers) {
                val tb = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888)
                session.copyLayerThumbnail(layer.index, tb)
                map[layer.id] = tb
            }
            thumbnails = map
        }
        frameTick++
    }

    fun syncBrush(config: BrushConfigState = brushConfig, argb: Int = selectedColor) {
        brushConfig = config
        session.applyBrush(config, argb)
    }

    DisposableEffect(project.id) {
        syncBrush()
        refreshFrame(true)
        onDispose {
            session.close()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        CanvasViewport(
            bitmap = compositeBitmap,
            frameTick = frameTick,
            canvasWidth = project.width,
            canvasHeight = project.height,
            activeTool = activeTool,
            symmetry = symmetry,
            radialSegments = radialSegments,
            onBeginStroke = { x, y, p ->
                activePanel = StudioPanel.NONE
                session.beginStroke(x, y, p)
                refreshFrame()
            },
            onMoveStroke = { x, y, p ->
                session.moveStroke(x, y, p)
                refreshFrame()
            },
            onEndStroke = { x, y, p ->
                session.endStroke(x, y, p)
                refreshFrame(refreshThumbs = true)
            },
            onTapFill = { x, y ->
                if (session.floodFill(x, y, selectedColor, tolerance = 28)) {
                    refreshFrame(refreshThumbs = true)
                }
            },
            onPickColor = { x, y ->
                val picked = session.eyedropper(x, y)
                selectedColor = picked
                syncBrush(brushConfig, picked)
            },
            onTwoFingerUndo = {
                if (session.undo()) refreshFrame(refreshThumbs = true)
            },
            onThreeFingerRedo = {
                if (session.redo()) refreshFrame(refreshThumbs = true)
            },
        )

        // Top Procreate-inspired Studio Bar
        Surface(
            color = StudioSurface.copy(alpha = 0.94f),
            border = BorderStroke(1.dp, StudioBorder),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBackToGallery) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Gallery", tint = StudioText)
                    }
                    IconButton(
                        onClick = {
                            val png = session.exportPng()
                            savePngToDevice(context, project.title, png)
                        },
                    ) {
                        Icon(Icons.Default.Download, contentDescription = "Export PNG", tint = StudioText)
                    }
                    IconButton(
                        onClick = {
                            activePanel = if (activePanel == StudioPanel.SYMMETRY) StudioPanel.NONE else StudioPanel.SYMMETRY
                        },
                    ) {
                        Icon(
                            Icons.Default.GridOn,
                            contentDescription = "Symmetry",
                            tint = if (symmetry != SymmetryOption.NONE) StudioAccent else StudioText,
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    ToolButton(
                        selected = activeTool == ActiveTool.BRUSH,
                        onClick = {
                            if (activeTool == ActiveTool.BRUSH) {
                                activePanel = if (activePanel == StudioPanel.BRUSH) StudioPanel.NONE else StudioPanel.BRUSH
                            } else {
                                activeTool = ActiveTool.BRUSH
                                val preset = if (brushConfig.kind == BrushKindOption.ERASER || brushConfig.kind == BrushKindOption.SMUDGE) {
                                    BrushConfigState.fromPreset(BrushKindOption.HARD_PEN)
                                } else {
                                    brushConfig
                                }
                                syncBrush(preset)
                            }
                        },
                    ) {
                        Icon(Icons.Default.Brush, contentDescription = "Brush", tint = Color.Unspecified)
                    }
                    ToolButton(
                        selected = activeTool == ActiveTool.SMUDGE,
                        onClick = {
                            activeTool = ActiveTool.SMUDGE
                            syncBrush(BrushConfigState.fromPreset(BrushKindOption.SMUDGE))
                        },
                    ) {
                        Icon(Icons.Default.BlurOn, contentDescription = "Smudge", tint = Color.Unspecified)
                    }
                    ToolButton(
                        selected = activeTool == ActiveTool.ERASER,
                        onClick = {
                            activeTool = ActiveTool.ERASER
                            syncBrush(BrushConfigState.fromPreset(BrushKindOption.ERASER))
                        },
                    ) {
                        Icon(Icons.Default.AutoFixHigh, contentDescription = "Eraser", tint = Color.Unspecified)
                    }
                    ToolButton(
                        selected = activeTool == ActiveTool.FILL,
                        onClick = { activeTool = ActiveTool.FILL },
                    ) {
                        Icon(Icons.Default.FormatColorFill, contentDescription = "Bucket Fill", tint = Color.Unspecified)
                    }
                    ToolButton(
                        selected = activePanel == StudioPanel.LAYERS,
                        onClick = {
                            activePanel = if (activePanel == StudioPanel.LAYERS) StudioPanel.NONE else StudioPanel.LAYERS
                            if (activePanel == StudioPanel.LAYERS) refreshFrame(refreshThumbs = true)
                        },
                    ) {
                        Icon(Icons.Default.Layers, contentDescription = "Layers", tint = Color.Unspecified)
                    }

                    Spacer(Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color(selectedColor))
                            .border(2.dp, Color.White, CircleShape)
                            .clickable {
                                activePanel = if (activePanel == StudioPanel.COLOR) StudioPanel.NONE else StudioPanel.COLOR
                            },
                    )
                }
            }
        }

        // Left Procreate-style Size / Opacity / Eyedropper / Undo-Redo Rail
        Surface(
            color = StudioSurface.copy(alpha = 0.90f),
            border = BorderStroke(1.dp, StudioBorder),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 10.dp),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
            ) {
                Text("${brushConfig.size.roundToInt()}", color = StudioAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                VerticalCompactSlider(
                    value = brushConfig.size,
                    range = 1f..200f,
                    onValueChange = { syncBrush(brushConfig.copy(size = it)) },
                )
                Spacer(Modifier.height(6.dp))
                IconButton(
                    onClick = {
                        activeTool = if (activeTool == ActiveTool.EYEDROPPER) ActiveTool.BRUSH else ActiveTool.EYEDROPPER
                    },
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        Icons.Default.Colorize,
                        contentDescription = "Eyedropper",
                        tint = if (activeTool == ActiveTool.EYEDROPPER) StudioAccent else StudioText,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text("${(brushConfig.opacity * 100).roundToInt()}%", color = StudioTextMuted, fontSize = 10.sp)
                VerticalCompactSlider(
                    value = brushConfig.opacity,
                    range = 0.05f..1f,
                    onValueChange = { syncBrush(brushConfig.copy(opacity = it)) },
                )
                Spacer(Modifier.height(6.dp))
                IconButton(
                    onClick = { if (session.undo()) refreshFrame(refreshThumbs = true) },
                    enabled = canUndo,
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Undo,
                        contentDescription = "Undo",
                        tint = if (canUndo) StudioText else StudioTextMuted.copy(alpha = 0.4f),
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(
                    onClick = { if (session.redo()) refreshFrame(refreshThumbs = true) },
                    enabled = canRedo,
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Redo,
                        contentDescription = "Redo",
                        tint = if (canRedo) StudioText else StudioTextMuted.copy(alpha = 0.4f),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        // Popover Panels
        when (activePanel) {
            StudioPanel.BRUSH -> {
                BrushPanel(
                    brush = brushConfig,
                    onSelectPreset = { preset ->
                        val next = BrushConfigState.fromPreset(preset)
                        activeTool = when (preset) {
                            BrushKindOption.ERASER -> ActiveTool.ERASER
                            BrushKindOption.SMUDGE -> ActiveTool.SMUDGE
                            else -> ActiveTool.BRUSH
                        }
                        syncBrush(next)
                    },
                    onUpdateBrush = { syncBrush(it) },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 72.dp, end = 12.dp),
                )
            }
            StudioPanel.LAYERS -> {
                LayersPanel(
                    layers = layers,
                    activeIndex = activeLayerIdx,
                    thumbnails = thumbnails,
                    onSelectLayer = {
                        session.selectLayer(it)
                        refreshFrame()
                    },
                    onAddLayer = {
                        session.addLayer()
                        refreshFrame(refreshThumbs = true)
                    },
                    onDuplicateLayer = {
                        session.duplicateLayer(it)
                        refreshFrame(refreshThumbs = true)
                    },
                    onMergeDown = {
                        session.mergeDown(it)
                        refreshFrame(refreshThumbs = true)
                    },
                    onDeleteLayer = {
                        session.deleteLayer(it)
                        refreshFrame(refreshThumbs = true)
                    },
                    onClearLayer = {
                        session.clearActiveLayer()
                        refreshFrame(refreshThumbs = true)
                    },
                    onToggleVisible = { idx, v ->
                        session.setLayerVisible(idx, v)
                        refreshFrame()
                    },
                    onSetOpacity = { idx, op ->
                        session.setLayerOpacity(idx, op)
                        refreshFrame()
                    },
                    onSetBlendMode = { idx, mode ->
                        session.setLayerBlendMode(idx, mode)
                        refreshFrame()
                    },
                    onToggleAlphaLock = { idx, locked ->
                        session.setLayerAlphaLock(idx, locked)
                        refreshFrame()
                    },
                    onToggleClipped = { idx, clipped ->
                        session.setLayerClipped(idx, clipped)
                        refreshFrame()
                    },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 72.dp, end = 12.dp),
                )
            }
            StudioPanel.COLOR -> {
                ColorPickerPanel(
                    selectedArgb = selectedColor,
                    onColorSelected = { argb ->
                        selectedColor = argb
                        syncBrush(brushConfig, argb)
                    },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 72.dp, end = 12.dp),
                )
            }
            StudioPanel.SYMMETRY -> {
                SymmetryPanel(
                    selected = symmetry,
                    radialSegments = radialSegments,
                    onSelect = { opt, segs ->
                        symmetry = opt
                        radialSegments = segs
                        session.setSymmetry(opt, segs)
                    },
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(top = 72.dp, start = 12.dp),
                )
            }
            StudioPanel.NONE -> Unit
        }
    }
}

@Composable
private fun ToolButton(
    selected: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Surface(
        color = if (selected) StudioAccent.copy(alpha = 0.22f) else Color.Transparent,
        contentColor = if (selected) StudioAccent else StudioText,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .padding(horizontal = 2.dp)
            .clickable(onClick = onClick)
            .padding(8.dp),
    ) {
        content()
    }
}

@Composable
private fun VerticalCompactSlider(
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .width(34.dp)
            .height(92.dp),
    ) {
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = StudioAccent,
                activeTrackColor = StudioAccent,
                inactiveTrackColor = Color(0xFF393E4F),
            ),
            modifier = Modifier
                .width(92.dp)
                .graphicsLayer {
                    rotationZ = -90f
                    transformOrigin = TransformOrigin.Center
                },
        )
    }
}

@Composable
private fun SymmetryPanel(
    selected: SymmetryOption,
    radialSegments: Int,
    onSelect: (SymmetryOption, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = StudioSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, StudioBorder),
        shadowElevation = 10.dp,
        modifier = modifier.width(220.dp),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text("Symmetry Ruler", color = StudioText, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Spacer(Modifier.height(8.dp))
            SymmetryOption.entries.forEach { option ->
                val active = option == selected
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp)
                        .background(
                            if (active) StudioAccent.copy(alpha = 0.18f) else StudioSurfaceElevated,
                            RoundedCornerShape(8.dp),
                        )
                        .clickable { onSelect(option, radialSegments) }
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                ) {
                    Text(
                        text = option.label,
                        color = if (active) StudioAccent else StudioText,
                        fontSize = 13.sp,
                    )
                }
            }
            if (selected == SymmetryOption.RADIAL) {
                Spacer(Modifier.height(8.dp))
                Text("Radial Slices: $radialSegments", color = StudioTextMuted, fontSize = 12.sp)
                Slider(
                    value = radialSegments.toFloat(),
                    onValueChange = { onSelect(SymmetryOption.RADIAL, it.roundToInt()) },
                    valueRange = 2f..16f,
                    colors = SliderDefaults.colors(thumbColor = StudioAccent, activeTrackColor = StudioAccent),
                )
            }
        }
    }
}

private fun savePngToDevice(context: Context, title: String, pngBytes: ByteArray) {
    if (pngBytes.isEmpty()) return
    val safeName = title.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "artwork" }
    val filename = "${safeName}_${System.currentTimeMillis()}.png"

    try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/BremDraw")
            }
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                context.contentResolver.openOutputStream(uri)?.use { it.write(pngBytes) }
            }
        } else {
            val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_PICTURES), "BremDraw").apply { mkdirs() }
            File(dir, filename).writeBytes(pngBytes)
        }
        Toast.makeText(context, "Exported PNG: $filename", Toast.LENGTH_SHORT).show()
    } catch (e: Exception) {
        Toast.makeText(context, "Export failed: ${e.message}", Toast.LENGTH_SHORT).show()
    }
}
