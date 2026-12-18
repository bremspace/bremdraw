use crate::color::{composite_pixel, BlendMode, Rgba};
use crate::layer::{DirtyRect, Layer, SymmetryMode};

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
#[repr(u8)]
pub enum BrushKind {
    HardPen = 0,
    SoftAirbrush = 1,
    Pencil = 2,
    InkPen = 3,
    Watercolor = 4,
    Eraser = 5,
    Smudge = 6,
}

impl BrushKind {
    pub fn from_u8(v: u8) -> Self {
        match v {
            1 => Self::SoftAirbrush,
            2 => Self::Pencil,
            3 => Self::InkPen,
            4 => Self::Watercolor,
            5 => Self::Eraser,
            6 => Self::Smudge,
            _ => Self::HardPen,
        }
    }
}

#[derive(Clone, Copy, Debug)]
pub struct BrushConfig {
    pub kind: BrushKind,
    pub size: f32,
    pub opacity: f32,
    pub flow: f32,
    pub hardness: f32,
    pub spacing: f32,
    pub stabilizer: u8,
    pub pressure_size: bool,
    pub pressure_opacity: bool,
    pub color: Rgba,
}

impl Default for BrushConfig {
    fn default() -> Self {
        Self {
            kind: BrushKind::HardPen,
            size: 18.0,
            opacity: 1.0,
            flow: 1.0,
            hardness: 0.9,
            spacing: 0.12,
            stabilizer: 3,
            pressure_size: true,
            pressure_opacity: false,
            color: Rgba::BLACK,
        }
    }
}

impl BrushConfig {
    pub fn preset(kind: BrushKind, color: Rgba) -> Self {
        match kind {
            BrushKind::HardPen => Self {
                kind,
                size: 14.0,
                opacity: 1.0,
                flow: 1.0,
                hardness: 0.92,
                spacing: 0.10,
                stabilizer: 4,
                pressure_size: true,
                pressure_opacity: false,
                color,
            },
            BrushKind::SoftAirbrush => Self {
                kind,
                size: 64.0,
                opacity: 0.75,
                flow: 0.25,
                hardness: 0.10,
                spacing: 0.08,
                stabilizer: 2,
                pressure_size: false,
                pressure_opacity: true,
                color,
            },
            BrushKind::Pencil => Self {
                kind,
                size: 8.0,
                opacity: 0.85,
                flow: 0.65,
                hardness: 0.75,
                spacing: 0.12,
                stabilizer: 2,
                pressure_size: true,
                pressure_opacity: true,
                color,
            },
            BrushKind::InkPen => Self {
                kind,
                size: 20.0,
                opacity: 1.0,
                flow: 1.0,
                hardness: 0.98,
                spacing: 0.07,
                stabilizer: 6,
                pressure_size: true,
                pressure_opacity: false,
                color,
            },
            BrushKind::Watercolor => Self {
                kind,
                size: 44.0,
                opacity: 0.55,
                flow: 0.35,
                hardness: 0.35,
                spacing: 0.12,
                stabilizer: 3,
                pressure_size: true,
                pressure_opacity: true,
                color,
            },
            BrushKind::Eraser => Self {
                kind,
                size: 32.0,
                opacity: 1.0,
                flow: 1.0,
                hardness: 0.85,
                spacing: 0.10,
                stabilizer: 2,
                pressure_size: true,
                pressure_opacity: false,
                color: Rgba::TRANSPARENT,
            },
            BrushKind::Smudge => Self {
                kind,
                size: 36.0,
                opacity: 0.70,
                flow: 0.60,
                hardness: 0.25,
                spacing: 0.10,
                stabilizer: 1,
                pressure_size: true,
                pressure_opacity: false,
                color,
            },
        }
    }
}

#[derive(Clone, Copy, Debug)]
struct StrokeStabilizer {
    x: f32,
    y: f32,
    pressure: f32,
    alpha: f32,
}

