package com.calibre.launcher.domain.search

import com.calibre.launcher.data.db.AppEntity

/**
 * Instant local search scorer supporting exact prefix, word-boundary prefix,
 * substring, and fuzzy subsequence matching on both custom aliases and system labels.
 */
object SearchScorer {

    fun filterAndRank(apps: List<AppEntity>, query: String): List<AppEntity> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return apps.sortedBy { it.displayName.lowercase() }

        return apps.mapNotNull { app ->
            val bestScore = maxOf(
                scoreField(app.customAlias?.lowercase().orEmpty(), q, bonus = 15),
                scoreField(app.systemLabel.lowercase(), q, bonus = 0)
            )
            if (bestScore > 0) app to bestScore else null
        }
            .sortedWith(
                compareByDescending<Pair<AppEntity, Int>> { it.second }
                    .thenByDescending { it.first.launchCount }
                    .thenBy { it.first.displayName.lowercase() }
            )
            .map { it.first }
    }

    private fun scoreField(text: String, query: String, bonus: Int): Int {
        if (text.isEmpty()) return 0
        if (text == query) return 1000 + bonus
        if (text.startsWith(query)) return 800 + bonus
        val words = text.split(' ', '-', '_', '.')
        if (words.any { it.startsWith(query) }) return 650 + bonus
        val idx = text.indexOf(query)
        if (idx >= 0) return (500 - idx.coerceAtMost(100)) + bonus

        // Fuzzy subsequence match
        var qi = 0
        var consecutive = 0
        var maxConsecutive = 0
        for (ch in text) {
            if (qi < query.length && ch == query[qi]) {
                qi++
                consecutive++
                if (consecutive > maxConsecutive) maxConsecutive = consecutive
            } else {
                consecutive = 0
            }
        }
        return if (qi == query.length) {
            200 + (maxConsecutive * 25) + bonus
        } else {
            0
        }
    }
}
