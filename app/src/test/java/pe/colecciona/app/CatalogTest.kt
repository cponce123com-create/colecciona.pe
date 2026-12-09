package pe.colecciona.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogTest {
    @Test fun incompleteSeriesUsesTheExpectedTotal() {
        val ceramics = Catalog.seriesList.single { it.id == "cer" }
        assertEquals(11, Catalog.progressDenominator(ceramics, 5))
        assertEquals(12, Catalog.progressDenominator(ceramics, 12))
        assertEquals(0, Catalog.progressDenominator(Catalog.Series("empty", "Vacía"), 0))
    }
    @Test fun resourcesAreLinkedToTheirOfficialCircular() {
        val coins = Catalog.coins.filter { it.id.startsWith("rec-") }
        assertEquals(3, coins.size)
        assertTrue(coins.all { Catalog.issueDate(it) == "24 de julio de 2013" })
        assertTrue(coins.all { Catalog.sourceOf(it).endsWith("circular-029-2013-bcrp.pdf") })
    }
    @Test fun seriesHasUniqueStableIdsAndSequentialNumbers() {
        assertEquals(71, Catalog.coins.size)
        assertEquals(listOf(26, 3, 10, 9, 3, 5, 9, 6), Catalog.seriesList.map { series -> Catalog.coins.count { Catalog.seriesOf(it).id == series.id } })
        assertEquals(11, Catalog.seriesList.single { it.id == "cer" }.expected)
        assertTrue(Catalog.isSilver(Catalog.coins.single { it.id == "bic-01" }))
        assertTrue(!Catalog.isSilver(Catalog.coins.single { it.id == "rop-01" }))
        assertEquals(26, Catalog.dates.size)
        assertEquals("30 de diciembre de 2020", Catalog.issueDate(Catalog.coins.single { it.id == "muj-02" }))
        val founders = Catalog.coins.filter { it.id.startsWith("con-") }
        assertEquals(9, founders.size)
        assertTrue(founders.all { !Catalog.issueDate(it).contains("verificar") && Catalog.sourceOf(it).contains("bcrp.gob.pe") })
        assertEquals("13 de diciembre de 2023", Catalog.issueDate(founders.last()))
        assertEquals("30 de noviembre de 2010", Catalog.dates[2])
        assertEquals(26, Catalog.descriptions.size)
        assertEquals(2015, Catalog.coins.single { it.id == "rop-22" }.year)
        assertEquals(2015, Catalog.coins.single { it.id == "rop-23" }.year)
        assertEquals(Catalog.coins.size, Catalog.coins.map { it.id }.toSet().size)
        assertEquals((1..26).toList(), Catalog.coins.filter { it.id.startsWith("rop-") }.map { it.number })
        assertTrue(Catalog.coins.filter { it.id.startsWith("rop-") }.all { it.year in 2010..2016 && it.name.isNotBlank() })
    }
}
