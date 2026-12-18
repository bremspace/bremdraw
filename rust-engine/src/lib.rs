pub mod brush;
pub mod canvas;
pub mod color;
pub mod history;
pub mod jni_bridge;
pub mod layer;
pub mod png;

#[cfg(test)]
mod tests {
    use crate::brush::{BrushConfig, BrushKind};
    use crate::canvas::CanvasEngine;
    use crate::color::{hsv_to_rgba, BlendMode, Rgba};
    use crate::layer::SymmetryMode;

    #[test]
    fn canvas_initializes_with_white_composite_and_one_layer() {
        let engine = CanvasEngine::new(64, 64);
        assert_eq!(engine.layers.len(), 1);
        assert_eq!(engine.eyedropper(10, 10), Rgba::WHITE);
    }

    #[test]
    fn brush_stroke_paints_and_undo_redo_restores_exact_pixels() {
        let mut engine = CanvasEngine::new(128, 128);
        engine.set_brush(BrushConfig::preset(BrushKind::HardPen, Rgba::new(255, 0, 0, 255)));
        engine.begin_stroke(20.0, 20.0, 0.8);
        engine.move_stroke(60.0, 60.0, 0.9);
        engine.end_stroke(60.0, 60.0, 0.9);

        let painted = engine.eyedropper(20, 20);
        assert_eq!(painted, Rgba::new(255, 0, 0, 255));
        assert!(engine.can_undo());

        assert!(engine.undo());
        assert_eq!(engine.eyedropper(20, 20), Rgba::WHITE);
        assert!(engine.can_redo());

        assert!(engine.redo());
        assert_eq!(engine.eyedropper(20, 20), Rgba::new(255, 0, 0, 255));
    }

    #[test]
    fn symmetry_vertical_mirrors_stroke() {
        let mut engine = CanvasEngine::new(100, 100);
        engine.set_symmetry(SymmetryMode::Vertical, 4);
        engine.set_brush(BrushConfig::preset(BrushKind::HardPen, Rgba::new(0, 128, 255, 255)));
        engine.begin_stroke(15.0, 50.0, 1.0);
        engine.end_stroke(15.0, 50.0, 1.0);

        assert_eq!(engine.eyedropper(15, 50), Rgba::new(0, 128, 255, 255));
        assert_eq!(engine.eyedropper(85, 50), Rgba::new(0, 128, 255, 255));
    }

    #[test]
    fn layer_blend_mode_multiply_and_clipping_mask_work() {
        let mut engine = CanvasEngine::new(32, 32);
        engine.layers[0].fill(Rgba::TRANSPARENT);
        // Base layer: paint red square only on left half
        for y in 0..32 {
            for x in 0..16 {
                engine.layers[0].set_pixel(x, y, Rgba::new(200, 100, 100, 255));
            }
        }
        let idx = engine.add_layer(Some("Multiply Clip".into()));
        engine.set_layer_blend_mode(idx, BlendMode::Multiply);
        engine.set_layer_clipped(idx, true);
        engine.layers[idx].fill(Rgba::new(128, 255, 255, 255));
        engine.composite_all();

        // Left half: clipped & multiplied => darker red (~100, 100, 100)
        let left = engine.eyedropper(4, 16);
        assert!(left.r < 110 && left.g == 100 && left.b == 100);
        // Right half: base layer alpha is 0, so clipped layer is masked out => white bg
        let right = engine.eyedropper(24, 16);
        assert_eq!(right, Rgba::WHITE);
    }

    #[test]
    fn flood_fill_fills_contiguous_region_and_undoes() {
        let mut engine = CanvasEngine::new(40, 40);
        // Draw a vertical barrier at x=20
        for y in 0..40 {
            engine.layers[0].set_pixel(20, y, Rgba::BLACK);
        }
        engine.composite_all();
        assert!(engine.flood_fill(5, 5, Rgba::new(0, 200, 50, 255), 8));
        assert_eq!(engine.eyedropper(5, 5), Rgba::new(0, 200, 50, 255));
        assert_eq!(engine.eyedropper(30, 5), Rgba::WHITE);

        assert!(engine.undo());
        assert_eq!(engine.eyedropper(5, 5), Rgba::WHITE);
    }

    #[test]
    fn export_png_produces_valid_png_signature_and_chunks() {
        let mut engine = CanvasEngine::new(16, 16);
        engine.set_brush(BrushConfig::preset(BrushKind::HardPen, hsv_to_rgba(210.0, 0.8, 0.9, 1.0)));
        engine.begin_stroke(8.0, 8.0, 1.0);
        engine.end_stroke(8.0, 8.0, 1.0);

        let png = engine.export_png();
        assert!(png.starts_with(&[137, 80, 78, 71, 13, 10, 26, 10]));
        assert!(png.windows(4).any(|w| w == b"IHDR"));
        assert!(png.windows(4).any(|w| w == b"IDAT"));
        assert!(png.ends_with(&[0, 0, 0, 0, b'I', b'E', b'N', b'D', 0xAE, 0x42, 0x60, 0x82]));
    }
}
