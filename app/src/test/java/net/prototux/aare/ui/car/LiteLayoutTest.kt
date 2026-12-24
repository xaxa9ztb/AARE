package net.prototux.aare.ui.car

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The three-pane home screen's geometry, on the shapes of real car screens. */
class LiteLayoutTest {
    private val areas = listOf(1150f to 680f, 1780f to 1000f, 690f to 440f, 700f to 1100f, 1600f to 620f)

    @Test
    fun theArrangementFollowsTheScreen() {
        assertEquals(LiteArrangement.COLUMNS, LiteArrangement.of(1150f, 680f))
        assertEquals(LiteArrangement.MAP_LEFT, LiteArrangement.of(690f, 440f))
        assertEquals(LiteArrangement.STACK, LiteArrangement.of(700f, 1100f))
    }

    @Test
    fun panesStayInsideAndNeverOverlapHoweverTheDividersMove() {
        for ((w, h) in areas) for (a in LiteArrangement.entries) for (index in 0..1) for (step in -20..20) {
            val g = liteGeometry(a, moveLiteDivider(a, a.default, index, step * 0.05f), w, h, 14f)
            val panes = listOf(g.car, g.map, g.media)
            for (p in panes) {
                assertTrue("$a $index $step $p", p.width > 60f && p.height > 60f)
                assertTrue("$a $index $step $p", p.x >= 0f && p.y >= 0f && p.x + p.width <= w + 0.1f && p.y + p.height <= h + 0.1f)
            }
            for (i in panes.indices) for (j in i + 1 until panes.size) {
                val (p, q) = panes[i] to panes[j]
                val apart = p.x + p.width <= q.x + 0.1f || q.x + q.width <= p.x + 0.1f || p.y + p.height <= q.y + 0.1f || q.y + q.height <= p.y + 0.1f
                assertTrue("$a $index $step", apart)
            }
        }
    }

    @Test
    fun aDividerGoesWhereItIsDragged() {
        for (a in LiteArrangement.entries) for (index in 0..1) {
            fun at(s: LiteSplit) = liteGeometry(a, s, 1200f, 1200f, 14f).dividers[index].let { if (it.vertical) it.rect.x else it.rect.y }
            assertTrue("$a $index", at(moveLiteDivider(a, a.default, index, 0.04f)) > at(a.default) + 30f)
            assertTrue("$a $index", at(moveLiteDivider(a, a.default, index, -0.04f)) < at(a.default) - 30f)
        }
    }

    @Test
    fun oneDividerLeavesTheOtherAlone() {
        val a = LiteArrangement.COLUMNS
        assertEquals(a.default.media, moveLiteDivider(a, a.default, 0, 1f).media, 0.0001f)
        assertEquals(a.default.car, moveLiteDivider(a, a.default, 1, -1f).car, 0.0001f)
    }

    @Test
    fun splitsSurviveBeingSavedAndBadOnesFallBack() {
        val saved = LiteSplits().with(LiteArrangement.COLUMNS, LiteSplit(0.3f, 0.25f)).with(LiteArrangement.STACK, LiteSplit(0.2f, 0.4f)).format()
        val back = LiteSplits.parse(saved)
        assertEquals(0.3f, back.of(LiteArrangement.COLUMNS).car, 0.001f)
        assertEquals(0.4f, back.of(LiteArrangement.STACK).media, 0.001f)
        assertEquals(LiteArrangement.MAP_LEFT.default, back.of(LiteArrangement.MAP_LEFT))
        for (bad in listOf("", "nope", "columns", "columns:x:y", ";;:", "columns:NaN:NaN")) {
            assertEquals(bad, LiteArrangement.COLUMNS.default, LiteSplits.parse(bad).of(LiteArrangement.COLUMNS))
        }
        assertTrue(LiteSplits.parse("columns:9:9").of(LiteArrangement.COLUMNS).let { it.car + it.media } < 0.8f)
    }
}
