package com.bremspace.bremdraw.engine

import android.graphics.Bitmap
import com.bremspace.bremdraw.model.BlendModeOption
import com.bremspace.bremdraw.model.BrushConfigState
import com.bremspace.bremdraw.model.LayerMeta
import com.bremspace.bremdraw.model.SymmetryOption
import org.json.JSONArray
import java.io.Closeable
import java.nio.ByteBuffer

object NativeCanvas {
    init {
        System.loadLibrary("bremdraw_engine")
    }

    external fun nativeCreate(width: Int, height: Int): Long
    external fun nativeDestroy(handle: Long)

    external fun nativeBeginStroke(handle: Long, x: Float, y: Float, pressure: Float)
    external fun nativeMoveStroke(handle: Long, x: Float, y: Float, pressure: Float)
    external fun nativeEndStroke(handle: Long, x: Float, y: Float, pressure: Float)

    external fun nativeSetBrush(
        handle: Long,
        kind: Int,
        size: Float,
        opacity: Float,
        flow: Float,
        hardness: Float,
        spacing: Float,
        stabilizer: Int,
        pressureSize: Boolean,
        pressureOpacity: Boolean,
        argb: Int,
    )

    external fun nativeSetSymmetry(handle: Long, mode: Int, radialSegments: Int)
    external fun nativeFloodFill(handle: Long, x: Int, y: Int, argb: Int, tolerance: Int): Boolean
    external fun nativeEyedropper(handle: Long, x: Int, y: Int): Int

    external fun nativeUndo(handle: Long): Boolean
    external fun nativeRedo(handle: Long): Boolean
    external fun nativeCanUndo(handle: Long): Boolean
    external fun nativeCanRedo(handle: Long): Boolean

    external fun nativeLayerCount(handle: Long): Int
    external fun nativeActiveLayerIndex(handle: Long): Int
    external fun nativeSelectLayer(handle: Long, index: Int): Boolean
    external fun nativeAddLayer(handle: Long, name: String): Int
    external fun nativeDeleteLayer(handle: Long, index: Int): Boolean
    external fun nativeDuplicateLayer(handle: Long, index: Int): Int
    external fun nativeMoveLayer(handle: Long, fromIndex: Int, toIndex: Int): Boolean
    external fun nativeMergeDown(handle: Long, index: Int): Boolean
    external fun nativeClearActiveLayer(handle: Long)
    external fun nativeSetLayerVisible(handle: Long, index: Int, visible: Boolean)
    external fun nativeSetLayerOpacity(handle: Long, index: Int, opacity: Float)
    external fun nativeSetLayerBlendMode(handle: Long, index: Int, mode: Int)
    external fun nativeSetLayerAlphaLock(handle: Long, index: Int, locked: Boolean)
    external fun nativeSetLayerClipped(handle: Long, index: Int, clipped: Boolean)
    external fun nativeGetLayerMetaJson(handle: Long): String

    external fun nativeCopyCompositeRgba(handle: Long, directBuffer: ByteBuffer): Boolean
    external fun nativeCopyLayerThumbnailRgba(
        handle: Long,
        index: Int,
        thumbW: Int,
        thumbH: Int,
        directBuffer: ByteBuffer,
    ): Boolean

    external fun nativeExportPng(handle: Long): ByteArray
}

