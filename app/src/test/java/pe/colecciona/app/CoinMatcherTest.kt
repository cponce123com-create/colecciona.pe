package pe.colecciona.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.roundToInt

class CoinMatcherTest {
    @Test fun correlationIsExposureInvariant() {
        val sample = IntArray(256) { (it * 17) % 100 }
        val brighter = IntArray(256) { sample[it] * 2 + 20 }
        assertEquals(1.0, CoinMatcher.correlation(sample, brighter), .00001)
        assertEquals(0.0, CoinMatcher.correlation(sample, IntArray(256) { 10 }), .0)
    }
    @Test fun alignmentRecognizesRotationAndSmallTranslation() {
        val original = IntArray(256) { (it * 71 + it * it * 13) % 251 }
        val turned = CoinMatcher.rotate90(original)
        val shifted = IntArray(256) { index ->
            val x = index % 16; val y = index / 16
            if (x > 0) original[y * 16 + x - 1] else 0
        }
        assertTrue(CoinMatcher.alignedCorrelation(original, turned) > .99)
        assertTrue(CoinMatcher.alignedCorrelation(original, shifted) > .99)
    }
    @Test fun bidirectionalComparisonIsSymmetricAndRanksDistinctCoins() {
        val first = IntArray(256) { (it * 71 + it * it * 13) % 251 }
        val second = IntArray(256) { (it * 37 + it * it * 7 + 19) % 253 }
        val turned = CoinMatcher.rotate90(first)
        assertEquals(CoinMatcher.bidirectionalScore(first, turned), CoinMatcher.bidirectionalScore(turned, first), .00001)
        assertTrue(CoinMatcher.bidirectionalScore(first, turned) > .99)
        assertEquals("first", CoinMatcher.rank(listOf("second" to second, "first" to first), turned).first().coinId)
        assertTrue(CoinMatcher.rank(listOf("first" to first), IntArray(256) { 50 }).isEmpty())
    }
    @Test fun ranksCatalogAndPersonalExamplesTogetherByCoin() {
        val catalog = IntArray(256) { (it * 71 + it * it * 13) % 251 }
        val personal = IntArray(256) { (it * 37 + it * it * 7 + 19) % 253 }
        val other = IntArray(256) { (it * 29 + it * it * 11) % 249 }
        val results = CoinMatcher.rank(listOf("a" to catalog, "a" to personal, "b" to other), personal)
        assertEquals("a", results.first().coinId)
        assertEquals(1, results.count { it.coinId == "a" })
        assertTrue(results.first().similarity > .99)
    }
    @Test fun fourRotationsRestoreImage() {
        val sample = IntArray(256) { it }
        var rotated = sample
        repeat(4) { rotated = CoinMatcher.rotate90(rotated) }
        assertTrue(sample.contentEquals(rotated))
    }
    private fun originalAlignment(reference: IntArray, photo: IntArray): Double {
        var best = -1.0
        val centre = 7.5
        for (step in 0 until 12) {
            val angle = step * Math.PI / 6.0
            val c = kotlin.math.cos(angle); val s = kotlin.math.sin(angle)
            for (scale in doubleArrayOf(.85, 1.0, 1.15)) for (dy in -1..1) for (dx in -1..1) {
                var n = 0; var sx = 0.0; var sy = 0.0; var sxx = 0.0; var syy = 0.0; var sxy = 0.0
                for (y in 1 until 15) for (x in 1 until 15) {
                    val xx = x - centre; val yy = y - centre
                    if (xx * xx + yy * yy > 36.0) continue
                    val px = (centre + (xx * c - yy * s) * scale + dx).roundToInt()
                    val py = (centre + (xx * s + yy * c) * scale + dy).roundToInt()
                    if (px !in 0 until 16 || py !in 0 until 16) continue
                    val a = reference[y * 16 + x].toDouble(); val b = photo[py * 16 + px].toDouble()
                    n++; sx += a; sy += b; sxx += a * a; syy += b * b; sxy += a * b
                }
                if (n > 2) {
                    val d = kotlin.math.sqrt((sxx - sx * sx / n).coerceAtLeast(0.0) * (syy - sy * sy / n).coerceAtLeast(0.0))
                    if (d > 0) best = maxOf(best, (sxy - sx * sy / n) / d)
                }
            }
        }
        return best
    }
    @Test fun precomputedAlignmentMatchesOriginal() {
        val random = java.util.Random(947)
        val samples = List(4) { IntArray(256) { random.nextInt(256) } } + listOf(IntArray(256) { 80 })
        for (a in samples) for (b in samples) assertEquals(originalAlignment(a, b), CoinMatcher.alignedCorrelation(a, b), 1e-12)
    }

}
