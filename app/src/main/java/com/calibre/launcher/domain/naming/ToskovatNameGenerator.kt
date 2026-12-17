package com.calibre.launcher.domain.naming

import kotlin.random.Random

/**
 * Phrasal Toskovat-style editorial name generator with anti-repeat template & word tracking.
 */
object ToskovatNameGenerator {

    private val nouns = listOf(
        "Cigarette", "Hymn", "Confession", "Vow", "Eulogy", "Prayer", "Alibi", "Memory",
        "Static", "Fever", "Echo", "Shadow", "Rumor", "Lullaby", "Promise", "Secret",
        "Ghost", "Sigh", "Truce", "Mirage", "Relic", "Wound", "Whisper", "Spark",
        "Metronome", "Silhouette", "Postscript", "Omen", "Reverie", "Confetti"
    )

    private val places = listOf(
        "Chapel", "Lobby", "Stairwell", "Backseat", "Hallway", "Balcony", "Elevator",
        "Subway", "Motel", "Alley", "Terrace", "Corridor", "Diner", "Overpass",
        "Greenhouse", "Platform", "Attic", "Basement", "Courtyard", "Vestibule",
        "Bodega", "Laundromat", "Rooftop", "Waiting Room"
    )

    private val hours = listOf(
        "3 AM", "Dawn", "Dusk", "Midnight", "Closing Time", "Last Call", "First Light",
        "Noon", "Sundown", "4:15 AM", "Daybreak", "Curfew", "Twilight", "Afterhours",
        "Half Past Two", "Blue Hour", "Golden Hour", "The End of July"
    )

    private val adjectives = listOf(
        "Borrowed", "Cold", "Velvet", "Broken", "Quiet", "Empty", "Faded", "Bitter",
        "Pale", "Restless", "Heavy", "Tender", "Distant", "Silver", "Sleepless", "Hollow",
        "Salt-Stained", "Unfinished", "Rain-Soaked", "Warm", "Torn", "Half-Remembered",
        "Threadbare", "Luminous", "Smoked", "Fragile", "Stolen", "Unspoken"
    )

    private val substances = listOf(
        "Rainwater", "Ashes", "Ink", "Gasoline", "Smoke", "Salt", "Rust", "Perfume",
        "Honey", "Dust", "Gin", "Steam", "Wax", "Fog", "Turpentine", "Espresso",
        "Chalk", "Amber", "Lavender", "Ozone", "Saffron", "Cedar"
    )

    private val surfaces = listOf(
        "Asphalt", "Velvet", "Porcelain", "Concrete", "Glass", "Linen", "Chrome",
        "Marble", "Wood", "Paper", "Wool", "Leather", "Tile", "Brass", "Slate",
        "Formica", "Terrazzo", "Mahogany"
    )

    private val plurals = listOf(
        "Saints", "Strangers", "Ghosts", "Runaways", "Sleepers", "Lovers", "Waiters",
        "Witnesses", "Dreamers", "Passengers", "Exiles", "Keepers", "Drifters",
        "Musicians", "Bystanders", "Collectors"
    )

    private val objects = listOf(
        "Letter", "Coat", "Key", "Matchbook", "Cassette", "Receipt", "Voicemail",
        "Ticket", "Watch", "Souvenir", "Telegram", "Postcard", "Polaroid",
        "Monologue", "Folio", "Nocturne", "Umbrella", "Lighter", "Notebook",
        "Record", "Envelope", "Compass"
    )

    private val fragments = listOf(
        "Wrong City", "Dead Channel", "Empty Station", "Silent Room", "Open Window",
        "Half Light", "Cold Engine", "Wrong Floor", "Last Exit", "Empty Theater",
        "Quiet Harbor", "Missing Page", "Closed Border", "Fading Signal"
    )

    private val verbs = listOf(
        "Kept", "Left", "Spilled", "Folded", "Burned", "Pressed", "Whispered",
        "Traced", "Lost", "Found", "Written", "Sealed", "Forgotten", "Borrowed",
        "Mended", "Carried"
    )

    private val recentNames = ArrayDeque<String>()
    private val recentTemplates = ArrayDeque<Int>()

