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
    private fun rank(image: GrayImage, circle: CoinCircle) = model.rank(image, circle, includeSilver = false)

    @Test fun modelCoversTheWholeCatalog() = assertEquals(Catalog.coins.map { it.id }.toSet(), model.coinIds.toSet())

    @Test fun recognisesRealWornCoins() {
        for ((name, id) in listOf("suri" to "fau-07", "luna_pizarro" to "con-07")) {
            val image = photo(name)
            val circle = CircleFinder.find(image, minRadius = .28f, limit = 1, side = 240).single()
            val ranking = rank(image, circle)
            assertEquals(id, ranking.first().coinId)
            assertEquals(CoinVerdict.SURE, CoinClassifier.verdict(ranking))
            // Los puntos distintivos de la correcta deben superar con claridad a los de las parecidas.
            assertTrue(ranking.first().points!!.hits >= 1.5 * ranking.drop(1).maxOf { it.points!!.hits })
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

    /** Dos piezas de la misma moneda, una opaca y otra con reflejo, en cualquier giro. */
    @Test fun recognisesTheMintAnniversaryCoinAtAnyAngle() {
        for (name in listOf("casa_moneda", "casa_moneda_brillo")) for (degrees in listOf(0, 50, 135, 260)) {
            val source = photo(name); val a = Math.toRadians(degrees.toDouble())
            val image = GrayImage(260, 260, ByteArray(260 * 260) { i ->
                val x = i % 260 - 130; val y = i / 260 - 130
                val sx = (130 + x * cos(a) - y * sin(a)).toInt().coerceIn(0, 259); val sy = (130 + x * sin(a) + y * cos(a)).toInt().coerceIn(0, 259)
                source.pixels[sy * 260 + sx]
            })
            val ranking = rank(image, CircleFinder.find(image, minRadius = .28f, limit = 1, side = 240).single())
            assertEquals("esp-01", ranking.first().coinId)
            assertEquals(CoinVerdict.SURE, CoinClassifier.verdict(ranking))
        }
    }

    /** Las fotos del usuario se muestran derechas aunque las haya tomado giradas. */
    @Test fun straightensAPhotoTakenAtAnyAngle() {
        val source = photo("suri")
        fun straight(degrees: Int): CoinTone.Result {
            val a = Math.toRadians(degrees.toDouble())
            val image = GrayImage(260, 260, ByteArray(260 * 260) { i ->
                val x = i % 260 - 130; val y = i / 260 - 130
                val sx = (130 + x * cos(a) - y * sin(a)).toInt().coerceIn(0, 259); val sy = (130 + x * sin(a) + y * cos(a)).toInt().coerceIn(0, 259)
                source.pixels[sy * 260 + sx]
            })
            val place = model.place(image, CircleFinder.find(image, minRadius = .28f, limit = 1, side = 240).single(), "fau-07")!!
            assertTrue(place.share > .5f)
            return CoinTone.render(image, place, silver = false, side = 160)
        }
        fun light(r: CoinTone.Result) = (0 until 160 * 160).filter { hypot(it % 160 - 79.5, it / 160 - 79.5) < 62 }.map { (r.pixels[it] shr 16 and 255).toDouble() }
        val first = light(straight(0))
        for (degrees in listOf(70, 200)) {
            val other = light(straight(degrees)); val a = first.average(); val b = other.average()
            val likeness = first.indices.sumOf { (first[it] - a) * (other[it] - b) } / Math.sqrt(first.sumOf { (it - a) * (it - a) } * other.sumOf { (it - b) * (it - b) })
            assertTrue(likeness > .7)
        }
        val corner = straight(0).pixels[0]; assertEquals(0, corner ushr 24)
    }

    /** Imita el desgaste sobre la foto real: borra el detalle y deja la silueta. */
    private fun worn(image: GrayImage, radius: Int) = GrayImage(image.width, image.height, ByteArray(image.pixels.size) { i ->
        val around = ArrayList<Int>()
        for (dy in -radius..radius) for (dx in -radius..radius) around.add(image.at((i / image.width + dy).coerceIn(0, image.height - 1) * image.width + (i % image.width + dx).coerceIn(0, image.width - 1)))
        around.sort(); around[around.size / 2].toByte()
    })

    @Test fun recognisesWornVersionsOfRealCoins() {
        for ((name, id) in listOf("suri" to "fau-07", "luna_pizarro" to "con-07")) {
            val image = worn(photo(name), 2); val circle = CircleFinder.find(image, minRadius = .28f, limit = 1, side = 240).single()
            val ranking = rank(image, circle)
            assertEquals(id, ranking.first().coinId)
            assertEquals(CoinVerdict.SURE, CoinClassifier.verdict(ranking))
        }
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
        val lesson = model.study(image, circle, "con-07")!!
        val taught = model.withLessons(listOf(lesson)).rank(image, circle, false).first()
        assertEquals("con-07", taught.coinId)
        assertTrue(taught.evidence > rank(image, circle).first().evidence + 3)
        assertNull(model.study(image, circle, "no-existe"))
        // Recordar una moneda no debe arrastrar a otra distinta hacia ese nombre.
        val other = photo("suri"); val otherCircle = CircleFinder.find(other, minRadius = .28f, limit = 1).single()
        assertEquals("fau-07", model.withLessons(listOf(lesson)).rank(other, otherCircle, false).first().coinId)
    }

    private fun ranking(vararg evidence: Pair<String, Float>) = CoinClassifier.withCertainty(evidence.map { (id, value) -> CoinCandidate(id, .5f, value) })

    @Test fun verdictNeedsCertaintyOverRivalsAndOverNothing() {
        assertEquals(CoinVerdict.SURE, CoinClassifier.verdict(ranking("rop-01" to 5f, "rop-02" to -2f)))
        assertEquals(CoinVerdict.DOUBTFUL, CoinClassifier.verdict(ranking("rop-01" to 5f, "rop-02" to 4.5f)))
        assertEquals(CoinVerdict.DOUBTFUL, CoinClassifier.verdict(ranking("rop-01" to .5f, "rop-02" to -4f)))
        assertEquals(CoinVerdict.UNKNOWN, CoinClassifier.verdict(ranking("rop-01" to -4f, "rop-02" to -5f)))
        assertEquals(CoinVerdict.SHIELD, CoinClassifier.verdict(ranking(CoinClassifier.SHIELD to 5f, "rop-02" to -2f)))
        assertEquals(CoinVerdict.UNKNOWN, CoinClassifier.verdict(emptyList()))
    }

    @Test fun severalFramesTurnAPossibleIntoCertainty() {
        val frame = ranking("rop-01" to 1.8f, "rop-02" to -1f)
        assertEquals(CoinVerdict.DOUBTFUL, CoinClassifier.verdict(frame))
        val joined = EvidenceAccumulator(); var result = emptyList<CoinCandidate>()
        repeat(4) { result = joined.add(frame) }
        assertEquals("rop-01", result.first().coinId)
        assertEquals(CoinVerdict.SURE, CoinClassifier.verdict(result, CoinClassifier.SURE_LIVE))
    }

    @Test fun framesOfAnUnknownCoinNeverAddUp() {
        val joined = EvidenceAccumulator(); var result = emptyList<CoinCandidate>()
        repeat(20) { turn -> result = joined.add(ranking("rop-0${turn % 3 + 1}" to -.5f, "rop-09" to -2f)) }
        assertNotEquals(CoinVerdict.SURE, CoinClassifier.verdict(result, CoinClassifier.SURE_LIVE))
    }

    @Test fun changingTheCoinStartsAgain() {
        val joined = EvidenceAccumulator()
        repeat(8) { joined.add(ranking("rop-01" to 5f, "rop-02" to -2f)) }
        assertEquals("rop-02", joined.add(ranking("rop-02" to 5f, "rop-01" to -2f)).first().coinId)
        assertEquals(1, joined.count)
        joined.add(null); joined.add(null)
        assertEquals(0, joined.count)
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
