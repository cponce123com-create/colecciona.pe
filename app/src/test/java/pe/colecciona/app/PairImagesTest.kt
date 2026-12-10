package pe.colecciona.app

import org.junit.Assert.*
import org.junit.Test

class PairImagesTest {
    @Test fun allCharactersResourcesAndCeramicsHaveDistinctImagesAndSources() {
        val coins = Catalog.coins.filter { it.id.startsWith("con-") || it.id.startsWith("rec-") || it.id.startsWith("cer-") }
        assertEquals(17, coins.size)
        val images = coins.mapNotNull(PairImages::get)
        assertEquals(17, images.size)
        assertEquals(17, images.map { it.resource }.toSet().size)
        assertEquals(17, images.map { it.source }.toSet().size)
        assertTrue(images.all { it.source.startsWith("https://coleccionescheveres.blogspot.com/") })
    }
}
