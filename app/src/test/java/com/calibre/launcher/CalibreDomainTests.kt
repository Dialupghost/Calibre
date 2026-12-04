package com.calibre.launcher

import com.calibre.launcher.data.db.AppEntity
import com.calibre.launcher.data.prefs.Handedness
import com.calibre.launcher.domain.color.ColorResolver
import com.calibre.launcher.domain.gesture.GestureArbitrator
import com.calibre.launcher.domain.naming.ToskovatNameGenerator
import com.calibre.launcher.domain.rotary.RotaryPhysicsEngine
import com.calibre.launcher.domain.search.SearchScorer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class CalibreDomainTests {

    @Test
    fun rotaryPhysicsWrapsContinuousLoop() {
        val engine = RotaryPhysicsEngine(detentSpacingPx = 100f)
        assertEquals(7, engine.wrapIndex(-1, 8))
        assertEquals(0, engine.wrapIndex(8, 8))
        engine.snapTo(0, 8)
        // Drag upward (negative deltaY) advances to slot 1
        val crossed = engine.onDragDelta(-100f, 8)
        assertEquals(1, crossed)
        assertEquals(1, engine.activeIndex(8))
    }

    @Test
    fun contrastCheckedGeneratorMeetsMinimumRatio() {
        val moods = listOf("pop", "ladder", "neon", "pastel", "any")
        val rng = Random(42)
        for (mood in moods) {
            repeat(5) {
                val draft = ColorResolver.generateContrastCheckedPalette(
                    moodId = mood,
                    generatedName = ToskovatNameGenerator.generate(rng),
                    random = rng
                )
                assertTrue(
                    "Expected contrast >= 7.0 for $mood, got ${draft.contrastRatio}",
                    draft.contrastRatio >= ColorResolver.MIN_ACTIVE_CONTRAST
                )
                assertTrue(draft.name.isNotBlank())
            }
        }
    }

    @Test
    fun searchScorerPrefersAliasAndPrefix() {
        val apps = listOf(
            AppEntity("a/1#0", "a", "1", 0, false, "Messages", customAlias = "SMS"),
            AppEntity("b/1#0", "b", "1", 0, false, "Camera"),
            AppEntity("c/1#0", "c", "1", 0, false, "Spotify", customAlias = "Music")
        )
        val res = SearchScorer.filterAndRank(apps, "mus")
        assertEquals(1, res.size)
        assertEquals("c/1#0", res.first().componentKey)
    }

    @Test
    fun gestureArbitratorDirectionMatchesHandedness() {
        assertTrue(GestureArbitrator.isFlipDirection(Handedness.RIGHT, -100f))
        assertFalse(GestureArbitrator.isFlipDirection(Handedness.RIGHT, 100f))
        assertTrue(GestureArbitrator.isFlipDirection(Handedness.LEFT, 100f))
        assertEquals(1f, GestureArbitrator.flipChargeProgress(350L))
    }
}
