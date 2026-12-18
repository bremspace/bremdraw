package com.bremspace.bremdraw.model

enum class BrushKindOption(
    val id: Int,
    val label: String,
    val defaultSize: Float,
    val defaultOpacity: Float,
    val defaultFlow: Float,
    val defaultHardness: Float,
    val defaultSpacing: Float,
    val defaultStabilizer: Int,
) {
    HARD_PEN(0, "Dip Pen (Hard)", 14f, 1f, 1f, 0.92f, 0.10f, 4),
    SOFT_AIRBRUSH(1, "Airbrush", 64f, 0.75f, 0.25f, 0.10f, 0.08f, 2),
    PENCIL(2, "HB Pencil", 8f, 0.85f, 0.65f, 0.75f, 0.12f, 2),
    INK_PEN(3, "Studio Ink", 20f, 1f, 1f, 0.98f, 0.07f, 6),
    WATERCOLOR(4, "Watercolor", 44f, 0.55f, 0.35f, 0.35f, 0.12f, 3),
    ERASER(5, "Eraser", 32f, 1f, 1f, 0.85f, 0.10f, 2),
    SMUDGE(6, "Smudge", 36f, 0.70f, 0.60f, 0.25f, 0.10f, 1),
}

data class BrushConfigState(
    val kind: BrushKindOption = BrushKindOption.HARD_PEN,
    val size: Float = kind.defaultSize,
    val opacity: Float = kind.defaultOpacity,
    val flow: Float = kind.defaultFlow,
    val hardness: Float = kind.defaultHardness,
    val spacing: Float = kind.defaultSpacing,
    val stabilizer: Int = kind.defaultStabilizer,
    val pressureSize: Boolean = true,
    val pressureOpacity: Boolean = false,
) {
    companion object {
        fun fromPreset(kind: BrushKindOption): BrushConfigState = BrushConfigState(
            kind = kind,
            size = kind.defaultSize,
            opacity = kind.defaultOpacity,
            flow = kind.defaultFlow,
            hardness = kind.defaultHardness,
            spacing = kind.defaultSpacing,
            stabilizer = kind.defaultStabilizer,
            pressureSize = kind != BrushKindOption.SOFT_AIRBRUSH,
            pressureOpacity = kind == BrushKindOption.SOFT_AIRBRUSH ||
                kind == BrushKindOption.PENCIL ||
                kind == BrushKindOption.WATERCOLOR,
        )
    }
}

enum class ActiveTool {
    BRUSH,
    SMUDGE,
    ERASER,
    FILL,
    EYEDROPPER,
}

enum class BlendModeOption(val id: Int, val label: String) {
    NORMAL(0, "Normal"),
    MULTIPLY(1, "Multiply"),
    SCREEN(2, "Screen"),
    OVERLAY(3, "Overlay"),
    DARKEN(4, "Darken"),
    LIGHTEN(5, "Lighten"),
    COLOR_DODGE(6, "Color Dodge"),
    LINEAR_BURN(7, "Linear Burn"),
    ADD(8, "Add");

    companion object {
        fun fromId(id: Int): BlendModeOption = entries.firstOrNull { it.id == id } ?: NORMAL
    }
}

enum class SymmetryOption(val id: Int, val label: String) {
    NONE(0, "Off"),
    VERTICAL(1, "Mirror V"),
    HORIZONTAL(2, "Mirror H"),
    QUADRANT(3, "Quadrant"),
    RADIAL(4, "Kaleidoscope"),
}

data class LayerMeta(
    val index: Int,
    val id: Long,
    val name: String,
    val visible: Boolean,
    val opacity: Float,
    val blendMode: BlendModeOption,
    val alphaLock: Boolean,
    val clipped: Boolean,
)

data class CanvasPreset(
    val name: String,
    val width: Int,
    val height: Int,
    val subtitle: String,
)

data class GalleryProject(
    val id: String,
    val title: String,
    val width: Int,
    val height: Int,
    val createdAt: Long = System.currentTimeMillis(),
)

enum class StudioPanel {
    NONE,
    BRUSH,
    LAYERS,
    COLOR,
    SYMMETRY,
}
