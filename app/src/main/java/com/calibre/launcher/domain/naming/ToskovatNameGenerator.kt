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

    fun generate(random: Random = Random.Default): String {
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
