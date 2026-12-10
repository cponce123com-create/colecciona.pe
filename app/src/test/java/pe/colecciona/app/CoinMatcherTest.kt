package pe.colecciona.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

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
}
