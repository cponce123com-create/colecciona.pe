package pe.colecciona.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AlbumPagesTest {
    private val counts = mapOf("rop-01" to 3, "rop-02" to 1, "esp-01" to 2)
    private fun sheets(pages: List<AlbumPage>) = pages.filterIsInstance<AlbumPage.Sheet>()
    private fun coins(sheets: List<AlbumPage.Sheet>) = sheets.flatMap { it.bands }.flatten().flatMap { it.coins }

    @Test fun catalogShowsEveryCoinOnceAndFits() {
        for (silver in listOf(false, true)) {
            val pages = AlbumPages.plan(counts, silver, AlbumParts(catalog = true, missing = false, spare = false), "")
            assertTrue(pages.first() is AlbumPage.Cover)
            val all = coins(sheets(pages))
            assertEquals(Catalog.shown(silver).map { it.id }.sorted(), all.map { it.coin.id }.sorted())
            assertEquals(setOf("rop-01", "rop-02", "esp-01"), all.filter { it.owned }.map { it.coin.id }.toSet())
            for (sheet in sheets(pages)) {
                assertTrue(sheet.bands.sumOf { band -> (AlbumPages.title(band) + AlbumPages.ROW * band.maxOf { AlbumPages.rows(it.coins.size) }).toDouble() } <= AlbumPages.ROOM)
                for (band in sheet.bands) { assertTrue(band.sumOf { it.span } <= AlbumPages.COLUMNS); band.zipWithNext { a, b -> assertEquals(a.column + a.span, b.column) } }
            }
        }
    }
    @Test fun exchangeSheetsCountOnlySpares() {
        val pages = AlbumPages.plan(counts, false, AlbumParts(catalog = false), "Ana")
        assertEquals(3, (pages.first() as AlbumPage.Cover).totals.spare)
        val groups = sheets(pages).flatMap { it.bands }.flatten()
        assertEquals(54, groups.filter { it.title.startsWith("Busco") }.sumOf { it.coins.size })
        assertEquals(listOf("rop-01" to 2, "esp-01" to 1), groups.filter { it.title.startsWith("Para canjear") }.flatMap { it.coins }.map { it.coin.id to it.badge })
        assertEquals(pages.size - 1, sheets(pages).size); assertTrue(sheets(pages).all { it.total == pages.size })
    }
    @Test fun textListsWhatToTrade() {
        val text = AlbumPages.text(counts, false)
        assertTrue(text.startsWith("Mi colección de monedas: tengo 3 de 57 diseños. En total son 6 monedas y pesan 44 g."))
        assertTrue(text.contains("Tengo para canjear: Tumi de Oro (2), Casa Nacional de Moneda."))
        assertTrue(!text.contains("Proclamación"))
    }
    @Test fun emptyAndCompleteCollectionsWork() {
        assertTrue(AlbumPages.plan(emptyMap(), false, AlbumParts(), "").size > 1)
        val complete = AlbumPages.plan(Catalog.coins.associate { it.id to 1 }, true, AlbumParts(catalog = false), "")
        assertEquals(1, complete.size)
    }
    @Test fun everySheetFillsItsHeightWithoutOverflowing() {
        for (n in 0..57) {
            val some = Catalog.shown(false).take(n).associate { it.id to 2 }
            for (sheet in sheets(AlbumPages.plan(some, false, AlbumParts(), ""))) {
                val lays = AlbumPages.layout(sheet.bands); assertEquals(AlbumPages.ROOM, lays.sumOf { it.height.toDouble() }.toFloat(), .5f)
                sheet.bands.zip(lays).forEach { (band, lay) -> assertTrue(AlbumPages.title(band) + lay.rows(band.maxOf { it.coins.size }) * AlbumPages.ROW * lay.grow <= lay.height + .5f) }
            }
        }
    }
}
