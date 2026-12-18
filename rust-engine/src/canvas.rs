use std::collections::VecDeque;

use crate::brush::{BrushConfig, BrushKind, StrokeSession};
use crate::color::{composite_pixel, BlendMode, Rgba};
use crate::history::{HistoryAction, HistoryStack};
use crate::layer::{DirtyRect, Layer, SymmetryMode};
use crate::png::encode_rgba_png;

struct ActiveStrokeState {
    layer_id: u64,
    pre_stroke_snapshot: Vec<u8>,
    session: StrokeSession,
}

pub struct CanvasEngine {
    pub width: u32,
    pub height: u32,
    pub background_color: Rgba,
    pub background_visible: bool,
    pub layers: Vec<Layer>,
    pub active_layer_idx: usize,
    pub composite: Vec<u8>,
    pub brush: BrushConfig,
    pub symmetry: SymmetryMode,
    pub radial_segments: u8,
    next_layer_id: u64,
    history: HistoryStack,
    active_stroke: Option<ActiveStrokeState>,
}

impl CanvasEngine {
    pub fn new(width: u32, height: u32) -> Self {
        let width = width.clamp(1, 8192);
        let height = height.clamp(1, 8192);
        let layer1 = Layer::new(1, "Layer 1", width, height);
        let byte_len = (width as usize) * (height as usize) * 4;
        let mut engine = Self {
            width,
            height,
            background_color: Rgba::WHITE,
            background_visible: true,
            layers: vec![layer1],
            active_layer_idx: 0,
            composite: vec![0u8; byte_len],
            brush: BrushConfig::default(),
            symmetry: SymmetryMode::None,
            radial_segments: 6,
            next_layer_id: 2,
            history: HistoryStack::default(),
            active_stroke: None,
        };
        engine.composite_all();
        engine
    }

    pub fn active_layer_index(&self) -> usize {
        self.active_layer_idx.min(self.layers.len().saturating_sub(1))
    }

    pub fn add_layer(&mut self, name: Option<String>) -> usize {
        let id = self.next_layer_id;
        self.next_layer_id += 1;
        let label = name.unwrap_or_else(|| format!("Layer {}", id));
        let layer = Layer::new(id, label, self.width, self.height);
        let insert_idx = (self.active_layer_index() + 1).min(self.layers.len());
        self.layers.insert(insert_idx, layer.clone());
        self.active_layer_idx = insert_idx;
        self.history.push(HistoryAction::AddLayer {
            index: insert_idx,
            layer,
        });
        insert_idx
    }

    pub fn delete_layer(&mut self, index: usize) -> bool {
        if self.layers.len() <= 1 || index >= self.layers.len() {
            return false;
        }
        let removed = self.layers.remove(index);
        if self.active_layer_idx >= self.layers.len() {
            self.active_layer_idx = self.layers.len() - 1;
        }
        self.history.push(HistoryAction::DeleteLayer {
            index,
            layer: removed,
        });
        self.composite_all();
        true
    }

    pub fn duplicate_layer(&mut self, index: usize) -> Option<usize> {
        let src = self.layers.get(index)?.clone();
        let id = self.next_layer_id;
        self.next_layer_id += 1;
        let mut copy = src;
        copy.id = id;
        copy.name = format!("{} Copy", copy.name);
        let insert_idx = index + 1;
        self.layers.insert(insert_idx, copy.clone());
        self.active_layer_idx = insert_idx;
        self.history.push(HistoryAction::AddLayer {
            index: insert_idx,
            layer: copy,
        });
        self.composite_all();
        Some(insert_idx)
    }

    pub fn move_layer(&mut self, from_index: usize, to_index: usize) -> bool {
        if from_index >= self.layers.len() || to_index >= self.layers.len() || from_index == to_index {
            return false;
        }
        let layer = self.layers.remove(from_index);
        self.layers.insert(to_index, layer);
        self.active_layer_idx = to_index;
        self.composite_all();
        true
    }