    private fun parseHsl(hex: String?): Triple<Float, Float, Float>? {
        if (hex.isNullOrBlank()) return null
        val rgb = hex.removePrefix("#").toLongOrNull(16) ?: return null
        val r = ((rgb shr 16) and 0xFF) / 255f
        val g = ((rgb shr 8) and 0xFF) / 255f
        val b = (rgb and 0xFF) / 255f
        val max = maxOf(r, g, b)
        val min = minOf(r, g, b)
        val d = max - min
        val l = (max + min) / 2f
        val s = if (d == 0f) 0f else d / (1f - kotlin.math.abs(2f * l - 1f))
        val h = if (d == 0f) 0f else when (max) {
            r -> ((g - b) / d + (if (g < b) 6f else 0f)) * 60f
            g -> ((b - r) / d + 2f) * 60f
            else -> ((r - g) / d + 4f) * 60f
        }
        return Triple(h, s, l)
    }

    private fun synestheticWord(bgHex: String?, accentHex: String?, random: Random): String? {
        val acc = parseHsl(accentHex) ?: return null
        val bg = parseHsl(bgHex)
        val (ah, asat, al) = acc
        val isMono = asat < 0.14f && (bg == null || bg.second < 0.14f)
        if (isMono) {
            val bank = if (al < 0.4f) listOf("charred pew", "soot & myrrh", "wet slate", "blackened wick", "ash")
            else listOf("blank liturgy", "bone", "chalk dust", "salt", "unbleached linen", "vellum")
            return bank.random(random)
        }
        val isPinkAcc = ah in 300f..350f
        val isGreenAcc = ah in 75f..165f
        val isRedAcc = ah < 25f || ah >= 350f
        val isGoldAcc = ah in 25f..75f
        val isBlueAcc = ah in 165f..255f
        val isVioletAcc = ah in 255f..300f

        val bh = bg?.first ?: -1f
        val bsat = bg?.second ?: 0f
        val bl = bg?.third ?: 0.5f
        val hasBgColor = bg != null && bsat >= 0.14f
        val isPinkBg = hasBgColor && bh in 300f..350f
        val isGreenBg = hasBgColor && bh in 75f..165f
        val isRedBg = hasBgColor && (bh < 25f || bh >= 350f)
        val isGoldBg = hasBgColor && bh in 25f..75f
        val isBlueBg = hasBgColor && bh in 165f..255f
        val isVioletBg = hasBgColor && bh in 255f..300f

        if ((isPinkAcc && isGreenBg) || (isGreenAcc && isPinkBg)) {
            return listOf("absinthe", "mothball", "bruised", "nightshade", "tourniquet", "cellar", "verdigris-lip", "dead-petal").random(random)
        }
        if ((isRedAcc && isBlueBg) || (isBlueAcc && isRedBg)) {
            return listOf("kerosene", "siren", "wet concrete", "static", "rusted", "neon-chapel", "brake-light", "cold-iron").random(random)
        }
        if ((isGoldAcc && isVioletBg) || (isVioletAcc && isGoldBg)) {
            return listOf("sacrament", "myrrh", "frankincense", "gilded", "confession", "altar", "reliquary", "chalice").random(random)
        }
        if ((isRedAcc && isGreenBg) || (isGreenAcc && isRedBg)) {
            return listOf("bitter almond", "dried rose", "clove", "bonfire", "spiced", "cypress", "laurel", "crushed-stem").random(random)
        }
        if ((isBlueAcc && isGreenBg) || (isGreenAcc && isBlueBg)) {
            return listOf("brine", "holy water", "sea-fog", "monsoon", "drenched", "driftwood", "estuary", "wet-wool").random(random)
        }
        if ((isPinkAcc && isBlueBg) || (isBlueAcc && isPinkBg)) {
            return listOf("bruised-sky", "cotton-gauze", "fluorescent-haze", "cheap-perfume", "hotel-soap", "dusk-milk").random(random)
        }
        if ((isGoldAcc && isGreenBg) || (isGreenAcc && isGoldBg)) {
            return listOf("olive-oil", "old-brass", "dried-fig", "apothecary", "camphor", "sun-bleached").random(random)
        }
        if ((isVioletAcc && isRedBg) || (isRedAcc && isVioletBg)) {
            return listOf("wine-stain", "velvet-pew", "crimson-wax", "blood-orange", "late-vespers", "plum-smoke").random(random)
        }
        if (kotlin.math.abs(al - bl) > 0.65f && asat > 0.5f) {
            return listOf("stark-liturgy", "flashbulb", "burnt-film", "sharp-incense", "paper-cut").random(random)
        }
        if (bl < 0.22f && asat > 0.72f) {
            return listOf("afterhours", "strobe", "fever-dream", "nocturne", "burnt sugar", "last-train").random(random)
        }
        if (bl > 0.80f && asat in 0.25f..0.65f) {
            return listOf("porcelain", "sunday", "lemonade", "sunroom", "wax-seal", "starched-collar").random(random)
        }
        val bank = when {
            ah in 300f..350f -> listOf("kiss", "sweet", "flamingo", "velveteen", "lipstick", "blush")
            ah < 45f || ah >= 350f -> listOf("ember", "fever", "wax", "cinnamon", "hearth", "wound")
            ah < 75f -> listOf("honey", "beeswax", "brass", "pollen", "nectar", "turmeric")
            ah < 165f -> listOf("fern", "wormwood", "lichen", "pine-tar", "moss", "clover")
            ah < 255f -> listOf("tide", "saltwater", "glacier", "midnight", "rain", "ozone")
            else -> listOf("twilight", "vespers", "incense", "astral", "lullaby", "plum-wine")
        }
        return bank.random(random)
    }

