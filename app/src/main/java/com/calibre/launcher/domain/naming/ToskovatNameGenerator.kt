package com.calibre.launcher.domain.naming

import kotlin.random.Random

/**
 * Phrasal Toskovat Name Generator implementing all 10 locked poetic templates
 * and exact word banks from themes.json.
 */
object ToskovatNameGenerator {

    private val nouns = listOf(
        "Static", "Ashes", "Incense", "Mercy", "Lipstick", "Frost", "Salt", "Velvet",
        "Gasoline", "Milk", "Teeth", "Glass", "Smoke", "Ink", "Wax", "Fever", "Chalk",
        "Rust", "Honey", "Prayer", "Vesper", "Signal"
    )
    private val places = listOf(
        "Margins", "Hallway", "Altar", "Orchard", "Basement", "Vending Glow", "Darkroom",
        "Backseat", "Porch Light", "Gutter", "Chapel", "Waiting Room", "Payphone",
        "Vestibule", "Corridor"
    )
    private val hours = listOf(
        "2:14 A.M.", "3 A.M.", "4 A.M.", "Last Call", "Low Tide", "First Bell",
        "Curfew", "Dusk", "Closing Time"
    )
    private val adjectives = listOf(
        "Pale", "Bruised", "Hollow", "Bitter", "Polite", "Unmailed", "Forgiven", "Cold",
        "Borrowed", "Sodium", "Quiet", "Silver", "Wet", "Electric", "Broken", "Faded",
        "Sacred", "Rotten", "Bleached"
    )
    private val substances = listOf(
        "Sugar", "Rust", "Cinder", "Moss", "Blush", "Blood", "Tallow", "Chlorine",
        "Mint", "Chrome", "Soot", "Plum", "Lace"
    )
    private val surfaces = listOf(
        "Porcelain", "Newsprint", "Asphalt", "Tin", "Linen", "Velvet", "Tile",
        "Formica", "Stone", "Glass"
    )
    private val plurals = listOf(
        "Unburied", "Sleepless", "Uninvited", "Forgotten", "Unforgiven",
        "Latecomers", "Strangers", "Witnesses"
    )
    private val objects = listOf(
        "Confession", "Alibi", "Psalm", "Frequency", "Reliquary", "Afterimage",
        "Gospel", "Lullaby", "Requiem", "Eulogy", "Screening", "Receipt",
        "Souvenir", "Hymn", "Obituary", "Sermon", "Telegram"
    )
    private val cities = listOf(
        "Wrong City", "Dead Channel", "Empty Station", "Borrowed Coat",
        "Silent Room", "Open Window", "Half Light"
    )

    fun generate(random: Random = Random.Default): String {
        fun List<String>.pick() = this[random.nextInt(size)]
        return when (random.nextInt(10)) {
            0 -> "${nouns.pick()} in the ${places.pick()}"
            1 -> "The ${nouns.pick()} at ${hours.pick()}"
            2 -> "${substances.pick()} on ${surfaces.pick()}"
            3 -> "Nocturne for the ${plurals.pick()}"
            4 -> "A ${adjectives.pick()} ${objects.pick()}"
            5 -> "${adjectives.pick()} ${objects.pick()}"
            6 -> "Last ${nouns.pick()}, ${cities.pick()}"
            7 -> "Something Behind the ${surfaces.pick()}"
            8 -> "${adjectives.pick()} ${nouns.pick()} at ${hours.pick()}"
            else -> "Forgive Me in ${substances.pick()}"
        }
    }
}
