package pe.colecciona.app

import org.junit.Assert.*
import org.junit.Test

class PairImagesTest {
    @Test fun allCharactersAndResourcesHaveDistinctImagesAndSources() {
        val coins = Catalog.coins.filter { it.id.startsWith("con-") || it.id.startsWith("rec-") }
        assertEquals(12, coins.size)
        val images = coins.mapNotNull(PairImages::get)
        assertEquals(12, images.size)
        assertEquals(12, images.map { it.resource }.toSet().size)
        assertEquals(12, images.map { it.source }.toSet().size)
        assertTrue(images.all { it.source.startsWith("https://coleccionescheveres.blogspot.com/") })
    }
}
