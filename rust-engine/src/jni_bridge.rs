use jni::objects::{JByteBuffer, JClass, JString};
use jni::sys::{jboolean, jbyteArray, jfloat, jint, jlong, jstring, JNI_FALSE, JNI_TRUE};
use jni::JNIEnv;

use crate::brush::{BrushConfig, BrushKind};
use crate::canvas::CanvasEngine;
use crate::color::{BlendMode, Rgba};
use crate::layer::SymmetryMode;

unsafe fn with_engine<R>(handle: jlong, f: impl FnOnce(&mut CanvasEngine) -> R) -> Option<R> {
    if handle == 0 {
        return None;
    }
    let engine = &mut *(handle as *mut CanvasEngine);
    Some(f(engine))
}

fn to_jbool(v: bool) -> jboolean {
    if v { JNI_TRUE } else { JNI_FALSE }
}

#[no_mangle]
pub extern "system" fn Java_com_bremspace_bremdraw_engine_NativeCanvas_nativeCreate(
    _env: JNIEnv,
    _class: JClass,
    width: jint,
    height: jint,
) -> jlong {
    let engine = Box::new(CanvasEngine::new(width.max(1) as u32, height.max(1) as u32));
    Box::into_raw(engine) as jlong
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_bremspace_bremdraw_engine_NativeCanvas_nativeDestroy(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
) {
    if handle != 0 {
        drop(Box::from_raw(handle as *mut CanvasEngine));
    }
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_bremspace_bremdraw_engine_NativeCanvas_nativeBeginStroke(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
    x: jfloat,
    y: jfloat,
    pressure: jfloat,
) {
    with_engine(handle, |e| e.begin_stroke(x, y, pressure));
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_bremspace_bremdraw_engine_NativeCanvas_nativeMoveStroke(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
    x: jfloat,
    y: jfloat,
    pressure: jfloat,
) {
    with_engine(handle, |e| e.move_stroke(x, y, pressure));
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_bremspace_bremdraw_engine_NativeCanvas_nativeEndStroke(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
    x: jfloat,
    y: jfloat,
    pressure: jfloat,
) {
    with_engine(handle, |e| e.end_stroke(x, y, pressure));
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_bremspace_bremdraw_engine_NativeCanvas_nativeSetBrush(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
    kind: jint,
    size: jfloat,
    opacity: jfloat,
    flow: jfloat,
    hardness: jfloat,
    spacing: jfloat,
    stabilizer: jint,
    pressure_size: jboolean,
    pressure_opacity: jboolean,
    argb: jint,
) {
    with_engine(handle, |e| {
        e.set_brush(BrushConfig {
            kind: BrushKind::from_u8(kind.clamp(0, 255) as u8),
            size: size.clamp(1.0, 500.0),
            opacity: opacity.clamp(0.0, 1.0),
            flow: flow.clamp(0.01, 1.0),
            hardness: hardness.clamp(0.0, 1.0),
            spacing: spacing.clamp(0.04, 1.0),
            stabilizer: stabilizer.clamp(0, 10) as u8,
            pressure_size: pressure_size != JNI_FALSE,
            pressure_opacity: pressure_opacity != JNI_FALSE,
            color: Rgba::from_argb_u32(argb as u32),
        });
    });
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_bremspace_bremdraw_engine_NativeCanvas_nativeSetSymmetry(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
    mode: jint,
    radial_segments: jint,
) {
    with_engine(handle, |e| {
        e.set_symmetry(
            SymmetryMode::from_u8(mode.clamp(0, 255) as u8),
            radial_segments.clamp(2, 16) as u8,
        );
    });
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_bremspace_bremdraw_engine_NativeCanvas_nativeFloodFill(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
    x: jint,
    y: jint,
    argb: jint,
    tolerance: jint,
) -> jboolean {
    let ok = with_engine(handle, |e| {
        e.flood_fill(x, y, Rgba::from_argb_u32(argb as u32), tolerance.clamp(0, 255) as u8)
    })
    .unwrap_or(false);
    to_jbool(ok)
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_bremspace_bremdraw_engine_NativeCanvas_nativeEyedropper(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
    x: jint,
    y: jint,
) -> jint {
    with_engine(handle, |e| e.eyedropper(x, y).to_argb_u32() as jint).unwrap_or(0)
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_bremspace_bremdraw_engine_NativeCanvas_nativeUndo(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
) -> jboolean {
    to_jbool(with_engine(handle, |e| e.undo()).unwrap_or(false))
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_bremspace_bremdraw_engine_NativeCanvas_nativeRedo(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
) -> jboolean {
    to_jbool(with_engine(handle, |e| e.redo()).unwrap_or(false))
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_bremspace_bremdraw_engine_NativeCanvas_nativeCanUndo(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
) -> jboolean {
    to_jbool(with_engine(handle, |e| e.can_undo()).unwrap_or(false))
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_bremspace_bremdraw_engine_NativeCanvas_nativeCanRedo(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
) -> jboolean {
    to_jbool(with_engine(handle, |e| e.can_redo()).unwrap_or(false))
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_bremspace_bremdraw_engine_NativeCanvas_nativeLayerCount(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
) -> jint {
    with_engine(handle, |e| e.layers.len() as jint).unwrap_or(0)
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_bremspace_bremdraw_engine_NativeCanvas_nativeActiveLayerIndex(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
) -> jint {
    with_engine(handle, |e| e.active_layer_index() as jint).unwrap_or(0)
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_bremspace_bremdraw_engine_NativeCanvas_nativeSelectLayer(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
    index: jint,
) -> jboolean {
    let ok = if index < 0 {
        false
    } else {
        with_engine(handle, |e| e.select_layer(index as usize)).unwrap_or(false)
    };
    to_jbool(ok)
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_bremspace_bremdraw_engine_NativeCanvas_nativeAddLayer(
    mut env: JNIEnv,
    _class: JClass,
    handle: jlong,
    name: JString,
) -> jint {
    let label = env
        .get_string(&name)
        .ok()
        .map(|s| s.to_string_lossy().into_owned())
        .filter(|s| !s.is_empty());
    with_engine(handle, |e| e.add_layer(label) as jint).unwrap_or(-1)
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_bremspace_bremdraw_engine_NativeCanvas_nativeDeleteLayer(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
    index: jint,
) -> jboolean {
    let ok = if index < 0 {
        false
    } else {
        with_engine(handle, |e| e.delete_layer(index as usize)).unwrap_or(false)
    };
    to_jbool(ok)
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_bremspace_bremdraw_engine_NativeCanvas_nativeDuplicateLayer(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
    index: jint,
) -> jint {
    if index < 0 {
        return -1;
    }
    with_engine(handle, |e| e.duplicate_layer(index as usize).map(|i| i as jint).unwrap_or(-1))
        .unwrap_or(-1)
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_bremspace_bremdraw_engine_NativeCanvas_nativeMoveLayer(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
    from_index: jint,
    to_index: jint,
) -> jboolean {
    let ok = if from_index < 0 || to_index < 0 {
        false
    } else {
        with_engine(handle, |e| e.move_layer(from_index as usize, to_index as usize)).unwrap_or(false)
    };
    to_jbool(ok)
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_bremspace_bremdraw_engine_NativeCanvas_nativeMergeDown(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
    index: jint,
) -> jboolean {
    let ok = if index < 0 {
        false
    } else {
        with_engine(handle, |e| e.merge_down(index as usize)).unwrap_or(false)
    };
    to_jbool(ok)
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_bremspace_bremdraw_engine_NativeCanvas_nativeClearActiveLayer(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
) {
    with_engine(handle, |e| e.clear_active_layer());
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_bremspace_bremdraw_engine_NativeCanvas_nativeSetLayerVisible(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
    index: jint,
    visible: jboolean,
) {
    if index >= 0 {
        with_engine(handle, |e| e.set_layer_visible(index as usize, visible != JNI_FALSE));
    }
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_bremspace_bremdraw_engine_NativeCanvas_nativeSetLayerOpacity(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
    index: jint,
    opacity: jfloat,
) {
    if index >= 0 {
        with_engine(handle, |e| e.set_layer_opacity(index as usize, opacity));
    }
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_bremspace_bremdraw_engine_NativeCanvas_nativeSetLayerBlendMode(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
    index: jint,
    mode: jint,
) {
    if index >= 0 {
        with_engine(handle, |e| {
            e.set_layer_blend_mode(index as usize, BlendMode::from_u8(mode.clamp(0, 255) as u8));
        });
    }
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_bremspace_bremdraw_engine_NativeCanvas_nativeSetLayerAlphaLock(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
    index: jint,
    locked: jboolean,
) {
    if index >= 0 {
        with_engine(handle, |e| e.set_layer_alpha_lock(index as usize, locked != JNI_FALSE));
    }
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_bremspace_bremdraw_engine_NativeCanvas_nativeSetLayerClipped(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
    index: jint,
    clipped: jboolean,
) {
    if index >= 0 {
        with_engine(handle, |e| e.set_layer_clipped(index as usize, clipped != JNI_FALSE));
    }
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_bremspace_bremdraw_engine_NativeCanvas_nativeGetLayerMetaJson(
    env: JNIEnv,
    _class: JClass,
    handle: jlong,
) -> jstring {
    let json = with_engine(handle, |e| {
        let mut s = String::from("[");
        for (i, layer) in e.layers.iter().enumerate() {
            if i > 0 {
                s.push(',');
            }
            let escaped = layer.name.replace('\\', "\\\\").replace('"', "\\\"");
            s.push_str(&format!(
                "{{\"id\":{},\"name\":\"{}\",\"visible\":{},\"opacity\":{:.4},\"blendMode\":{},\"alphaLock\":{},\"clipped\":{}}}",
                layer.id,
                escaped,
                layer.visible,
                layer.opacity,
                layer.blend_mode as u8,
                layer.alpha_lock,
                layer.clipped
            ));
        }
        s.push(']');
        s
    })
    .unwrap_or_else(|| "[]".to_string());

    env.new_string(json).map(|s| s.into_raw()).unwrap_or(std::ptr::null_mut())
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_bremspace_bremdraw_engine_NativeCanvas_nativeCopyCompositeRgba(
    env: JNIEnv,
    _class: JClass,
    handle: jlong,
    direct_buffer: JByteBuffer,
) -> jboolean {
    let ok = with_engine(handle, |e| {
        let Ok(ptr) = env.get_direct_buffer_address(&direct_buffer) else {
            return false;
        };
        let Ok(cap) = env.get_direct_buffer_capacity(&direct_buffer) else {
            return false;
        };
        if cap < e.composite.len() {
            return false;
        }
        std::ptr::copy_nonoverlapping(e.composite.as_ptr(), ptr, e.composite.len());
        true
    })
    .unwrap_or(false);
    to_jbool(ok)
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_bremspace_bremdraw_engine_NativeCanvas_nativeCopyLayerThumbnailRgba(
    env: JNIEnv,
    _class: JClass,
    handle: jlong,
    index: jint,
    thumb_w: jint,
    thumb_h: jint,
    direct_buffer: JByteBuffer,
) -> jboolean {
    if index < 0 || thumb_w <= 0 || thumb_h <= 0 {
        return JNI_FALSE;
    }
    let ok = with_engine(handle, |e| {
        let Some(layer) = e.layers.get(index as usize) else {
            return false;
        };
        let tw = thumb_w as usize;
        let th = thumb_h as usize;
        let needed = tw * th * 4;
        let Ok(ptr) = env.get_direct_buffer_address(&direct_buffer) else {
            return false;
        };
        let Ok(cap) = env.get_direct_buffer_capacity(&direct_buffer) else {
            return false;
        };
        if cap < needed {
            return false;
        }
        let dst = std::slice::from_raw_parts_mut(ptr, needed);
        for ty in 0..th {
            let sy = (ty * (layer.height as usize)) / th;
            for tx in 0..tw {
                let sx = (tx * (layer.width as usize)) / tw;
                let src_idx = (sy * (layer.width as usize) + sx) * 4;
                let dst_idx = (ty * tw + tx) * 4;
                dst[dst_idx..dst_idx + 4].copy_from_slice(&layer.pixels[src_idx..src_idx + 4]);
            }
        }
        true
    })
    .unwrap_or(false);
    to_jbool(ok)
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_bremspace_bremdraw_engine_NativeCanvas_nativeExportPng(
    env: JNIEnv,
    _class: JClass,
    handle: jlong,
) -> jbyteArray {
    let bytes = with_engine(handle, |e| e.export_png()).unwrap_or_default();
    env.byte_array_from_slice(&bytes)
        .map(|arr| arr.into_raw())
        .unwrap_or(std::ptr::null_mut())
}
