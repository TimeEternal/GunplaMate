# GunplaMate Design System (MASTER)

**System Style:** Minimalism & Swiss Precision Utility (Light) + OLED Cutting-Mat Night Mode (Dark)
**Target Platform:** HarmonyOS 7 (API 26+) Native ArkTS (`@ComponentV2`) — Phone Portrait & Desktop Stand Ergonomics
**Design Density:** 6 / 10 (Standard Precision Workbench)

## 1. Visual Identity & Color Tokens (WCAG ≥ 4.5:1 Verified)

| Semantic Token | Light (Precision Workbench) | Dark (OLED Cutting Mat) | Usage |
| --- | --- | --- | --- |
| `bg` | `#F8FAFC` | `#090D12` | Page canvas |
| `card` | `#FFFFFF` | `#121821` | Primary surface cards & sheets |
| `elevated` | `#FFFFFF` | `#1A2230` | Elevated chips, popovers, modal dock |
| `surfaceSubtle` | `#F1F3F5` | `#161E29` | Skeletons, segmented track, image mat |
| `textPrimary` | `#0F172A` | `#F8FAFC` | Headings, part codes, primary values |
| `textSecondary` | `#475569` | `#94A3B8` | Metadata, section counts, captions |
| `textMuted` | `#64748B` | `#64748B` | Hints, disabled text, placeholders |
| `border` | `#E4E7EB` | `#263244` | Hairline 1vp structural dividers |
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

- **Spacing Scale (`vp`)**: `xs: 4`, `sm: 8`, `md: 12`, `lg: 16`, `xl: 20`, `xxl: 24`. Minimum gap between adjacent touch targets is `8vp`.
- **Radius Scale (`vp`)**: `sm: 8`, `md: 12`, `lg: 16`, `xl: 20`, `pill: 999`.
- **Typography Scale (`fp`)**:
  - `hero`: `24` (Bold 700, page brand)
  - `title`: `20` (Bold 700, kit detail / sheet heading)
  - `section`: `16` (SemiBold 600, section headings)
  - `partCode`: `17` (Bold 700, tabular figures `'tnum' 1`)
  - `body`: `15` (Regular/Medium, comfortable reading)
  - `label`: `13` (Medium 500, pills/buttons)
  - `caption`: `12` (Regular/Medium, metadata — never below `12fp`)
- **Motion Tokens (`ms`)**: `fast: 140` (press feedback / state switch), `normal: 220` (card / chip transition), `focusZoom: 280` (runner red-box auto-center zoom).

## 3. Touch, Ergonomics, Accessibility & Zero-CLS Rules

1. **No Emoji as Structural Icons**: Every UI control uses crisp 24×24 monochrome Phosphor-style SVG icons (`entry/src/main/resources/base/media/ic_*.svg`).
2. **Minimum Touch Target**: All tappable buttons, check circles, close buttons, and toolbar toggles are `≥ 44×44vp` (primary dock CTA `48vp` tall).
3. **One-Handed Mirroring**: `AppState.instance.isLeftHanded` flips `PartCard` check/locate placement and `BuildWorkbenchPage` bottom thumb dock order seamlessly.
4. **Color Is Never Alone**: Every status state combines color + SVG icon + text label (`已剪`, `×2 多件`, `定位`, `全部剪完`).
5. **Accessibility Labels**: Every icon-only control declares `.accessibilityText('...')`.
6. **Zero-CLS Media & Skeletons**: Every cover image, part close-up, and skeleton block reserves fixed dimensions or `aspectRatio`.
7. **Tabular Numerals**: Apply `.fontFeature("'tnum' 1")` to timers, step counts, page numbers, part ratios, and runner codes.
8. **Gesture Safety**: Pinch/pan gestures live exclusively inside zoomable image canvases; no full-screen horizontal swipe intercepts HarmonyOS edge-back.
9. **Single Primary CTA**: Each page and bottom sheet highlights exactly one primary action in `#DC2626`.
