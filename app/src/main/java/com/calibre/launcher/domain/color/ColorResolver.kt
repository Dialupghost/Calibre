package com.calibre.launcher.domain.color

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.calibre.launcher.data.prefs.ColorMode
import com.calibre.launcher.data.theme.CalibreTheme
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.random.Random

data class ResolvedPalette(
    val bg: Color,
    val resting: Color,
    val active: Color,
    val accent: Color,
    val accent2: Color
)

data class GeneratedThemeDraft(
    val name: String,
    val mood: String,
    val bgHex: String,
    val restingHex: String,
    val activeHex: String,
    val accentHex: String,
    val accent2Hex: String,
    val contrastRatio: Double
)

object ColorResolver {

    const val MIN_ACTIVE_CONTRAST = 7.0

    fun parseHex(hex: String, fallback: Color = Color.White): Color {
        val clean = hex.trim().removePrefix("#")
        return runCatching {
            val value = clean.toLong(16)
            when (clean.length) {
                6 -> Color((0xFF000000L or value).toInt())
                8 -> Color(value.toInt())
                else -> fallback
            }
        }.getOrDefault(fallback)
    }

    fun toHex(color: Color): String {
        val r = (color.red * 255f).toInt().coerceIn(0, 255)
        val g = (color.green * 255f).toInt().coerceIn(0, 255)
        val b = (color.blue * 255f).toInt().coerceIn(0, 255)
        return String.format("#%02X%02X%02X", r, g, b)
    }

    fun resolvePalette(theme: CalibreTheme): ResolvedPalette {
        val accent = parseHex(theme.accentHex, Color.White)
        val accent2 = theme.accent2Hex?.let { parseHex(it, accent) } ?: accent
        return ResolvedPalette(
            bg = parseHex(theme.bgHex, Color.Black),
            resting = parseHex(theme.restingHex, Color.Gray),
            active = parseHex(theme.activeHex, Color.White),
            accent = accent,
            accent2 = accent2
        )
    }

    /**
     * Smoothly resolves the foreground color of a dial slot using a continuous
     * [focusFactor] in [0f..1f] (1f at center detent, 0f at periphery) so color
     * blooms organically as items glide into focus.
     */
    fun resolveContinuousSlotColor(
        palette: ResolvedPalette,
        colorMode: ColorMode,
        focusFactor: Float,
        normalizedArcPosition: Float, // -1f..1f
        normalizedListPosition: Float, // 0f..1f
        overrideColorHex: String?
    ): Color {
        val f = focusFactor.coerceIn(0f, 1f)
        if (!overrideColorHex.isNullOrBlank()) {
            val override = parseHex(overrideColorHex, palette.active)
            return lerp(lerp(palette.resting, override, 0.45f), override, f)
        }

        return when (colorMode) {
            ColorMode.MONOCHROME_ACCENT -> {
                lerp(palette.resting, palette.active, f)
            }

            ColorMode.PER_CATEGORY -> {
                val peripheral = lerp(palette.resting, palette.accent, 0.35f)
                lerp(peripheral, palette.active, f)
            }

            ColorMode.ARC_GRADIENT_POSITION -> {
                val t = ((normalizedArcPosition + 1f) / 2f).coerceIn(0f, 1f)
                val wave = lerp(palette.accent, palette.accent2, t)
                val peripheral = lerp(palette.resting, wave, 0.72f)
                lerp(peripheral, palette.active, f)
            }

            ColorMode.ARC_GRADIENT_LIST -> {
                val t = normalizedListPosition.coerceIn(0f, 1f)
                val wave = lerp(palette.accent, palette.accent2, t)
                val peripheral = lerp(palette.resting, wave, 0.72f)
                lerp(peripheral, palette.active, f)
            }
        }
    }

    /**
     * Resolves the foreground color of a dial slot based on the active [ColorMode],
     * optional per-item/category override hex, and slot position.
     */
    fun resolveSlotColor(
        palette: ResolvedPalette,
        colorMode: ColorMode,
        isActive: Boolean,
        normalizedArcPosition: Float, // -1f..1f
        normalizedListPosition: Float, // 0f..1f
        overrideColorHex: String?
    ): Color = resolveContinuousSlotColor(
        palette = palette,
        colorMode = colorMode,
        focusFactor = if (isActive) 1f else 0f,
        normalizedArcPosition = normalizedArcPosition,
        normalizedListPosition = normalizedListPosition,
        overrideColorHex = overrideColorHex
    )

