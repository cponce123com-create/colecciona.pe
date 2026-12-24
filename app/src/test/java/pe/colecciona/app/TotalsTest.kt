package pe.colecciona.app

import kotlin.math.hypot
import org.junit.Assert.*
import org.junit.Test

class TotalsTest {
    private val none = emptyMap<String, CoinSpecs>()
    @Test fun addsPiecesDesignsAndWeight() {
        val counts = mapOf("rop-01" to 3, "fau-10" to 1, "pla-01" to 2)
        val common = Totals.of(counts, false, none)
        assertEquals(listOf(2, 57, 4, 2, 55), listOf(common.owned, common.designs, common.coins, common.spare, common.missing))
        assertEquals(4 * 7.32, common.grams, .001)
        // La plata solo se suma si el usuario la activó.
        assertEquals(4 * 7.32 + 2 * 33.625, Totals.of(counts, true, none).grams, .001)
    }
    @Test fun writesWeightsLikeAPerson() {
        assertEquals("864 g", Totals.weightText(863.8)); assertEquals("1,00 kg", Totals.weightText(999.6)); assertEquals("1,24 kg", Totals.weightText(1240.0))
    }
    @Test fun noticesASeriesOnlyWhenItGetsCompleted() {
        val women = Catalog.coins.filter { it.id.startsWith("muj-") }.associate { it.id to 1 }
        assertEquals(listOf("muj"), Completed.series(women - "muj-02", women, false).map { it.id })
        assertTrue(Completed.series(women, women + ("rop-01" to 1), false).isEmpty())
        assertTrue(Completed.series(women, women - "muj-01", false).isEmpty())
    }
    @Test fun remindsWithoutNagging() {
        assertFalse(CopyReminder.due(9, -1, false, 100, 0)); assertTrue(CopyReminder.due(10, -1, false, 100, 0))
        assertFalse(CopyReminder.due(500, -1, true, 100, 0)); assertFalse(CopyReminder.due(500, -1, false, 100, 101))
        assertFalse(CopyReminder.due(119, 100, false, 100, 0)); assertTrue(CopyReminder.due(120, 100, false, 100, 0))
    }
    @Test fun bouquetsFitAndDoNotCoverEachOther() {
        for (n in 1..30) {
            val spots = Bouquet.of(n); assertEquals(n, spots.size)
            for ((i, a) in spots.withIndex()) {
                assertTrue("$n: se sale", a.x - a.size / 2 >= -.001f && a.x + a.size / 2 <= 1.001f && a.y - a.size / 2 >= -.001f && a.y + a.size / 2 <= 1.001f)
                for (b in spots.drop(i + 1)) assertTrue("$n: se tapan", hypot(a.x - b.x, a.y - b.y) >= (a.size + b.size) / 2 * .97f)
            }
        }
    }
}
