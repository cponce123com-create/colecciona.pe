package pe.colecciona.app

import java.io.File
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import org.junit.Assert.*
import org.junit.Test

/** Usa las dos fotos reales autorizadas en eval/. No participaron en el entrenamiento del modelo. */
class CoinVisionTest {
    private val model by lazy { CoinClassifier.read(sequenceOf(File("src/main/assets/coin_model.bin"), File("app/src/main/assets/coin_model.bin")).first { it.exists() }.inputStream()) }

    private fun photo(name: String): GrayImage {
        val bytes = javaClass.classLoader!!.getResourceAsStream("$name.pgm")!!.use { it.readBytes() }
        val header = "P5\n260 260\n255\n".length
        return GrayImage(260, 260, bytes.copyOfRange(header, bytes.size))
    }
    private fun rank(image: GrayImage, circle: CoinCircle) = model.rank(ReliefDescriptor.field(image, circle.x, circle.y, circle.radius), includeSilver = false)

    @Test fun modelCoversTheWholeCatalog() = assertEquals(Catalog.coins.map { it.id }.toSet(), model.coinIds.toSet())

    @Test fun recognisesRealWornCoins() {
        for ((name, id) in listOf("suri" to "fau-07", "luna_pizarro" to "con-07")) {
            val image = photo(name)
            val circle = CircleFinder.find(image, minRadius = .28f, limit = 1, side = 240).single()
            val ranking = rank(image, circle)
            assertEquals(id, ranking.first().coinId)
            assertEquals(CoinVerdict.SURE, CoinClassifier.verdict(ranking))
        }
    }

    @Test fun findsAndIdentifiesSeveralRotatedCoinsInOnePhoto() {
        val w = 900; val h = 640; val pixels = ByteArray(w * h) { (28 + (it * 7919 % 13)).toByte() }
        val expected = listOf(Triple(160, 160, "fau-07"), Triple(450, 170, "con-07"), Triple(740, 160, "fau-07"), Triple(170, 470, "con-07"), Triple(460, 480, "fau-07"))
        val sources = mapOf("fau-07" to photo("suri"), "con-07" to photo("luna_pizarro"))
        expected.forEachIndexed { index, (cx, cy, id) ->
            val source = sources.getValue(id); val turn = index * 1.1
            for (y in -118..118) for (x in -118..118) if (hypot(x.toDouble(), y.toDouble()) < 118) {
                val sx = (130 + x * cos(turn) - y * sin(turn)).toInt(); val sy = (130 + x * sin(turn) + y * cos(turn)).toInt()
                pixels[(cy + y) * w + cx + x] = source.pixels[sy * 260 + sx]
            }
        }
        val image = GrayImage(w, h, pixels)
        val circles = CoinScanner.readingOrder(CircleFinder.find(image))
        assertEquals(5, circles.size)
        assertEquals(expected.map { it.third }, circles.map { rank(image, it).first().coinId })
    }

    @Test fun emptyTableHasNoCoins() {
        assertTrue(CircleFinder.find(GrayImage(400, 300, ByteArray(120000) { 90 })).isEmpty())
        assertTrue(CircleFinder.find(GrayImage(400, 300, ByteArray(120000) { if (it % 400 < 200) 20 else -30 })).isEmpty())
    }

    @Test fun plainDiscIsNeverAccepted() {
        val disc = GrayImage(260, 260, ByteArray(260 * 260) { if (hypot(it % 260 - 130.0, it / 260 - 130.0) < 110) 170.toByte() else 25 })
        val circle = CircleFinder.find(disc, minRadius = .28f, limit = 1).single()
        assertEquals(110f, circle.radius, 4f)
        assertNotEquals(CoinVerdict.SURE, CoinClassifier.verdict(rank(disc, circle)))
    }

    @Test fun confirmedPhotoImprovesItsOwnDesign() {
        val image = photo("luna_pizarro"); val circle = CircleFinder.find(image, minRadius = .28f, limit = 1).single()
        val field = ReliefDescriptor.field(image, circle.x, circle.y, circle.radius)
        val lesson = model.study(field, "con-07")!!
        val taught = model.withLessons(listOf(lesson)).rank(field, false).first()
        assertEquals("con-07", taught.coinId)
        assertTrue(taught.similarity > model.rank(field, false).first().similarity)
        assertNull(model.study(field, "no-existe"))
    }

    @Test fun verdictNeedsScoreAndMargin() {
        fun verdict(a: Float, b: Float, id: String = "rop-01") = CoinClassifier.verdict(listOf(CoinCandidate(id, a), CoinCandidate("rop-02", b)))
        assertEquals(CoinVerdict.SURE, verdict(.8f, .5f))
        assertEquals(CoinVerdict.DOUBTFUL, verdict(.8f, .78f))
        assertEquals(CoinVerdict.DOUBTFUL, verdict(.6f, .2f))
        assertEquals(CoinVerdict.UNKNOWN, verdict(.4f, .1f))
        assertEquals(CoinVerdict.SHIELD, verdict(.8f, .5f, CoinClassifier.SHIELD))
        assertEquals(CoinVerdict.UNKNOWN, CoinClassifier.verdict(emptyList()))
    }

    @Test fun liveCounterCountsEachPieceOnce() {
        val counter = LiveCounter(frames = 3, gap = 3)
        fun see(id: String?, times: Int) = (1..times).mapNotNull { counter.observe(id, true) }
        assertEquals(listOf("a"), see("a", 10))
        see(null, 2)                                     // un reflejo no la vuelve a contar
        assertTrue(see("a", 5).isEmpty())
        assertEquals(listOf("b"), see("b", 4))           // cambio directo de diseño
        repeat(3) { counter.observe(null, false) }       // se retiró: otra pieza igual sí cuenta
        assertEquals(listOf("b"), see("b", 4))
        repeat(3) { counter.observe(null, false) }
        counter.markCounted("c")
        assertTrue(see("c", 5).isEmpty())
    }
}
