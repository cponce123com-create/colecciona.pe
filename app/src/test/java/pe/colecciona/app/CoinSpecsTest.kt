package pe.colecciona.app

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class CoinSpecsTest {
    private val json: String get() = sequenceOf(File("src/main/assets/coin_specs.json"), File("app/src/main/assets/coin_specs.json")).first { it.exists() }.readText()
    @Test fun assetCoversCatalogWithoutInventingFacts() {
        val specs = CoinSpecs.parse(json)
        assertEquals(Catalog.coins.map { it.id }.toSet(), specs.keys)
        assertEquals(2010, specs.getValue("rop-01").mintYear)
        assertEquals("24 de marzo de 2010", specs.getValue("rop-01").circulationDate)
        assertEquals(2010, specs.getValue("rop-02").mintYear)
        assertEquals(10_000_000L, specs.getValue("rop-02").mintage)
        assertEquals(12_000_000L, specs.getValue("rop-23").mintage)
        assertNull(specs.getValue("rop-05").mintYear)
        assertEquals(25.5, specs.getValue("rop-02").diameterMm!!, 0.001)
        assertEquals("24 de julio de 2013", specs.getValue("rec-02").circulationDate)
        assertEquals(10_000_000L, specs.getValue("muj-03").mintage)
        assertEquals(2018, specs.getValue("fau-05").mintYear)
        assertNull(specs.getValue("fau-05").circulationDate)
        val ceramic = specs.getValue("cer-01")
        assertEquals(2024, ceramic.mintYear)
        assertEquals(10_000_000L, ceramic.mintage)
        assertTrue(ceramic.source!!.startsWith("https://www.bcrp.gob.pe/"))
    }
    @Test fun rejectsUnreferencedSpecifications() {
        val unsafe = """{"version":1,"coins":{"cer-01":{"category":"conmemorativa","mintage":123}}}"""
        assertTrue(CoinSpecs.parse(unsafe).isEmpty())
    }
    @Test fun explicitNullsAndInvalidRecordDoNotHideOtherCoins() {
        val input = """{"version":1,"coins":{"rop-01":{"category":"conmemorativa","mintage":null,"mint_year":null},"rop-02":{"category":"invalid"},"rop-03":{"category":"conmemorativa","mintage":100,"source":"https://example.org/source"}}}"""
        val specs = CoinSpecs.parse(input)
        assertNull(specs.getValue("rop-01").mintage)
        assertNull(specs.getValue("rop-01").mintYear)
        assertFalse(specs.containsKey("rop-02"))
        assertEquals(100L, specs.getValue("rop-03").mintage)
    }

}