impl StrokeStabilizer {
    fn new(x: f32, y: f32, pressure: f32, level: u8) -> Self {
        let clamped = level.min(10) as f32;
        // Level 0 => immediate (alpha = 1.0), Level 10 => strong damping (alpha ~ 0.12)
        let alpha = if clamped <= 0.0 {
            1.0
        } else {
            (1.0 - clamped * 0.088).max(0.12)
        };
        Self { x, y, pressure, alpha }
    }

    fn filter(&mut self, raw_x: f32, raw_y: f32, raw_pressure: f32) -> (f32, f32, f32) {
        self.x += (raw_x - self.x) * self.alpha;
        self.y += (raw_y - self.y) * self.alpha;
        self.pressure += (raw_pressure - self.pressure) * self.alpha;
        (self.x, self.y, self.pressure)
    }
}

#[derive(Debug)]
pub struct StrokeSession {
    pub config: BrushConfig,
    stabilizer: StrokeStabilizer,
    last_x: f32,
    last_y: f32,
    last_pressure: f32,
    carry_dist: f32,
    smudge_pickup: Option<Rgba>,
    pub dirty_rect: Option<DirtyRect>,
}

impl StrokeSession {
    pub fn begin(
        layer: &mut Layer,
        config: BrushConfig,
        x: f32,
        y: f32,
        pressure: f32,
        symmetry: SymmetryMode,
        radial_segments: u8,
    ) -> Self {
        let p = pressure.clamp(0.05, 1.0);
        let mut session = Self {
            config,
            stabilizer: StrokeStabilizer::new(x, y, p, config.stabilizer),
            last_x: x,
            last_y: y,
            last_pressure: p,
            carry_dist: 0.0,
            smudge_pickup: None,
            dirty_rect: None,
        };
        if config.kind == BrushKind::Smudge {
            session.smudge_pickup = Some(sample_layer_clamped(layer, x, y));
        }
        session.stamp_with_symmetry(layer, x, y, p, 0.0, symmetry, radial_segments);
        session
    }

    pub fn move_to(
        &mut self,
        layer: &mut Layer,
        raw_x: f32,
        raw_y: f32,
        raw_pressure: f32,
        symmetry: SymmetryMode,
        radial_segments: u8,
    ) -> Option<DirtyRect> {
        let p_in = raw_pressure.clamp(0.05, 1.0);
        let (sx, sy, sp) = self.stabilizer.filter(raw_x, raw_y, p_in);
        self.advance_segment(layer, sx, sy, sp, symmetry, radial_segments)
    }

    pub fn end(
        &mut self,
        layer: &mut Layer,
        raw_x: f32,
        raw_y: f32,
        raw_pressure: f32,
        symmetry: SymmetryMode,
        radial_segments: u8,
    ) -> Option<DirtyRect> {
        let p_in = raw_pressure.clamp(0.05, 1.0);
        self.advance_segment(layer, raw_x, raw_y, p_in, symmetry, radial_segments)
    }

    fn advance_segment(
        &mut self,
        layer: &mut Layer,
        target_x: f32,
        target_y: f32,
        target_pressure: f32,
        symmetry: SymmetryMode,
        radial_segments: u8,
    ) -> Option<DirtyRect> {
        let dx = target_x - self.last_x;
        let dy = target_y - self.last_y;
        let seg_len = (dx * dx + dy * dy).sqrt();
        if seg_len < 0.01 {
            return None;
        }

        let avg_p = 0.5 * (self.last_pressure + target_pressure);
        let eff_size = self.effective_diameter(avg_p, seg_len);
        let step = (eff_size * self.config.spacing.max(0.04)).max(0.75);

        let mut walked = if self.carry_dist > 0.0 {
            step - self.carry_dist
        } else {
            step
        };

        let mut segment_dirty: Option<DirtyRect> = None;

        while walked <= seg_len {
            let t = (walked / seg_len).clamp(0.0, 1.0);
            let ix = self.last_x + dx * t;
            let iy = self.last_y + dy * t;
            let ip = self.last_pressure + (target_pressure - self.last_pressure) * t;
            if let Some(d) = self.stamp_with_symmetry(layer, ix, iy, ip, seg_len, symmetry, radial_segments) {
                segment_dirty = Some(match segment_dirty {
                    Some(prev) => prev.union(d),
                    None => d,
                });
            }
            walked += step;
        }

        self.carry_dist = (seg_len - (walked - step)).clamp(0.0, step);
        self.last_x = target_x;
        self.last_y = target_y;
        self.last_pressure = target_pressure;

        if let Some(d) = segment_dirty {
            self.dirty_rect = Some(match self.dirty_rect {
                Some(prev) => prev.union(d),
                None => d,
            });
        }
        segment_dirty
    }