    pub fn merge_down(&mut self, index: usize) -> bool {
        if index == 0 || index >= self.layers.len() {
            return false;
        }
        let upper = self.layers.remove(index);
        let lower_idx = index - 1;
        let lower_before = self.layers[lower_idx].pixels.clone();
        let lower = &mut self.layers[lower_idx];

        let total_px = (self.width as usize) * (self.height as usize);
        for i in 0..total_px {
            let off = i * 4;
            let dst = Rgba::new(
                lower.pixels[off],
                lower.pixels[off + 1],
                lower.pixels[off + 2],
                lower.pixels[off + 3],
            );
            let src = Rgba::new(
                upper.pixels[off],
                upper.pixels[off + 1],
                upper.pixels[off + 2],
                upper.pixels[off + 3],
            );
            let merged = if upper.visible {
                composite_pixel(dst, src, upper.blend_mode, upper.opacity)
            } else {
                dst
            };
            lower.pixels[off] = merged.r;
            lower.pixels[off + 1] = merged.g;
            lower.pixels[off + 2] = merged.b;
            lower.pixels[off + 3] = merged.a;
        }
        let lower_after = lower.pixels.clone();
        self.active_layer_idx = lower_idx;
        self.history.push(HistoryAction::MergeDown {
            upper_index: index,
            upper_layer: upper,
            lower_before,
            lower_after,
        });
        self.composite_all();
        true
    }

    pub fn clear_active_layer(&mut self) {
        let idx = self.active_layer_index();
        let rect = DirtyRect {
            x: 0,
            y: 0,
            width: self.width,
            height: self.height,
        };
        let layer = &mut self.layers[idx];
        let before = layer.pixels.clone();
        layer.clear();
        let after = layer.pixels.clone();
        let layer_id = layer.id;
        self.history.push(HistoryAction::PixelDelta {
            layer_id,
            rect,
            before,
            after,
        });
        self.composite_all();
    }

    pub fn select_layer(&mut self, index: usize) -> bool {
        if index < self.layers.len() {
            self.active_layer_idx = index;
            true
        } else {
            false
        }
    }

    pub fn set_layer_visible(&mut self, index: usize, visible: bool) {
        if let Some(layer) = self.layers.get_mut(index) {
            layer.visible = visible;
            self.composite_all();
        }
    }

    pub fn set_layer_opacity(&mut self, index: usize, opacity: f32) {
        if let Some(layer) = self.layers.get_mut(index) {
            layer.opacity = opacity.clamp(0.0, 1.0);
            self.composite_all();
        }
    }

    pub fn set_layer_blend_mode(&mut self, index: usize, mode: BlendMode) {
        if let Some(layer) = self.layers.get_mut(index) {
            layer.blend_mode = mode;
            self.composite_all();
        }
    }

    pub fn set_layer_alpha_lock(&mut self, index: usize, locked: bool) {
        if let Some(layer) = self.layers.get_mut(index) {
            layer.alpha_lock = locked;
        }
    }

    pub fn set_layer_clipped(&mut self, index: usize, clipped: bool) {
        if let Some(layer) = self.layers.get_mut(index) {
            layer.clipped = clipped;
            self.composite_all();
        }
    }

    pub fn set_background(&mut self, color: Rgba, visible: bool) {
        self.background_color = color;
        self.background_visible = visible;
        self.composite_all();
    }

    pub fn set_brush(&mut self, config: BrushConfig) {
        self.brush = config;
    }

    pub fn set_brush_preset(&mut self, kind: BrushKind) {
        let current_color = self.brush.color;
        self.brush = BrushConfig::preset(kind, current_color);
    }

    pub fn set_symmetry(&mut self, mode: SymmetryMode, radial_segments: u8) {
        self.symmetry = mode;
        self.radial_segments = radial_segments.clamp(2, 16);
    }

