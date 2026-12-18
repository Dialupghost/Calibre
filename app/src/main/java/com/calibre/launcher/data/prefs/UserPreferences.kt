package com.calibre.launcher.data.prefs

enum class Handedness { RIGHT, LEFT }

enum class DialLayout {
    PRECISION_BEZEL,
    DUAL_RING_CHRONOMETER,
    ROTARY_ROLODEX
}

enum class ChromeDensity {
    AIR,
    PRECISION,
    INSTRUMENT
}

enum class ColorMode {
    MONOCHROME_ACCENT,
    PER_CATEGORY,
    ARC_GRADIENT_POSITION,
    ARC_GRADIENT_LIST
}

enum class BackgroundSurface {
    SOLID_CANVAS,
    GRID,
    DOT_MATRIX,
    RADIAL_RINGS,
    DIAGONAL_LINES,
    SYSTEM_WALLPAPER
}

enum class FlapAnimationStyle {
    SPLIT_FLAP_3D,
    ODOMETER_ROLL,
    INSTANT_SNAP
}

enum class HapticLevel {
    OFF,
    SUBTLE,
    CRISP
}

enum class ClockFormat {
    H24_SECONDS,
    H24,
    H12,
    H12_SECONDS
}

enum class HeaderStyle {
    TELEMETRY,
    MINIMAL,
    EDITORIAL,
    CENTERED,
    RIGHT_ALIGNED,
    COMPACT_PILL
}

enum class ScrollFeel(val dampingPerSec: Float, val snapStiffness: Float) {
    PRECISION_DETENT(5.0f, 28f),
    SILKY_FLYWHEEL(1.1f, 10f),
    HEAVY_MECHANICAL(12.0f, 18f),
    MAGNETIC_SNAP(6.5f, 65f)
}

enum class TextCaseMode {
    UPPERCASE,
    LOWERCASE,
    TITLE,
    AS_IS
}

data class TypographySlotConfig(
    val fontId: String,
    val sizeSp: Float,
    val weight: Int,
    val letterSpacingEm: Float,
    val textCase: TextCaseMode
)

enum class DockStyle {
    PILL_BAR,
    HAIRLINE,
    BRACKET_BAR,
    FLOATING_DOT
}

data class UserPreferences(
    val activeThemeId: String = "red_gospel",
    val colorMode: ColorMode = ColorMode.MONOCHROME_ACCENT,
    val backgroundSurface: BackgroundSurface = BackgroundSurface.SOLID_CANVAS,
    val wallpaperScrimAlpha: Float = 0.55f,
    val wallpaperBlurRadius: Float = 0f,
    val handedness: Handedness = Handedness.RIGHT,
    val activeLayout: DialLayout = DialLayout.PRECISION_BEZEL,
    val chromeDensity: ChromeDensity = ChromeDensity.PRECISION,
    val stealthIdle: Boolean = false,
    val autoLaunchSingleSearchMatch: Boolean = false,
    val flapAnimationStyle: FlapAnimationStyle = FlapAnimationStyle.SPLIT_FLAP_3D,
    val hapticLevel: HapticLevel = HapticLevel.SUBTLE,
    val synthClickAudioEnabled: Boolean = false, // OFF by default per spec
    val showWorkProfile: Boolean = true,
    val clockFormat: ClockFormat = ClockFormat.H24_SECONDS,
    val headerStyle: HeaderStyle = HeaderStyle.TELEMETRY,
    val scrollFeel: ScrollFeel = ScrollFeel.PRECISION_DETENT,
    val dockStyle: DockStyle = DockStyle.PILL_BAR,
    val confirmAppLaunch: Boolean = true,
    val showNotificationPips: Boolean = true,
    val showBattery: Boolean = true,
    val onboardingCompleted: Boolean = false,
    // 4 Global Typography Slots (completely independent from Color Themes)
    val headerSlot: TypographySlotConfig = TypographySlotConfig(
        fontId = "studio_mono",
        sizeSp = 11f,
        weight = 500,
        letterSpacingEm = 0.12f,
        textCase = TextCaseMode.UPPERCASE
    ),
    val activeDialSlot: TypographySlotConfig = TypographySlotConfig(
        fontId = "studio_sans_display",
        sizeSp = 24f,
        weight = 700,
        letterSpacingEm = 0.04f,
        textCase = TextCaseMode.UPPERCASE
    ),
    val restingDialSlot: TypographySlotConfig = TypographySlotConfig(
        fontId = "studio_sans",
        sizeSp = 16f,
        weight = 400,
        letterSpacingEm = 0.02f,
        textCase = TextCaseMode.LOWERCASE
    ),
    val folderRowSlot: TypographySlotConfig = TypographySlotConfig(
        fontId = "studio_mono",
        sizeSp = 15f,
        weight = 500,
        letterSpacingEm = 0.06f,
        textCase = TextCaseMode.UPPERCASE
    )
)
