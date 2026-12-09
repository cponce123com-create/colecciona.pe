package pe.colecciona.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogTest {
    @Test fun seriesHasUniqueStableIdsAndSequentialNumbers() {
        assertEquals(26, Catalog.coins.size)
        assertEquals(26, Catalog.dates.size)
        assertEquals("30 de noviembre de 2010", Catalog.dates[2])
        assertEquals(26, Catalog.descriptions.size)
        assertEquals(2015, Catalog.coins.single { it.id == "rop-22" }.year)
        assertEquals(2015, Catalog.coins.single { it.id == "rop-23" }.year)
        assertEquals(26, Catalog.coins.map { it.id }.toSet().size)
        assertEquals((1..26).toList(), Catalog.coins.map { it.number })
        assertTrue(Catalog.coins.all { it.year in 2010..2016 && it.name.isNotBlank() })
    }
}
