# PixelLab — Complete Project Guide (Interview Prep)

**PixelLab** is a JavaFX desktop application for the Multimedia Systems practical assignment. It loads images, converts pixels between six color spaces, edits channels in real time, visualizes color in 2D/3D, picks colors with cross-space sync, quantizes palettes, and exports results.

**Repository:** [github.com/MahmoudDe/pixel-lab](https://github.com/MahmoudDe/pixel-lab)

---

## Table of contents

1. [Quick start](#quick-start)
2. [Tech stack](#tech-stack)
3. [Architecture overview](#architecture-overview)
4. [How the app works (end-to-end)](#how-the-app-works-end-to-end)
5. [Project tree](#project-tree)
6. [File-by-file reference](#file-by-file-reference)
7. [Color spaces & math](#color-spaces--math)
8. [Assignment requirements](#assignment-requirements)
9. [Interview talking points](#interview-talking-points)
10. [Troubleshooting](#troubleshooting)

---

## Quick start

```bash
./mvnw javafx:run
```

Or run `com.pixellab.Launcher` from your IDE (Java 17+).

| Shortcut | Action |
|----------|--------|
| `Ctrl/⌘ + O` | Open image |
| `Ctrl/⌘ + S` | Save image |
| `Shift + Ctrl/⌘ + R` | Reset to original |

---

## Tech stack

| Layer | Technology | Why |
|-------|------------|-----|
| Language | Java 17 | Course requirement |
| UI | JavaFX 21 + FXML | Desktop GUI, declarative layout |
| Build | Maven + Maven Wrapper | Reproducible builds without global Maven |
| i18n | Gson + JSON | English / Arabic strings |
| Image I/O | `javax.imageio` + `javafx.swing` | Export PNG/JPEG from JavaFX `Image` |
| Concurrency | `ExecutorService` + `IntStream.parallel()` | Keep UI responsive on large images |

---

## Architecture overview

The project follows a **layered** design:

```
┌─────────────────────────────────────────────────────────────┐
│  UI (FXML + MainController + custom views)                  │
├─────────────────────────────────────────────────────────────┤
│  State (ImageSession, ImageRaster, models)                  │
├─────────────────────────────────────────────────────────────┤
│  Services (processing, math, export, previews, formatting)  │
├─────────────────────────────────────────────────────────────┤
│  JavaFX platform (Image, PixelReader/Writer, 3D SubScene)   │
└─────────────────────────────────────────────────────────────┘
```

```mermaid
flowchart TB
    subgraph entry["Entry"]
        L[Launcher]
        PA[PixelLabApplication]
    end

    subgraph ui["UI"]
        FXML[MainView.fxml]
        MC[MainController]
        V2[ColorSpace2DView]
        V3[ColorSpace3DView]
    end

    subgraph state["State"]
        IS[ImageSession]
        IR[ImageRaster]
    end

    subgraph svc["Services"]
        IPS[ImageProcessingService]
        CSM[ColorSpaceMath]
        CPS[ChannelPreviewService]
        CVF[ColorValueFormatter]
        IES[ImageExportService]
    end

    L --> PA --> FXML --> MC
    MC --> IS
    MC --> IPS
    MC --> V2
    MC --> V3
    IPS --> CSM
    IPS --> IR
    IS --> IR
    MC --> CPS
    MC --> CVF
    MC --> IES
```

**Design principles you can mention in an interview:**

- **Non-destructive editing:** Original pixels live in `ImageRaster` and are never mutated.
- **Separation of concerns:** UI does not contain color math; `ColorSpaceMath` is pure logic.
- **Reactive UI:** `ImageView` binds to `session.displayImageProperty()`; processing updates pixels in place.
- **Performance:** Debouncing (40 ms), background thread, parallel pixel loop, identity fast-path, buffer reuse.

---

## How the app works (end-to-end)

### 1. Startup

1. JVM runs `Launcher.main()` → `Application.launch(PixelLabApplication)`.
2. `PixelLabApplication.start()` loads `I18n` from `strings_<lang>.json`.
3. FXML loads `MainView.fxml`; `MainController.initialize()` wires events, shortcuts, 2D/3D views.
4. Window shows empty canvas + sidebar placeholder.

### 2. Loading an image

1. User opens file (toolbar, empty button, or drag-and-drop).
2. JavaFX `Image` loads from file URI (may load in background).
3. `ImageSession.open(file, image)` stores file reference and shows image.
4. When dimensions are ready, `ImageRaster.fromImage(image)` copies every pixel into `int[]` ARGB.
5. `session.setSourceRaster(raster)` creates a reusable `WritableImage` for display.
6. Sidebar options panel becomes visible; channel controls built for RGB.

### 3. Editing (sliders / disable channel / palette)

1. Slider or checkbox change → `scheduleApplyEdits()` (40 ms debounce).
2. `applyEditsNow()` runs on **background thread**:
   - Reads `ChannelAdjustment[]` from UI (gain 0–1, enabled flag).
   - `ImageProcessingService.apply(raster, space, adjustments, paletteSize)`.
3. For **each pixel** (parallel):
   - Extract R, G, B from ARGB.
   - `ColorSpaceMath.fromRgb()` → components in active space.
   - Apply gain or set neutral value if channel disabled.
   - `ColorSpaceMath.toRgb()` → back to RGB.
   - Optional posterization if palette &lt; 256.
4. Result written to `WritableImage` via `session.updateDisplayPixels()`.
5. `ImageView` updates automatically (property binding).

### 4. Color picking

1. User clicks canvas or 2D map.
2. `pickPixel()` maps click coordinates to image coordinates (accounts for letterboxing).
3. `ColorValueFormatter.formatAll(r,g,b)` shows values in **all six** spaces.
4. Color swatch, 3D marker, and 2D crosshair update.

### 5. Save / reset

- **Reset:** Rebuild sliders to 100%, re-run processing from unchanged `ImageRaster`.
- **Save:** `ImageExportService` converts JavaFX `Image` → `BufferedImage` → PNG or JPEG on disk.

```mermaid
sequenceDiagram
    participant U as User
    participant MC as MainController
    participant IS as ImageSession
    participant IPS as ImageProcessingService
    participant M as ColorSpaceMath

    U->>MC: Move channel slider
    MC->>MC: Debounce 40ms
    MC->>IPS: apply(raster, HSV, adjustments, 256)
    loop Each pixel in parallel
        IPS->>M: fromRgb(r,g,b, HSV)
        IPS->>IPS: gain / disable channels
        IPS->>M: toRgb(components, HSV)
    end
    IPS-->>MC: int[] buffer
    MC->>IS: updateDisplayPixels()
    IS-->>U: Canvas refreshes
```

---

## Project tree

```
PixelLab/
├── pom.xml                          # Maven build & dependencies
├── mvnw                             # Maven wrapper script (Unix)
├── .mvn/wrapper/                    # Wrapper JAR + properties
├── .gitignore
├── README.md                        # This file
│
└── src/main/
    ├── java/com/pixellab/
    │   ├── Launcher.java
    │   ├── PixelLabApplication.java
    │   ├── i18n/I18n.java
    │   ├── model/                   # Data & session state
    │   ├── service/                 # Business logic
    │   ├── theme/AppColors.java
    │   └── ui/                      # Controllers & custom views
    │
    └── resources/
        ├── fxml/MainView.fxml       # Main window layout
        ├── css/app.css              # Visual theme
        └── i18n/
            ├── strings_en.json
            └── strings_ar.json
```

---

## File-by-file reference

### Build & tooling

#### `pom.xml`

Maven project descriptor.

| Setting | Value | Purpose |
|---------|-------|---------|
| `groupId` | `com.pixellab` | Package namespace |
| `artifactId` | `PixelLab` | Project name |
| Java | 17 (`maven.compiler.release`) | Language level |
| JavaFX | 21.0.5 | UI toolkit |
| Gson | 2.11.0 | Parse i18n JSON |
| Main class | `com.pixellab.Launcher` | Entry point for `javafx:run` |
| JVM option | `--enable-native-access=javafx.graphics` | Reduces JDK 21+ warnings for JavaFX native libs |

**Dependencies explained:**

- `javafx-controls` — Buttons, sliders, labels, etc.
- `javafx-fxml` — Load `.fxml` layouts.
- `javafx-swing` — `SwingFXUtils` to convert JavaFX `Image` → AWT for `ImageIO.write`.
- `gson` — JSON string bundles.

#### `mvnw` + `.mvn/wrapper/`

Maven Wrapper: downloads and runs Maven without a global install. Team/clones use `./mvnw compile` consistently.

#### `.gitignore`

Excludes `target/`, IDE files (`.idea/`), OS junk (`.DS_Store`). Keeps repository source-only.

---

### Entry point

#### `Launcher.java`

```java
Application.launch(PixelLabApplication.class, args);
```

**Role:** Standard Java `main` method. JavaFX requires launching through `Application`; separating `Launcher` from `PixelLabApplication` avoids module/classpath issues with Maven JavaFX plugin.

**Interview line:** *"Launcher is a thin bootstrap; all app logic lives in PixelLabApplication and below."*

---

#### `PixelLabApplication.java`

**Role:** JavaFX `Application` subclass — creates the primary window.

**What it does:**

1. `I18n.load(Locale.getDefault())` — load UI strings.
2. `FXMLLoader` loads `/fxml/MainView.fxml` from classpath.
3. Gets `MainController` from loader, passes `Stage` for file dialogs.
4. Creates `Scene` (1280×800), attaches `/css/app.css`.
5. Sets title, min size, shows window.

**Does not:** Handle user input or image logic (delegated to `MainController`).

---

### Internationalization

#### `i18n/I18n.java`

**Role:** Central lookup for all user-visible text.

**How it works:**

1. `load(Locale)` picks `strings_<language>.json` (e.g. `strings_ar.json`).
2. Falls back to English if locale file missing.
3. `get(key)` returns translation or the key itself if missing.
4. Uses Gson to parse JSON into `Map<String, String>`.

**Used by:** `MainController.bindLocalizedTexts()`, window title in `PixelLabApplication`.

#### `resources/i18n/strings_en.json` & `strings_ar.json`

Key-value JSON files. Examples:

| Key | Purpose |
|-----|---------|
| `menu.open` | Toolbar / menu |
| `sidebar.channels` | Inspector section titles |
| `status.processing` | Status bar while editing |
| `picker.hint` | Color pick instructions |

**Arabic:** When system locale is Arabic, `MainController.applyDirection()` sets RTL on root `BorderPane`. Sidebar scroll stays LTR for control readability.

---

### Model layer (`model/`)

Pure data — no UI, minimal JavaFX (except `ImageSession` uses JavaFX properties for binding).

#### `ColorSpaceType.java` (enum)

Defines the **six required color spaces** from the assignment.

| Enum | Channels | UI labels |
|------|----------|-----------|
| `RGB` | R, G, B | R, G, B |
| `CMYK` | C, M, Y, K | C, M, Y, K |
| `HSV` | H, S, V | H, S, V |
| `YUV` | Y, U, V | Y, U, V |
| `LAB` | L, a, b | L, A, B |
| `YCBCR` | Y, Cb, Cr | Y, Cb, Cr (display: YCbCr) |

**Methods:**

- `channelLabels()` — names for sliders and preview thumbnails.
- `channelCount()` — how many sliders to build.
- `displayName()` — combo box label (special case for YCbCr).

#### `ChannelAdjustment.java` (record)

```java
record ChannelAdjustment(double gain, boolean enabled)
```

**Role:** One slider row’s state passed to the processor.

- `gain` — 0.0 to 1.0 (from slider 0–100%).
- `enabled` — `false` when "Disable channel" is checked.
- `ChannelAdjustment.full()` — gain 1.0, enabled (default).

#### `ImageMetadata.java` (record)

File information for the inspector (assignment req. 8):

- `fileName`, `format` (extension), `sizeBytes`, `width`, `height`.
- `fromFile(File, w, h)` — factory from disk file.
- `sizeLabel()` — human-readable B / KB / MB.

#### `ImageRaster.java`

**Role:** **Immutable snapshot** of all pixels at load time. This is the foundation of non-destructive editing.

**Storage:** `int[] argb` — each int is `0xAARRGGBB` (Java/JavaFX ARGB order).

**Key methods:**

| Method | Purpose |
|--------|---------|
| `fromImage(Image)` | Loop `PixelReader.getArgb(x,y)` into array |
| `pixels()` | Read-only access (no copy; do not mutate) |
| `copyPixels()` | Clone when a copy is needed |
| `writePixels(PixelWriter, int[])` | Push processed buffer to display |
| `toImage(int[])` | Create new `WritableImage` (used less after optimization) |

**Why it matters:** Every edit reads from this buffer. Reset = reprocess from same data.

#### `ImageSession.java`

**Role:** **Application state** for the current image — the “single source of truth” for what’s loaded.

**Fields:**

| Field | Type | Purpose |
|-------|------|---------|
| `sourceFile` | `File` | Path for save dialog / status |
| `originalImage` | `Image` | First JavaFX image reference |
| `displayImage` | `ObjectProperty<Image>` | Bound to `ImageView` |
| `metadata` | `ImageMetadata` | Sidebar info |
| `activeColorSpace` | `ColorSpaceType` | Current editing space |
| `sourceRaster` | `ImageRaster` | Pixel snapshot |
| `displayWritable` | `WritableImage` | Reused buffer for fast updates |

**Key methods:**

- `open(file, image)` — initial load.
- `setSourceRaster(raster)` — after pixels copied; switches display to writable image.
- `updateDisplayPixels(processed)` — in-place pixel write (no new Image object).
- `hasImage()` — `sourceRaster != null`.
- `clear()` — unload everything.

**Interview line:** *"ImageSession separates UI binding from processing; the controller orchestrates services but doesn’t own pixel arrays."*

---

### Service layer (`service/`)

Business logic — testable, no FXML.

#### `ColorSpaceMath.java`

**Role:** **All color space conversion formulas.** Static utility class (no instances).

**Public API:**

- `fromRgb(int r, int g, int b, ColorSpaceType space)` → `double[]` components.
- `toRgb(double[] c, ColorSpaceType space)` → `int[]` {r,g,b}.
- `clampChannel(space, channelIndex, value)` — keeps values in valid range per space.

**Ranges used:**

| Space | Component ranges |
|-------|------------------|
| RGB | 0–255 each |
| CMYK | 0–100 each |
| HSV | H: 0–360, S/V: 0–100% |
| YUV / YCbCr | 0–255 (with standard BT.601-style coefficients) |
| LAB | L: 0–100, a/b: roughly −128–127 |

**Implementation highlights:**

- **CMYK:** K = 1 − max(R,G,B); derive C,M,Y from normalized RGB.
- **HSV:** Standard hexcone model (hue from dominant channel).
- **YUV / YCbCr:** Linear transforms used in video/JPEG contexts.
- **LAB:** RGB → linear sRGB → XYZ → LAB (CIE-style pipeline with `pivot` / `pivotLab` helpers).

**Used by:** `ImageProcessingService`, `ChannelPreviewService`, `ColorValueFormatter`, `ColorSpace2DView`, `ColorSpace3DView`.

#### `ImageProcessingService.java`

**Role:** **Core real-time filter** — applies channel edits and quantization to every pixel.

**Algorithm per pixel:**

1. Decode ARGB → R, G, B.
2. Convert to active color space.
3. For each channel: if disabled → neutral; else multiply by `gain` and clamp.
4. Convert back to RGB.
5. If `paletteColors < 256`, posterize each RGB channel.
6. Encode ARGB into output buffer.

**Optimizations:**

| Optimization | Detail |
|--------------|--------|
| **Identity fast-path** | If all gains ≈ 1.0, all enabled, palette ≥ 256 → `arraycopy` only |
| **Buffer reuse** | `workBuffer` resized only when image size changes |
| **Parallelism** | `IntStream.range(0, n).parallel().forEach(...)` |
| **No input copy** | Reads `source.pixels()` directly |

**Posterization:** `levels = cbrt(paletteColors)`; step = 256/levels; quantize each channel to nearest step center.

#### `ChannelPreviewService.java`

**Role:** Builds **grayscale thumbnail** per channel (assignment: show components separately).

For each channel index:

1. Loop all pixels in `ImageRaster`.
2. Convert pixel to active space.
3. Take one component value, map to 0–255 gray.
4. Build `WritableImage` (R=G=B=gray).

Shown in sidebar `channelPreviewsBox` as small `ImageView`s.

#### `ColorValueFormatter.java`

**Role:** When user picks a color, format values for **all** color spaces in the inspector.

Example output:

```
RGB → (120, 80, 200)
CMYK → (41, 50, 0, 22)
HSV → (260, 60%, 78%)
...
```

Uses `ColorSpaceMath.fromRgb` for each type.

#### `ImageExportService.java`

**Role:** Save current display image (assignment req. 10).

1. `SwingFXUtils.fromFXImage(image, null)` → `BufferedImage`.
2. `ImageIO.write` as PNG if `.png`, else JPEG.

**Why Swing bridge:** JavaFX `Image` is not directly written by `ImageIO`; AWT bridge is standard.

#### `ColorSpaceConverter.java` (interface)

Defines `toRgb`, `fromRgb`, `format` — **abstraction** for converters.

**Note:** Processing uses `ColorSpaceMath` directly. `DefaultColorSpaceConverter` is a **legacy stub** (RGB pass-through only) — not wired into the main pipeline. You can say it was an early design artifact; real logic is in `ColorSpaceMath`.

#### `DefaultColorSpaceConverter.java`

Placeholder implementation of `ColorSpaceConverter`. Not used by `MainController` in the current flow. Safe to mention you consolidated math into `ColorSpaceMath` for clarity.

---

### Theme

#### `theme/AppColors.java`

**Role:** Central **color palette** (Tokyo Night–inspired).

Constants: `BACKGROUND`, `SURFACE`, `ACCENT`, `TEXT_PRIMARY`, etc.

`toHex(Color)` — converts JavaFX `Color` to `#rrggbb` for inline styles or 3D scene backgrounds.

Most UI styling is in `app.css`; `AppColors` is used by custom Java views (`ColorSpace2DView`, `ColorSpace3DView`).

---

### UI layer (`ui/`)

#### `resources/fxml/MainView.fxml`

**Role:** Declarative layout — **structure only**, no logic.

**Regions (BorderPane):**

| Region | Content |
|--------|---------|
| **Top** | Header (brand, Open/Save/Reset), hidden menu bar |
| **Center** | Workspace: title bar + scrollable canvas + empty state |
| **Right** | Inspector sidebar: metadata cards, color tools, 2D/3D hosts, channels, palette |
| **Bottom** | Status bar: dot, progress spinner, message, shortcuts |

**`fx:controller`:** `com.pixellab.ui.MainController` — FXML injects `@FXML` fields.

**`fx:id`:** Links nodes to controller fields (e.g. `workspaceImageView`, `colorSpaceCombo`).

#### `resources/css/app.css`

**Role:** All visual styling — dark theme, cards, buttons, sliders, scrollbars, empty state, channel rows, status bar.

**Why CSS not only Java:** Separation of look & layout; easier to tweak theme without recompiling controller logic.

**Key classes:** `.app-header`, `.workspace-card`, `.card`, `.channel-row`, `.color-values-box`, `.tool-button-primary`, etc.

#### `MainController.java`

**Role:** **Brain of the application** — connects UI events to services and session.

**Dependencies (owned):**

```java
ImageSession session
ImageExportService exportService
ImageProcessingService processingService
ChannelPreviewService channelPreviewService
ExecutorService processor  // single background thread
PauseTransition applyDebounce  // 40ms
ColorSpace2DView / ColorSpace3DView  // created in code
```

**Lifecycle — `initialize()`:**

1. i18n, toolbar, sidebar width binding.
2. Image view fit bindings, drag-and-drop handlers.
3. Color space combo listener → rebuild channels + update 3D/2D.
4. Palette spinner listener → schedule processing.
5. Embed 2D/3D views in `StackPane` hosts.
6. Canvas click → color pick.
7. Keyboard shortcuts (Open/Save/Reset).
8. Bind `ImageView.image` to `session.displayImageProperty()`.

**Important methods:**

| Method | What it does |
|--------|----------------|
| `onOpenImage()` | `FileChooser` → `loadImageFile()` |
| `loadImageFile()` | Validate extension, create `Image`, `session.open`, show options |
| `attachMetadataWhenReady()` | Wait for image dimensions → `ImageRaster.fromImage` → first `applyEditsNow()` |
| `rebuildChannelControls()` | Dynamic sliders per `ColorSpaceType` |
| `createChannelRow()` | Slider + disable checkbox + listeners → `scheduleApplyEdits()` |
| `scheduleApplyEdits()` | Debounce rapid slider moves |
| `applyEditsNow()` | Background processing → `updateDisplayPixels` on FX thread |
| `collectAdjustments()` | Read all sliders into `ChannelAdjustment[]` |
| `showPickedColor()` | Update formatter text, swatch, 2D, 3D |
| `pickPixel()` | Map click on letterboxed `ImageView` to image coordinates |
| `updateChannelPreviews()` | Regenerate grayscale channel images |
| `onSaveImage()` / `onResetImage()` | Export or restore defaults |
| `setStatus()` | Status text + idle/busy indicator |

**Concurrency pattern:**

```java
long generation = ++applyGeneration;
processor.submit(() -> {
    int[] pixels = processingService.apply(...);
    Platform.runLater(() -> {
        if (generation != applyGeneration) return; // stale result
        session.updateDisplayPixels(pixels);
    });
});
```

Prevents out-of-order updates when user moves sliders quickly.

**Record:** `ChannelControl(int index, Slider slider, CheckBox disableBox)` — tracks UI widgets for each channel.

#### `ColorSpace2DView.java`

**Role:** **2D color map** (assignment req. 4–5) — extends JavaFX `Canvas`.

**Rendering:**

- 48×48 grid of rectangles; each cell’s color = `sampleAt(u, v)` for active space.
- **RGB:** u→R, v→G, B fixed from last pick.
- **HSV:** u→H, v→S, V from pick.
- **CMYK:** u→C, v→M, Y=K=0 slice.
- **Others:** vary first two components of current space.

**Interaction:** Click → `mapClick(x,y)` → RGB → `PickListener.onPick` → controller updates all views.

**Marker:** White/black oval at picked position in 2D space.

#### `ColorSpace3DView.java`

**Role:** **3D visualization** (assignment req. 4–5) — JavaFX 3D `SubScene`.

**Components:**

- `PerspectiveCamera` — zoom via `translateZ` on scroll (−200 to −900).
- `Group world` — rotations `rotateX`, `rotateY` on mouse drag.
- **Wireframe model** per space:
  - RGB / YUV / LAB / YCbCr → `Box` cube
  - HSV → `Cylinder`
  - CMYK → flat `Box`
- `Sphere marker` — position from normalized color components; material = picked RGB.

**Methods:**

- `setColorSpace(type)` — rebuild wireframe shape.
- `setRgb(r,g,b)` — move marker, update color.

---

## Color spaces & math

### Why convert to another space to edit?

Pixels are **stored and displayed** as RGB on screen. The assignment asks to **think** in CMYK, HSV, etc. Pipeline:

```
RGB (storage) → target space → edit components → RGB (display)
```

Example: Lowering **V** in HSV darkens the image perceptually; lowering **B** in RGB is a different operation.

### Neutral values when channel disabled

| Space | Disabled channel behavior |
|-------|---------------------------|
| RGB, YUV, YCbCr | Component → 0 |
| CMYK | C,M,Y → 0; K → 100 (black) |
| HSV | Components → 0 |
| LAB | L,a,b → 0 |

---

## Assignment requirements

| # | Requirement | Where implemented |
|---|-------------|-------------------|
| 1 | Open image (GUI + drag & drop) | `onOpenImage`, `setupDragAndDrop`, `btnOpenEmpty` |
| 2 | Six color spaces | `ColorSpaceType`, `ColorSpaceMath` |
| 3 | Separate channels + control | `ChannelPreviewService`, sliders, disable checkboxes |
| 4 | 2D/3D visualization | `ColorSpace2DView`, `ColorSpace3DView` |
| 5 | Rotate, zoom, pick, sync | 3D mouse handlers; pick + `ColorValueFormatter` |
| 6 | Real-time updates | Debounce + background `applyEditsNow` |
| 7 | Limited colors | `paletteSizeSpinner` + posterization in `ImageProcessingService` |
| 8 | Image metadata | `ImageMetadata`, sidebar card |
| 9 | Reset | `onResetImage` + reprocess from `ImageRaster` |
| 10 | Save to disk | `ImageExportService` |

---

## Interview talking points

### “Walk me through the architecture.”

> PixelLab is a JavaFX MVC-style app. FXML defines layout; `MainController` handles events. State lives in `ImageSession` and an immutable `ImageRaster`. All color math is in `ColorSpaceMath`; `ImageProcessingService` runs the per-pixel pipeline on a background thread. Custom views handle 2D canvas and 3D SubScene visualization.

### “How do you avoid freezing the UI?”

> Three things: debouncing slider events (40 ms), processing on a dedicated executor, and updating a reused `WritableImage` on the JavaFX thread only when done. We also skip full conversion when settings are identity.

### “Why keep ImageRaster if you have WritableImage?”

> Non-destructive editing. The raster is the original snapshot; every effect is recomputed from it. Reset is instant conceptually — just re-run the pipeline with default adjustments.

### “How does color picking work on a scaled image?”

> `pickPixel` computes letterboxing: the image preserves aspect ratio inside the `ImageView`, so we subtract offsets and divide by scale before reading `PixelReader.getColor(x,y)`.

### “What would you improve?”

> Median-cut or k-means for true palette quantization; use `ColorSpaceConverter` interface consistently or remove stub; add unit tests for `ColorSpaceMath`; optional GPU/OpenCV for very large images; persist last-used folder in preferences.

### “Challenges you faced?”

> Coordinating background loading of JavaFX `Image` before raster dimensions exist; keeping 2D/3D views in sync with picks; parallel stream safety writing to distinct `out[i]` indices; RTL layout for Arabic without breaking sidebar controls.

---

## Troubleshooting

| Problem | Cause | Fix |
|---------|-------|-----|
| Blank image after open | Background load not finished | Wait; raster created in `attachMetadataWhenReady` |
| Slow on 4K images | O(width×height) per edit | Expected; parallel helps but still heavy |
| Save empty file | No image loaded | Open image first |
| JavaFX native warnings | JDK 21+ stricter access | `--enable-native-access` in pom (already set) |

---

## License & context

Educational project — Multimedia Systems practical (PixelLab).  
**Author:** MahmoudDe — [pixel-lab](https://github.com/MahmoudDe/pixel-lab)

---

*Last updated for interview preparation — covers all source files in `src/main/java` and `src/main/resources`.*
