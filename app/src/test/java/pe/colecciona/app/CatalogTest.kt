package pe.colecciona.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogTest {
    @Test fun seriesHasUniqueStableIdsAndSequentialNumbers() {
        assertEquals(26, Catalog.coins.size)
        assertEquals(26, Catalog.coins.map { it.id }.toSet().size)
        assertEquals((1..26).toList(), Catalog.coins.map { it.number })
        assertTrue(Catalog.coins.all { it.year in 2010..2016 && it.name.isNotBlank() })
    }
}
