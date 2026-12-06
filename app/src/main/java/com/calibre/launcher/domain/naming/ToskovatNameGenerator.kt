package com.calibre.launcher.domain.naming

import kotlin.random.Random

/**
 * Expanded Phrasal Toskovat Name Generator with 20 distinct poetic/editorial templates
 * and rich, de-duplicated word banks so consecutive theme rolls feel original and evocative.
 */
object ToskovatNameGenerator {

    private val nouns = listOf(
        "Static", "Ashes", "Incense", "Mercy", "Lipstick", "Frost", "Salt", "Velvet",
        "Gasoline", "Milk", "Teeth", "Glass", "Smoke", "Ink", "Wax", "Fever", "Chalk",
        "Rust", "Honey", "Prayer", "Vesper", "Signal", "Static", "Rain", "Moth", "Silt",
        "Echo", "Linen", "Mercury", "Pollen", "Cinder", "Tide", "Pulse", "Rumor", "Omen",
        "Amber", "Bruise", "Ribbon", "Shutter", "Static", "Lantern", "Mirage", "Kerosene"
    ).distinct()

    private val places = listOf(
        "Margins", "Hallway", "Altar", "Orchard", "Basement", "Vending Glow", "Darkroom",
        "Backseat", "Porch Light", "Gutter", "Chapel", "Waiting Room", "Payphone",
        "Vestibule", "Corridor", "Stairwell", "Laundromat", "Overpass", "Greenhouse",
        "Ticket Booth", "Foyer", "Balcony", "Platform", "Cellar", "Motel Lobby", "Attic"
    )

    private val hours = listOf(
        "2:14 A.M.", "3 A.M.", "4 A.M.", "Last Call", "Low Tide", "First Bell",
        "Curfew", "Dusk", "Closing Time", "Shift Change", "First Frost", "Half Past Midnight",
        "Daybreak", "The Intermission", "After Rain", "Last Train"
    )

    private val adjectives = listOf(
        "Pale", "Bruised", "Hollow", "Bitter", "Polite", "Unmailed", "Forgiven", "Cold",
        "Borrowed", "Sodium", "Quiet", "Silver", "Wet", "Electric", "Broken", "Faded",
        "Sacred", "Rotten", "Bleached", "Stolen", "Torn", "Soft", "Stray", "Distant",
        "Warm", "Paper", "Glass", "Hushed", "Velvet", "Soured", "Delicate", "Restless"
    )

    private val substances = listOf(
        "Sugar", "Rust", "Cinder", "Moss", "Blush", "Blood", "Tallow", "Chlorine",
        "Mint", "Chrome", "Soot", "Plum", "Lace", "Saffron", "Ochre", "Camphor",
        "Vermilion", "Talc", "Clove", "Graphite", "Brine", "Pitch", "Chalk", "Opal"
    )

    private val surfaces = listOf(
        "Porcelain", "Newsprint", "Asphalt", "Tin", "Linen", "Velvet", "Tile",
        "Formica", "Stone", "Glass", "Plaster", "Celluloid", "Vellum", "Terrazzo",
        "Linoleum", "Cardstock", "Slate", "Enamel"
    )

    private val plurals = listOf(
        "Unburied", "Sleepless", "Uninvited", "Forgotten", "Unforgiven",
        "Latecomers", "Strangers", "Witnesses", "Runaways", "Insomniacs",
        "Bystanders", "Collectors", "Travelers", "Ghosts"
    )

    private val objects = listOf(
        "Confession", "Alibi", "Psalm", "Frequency", "Reliquary", "Afterimage",
        "Gospel", "Lullaby", "Requiem", "Eulogy", "Screening", "Receipt",
        "Souvenir", "Hymn", "Obituary", "Sermon", "Telegram", "Postcard",
        "Broadsheet", "Archive", "Polaroid", "Monologue", "Folio", "Nocturne"
    )

    private val cities = listOf(
        "Wrong City", "Dead Channel", "Empty Station", "Borrowed Coat",
        "Silent Room", "Open Window", "Half Light", "Cold Engine",
        "Wrong Floor", "Last Exit", "Empty Theater", "Quiet Harbor"
    )

    private val verbs = listOf(
        "Kept", "Left", "Spilled", "Folded", "Burned", "Pressed",
        "Whispered", "Traced", "Lost", "Found", "Written", "Sealed"
    )

    private val recentNames = ArrayDeque<String>()

    fun generate(random: Random = Random.Default): String {
        fun List<String>.pick() = this[random.nextInt(size)]
        repeat(8) {
            val candidate = when (random.nextInt(30)) {
                0 -> "${nouns.pick()} in the ${places.pick()}"
                1 -> "The ${nouns.pick()} at ${hours.pick()}"
                2 -> "${substances.pick()} on ${surfaces.pick()}"
                3 -> "Nocturne for the ${plurals.pick()}"
                4 -> "A ${adjectives.pick()} ${objects.pick()}"
                5 -> "${adjectives.pick()} ${objects.pick()}"
                6 -> "Last ${nouns.pick()}, ${cities.pick()}"
                7 -> "Something Behind the ${surfaces.pick()}"
                8 -> "${adjectives.pick()} ${nouns.pick()} at ${hours.pick()}"
                9 -> "Forgive Me in ${substances.pick()}"
                10 -> "${objects.pick()} from the ${places.pick()}"
                11 -> "${verbs.pick()} in ${substances.pick()}"
                12 -> "Two ${plurals.pick()} at ${hours.pick()}"
                13 -> "${nouns.pick()} & ${substances.pick()}"
                14 -> "Notes on ${adjectives.pick()} ${surfaces.pick()}"
                15 -> "Dear ${plurals.pick()}, ${cities.pick()}"
                16 -> "${verbs.pick()} on ${surfaces.pick()}"
                17 -> "Before ${hours.pick()}, ${substances.pick()}"
                18 -> "The ${adjectives.pick()} ${places.pick()}"
                19 -> "${objects.pick()} for ${adjectives.pick()} ${nouns.pick()}"
                20 -> "Still ${verbs.pick()} at ${hours.pick()}"
                21 -> "${cities.pick()} After ${substances.pick()}"
                22 -> "Where the ${plurals.pick()} ${verbs.pick()}"
                23 -> "Half a ${nouns.pick()} in ${cities.pick()}"
                24 -> "Until ${hours.pick()} in the ${places.pick()}"
                25 -> "${substances.pick()}, ${adjectives.pick()} & ${adjectives.pick()}"
                26 -> "Every ${nouns.pick()} ${verbs.pick()}"
                27 -> "Almost ${cities.pick()}"
                28 -> "No ${plurals.pick()} Left at ${hours.pick()}"
                else -> "Inside the ${adjectives.pick()} ${places.pick()}"
            }
            if (candidate !in recentNames) {
                recentNames.addLast(candidate)
                if (recentNames.size > 24) recentNames.removeFirst()
                return candidate
            }
        }
        return "${adjectives.pick()} ${nouns.pick()} at ${hours.pick()}"
    }
}
