package pe.colecciona.app

import org.junit.Assert.*
import org.junit.Test

class ImageCreditsTest {
    @Test fun everyCatalogImageSaysWhereItComesFrom() {
        val credits = Catalog.coins.associate { it.id to ImageCredits.of(it) }
        assertEquals(emptyList<String>(), credits.filterValues { it == null }.keys.toList())
        assertTrue(credits.values.all { it!!.source.startsWith("https://") && it.name.isNotBlank() })
        assertTrue(Catalog.coins.filter(Catalog::isSilver).all { ImageCredits.of(it)!!.name == "Medallas del Perú" })
        val own = credits.filterKeys { it.take(3) in setOf("rop", "con", "rec", "cer") }.values.map { it!!.source }
        assertEquals(43, own.size); assertEquals(43, own.toSet().size)
    }
}