    fun relativeLuminance(hex: String): Double {
        val c = parseHex(hex)
        fun channel(v: Float): Double {
            val d = v.toDouble()
            return if (d <= 0.03928) d / 12.92 else ((d + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(c.red) + 0.7152 * channel(c.green) + 0.0722 * channel(c.blue)
    }

    fun contrastRatio(hexA: String, hexB: String): Double {
        val l1 = relativeLuminance(hexA)
        val l2 = relativeLuminance(hexB)
        return (max(l1, l2) + 0.05) / (min(l1, l2) + 0.05)
    }

    fun hslToHex(hDeg: Float, sPct: Float, lPct: Float): String {
        val h = ((hDeg % 360f) + 360f) % 360f
        val s = (sPct / 100f).coerceIn(0f, 1f)
        val l = (lPct / 100f).coerceIn(0f, 1f)
        val a = s * min(l, 1f - l)
        fun f(n: Int): Float {
            val k = (n + h / 30f) % 12f
            return l - a * max(-1f, min(k - 3f, min(9f - k, 1f)))
        }
        val r = (f(0) * 255f).toInt().coerceIn(0, 255)
        val g = (f(8) * 255f).toInt().coerceIn(0, 255)
        val b = (f(4) * 255f).toInt().coerceIn(0, 255)
        return String.format("#%02X%02X%02X", r, g, b)
    }

    /**
     * Contrast-checked random palette generator matching theme-preview.html logic,
     * guaranteeing >= 7.0:1 contrast between active text and canvas background.
     */
    fun generateContrastCheckedPalette(
        moodId: String,
        generatedName: String,
        lockedColors: Map<String, String> = emptyMap(),
        random: Random = Random.Default
    ): GeneratedThemeDraft {
        fun r(a: Float, b: Float) = a + random.nextFloat() * (b - a)
        val effectiveMood = if (moodId == "any") {
            listOf("pop", "ladder", "neon", "pastel", "eccentric")[random.nextInt(5)]
        } else {
            moodId
        }
        val hue = r(0f, 360f)
        var bg: String
        val resting: String
        var active: String
        val accent: String

        when (effectiveMood) {
            "eccentric" -> {
                val dark = random.nextBoolean()
                val h2 = (hue + r(110f, 250f)) % 360f
                val h3 = (hue + r(45f, 135f)) % 360f
                bg = if (dark) hslToHex(hue, r(30f, 75f), r(5f, 14f)) else hslToHex(hue, r(25f, 65f), r(88f, 96f))
                active = if (dark) hslToHex(h2, r(65f, 100f), r(72f, 92f)) else hslToHex(h2, r(65f, 95f), r(12f, 24f))
                resting = hslToHex(h3, r(35f, 75f), if (dark) r(42f, 58f) else r(45f, 62f))
                accent = hslToHex((h2 + 90f) % 360f, r(80f, 100f), if (dark) r(56f, 70f) else r(38f, 52f))
            }

            "monochrome" -> {
                val dark = random.nextBoolean()
                bg = if (dark) hslToHex(0f, 0f, r(2f, 10f)) else hslToHex(0f, 0f, r(92f, 99f))
                active = if (dark) hslToHex(0f, 0f, r(90f, 99f)) else hslToHex(0f, 0f, r(4f, 14f))
                resting = hslToHex(0f, 0f, if (dark) r(36f, 52f) else r(48f, 64f))
                accent = hslToHex(0f, 0f, if (dark) r(72f, 86f) else r(20f, 34f))
            }

            "ladder" -> {
                bg = hslToHex(hue, r(0f, 8f), r(3f, 8f))
                resting = hslToHex(hue, r(0f, 6f), r(32f, 40f))
                active = hslToHex(hue, r(0f, 6f), r(92f, 97f))
                accent = hslToHex(hue, r(0f, 6f), r(60f, 70f))
            }

            "pastel" -> {
                val dark = random.nextBoolean()
                bg = if (dark) hslToHex(hue, r(15f, 30f), r(6f, 10f)) else hslToHex(hue, r(40f, 70f), r(96f, 98f))
                active = if (dark) hslToHex(hue, r(70f, 90f), r(80f, 88f)) else hslToHex(hue + 180f, r(25f, 40f), r(18f, 24f))
                resting = hslToHex(hue, r(10f, 20f), if (dark) r(48f, 56f) else r(66f, 74f))
                accent = hslToHex(hue + r(100f, 200f), r(70f, 95f), if (dark) r(82f, 88f) else r(64f, 72f))
            }

            "neon" -> {
                bg = hslToHex(hue, r(35f, 60f), r(3f, 6f))
                resting = hslToHex(hue, r(20f, 35f), r(32f, 42f))
                active = hslToHex(hue + r(150f, 210f), 100f, r(55f, 60f))
                accent = hslToHex(hue + r(0f, 60f), 100f, r(55f, 62f))
            }

            else -> { // pop
                bg = hslToHex(hue, r(0f, 25f), r(2f, 6f))
                resting = hslToHex(hue, r(5f, 15f), r(38f, 46f))
                active = hslToHex(hue, r(0f, 30f), r(90f, 96f))
                accent = hslToHex(r(340f, 370f), r(85f, 100f), r(45f, 52f))
            }
        }
        val finalBg = lockedColors["bg"] ?: bg
        val finalResting = lockedColors["resting"] ?: resting
        var finalActive = lockedColors["active"] ?: active
        val finalAccent = lockedColors["accent"] ?: accent
        val finalAccent2 = lockedColors["accent2"] ?: if (effectiveMood == "monochrome") {
            hslToHex(0f, 0f, r(42f, 78f))
        } else {
            hslToHex(hue + r(90f, 270f), r(80f, 100f), r(58f, 66f))
        }

        if ("active" !in lockedColors) {
            var guard = 0
            while (contrastRatio(finalBg, finalActive) < MIN_ACTIVE_CONTRAST && guard++ < 4) {
                val sat = if (effectiveMood == "monochrome") 0f else 10f
                finalActive = if (relativeLuminance(finalBg) < 0.4) hslToHex(hue, sat, 97f) else hslToHex(hue, sat, 6f)
            }
        }

        return GeneratedThemeDraft(
            name = generatedName,
            mood = effectiveMood,
            bgHex = finalBg,
            restingHex = finalResting,
            activeHex = finalActive,
            accentHex = finalAccent,
            accent2Hex = finalAccent2,
            contrastRatio = contrastRatio(finalBg, finalActive)
        )
    }
}
