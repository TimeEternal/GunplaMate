# GunplaMate Design System (MASTER)

**System Style:** Minimalism & Swiss Precision Utility (Light) + OLED Cutting-Mat Night Mode (Dark)
**Target Platforms:** HarmonyOS 7.0+ (API 26+, Native ArkTS `@ComponentV2`) & Android 8.0+ (API 26+, Kotlin + Jetpack Compose Material 3) — Phone Portrait & Desktop Stand Ergonomics
**Design Density:** 6 / 10 (Standard Precision Workbench)

## 1. Visual Identity & Color Tokens (WCAG ≥ 4.5:1 Verified)

Token definitions maintain 1:1 semantic parity between `entry/src/main/ets/theme/GunplaTheme.ets` (HarmonyOS) and `android/app/src/main/java/com/gunpla/mate/theme/GunplaTheme.kt` (Android).

| Semantic Token | Light (Precision Workbench) | Dark (OLED Cutting Mat) | Usage |
| --- | --- | --- | --- |
| `bg` | `#F8FAFC` | `#090D12` | Page canvas |
| `card` | `#FFFFFF` | `#121821` | Primary surface cards & sheets |
| `elevated` | `#FFFFFF` | `#1A2230` | Elevated chips, popovers, modal dock |
| `surfaceSubtle` | `#F1F3F5` | `#161E29` | Skeletons, segmented track, image mat |
| `textPrimary` | `#0F172A` | `#F8FAFC` | Headings, part codes, primary values |
| `textSecondary` | `#475569` | `#94A3B8` | Metadata, section counts, captions |
| `textMuted` | `#64748B` | `#64748B` | Hints, disabled text, placeholders |
| `border` | `#E4E7EB` | `#263244` | Hairline 1vp / 1dp structural dividers |
| `navy` | `#1E3A5F` | `#1E3A5F` | Resume hero card, high-authority surface |
| `accent` | `#DC2626` | `#DC2626` | Primary CTA fill (`#FFFFFF` ink = 4.83:1+) |
| `accentHighlight` | `#DC2626` | `#EF4444` | Focused runner red-box overlay & active text |
| `accentSoft` | `#FEF2F2` | `#35181B` | Soft active badge / step indicator fill |
| `emerald` | `#047857` | `#10B981` | Completed fill / check button |
| `emeraldText` | `#047857` | `#34D399` | Completed text & icon ink (high contrast) |
| `emeraldSoft` | `#ECFDF5` | `#0F2922` | Cut badge / runner-done banner fill |
| `amber` | `#B45309` | `#FCD34D` | Duplicate-part (`×2+`) warning text |
| `amberStroke` | `#F59E0B` | `#F59E0B` | Sibling part overlay box on same runner |
| `amberSoft` | `#FEF3C7` | `#2E220D` | Quantity warning pill background |
| `steel` | `#1D4ED8` | `#60A5FA` | Grade / runner info tag ink |
| `steelSoft` | `#EFF6FF` | `#16253E` | Grade / mode info pill background |

## 2. Spacing, Radius, Typography & Motion Tokens

- **Spacing Scale (`vp` / `dp`)**: `xs: 4`, `sm: 8`, `md: 12`, `lg: 16`, `xl: 20`, `xxl: 24`. Minimum gap between adjacent touch targets is `8vp` / `8dp`.
- **Radius Scale (`vp` / `dp`)**: `sm: 8`, `md: 12`, `lg: 16`, `xl: 20`, `pill: 999`.
- **Typography Scale (`fp` / `sp`)**:
  - `hero`: `24` (Bold 700, page brand)
  - `title`: `20` (Bold 700, kit detail / sheet heading)
  - `section`: `16` (SemiBold 600, section headings)
  - `partCode`: `17` (Bold 700, tabular figures `'tnum' 1` / `"tnum"`)
  - `body`: `15` (Regular/Medium, comfortable reading)
  - `label`: `13` (Medium 500, pills/buttons)
  - `caption`: `12` (Regular/Medium, metadata — never below `12fp` / `12sp`)
