package com.calibre.launcher.domain.naming

import kotlin.random.Random

/**
 * Phrasal Toskovat-style editorial name generator:
 * edgy, visceral, poignantly brutal, and unsentimental, with template & name anti-repeat tracking.
 */
object ToskovatNameGenerator {

    private val nouns = listOf(
        "Funeral", "Autopsy", "Alibi", "Eulogy", "Confession", "Bruise", "Overdose",
        "Wreckage", "Grief", "Betrayal", "Ash", "Scars", "Ransom", "Verdict",
        "Vow", "Fever", "Silence", "Guilt", "Truce", "Bite", "Penance", "Sickness",
        "Divorce", "Aftermath", "Heresy", "Static"
    )

    private val places = listOf(
        "Morgue", "Confessional", "Backseat", "Stairwell", "Motel", "Alley", "ICU",
        "Chapel", "Basement", "Overpass", "Graveyard", "Waiting Room", "Bathroom Floor",
        "Police Station", "Empty Church", "Emergency Exit", "Subway", "Detox"
    )

    private val hours = listOf(
        "3 AM", "Closing Time", "Last Call", "The Funeral", "Visiting Hours",
        "Dawn", "Curfew", "Midnight", "Daybreak", "4:15 AM", "The Wake", "The Verdict"
    )

    private val adjectives = listOf(
        "Unforgivable", "Bitter", "Hollow", "Cold", "Rotten", "Bloodstained", "Broken",
        "Dead", "Merciless", "Starving", "Sleepless", "Violent", "Filthy", "Pale",
        "Ugly", "Numb", "Choking", "Buried", "Ruined", "Unwanted", "Feral", "Cruel"
    )

    private val substances = listOf(
        "Bleach", "Gasoline", "Ash", "Blood", "Rust", "Salt", "Smoke", "Bile",
        "Rainwater", "Gin", "Gunpowder", "Ink", "Tar", "Glass", "Chlorine", "Dirt"
    )

    private val surfaces = listOf(
        "Concrete", "Asphalt", "Porcelain", "Tile", "Linoleum", "Steel", "Glass",
        "Pavement", "Carpet", "Wood", "Chrome", "Skin"
    )

    private val plurals = listOf(
        "Sinners", "Strangers", "Liars", "Ghosts", "Cowards", "Witnesses", "Survivors",
        "Addicts", "Traitors", "Bastards", "Mourners", "Accomplices", "Runaways"
    )

    private val objects = listOf(
        "Knife", "Voicemail", "Receipt", "Cigarette", "Obituary", "Alibi", "Key",
        "Matchbook", "Teeth", "Prescription", "Letter", "Razor", "Coffin", "Badge",
        "Photograph", "Will", "Noose", "Ticket"
    )

    private val fragments = listOf(
        "No One Came", "Too Late", "Wrong Body", "Empty Casket", "Dead Channel",
        "Still Breathing", "Never Forgiven", "Left Bleeding", "No Witnesses",
        "Burnt Bridge", "Cold Hands", "Nothing Left"
    )

    private val verbs = listOf(
        "Buried", "Choked", "Bleed", "Forgotten", "Burned", "Swallowed", "Abandoned",
        "Shattered", "Bitten", "Stolen", "Erased", "Ruined", "Kept", "Spilled"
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
                1 -> "Born ${verbs.pick()} at ${hours.pick()}"
                2 -> "${substances.pick()} on ${surfaces.pick()}"
                3 -> "Nocturne for ${adjectives.pick()} ${plurals.pick()}"
                4 -> "An ${adjectives.pick()} ${objects.pick()}"
                5 -> "Last ${nouns.pick()}, ${fragments.pick()}"
                6 -> "Things We ${verbs.pick()} in ${substances.pick()}"
                7 -> "${adjectives.pick()} ${nouns.pick()} at ${hours.pick()}"
                8 -> "Forgive Me in ${substances.pick()}"
                9 -> "${objects.pick()} from the ${places.pick()}"
                10 -> "${verbs.pick()} in ${substances.pick()}"
                11 -> "Two ${plurals.pick()} at ${hours.pick()}"
                12 -> "Silent at the ${places.pick()}"
                13 -> "Dear ${plurals.pick()}, ${fragments.pick()}"
                14 -> "${verbs.pick()} on ${surfaces.pick()}"
                15 -> "Before ${hours.pick()}, ${substances.pick()}"
                16 -> "${objects.pick()} for ${adjectives.pick()} ${plurals.pick()}"
                17 -> "Still ${verbs.pick()} at ${hours.pick()}"
                18 -> "${fragments.pick()} After ${nouns.pick()}"
                19 -> "Where the ${plurals.pick()} ${verbs.pick()}"
                20 -> "Empty ${objects.pick()} in ${places.pick()}"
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
        return "${adjectives.pick()} ${nouns.pick()} at ${hours.pick()}"
    }
}