    pub fn begin_stroke(&mut self, x: f32, y: f32, pressure: f32) {
        let idx = self.active_layer_index();
        if !self.layers[idx].visible {
            return;
        }
        let pre_stroke_snapshot = self.layers[idx].pixels.clone();
        let layer_id = self.layers[idx].id;
        let session = StrokeSession::begin(
            &mut self.layers[idx],
            self.brush,
            x,
            y,
            pressure,
            self.symmetry,
            self.radial_segments,
        );
        if let Some(dirty) = session.dirty_rect {
            self.composite_region(dirty);
        }
        self.active_stroke = Some(ActiveStrokeState {
            layer_id,
            pre_stroke_snapshot,
            session,
        });
    }

    pub fn move_stroke(&mut self, x: f32, y: f32, pressure: f32) {
        let idx = self.active_layer_index();
        let Some(ref mut stroke) = self.active_stroke else {
            return;
        };
        if self.layers[idx].id != stroke.layer_id {
            return;
        }
        if let Some(dirty) = stroke.session.move_to(
            &mut self.layers[idx],
            x,
            y,
            pressure,
            self.symmetry,
            self.radial_segments,
        ) {
            self.composite_region(dirty);
        }
    }

    pub fn end_stroke(&mut self, x: f32, y: f32, pressure: f32) {
        let idx = self.active_layer_index();
        let Some(mut stroke) = self.active_stroke.take() else {
            return;
        };
        if self.layers[idx].id != stroke.layer_id {
            return;
        }
        if let Some(dirty) = stroke.session.end(
            &mut self.layers[idx],
            x,
            y,
            pressure,
            self.symmetry,
            self.radial_segments,
        ) {
            self.composite_region(dirty);
        }

        if let Some(rect) = stroke.session.dirty_rect {
            let after = self.layers[idx].copy_rect(rect);
            let before = copy_rect_from_slice(&stroke.pre_stroke_snapshot, self.width, rect);
            if before != after {
                self.history.push(HistoryAction::PixelDelta {
                    layer_id: stroke.layer_id,
                    rect,
                    before,
                    after,
                });
            }
        }
    }

    pub fn flood_fill(&mut self, start_x: i32, start_y: i32, fill_color: Rgba, tolerance: u8) -> bool {
        if start_x < 0 || start_y < 0 || start_x >= self.width as i32 || start_y >= self.height as i32 {
            return false;
        }
        let idx = self.active_layer_index();
        if !self.layers[idx].visible {
            return false;
        }

        let sx = start_x as u32;
        let sy = start_y as u32;
        let target = self.layers[idx].get_pixel(sx, sy);
        if target == fill_color {
            return false;
        }

        let w = self.width;
        let h = self.height;
        let mut visited = vec![false; (w as usize) * (h as usize)];
        let mut queue = VecDeque::new();
        queue.push_back((sx, sy));
        visited[(sy as usize) * (w as usize) + (sx as usize)] = true;

        let mut min_x = sx as i32;
        let mut min_y = sy as i32;
        let mut max_x = sx as i32;
        let mut max_y = sy as i32;
        let mut coords = Vec::new();

        while let Some((px, py)) = queue.pop_front() {
            let cur = self.layers[idx].get_pixel(px, py);
            if !color_within_tolerance(cur, target, tolerance) {
                continue;
            }
            if self.layers[idx].alpha_lock && cur.a == 0 {
                continue;
            }
            coords.push((px, py, cur.a));
            min_x = min_x.min(px as i32);
            min_y = min_y.min(py as i32);
            max_x = max_x.max(px as i32);
            max_y = max_y.max(py as i32);

            let neighbors = [
                (px.wrapping_sub(1), py, px > 0),
                (px + 1, py, px + 1 < w),
                (px, py.wrapping_sub(1), py > 0),
                (px, py + 1, py + 1 < h),
            ];
            for (nx, ny, valid) in neighbors {
                if valid {
                    let vi = (ny as usize) * (w as usize) + (nx as usize);
                    if !visited[vi] {
                        visited[vi] = true;
                        queue.push_back((nx, ny));
                    }
                }
            }
        }

        if coords.is_empty() {
            return false;
        }

        let Some(rect) = DirtyRect::from_bounds(min_x, min_y, max_x + 1, max_y + 1, w, h) else {
            return false;
        };
        let before = self.layers[idx].copy_rect(rect);
        let alpha_lock = self.layers[idx].alpha_lock;
        for (px, py, orig_a) in coords {
            let c = if alpha_lock {
                Rgba::new(fill_color.r, fill_color.g, fill_color.b, orig_a)
            } else {
                fill_color
            };
            self.layers[idx].set_pixel(px, py, c);
        }
        let after = self.layers[idx].copy_rect(rect);
        let layer_id = self.layers[idx].id;
        self.history.push(HistoryAction::PixelDelta {
            layer_id,
            rect,
            before,
            after,
        });
        self.composite_region(rect);
        true
    }