- **Motion Tokens (`ms`)**: `fast: 140` (press feedback / state switch), `normal: 220` (card / chip / zoom-reset transition), `focusZoom: 280` (runner red-box auto-center zoom).

## 3. Touch, Ergonomics, Accessibility & Zero-CLS Rules

1. **No Emoji as Structural Icons**: Every UI control uses crisp 24×24 monochrome Phosphor-style SVG icons (`entry/src/main/resources/base/media/ic_*.svg`) on HarmonyOS and rounded Material vector icons (`Icons.Rounded.*`) on Android.
2. **Minimum Touch Target**: All tappable buttons, check circles, close buttons, and toolbar toggles are `≥ 44×44vp` / `44×44dp` (primary dock CTA `48vp` / `48dp` tall).
3. **One-Handed Mirroring**: `isLeftHanded` (`AppState.instance.isLeftHanded` on HarmonyOS / `AppSettings.isLeftHanded` on Android) flips `PartCard` check/locate placement and `BuildWorkbenchPage` / `BuildWorkbenchScreen` bottom thumb dock order seamlessly.
4. **Color Is Never Alone**: Every status state combines color + vector icon / stroke geometry + text or tabular numeric label (`已剪`, `×2 多件`, `定位`, `全部剪完`).
5. **Accessibility Labels**: Every icon-only control declares `.accessibilityText('...')` on HarmonyOS and `Modifier.semantics { contentDescription = "..." }` on Android.
6. **Zero-CLS Media & Skeletons**: Every cover image, part close-up, and skeleton block reserves fixed dimensions or `aspectRatio`.
7. **Tabular Numerals**: Apply `.fontFeature("'tnum' 1")` (ArkUI) / `fontFeatureSettings = "tnum"` (Compose) to timers, step counts, page numbers, part ratios, and runner codes.
8. **Gesture Safety**: Pinch/pan gestures live exclusively inside zoomable image canvases; no full-screen horizontal swipe intercepts system edge-back gestures.
9. **Single Primary CTA**: Each page and bottom sheet highlights exactly one primary action in `#DC2626`.

## 4. Deuteranopia (Red-Green Color Weakness) Dual-Channel Visual Language

Dense multi-color Gunpla runner photos frequently place red, orange, green, and dark gray plastic sprues directly behind part bounding boxes. Relying on red (`#DC2626` / `#EF4444`), amber (`#F59E0B`), and emerald (`#047857` / `#10B981`) hue differences alone creates ambiguity for builders with **Deuteranopia (red-green color weakness)**. GunplaMate enforces a redundant **Color + Geometry / Stroke Pattern + Iconography + Tabular Count** visual language across both `RunnerLocatorSheet` and workbench status chips.

### 4.1 Runner Locator Overlay & Legend Channels (`RunnerLocatorSheet.kt` & `RunnerLocatorSheet.ets`)

| Overlay State | Fill & Stroke Color | Structural / Geometric Channel | Badge & Icon Channel |
| --- | --- | --- | --- |
| **Focused Part (`当前零件`)** | `accentHighlight` (`#DC2626` / `#EF4444`) + `20%` red tint | Solid `2.6dp` / `2.6vp` frame; on Android `Canvas`, reinforced by a **high-contrast outer halo** (`#CC0F172A` light / `#E6FFFFFF` dark, `4.6dp`) and **4 L-corner reticle brackets** (`StrokeCap.Round`, `1.35×` stroke weight) | Floating single-line pill with **crosshair icon** (`Icons.Rounded.MyLocation` / `ic_crosshair.svg`) + tabular part code (`A-17`) |
| **Uncut Sibling (`同板件待剪`)** | `amberStroke` (`#F59E0B`) + `18%` amber tint | **Dashed outline** (`PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)` on Android / `BorderStyle.Dashed` on HarmonyOS, `2.0dp` / `2.0vp`) — unambiguously distinct from solid focused or cut borders | Floating `#B45309` code pill in step/section subset mode; text collapsed in full-runner overview (`showAllOnRunner`) to avoid occlusion |
| **Cut Part (`已剪`)** | `emerald` (`#047857` / `#10B981`) + `14%` emerald tint | Solid `1.8dp` / `1.8vp` frame | Checkmark (`Icons.Rounded.Check` / `ic_check.svg`) + code pill in subset mode; **corner checkmark badge** (`13dp` rounded-square emerald check pill on Android `Canvas` / compact `ic_check` badge on HarmonyOS) when `showAllOnRunner` collapses sibling text labels |

