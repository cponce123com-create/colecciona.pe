package pe.colecciona.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import pe.colecciona.app.ui.theme.ColeccionaTheme

/** Abre cada pantalla de verdad y guarda una captura en app/build/capturas para poder revisarla. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xhdpi")
class ScreensTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val context: Context get() = compose.activity.applicationContext
    private lateinit var base: CollectionDatabase
    private val missing = setOf("rop-05", "rop-07", "rop-08", "rop-14", "rop-16", "rop-20", "rec-03", "fau-10", "con-03")

    @Before fun prepare() {
        AppSettings.load(context); AppSettings.chooseSilver(false); AppSettings.chooseAlbumName("")
        base = Room.inMemoryDatabaseBuilder(context, CollectionDatabase::class.java).allowMainThreadQueries().build()
        val amounts = listOf(3, 2, 4, 2, 1, 3, 2, 3, 2, 3, 1)
        runBlocking { base.counts().restore(Catalog.shown(false).filter { it.id !in missing }.mapIndexed { i, coin -> CollectionCount(coin.id, amounts[i % amounts.size]) }) }
        compose.mainClock.autoAdvance = false
    }
    @After fun close() { base.close() }

    private fun show(content: @Composable () -> Unit) { compose.setContent { ColeccionaTheme { Cloth(Modifier.fillMaxSize()) { content() } } }; settle(1500) }
    /** Las imágenes se cargan en otros hilos: hay que dejar pasar tiempo real además del de las animaciones. */
    private fun settle(millis: Long) { repeat((millis / 50).toInt()) { compose.mainClock.advanceTimeBy(50); shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(12) } }
    private fun save(bitmap: Bitmap, name: String) { File("build/capturas").apply { mkdirs() }.resolve("$name.jpg").outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 72, it) } }
    private fun shot(name: String) = compose.runOnUiThread {
        val view = compose.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888); view.draw(Canvas(bitmap)); save(bitmap, name)
    }
    private fun tap(description: String) { compose.onAllNodes(hasContentDescription(description, substring = true) and hasClickAction()).onFirst().performClick(); settle(900) }

    @Test fun filmEndsAtHome() {
        show { Colecciona(base.counts(), film = true) }
        settle(700); shot("01-pelicula")
        settle(9000); shot("02-inicio")
        compose.onNodeWithText("48").assertIsDisplayed(); compose.onNodeWithText("de 57\ndiseños").assertIsDisplayed()
    }
    @Test fun albumAndCoin() {
        show { Colecciona(base.counts(), film = false) }
        tap("Álbum"); settle(900); shot("03-album")
        tap("Tumi de Oro"); settle(1200); shot("04-moneda")
        tap("Agregar una"); settle(1200)
        assertEquals(4, runBlocking { base.counts().snapshot().first { it.coinId == "rop-01" }.quantity })
        tap("Dar la vuelta"); settle(900); shot("05-escudo")
        tap("Volver"); tap("Inicio"); tap("Te faltan 9"); settle(900); shot("06-faltan")
    }
    @Test fun silverIsHiddenUntilChosen() {
        show { Colecciona(base.counts(), Screen.SETTINGS) }
        shot("07-ajustes")
        assertEquals(57, Catalog.shown(AppSettings.silver).size)
        compose.onNodeWithText("Monedas de plata").performClick(); settle(400)
        assertTrue(AppSettings.silver); assertEquals(76, Catalog.shown(AppSettings.silver).size)
    }
    @Test fun shareScreen() {
        show { Colecciona(base.counts(), Screen.SHARE) }
        settle(2500); shot("08-compartir")
        compose.onNodeWithText("Me faltan").assertIsDisplayed()
    }
    @Test fun cameraWithoutPermission() {
        show { Colecciona(base.counts(), Screen.SCAN) }
        shot("09-escaner"); compose.onNodeWithText("Permitir cámara").assertIsDisplayed()
    }
    @Test fun reviewsAPhoto() {
        // Una mesa de prueba armada con las imágenes del catálogo.
        val table = Bitmap.createBitmap(1200, 1500, Bitmap.Config.ARGB_8888); val canvas = Canvas(table); canvas.drawColor(0xFF1B1716.toInt())
        listOf("fau-03", "rop-06", "fau-08", "rec-03", "muj-01", "rop-25").forEachIndexed { i, id ->
            val x = 330f + (i % 2) * 540f; val y = 290f + (i / 2) * 460f
            canvas.save(); canvas.rotate(35f * i - 40, x, y); canvas.drawBitmap(CoinArt.reference(context, id)!!, null, android.graphics.RectF(x - 180, y - 180, x + 180, y + 180), android.graphics.Paint(3)); canvas.restore()
        }
        val state = ScanState().apply { open(table) }; val said = ArrayList<String>()
        val counts = runBlocking { base.counts().snapshot() }.associate { it.coinId to it.quantity }
        show { ReviewScreen(table, state, base.counts(), counts) { said += it } }
        var waited = 0; while (state.analyzed == null && waited++ < 60) settle(500)
        settle(2500); shot("10-revision")
        assertEquals(setOf("fau-03", "rop-06", "fau-08", "rec-03", "muj-01", "rop-25"), state.assigned.values.toSet())
        compose.onNodeWithText("Guardar monedas").performClick(); settle(3000)
        assertEquals("6 monedas guardadas, 1 nueva.", said.single())
        assertEquals(1, runBlocking { base.counts().snapshot().first { it.coinId == "rec-03" }.quantity })
    }
    @Test fun albumPages() {
        val counts = runBlocking { base.counts().snapshot() }.associate { it.coinId to it.quantity }
        val pages = AlbumPages.plan(counts, false, AlbumParts(), "Carlos"); val painter = AlbumPainter(context)
        pages.forEachIndexed { i, page -> val picture = painter.paint(page, .75f); save(picture, "20-album-%02d".format(i + 1)); assertEquals(810, picture.width) }
        val files = AlbumExport.files(context, pages.take(2)); assertEquals(2, files.size); assertTrue(files.all { it.length() in 100_000L..3_000_000L })
        AlbumExport.intent(context, files, "texto")
    }
}
