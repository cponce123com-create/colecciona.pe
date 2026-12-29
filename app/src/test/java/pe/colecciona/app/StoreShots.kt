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

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h820dp-xxhdpi")
class StoreShots {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val context: Context get() = compose.activity.applicationContext
    private lateinit var base: CollectionDatabase
    private val missing = setOf("rop-05", "rop-07", "rop-08", "rop-14", "rop-16", "rop-20", "rec-03", "fau-10", "con-03")
    @Before fun prepare() {
        CatalogUpdates.load(context); AppSettings.load(context); AppSettings.chooseUpdates(false); AppSettings.copied(118); AppSettings.welcome()
        base = Room.inMemoryDatabaseBuilder(context, CollectionDatabase::class.java).allowMainThreadQueries().build()
        val amounts = listOf(3, 2, 4, 2, 1, 3, 2, 3, 2, 3, 1)
        runBlocking { base.counts().restore(Catalog.shown(false).filter { it.id !in missing && it.id != "cer-06" }.mapIndexed { i, coin -> CollectionCount(coin.id, amounts[i % amounts.size]) }) }
        compose.mainClock.autoAdvance = false
    }
    @After fun close() { base.close(); Catalog.install(emptyList(), emptyList()) }
    private fun settle(millis: Long) { repeat((millis / 50).toInt()) { compose.mainClock.advanceTimeBy(50); shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(12) } }
    private fun save(bitmap: Bitmap, name: String) { File("build/tienda").apply { mkdirs() }.resolve("$name.jpg").outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) } }
    private fun shot(name: String) = compose.runOnUiThread { val view = compose.activity.window.decorView; val b = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888); view.draw(Canvas(b)); save(b, name) }
    private fun show(content: @Composable () -> Unit) { compose.setContent { ColeccionaTheme { Cloth(Modifier.fillMaxSize()) { content() } } }; settle(1800) }
    private fun tap(d: String) { compose.onAllNodes(hasContentDescription(d, substring = true) and hasClickAction()).onFirst().performClick(); settle(1500) }
    @Test fun home() { show { Colecciona(base.counts(), film = false) }; shot("1-inicio"); tap("Álbum"); shot("2-album"); tap("Tumi de Oro"); shot("3-moneda") }
    @Test fun faunaCoin() { show { Colecciona(base.counts(), startCoin = "fau-03", film = false) }; shot("3-moneda-b") }
    @Test fun party() { show { Colecciona(base.counts(), film = false) }; runBlocking { base.counts().add("con-03") }; settle(2300); shot("5-completa") }
    @Test fun share() { show { Colecciona(base.counts(), Screen.SHARE) }; settle(3000); shot("6-compartir"); val p = AlbumPages.plan(runBlocking { base.counts().snapshot() }.associate { it.coinId to it.quantity }, false, AlbumParts(), "Carlos"); val painter = AlbumPainter(context); p.forEachIndexed { i, x -> if (i in setOf(0, 4, 7, 8)) save(painter.paint(x, .8f), "9-hoja-$i") } }
    @Test fun several() {
        val table = Bitmap.createBitmap(1200, 1500, Bitmap.Config.ARGB_8888); val canvas = Canvas(table); canvas.drawColor(0xFF231C1A.toInt())
        listOf("fau-03", "rop-06", "fau-08", "rec-03", "muj-01", "rop-25").forEachIndexed { i, id ->
            val x = 330f + (i % 2) * 540f; val y = 290f + (i / 2) * 460f
            canvas.drawCircle(x + 6, y + 16, 186f, android.graphics.Paint(3).apply { color = 0x66000000 })
            canvas.save(); canvas.rotate(17f * i - 40, x, y); canvas.drawBitmap(CoinArt.reference(context, id)!!, null, android.graphics.RectF(x - 180, y - 180, x + 180, y + 180), android.graphics.Paint(3)); canvas.restore()
        }
        val state = ScanState().apply { open(table) }; val counts = runBlocking { base.counts().snapshot() }.associate { it.coinId to it.quantity }
        show { ReviewScreen(table, state, base.counts(), counts) {} }; var w = 0; while (state.analyzed == null && w++ < 60) settle(500); settle(2500); shot("4-varias")
    }
}
