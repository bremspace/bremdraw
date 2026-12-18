# BremDraw — Procreate / ibisPaint Clone (Android Kotlin + Rust)

Aplikasi Android native (**Kotlin + Jetpack Compose**) dengan mesin raster & kuas **Rust** (`bremdraw_engine`) via JNI, serta integrasi alur reverse-engineering **REA (`rea-agents`)** untuk mempelajari referensi APK seperti ibisPaint.

## Struktur Project

```text
bremspace/bremdraw/
├── rust-engine/               # Crate Rust (cdylib + rlib): canvas, brush, layer, blend mode, undo, PNG, JNI
│   ├── Cargo.toml
│   └── src/
│       ├── brush.rs           # 7 preset kuas (Dip Pen, Airbrush, Pencil, Ink, Watercolor, Eraser, Smudge) + Stabilizer
│       ├── canvas.rs          # Compositing multi-layer, flood fill, eyedropper, undo/redo, PNG export
│       ├── color.rs           # Blend modes (Normal, Multiply, Screen, Overlay, Darken, Lighten, Color Dodge, Linear Burn, Add)
│       ├── history.rs         # Delta undo/redo stack (maks 40 langkah)
│       ├── jni_bridge.rs      # Ekspor ABI JNI untuk com.bremspace.bremdraw.engine.NativeCanvas
│       ├── layer.rs           # Layer metadata, DirtyRect, SymmetryMode (Mirror V/H, Quadrant, Radial/Kaleidoscope)
│       └── png.rs             # Pure-Rust PNG encoder
└── android-app/               # Project Android Gradle Kotlin DSL + Jetpack Compose
    ├── build.gradle.kts
    ├── settings.gradle.kts
    └── app/
        ├── build.gradle.kts   # Task Gradle buildRustNdk (cargo ndk) + Compose BOM
        └── src/main/
            ├── AndroidManifest.xml
            └── java/com/bremspace/bremdraw/
                ├── MainActivity.kt
                ├── engine/NativeCanvas.kt
                ├── model/DrawingModels.kt
                └── ui/
                    ├── theme/Theme.kt
                    ├── gallery/GalleryScreen.kt
                    └── canvas/
                        ├── CanvasScreen.kt
                        ├── CanvasViewport.kt
                        ├── BrushPanel.kt
                        ├── LayersPanel.kt
                        └── ColorPickerPanel.kt
```

## Build & Test

### 1. Test Mesin Rust (Host)

```bash
cd /root/bremspace/bremdraw/rust-engine
cargo test
```

### 2. Build APK Android (membutuhkan Android SDK + NDK + `cargo-ndk` + JDK 17)

Pasang target Rust Android & `cargo-ndk`:

```bash
rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android
cargo install cargo-ndk
```

Lalu build lewat Android Studio atau Gradle CLI:

```bash
cd /root/bremspace/bremdraw/android-app
gradle assembleDebug
```

Task Gradle `buildRustNdk` otomatis mengompilasi `libbremdraw_engine.so` untuk `arm64-v8a`, `armeabi-v7a`, dan `x86_64` ke `app/src/main/jniLibs/`.

## Alur Reverse Engineering APK Referensi dengan REA (`rea-agents`)

`rea-agents` sudah terpasang global (`/usr/bin/rea`) dan terkonfigurasi untuk Antigravity (`/root/.gemini/config/mcp_config.json` + skill di `/root/.gemini/config/skills/reverse-engineer-anything`).

Saat Anda memiliki file `ibisPaint.apk`:

1. Taruh file APK di path absolut (mis. `/root/bremspace/ibisPaint.apk`).
2. Untuk dekompilasi kode Java/Kotlin penuh, siapkan JDK + `jadx-headless-mcp` (`REA_JADX_MCP_JAR`) dan/atau Ghidra (`GHIDRA_INSTALL_DIR`) untuk library native `.so` di dalam APK.
3. Jalankan inspeksi arsip APK atau analisis via REA:
   ```bash
   rea inspect-artifact /root/bremspace/ibisPaint.apk --detail summary --json
   ```
   Atau minta agent memeriksa class/shader/brush tertentu menggunakan REA MCP (`inspect_android_package`, `open_binary`), lalu port logikanya ke `rust-engine/`.
