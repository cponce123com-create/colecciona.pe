package pe.colecciona.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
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
        AppSettings.load(context); AppSettings.chooseSilver(false); AppSettings.chooseAlbumName(""); AppSettings.chooseUpdates(false); AppSettings.copied(118); AppSettings.welcome()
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
        compose.onNodeWithText("48").assertIsDisplayed(); compose.onNodeWithText("repetidas").assertIsDisplayed(); compose.onNodeWithText("de 57\ndiseños").assertIsDisplayed()
    }
    @Test fun staysUpright() {
        val info = context.packageManager.getActivityInfo(android.content.ComponentName(context, MainActivity::class.java), 0)
        assertEquals(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, info.screenOrientation)
    }
    @Test fun albumAndCoin() {
        show { Colecciona(base.counts(), film = false) }
        tap("Álbum"); settle(900); shot("03-album")
        tap("Tumi de Oro"); settle(1200); shot("04-moneda")
        tap("Agregar una"); settle(1200)
        assertEquals(4, runBlocking { base.counts().snapshot().first { it.coinId == "rop-01" }.quantity })
        tap("Dar la vuelta"); settle(900); shot("05-escudo")
        tap("Volver"); tap("Inicio"); compose.onNodeWithText("me faltan").performClick(); settle(1800); shot("06-faltan")
    }
    @Test fun silverIsHiddenUntilChosen() {
        show { Colecciona(base.counts(), Screen.SETTINGS) }
        shot("07-ajustes")
        assertEquals(57, Catalog.shown(AppSettings.silver).size)
        compose.onNodeWithText("Monedas de plata").performClick(); settle(400)
        assertTrue(AppSettings.silver); assertEquals(76, Catalog.shown(AppSettings.silver).size)
    }
    @Test fun celebratesACompletedSeries() {
        AppSettings.copied(-1)
        show { Colecciona(base.counts(), film = false) }
        shot("17-recordatorio"); compose.onNodeWithText("Guardar").assertIsDisplayed()
        tap("Álbum"); compose.onNodeWithText("Me faltan").assertIsDisplayed()
        runBlocking { base.counts().add("con-03") }; settle(1700); shot("18-celebrar")
        compose.onNodeWithText("¡Serie completa!").assertIsDisplayed(); settle(4500); shot("19-celebrar-fin")
        compose.onNodeWithText("Seguir").performClick(); settle(400)
        compose.onAllNodes(androidx.compose.ui.test.hasText("¡Serie completa!")).assertCountEquals(0)
    }
    @Test fun welcomesNewUsersOnce() {
        runBlocking { base.counts().restore(emptyList()) }; compose.runOnUiThread { AppSettings.load(context.also { it.getSharedPreferences("scan-options", Context.MODE_PRIVATE).edit().putBoolean("welcomed", false).commit() }) }
        show { Colecciona(base.counts(), film = false) }
        shot("21-bienvenida"); compose.onNodeWithText("Escanear mi primera moneda").assertIsDisplayed()
        compose.onNodeWithText("Ver el álbum").performClick(); settle(900); assertTrue(AppSettings.welcomed)
        tap("Inicio"); shot("22-vacio"); compose.onAllNodes(androidx.compose.ui.test.hasText("Escanear mi primera moneda")).assertCountEquals(0)
    }
    @Test fun aboutSaysWhoMakesIt() {
        show { Colecciona(base.counts(), Screen.ABOUT) }
        settle(600); shot("23-acerca"); compose.onNodeWithText("App independiente").assertIsDisplayed()
        // La política que se ve en la app es la misma que la de internet.
        assertEquals(File("../docs/PRIVACIDAD.md").readText(), context.assets.open("privacidad.md").bufferedReader().use { it.readText() })
    }
    @Test @Config(sdk = [34], qualifiers = "w360dp-h616dp-xhdpi", fontScale = 1f) fun totalsStayAboveTheScanButton() {
        show { Colecciona(base.counts(), film = false) }
        shot("24-corto")
        val pill = compose.onNodeWithText("me faltan").fetchSemanticsNode().boundsInRoot; val scan = compose.onNodeWithContentDescription("Escanear monedas").fetchSemanticsNode().boundsInRoot
        assertTrue("$pill queda debajo de $scan", pill.bottom <= scan.top)
    }
    @Test @Config(sdk = [34], qualifiers = "w360dp-h640dp-xhdpi", fontScale = 2f) fun hugeTextKeepsTheControls() {
        show { Colecciona(base.counts(), film = false) }
        shot("25-letra-enorme"); val box = compose.onNodeWithContentDescription("Ajustes").fetchSemanticsNode().boundsInRoot
        assertTrue("$box", box.width >= 88f && box.right <= 720f)
    }
    @Test @Config(sdk = [34], qualifiers = "w1280dp-h800dp-land-mdpi") fun tabletKeepsTheContentTogether() {
        show { Colecciona(base.counts(), film = false) }
        shot("26-tableta"); tap("Álbum"); settle(600); shot("27-tableta-album"); tap("Tumi de Oro"); settle(900); shot("28-tableta-moneda")
    }
    @Test fun shareScreen() {
        show { Colecciona(base.counts(), Screen.SHARE) }
        settle(2500); shot("08-compartir")
        compose.onNodeWithText("Me faltan").assertIsDisplayed()
    }
    @Test fun cameraWithoutPermission() {
        show { Colecciona(base.counts(), Screen.SCAN) }
        shot("09-escaner"); compose.onNodeWithText("Permitir cámara").assertIsDisplayed()
        compose.onNodeWithText("Varias").performClick(); settle(600); shot("17-escaner-varias"); compose.onNodeWithText("Tomar foto").assertIsDisplayed()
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
        // Las fotos recién aprendidas, tomadas giradas, quedan derechas y listas para el álbum.
        assertEquals(6, CoinReferences.files(context).size)
        runBlocking { CoinArt.prepare(context) }
        val sheet = Bitmap.createBitmap(900, 600, Bitmap.Config.ARGB_8888); val paper = Canvas(sheet); paper.drawColor(0xFF5A0F22.toInt())
        listOf("fau-03", "rop-06", "fau-08", "rec-03", "muj-01", "rop-25").forEachIndexed { i, id -> paper.drawBitmap(CoinArt.own(context, id)!!, null, android.graphics.RectF(300f * (i % 3), 300f * (i / 3), 300f * (i % 3) + 300, 300f * (i / 3) + 300), android.graphics.Paint(3)) }
        save(sheet, "11-enderezadas")
    }
    @Test @Config(sdk = [34], qualifiers = "w360dp-h640dp-xhdpi", fontScale = 1.3f) fun scannerControls() {
        assertTrue(ScanOptions(context).torch)
        var many = false
        show { Box(Modifier.fillMaxSize().background(Color(0xFF8A8078))) {
            Box(Modifier.align(Alignment.TopCenter).padding(12.dp)) { ModeSwitch(false) { many = it } }
            ScanTool(Icons.Default.FlashlightOn, "Linterna", true, Modifier.align(Alignment.BottomStart).padding(12.dp), size = 58.dp) {}
            Column(Modifier.align(Alignment.BottomEnd).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) { listOf("Suma sola", "Voz", "Acercar", "Enfocar").forEach { ScanTool(CoinIcons.Stack, it, it == "Voz") {} } }
        } }
        shot("18-controles"); compose.onNodeWithText("Varias").performClick(); assertTrue(many)
    }
    @Test fun liveResults() {
        fun found(verdict: CoinVerdict, vararg ids: String) = CoinScanner.Found(android.graphics.Rect(0, 0, 10, 10), ids.map { CoinCandidate(it, .8f, 1f, .5f) }, verdict)
        show { Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) { listOf(
            Triple(found(CoinVerdict.SURE, "fau-08"), 0, false), Triple(found(CoinVerdict.SURE, "con-07"), 3, false), Triple(found(CoinVerdict.DOUBTFUL, "rop-10", "rop-05", "rop-19"), 0, false), Triple(found(CoinVerdict.SHIELD, "anverso"), 0, false), Triple(null, 0, false)
        ).forEach { (one, quantity, auto) -> Box(Modifier.fillMaxWidth().height(114.dp)) { LiveResult(one, quantity, true, auto, null, waiting = false, onAdd = {}) {} } } } }
        shot("12-resultados")
        compose.onNodeWithText("Nueva: te faltaba").assertIsDisplayed()
    }
    @Test @Config(sdk = [34], qualifiers = "w360dp-h640dp-xhdpi", fontScale = 1.3f) fun smallPhoneWithLargeText() {
        show { Colecciona(base.counts(), film = false) }
        shot("13-chico-inicio"); tap("Álbum"); settle(700); shot("14-chico-album"); tap("Tumi de Oro"); settle(900); shot("15-chico-moneda")
        tap("Volver"); tap("Inicio"); tap("Compartir"); settle(1500); shot("16-chico-compartir")
        compose.onNodeWithText("Repetidas").assertIsDisplayed()
    }
    @Test fun albumPages() {
        val counts = runBlocking { base.counts().snapshot() }.associate { it.coinId to it.quantity }
        val pages = AlbumPages.plan(counts, false, AlbumParts(), "Carlos"); val painter = AlbumPainter(context)
        pages.forEachIndexed { i, page -> val picture = painter.paint(page, .75f); save(picture, "20-album-%02d".format(i + 1)); assertEquals(810, picture.width) }
        for (id in listOf("rop", "fau", "muj")) save(painter.paint(AlbumPage.Poster(Catalog.seriesList.first { it.id == id }, Catalog.shown(false).filter { it.id.startsWith(id) }, "Carlos"), .75f), "30-afiche-$id")
        AlbumPages.plan(mapOf("rop-01" to 3, "fau-02" to 1), false, AlbumParts(catalog = false, missing = false), "").forEachIndexed { i, page -> save(painter.paint(page, .75f), "31-poco-$i") }
        val files = AlbumExport.files(context, pages.take(2)); assertEquals(2, files.size); assertTrue(files.all { it.length() in 100_000L..3_000_000L })
        AlbumExport.intent(context, files, "texto")
    }
}