- **Shape-Coded Canvas Legend**: The top-left legend pill (`#D9090D12` / `rgba(9, 13, 18, 0.78)`) never uses plain colored dots. Each entry renders a miniature icon/shape specimen matching the canvas geometry:
  1. `当前零件`: Reticle crosshair square (`LegendCueKind.FOCUSED_RETICLE` / `ic_crosshair.svg` with white border).
  2. `同板件待剪`: Dashed amber outline square (`LegendCueKind.DASHED_OUTLINE` / `BorderStyle.Dashed`).
  3. `已剪`: Solid emerald square with white checkmark (`LegendCueKind.CUT_CHECK` / `ic_check.svg`).

### 4.2 Workbench, Runner & Section Icon + Count Pills

Across `BuildWorkbenchScreen.kt`, `BuildWorkbenchPage.ets`, `RunnerLocatorSheet.kt`, and `RunnerLocatorSheet.ets`, completion state is always communicated by pairing semantic fill shifts with explicit icons and tabular ratios:

- **Workbench Parts Count Pill (`本步零件` / `本部位零件`)**: Displays tabular `cut / total` (`'tnum'`) in `accentSoft` while in progress, and prepends a `12dp` / `12vp` checkmark (`Icons.Rounded.Check` / `ic_check.svg`) in `emeraldSoft` + `emeraldText` as soon as `KitStructureResolver.allPartsCut(...)` becomes `true`.
- **Runner Shortcut Chips (`板件 A · 3件`)**: Display a crosshair icon (`Icons.Rounded.MyLocation` / `ic_crosshair.svg`) on `steelSoft` while `uncutCount > 0`, automatically switching to a checkmark icon (`Icons.Rounded.Check` / `ic_check.svg`) on `emeraldSoft` when `uncutCount == 0`.
- **Section Chips (`头部 3/3`) & Bottom Dock Part Chips**: Prepend a `12dp` / `12vp` checkmark icon alongside the tabular `cut/total` ratio or part code (`A-17`) whenever a section or individual part is completed.

## 5. Interactive Viewport Geometry (`ViewportGeometry`) & GPU Canvas Architecture

Both platforms share a deterministic coordinate projection, pan-clamping, focus-zoom, and hit-testing model implemented in `android/app/src/main/java/com/gunpla/mate/utils/ViewportGeometry.kt` and `entry/src/main/ets/utils/ViewportGeometry.ets`.

```mermaid
flowchart LR
    Norm["Normalized Region [0..1]"] --> Fit["computeFitRect (Aspect-Fit Box)"]
    Fit --> Proj["projectNormalizedRect (Min Box Clamp)"]
    Fit --> Focus["computeFocusTransform + clampPan"]
    Proj --> GPU["Single Canvas + GPU graphicsLayer"]
    Focus --> GPU
    Tap["Viewport Tap (tapX, tapY)"] --> Inv["viewportToContentPoint (Inverse Transform)"]
    Inv --> Hit["hitTestOverlay (Area + Slop Ranking)"]
    Hit --> Focus
```

### 5.1 Declarative `ZoomSpec` Presets

