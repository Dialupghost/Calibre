# Calibre Launcher

A free, **100% offline**, minimalist, typography-first mechanical Android launcher (`com.calibre.launcher`, Android 10+ / `minSdk = 29`, portrait phones).

## Architecture & Features

- **100% Offline Privacy**: `android.permission.INTERNET` is never declared. Zero ads, zero analytics, zero cloud sync.
- **Unidirectional MVI + Manual `AppContainer` DI**: Layered single-module structure (`presentation/`, `domain/`, `platform/`, `data/`) with Room SQLite + Jetpack DataStore.
- **1 Shared Rotary Core + 3 Pluggable Renderers**:
  - **Precision Bezel** — Inline expanding thumb arc with Machined Cylinder motif (`○ ○ ● ○ ○` chamber dots, lock-notch reticle, tabular index numbers).
  - **Dual-Ring Chronometer** — Outer thumb-arc + live inner split-flap tray (+ Stealth Idle toggle & 1-stroke hold-and-slide inward folder launch).
  - **Rotary Rolodex** — Perspective 3D split-flap drum (`graphicsLayer { rotationX }`) that cracks open on folders.
- **Independent Chrome Density**: `Air`, `Precision` (default), `Instrument`.
- **Secret Sticky Handedness Flip**: Horizontal swipe-and-hold (~300ms) in the safe bottom strip above `navigationBarsPadding()` with tick-charge indicator.
- **Theme & Typography Studio**:
  - Strictly **colors-only** theme switching across all **23 locked themes** (Collections A–F, including **Borrowed Light** via `WallpaperColors` / Material You).
  - Color modes: Monochrome + Focus Accent, Per-Category, Arc Gradient Wave (position- or list-anchored).
  - Contrast-checked random palette generator (`>= 7.0:1`) + **Phrasal Toskovat Name Generator** + unlimited local saved custom themes.
  - 4 independent global typography slots + per-item style overrides + SAF `.ttf`/`.otf` local font import.
- **Dial Mode Morph & Utilities**:
  - `ALL` toggle morphs into an A–Z list with docked instant local search (prefix + fuzzy alias matching, optional auto-launch on single match).
  - Long-press action sheet (Pin/Unpin, Alias, Folder assignment, Hide, Per-item color override, native App Shortcuts, App Info, Uninstall).
  - Dedicated Dial & Folder Organizer, 3 split-flap text transitions, velocity-throttled haptic engine, opt-in procedural PCM click audio (OFF by default), opt-in offline `NotificationListenerService` (`[2]` & `PLAYING`), and 4-step guided onboarding with `RoleManager`.

## CI / APK Build

Push to any branch or trigger **Android Build** in GitHub Actions (`.github/workflows/android-build.yml`) to run unit tests and download `calibre-debug-apk`.