    pub fn eyedropper(&self, x: i32, y: i32) -> Rgba {
        let cx = x.clamp(0, self.width as i32 - 1) as u32;
        let cy = y.clamp(0, self.height as i32 - 1) as u32;
        let idx = ((cy as usize) * (self.width as usize) + (cx as usize)) * 4;
        Rgba::new(
            self.composite[idx],
            self.composite[idx + 1],
            self.composite[idx + 2],
            self.composite[idx + 3],
        )
    }

    pub fn undo(&mut self) -> bool {
        let Some(action) = self.history.pop_undo() else {
            return false;
        };
        match action {
            HistoryAction::PixelDelta {
                layer_id,
                rect,
                before,
                after,
            } => {
                if let Some(layer) = self.layers.iter_mut().find(|l| l.id == layer_id) {
                    layer.write_rect(rect, &before);
                    self.composite_region(rect);
                }
                self.history.push_redo(HistoryAction::PixelDelta {
                    layer_id,
                    rect,
                    before,
                    after,
                });
            }
            HistoryAction::AddLayer { index, layer } => {
                if index < self.layers.len() && self.layers[index].id == layer.id {
                    self.layers.remove(index);
                    if self.active_layer_idx >= self.layers.len() {
                        self.active_layer_idx = self.layers.len().saturating_sub(1);
                    }
                    self.composite_all();
                }
                self.history.push_redo(HistoryAction::AddLayer { index, layer });
            }
            HistoryAction::DeleteLayer { index, layer } => {
                let insert_at = index.min(self.layers.len());
                self.layers.insert(insert_at, layer.clone());
                self.active_layer_idx = insert_at;
                self.composite_all();
                self.history.push_redo(HistoryAction::DeleteLayer { index, layer });
            }
            HistoryAction::MergeDown {
                upper_index,
                upper_layer,
                lower_before,
                lower_after,
            } => {
                let lower_idx = upper_index.saturating_sub(1).min(self.layers.len().saturating_sub(1));
                self.layers[lower_idx].pixels = lower_before.clone();
                let insert_at = upper_index.min(self.layers.len());
                self.layers.insert(insert_at, upper_layer.clone());
                self.active_layer_idx = insert_at;
                self.composite_all();
                self.history.push_redo(HistoryAction::MergeDown {
                    upper_index,
                    upper_layer,
                    lower_before,
                    lower_after,
                });
            }
        }
        true
    }

