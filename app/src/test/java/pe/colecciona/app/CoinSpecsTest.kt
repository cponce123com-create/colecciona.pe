package pe.colecciona.app

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class CoinSpecsTest {
    private val json: String get() = sequenceOf(File("src/main/assets/coin_specs.json"), File("app/src/main/assets/coin_specs.json")).first { it.exists() }.readText()
    @Test fun assetCoversCatalogWithoutInventingFacts() {
        val specs = CoinSpecs.parse(json)
        assertEquals(Catalog.coins.map { it.id }.toSet(), specs.keys)
        assertNull(specs.getValue("rop-01").mintYear)
        assertNull(specs.getValue("rop-01").circulationDate)
        val ceramic = specs.getValue("cer-01")
        assertEquals(2024, ceramic.mintYear)
        assertEquals(10_000_000L, ceramic.mintage)
        assertTrue(ceramic.source!!.startsWith("https://www.bcrp.gob.pe/"))
    }
    @Test fun rejectsUnreferencedSpecifications() {
        val unsafe = """{"version":1,"coins":{"cer-01":{"category":"conmemorativa","mintage":123}}}"""
        assertThrows(IllegalArgumentException::class.java) { CoinSpecs.parse(unsafe) }
    }
}
