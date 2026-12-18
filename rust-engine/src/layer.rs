use crate::color::{BlendMode, Rgba};

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct DirtyRect {
    pub x: u32,
    pub y: u32,
    pub width: u32,
    pub height: u32,
}

impl DirtyRect {
    pub fn from_bounds(min_x: i32, min_y: i32, max_x: i32, max_y: i32, canvas_w: u32, canvas_h: u32) -> Option<Self> {
        let x0 = min_x.max(0).min(canvas_w as i32) as u32;
        let y0 = min_y.max(0).min(canvas_h as i32) as u32;
        let x1 = max_x.max(0).min(canvas_w as i32) as u32;
        let y1 = max_y.max(0).min(canvas_h as i32) as u32;
        if x1 <= x0 || y1 <= y0 {
            None
        } else {
            Some(Self {
                x: x0,
                y: y0,
                width: x1 - x0,
                height: y1 - y0,
            })
        }
    }

    pub fn union(self, other: Self) -> Self {
        let x0 = self.x.min(other.x);
        let y0 = self.y.min(other.y);
        let x1 = (self.x + self.width).max(other.x + other.width);
        let y1 = (self.y + self.height).max(other.y + other.height);
        Self {
            x: x0,
            y: y0,
            width: x1 - x0,
            height: y1 - y0,
        }
    }
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
#[repr(u8)]
pub enum SymmetryMode {
    None = 0,
    Vertical = 1,
    Horizontal = 2,
    Quadrant = 3,
    Radial = 4,
}

impl SymmetryMode {
    pub fn from_u8(v: u8) -> Self {
        match v {
            1 => Self::Vertical,
            2 => Self::Horizontal,
            3 => Self::Quadrant,
            4 => Self::Radial,
            _ => Self::None,
        }
    }
}

#[derive(Clone, Debug)]
pub struct Layer {
    pub id: u64,
    pub name: String,
    pub width: u32,
    pub height: u32,
    pub pixels: Vec<u8>,
    pub visible: bool,
    pub opacity: f32,
    pub blend_mode: BlendMode,
    pub alpha_lock: bool,
    pub clipped: bool,
}

impl Layer {
    pub fn new(id: u64, name: impl Into<String>, width: u32, height: u32) -> Self {
        let byte_len = (width as usize) * (height as usize) * 4;
        Self {
            id,
            name: name.into(),
            width,
            height,
            pixels: vec![0u8; byte_len],
            visible: true,
            opacity: 1.0,
            blend_mode: BlendMode::Normal,
            alpha_lock: false,
            clipped: false,
        }
    }

    pub fn fill(&mut self, color: Rgba) {
        for chunk in self.pixels.chunks_exact_mut(4) {
            chunk[0] = color.r;
            chunk[1] = color.g;
            chunk[2] = color.b;
            chunk[3] = color.a;
        }
    }

    pub fn clear(&mut self) {
        self.pixels.fill(0);
    }

    #[inline]
    pub fn get_pixel(&self, x: u32, y: u32) -> Rgba {
        let idx = ((y as usize) * (self.width as usize) + (x as usize)) * 4;
        Rgba::new(
            self.pixels[idx],
            self.pixels[idx + 1],
            self.pixels[idx + 2],
            self.pixels[idx + 3],
        )
    }

    #[inline]
    pub fn set_pixel(&mut self, x: u32, y: u32, color: Rgba) {
        let idx = ((y as usize) * (self.width as usize) + (x as usize)) * 4;
        self.pixels[idx] = color.r;
        self.pixels[idx + 1] = color.g;
        self.pixels[idx + 2] = color.b;
        self.pixels[idx + 3] = color.a;
    }

    pub fn copy_rect(&self, rect: DirtyRect) -> Vec<u8> {
        let row_bytes = (rect.width as usize) * 4;
        let mut out = vec![0u8; row_bytes * (rect.height as usize)];
        for row in 0..rect.height {
            let src_off = (((rect.y + row) as usize) * (self.width as usize) + (rect.x as usize)) * 4;
            let dst_off = (row as usize) * row_bytes;
            out[dst_off..dst_off + row_bytes].copy_from_slice(&self.pixels[src_off..src_off + row_bytes]);
        }
        out
    }

    pub fn write_rect(&mut self, rect: DirtyRect, data: &[u8]) {
        let row_bytes = (rect.width as usize) * 4;
        for row in 0..rect.height {
            let dst_off = (((rect.y + row) as usize) * (self.width as usize) + (rect.x as usize)) * 4;
            let src_off = (row as usize) * row_bytes;
            self.pixels[dst_off..dst_off + row_bytes].copy_from_slice(&data[src_off..src_off + row_bytes]);
        }
    }
}
