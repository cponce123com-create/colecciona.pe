package pe.colecciona.app

import org.junit.Assert.*
import org.junit.Test

class PairImagesTest {
    @Test fun allSilverCoinsHaveDistinctPhotosWithAttribution() {
        val coins = Catalog.coins.filter(Catalog::isSilver)
        assertEquals(19, coins.size)
        val images = coins.mapNotNull(PairImages::get)
        assertEquals(19, images.size)
        assertEquals(19, images.map { it.resource }.toSet().size)
        assertTrue(images.all { it.credit == "Medallas del Perú" && it.source.startsWith("https://www.medallasdelperu.com/") })
    }
    @Test fun allCatalogPairsHaveDistinctImagesAndSources() {
        val coins = Catalog.coins.filter { it.id.startsWith("con-") || it.id.startsWith("rec-") || it.id.startsWith("cer-") || it.id.startsWith("rop-") }
        assertEquals(43, coins.size)
        val images = coins.mapNotNull(PairImages::get)
        assertEquals(43, images.size)
        assertEquals(43, images.map { it.resource }.toSet().size)
        assertEquals(43, images.map { it.source }.toSet().size)
        assertTrue(images.all { it.source.startsWith("https://coleccionescheveres.blogspot.com/") })
    }
}
