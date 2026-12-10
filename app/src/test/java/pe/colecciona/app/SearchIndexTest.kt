package pe.colecciona.app

import org.junit.Assert.*
import org.junit.Test

class SearchIndexTest {
    @Test fun normalizaTildesMayusculasYNumero() {
        assertEquals("junin", SearchIndex.normalizar("JUNÍN"))
        val moneda = Catalog.coins.first { it.id == "rop-15" }
        assertTrue(SearchIndex.coincide(moneda, SearchIndex.normalizar("Junín")))
        assertTrue(SearchIndex.coincide(moneda, "2013"))
        assertFalse(SearchIndex.coincide(moneda, "tokio"))
    }
}