class BremCanvasSession(
    val width: Int,
    val height: Int,
) : Closeable {
    private var handle: Long = NativeCanvas.nativeCreate(width, height)
    private val pixelBuffer: ByteBuffer = ByteBuffer.allocateDirect(width * height * 4)

    @Synchronized
    fun beginStroke(x: Float, y: Float, pressure: Float) {
        if (handle != 0L) NativeCanvas.nativeBeginStroke(handle, x, y, pressure)
    }

    @Synchronized
    fun moveStroke(x: Float, y: Float, pressure: Float) {
        if (handle != 0L) NativeCanvas.nativeMoveStroke(handle, x, y, pressure)
    }

    @Synchronized
    fun endStroke(x: Float, y: Float, pressure: Float) {
        if (handle != 0L) NativeCanvas.nativeEndStroke(handle, x, y, pressure)
    }

    @Synchronized
    fun applyBrush(brush: BrushConfigState, argb: Int) {
        if (handle == 0L) return
        NativeCanvas.nativeSetBrush(
            handle = handle,
            kind = brush.kind.id,
            size = brush.size,
            opacity = brush.opacity,
            flow = brush.flow,
            hardness = brush.hardness,
            spacing = brush.spacing,
            stabilizer = brush.stabilizer,
            pressureSize = brush.pressureSize,
            pressureOpacity = brush.pressureOpacity,
            argb = argb,
        )
    }

    @Synchronized
    fun setSymmetry(option: SymmetryOption, radialSegments: Int) {
        if (handle != 0L) NativeCanvas.nativeSetSymmetry(handle, option.id, radialSegments)
    }

    @Synchronized
    fun floodFill(x: Int, y: Int, argb: Int, tolerance: Int = 24): Boolean {
        return handle != 0L && NativeCanvas.nativeFloodFill(handle, x, y, argb, tolerance)
    }

    @Synchronized
    fun eyedropper(x: Int, y: Int): Int {
        return if (handle != 0L) NativeCanvas.nativeEyedropper(handle, x, y) else 0xFFFFFFFF.toInt()
    }

    @Synchronized
    fun undo(): Boolean = handle != 0L && NativeCanvas.nativeUndo(handle)

    @Synchronized
    fun redo(): Boolean = handle != 0L && NativeCanvas.nativeRedo(handle)

    @Synchronized
    fun canUndo(): Boolean = handle != 0L && NativeCanvas.nativeCanUndo(handle)

    @Synchronized
    fun canRedo(): Boolean = handle != 0L && NativeCanvas.nativeCanRedo(handle)

    @Synchronized
    fun activeLayerIndex(): Int = if (handle != 0L) NativeCanvas.nativeActiveLayerIndex(handle) else 0

    @Synchronized
    fun selectLayer(index: Int): Boolean = handle != 0L && NativeCanvas.nativeSelectLayer(handle, index)

    @Synchronized
    fun addLayer(name: String = ""): Int = if (handle != 0L) NativeCanvas.nativeAddLayer(handle, name) else -1

    @Synchronized
    fun deleteLayer(index: Int): Boolean = handle != 0L && NativeCanvas.nativeDeleteLayer(handle, index)

    @Synchronized
    fun duplicateLayer(index: Int): Int = if (handle != 0L) NativeCanvas.nativeDuplicateLayer(handle, index) else -1

    @Synchronized
    fun mergeDown(index: Int): Boolean = handle != 0L && NativeCanvas.nativeMergeDown(handle, index)

    @Synchronized
    fun clearActiveLayer() {
        if (handle != 0L) NativeCanvas.nativeClearActiveLayer(handle)
    }

    @Synchronized
    fun setLayerVisible(index: Int, visible: Boolean) {
        if (handle != 0L) NativeCanvas.nativeSetLayerVisible(handle, index, visible)
    }

    @Synchronized
    fun setLayerOpacity(index: Int, opacity: Float) {
        if (handle != 0L) NativeCanvas.nativeSetLayerOpacity(handle, index, opacity)
    }

    @Synchronized
    fun setLayerBlendMode(index: Int, mode: BlendModeOption) {
        if (handle != 0L) NativeCanvas.nativeSetLayerBlendMode(handle, index, mode.id)
    }

    @Synchronized
    fun setLayerAlphaLock(index: Int, locked: Boolean) {
        if (handle != 0L) NativeCanvas.nativeSetLayerAlphaLock(handle, index, locked)
    }

    @Synchronized
    fun setLayerClipped(index: Int, clipped: Boolean) {
        if (handle != 0L) NativeCanvas.nativeSetLayerClipped(handle, index, clipped)
    }

    @Synchronized
    fun getLayers(): List<LayerMeta> {
        if (handle == 0L) return emptyList()
        val raw = NativeCanvas.nativeGetLayerMetaJson(handle)
        val arr = JSONArray(raw)
        return List(arr.length()) { i ->
            val obj = arr.getJSONObject(i)
            LayerMeta(
                index = i,
                id = obj.getLong("id"),
                name = obj.getString("name"),
                visible = obj.getBoolean("visible"),
                opacity = obj.getDouble("opacity").toFloat(),
                blendMode = BlendModeOption.fromId(obj.getInt("blendMode")),
                alphaLock = obj.getBoolean("alphaLock"),
                clipped = obj.getBoolean("clipped"),
            )
        }
    }

    @Synchronized
    fun copyToBitmap(bitmap: Bitmap): Boolean {
        if (handle == 0L) return false
        pixelBuffer.rewind()
        val ok = NativeCanvas.nativeCopyCompositeRgba(handle, pixelBuffer)
        if (ok) {
            pixelBuffer.rewind()
            bitmap.copyPixelsFromBuffer(pixelBuffer)
        }
        return ok
    }

    @Synchronized
    fun copyLayerThumbnail(index: Int, bitmap: Bitmap): Boolean {
        if (handle == 0L) return false
        val buf = ByteBuffer.allocateDirect(bitmap.width * bitmap.height * 4)
        val ok = NativeCanvas.nativeCopyLayerThumbnailRgba(handle, index, bitmap.width, bitmap.height, buf)
        if (ok) {
            buf.rewind()
            bitmap.copyPixelsFromBuffer(buf)
        }
        return ok
    }

    @Synchronized
    fun exportPng(): ByteArray {
        return if (handle != 0L) NativeCanvas.nativeExportPng(handle) else ByteArray(0)
    }

    @Synchronized
    override fun close() {
        if (handle != 0L) {
            NativeCanvas.nativeDestroy(handle)
            handle = 0L
        }
    }
}