    fun generate(random: Random = Random.Default, accentHex: String? = null, bgHex: String? = null): String {
        val vibeWord = synestheticWord(bgHex, accentHex, random)
        if (vibeWord != null && random.nextFloat() < 0.72f) {
            val noun = nouns.random(random)
            return when (random.nextInt(3)) {
                0 -> "$vibeWord $noun"
                1 -> "$vibeWord & ${nouns.random(random)}"
                else -> "${adjectives.random(random)} $vibeWord"
            }
        }
        fun List<String>.pick() = this[random.nextInt(size)]
        repeat(16) {
            val tpl = random.nextInt(24)
            if (tpl in recentTemplates) return@repeat
            val candidate = when (tpl) {
                0 -> "${nouns.pick()} in the ${places.pick()}"
                1 -> "The ${nouns.pick()} at ${hours.pick()}"
                2 -> "${substances.pick()} on ${surfaces.pick()}"
                3 -> "Nocturne for the ${plurals.pick()}"
                4 -> "A ${adjectives.pick()} ${objects.pick()}"
                5 -> "Last ${nouns.pick()}, ${fragments.pick()}"
                6 -> "Something Behind the ${surfaces.pick()}"
                7 -> "${adjectives.pick()} ${nouns.pick()} at ${hours.pick()}"
                8 -> "Forgive Me in ${substances.pick()}"
                9 -> "${objects.pick()} from the ${places.pick()}"
                10 -> "${verbs.pick()} in ${substances.pick()}"
                11 -> "Two ${plurals.pick()} at ${hours.pick()}"
                12 -> "Notes on ${adjectives.pick()} ${surfaces.pick()}"
                13 -> "Dear ${plurals.pick()}, ${fragments.pick()}"
                14 -> "${verbs.pick()} on ${surfaces.pick()}"
                15 -> "Before ${hours.pick()}, ${substances.pick()}"
                16 -> "${objects.pick()} for ${adjectives.pick()} ${plurals.pick()}"
                17 -> "Still ${verbs.pick()} at ${hours.pick()}"
                18 -> "${fragments.pick()} After ${substances.pick()}"
                19 -> "Where the ${plurals.pick()} Go"
                20 -> "Half a ${objects.pick()} in ${fragments.pick()}"
                21 -> "Until ${hours.pick()} in the ${places.pick()}"
                22 -> "Every ${objects.pick()} ${verbs.pick()}"
                else -> "Inside the ${adjectives.pick()} ${places.pick()}"
            }
            if (candidate !in recentNames) {
                recentTemplates.addLast(tpl)
                if (recentTemplates.size > 10) recentTemplates.removeFirst()
                recentNames.addLast(candidate)
                if (recentNames.size > 32) recentNames.removeFirst()
                return candidate
            }
        }
        return "${adjectives.pick()} ${objects.pick()} at ${hours.pick()}"
    }
}