    pub fn redo(&mut self) -> bool {
        let Some(action) = self.history.pop_redo() else {
            return false;
        };
        match action {
            HistoryAction::PixelDelta {
                layer_id,
                rect,
                before,
                after,
            } => {
                if let Some(layer) = self.layers.iter_mut().find(|l| l.id == layer_id) {
                    layer.write_rect(rect, &after);
                    self.composite_region(rect);
                }
                self.history.push_undo_direct(HistoryAction::PixelDelta {
                    layer_id,
                    rect,
                    before,
                    after,
                });
            }
            HistoryAction::AddLayer { index, layer } => {
                let insert_at = index.min(self.layers.len());
                self.layers.insert(insert_at, layer.clone());
                self.active_layer_idx = insert_at;
                self.composite_all();
                self.history.push_undo_direct(HistoryAction::AddLayer { index, layer });
            }
            HistoryAction::DeleteLayer { index, layer } => {
                if index < self.layers.len() && self.layers[index].id == layer.id {
                    self.layers.remove(index);
                    if self.active_layer_idx >= self.layers.len() {
                        self.active_layer_idx = self.layers.len().saturating_sub(1);
                    }
                    self.composite_all();
                }
                self.history.push_undo_direct(HistoryAction::DeleteLayer { index, layer });
            }
            HistoryAction::MergeDown {
                upper_index,
                upper_layer,
                lower_before,
                lower_after,
            } => {
                if upper_index < self.layers.len() {
                    self.layers.remove(upper_index);
                }
                let lower_idx = upper_index.saturating_sub(1).min(self.layers.len().saturating_sub(1));
                self.layers[lower_idx].pixels = lower_after.clone();
                self.active_layer_idx = lower_idx;
                self.composite_all();
                self.history.push_undo_direct(HistoryAction::MergeDown {
                    upper_index,
                    upper_layer,
                    lower_before,
                    lower_after,
                });
            }
        }
        true
    }

    pub fn can_undo(&self) -> bool {
        self.history.can_undo()
    }

    pub fn can_redo(&self) -> bool {
        self.history.can_redo()
    }

    pub fn composite_all(&mut self) {
        self.composite_region(DirtyRect {
            x: 0,
            y: 0,
            width: self.width,
            height: self.height,
        });
    }

    pub fn composite_region(&mut self, rect: DirtyRect) {
        let base_bg = if self.background_visible {
            self.background_color
        } else {
            Rgba::TRANSPARENT
        };

        let w = self.width as usize;
        for py in rect.y..(rect.y + rect.height) {
            let row_base = (py as usize) * w;
            for px in rect.x..(rect.x + rect.width) {
                let idx = (row_base + (px as usize)) * 4;
                let mut acc = base_bg;
                let mut base_clip_alpha: Option<u8> = None;

                for layer in &self.layers {
                    if !layer.visible {
                        if !layer.clipped {
                            base_clip_alpha = Some(0);
                        }
                        continue;
                    }
                    let mut src = Rgba::new(
                        layer.pixels[idx],
                        layer.pixels[idx + 1],
                        layer.pixels[idx + 2],
                        layer.pixels[idx + 3],
                    );

                    if layer.clipped {
                        let mask_a = base_clip_alpha.unwrap_or(0);
                        src.a = ((src.a as u16 * mask_a as u16) / 255) as u8;
                    } else {
                        base_clip_alpha = Some(src.a);
                    }

                    if src.a > 0 {
                        acc = composite_pixel(acc, src, layer.blend_mode, layer.opacity);
                    }
                }

                self.composite[idx] = acc.r;
                self.composite[idx + 1] = acc.g;
                self.composite[idx + 2] = acc.b;
                self.composite[idx + 3] = acc.a;
            }
        }
    }

    pub fn export_png(&self) -> Vec<u8> {
        encode_rgba_png(self.width, self.height, &self.composite)
    }
}

fn color_within_tolerance(a: Rgba, b: Rgba, tol: u8) -> bool {
    let dr = (a.r as i16 - b.r as i16).abs();
    let dg = (a.g as i16 - b.g as i16).abs();
    let db = (a.b as i16 - b.b as i16).abs();
    let da = (a.a as i16 - b.a as i16).abs();
    let t = tol as i16;
    dr <= t && dg <= t && db <= t && da <= t
}

fn copy_rect_from_slice(pixels: &[u8], canvas_w: u32, rect: DirtyRect) -> Vec<u8> {
    let row_bytes = (rect.width as usize) * 4;
    let mut out = vec![0u8; row_bytes * (rect.height as usize)];
    for row in 0..rect.height {
        let src_off = (((rect.y + row) as usize) * (canvas_w as usize) + (rect.x as usize)) * 4;
        let dst_off = (row as usize) * row_bytes;
        out[dst_off..dst_off + row_bytes].copy_from_slice(&pixels[src_off..src_off + row_bytes]);
    }
    out
}
