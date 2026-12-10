package pe.colecciona.app

import org.junit.Assert.*
import org.junit.Test

class FaunaImagesTest {
    @Test fun allTenFaunaCoinsHaveDistinctValidRegions() {
        val coins = Catalog.coins.filter { it.id.startsWith("fau-") }
        assertEquals(10, coins.size)
        val boxes = coins.mapNotNull(FaunaImages::box)
        assertEquals(10, boxes.size)
        assertEquals(10, boxes.toSet().size)
        assertTrue(boxes.all { it.x >= 0 && it.y >= 0 && it.x + it.side <= 1200 && it.y + it.side <= 1175 })
        assertEquals(FaunaImages.boxes[4], FaunaImages.box(coins.single { it.name == "Pava Aliblanca" }))
    }
}