| Parameter | `ZoomSpec.RUNNER` / `RUNNER_ZOOM_SPEC` | `ZoomSpec.MANUAL` / `MANUAL_ZOOM_SPEC` | Purpose |
| --- | --- | --- | --- |
| `minScale` / `maxScale` | `1.0×` – `4.5×` | `1.0×` – `4.0×` | Pinch-zoom bounds (`clampScale`) |
| `focusScale` | `2.25×` | `2.2×` | Auto-focus target magnification (`computeFocusTransform`) |
| `doubleTapResetThreshold` | `1.2×` | `1.2×` | Double-tap toggles between `focusScale` and `1.0×` reset |
| `headerResetThreshold` | `1.15×` | `1.06×` | Threshold for header `全图`/`聚焦` toggle & floating `复位` pill |
| `activePanScaleThreshold` | `1.02×` | `1.02×` | Locks pan to `(0, 0)` at rest scale to prevent accidental drift |
| `panOverscrollPx` / `Vp` | `120px` (Android) / `48vp` (OHOS) | `80px` (Android) / `40vp` (OHOS) | Edge overscroll allowance so corner parts can center cleanly |
| `minBoxSizePx` / `Vp` | `28px` (Android) / `18vp` (OHOS) | `16px` (Android) / `8vp` (OHOS) | Minimum projected bounding box dimension for tiny parts |
| `strokeScaleDamping` / `badgeScaleDamping` | `0.60` / `0.65` | `0.60` / `0.65` (OHOS) | Inverse damping factors keeping strokes & badges crisp under zoom |

### 5.2 Coordinate Projection, Clamping & Inverse-Transform Hit-Testing

1. **Aspect-Fit Projection (`computeFitRect` & `projectNormalizedRect`)**: Computes the exact letterboxed or pillarboxed image rectangle inside `(viewportW, viewportH)` from `(naturalW, naturalH)`, then maps normalized `[0, 1]` part coordinates into unscaled fit-space while enforcing `minBoxSizePx` / `minBoxSizeVp`.
2. **Overscroll-Aware Pan Clamping (`clampPan` / `clampPanOffset`)**: Locks translation to `(0, 0)` whenever `scale <= activePanScaleThreshold` (`1.02×`); above threshold, bounds `panX` and `panY` to `±max(0, (fitSize * scale - viewportSize) * 0.5 + panOverscroll)`.
3. **Auto-Center Focus (`computeFocusTransform`)**: Computes the target region's center in fit-space, solves center-pivoted translation `(viewportCenter - targetCenter) * focusScale`, and clamps via `clampPan` / `clampPanOffset` for smooth `280ms` (`MotionTokens.focusZoom`) transitions.
4. **Mathematical Inverse-Transform Hit-Testing (`viewportToContentPoint` & `hitTestOverlay` in `ViewportGeometry.kt`)**:
   - Analytically inverts the center-pivoted scale + pan transform: `contentPt = halfViewport + (tap - halfViewport - pan) / scale`.
   - Expands candidate `OverlayBounds` by scale-adjusted touch slop (`8dp / scale`) and scores hits by bounding-box area (applying an `area * 0.85f` preference multiplier to `isFocused`), allowing builders to tap small nested sibling boxes inside larger regions without instantiating per-part Compose `clickable` nodes.

### 5.3 Single-Layer Canvas & Zero-Recomposition Gesture Pipeline

- **Android Compose (`RunnerLocatorSheet.kt`, `ZoomableManualView.kt`)**:
  - `Animatable` scale and pan values are read exclusively inside `Modifier.graphicsLayer` and `Canvas` draw scopes; UI chrome subscribes only to boolean threshold crossings via `derivedStateOf { scaleAnim.value > zoomSpec.headerResetThreshold }`, achieving **zero Compose recompositions** across intermediate pinch-zoom and pan frames.
  - All part overlays (two-pass z-ordered so the focused reticle always renders above sibling and cut frames) draw on **one hardware-accelerated `Canvas`** with damped stroke scaling (`1 / max(1f, scale * strokeScaleDamping)`), while single-line floating badges counter-scale in the GPU draw phase (`1 / max(1f, scale * badgeScaleDamping)`).
- **HarmonyOS ArkUI (`RunnerLocatorSheet.ets`, `ZoomableManualView.ets`)**:
  - Applies deterministic outer `.translate({ x: panX, y: panY })` wrapping an inner center-pivoted `.scale({ x: zoomScale, y: zoomScale, centerX: '50%', centerY: '50%' })`.
  - Memoizes projected `OverlayRect[]` behind a composite state key (`cachedOverlayKey`) and binds stable `ForEach` identifiers (`box_${regionKey}_${isFocused}_${isCut}`) so pinch-zoom updates never allocate arrays or tear down ArkUI nodes.
