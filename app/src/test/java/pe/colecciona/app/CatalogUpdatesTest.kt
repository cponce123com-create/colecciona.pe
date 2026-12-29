package pe.colecciona.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CatalogUpdatesTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val own: String get() = context.assets.open("novedades/novedades.json").bufferedReader().use { it.readText() }
    @Before fun open() { File(context.filesDir, "novedades").deleteRecursively(); CatalogUpdates.load(context) }
    @After fun close() { File(context.filesDir, "novedades").deleteRecursively(); Catalog.install(emptyList(), emptyList()); CoinFacts.forget(); CatalogUpdates.notice = null }

    /** La lista publicada con una moneda más y su imagen. */
    private fun newer(image: ByteArray, sha: String = MessageDigest.getInstance("SHA-256").digest(image).joinToString("") { "%02x".format(it) }): String {
        val root = JSONObject(own); val coins = root.getJSONArray("coins")
        coins.put(JSONObject().put("id", "cer-07").put("name", "Prueba").put("region", "Ica").put("year", 2027).put("number", 7).put("date", "hoy").put("description", "Una moneda.").put("source", "https://example.org/").put("image", JSONObject().put("file", "cer-07.webp").put("sha256", sha)))
        return root.put("version", root.getInt("version") + 1).toString()
    }
    @Test fun everyPublishedCoinHasItsFacts() {
        val news = CatalogUpdates.parse(own)
        assertTrue(news.coins.any { it.coin.id == "cer-06" }); assertEquals(news.coins.map { it.coin.id }.toSet(), news.specs.keys)
        assertEquals("Cultura Lima", Catalog.find("cer-06")!!.name); assertEquals("10 de diciembre de 2026", Catalog.issueDate(Catalog.find("cer-06")!!))
        assertEquals(58, Catalog.shown(false).size); assertEquals(7.32, CoinFacts.all(context).getValue("cer-06").weightG!!, 0.0)
        val order = Catalog.shown(false).map { it.id.substringBefore('-') }; assertEquals(order.distinct().size, order.zipWithNext().count { (a, b) -> a != b } + 1)
        assertTrue(CoinArt.isBlank(context, "cer-06")); assertNotNull(CoinArt.reference(context, "cer-06"))
    }
    @Test fun bringsNewCoinsAndKeepsThemAfterReopening() = runBlocking {
        val image = ByteArray(40) { it.toByte() }; val asked = ArrayList<String>()
        val result = CatalogUpdates.refresh(context, true) { name, _ -> asked += name; if (name.endsWith(".json")) newer(image).toByteArray() else image }
        assertEquals(listOf("Prueba"), (result as CatalogUpdates.Result.Arrived).names); assertEquals(listOf("novedades.json", "cer-07.webp"), asked)
        assertEquals("Moneda nueva en el catálogo: Prueba.", CatalogUpdates.notice)
        CatalogUpdates.load(context); assertNotNull(Catalog.find("cer-07")); assertArrayEquals(image, CatalogUpdates.image(context, "cer-07"))
        assertTrue(CatalogUpdates.refresh(context, true) { _, _ -> newer(image).toByteArray() } is CatalogUpdates.Result.UpToDate)
        // Sin forzar, no vuelve a preguntar el mismo día.
        assertNull(CatalogUpdates.refresh(context, false) { _, _ -> error("no debía conectarse") })
    }
    @Test fun aDamagedOrMissingDownloadChangesNothing() = runBlocking {
        val before = Catalog.coins.map { it.id }
        assertTrue(CatalogUpdates.refresh(context, true) { name, _ -> if (name.endsWith(".json")) newer(ByteArray(3), "0".repeat(64)).toByteArray() else ByteArray(9) } is CatalogUpdates.Result.NoConnection)
        assertTrue(CatalogUpdates.refresh(context, true) { _, _ -> error("sin internet") } is CatalogUpdates.Result.NoConnection)
        assertEquals(before, Catalog.coins.map { it.id }); CatalogUpdates.load(context); assertEquals(before, Catalog.coins.map { it.id })
    }
    @Test fun aListForANewerAppWaits() = runBlocking {
        val image = ByteArray(8); val list = JSONObject(newer(image)).put("minApp", 1_000_000).toString()
        assertTrue(CatalogUpdates.refresh(context, true) { name, _ -> if (name.endsWith(".json")) list.toByteArray() else image } is CatalogUpdates.Result.UpToDate)
        assertNull(Catalog.find("cer-07"))
    }
    @Test fun refusesStrangeFiles() {
        assertThrows(IllegalArgumentException::class.java) { CatalogUpdates.parse(newer(ByteArray(1)).replace("cer-07.webp", "../x.webp")) }
        assertThrows(IllegalArgumentException::class.java) { CatalogUpdates.parse(newer(ByteArray(1)).replace("https:", "http:")) }
    }
}