    fn effective_diameter(&self, pressure: f32, seg_len: f32) -> f32 {
        let mut d = self.config.size.max(1.0);
        if self.config.pressure_size {
            d *= 0.20 + 0.80 * pressure.powf(0.85);
        }
        if self.config.kind == BrushKind::InkPen {
            // Slight velocity taper like ibisPaint Dip Pen
            let speed_taper = (1.0 - (seg_len / 90.0).min(0.32)).max(0.68);
            d *= speed_taper;
        }
        d.max(1.0)
    }

    fn stamp_with_symmetry(
        &mut self,
        layer: &mut Layer,
        x: f32,
        y: f32,
        pressure: f32,
        seg_len: f32,
        symmetry: SymmetryMode,
        radial_segments: u8,
    ) -> Option<DirtyRect> {
        let w = layer.width as f32;
        let h = layer.height as f32;
        let cx = w * 0.5;
        let cy = h * 0.5;

        let mut points = [(0.0f32, 0.0f32); 16];
        let count = match symmetry {
            SymmetryMode::None => {
                points[0] = (x, y);
                1
            }
            SymmetryMode::Vertical => {
                points[0] = (x, y);
                points[1] = (w - x, y);
                2
            }
            SymmetryMode::Horizontal => {
                points[0] = (x, y);
                points[1] = (x, h - y);
                2
            }
            SymmetryMode::Quadrant => {
                points[0] = (x, y);
                points[1] = (w - x, y);
                points[2] = (x, h - y);
                points[3] = (w - x, h - y);
                4
            }
            SymmetryMode::Radial => {
                let n = radial_segments.clamp(2, 16) as usize;
                let rx = x - cx;
                let ry = y - cy;
                for (i, slot) in points.iter_mut().take(n).enumerate() {
                    let angle = (i as f32) * std::f32::consts::TAU / (n as f32);
                    let (sin_a, cos_a) = angle.sin_cos();
                    *slot = (cx + rx * cos_a - ry * sin_a, cy + rx * sin_a + ry * cos_a);
                }
                n
            }
        };

        let mut total_dirty: Option<DirtyRect> = None;
        for &(px, py) in &points[..count] {
            if let Some(d) = self.stamp_dab(layer, px, py, pressure, seg_len) {
                total_dirty = Some(match total_dirty {
                    Some(prev) => prev.union(d),
                    None => d,
                });
            }
        }
        if let Some(d) = total_dirty {
            self.dirty_rect = Some(match self.dirty_rect {
                Some(prev) => prev.union(d),
                None => d,
            });
        }
        total_dirty
    }

