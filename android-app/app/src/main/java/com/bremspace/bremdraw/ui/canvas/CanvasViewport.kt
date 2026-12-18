package com.bremspace.bremdraw.ui.canvas

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toSize
import com.bremspace.bremdraw.model.ActiveTool
import com.bremspace.bremdraw.model.SymmetryOption
import com.bremspace.bremdraw.ui.theme.StudioAccent
import com.bremspace.bremdraw.ui.theme.StudioBg
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Composable
fun CanvasViewport(
    bitmap: Bitmap,
    frameTick: Int,
    canvasWidth: Int,
    canvasHeight: Int,
    activeTool: ActiveTool,
    symmetry: SymmetryOption,
    radialSegments: Int,
    onBeginStroke: (Float, Float, Float) -> Unit,
    onMoveStroke: (Float, Float, Float) -> Unit,
    onEndStroke: (Float, Float, Float) -> Unit,
    onTapFill: (Int, Int) -> Unit,
    onPickColor: (Int, Int) -> Unit,
    onTwoFingerUndo: () -> Unit,
    onThreeFingerRedo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var viewSize by remember { mutableStateOf(IntSize.Zero) }
    var scale by remember { mutableFloatStateOf(1f) }
    var rotation by remember { mutableFloatStateOf(0f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    // Fit canvas cleanly on first layout
    val baseScale = remember(viewSize, canvasWidth, canvasHeight) {
        if (viewSize.width == 0 || viewSize.height == 0) {
            1f
        } else {
            val padW = viewSize.width * 0.88f
            val padH = viewSize.height * 0.88f
            min(padW / canvasWidth.toFloat(), padH / canvasHeight.toFloat())
        }
    }

    fun screenToCanvas(pos: Offset): Offset {
        val center = Offset(viewSize.width * 0.5f, viewSize.height * 0.5f)
        val totalScale = (baseScale * scale).coerceAtLeast(0.05f)
        val shifted = pos - center - panOffset
        val rad = -rotation * (PI.toFloat() / 180f)
        val cosR = cos(rad)
        val sinR = sin(rad)
        val unrotX = shifted.x * cosR - shifted.y * sinR
        val unrotY = shifted.x * sinR + shifted.y * cosR
        return Offset(
            x = unrotX / totalScale + canvasWidth * 0.5f,
            y = unrotY / totalScale + canvasHeight * 0.5f,
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(StudioBg)
            .onSizeChanged { viewSize = it }
            .pointerInput(activeTool, baseScale, canvasWidth, canvasHeight) {
                awaitEachGesture {
                    var maxPointers = 0
                    var totalMoved = 0f
                    var drawingActive = false
                    var lastCanvasPos = Offset.Zero
                    var lastPressure = 0.7f
                    var downTime = System.currentTimeMillis()

                    while (true) {
                        val event = awaitPointerEvent()
                        val activePointers = event.changes.filter { it.pressed }
                        if (activePointers.size > maxPointers) {
                            maxPointers = activePointers.size
                        }

                        if (activePointers.size >= 2) {
                            // Cancel accidental single-finger start if transitioning into multi-touch pan/zoom
                            if (drawingActive) {
                                onEndStroke(lastCanvasPos.x, lastCanvasPos.y, lastPressure)
                                drawingActive = false
                            }
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val rotChange = event.calculateRotation()
                            val centroid = event.calculateCentroid(useCurrent = true)
                            val center = Offset(viewSize.width * 0.5f, viewSize.height * 0.5f)

                            if (zoomChange != 1f || panChange != Offset.Zero || rotChange != 0f) {
                                totalMoved += panChange.getDistance() + kotlin.math.abs(zoomChange - 1f) * 100f
                                val oldScale = scale
                                val newScale = (scale * zoomChange).coerceIn(0.25f, 16f)
                                val factor = newScale / oldScale
                                val relCentroid = centroid - center - panOffset
                                panOffset = panOffset + panChange + relCentroid * (1f - factor)
                                scale = newScale
                                rotation = (rotation + rotChange) % 360f
                            }
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        } else if (activePointers.size == 1 && maxPointers == 1) {
                            val change = activePointers[0]
                            val pressure = if (change.pressure > 0f) change.pressure.coerceIn(0.05f, 1f) else 0.75f
                            val canvasPos = screenToCanvas(change.position)

                            when (event.type) {
                                PointerEventType.Press -> {
                                    downTime = System.currentTimeMillis()
                                    when (activeTool) {
                                        ActiveTool.FILL -> onTapFill(canvasPos.x.toInt(), canvasPos.y.toInt())
                                        ActiveTool.EYEDROPPER -> onPickColor(canvasPos.x.toInt(), canvasPos.y.toInt())
                                        ActiveTool.BRUSH, ActiveTool.SMUDGE, ActiveTool.ERASER -> {
                                            drawingActive = true
                                            lastCanvasPos = canvasPos
                                            lastPressure = pressure
                                            onBeginStroke(canvasPos.x, canvasPos.y, pressure)
                                        }
                                    }
                                    change.consume()
                                }
                                PointerEventType.Move -> {
                                    if (activeTool == ActiveTool.EYEDROPPER) {
                                        onPickColor(canvasPos.x.toInt(), canvasPos.y.toInt())
                                    } else if (drawingActive) {
                                        lastCanvasPos = canvasPos
                                        lastPressure = pressure
                                        onMoveStroke(canvasPos.x, canvasPos.y, pressure)
                                    }
                                    change.consume()
                                }
                            }
                        }

                        if (activePointers.isEmpty()) {
                            val elapsed = System.currentTimeMillis() - downTime
                            if (drawingActive) {
                                val upChange = event.changes.firstOrNull()
                                val finalPos = upChange?.let { screenToCanvas(it.position) } ?: lastCanvasPos
                                onEndStroke(finalPos.x, finalPos.y, lastPressure)
                            } else if (elapsed < 280L && totalMoved < 20f) {
                                if (maxPointers == 2) {
                                    onTwoFingerUndo()
                                } else if (maxPointers >= 3) {
                                    onThreeFingerRedo()
                                }
                            }
                            break
                        }
                    }
                }
            },
    ) {
        val imageBitmap = remember(bitmap, frameTick) { bitmap.asImageBitmap() }
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Reference frameTick so Compose invalidates when Rust composite updates the Bitmap in-place
            val tickGuard = frameTick >= 0
            if (!tickGuard) return@Canvas

            val totalScale = baseScale * scale
            val center = Offset(size.width * 0.5f, size.height * 0.5f)

            withTransform({
                translate(left = center.x + panOffset.x, top = center.y + panOffset.y)
                rotate(degrees = rotation, pivot = Offset.Zero)
                scale(scaleX = totalScale, scaleY = totalScale, pivot = Offset.Zero)
                translate(left = -canvasWidth * 0.5f, top = -canvasHeight * 0.5f)
            }) {
                drawImage(
                    image = imageBitmap,
                    dstOffset = IntOffset.Zero,
                    dstSize = IntSize(canvasWidth, canvasHeight),
                    filterQuality = if (totalScale > 1.5f) FilterQuality.None else FilterQuality.Low,
                )

                // Symmetry ruler guides
                if (symmetry != SymmetryOption.NONE) {
                    val dash = PathEffect.dashPathEffect(floatArrayOf(12f / totalScale, 10f / totalScale))
                    val strokeW = (1.5f / totalScale).coerceAtLeast(0.5f)
                    val cx = canvasWidth * 0.5f
                    val cy = canvasHeight * 0.5f
                    when (symmetry) {
                        SymmetryOption.VERTICAL -> {
                            drawLine(
                                color = StudioAccent.copy(alpha = 0.75f),
                                start = Offset(cx, 0f),
                                end = Offset(cx, canvasHeight.toFloat()),
                                strokeWidth = strokeW,
                                pathEffect = dash,
                            )
                        }
                        SymmetryOption.HORIZONTAL -> {
                            drawLine(
                                color = StudioAccent.copy(alpha = 0.75f),
                                start = Offset(0f, cy),
                                end = Offset(canvasWidth.toFloat(), cy),
                                strokeWidth = strokeW,
                                pathEffect = dash,
                            )
                        }
                        SymmetryOption.QUADRANT -> {
                            drawLine(StudioAccent.copy(alpha = 0.75f), Offset(cx, 0f), Offset(cx, canvasHeight.toFloat()), strokeW, pathEffect = dash)
                            drawLine(StudioAccent.copy(alpha = 0.75f), Offset(0f, cy), Offset(canvasWidth.toFloat(), cy), strokeW, pathEffect = dash)
                        }
                        SymmetryOption.RADIAL -> {
                            val r = maxOf(canvasWidth, canvasHeight).toFloat()
                            for (i in 0 until radialSegments) {
                                val a = (i * 2.0 * PI / radialSegments).toFloat()
                                drawLine(
                                    color = StudioAccent.copy(alpha = 0.65f),
                                    start = Offset(cx, cy),
                                    end = Offset(cx + cos(a) * r, cy + sin(a) * r),
                                    strokeWidth = strokeW,
                                    pathEffect = dash,
                                )
                            }
                        }
                        SymmetryOption.NONE -> Unit
                    }
                }
            }
        }
    }
}
