#[derive(Clone, Copy, Debug, PartialEq, Eq)]
#[repr(C)]
pub struct Rgba {
    pub r: u8,
    pub g: u8,
    pub b: u8,
    pub a: u8,
}

impl Rgba {
    pub const TRANSPARENT: Self = Self { r: 0, g: 0, b: 0, a: 0 };
    pub const WHITE: Self = Self { r: 255, g: 255, b: 255, a: 255 };
    pub const BLACK: Self = Self { r: 0, g: 0, b: 0, a: 255 };

    #[inline]
    pub const fn new(r: u8, g: u8, b: u8, a: u8) -> Self {
        Self { r, g, b, a }
    }

    pub fn from_argb_u32(argb: u32) -> Self {
        Self {
            a: ((argb >> 24) & 0xFF) as u8,
            r: ((argb >> 16) & 0xFF) as u8,
            g: ((argb >> 8) & 0xFF) as u8,
            b: (argb & 0xFF) as u8,
        }
    }

    pub fn to_argb_u32(self) -> u32 {
        ((self.a as u32) << 24)
            | ((self.r as u32) << 16)
            | ((self.g as u32) << 8)
            | (self.b as u32)
    }
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
#[repr(u8)]
pub enum BlendMode {
    Normal = 0,
    Multiply = 1,
    Screen = 2,
    Overlay = 3,
    Darken = 4,
    Lighten = 5,
    ColorDodge = 6,
    LinearBurn = 7,
    Add = 8,
}

impl BlendMode {
    pub fn from_u8(v: u8) -> Self {
        match v {
            1 => Self::Multiply,
            2 => Self::Screen,
            3 => Self::Overlay,
            4 => Self::Darken,
            5 => Self::Lighten,
            6 => Self::ColorDodge,
            7 => Self::LinearBurn,
            8 => Self::Add,
            _ => Self::Normal,
        }
    }
}

#[inline]
fn blend_channel(cb: f32, cs: f32, mode: BlendMode) -> f32 {
    match mode {
        BlendMode::Normal => cs,
        BlendMode::Multiply => cb * cs,
        BlendMode::Screen => cb + cs - cb * cs,
        BlendMode::Overlay => {
            if cb <= 0.5 {
                2.0 * cb * cs
            } else {
                1.0 - 2.0 * (1.0 - cb) * (1.0 - cs)
            }
        }
        BlendMode::Darken => cb.min(cs),
        BlendMode::Lighten => cb.max(cs),
        BlendMode::ColorDodge => {
            if cb == 0.0 {
                0.0
            } else if cs >= 1.0 {
                1.0
            } else {
                (cb / (1.0 - cs)).min(1.0)
            }
        }
        BlendMode::LinearBurn => (cb + cs - 1.0).max(0.0),
        BlendMode::Add => (cb + cs).min(1.0),
    }
}

/// Composites straight-alpha `src` over straight-alpha `dst` using Porter-Duff `source-over`
/// combined with the requested separable blend mode.
#[inline]
pub fn composite_pixel(dst: Rgba, src: Rgba, mode: BlendMode, layer_opacity: f32) -> Rgba {
    let sa = (src.a as f32 / 255.0) * layer_opacity.clamp(0.0, 1.0);
    if sa <= 0.0001 {
        return dst;
    }

    let da = dst.a as f32 / 255.0;
    let sr = src.r as f32 / 255.0;
    let sg = src.g as f32 / 255.0;
    let sb = src.b as f32 / 255.0;

    if da <= 0.0001 && mode == BlendMode::Normal {
        return Rgba::new(
            src.r,
            src.g,
            src.b,
            (sa * 255.0).round().clamp(0.0, 255.0) as u8,
        );
    }

    let dr = dst.r as f32 / 255.0;
    let dg = dst.g as f32 / 255.0;
    let db = dst.b as f32 / 255.0;

    let br = blend_channel(dr, sr, mode);
    let bg = blend_channel(dg, sg, mode);
    let bb = blend_channel(db, sb, mode);

    // W3C Compositing & Blending formula with straight-alpha backdrop
    let mix_r = (1.0 - da) * sr + da * br;
    let mix_g = (1.0 - da) * sg + da * bg;
    let mix_b = (1.0 - da) * sb + da * bb;

    let out_a = sa + da * (1.0 - sa);
    if out_a <= 0.0001 {
        return Rgba::TRANSPARENT;
    }

    let out_r = ((sa * mix_r + da * (1.0 - sa) * dr) / out_a).clamp(0.0, 1.0);
    let out_g = ((sa * mix_g + da * (1.0 - sa) * dg) / out_a).clamp(0.0, 1.0);
    let out_b = ((sa * mix_b + da * (1.0 - sa) * db) / out_a).clamp(0.0, 1.0);

    Rgba::new(
        (out_r * 255.0).round() as u8,
        (out_g * 255.0).round() as u8,
        (out_b * 255.0).round() as u8,
        (out_a * 255.0).round().clamp(0.0, 255.0) as u8,
    )
}

pub fn hsv_to_rgba(h_deg: f32, s: f32, v: f32, a: f32) -> Rgba {
    let h = ((h_deg % 360.0) + 360.0) % 360.0;
    let s = s.clamp(0.0, 1.0);
    let v = v.clamp(0.0, 1.0);
    let c = v * s;
    let x = c * (1.0 - ((h / 60.0) % 2.0 - 1.0).abs());
    let m = v - c;

    let (r1, g1, b1) = if h < 60.0 {
        (c, x, 0.0)
    } else if h < 120.0 {
        (x, c, 0.0)
    } else if h < 180.0 {
        (0.0, c, x)
    } else if h < 240.0 {
        (0.0, x, c)
    } else if h < 300.0 {
        (x, 0.0, c)
    } else {
        (c, 0.0, x)
    };

    Rgba::new(
        ((r1 + m) * 255.0).round().clamp(0.0, 255.0) as u8,
        ((g1 + m) * 255.0).round().clamp(0.0, 255.0) as u8,
        ((b1 + m) * 255.0).round().clamp(0.0, 255.0) as u8,
        (a.clamp(0.0, 1.0) * 255.0).round().clamp(0.0, 255.0) as u8,
    )
}