    fn stamp_dab(
        &mut self,
        layer: &mut Layer,
        cx: f32,
        cy: f32,
        pressure: f32,
        seg_len: f32,
    ) -> Option<DirtyRect> {
        let diameter = self.effective_diameter(pressure, seg_len);
        let radius = (diameter * 0.5).max(0.5);
        let min_x = (cx - radius - 1.0).floor() as i32;
        let min_y = (cy - radius - 1.0).floor() as i32;
        let max_x = (cx + radius + 1.0).ceil() as i32;
        let max_y = (cy + radius + 1.0).ceil() as i32;

        let rect = DirtyRect::from_bounds(min_x, min_y, max_x + 1, max_y + 1, layer.width, layer.height)?;
        let opacity_mult = if self.config.pressure_opacity {
            self.config.opacity * (0.2 + 0.8 * pressure)
        } else {
            self.config.opacity
        } * self.config.flow;

        if self.config.kind == BrushKind::Smudge {
            let sampled = sample_layer_clamped(layer, cx, cy);
            let prev_pickup = self.smudge_pickup.unwrap_or(sampled);
            let blend_r = (prev_pickup.r as f32 * 0.65 + sampled.r as f32 * 0.35) as u8;
            let blend_g = (prev_pickup.g as f32 * 0.65 + sampled.g as f32 * 0.35) as u8;
            let blend_b = (prev_pickup.b as f32 * 0.65 + sampled.b as f32 * 0.35) as u8;
            let blend_a = (prev_pickup.a as f32 * 0.65 + sampled.a as f32 * 0.35) as u8;
            self.smudge_pickup = Some(Rgba::new(blend_r, blend_g, blend_b, blend_a));
        }

        let hardness = self.config.hardness.clamp(0.0, 0.99);
        let inner_r = radius * hardness;
        let feather = (radius - inner_r).max(0.75);

        for py in rect.y..(rect.y + rect.height) {
            for px in rect.x..(rect.x + rect.width) {
                let dx = (px as f32 + 0.5) - cx;
                let dy = (py as f32 + 0.5) - cy;
                let dist = (dx * dx + dy * dy).sqrt();
                if dist > radius {
                    continue;
                }

                let mut falloff = if dist <= inner_r {
                    1.0
                } else {
                    let t = ((dist - inner_r) / feather).clamp(0.0, 1.0);
                    // Smoothstep falloff
                    1.0 - t * t * (3.0 - 2.0 * t)
                };

                match self.config.kind {
                    BrushKind::Pencil => {
                        let grain = paper_grain(px, py);
                        falloff *= 0.45 + 0.55 * grain;
                    }
                    BrushKind::Watercolor => {
                        // Subtle pigment pooling near outer rim
                        let edge_boost = if dist > radius * 0.72 { 1.25 } else { 0.85 };
                        falloff = (falloff * edge_boost).min(1.0);
                    }
                    _ => {}
                }

                let dab_alpha = (falloff * opacity_mult).clamp(0.0, 1.0);
                if dab_alpha <= 0.001 {
                    continue;
                }

                let dst = layer.get_pixel(px, py);
                if self.config.kind == BrushKind::Eraser {
                    let new_a = ((dst.a as f32) * (1.0 - dab_alpha)).round().clamp(0.0, 255.0) as u8;
                    if new_a == 0 {
                        layer.set_pixel(px, py, Rgba::TRANSPARENT);
                    } else {
                        layer.set_pixel(px, py, Rgba::new(dst.r, dst.g, dst.b, new_a));
                    }
                } else {
                    let src_color = if self.config.kind == BrushKind::Smudge {
                        self.smudge_pickup.unwrap_or(self.config.color)
                    } else {
                        self.config.color
                    };
                    let src = Rgba::new(src_color.r, src_color.g, src_color.b, 255);
                    let mut out = composite_pixel(dst, src, BlendMode::Normal, dab_alpha);
                    if layer.alpha_lock {
                        out.a = dst.a;
                    }
                    layer.set_pixel(px, py, out);
                }
            }
        }
        Some(rect)
    }
}

#[inline]
fn paper_grain(x: u32, y: u32) -> f32 {
    let mut n = x.wrapping_mul(374761393).wrapping_add(y.wrapping_mul(668265263));
    n = (n ^ (n >> 13)).wrapping_mul(1274126177);
    let v = (n ^ (n >> 16)) & 0xFF;
    v as f32 / 255.0
}

fn sample_layer_clamped(layer: &Layer, x: f32, y: f32) -> Rgba {
    let ix = (x.round() as i32).clamp(0, layer.width as i32 - 1) as u32;
    let iy = (y.round() as i32).clamp(0, layer.height as i32 - 1) as u32;
    layer.get_pixel(ix, iy)
}
