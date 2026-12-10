package pe.colecciona.app

import org.junit.Assert.*
import org.junit.Test
import java.io.File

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
    @Test fun spriteDimensionsMatchCropCoordinates() {
        val asset = sequenceOf(File("src/main/res/drawable-nodpi/fauna_referencias.webp"), File("app/src/main/res/drawable-nodpi/fauna_referencias.webp")).first { it.exists() }.readBytes()
        assertEquals("RIFF", String(asset, 0, 4, Charsets.US_ASCII))
        assertEquals("WEBP", String(asset, 8, 4, Charsets.US_ASCII))
        assertEquals("VP8X", String(asset, 12, 4, Charsets.US_ASCII))
        fun little24(offset: Int): Int = (asset[offset].toInt() and 255) or ((asset[offset + 1].toInt() and 255) shl 8) or ((asset[offset + 2].toInt() and 255) shl 16)
        val width = little24(24) + 1
        val height = little24(27) + 1
        assertEquals(1200, width)
        assertEquals(1175, height)
        assertTrue(FaunaImages.boxes.all { it.x + it.side <= width && it.y + it.side <= height })
    }

}
